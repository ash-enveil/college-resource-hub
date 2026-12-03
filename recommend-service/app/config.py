import os

# 一切连接信息与权重都从环境变量读取，代码不写死数据库地址/账号/密码
DB_HOST = os.getenv("RECO_DB_HOST", "127.0.0.1")
DB_PORT = int(os.getenv("RECO_DB_PORT", "3306"))
DB_USER = os.getenv("RECO_DB_USER", "root")
DB_PASSWORD = os.getenv("RECO_DB_PASSWORD", "")
DB_NAME = os.getenv("RECO_DB_NAME", "resource_hub")

# 隐式反馈权重：下载 > 收藏 > 浏览
WEIGHT_VIEW = float(os.getenv("RECO_WEIGHT_VIEW", "1"))
WEIGHT_DOWNLOAD = float(os.getenv("RECO_WEIGHT_DOWNLOAD", "3"))
WEIGHT_FAVORITE = float(os.getenv("RECO_WEIGHT_FAVORITE", "2"))

# 行为太少时不做协同过滤，交由 Java 端降级到热门榜单
MIN_BEHAVIORS = int(os.getenv("RECO_MIN_BEHAVIORS", "2"))
MAX_TOP_N = int(os.getenv("RECO_MAX_TOP_N", "50"))
DB_CONNECT_TIMEOUT = int(os.getenv("RECO_DB_CONNECT_TIMEOUT", "3"))

# 物品相似度矩阵缓存秒数；数据更新不频繁时避免每次请求重复计算
CACHE_TTL_SECONDS = int(os.getenv("RECO_CACHE_TTL_SECONDS", "60"))

WEIGHTS = {
    "VIEW": WEIGHT_VIEW,
    "DOWNLOAD": WEIGHT_DOWNLOAD,
    "FAVORITE": WEIGHT_FAVORITE,
}
