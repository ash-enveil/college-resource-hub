import math
import threading
import time
from collections import defaultdict

from . import config

# 物品相似度矩阵按 TTL 缓存：数据量不大时避免每次请求全量重算
_cache = {"ts": 0.0, "matrix": None, "similarities": None, "stats": None}
_lock = threading.Lock()


def connect():
    # 延迟导入：离线评估与单元测试不依赖 pymysql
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
    matrix = defaultdict(dict)
    for row in rows:
        user = row["user_id"]
        item = row["resource_id"]
        weight = config.WEIGHTS.get(row["behavior_type"], 0)
        if weight <= 0:
            continue
        matrix[user][item] = matrix[user].get(item, 0) + weight
    return matrix


def item_similarity(matrix):
    """item-based 余弦相似度，数据量小，直接两两计算。"""
    item_users = defaultdict(dict)
    for user, items in matrix.items():
        for item, weight in items.items():
            item_users[item][user] = weight

    norms = {item: math.sqrt(sum(w * w for w in users.values())) for item, users in item_users.items()}
    similarities = defaultdict(dict)
    items = list(item_users.keys())
    for i in range(len(items)):
        for j in range(i + 1, len(items)):
            a, b = items[i], items[j]
            shared = set(item_users[a]) & set(item_users[b])
            if not shared:
                continue
            dot = sum(item_users[a][u] * item_users[b][u] for u in shared)
            denom = norms[a] * norms[b]
            if denom == 0:
                continue
            sim = dot / denom
            if sim > 0:
                similarities[a][b] = sim
                similarities[b][a] = sim
    return similarities


def load_model():
    """带 TTL 的模型缓存，返回 (matrix, similarities, stats)。"""
    now = time.time()
    if _cache["matrix"] is not None and now - _cache["ts"] < config.CACHE_TTL_SECONDS:
        return _cache["matrix"], _cache["similarities"], _cache["stats"]

    with _lock:
        now = time.time()
        if _cache["matrix"] is not None and now - _cache["ts"] < config.CACHE_TTL_SECONDS:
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


def clear_cache():
    with _lock:
        _cache.update({"ts": 0.0, "matrix": None, "similarities": None, "stats": None})


def recommend_for_user(user_id: int, top_n: int):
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

    ranked = sorted(scores.items(), key=lambda x: x[1], reverse=True)[:top_n]
    max_score = ranked[0][1] if ranked else 0
    return [
        {"resource_id": item, "score": round(score / max_score, 4) if max_score else 0}
        for item, score in ranked
    ], "cf"


def similar_items(item_id: int, top_n: int = 10):
    _, similarities, _ = load_model()
    ranked = sorted(similarities.get(item_id, {}).items(), key=lambda x: x[1], reverse=True)[:top_n]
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
