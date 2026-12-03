# 学院课程与竞赛资源管理平台 · 技术栈汇总

> 适用版本：v1.0（2026-12）
> 说明：本文档按“分层架构 → 前端 → 后端 → 数据存储 → 推荐服务 → 中间件与工程化 → 部署运维 → 第三方依赖”组织，标注版本、作用与本项目中的真实使用场景，可直接作为论文“系统实现”章节和答辩技术选型说明的参考。

## 一、总体技术架构

```
浏览器
  │  Vue 3 + Vite + Element Plus + ECharts
  ▼
Nginx（生产静态资源 + 反向代理）
  │  /api  JWT Bearer
  ▼
Spring Boot 3.3（Java 21）
  ├─ Spring MVC + Validation           REST 接口与参数校验
  ├─ 自定义 JWT Interceptor + @RequireRole   认证与 RBAC
  ├─ MyBatis-Plus / MyBatis XML        单表 CRUD + 多条件动态 SQL
  ├─ Caffeine                          热门榜/推荐结果本地缓存
  ├─ springdoc-openapi                 Swagger UI 接口文档
  └─ Actuator                          健康检查与运行指标
        │ HTTP（300ms 连接 / 800ms 读取超时）
        ▼
FastAPI + 纯 Python 物品协同过滤（item-based CF）
        │ PyMySQL
        ▼
MySQL 8.0（开发环境可用 H2 文件库零依赖启动）
```

技术选型原则：**课堂技术路线优先（Spring Boot + MyBatis + Vue）、推荐算法可解释、外部依赖可降级、所有环境差异走配置**。

## 二、前端技术

| 技术 | 版本 | 核心作用 | 项目应用场景 |
| --- | --- | --- | --- |
| Vue 3 | 3.5.13 | 渐进式前端框架，组合式 API | 全部页面使用 `<script setup>` 编写 |
| Vue Router | 4.5.0 | 单页应用路由与守卫 | 登录态校验、按角色控制菜单与页面访问 |
| Element Plus | 2.9.1 | Vue 3 组件库 | 表格、表单、弹窗、分页、标签、上传、消息提示 |
| ECharts | 5.5.1 | 数据可视化 | 资源上传趋势、行为趋势、类型占比、课程/竞赛分布 |
| Axios | 1.7.9 | HTTP 客户端 | 统一 `/api` 前缀、JWT 注入、响应解包与 401 跳转 |
| Vite | 6.0.5 | 前端构建与开发服务器 | 热更新、`/api` 代理到 8080、生产打包 |
| Node.js | 20 LTS（构建） | 前端运行时与包管理 | `npm ci`、`npm run build` |
| CSS | 原生 + Scoped CSS | 页面样式 | 浅色后台风格、卡片布局、响应式栅格 |

前端工程约定：

- `src/api/http.js` 统一处理 `{code,message,data}` 响应体，业务代码只拿 `data`。
- `src/utils/dict.js` 统一维护资源类别、角色、审核状态、推荐来源等字典，避免各页面重复写中文映射。
- 路由 `meta.roles` 与后端 `@RequireRole` 双重校验，前端隐藏入口、后端兜底拦截。

## 三、后端技术

| 技术 | 版本 | 核心作用 | 项目应用场景 |
| --- | --- | --- | --- |
| Java | 21（LTS） | 后端语言与运行时 | 全部后端代码；使用 record、var、switch 等现代语法 |
| Spring Boot | 3.3.5 | 应用框架与自动装配 | 启动、配置绑定、MVC、事务、文件上传 |
| Spring MVC | 6.1.x | REST 控制器 | 全部 `/api/**` 接口 |
| Spring Validation | Jakarta Validation | 参数校验 | DTO 上的 `@NotBlank`、`@Size`、`@Pattern`，统一异常返回 400 |
| Spring Security Crypto | 6.3.x | 密码哈希 | BCrypt 加密存储用户密码，登录时 `matches` 校验 |
| MyBatis-Plus | 3.5.9 | ORM 增强 | 单表 CRUD、分页插件、Lambda 条件构造器 |
| MyBatis | 3.5.x | SQL 映射 | `ResourceSearchMapper.xml` 用 `<where>/<if>` 实现多条件检索 |
| JJWT | 0.12.6 | JWT 签发与解析 | 登录签发 token，拦截器解析用户与角色 |
| Caffeine | 3.x（Boot 管理） | 本地缓存 | 热门榜 60s、用户推荐 30s；行为变化立即失效 |
| springdoc-openapi | 2.6.0 | OpenAPI 3 文档 | `/swagger-ui.html` 在线调试全部接口 |
| Spring Boot Actuator | 3.3.5 | 运维端点 | `/actuator/health`、`/actuator/info` 供容器健康检查（生产不暴露 metrics 明细） |
| Lombok | 1.18.34 | 样板代码生成 | `@Data`、`@RequiredArgsConstructor`、`@Slf4j` |
| Logback | 1.5.x | 日志框架 | 控制台 + 按天/大小滚动文件，日志自带 traceId |
| JUnit 5 | 5.10.x | 单元/集成测试 | 相似度算法单测 + MockMvc 主链路集成测试 |
| Maven | 3.9.10 | 构建与依赖管理 | 编译、测试、打包可执行 Jar |

后端工程约定：

- 分层：`controller → service → mapper → entity`，入参使用 `dto` 包中的 record，实体不直接接收外部参数。
- 统一返回 `ApiResult<T>`，统一异常 `GlobalExceptionHandler`，业务异常 `BizException` 带错误码。
- 鉴权：`JwtInterceptor` + `UserContext`（ThreadLocal）+ 方法/类级 `@RequireRole`。
- 存储：`StorageService` 接口 + `LocalStorageService` 实现，按“类型/年月/UUID”落盘，便于替换 MinIO/OSS。
- 配置：数据库、JWT、存储目录、超时、阈值、CORS 全部走环境变量，无硬编码地址和密码。

## 四、数据存储

| 技术 | 版本 | 核心作用 | 项目应用场景 |
| --- | --- | --- | --- |
| MySQL | 8.0 | 关系型数据库（生产） | 12 张业务表，utf8mb4，InnoDB，联合索引优化检索 |
| H2 Database | 2.2.x | 嵌入式数据库（开发/测试） | 文件模式零依赖启动；测试使用内存模式 |
| HikariCP | 5.x | 数据库连接池 | Spring Boot 默认连接池 |
| SQL 脚本 | — | 建表与初始化 | `backend/src/main/resources/schema.sql`（H2）、`backend/sql/mysql-schema.sql`（MySQL） |

核心数据表：`specialty`、`course`、`chapter`、`course_offering`、`competition_category`、`sys_user`、`resource_item`、`resource_audit`、`external_link`、`user_behavior`、`favorite`、`link_favorite`。

设计要点：

- 教学资源与竞赛资料共用 `resource_item`，用 `type` 区分，审核、上下架、统计、推荐复用同一套逻辑。
- `user_behavior` 记录 VIEW / FAVORITE / DOWNLOAD，是协同过滤的唯一数据源。
- `favorite`、`link_favorite` 建唯一索引，保证同一用户对同一对象只收藏一次。
- 关键索引：`(type,audit_status,shelf_status)`、`course_id`、`chapter_id`、`competition_category_id`、`(user_id,resource_id)`、`created_at`。

## 五、推荐服务（Python）

| 技术 | 版本 | 核心作用 | 项目应用场景 |
| --- | --- | --- | --- |
| Python | 3.10+（镜像 3.12） | 推荐服务语言 | 矩阵构建、相似度计算、接口服务 |
| FastAPI | 0.115.6 | 异步 Web 框架 | `/recommend`、`/similar/{id}`、`/popular`、`/health`、`/stats` |
| Uvicorn | 0.34.0 | ASGI 服务器 | 启动推荐服务，默认 8000 端口 |
| Pydantic | 2.10.4 | 请求体校验 | `user_id >= 1`、`top_n` 范围限制 |
| PyMySQL | 1.1.1 | MySQL 驱动 | 读取 `user_behavior` 与 `resource_item` |
| unittest | 标准库 | 单元测试 | 7 个不依赖数据库的算法用例 |

算法实现：

1. 读取“已审核且已上架”资源的行为记录。
2. 按 VIEW=1、FAVORITE=2、DOWNLOAD=3 加权，构建用户-物品矩阵。
3. 计算 item-item 余弦相似度，得到物品相似度矩阵。
4. 对目标用户看过的物品，加权汇总相似物品得分，过滤已看过物品并归一化。
5. 相似度矩阵带 60s TTL 缓存；行为过少返回 `cold`，由 Java 端降级热门。
6. Java 端 300ms 连接 / 800ms 读取超时，异常、超时、空结果分别标记 `fallback-error`、`fallback-empty`，页面不白屏。

## 六、中间件与工程化组件

| 组件 | 版本 | 核心作用 | 项目应用场景 |
| --- | --- | --- | --- |
| Nginx | 1.27 | 静态资源与反向代理 | 生产环境托管前端 dist，转发 `/api` 与 `/actuator` |
| Docker | 24+ | 容器化 | 后端、前端、推荐服务分别构建镜像 |
| Docker Compose | v2 | 多服务编排 | 一键启动 MySQL + 推荐 + 后端 + 前端，含健康检查与数据卷 |
| GitHub Actions | — | 持续集成 | 后端 `mvn test`、推荐服务 `unittest`、前端 `npm run build` |
| Logback + MDC | — | 结构化日志 | 每请求 traceId，响应头 `X-Trace-Id`，日志按天滚动压缩 |
| springdoc Swagger UI | 2.6.0 | 接口文档与调试 | 答辩现场直接调接口，支持 Bearer 授权 |
| Caffeine | 3.x | 进程内缓存 | 热门榜、用户推荐结果缓存与主动失效 |

## 七、开发工具

| 工具 | 用途 |
| --- | --- |
| IntelliJ IDEA / VS Code | Java、Vue、Python 开发 |
| Maven 3.9 | 后端依赖管理与构建 |
| npm 10 / Node 20 | 前端依赖管理与构建 |
| Python venv + pip | 推荐服务虚拟环境 |
| Git + GitHub | 版本控制、远程仓库、CI |
| H2 Console / MySQL Workbench | 数据库调试 |
| Postman / Swagger UI | 接口联调 |
| draw.io / Mermaid | 架构图、ER 图、时序图 |

## 八、部署运维方案

### 8.1 开发环境

- 后端：H2 文件库，`mvn spring-boot:run`，自动建表并写入演示数据。
- 推荐服务：本地 venv + Uvicorn；不启动时后端自动降级热门榜。
- 前端：Vite dev server，`/api` 代理到 `127.0.0.1:8080`。

### 8.2 生产环境（Docker Compose）

| 服务 | 端口 | 说明 |
| --- | --- | --- |
| `web` | 8081 → 80 | Nginx + 前端静态资源 |
| `backend` | 8080 | Spring Boot，连接 MySQL 与推荐服务 |
| `recommend` | 8000 | FastAPI 推荐服务 |
| `mysql` | 3306 | MySQL 8.0，初始化脚本自动建表 |

关键运维配置：

- `JWT_SECRET`、`MYSQL_ROOT_PASSWORD`、`CORS_ALLOWED_ORIGINS` 必须通过环境变量覆盖默认值。
- 上传文件挂载独立数据卷 `uploads`，MySQL 数据挂载 `mysql-data`。
- 后端与推荐服务均配置健康检查；后端暴露 `/actuator/health`。
- 日志输出到容器内 `./logs`，生产可对接 ELK/Loki。

### 8.3 关键环境变量

| 变量 | 作用 | 默认 |
| --- | --- | --- |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` / `DB_DRIVER` | 数据源 | H2 文件库 |
| `SQL_INIT_MODE` | 是否执行建表脚本 | `always`（MySQL 生产设 `never`） |
| `STORAGE_ROOT` | 上传文件目录 | `./data/uploads` |
| `UPLOAD_ALLOWED_EXT` | 扩展名白名单 | ppt/pdf/zip/mp4/md… |
| `JWT_SECRET` / `JWT_EXPIRE_MINUTES` | 令牌密钥与有效期 | 开发密钥 / 720 分钟 |
| `SIMILARITY_THRESHOLD` | 疑似重复阈值 | 0.6 |
| `RECOMMEND_BASE_URL` | 推荐服务地址 | `http://127.0.0.1:8000` |
| `RECOMMEND_CONNECT_TIMEOUT_MS` / `READ_TIMEOUT_MS` | 推荐调用超时 | 300 / 800 |
| `CACHE_HOT_SECONDS` / `CACHE_RECOMMEND_SECONDS` | 本地缓存时长 | 60 / 30 |
| `CORS_ALLOWED_ORIGINS` | 允许跨域来源 | `*` |
| `RECO_CACHE_TTL_SECONDS` | 相似度矩阵缓存 | 60 |
| `SEED_ENABLED` / `SEED_PASSWORD` | 演示数据与初始密码 | true / 123456 |

## 九、第三方依赖清单

### 9.1 后端（Maven）

`spring-boot-starter-web`、`spring-boot-starter-validation`、`spring-boot-starter-actuator`、`spring-boot-starter-test`、`mybatis-plus-spring-boot3-starter`、`mybatis-plus-jsqlparser`、`spring-security-crypto`、`mysql-connector-j`、`h2`、`jjwt-api/impl/jackson`、`springdoc-openapi-starter-webmvc-ui`、`caffeine`、`lombok`。

### 9.2 前端（npm）

`vue`、`vue-router`、`element-plus`、`echarts`、`axios`；开发依赖 `vite`、`@vitejs/plugin-vue`。

### 9.3 推荐服务（pip）

`fastapi`、`uvicorn[standard]`、`pydantic`、`pymysql`。

## 十、技术选型说明（答辩口径）

1. **为什么 Spring Boot + MyBatis-Plus**：课程主线技术，分层清晰；单表 CRUD 用 MyBatis-Plus 提效，复杂多条件检索保留 XML 动态 SQL，兼顾开发效率与 SQL 可控性。
2. **为什么推荐服务独立为 Python**：推荐算法与 Web 主业务解耦，Python 迭代算法更快；通过 HTTP 调用并设置短超时，故障不影响主链路。
3. **为什么用物品协同过滤**：学院资源数量有限、用户行为稀疏，item-based CF 比 user-based 更稳定，且能解释“看过相似资源的人还看了什么”。
4. **为什么保留降级**：推荐是增强能力而非核心链路，超时/异常/冷启动统一回落热门榜，保证可用性。
5. **为什么开发用 H2、生产用 MySQL**：降低演示与评审环境搭建成本，同时通过环境变量切换，代码零改动。
6. **为什么引入 Caffeine 而不是 Redis**：当前单机部署、数据量小，进程内缓存足够；接口已抽象，后续可平滑替换为 Redis。
