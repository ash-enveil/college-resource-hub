# 项目源码说明

> 说明：本文件描述**答辩交付包**的构成，路径相对交付包根目录 `答辩材料-学院课程与竞赛资源管理平台/`；
> 仓库内的代码结构、构建与启动请看根目录 [README.md](../../README.md)。

> 源码目录：`05_项目源码/学院课程与竞赛资源管理平台/`（git 仓库，保留提交历史，代码优化已提交并同步到 GitHub）
> 压缩包：`项目源码.zip`（137 个文件，优化前快照，解压后根目录为 `学院课程与竞赛资源管理平台/`）
> 代码版本：`backend` 0.1.0、`frontend` 0.1.0、`recommend-service` 1.0.0
> 远程仓库：`https://github.com/ash-enveil/college-resource-hub`（私有）

## 一、目录与压缩包

源码以目录形式交付：`学院课程与竞赛资源管理平台/` 即完整仓库，`git log` 可看到提交历史，`git diff` 可看到本次代码优化的全部改动（说明见 `02_代码优化说明.md`）。目录里保留了本机可直接运行的 `node_modules`、`target`、`.venv`。

`项目源码.zip` 是优化前的干净快照，供对照或另行分发，排除了以下可再生或不应交付的内容，解压后按 README 执行 `npm ci` / `mvn package` 即可还原：

| 排除项 | 原因 |
| --- | --- |
| `node_modules/`、`dist/` | `npm ci` 可还原 |
| `target/` | `mvn package` 可还原 |
| `.venv/` | `pip install -r requirements.txt` 可还原 |
| `data/`、`logs/` | 运行时生成的资源文件与日志，含本机路径 |
| `.git/`、`.env` | 版本库内部数据与本地密钥；`.env.example` 保留 |

保留的关键文件：`backend/pom.xml`、`frontend/package-lock.json`（保证依赖可复现）、`docker-compose.yml`、`.github/workflows/ci.yml`、`docs/` 全部文档。

## 二、目录结构

```text
学院课程与竞赛资源管理平台/
├── backend/                    Spring Boot 3.3.5 + MyBatis-Plus 3.5.9，JDK 21
│   ├── src/main/java/com/college/reshub/
│   │   ├── common/              ApiResult、BizException、GlobalExceptionHandler、Enums、TextUtils、Statuses
│   │   ├── config/              WebMvc/CORS、分页插件、AppProperties、OpenAPI、TraceIdFilter
│   │   ├── security/            JwtUtil、JwtInterceptor、@RequireRole、UserContext
│   │   ├── dto/                 入参 record（CatalogForms、ResourceUpdateForm、LinkForm 等）
│   │   ├── entity/ mapper/      12 张表实体与 Mapper（含 XML 动态 SQL）
│   │   ├── service/             Resource/Storage/Similarity/Recommend/Stats/Link/User/Catalog…
│   │   ├── controller/          Auth/Catalog/Resource/Competition/Link/Admin/User/Health
│   │   └── init/                DataInitializer（演示数据）
│   ├── src/main/resources/      application.yml、schema.sql、logback-spring.xml、mapper/*.xml
│   ├── src/test/java/           12 个集成测试 + 4 个相似度单元测试
│   ├── sql/mysql-schema.sql     MySQL 8.0 建表脚本
│   └── Dockerfile
├── frontend/                   Vue 3.5 + Vite 6 + Element Plus 2.9 + ECharts 5
│   ├── src/api/http.js         统一前缀、token 注入、响应解包、401 跳转
│   ├── src/router/index.js     11 条业务路由 + 角色守卫 + 404
│   ├── src/views/              14 个页面组件
│   └── nginx.conf / Dockerfile
├── recommend-service/          FastAPI + 纯 Python item-CF
│   ├── app/cf.py               矩阵构建、物品余弦、加权打分、热门兜底、TTL 缓存
│   ├── app/main.py             /recommend、/similar/{id}、/popular、/health、/stats
│   ├── tests/test_cf.py        7 个算法测试
│   └── eval/evaluate.py        留一法离线评估（对比热门基线）
├── docs/                       需求、设计、数据库、接口、测试、部署、技术栈、答辩问答
├── scripts/dev.sh              本地一键启动
├── docker-compose.yml          mysql + recommend + backend + web
├── .github/workflows/ci.yml    后端测试 / 推荐测试 / 前端构建
└── README.md                   架构、目录、启动、测试、部署总览
```

## 三、构建与验证命令

以下命令均在本机（macOS arm64，JDK 21.0.6，Node 20，Python 3.12）执行通过。

```bash
# 后端：编译 + 16 个测试（12 集成 + 4 相似度）
cd backend && JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home mvn clean package
# 期望：Tests run: 16, Failures: 0, Errors: 0 — BUILD SUCCESS

# 前端：按锁文件安装并构建
cd frontend && npm ci && npm run build
# 期望：✓ built，dist/ 生成，无 chunk 告警

# 推荐服务：算法测试
cd recommend-service && /opt/homebrew/bin/python3.12 -m unittest discover -s tests -v
# 期望：Ran 7 tests — OK

# 离线评估（可选，需要行为数据）
cd recommend-service && python3 -m eval.evaluate --k 5
```

> Python 版本提示：本机 3.14 装不上 `pydantic-core`，必须用 3.12 建虚拟环境；CI 已固定 3.12。

## 四、运行方式

| 方式 | 命令 | 适用场景 |
| --- | --- | --- |
| 本地 H2 | `cd backend && mvn spring-boot:run` | 答辩现场最稳，无需 MySQL |
| 前端预览 | `cd frontend && npm run preview -- --port 4173` | 接近生产形态 |
| 全栈容器 | `docker compose up -d --build` | 演示 MySQL + 推荐服务完整链路 |

演示账号、端口与验证命令见 `04_演示材料/02_演示账号与启动说明.md`（交付包内）。

## 五、代码优化

本次在不改业务逻辑、接口契约与返回结果的前提下做了可读性、性能、健壮性优化，改动 28 个文件 + 新增 2 个工具类（`TextUtils`、`Statuses`），未新增任何依赖。逐项清单、性能实测与验证证据见 `docs/code-optimization.md`，要点：

- 统计概览接口由 13 次 SQL 合并为 6 次，实测耗时下降约 40%。
- 相似推荐对候选只向量化一次，打分结果逐位一致。
- 推荐服务相似度矩阵预建索引，`item_similarity` 快约 1.45 倍，输出完全相同。
- 后端 16 个测试、推荐服务 7 个测试、前端构建全部通过；另用 99 条请求对「原始 jar vs 优化后 jar」逐字节比对，响应体 diff 为 0 行。

## 六、源码与文档对照

| 想了解 | 看哪里 |
| --- | --- |
| 需求条目与验收标准 | `docs/requirements.md` |
| 架构、模块职责、算法设计 | `docs/design.md` |
| 表结构与字段说明 | `docs/database.md` |
| 每个接口的入参出参与错误码 | `docs/api.md` |
| 版本、依赖、选型理由 | `docs/tech-stack.md` |
| 测试用例、缺陷记录、离线评估 | `docs/test-report.md` |
| 环境变量、Compose、Nginx、CI | `docs/deployment.md` |
| 论文结构 | `docs/thesis-outline.md` |
| 本次代码改了哪些地方、怎么验证的 | `docs/code-optimization.md` |
| 可能被追问的问题 | `docs/defense-qa.md` |

## 七、已知边界

1. 相似度为字面匹配（标题字符二元组 + 标签 Jaccard），不做语义理解。
2. 推荐为全量在线计算 + 60 秒模型缓存，未做离线矩阵与分布式计算。
3. 文件存本地磁盘（`StorageService` 抽象已就绪，换 OSS 只需新增实现类）。
4. 未做压力测试与并发性能基准，测试报告已注明该范围。
