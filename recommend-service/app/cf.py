"""Item-based 协同过滤：行为加权、余弦相似度、TTL 缓存。

对外提供四类能力：
- load_model：带 TTL 的模型加载（矩阵 + 物品相似度 + 统计）
- recommend_for_user：按用户历史行为推荐未见过的资源
- similar_items：给定资源的相似资源（用于详情页“相关推荐”）
- popular：无历史行为时的热门兜底
"""
import math
import threading
import time
from collections import defaultdict

from . import config

# 物品相似度矩阵按 TTL 缓存：数据量不大时避免每次请求全量重算。
# 保持 dict 结构，测试与运维脚本会直接读取其中的 matrix/ts 字段。
_cache = {"ts": 0.0, "matrix": None, "similarities": None, "stats": None}
_lock = threading.Lock()


def connect():
    """建立数据库连接；延迟导入 pymysql，离线评估与单元测试无需安装驱动。"""
    import pymysql

    return pymysql.connect(
        host=config.DB_HOST,
        port=config.DB_PORT,
        user=config.DB_USER,
        password=config.DB_PASSWORD,
        database=config.DB_NAME,
        charset="utf8mb4",
        cursorclass=pymysql.cursors.DictCursor,
        connect_timeout=config.DB_CONNECT_TIMEOUT,
    )


def load_behaviors():
    """只取已通过审核且上架的资源行为，避免把下架资源推荐出去。"""
    sql = """
        SELECT b.user_id, b.resource_id, b.behavior_type
        FROM user_behavior b
        JOIN resource_item r ON r.id = b.resource_id
        WHERE r.audit_status = 'APPROVED' AND r.shelf_status = 'ON'
    """
    with connect() as conn:
        with conn.cursor() as cursor:
            cursor.execute(sql)
            return cursor.fetchall()


def build_user_item_matrix(rows):
    """行为表转 {user: {item: weight}}；下载/收藏/浏览按配置权重累加。"""
    matrix = defaultdict(dict)
    for row in rows:
        weight = config.WEIGHTS.get(row["behavior_type"], 0)
        if weight <= 0:
            continue
        user = row["user_id"]
        item = row["resource_id"]
        matrix[user][item] = matrix[user].get(item, 0) + weight
    return matrix


def item_similarity(matrix):
    """item-based 余弦相似度，数据量小，直接两两计算。

    物品倒排表与用户集合只构建一次，避免每对物品重复 set 转换。
    """
    item_users = defaultdict(dict)
    for user, items in matrix.items():
        for item, weight in items.items():
            item_users[item][user] = weight

    item_list = list(item_users.keys())
    user_sets = {item: set(users) for item, users in item_users.items()}
    norms = {item: math.sqrt(sum(w * w for w in users.values())) for item, users in item_users.items()}

    similarities = defaultdict(dict)
    for i, item_a in enumerate(item_list):
        norm_a = norms[item_a]
        users_a = item_users[item_a]
        for j in range(i + 1, len(item_list)):
            item_b = item_list[j]
            denom = norm_a * norms[item_b]
            if denom == 0:
                continue
            shared = user_sets[item_a] & user_sets[item_b]
            if not shared:
                continue
            users_b = item_users[item_b]
            dot = sum(users_a[user] * users_b[user] for user in shared)
            sim = dot / denom
            if sim > 0:
                similarities[item_a][item_b] = sim
                similarities[item_b][item_a] = sim
    return similarities


def load_model():
    """带 TTL 的模型缓存，返回 (matrix, similarities, stats)。双重检查避免并发重复计算。"""
    if _is_fresh(time.time()):
        return _cache["matrix"], _cache["similarities"], _cache["stats"]

    with _lock:
        now = time.time()
        if _is_fresh(now):
            return _cache["matrix"], _cache["similarities"], _cache["stats"]

        rows = load_behaviors()
        matrix = build_user_item_matrix(rows)
        similarities = item_similarity(matrix)
        item_count = len({item for items in matrix.values() for item in items})
        behavior_count = len(rows)
        pairs = len(matrix) * item_count if matrix else 0
        stats = {
            "users": len(matrix),
            "items": item_count,
            "behaviors": behavior_count,
            "sparsity": round(1 - (behavior_count / pairs), 4) if pairs else 1.0,
        }
        _cache.update({"ts": now, "matrix": matrix, "similarities": similarities, "stats": stats})
        return matrix, similarities, stats


def _is_fresh(now):
    return _cache["matrix"] is not None and now - _cache["ts"] < config.CACHE_TTL_SECONDS


def clear_cache():
    with _lock:
        _cache.update({"ts": 0.0, "matrix": None, "similarities": None, "stats": None})


def recommend_for_user(user_id: int, top_n: int):
    """给用户推荐未见过的资源；行为数不足时返回 cold，由 Java 端降级热门榜。"""
    matrix, similarities, _ = load_model()
    user_items = matrix.get(user_id, {})

    if len(user_items) < config.MIN_BEHAVIORS:
        return [], "cold"

    scores = defaultdict(float)
    for seen_item, weight in user_items.items():
        for candidate, sim in similarities.get(seen_item, {}).items():
            if candidate in user_items:
                continue
            scores[candidate] += sim * weight

    ranked = sorted(scores.items(), key=lambda item: item[1], reverse=True)[:top_n]
    max_score = ranked[0][1] if ranked else 0
    return [
        {"resource_id": item, "score": round(score / max_score, 4) if max_score else 0}
        for item, score in ranked
    ], "cf"


def similar_items(item_id: int, top_n: int = 10):
    """相似资源：直接取相似度矩阵中该物品的一行。"""
    _, similarities, _ = load_model()
    ranked = sorted(similarities.get(item_id, {}).items(), key=lambda item: item[1], reverse=True)[:top_n]
    return [{"resource_id": item, "score": round(score, 4)} for item, score in ranked]


def popular(top_n: int = 12):
    """热门兜底：按行为加权热度排序，仅在 Java 端不可用时作为补充能力。"""
    sql = """
        SELECT r.id AS resource_id,
               SUM(CASE b.behavior_type
                       WHEN 'DOWNLOAD' THEN %s
                       WHEN 'FAVORITE' THEN %s
                       ELSE %s END) AS score
        FROM user_behavior b
        JOIN resource_item r ON r.id = b.resource_id
        WHERE r.audit_status = 'APPROVED' AND r.shelf_status = 'ON'
        GROUP BY r.id
        ORDER BY score DESC
        LIMIT %s
    """
    with connect() as conn:
        with conn.cursor() as cursor:
            cursor.execute(sql, (config.WEIGHT_DOWNLOAD, config.WEIGHT_FAVORITE,
                                 config.WEIGHT_VIEW, max(1, top_n)))
            rows = cursor.fetchall()
    max_score = max((row["score"] or 0) for row in rows) if rows else 0
    return [
        {"resource_id": row["resource_id"],
         "score": round(float(row["score"]) / max_score, 4) if max_score else 0}
        for row in rows
    ]


def model_stats():
    _, _, stats = load_model()
    return stats
