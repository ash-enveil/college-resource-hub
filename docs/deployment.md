# 部署与运维手册

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0、`recommend-service` 1.0.0、`frontend` 0.1.0
> 关联文档：[tech-stack.md](tech-stack.md)、[design.md](design.md)、[api.md](api.md)、[test-report.md](test-report.md)

## 一、环境要求

| 组件 | 版本要求 | 说明 |
| --- | --- | --- |
| JDK | **21（LTS）** | 不要用 JDK 23+ 跑 Lombok 1.18.34，会报 `TypeTag :: UNKNOWN`；本机若默认 JDK 更高，需显式指定 `JAVA_HOME` |
| Maven | 3.9+ | 后端构建与测试 |
| Node.js | 18+（推荐 20 LTS） | 前端构建 |
| npm | 9+ | 依赖安装 |
| Python | 3.10+（镜像 3.12） | 推荐服务 |
| MySQL | 8.0 | 生产库；开发可全程使用 H2 |
| Docker / Compose | Docker 24+ / Compose v2 | 一键部署 |
| 磁盘 | ≥2GB | 依赖、上传文件与日志 |

端口占用：后端 8080、推荐 8000、前端开发 5173、生产 Web 8081、MySQL 3306，均可通过环境变量覆盖。

## 二、本地开发启动（H2，零依赖）

H2 文件库首次启动会自动执行 `backend/src/main/resources/schema.sql` 并写入演示数据，适合答辩演示与快速开发。

### 2.1 启动后端

```bash
cd backend
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home   # macOS 示例
mvn spring-boot:run
```

- 默认数据库：`jdbc:h2:file:./data/resourcehub;MODE=MySQL;DATABASE_TO_LOWER=TRUE`
- 建表脚本：`spring.sql.init.mode=always`，`schema.sql`
- 演示数据：`SEED_ENABLED=true` 且 `sys_user` 为空时由 `DataInitializer` 写入
- 访问：`http://127.0.0.1:8080/api/health` 返回 `{"status":"UP"}`；`http://127.0.0.1:8080/swagger-ui.html` 打开接口文档

### 2.2 启动推荐服务（可选）

```bash
cd recommend-service
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
export RECO_DB_HOST=127.0.0.1 RECO_DB_PORT=3306 \
       RECO_DB_USER=root RECO_DB_PASSWORD=your-password RECO_DB_NAME=resource_hub
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

- 推荐服务只读 MySQL；开发用 H2 时无法直连，**不启动也可以**，后端会自动降级热门榜（`source=fallback-error`）。
- 自检：`curl http://127.0.0.1:8000/health`，正常返回 `{"status":"UP","db":"ok","cacheTtlSeconds":60}`。

### 2.3 启动前端

```bash
cd frontend
npm install
npm run dev          # http://127.0.0.1:5173
```

Vite 将 `/api`、`/files` 代理到 `http://127.0.0.1:8080`（可用 `VITE_API_TARGET` 覆盖）。

### 2.4 一键脚本

`scripts/dev.sh` 会并行启动后端、推荐服务（若存在 `.venv`）与前端，退出时统一清理：

```bash
bash scripts/dev.sh
```

### 2.5 演示账号

| 用户名 | 角色 | 密码 |
| --- | --- | --- |
| `admin` | 管理员 | 由 `SEED_PASSWORD` 控制，默认 `123456` |
| `teacher` / `teacher2` | 教师 | 同上 |
| `student` / `student2` / `student3` / `student4` | 学生 | 同上 |

## 三、切换 MySQL

1. 执行建表脚本（一次性）：

```bash
mysql -uroot -p < backend/sql/mysql-schema.sql
```

2. 设置 4 个环境变量（不需要改代码）：

```bash
export DB_URL='jdbc:mysql://127.0.0.1:3306/resource_hub?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
export DB_USERNAME=root
export DB_PASSWORD=your-password
export DB_DRIVER=com.mysql.cj.jdbc.Driver
export SQL_INIT_MODE=never        # MySQL 已建表，不再执行 schema.sql
```

3. 启动后端，首次仍会写演示数据（`SEED_ENABLED=true`）；正式环境建议设为 `false`。

注意事项：

- `schema.sql` 是 H2/MySQL 兼容写法；MySQL 专用索引与外键已在 `mysql-schema.sql` 中定义（含 `UNIQUE KEY uk_favorite_user_resource`）。
- 切换库后旧 H2 数据不会迁移，需要重新上传或手工导数。
- 若从 H2 文件库切回，注意 `./data/resourcehub.mv.db` 文件锁：确保没有第二个进程占用。

## 四、Docker Compose 一键部署

### 4.1 服务编排

| 服务 | 镜像/构建 | 端口（宿主→容器） | 依赖 | 数据卷 |
| --- | --- | --- | --- | --- |
| `mysql` | `mysql:8.0` | `3306` | — | `mysql-data:/var/lib/mysql`；挂载 `mysql-schema.sql` 作为初始化脚本 |
| `recommend` | `./recommend-service` | `8000` | mysql healthy | — |
| `backend` | `./backend`（多阶段 Maven + JRE 21） | `8080` | mysql healthy、recommend started | `uploads:/app/data/uploads` |
| `web` | `./frontend`（Node 构建 + Nginx） | `8081→80` | backend started | — |

健康检查：

- `mysql`：`mysqladmin ping`
- `recommend`：`GET /health`
- `backend`：`GET /actuator/health`
- Nginx 不设健康检查，由后端依赖保证启动顺序。

### 4.2 启动步骤

```bash
cp .env.example .env        # 修改 MYSQL_ROOT_PASSWORD、JWT_SECRET、CORS_ALLOWED_ORIGINS
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

访问：

- 前端：`http://127.0.0.1:8081`
- 接口：`http://127.0.0.1:8080/api/...`
- Swagger：`http://127.0.0.1:8080/swagger-ui.html`
- 推荐自检：`http://127.0.0.1:8000/health`

### 4.3 Compose 内关键环境变量

| 变量 | 作用 | 默认/示例 |
| --- | --- | --- |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | `reshub_root_pwd` |
| `MYSQL_PORT` | MySQL 宿主端口 | `3306` |
| `API_PORT` | 后端宿主端口 | `8080` |
| `WEB_PORT` | 前端宿主端口 | `8081` |
| `RECO_PORT` | 推荐服务宿主端口 | `8000` |
| `JWT_SECRET` | JWT 签名密钥（HS256 至少 32 字节） | `please-change-this-to-a-32-byte-secret` |
| `CORS_ALLOWED_ORIGINS` | 允许来源，逗号分隔 | `*`（生产必须收敛） |
| `SEED_ENABLED` | 是否写演示数据 | `true` |

## 五、环境变量完整清单

### 5.1 后端

| 变量 | 作用 | 默认值 |
| --- | --- | --- |
| `SERVER_PORT` | 服务端口 | `8080` |
| `DB_URL` | JDBC 地址 | H2 文件库 |
| `DB_USERNAME` / `DB_PASSWORD` / `DB_DRIVER` | 数据源账号与驱动 | `sa` / 空 / `org.h2.Driver` |
| `SQL_INIT_MODE` | 是否执行建表脚本 | `always`（MySQL 生产设 `never`） |
| `SQL_SCHEMA` | 建表脚本位置 | `classpath:schema.sql` |
| `UPLOAD_MAX_FILE_SIZE` / `UPLOAD_MAX_REQUEST_SIZE` | 单文件/请求大小上限 | `200MB` / `500MB` |
| `STORAGE_ROOT` | 上传文件根目录 | `./data/uploads` |
| `UPLOAD_ALLOWED_EXT` | 扩展名白名单（逗号分隔） | `ppt,pptx,doc,docx,pdf,zip,rar,7z,mp4,md,txt,java,py,sql,xlsx,xls` |
| `JWT_SECRET` | JWT 密钥 | 开发密钥（生产必须替换） |
| `JWT_EXPIRE_MINUTES` | token 有效期（分钟） | `720` |
| `CORS_ALLOWED_ORIGINS` | 允许来源 | `*` |
| `CACHE_HOT_SECONDS` / `CACHE_RECOMMEND_SECONDS` | 热门榜/用户推荐缓存秒数 | `60` / `30` |
| `RECOMMEND_BASE_URL` | 推荐服务地址 | `http://127.0.0.1:8000` |
| `RECOMMEND_CONNECT_TIMEOUT_MS` / `RECOMMEND_READ_TIMEOUT_MS` | 推荐超时 | `300` / `800` |
| `RECOMMEND_TOP_N` / `RECOMMEND_HOT_SIZE` | 默认推荐/热门条数 | `12` / `12` |
| `SIMILARITY_THRESHOLD` | 查重阈值 | `0.6` |
| `SIMILARITY_CANDIDATE_LIMIT` | 查重候选集上限 | `500` |
| `SEED_ENABLED` / `SEED_PASSWORD` | 演示数据开关与初始密码 | `true` / `123456` |
| `LOG_DIR` | 日志目录（logback） | `./logs` |

### 5.2 推荐服务

| 变量 | 作用 | 默认值 |
| --- | --- | --- |
| `RECO_DB_HOST` / `RECO_DB_PORT` | MySQL 地址/端口 | `127.0.0.1` / `3306` |
| `RECO_DB_USER` / `RECO_DB_PASSWORD` / `RECO_DB_NAME` | MySQL 账号/库 | `root` / 空 / `resource_hub` |
| `RECO_WEIGHT_VIEW` / `RECO_WEIGHT_FAVORITE` / `RECO_WEIGHT_DOWNLOAD` | 行为权重 | `1` / `2` / `3` |
| `RECO_MIN_BEHAVIORS` | 低于该物品数视为冷启动 | `2` |
| `RECO_MAX_TOP_N` | 单次最大推荐数 | `50` |
| `RECO_DB_CONNECT_TIMEOUT` | 数据库连接超时（秒） | `3` |
| `RECO_CACHE_TTL_SECONDS` | 相似度矩阵缓存秒数 | `60` |
| `RECO_LOG_LEVEL` | 日志级别 | `INFO` |

### 5.3 前端

| 变量 | 作用 | 默认值 |
| --- | --- | --- |
| `VITE_API_TARGET` | Vite 开发代理目标 | `http://127.0.0.1:8080` |

> Spring Boot 不会自动读取 `.env` 文件，`backend/.env.example`、`recommend-service/.env.example` 只是清单；本地需 `export` 或在 IDE 中配置环境变量，Compose 中通过 `environment` 注入。

## 六、健康检查与启动顺序

| 检查 | 命令 | 期望 |
| --- | --- | --- |
| 后端存活 | `curl -s http://127.0.0.1:8080/api/health` | `{"code":0,"data":{"status":"UP"}}` |
| 后端就绪 | `curl -s http://127.0.0.1:8080/actuator/health` | `{"status":"UP"}` |
| 推荐服务 | `curl -s http://127.0.0.1:8000/health` | `status=UP` 且 `db=ok`；数据库异常时为 `DEGRADED` |
| 容器状态 | `docker compose ps` | 三个服务 `healthy`，web `running` |
| 前端 | 浏览器打开 `http://127.0.0.1:8081` | 登录页正常渲染 |

启动顺序：MySQL → 推荐服务 → 后端 → 前端。推荐服务晚启动不影响后端可用，只会让推荐先走降级。

## 七、日志与问题定位

### 7.1 日志位置

| 位置 | 内容 |
| --- | --- |
| 控制台 | 全部 INFO 及以上日志 |
| `./logs/resource-hub.log`（容器内 `/app/logs`） | 滚动文件，单文件 20MB、保留 14 天、总量上限 500MB，历史文件 `.gz` 压缩 |
| 推荐服务 stdout | `uvicorn` 访问日志 + `recommend` logger（`RECO_LOG_LEVEL` 控制） |
| Docker | `docker compose logs -f backend` / `logs -f recommend` |

### 7.2 traceId 使用

- 每个请求由 `TraceIdFilter` 生成 16 位 traceId，写入 MDC 与响应头 `X-Trace-Id`。
- 日志格式：`时间 级别 [traceId] logger - 消息`。
- 定位步骤：浏览器 Network 找到失败请求 → 复制响应头 `X-Trace-Id` → 在日志中检索该 id：

```bash
grep 'a1b2c3d4e5f60718' logs/resource-hub.log
docker compose logs backend | grep 'a1b2c3d4e5f60718'
```

- 访问日志形如：`POST /api/resources -> 200 (143ms)`，可直接观察到慢接口与状态码。

### 7.3 常见告警关键字

| 关键字 | 含义 | 处理 |
| --- | --- | --- |
| `recommend service unavailable, fallback to hot list` | 推荐服务异常已降级 | 检查推荐容器与 MySQL；属预期告警，不影响主链路 |
| `unexpected error` | 未捕获异常 | 查看堆栈与 traceId，定位具体接口 |
| `删除文件失败` | 磁盘文件删除 IO 异常 | 检查挂载卷权限，数据库记录已删除，文件需手工清理 |
| `health check failed`（Python） | 推荐服务连不上 MySQL | 检查 `RECO_DB_*` 与网络 |

## 八、数据备份与恢复

### 8.1 MySQL 备份

```bash
# 逻辑备份（建议每日）
docker exec reshub-mysql mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" \
  --single-transaction --routines --triggers resource_hub > backup/resource_hub_$(date +%F).sql

# 恢复
docker exec -i reshub-mysql mysql -uroot -p"$MYSQL_ROOT_PASSWORD" resource_hub < backup/resource_hub_2026-12-03.sql
```

`--single-transaction` 保证 InnoDB 表一致性快照，不锁表。

### 8.2 上传文件备份

```bash
# Docker 卷
docker run --rm -v reshub_uploads:/data -v "$PWD/backup":/backup alpine \
  tar czf /backup/uploads_$(date +%F).tar.gz -C /data .

# 本地开发目录
tar czf backup/uploads_$(date +%F).tar.gz -C backend/data uploads
```

**数据库与上传目录必须成对备份**：`resource_item.file_path` 指向文件，只恢复数据库会出现「有记录无文件」。

### 8.3 恢复顺序

1. 停止后端（`docker compose stop backend`）。
2. 恢复 MySQL 数据。
3. 解压上传文件到 `uploads` 卷或 `STORAGE_ROOT`。
4. 启动后端，抽查 3 条资源的下载与统计计数。

## 九、常见问题（FAQ）

### 9.1 编译报 `TypeTag :: UNKNOWN` 或 Lombok 相关错误

JDK 版本过高（23+）与 Lombok 1.18.34 不兼容。确认 `java -version` 为 21，必要时显式设置 `JAVA_HOME`；IDEA 中把 Project SDK 与 Maven Runner JRE 都改为 21。

### 9.2 端口被占用

```bash
lsof -i :8080        # 查看占用进程
SERVER_PORT=8081 mvn spring-boot:run
```

推荐服务同理：`uvicorn app.main:app --port 8001`，并同步设置 `RECOMMEND_BASE_URL`。

### 9.3 推荐服务启动失败或页面一直显示“已降级热门”

- 先确认 `curl http://127.0.0.1:8000/health`，`DEGRADED` 表示连不上 MySQL，检查 `RECO_DB_*`。
- 开发用 H2 时推荐服务无法直连，这是预期行为；不启动推荐服务即可，后端会自动返回热门榜（`fallback-error`）。
- 推荐结果为空也属正常（`fallback-empty`），常见于行为数据不足：`RECO_MIN_BEHAVIORS` 默认 2，用户只有 1 条行为时会被判为冷启动。

### 9.4 跨域失败（CORS）

- 开发环境默认 `CORS_ALLOWED_ORIGINS=*`，通过 `allowedOriginPatterns` 放行；若自行改成固定来源，必须包含前端实际地址（含端口）。
- 生产必须收敛为实际域名，例如 `CORS_ALLOWED_ORIGINS=https://reshub.example.edu.cn`。
- 预检请求 `OPTIONS` 在 `JwtInterceptor` 中直接放行，若仍失败，检查 Nginx 是否透传 `Origin` 与 `Authorization`。

### 9.5 上传报 413 或“不支持的文件类型”

- 413：超过 `UPLOAD_MAX_FILE_SIZE`（默认 200MB）或 `UPLOAD_MAX_REQUEST_SIZE`（500MB）；Nginx 侧还需 `client_max_body_size 500m`（已在 `frontend/nginx.conf` 配置）。
- 类型不支持：扩展名不在 `UPLOAD_ALLOWED_EXT` 白名单内，大小写不敏感但必须完全匹配（如 `pptx` 不能写成 `ppt`）。

### 9.6 H2 数据库文件被锁

报 `Database may be already in use`：说明已有一个后端进程占用 `./data/resourcehub.mv.db`。关闭重复进程，或改用不同路径：

```bash
DB_URL='jdbc:h2:file:./data/resourcehub2;MODE=MySQL;DATABASE_TO_LOWER=TRUE' mvn spring-boot:run
```

### 9.7 前端 `npm run build` 提示 chunk 超过 800KB

构建本身成功（约 5~6 秒），提示来自 `element-plus`（约 949KB）与 `echarts`（约 1.04MB）两个第三方包。若只是部署可忽略；若要优化首屏，可按需引入 Element Plus 组件、把 ECharts 改为按图表类型注册，并在 `vite.config.js` 中配置 `build.rollupOptions.output.manualChunks` 拆分 vendor。若构建报 `JavaScript heap out of memory`，设置 `NODE_OPTIONS=--max-old-space-size=4096` 后重试。

### 9.8 登录后很快失效

token 有效期由 `JWT_EXPIRE_MINUTES` 决定（默认 720 分钟）。修改 `JWT_SECRET` 会使所有已签发 token 立即失效，需要重新登录。

### 9.9 Docker 构建慢或拉取失败

- 后端镜像使用多阶段构建并先 `dependency:go-offline`，首次构建需要下载依赖；配置国内镜像源可加速。
- Apple Silicon 上运行 `mysql:8.0` 正常；若遇平台不匹配，可加 `platform: linux/amd64`。

## 十、发布与回滚流程

1. 合并代码到 `main`，CI 自动执行 `mvn -B test`、推荐服务 `unittest`、前端 `npm ci && npm run build`。
2. 构建镜像：`docker compose build`。
3. 备份数据库与上传目录（见第八节）。
4. `docker compose up -d`。
5. 验证：`/actuator/health`、登录、检索、推荐来源、统计概览。
6. 回滚：切回上一版本镜像 tag 或代码后重新 `up -d`；数据库结构变更需配套回滚脚本，本项目当前无破坏性变更。

## 十一、安全加固清单（生产必做）

| 项 | 要求 |
| --- | --- |
| `JWT_SECRET` | 替换为 ≥32 字节随机串，禁止使用仓库默认值 |
| `CORS_ALLOWED_ORIGINS` | 收敛为实际前端域名，禁止 `*` |
| `SEED_ENABLED` | 生产设为 `false`，演示账号不进入正式库 |
| MySQL | 不使用 root 连接业务；限制 3306 对外暴露 |
| 上传目录 | 不通过 Nginx 直接暴露；仅后端接口可读 |
| HTTPS | Nginx 配置证书，`/api` 全站 HTTPS |
| 日志 | 避免记录完整 token；当前只记录方法、路径、状态码与 traceId |
| 备份 | 数据库与上传目录每日备份并异地保存 |
