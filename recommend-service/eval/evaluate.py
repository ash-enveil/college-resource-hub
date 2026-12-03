"""离线推荐效果评估：留一法对比 item-CF 与热门基线。

用法：
    python3 -m eval.evaluate            # 使用内置演示数据，便于答辩现场直接跑
    python3 -m eval.evaluate --db       # 从 MySQL 读取真实行为数据
    python3 -m eval.evaluate --k 5      # 指定 TopK

指标：Precision@K、Recall@K、HitRate@K、覆盖率（推荐过的物品占可推荐物品比例）。
"""
import argparse
import random
from collections import Counter, defaultdict

from app import cf, config


def demo_rows(seed=42):
    """构造与演示数据同分布的小样本，保证脚本无数据库也能运行。"""
    rng = random.Random(seed)
    rows = []
    for user in range(1, 13):
        liked = rng.sample(range(1, 16), rng.randint(3, 7))
        for item in liked:
            for behavior, weight in (("VIEW", 1), ("FAVORITE", 2), ("DOWNLOAD", 3)):
                if rng.random() < 0.35 * weight / 3:
                    rows.append({"user_id": user, "resource_id": item, "behavior_type": behavior})
    return rows


def split_leave_one_out(matrix):
    """留一法：每个用户最重的一条行为作为测试集，其余作为训练集。"""
    train, truth = defaultdict(dict), {}
    for user, items in matrix.items():
        if len(items) < config.MIN_BEHAVIORS + 1:
            continue
        held = max(items, key=items.get)
        truth[user] = held
        train[user] = {item: weight for item, weight in items.items() if item != held}
    return train, truth


def recommend(train, user, top_n, similarities=None):
    """按训练集给出 TopN；相似度矩阵可由调用方传入复用，避免逐个用户重复计算。"""
    if similarities is None:
        similarities = cf.item_similarity(train)
    scores = defaultdict(float)
    for seen, weight in train[user].items():
        for candidate, sim in similarities.get(seen, {}).items():
            if candidate in train[user]:
                continue
            scores[candidate] += sim * weight
    return [item for item, _ in sorted(scores.items(), key=lambda x: x[1], reverse=True)[:top_n]]


def popular_baseline(train, top_n):
    """热门基线：训练集内按行为权重累加排序。"""
    counter = Counter()
    for items in train.values():
        for item, weight in items.items():
            counter[item] += weight
    return [item for item, _ in counter.most_common(top_n)]


def evaluate(rows, k=5):
    matrix = cf.build_user_item_matrix(rows)
    train, truth = split_leave_one_out(matrix)
    if not truth:
        return {"users": 0}

    # 相似度矩阵与热门榜在整个评估过程中不变，循环外只算一次
    similarities = cf.item_similarity(train)
    pop_items = popular_baseline(train, k)

    hits_cf = 0
    hits_pop = 0
    recall_cf = 0.0
    recall_pop = 0.0
    recommended_cf = set()
    for user, held in truth.items():
        cf_items = recommend(train, user, k, similarities)
        recommended_cf.update(cf_items)
        if held in cf_items:
            hits_cf += 1
            recall_cf += 1
        if held in pop_items:
            hits_pop += 1
            recall_pop += 1

    users = len(truth)
    catalog = len({item for items in matrix.values() for item in items})
    return {
        "users": users,
        "k": k,
        "cf": {
            "precision": round(hits_cf / (users * k), 4),
            "recall": round(recall_cf / users, 4),
            "hit_rate": round(hits_cf / users, 4),
            "coverage": round(len(recommended_cf) / catalog, 4) if catalog else 0,
        },
        "popular": {
            "precision": round(hits_pop / (users * k), 4),
            "recall": round(recall_pop / users, 4),
            "hit_rate": round(hits_pop / users, 4),
            "coverage": round(len(pop_items) / catalog, 4) if catalog else 0,
        },
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--db", action="store_true", help="从 MySQL 读取真实行为")
    parser.add_argument("--k", type=int, default=5)
    args = parser.parse_args()

    rows = cf.load_behaviors() if args.db else demo_rows()
    result = evaluate(rows, max(1, args.k))
    print(f"评估用户数: {result['users']}  TopK: {result['k']}")
    for name in ("cf", "popular"):
        metric = result[name]
        print(f"{name:8s} Precision@{result['k']}={metric['precision']:.4f}  "
              f"Recall@{result['k']}={metric['recall']:.4f}  "
              f"HitRate={metric['hit_rate']:.4f}  Coverage={metric['coverage']:.4f}")


if __name__ == "__main__":
    main()
