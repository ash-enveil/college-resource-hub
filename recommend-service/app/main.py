"""推荐服务 HTTP 入口：/health、/stats、/recommend、/similar、/popular。

设计约定：任何内部异常都以 503 返回，让 Java 端感知并降级到热门榜单，
避免推荐服务故障影响主流程可用性。
"""
import logging
import os

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from . import cf, config

logging.basicConfig(
    level=os.getenv("RECO_LOG_LEVEL", "INFO"),
    format="%(asctime)s %(levelname)s %(name)s %(message)s",
)
logger = logging.getLogger("recommend")

app = FastAPI(title="College Resource Hub Recommender", version="1.0.0")


class RecommendRequest(BaseModel):
    user_id: int = Field(..., ge=1)
    top_n: int = Field(default=12, ge=1, le=100)


def _unavailable(action: str, exc: Exception) -> HTTPException:
    """统一构造 503 响应，保持 detail 文案格式不变。"""
    return HTTPException(status_code=503, detail=f"{action} unavailable: {exc}")


@app.get("/health")
def health():
    try:
        with cf.connect() as conn:
            with conn.cursor() as cursor:
                cursor.execute("SELECT 1")
        return {"status": "UP", "db": "ok", "cacheTtlSeconds": config.CACHE_TTL_SECONDS}
    except Exception as exc:  # noqa: BLE001
        logger.warning("health check failed: %s", exc)
        return {"status": "DEGRADED", "db": str(exc)}


@app.get("/stats")
def stats():
    """模型统计：用户数、物品数、行为数与稀疏度，答辩演示可直接展示。"""
    try:
        return cf.model_stats()
    except Exception as exc:  # noqa: BLE001
        logger.exception("stats failed")
        raise _unavailable("stats", exc) from exc


@app.post("/recommend")
def recommend(request: RecommendRequest):
    top_n = min(request.top_n, config.MAX_TOP_N)
    try:
        items, source = cf.recommend_for_user(request.user_id, top_n)
    except Exception as exc:  # noqa: BLE001
        logger.exception("recommend failed user=%s", request.user_id)
        raise _unavailable("recommend", exc) from exc
    logger.info("recommend user=%s top_n=%s items=%s source=%s",
                request.user_id, top_n, len(items), source)
    return {"items": items, "source": source}


@app.get("/similar/{item_id}")
def similar(item_id: int, topN: int = 10):
    try:
        return {"items": cf.similar_items(item_id, min(max(1, topN), config.MAX_TOP_N))}
    except Exception as exc:  # noqa: BLE001
        logger.exception("similar failed item=%s", item_id)
        raise _unavailable("similar", exc) from exc


@app.get("/popular")
def popular(topN: int = 12):
    try:
        return {"items": cf.popular(min(max(1, topN), config.MAX_TOP_N))}
    except Exception as exc:  # noqa: BLE001
        logger.exception("popular failed")
        raise _unavailable("popular", exc) from exc
