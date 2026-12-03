#!/usr/bin/env bash
# 本地一键启动开发环境（需已安装 JDK21/Maven/Node18+/Python3.10+）
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

cleanup() {
  echo "正在停止服务..."
  jobs -p | xargs -r kill
}
trap cleanup EXIT INT TERM

echo "[1/3] 启动后端 (8080)"
(cd "$ROOT/backend" && mvn -q spring-boot:run) &
BACKEND_PID=$!

echo "[2/3] 启动推荐服务 (8000)"
if [ -d "$ROOT/recommend-service/.venv" ]; then
  (cd "$ROOT/recommend-service" && source .venv/bin/activate && uvicorn app.main:app --port 8000) &
else
  echo "  未找到 recommend-service/.venv，跳过（后端会自动降级热门榜）"
fi

sleep 3
echo "[3/3] 启动前端 (5173)"
(cd "$ROOT/frontend" && npm run dev)

wait $BACKEND_PID
