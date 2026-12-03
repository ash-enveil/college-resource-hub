# 学院课程与竞赛资源管理平台

面向学院内部的教学资源与竞赛备赛资料统一管理平台。后端 Spring Boot 3.3 + MyBatis-Plus 负责课程目录、资源审核、检索、统计与权限；Python FastAPI 负责基于行为的物品协同过滤推荐；前端 Vue 3 + Element Plus + ECharts 提供检索、上传、审核与统计界面。

> 文档版本：v1.0（2026-12）｜适用代码版本：`backend` 0.1.0、`frontend` 0.1.0、`recommend-service` 1.0.0

项目已完成登录鉴权、资源上传-审核-上架全链路、外链审核、相似度查重、个性化推荐（含降级）、统计分析与用户管理，配套单元测试、集成测试、Docker Compose 部署与 GitHub Actions 持续集成。

## 一、功能清单

| 模块 | 已实现功能 |
| --- | --- |
| 1. 课程信息管理 | 专业方向、课程、章节、学期开课四级目录 CRUD；竞赛分类 CRUD；章节资源地图（章节覆盖率、缺口章节、未归章节资源）；删除前置校验（有课程/章节/资源时禁止删） |
| 2. 教学资源管理 | 教师/管理员单文件与批量上传；关联课程与章节；版本、标签、说明、外部链接；元数据修改；删除（连带清理收藏、行为、审核日志与磁盘文件）；审核通过/驳回；上架/下架 |
| 3. 学科竞赛资料管理 | 竞赛分类维护；`type=COMPETITION` 资料上传；竞赛备赛专区按分类聚合（资料数、浏览、下载、类别分布） |
| 4. 外部学习链接管理 | 教师/学生提交（只存标题、标签、URL，不抓取第三方内容）；学生待审、教师/管理员直接通过；管理员复审；收藏；删除自己提交的链接 |
| 5. 资源审核与相似度提示 | 资源与外链统一审核；标题字符二元组余弦（0.65）+ 标签 Jaccard（0.35），阈值 0.6；审核页查重、上传前查重；只提示不自动处理 |
| 6. 检索浏览与 AI 推荐 | 类型/类别/课程/章节/竞赛/关键词多条件分页检索；详情、浏览、下载、收藏；Python item-CF 推荐；结果缓存、冷启动与异常降级热门榜 |
| 7. 统计管理 | 概览 15 项指标；近 N 天上传/行为趋势；按课程、按竞赛统计；热门榜；低活跃清单及 CSV 导出 |
| 用户管理 | 管理员增删改用户、重置密码、启停用；至少保留一个启用管理员、不能删自己 |
| 个人中心 | 个人资料、修改密码、资源收藏、链接收藏、我上传的资源、浏览下载历史 |

## 二、系统架构

```mermaid
flowchart LR
    U["浏览器<br/>Vue 3 + Element Plus + ECharts"] -->|"/api + JWT Bearer"| N["Nginx / Vite 代理"]
    N --> S["Spring Boot 3.3<br/>JWT 拦截器 + RBAC"]
    S --> C["Controller 层<br/>Auth/Catalog/Resource/Competition/Link/Admin/User"]
    C --> SV["Service 层<br/>Resource/Similarity/Recommend/Stats/Link/User/Catalog"]
    SV --> M["MyBatis-Plus + XML 动态 SQL"]
    M --> DB[("H2（开发）/ MySQL 8.0（生产）")]
    SV --> FS[("本地磁盘<br/>data/uploads")]
    SV --> CA["Caffeine 缓存<br/>热门 60s / 推荐 30s"]
    SV -->|"HTTP 300ms/800ms 超时"| PY["FastAPI item-CF<br/>读 user_behavior"]
    PY --> DB
    SV -.->|"超时 / 异常 / 空结果 / 冷启动"| HOT["热门榜兜底<br/>source=fallback-*"]
```

关键设计：

- **统一资源模型**：教学资源与竞赛资料共用 `resource_item`，用 `type` 区分归属，审核、上下架、统计、推荐、行为记录只写一套逻辑。
- **审核与上下架分离**：`audit_status` 管合规，`shelf_status` 管展示；已通过资源被修改后强制回到 `PENDING` 并下架，防止绕过审核。
- **推荐可解释、可降级**：响应带 `source`（`cf` / `cf-cache` / `cold-start-hot` / `fallback-empty` / `fallback-error`）、`costMs` 与物品得分；推荐服务停止时页面照常显示热门榜。
- **查重只提示**：输出相似度与依据，由管理员人工确认，不自动合并或删除。
- **配置全外置**：数据库、JWT、存储目录、超时、阈值、权重、缓存、CORS、种子数据均走环境变量。

## 三、目录结构

```text
backend/                                  Spring Boot 3.3 + MyBatis-Plus
  src/main/java/com/college/reshub/
    common/                               统一返回 ApiResult、BizException、全局异常、Enums、TextUtils、Statuses
    config/                               WebMvc/CORS、MyBatis-Plus 分页、AppProperties、OpenAPI、TraceIdFilter
    security/                             JwtUtil、JwtInterceptor、@RequireRole、UserContext、LoginUser
    dto/                                  CatalogForms、ResourceUpdateForm、LinkForm、AuditForm、UserForms
    entity/ mapper/                       12 张表的实体与 Mapper
    service/                              ResourceService、StorageService + LocalStorageService、
                                          SimilarityService、RecommendService、RecommendCache、
                                          StatsService、LinkService、CompetitionService、CatalogService、
                                          UserService、AuthService、ResourceQuery/ResourceForm
    controller/                           Auth、Catalog、Resource、Competition、Link、Admin、User、Health
    init/DataInitializer                  首次启动写入演示数据
  src/main/resources/
    application.yml                       数据源与 app.* 配置（全部可用环境变量覆盖）
    schema.sql                            H2 建表脚本（自动执行）
    logback-spring.xml                    控制台 + 滚动文件日志（含 traceId）
    mapper/ResourceSearchMapper.xml       多条件检索动态 SQL（<where> + <if> + #{}）
  src/test/java/com/college/reshub/
    ApiIntegrationTest.java               12 个 MockMvc 集成测试
    service/SimilarityServiceTest.java    4 个相似度单元测试
  sql/mysql-schema.sql                    MySQL 8.0 建表脚本
  Dockerfile                              多阶段构建（Maven + JRE 21）
recommend-service/                        FastAPI + 纯 Python item-CF
  app/config.py                           数据库、权重、冷启动阈值、缓存 TTL（环境变量）
  app/cf.py                               用户-物品矩阵、物品余弦、加权打分、热门兜底
  app/main.py                             /recommend、/similar/{id}、/popular、/health、/stats
  tests/test_cf.py                        7 个不依赖数据库的算法测试
frontend/                                 Vue 3 + Vite + Element Plus + ECharts
  src/api/http.js                         统一 /api 前缀、注入 token、解包 {code,message,data}、401 跳登录
  src/router/index.js                     路由与角色守卫
  src/utils/dict.js                       与后端 Enums 对齐的字典与标签映射
  src/utils/format.js                     时间/大小格式化、带 token 的 Blob 下载
  src/views/                              Login、Layout、ResourceList、ResourceDetail、
                                          CompetitionZone、CourseMap、Links、Favorites、
                                          Upload、Audit、Stats、Catalog、Users、NotFound
  vite.config.js / nginx.conf / Dockerfile
docs/                                     毕设文档：requirements/design/api 等 + defense/ 交付包说明 + code-optimization.md（见第九节）
scripts/dev.sh                            本地一键启动脚本
docker-compose.yml                        mysql + recommend + backend + web 四容器编排
.github/workflows/ci.yml                  后端测试、推荐测试、前端构建三个 job
```

> 前端共 11 条业务路由：资源检索、资源详情、竞赛专区、章节地图、学习链接、个人中心、资源上传（TEACHER/ADMIN）、资源审核（ADMIN）、统计分析（ADMIN）、课程目录（ADMIN/TEACHER）、用户管理（ADMIN），另有登录页与 404 页。

## 四、快速启动

环境要求：JDK 21（**不要用 JDK 23+ 跑 Lombok**）、Maven 3.9+、Node 18+、Python 3.10+（推荐服务可选）。

### 4.1 本地开发（H2，零依赖）

```bash
# 1) 后端：默认 H2 文件库，首次启动自动建表 + 写演示数据
cd backend
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home mvn spring-boot:run
# http://127.0.0.1:8080/api/health
# http://127.0.0.1:8080/swagger-ui.html

# 2) 推荐服务（可选，需要 MySQL；不启动时后端自动降级热门榜）
cd recommend-service
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
export RECO_DB_HOST=127.0.0.1 RECO_DB_USER=root RECO_DB_PASSWORD=your-password RECO_DB_NAME=resource_hub
uvicorn app.main:app --port 8000

# 3) 前端
cd frontend
npm install
npm run dev        # http://127.0.0.1:5173，/api 代理到 8080
```

也可以直接运行 `bash scripts/dev.sh` 并行启动三端。

### 4.2 Docker Compose 一键部署

```bash
cp .env.example .env         # 修改 MYSQL_ROOT_PASSWORD、JWT_SECRET、CORS_ALLOWED_ORIGINS
docker compose up -d --build
docker compose ps
```

| 服务 | 地址 |
| --- | --- |
| 前端（Nginx） | http://127.0.0.1:8081 |
| 后端 API | http://127.0.0.1:8080 |
| Swagger | http://127.0.0.1:8080/swagger-ui.html |
| 推荐服务 | http://127.0.0.1:8000/health |
| MySQL | 127.0.0.1:3306（容器内 `mysql:3306`） |

### 4.3 切换 MySQL（本地非容器）

```bash
mysql -uroot -p < backend/sql/mysql-schema.sql
export DB_URL='jdbc:mysql://127.0.0.1:3306/resource_hub?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
export DB_USERNAME=root DB_PASSWORD=your-password DB_DRIVER=com.mysql.cj.jdbc.Driver
export SQL_INIT_MODE=never
```

## 五、演示账号

| 用户名 | 角色 | 密码 |
| --- | --- | --- |
| `admin` | 管理员 | 由 `SEED_PASSWORD` 控制，默认 `123456` |
| `teacher` / `teacher2` | 教师 | 同上 |
| `student` / `student2` / `student3` / `student4` | 学生 | 同上 |

## 六、接口清单摘要

统一返回 `{code, message, data}`，认证头 `Authorization: Bearer <token>`。完整参数与示例见 [docs/api.md](docs/api.md)。

| 模块 | 方法与路径 | 权限 |
| --- | --- | --- |
| 认证 | `POST /api/auth/login`、`GET /api/auth/me` | 公开 / 登录 |
| 课程目录 | `/api/catalog/specialties`、`/courses`、`/courses/{courseId}/chapters`、`/courses/{courseId}/map`、`/chapters`、`/offerings`、`/competitions` | 读：登录；写：ADMIN（章节与竞赛分类允许 TEACHER） |
| 资源检索 | `GET /api/resources`、`GET /api/resources/{id}` | 登录 |
| 资源交互 | `POST /api/resources/{id}/view`、`/favorite`、`GET /api/resources/{id}/download` | 登录 |
| 资源上传维护 | `POST /api/resources`、`POST /api/resources/batch`、`PUT/DELETE /api/resources/{id}` | TEACHER/ADMIN |
| 上传前查重 | `GET /api/resources/similar-hint` | TEACHER/ADMIN |
| 推荐 | `GET /api/recommend?topN=12` | 登录 |
| 竞赛专区 | `GET /api/competitions`、`GET /api/competitions/{id}` | 登录 |
| 外部链接 | `GET/POST /api/links`、`GET /api/links/mine`、`POST /api/links/{id}/favorite`、`DELETE /api/links/{id}` | 登录 |
| 资源审核 | `GET /api/admin/resources`、`POST /{id}/audit`、`POST /{id}/shelf`、`GET /{id}/similar` | ADMIN |
| 外链审核 | `GET /api/admin/links`、`POST /{id}/audit`、`DELETE /{id}` | ADMIN |
| 统计 | `GET /api/admin/stats/overview`、`/trend`、`/behavior`、`/by-course`、`/by-competition`、`/top`、`/low-activity`、`/low-activity/export` | ADMIN |
| 用户管理 | `GET/POST /api/admin/users`、`PUT/DELETE /{id}`、`POST /{id}/reset-password` | ADMIN |
| 个人中心 | `GET/PUT /api/me`、`PUT /api/me/password`、`/favorites/resources`、`/favorites/links`、`/uploads`、`/history` | 登录 |
| 健康检查 | `GET /api/health`、`GET /actuator/health` | 公开 |

## 七、测试

```bash
# 后端：集成测试 12 个 + 相似度单元测试 4 个（共 16 个）
cd backend
mvn -B test

# 推荐服务：7 个算法测试（pymysql 用桩替代，不依赖数据库）
cd recommend-service
python3 -m unittest discover -s tests -v
```

当前结果（2026-12-03 本机执行，JDK 21.0.6 / Maven 3.9.10）：

| 测试集 | 用例数 | 结果 | 耗时 |
| --- | --- | --- | --- |
| `ApiIntegrationTest` | 9 | 全部通过 | 11.36s |
| `SimilarityServiceTest` | 4 | 全部通过 | 0.017s |
| `recommend-service/tests/test_cf.py` | 7 | 全部通过 | <0.01s |
| 前端构建 `npm run build` | 11 条业务路由 | 通过 | 5.70s（element 949KB、echarts 1036KB 触发 chunk 体积提示） |

覆盖内容：登录鉴权、未登录 401、学生访问管理端 403、上传-审核-上架、外链审核、推荐降级、用户列表脱敏、查重提示、CSV 导出；推荐侧覆盖只推未见物品、不推已看、分数归一化、冷启动、缓存复用、相似物品、模型统计。详细用例与缺陷记录见 [docs/test-report.md](docs/test-report.md)。

## 八、工程化亮点

| 亮点 | 实现 |
| --- | --- |
| 分层与 DTO 隔离 | `controller → service → mapper`，入参用 `dto` 包 record + Jakarta Validation，实体不直接接收请求体 |
| 统一契约 | `ApiResult{code,message,data}` + `GlobalExceptionHandler`（覆盖校验、参数缺失、类型错误、上传超限、方法不支持等）+ `BizException` 带错误码 |
| 认证与授权 | JWT HS256（默认 720 分钟）+ `JwtInterceptor` + `@RequireRole` + `UserContext`；前端路由守卫只做体验层 |
| 安全细节 | BCrypt 密码哈希 + `@JsonIgnore`；文件扩展名白名单、UUID 重命名、路径 `normalize + startsWith` 防穿越；下载必须带 token；外链只允许 http/https |
| 存储抽象 | `StorageService` + `LocalStorageService`，按「类型/年月/UUID」落盘，可平滑替换 MinIO/OSS |
| 缓存 | Caffeine：热门榜 60s、用户推荐 30s；行为变化主动失效 |
| 可观测 | `TraceIdFilter` 生成 traceId（MDC + `X-Trace-Id`）；Logback 20MB 滚动、保留 14 天；Actuator `health/info/metrics` |
| 文档与调试 | springdoc Swagger UI（`/swagger-ui.html`）+ OpenAPI Bearer 配置 |
| 交付 | `docker-compose.yml` 四容器 + 健康检查 + 数据卷；GitHub Actions 三 job |
| 配置外置 | 数据库、JWT、存储、超时、阈值、权重、缓存、CORS、种子数据全部环境变量化 |

## 九、文档索引

| 文档 | 内容 |
| --- | --- |
| [docs/requirements.md](docs/requirements.md) | 需求规格说明书：角色权限、七个模块用例、非功能需求、用例图、需求追踪矩阵 |
| [docs/design.md](docs/design.md) | 系统设计说明书：架构图、技术选型、模块职责、四张时序图、相似度与协同过滤算法、权限/异常/缓存/日志设计 |
| [docs/database.md](docs/database.md) | 数据库设计说明书：ER 图、12 张表字段与索引、枚举字典、典型 SQL |
| [docs/api.md](docs/api.md) | 接口文档：分模块接口、参数、响应示例、错误码、Swagger 调试与 curl 示例 |
| [docs/test-report.md](docs/test-report.md) | 系统测试报告：环境、策略、16+7 用例结果、接口冒烟、缺陷与修复、结论 |
| [docs/deployment.md](docs/deployment.md) | 部署与运维手册：本地/Docker 部署、环境变量、健康检查、日志与 traceId、备份恢复、FAQ |
| [docs/thesis-outline.md](docs/thesis-outline.md) | 毕业论文写作提纲：摘要要点、章节结构、可引用事实、创新点、图表清单 |
| [docs/defense-qa.md](docs/defense-qa.md) | 答辩速查：按真实代码整理的问答，含推荐、缓存、安全、工程化追问 |
| [docs/tech-stack.md](docs/tech-stack.md) | 技术栈汇总（版本、作用、项目落点） |
| [docs/meeting-tech-notes.md](docs/meeting-tech-notes.md) | 往期课程会议的技术线索与引用 |
| [docs/reference-alignment.md](docs/reference-alignment.md) | 桌面参考素材的采纳与取舍 |
| [docs/code-optimization.md](docs/code-optimization.md) | 代码优化记录：逐文件改动清单、性能实测（统计概览 −40.7%、相似度 1.45×）、99+8 条请求逐字节比对、二次检查清单 |
| [docs/defense/source-notes.md](docs/defense/source-notes.md) | 交付包源码说明：目录构成、构建命令、文档对照、已知边界 |
| [docs/defense/materials-index.md](docs/defense/materials-index.md) | 答辩材料包索引：PPT、方案、论文、演示、源码的目录与取用顺序 |

## 十、已知限制

1. 相似度是字面匹配，不理解语义（「机器学习」与「ML」判不出）；改进方向是文本向量模型。
2. 推荐服务每次请求全量读行为表，数据量增大后应改为离线相似度矩阵 + Redis；当前只有行为级断言，没有 Precision@K 等离线评估。
3. 文件存本地磁盘，多实例部署时需换对象存储或共享卷。
4. 统计趋势在 Java 侧按天分组，数据量大时应下推 SQL 并加时间索引。
5. 前端 `element-plus`、`echarts` 单个 chunk 超过 800KB，首屏按需加载还有优化空间。
