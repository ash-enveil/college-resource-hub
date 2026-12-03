import sys
import types
import unittest

# 单元测试不依赖真实 MySQL：用空实现顶替 pymysql，再替换数据加载函数
sys.modules.setdefault("pymysql", types.SimpleNamespace(
    cursors=types.SimpleNamespace(DictCursor=object),
    connect=lambda **kwargs: (_ for _ in ()).throw(RuntimeError("db not available in unit test")),
))

from app import cf  # noqa: E402

ROWS = [
    {"user_id": 1, "resource_id": 1, "behavior_type": "VIEW"},
    {"user_id": 1, "resource_id": 2, "behavior_type": "DOWNLOAD"},
    {"user_id": 2, "resource_id": 1, "behavior_type": "DOWNLOAD"},
    {"user_id": 2, "resource_id": 3, "behavior_type": "VIEW"},
    {"user_id": 3, "resource_id": 2, "behavior_type": "VIEW"},
    {"user_id": 3, "resource_id": 3, "behavior_type": "FAVORITE"},
]


class CollaborativeFilteringTest(unittest.TestCase):

    def setUp(self):
        self._original = cf.load_behaviors
        cf.load_behaviors = lambda: ROWS
        cf.clear_cache()

    def tearDown(self):
        cf.load_behaviors = self._original
        cf.clear_cache()

    def test_recommends_unseen_item(self):
        items, source = cf.recommend_for_user(1, 5)
        self.assertEqual(source, "cf")
        self.assertEqual([i["resource_id"] for i in items], [3])

    def test_never_recommends_seen_items(self):
        items, _ = cf.recommend_for_user(1, 5)
        self.assertNotIn(1, [i["resource_id"] for i in items])
        self.assertNotIn(2, [i["resource_id"] for i in items])

    def test_scores_are_normalized(self):
        items, _ = cf.recommend_for_user(1, 5)
        self.assertTrue(all(0 <= i["score"] <= 1 for i in items))

    def test_cold_user_returns_empty(self):
        items, source = cf.recommend_for_user(999, 5)
        self.assertEqual(items, [])
        self.assertEqual(source, "cold")

    def test_model_cache_is_reused(self):
        cf.model_stats()
        self.assertIsNotNone(cf._cache["matrix"])
        first = cf._cache["ts"]
        cf.model_stats()
        self.assertEqual(first, cf._cache["ts"], "TTL 内应复用缓存，不重新计算")

    def test_similar_items_returns_peer_items(self):
        items = cf.similar_items(1, 5)
        self.assertTrue(items)
        self.assertNotIn(1, [i["resource_id"] for i in items])

    def test_model_stats_shape(self):
        stats = cf.model_stats()
        self.assertEqual(stats["users"], 3)
        self.assertEqual(stats["items"], 3)
        self.assertEqual(stats["behaviors"], len(ROWS))


if __name__ == "__main__":
    unittest.main()
