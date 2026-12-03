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
        raise HTTPException(status_code=503, detail=f"stats unavailable: {exc}") from exc


@app.post("/recommend")
def recommend(request: RecommendRequest):
    top_n = min(request.top_n, config.MAX_TOP_N)
    try:
        items, source = cf.recommend_for_user(request.user_id, top_n)
    except Exception as exc:  # noqa: BLE001
        logger.exception("recommend failed user=%s", request.user_id)
        # 让 Java 端感知到异常并降级到热门榜单
        raise HTTPException(status_code=503, detail=f"recommend unavailable: {exc}") from exc
    logger.info("recommend user=%s top_n=%s items=%s source=%s",
                request.user_id, top_n, len(items), source)
    return {"items": items, "source": source}


@app.get("/similar/{item_id}")
def similar(item_id: int, topN: int = 10):
    try:
        return {"items": cf.similar_items(item_id, min(max(1, topN), config.MAX_TOP_N))}
    except Exception as exc:  # noqa: BLE001
        logger.exception("similar failed item=%s", item_id)
        raise HTTPException(status_code=503, detail=f"similar unavailable: {exc}") from exc


@app.get("/popular")
def popular(topN: int = 12):
    try:
        return {"items": cf.popular(min(max(1, topN), config.MAX_TOP_N))}
    except Exception as exc:  # noqa: BLE001
        logger.exception("popular failed")
        raise HTTPException(status_code=503, detail=f"popular unavailable: {exc}") from exc
