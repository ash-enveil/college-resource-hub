# 系统设计说明书

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0（Spring Boot 3.3.5 / Java 21）、`frontend` 0.1.0、`recommend-service` 1.0.0
> 关联文档：[requirements.md](requirements.md)、[database.md](database.md)、[api.md](api.md)、[tech-stack.md](tech-stack.md)

## 一、总体架构

### 1.1 分层架构

```mermaid
flowchart TB
    subgraph Client["表现层"]
        V["Vue 3 + Vite + Element Plus + ECharts<br/>页面 / 路由守卫 / Axios 拦截器"]
    end

    subgraph Gateway["接入层"]
        N["Nginx（生产）<br/>静态资源 + /api 反向代理"]
        F["TraceIdFilter<br/>traceId + X-Trace-Id + 访问日志"]
        I["JwtInterceptor + @RequireRole<br/>401 / 403 拦截"]
    end

    subgraph App["业务层 Spring Boot 3.3"]
        C["Controller<br/>Auth / Catalog / Resource / Competition / Link / Admin / User"]
        S["Service<br/>Auth / Catalog / Resource / Link / Competition / Similarity / Recommend / Stats / User"]
        D["DTO record<br/>CatalogForms / ResourceUpdateForm / LinkForm / AuditForm / UserForms"]
        K["缓存 RecommendCache<br/>Caffeine"]
        ST["存储抽象 StorageService<br/>LocalStorageService"]
    end

    subgraph Data["数据访问层"]
        MP["MyBatis-Plus Mapper<br/>单表 CRUD + 分页插件"]
        XML["ResourceSearchMapper.xml<br/>多条件动态 SQL"]
    end

    subgraph Store["数据与算法层"]
        DB[("H2（开发/测试）<br/>MySQL 8.0（生产）")]
        FS[("本地磁盘<br/>data/uploads")]
        PY["FastAPI 推荐服务<br/>item-based CF"]
    end

    V --> N --> F --> I --> C
    C --> D
    C --> S
    S --> K
    S --> ST --> FS
    S --> MP --> DB
    S --> XML --> DB
    S -- "HTTP POST /recommend<br/>300ms / 800ms 超时" --> PY
    PY -- "PyMySQL 只读" --> DB
```

设计要点：

1. **主链路与算法链路分离**：业务请求只依赖 Java 服务；推荐通过 HTTP 调用 Python，超时与异常都在 `RecommendService` 内部消化，不进入数据库事务。
2. **数据访问双通道**：单表增删改查用 MyBatis-Plus 省样板代码，多条件检索与关键词模糊查询保留 `ResourceSearchMapper.xml` 手写动态 SQL，SQL 可控、可讲解。
3. **横切关注点前置**：traceId 在 Filter 阶段生成，鉴权在 Interceptor 阶段完成，业务代码不再关心日志串联与角色判断。

### 1.2 运行时视图

| 环境 | 进程 | 端口 | 说明 |
| --- | --- | --- | --- |
| 开发 | Vite dev server | 5173 | `/api` 代理到 8080 |
| 开发 | Spring Boot | 8080 | 默认 H2 文件库，`schema.sql` 自动建表 |
| 开发 | Uvicorn + FastAPI | 8000 | 可选；不启动时后端降级热门 |
| 生产 | Nginx | 80（映射 8081） | 托管 `dist`，转发 `/api`、`/actuator` |
| 生产 | Spring Boot 容器 | 8080 | 连 MySQL 与 `recommend:8000` |
| 生产 | FastAPI 容器 | 8000 | 只读 MySQL 行为表 |
| 生产 | MySQL 8.0 | 3306 | 12 张表，utf8mb4/InnoDB |

## 二、技术选型理由

| 选型 | 理由 | 代价与应对 |
| --- | --- | --- |
| Spring Boot 3.3 + Java 21 | 课程主线技术，LTS 版本；自动装配、配置绑定、事务与文件上传开箱即用 | JDK 需固定 21（Lombok 在更高版本有兼容问题），Dockerfile 与 CI 均锁定 21 |
| Spring MVC + Validation | RESTful 接口直观；DTO 上声明式校验，错误统一由 `GlobalExceptionHandler` 转 400 | 复杂跨字段校验需在 Service 手写（如章节必须属于课程） |
| 自定义 JWT 拦截器（不引 Spring Security 全栈） | 需求只有认证 + 三种角色，引入全栈 Security 会增加配置量；`spring-security-crypto` 只取 BCrypt | 需自行处理 401/403 与线程上下文，已在 `JwtInterceptor`、`UserContext` 中封装 |
| MyBatis-Plus + MyBatis XML | 单表 CRUD 少写样板；多条件检索用 XML `<where>/<if>` 保留 SQL 可读性与 `#{}` 预编译 | 两套写法需要在规范上约束：联表/聚合/动态条件走 XML，其余走 Lambda |
| H2 + MySQL 双数据库 | 评审/演示零依赖启动；生产用 MySQL，切换只改环境变量 | 日期函数差异用 Java 侧分组规避（见第 9 节） |
| Python + FastAPI + 纯 Python CF | 算法迭代快，不依赖第三方推荐库，矩阵计算过程可逐行讲解 | 需要独立进程与数据库连接；用短超时 + 降级隔离风险 |
| Caffeine | 单机部署、数据量小，进程内缓存足够；API 简单，支持主动失效 | 多实例部署时缓存不共享，后续可换 Redis |
| Caffeine + 手写相似度 | 二元组余弦与 Jaccard 全部手写，答辩能讲清每一步 | 只懂字面相似，语义相近但用词不同的标题判不出 |
| Vue 3 + Element Plus + ECharts | 组合式 API 上手快；组件库覆盖表格/表单/弹窗；ECharts 画趋势与占比 | 页面较多时需统一字典与请求封装，已在 `dict.js`、`http.js` 收敛 |
| Docker Compose + GitHub Actions | 一键起四容器；CI 跑后端测试、推荐测试、前端构建 | 首次构建需拉取镜像与依赖，已在 README 说明 |

## 三、模块划分与职责

### 3.1 后端包结构

| 包/类 | 职责 | 关键实现 |
| --- | --- | --- |
| `controller/AuthController` | 登录、当前用户 | `POST /api/auth/login`、`GET /api/auth/me` |
| `controller/CatalogController` | 专业/课程/章节/开课/竞赛分类 | 写操作按角色加 `@RequireRole` |
| `controller/ResourceController` | 检索、详情、上传、批量上传、修改、删除、浏览、收藏、下载、查重提示、推荐 | 下载返回 `ResponseEntity<Resource>` 流 |
| `controller/CompetitionController` | 竞赛备赛专区概览与详情 | 只读聚合 |
| `controller/LinkController` | 外链列表、我提交的、提交、收藏、删除 | 提交后按角色决定状态 |
| `controller/AdminController` | 资源审核、上下架、查重、外链审核、统计 | 类级 `@RequireRole("ADMIN")` |
| `controller/UserController` | 用户管理与个人中心 | 管理员段与 `/me` 段分开注解 |
| `controller/HealthController` | `/api/health` 轻量探活 | 与 Actuator 互补 |
| `service/AuthService` | 校验密码与账号状态，签发 JWT | 停用账号 403 |
| `service/CatalogService` | 目录主数据、章节资源地图、删除前置校验 | 删除前统计子表数量；`courseMap` 计算覆盖率与缺口 |
| `service/ResourceService` | 资源全生命周期 | 上传落盘、审核、上下架、计数、行为记录、缓存失效 |
| `service/StorageService` / `LocalStorageService` | 文件存储抽象与本地实现 | 白名单、UUID、按类型/年月分目录、路径校验 |
| `service/SimilarityService` | 标题+标签相似度 | 二元组余弦 0.65 + 标签 Jaccard 0.35 |
| `service/RecommendService` | 调 Python 推荐、映射资源、降级热门 | `RestClient` + 超时 + `source` 标记 |
| `service/RecommendCache` | 热门榜与用户推荐缓存 | Caffeine，行为变化主动失效 |
| `service/StatsService` | 概览、趋势、分布、热门、低活跃、CSV | 活跃度 `浏览 + 下载×3 + 收藏×2` |
| `service/LinkService` | 外链提交、审核、收藏、删除 | URL 协议校验，角色决定初始状态 |
| `service/UserService` | 账号管理与个人中心 | BCrypt、最后一个管理员保护 |
| `common/*` | 统一返回、业务异常、全局异常、枚举 | `ApiResult`、`BizException`、`Enums` |
| `security/*` | JWT 工具、拦截器、角色注解、线程上下文 | `JwtUtil`、`JwtInterceptor`、`@RequireRole`、`UserContext` |
| `config/*` | MVC、CORS、MyBatis-Plus、OpenAPI、配置绑定、traceId | `WebConfig`、`AppProperties`、`TraceIdFilter` |
| `init/DataInitializer` | 首次启动写演示数据 | `SEED_ENABLED`/`SEED_PASSWORD` 控制 |

### 3.2 前端结构

| 文件 | 职责 |
| --- | --- |
| `src/api/http.js` | Axios 实例，`baseURL=/api`，请求注入 Bearer token；响应解包 `{code,message,data}`，401 清理登录态并跳登录 |
| `src/router/index.js` | 路由表 + `beforeEach` 守卫：未登录跳登录、`meta.roles` 不匹配回资源列表 |
| `src/utils/dict.js` | 资源类型、类别、角色、审核/上下架状态、推荐来源、行为类型等字典与标签映射 |
| `src/utils/format.js` | 时间/大小/百分比格式化，`readUser`，带 token 的 blob 下载 `downloadWithToken` |
| `src/views/ResourceList.vue` | 推荐区（来源标签、耗时、换一批）+ 多条件检索 + 收藏/下载 |
| `src/views/ResourceDetail.vue` | 详情、收藏、下载、外部链接、相似资源提示 |
| `src/views/CompetitionZone.vue` | 竞赛专区概览与单个竞赛资料展开 |
| `src/views/CourseMap.vue` | 章节资源地图：章节覆盖率、缺口章节、未归章节资源 |
| `src/views/Links.vue` | 外链列表、我提交的、提交、收藏、删除 |
| `src/views/Favorites.vue` | 个人中心：资料、改密、资源/链接收藏、我上传的、历史 |
| `src/views/Upload.vue` | 单文件/多文件上传，按类型切换课程/竞赛关联，上传前查重 |
| `src/views/Audit.vue` | 资源与外链双页签：状态过滤、通过/驳回、上下架、查重弹窗 |
| `src/views/Stats.vue` | 概览卡片、上传/行为趋势、课程与竞赛分布、热门与低活跃清单 |
| `src/views/Catalog.vue` | 专业、课程、章节、开课、竞赛分类维护（按角色显示操作） |
| `src/views/Users.vue` | 用户增删改、重置密码、启停用 |
| `src/views/Layout.vue` / `Login.vue` / `NotFound.vue` | 布局菜单、登录、404 |

## 四、关键业务流程

### 4.1 登录鉴权

```mermaid
sequenceDiagram
    autonumber
    participant B as 浏览器
    participant F as TraceIdFilter
    participant C as AuthController
    participant S as AuthService
    participant M as SysUserMapper
    participant J as JwtUtil
    participant DB as 数据库

    B->>F: POST /api/auth/login
    F->>F: 生成 traceId，写入 MDC 与 X-Trace-Id
    F->>C: 放行（/api/auth/login 不拦截）
    C->>S: login(username, password)
    S->>M: 按 username 查询
    M->>DB: SELECT * FROM sys_user WHERE username=?
    DB-->>M: 用户记录
    S->>S: passwordEncoder.matches(明文, BCrypt 哈希)
    alt 用户不存在或密码错误
        S-->>C: BizException(401, 用户名或密码错误)
        C-->>B: {code:401, message:"用户名或密码错误"}
    else 账号被停用
        S-->>C: BizException(403, 账号已被停用)
    else 校验通过
        S->>J: create(LoginUser)
        J-->>S: JWT（sub/username/realName/role/specialtyId）
        S-->>C: LoginResult(token, id, username, realName, role, specialtyId)
        C-->>B: {code:0, data:{token, role, ...}}
    end

    B->>F: GET /api/resources（Authorization: Bearer token）
    F->>F: JwtInterceptor 解析 token，UserContext.set
    F->>F: 读取方法/类上的 @RequireRole 校验角色
    F-->>B: 业务数据 / 401 / 403
    F->>F: afterCompletion 清理 ThreadLocal
```

鉴权设计要点：

- token 有效期由 `JWT_EXPIRE_MINUTES` 控制（默认 720 分钟），过期解析抛 `BizException(401)`。
- 白名单只有 `/api/auth/login`、`/api/public/**`、`/api/health`、`/error`。
- 角色注解优先取方法级，其次类级（`AdminController` 用类级 `@RequireRole("ADMIN")`）。
- 拦截器直接写回 `ApiResult` JSON，HTTP 状态码同步为 401/403，前端 `http.js` 据此清理登录态。
- 前端路由守卫只做体验层拦截，不能替代后端校验。

### 4.2 资源上传与审核

```mermaid
sequenceDiagram
    autonumber
    participant T as 教师端
    participant RC as ResourceController
    participant RS as ResourceService
    participant ST as LocalStorageService
    participant DB as 数据库
    participant A as 管理员端
    participant AD as AdminController

    T->>RC: POST /api/resources（multipart）
    RC->>RS: create(file, ResourceForm, LoginUser)
    RS->>RS: 校验类型/类别/标题
    RS->>RS: validateAssociation（课程、章节、竞赛）
    alt 校验失败
        RS-->>T: 400 + 具体原因
    else 校验通过
        RS->>ST: store(file, "TEACHING"/"COMPETITION")
        ST->>ST: 扩展名白名单 → 目录 类型/年-月/UUID.ext
        ST-->>RS: StoredFile(originalName, relativePath, size)
        RS->>DB: INSERT resource_item（PENDING, OFF, 计数 0）
        RS-->>T: resource
    end

    A->>AD: GET /api/admin/resources?auditStatus=PENDING
    AD-->>A: 分页列表
    A->>AD: GET /api/admin/resources/{id}/similar
    AD->>AD: SimilarityService.similarTo(id, limit)
    AD-->>A: [{resourceId, title, score, reason}]

    A->>AD: POST /api/admin/resources/{id}/audit {action:APPROVE, remark}
    AD->>RS: audit(id, action, remark, auditor)
    RS->>DB: UPDATE resource_item SET audit_status=APPROVED
    RS->>DB: INSERT resource_audit（APPROVE + auditor + remark）
    AD-->>A: resource

    A->>AD: POST /api/admin/resources/{id}/shelf?on=true
    AD->>RS: shelf(id, true)
    RS->>RS: 校验 audit_status == APPROVED
    RS->>DB: UPDATE shelf_status=ON
    AD-->>A: resource
```

补充规则：

- 修改已通过资源时，`ResourceService.update` 把状态重置为 `PENDING`、上下架置 `OFF`，防止「先通过再改内容」绕过审核。
- 删除资源时按「收藏 → 行为 → 审核日志 → 磁盘文件 → 主记录」顺序清理。
- 审核与删除都在 `@Transactional` 内，保证状态与日志一致。

### 4.3 推荐调用与降级

```mermaid
sequenceDiagram
    autonumber
    participant B as 浏览器
    participant RC as ResourceController
    participant RS as RecommendService
    participant CA as RecommendCache
    participant PY as FastAPI /recommend
    participant DB as 数据库

    B->>RC: GET /api/recommend?topN=12
    RC->>RS: recommend(LoginUser, topN)
    RS->>RS: size = clamp(topN, 1, 50) 或默认 12
    RS->>DB: countBehaviors(userId)
    alt 行为数为 0
        RS->>CA: hot(size)
        CA-->>RS: 命中或回源热门
        RS-->>B: {source:"cold-start-hot", items, costMs}
    else 行为数 > 0
        RS->>CA: user(userId, size)
        alt 命中缓存
            CA-->>RS: 缓存结果
            RS-->>B: {source:"cf-cache", items, costMs}
        else 未命中
            RS->>PY: POST /recommend {user_id, top_n}
            alt 正常返回且结果非空
                PY-->>RS: {items:[{resource_id, score}], source:"cf"}
                RS->>DB: 查 APPROVED + ON 资源并按返回顺序重排
                RS->>CA: putUser(userId, size, items)
                RS-->>B: {source:"cf", items, scores, costMs}
            else 返回空列表 / cold
                RS->>CA: hot(size)
                RS-->>B: {source:"fallback-empty", items, costMs}
            else 超时 / 连接失败 / 503
                RS->>CA: hot(size)
                RS-->>B: {source:"fallback-error", items, costMs}
            end
        end
    end
```

- 超时设置：`SimpleClientHttpRequestFactory`，连接 300ms、读取 800ms（`app.recommend`）。
- 降级不抛异常、不写错误页，只换数据源并打 WARN 日志，保证页面不白屏。
- 返回结构统一带 `source` 与 `costMs`，前端 `dict.js` 映射为「协同过滤 / 推荐缓存 / 新用户热门 / 推荐服务异常，已降级热门」等标签，可直接在答辩现场展示降级效果。
- 行为记录（浏览/收藏/下载）会调用 `RecommendCache.evictUser(userId)`，同时清空热门榜，保证推荐与统计口径及时一致。

### 4.4 外链审核

```mermaid
sequenceDiagram
    autonumber
    participant S as 学生端
    participant LC as LinkController
    participant LS as LinkService
    participant DB as 数据库
    participant A as 管理员
    participant AC as AdminController

    S->>LC: POST /api/links {title,url,tags}
    LC->>LS: create(form, LoginUser)
    LS->>LS: normalizeUrl 校验 http/https + host
    LS->>LS: 角色判断：STUDENT → PENDING；TEACHER/ADMIN → APPROVED
    LS->>DB: INSERT external_link
    LS-->>S: link(status)

    A->>AC: GET /api/admin/links?status=PENDING
    AC-->>A: 分页列表
    A->>AC: POST /api/admin/links/{id}/audit {action:APPROVE, remark}
    AC->>LS: audit(id, true, remark)
    LS->>DB: UPDATE status=APPROVED, audit_remark, updated_at
    AC-->>A: link

    S->>LC: GET /api/links?keyword=Spring
    LC->>LS: listApproved(keyword)
    LS->>DB: SELECT ... WHERE status='APPROVED' AND (title LIKE ? OR tags LIKE ?)
    LS-->>S: 列表（收藏数降序）
```

- 外链不抓取页面内容，因此审核只需关注标题与 URL 是否合规，不存在内容快照同步问题。
- 收藏与取消收藏都按「先查存在性再增删」实现，计数用 SQL 自增/条件自减。

## 五、相似度算法设计

### 5.1 目标与定位

用于两类场景：上传前 `GET /api/resources/similar-hint` 提前提示，审核时 `GET /api/admin/resources/{id}/similar` 给出疑似重复列表。系统**只输出候选与依据，不自动合并、不自动删除**，因为资源是否重复涉及版本、版权与教师归属，必须人工确认。

### 5.2 算法步骤

1. **归一化**：`text.toLowerCase()` 后 `replaceAll("[^\\p{IsHan}a-z0-9]", "")`，去掉空格、括号、标点、版本符号。
2. **字符二元组**：对归一化字符串取长度为 2 的连续子串及出现次数（长度 1 时整体作为一个 gram）。中文无需分词即可得到可比较的粒度。
3. **标题余弦**：

   $$\text{sim}_{title} = \frac{\sum_{g} c_A(g)\,c_B(g)}{\sqrt{\sum_g c_A(g)^2}\cdot\sqrt{\sum_g c_B(g)^2}}$$

4. **标签 Jaccard**：标签按 `, ， ; ； 、` 切分、转小写去空得集合 $A,B$：

   $$\text{sim}_{tag} = \frac{|A \cap B|}{|A \cup B|}$$

5. **加权综合**：

   $$\text{score} = \begin{cases} \text{sim}_{title} \times 0.65 + \text{sim}_{tag} \times 0.35 & \text{双方都有标签} \\ \text{sim}_{title} & \text{任一方无标签} \end{cases}$$

6. **阈值过滤**：`score >= app.similarity.threshold`（默认 0.6）才返回；结果按分数降序取前 `limit`（默认 5）。

### 5.3 参数与复杂度

| 参数 | 默认 | 位置 | 说明 |
| --- | --- | --- | --- |
| `SIMILARITY_THRESHOLD` | 0.6 | `app.similarity.threshold` | 低于阈值不提示，减少噪声 |
| `SIMILARITY_CANDIDATE_LIMIT` | 500 | `app.similarity.candidate-limit` | 只对同类型、最近 500 条打分 |
| 标题权重 | 0.65 | `SimilarityService.combine` | 标题区分度最高 |
| 标签权重 | 0.35 | 同上 | 标签重合是强信号，但易被滥用 |

单次比较复杂度为 $O(L_A + L_B)$（$L$ 为标题长度），候选集 500 条时最坏 500 次比较，毫秒级完成。

### 5.4 有效性证据

`SimilarityServiceTest` 的 4 个断言即算法验收标准：

| 用例 | 输入特征 | 断言 | 说明 |
| --- | --- | --- | --- |
| ST-01 | 标题与标签完全一致 | `score > 0.99` | 自身比较应接近 1 |
| ST-02 | 标题差版本号「（第二版）」、标签多一个 | `score > 0.8` | 版本迭代仍应提示 |
| ST-03 | 数据库课程 vs 蓝桥杯备赛 | `score < 0.2` | 跨领域不误报 |
| ST-04 | 标题相近，标签有/无 | `withTags > titleOnly + 0.15` | 标签确实抬高综合分 |

### 5.5 已知局限

- 字面匹配不理解语义：「机器学习」与「ML」、「K8s」与「Kubernetes」判不出。
- 候选集按创建时间取最近 500 条，极老资源可能不参与比较；数据量增大后应改为按标签倒排或向量检索召回。
- 阈值是经验值，未做标注集上的 ROC 评估。

## 六、协同过滤算法设计

### 6.1 数据来源

只读取「已审核且已上架」资源的行为：

```sql
SELECT b.user_id, b.resource_id, b.behavior_type
FROM user_behavior b
JOIN resource_item r ON r.id = b.resource_id
WHERE r.audit_status = 'APPROVED' AND r.shelf_status = 'ON'
```

这保证下架或未审核资源不会被推荐出去。

### 6.2 用户-物品矩阵

行为按隐式反馈加权累加：`VIEW=1`、`FAVORITE=2`、`DOWNLOAD=3`（`RECO_WEIGHT_VIEW/FAVORITE/DOWNLOAD`）。

$$r_{ui} = \sum_{b \in \text{behaviors}(u,i)} w_b$$

同一用户对同一资源的多次行为累加，例如「浏览 + 下载」得分为 4。

### 6.3 物品相似度

对物品 $i,j$，取共同评价过的用户集合 $U_{ij}$：

$$\text{sim}(i,j) = \frac{\sum_{u \in U_{ij}} r_{ui}\, r_{uj}}{\sqrt{\sum_u r_{ui}^2}\sqrt{\sum_u r_{uj}^2}}$$

实现上先把矩阵转置为 item→user→weight，再两两求交集；无共现用户直接跳过，只保留 $\text{sim} > 0$ 的对称结果（`cf.item_similarity`）。

### 6.4 推荐打分

对目标用户 $u$ 已看过的每个物品 $i$，把相似物品 $j$ 的相似度按 $r_{ui}$ 加权累加，并过滤已看过物品：

$$\text{score}(u,j) = \sum_{i \in I_u \setminus \{j\}} \text{sim}(i,j)\cdot r_{ui}$$

排序取 `top_n` 后按最大分归一化到 1，输出 `[{resource_id, score}]`。

**测试中的可验算例子**（`tests/test_cf.py` 的 ROWS）：用户 1 看过资源 1（VIEW=1）、2（DOWNLOAD=3）；用户 2 下载过 1、浏览过 3。物品 1 与 3 的相似度为正，因此用户 1 的推荐结果为资源 3，且结果中不含 1、2——对应 PT-01/PT-02。

### 6.5 冷启动与降级

| 层级 | 判断 | 结果 |
| --- | --- | --- |
| Java | `countBehaviors(userId) == 0` | 直接热门榜，`cold-start-hot` |
| Python | 用户物品数 < `MIN_BEHAVIORS`（默认 2） | 返回空列表 + `cold` |
| Java | Python 返回空 | 热门榜，`fallback-empty` |
| Java | 超时/异常/5xx | 热门榜，`fallback-error` |

热门榜排序：`view_count DESC, download_count DESC, favorite_count DESC`，只取 `APPROVED + ON`，结果进 Caffeine 缓存 60s。

### 6.6 模型缓存

- Python 侧：`_cache` 保存 `matrix/similarities/stats/ts`，TTL 默认 60s（`RECO_CACHE_TTL_SECONDS`），`threading.Lock` 双检，避免并发重复计算；`clear_cache()` 供测试与手动刷新。
- Java 侧：`RecommendCache` 两层 Caffeine，用户维度 30s、热门 60s；行为写入与取消收藏时主动失效。
- 复杂度：矩阵构建 $O(B)$，物品相似度 $O(I^2 \cdot \bar{U})$，$I$ 为物品数、$B$ 为行为数；当前数据量下可接受，数据量增大后应离线预计算并持久化。

### 6.7 与「商城推荐」的区别

推荐对象是课程资料与竞赛真题，行为稀疏、物品生命周期长，因此选择 item-based（物品相似度相对稳定，新用户也能通过少量行为命中），并在响应里暴露 `source`、`costMs` 与每个物品的 `score`，让推荐结果可解释、可演示降级，而不是黑盒。

## 七、权限设计

### 7.1 JWT 载荷

| Claim | 含义 |
| --- | --- |
| `sub` | 用户 id |
| `username` | 登录名 |
| `realName` | 姓名 |
| `role` | `ADMIN` / `TEACHER` / `STUDENT` |
| `specialtyId` | 所属专业方向 id（可为空） |
| `iat` / `exp` | 签发时间 / 过期时间 |

签名算法 HS256，密钥来自 `JWT_SECRET`。

### 7.2 校验链路

```mermaid
flowchart LR
    A["请求 /api/**"] --> B{"OPTIONS 预检?"}
    B -- 是 --> P["放行"]
    B -- 否 --> C{"HandlerMethod?"}
    C -- 否 --> P
    C -- 是 --> D{"Authorization 以 Bearer 开头?"}
    D -- 否 --> E["401 未登录或登录已过期"]
    D -- 是 --> F["JwtUtil.parse"]
    F -- 失败 --> G["401 登录状态无效"]
    F -- 成功 --> H["UserContext.set"]
    H --> I{"方法/类上有 @RequireRole?"}
    I -- 无 --> P
    I -- 有 --> J{"角色匹配?"}
    J -- 否 --> K["403 当前角色无此操作权限"]
    J -- 是 --> P
    P --> L["Controller"]
    L --> M["afterCompletion: UserContext.clear()"]
```

### 7.3 数据级权限

除接口级角色控制外，Service 还做对象级校验：

- 资源修改/删除：`!isAdmin && !operator.id().equals(resource.uploaderId)` → 403「只能修改/删除自己上传的资源」。
- 资源详情/浏览/下载/收藏：非 `APPROVED + ON` 时，只有上传者或管理员可见，其余 404。
- 外链删除：非管理员且非提交者 → 403。
- 用户管理：不能删除当前登录账号；不能把唯一启用管理员删除或降级。

## 八、异常与降级设计

### 8.1 统一异常映射

| 异常 | 业务码 | HTTP | 示例消息 |
| --- | --- | --- | --- |
| `BizException(400)` | 400 | 200（业务失败） | 教学资源必须关联课程 |
| `BizException.notFound` | 404 | 200 | 资源不存在 |
| `BizException.forbidden` | 403 | 200 | 只能修改自己上传的资源 |
| `BizException(401)` | 401 | 200 | 用户名或密码错误 |
| `MethodArgumentNotValidException` / `BindException` | 400 | 200 | 取第一条字段错误消息 |
| `ConstraintViolationException` | 400 | 200 | 参数校验失败 |
| `MissingServletRequestParameterException` | 400 | 200 | 缺少参数: xxx |
| `MethodArgumentTypeMismatchException` | 400 | 200 | 参数格式不正确: id |
| `HttpMessageNotReadableException` | 400 | 200 | 请求体格式不正确 |
| `MaxUploadSizeExceededException` | 413 | 200 | 文件超过上传大小限制 |
| `HttpRequestMethodNotSupportedException` | 405 | 200 | 请求方法不支持: PUT |
| `NoResourceFoundException` | 404 | 200 | 接口不存在: /api/xxx |
| 其他 `Exception` | 500 | 200 | 服务器内部错误（堆栈只进日志） |

拦截器层是例外：401/403 会同时设置 HTTP 状态码，便于浏览器与前端拦截器识别。

### 8.2 降级点

| 降级点 | 触发条件 | 行为 |
| --- | --- | --- |
| 推荐服务 | 超时、连接失败、非 2xx、空结果 | 返回热门榜 + `fallback-*`，WARN 日志 |
| 推荐冷启动 | 用户无行为 | 返回热门榜 + `cold-start-hot` |
| 文件缺失 | `LocalStorageService.resolve` 找不到文件 | 404「资源文件不存在」，不影响列表 |
| 删除文件失败 | IO 异常 | 只 WARN 日志，不阻塞数据库删除 |
| 统计空数据 | 无资源/无行为 | 返回 0 或空数组，趋势按天补零 |

### 8.3 事务边界

| 操作 | 事务 | 原因 |
| --- | --- | --- |
| 上传单个/批量资源 | `@Transactional` | 文件落盘 + 记录插入需一致 |
| 修改资源 | `@Transactional` | 状态重置与字段更新同步 |
| 删除资源 | `@Transactional` | 多表清理 + 主记录删除 |
| 审核 | `@Transactional` | 状态 + 审核日志 |
| 收藏/取消收藏 | `@Transactional` | 收藏表 + 计数 |
| 推荐调用 | 不加事务 | 只读、允许失败降级，不能被主链路事务拖住 |

## 九、缓存设计

| 缓存 | 实现 | Key | TTL | 容量 | 失效策略 |
| --- | --- | --- | --- | --- | --- |
| 热门榜 | Caffeine `hotCache` | `hot:{size}` | 60s | 32 | 过期 + 行为变化 `invalidateAll()` |
| 用户推荐 | Caffeine `userCache` | `{userId}:{size}` | 30s | 2000 | 过期 + `evictUser(userId)` 按前缀删除 |
| Python 相似度矩阵 | 进程字典 + 锁 | 单例 | 60s | 1 份 | TTL + `clear_cache()` |

选择理由：单机部署、规模千级用户，进程内缓存零运维成本；接口已封装在 `RecommendCache`，换 Redis 时只改该类。缓存只存「可重算的只读结果」，不做写缓存，避免一致性问题。

`RecommendCache.stats()` 返回 `hot=x, user=y`，可在日志或调试中观察缓存规模。

## 十、日志与可观测性

| 手段 | 实现 | 用途 |
| --- | --- | --- |
| traceId | `TraceIdFilter` 生成 16 位 UUID，写 MDC 与响应头 `X-Trace-Id` | 一次请求的日志串联、前端报错可回溯 |
| 访问日志 | `/api/**` 请求结束打印 `METHOD URI -> status (costms)` | 定位慢接口与异常状态码 |
| 业务日志 | `@Slf4j`，推荐降级 WARN、未捕获异常 ERROR | 区分预期降级与真实故障 |
| 日志文件 | `logback-spring.xml`：控制台 + `./logs/resource-hub.log`，20MB 滚动、保留 14 天、总量 500MB | 生产排障 |
| 健康检查 | `/actuator/health`、`/api/health`、Python `/health` | 容器 healthcheck |
| 指标 | `/actuator/health`、`/actuator/info`（生产仅暴露健康与信息） | 运行状态 |
| 接口文档 | `/swagger-ui.html`、`/v3/api-docs`，OpenAPI 配置 Bearer 认证 | 联调与答辩演示 |
| 推荐观测 | Python `GET /stats` 返回 users/items/behaviors/sparsity | 说明数据稀疏度，支撑算法讲解 |

## 十一、工程化规范

| 规范 | 落地 |
| --- | --- |
| 分层 | `controller → service → mapper`，Service 不直接依赖 `HttpServletRequest`，通过 `UserContext` 取登录用户 |
| DTO 隔离 | 入参用 `dto` 包 record + Jakarta Validation；实体不直接绑定请求体，避免客户端改写 `createdAt`、`auditStatus` 等字段 |
| 统一返回 | `ApiResult<T>{code,message,data}`，`code=0` 表示成功 |
| 统一异常 | `GlobalExceptionHandler` 覆盖 11 类异常（校验、绑定、参数缺失、类型错误、请求体不可读、上传超限、方法不支持、静态资源不存在、业务异常、兜底异常等），业务用 `BizException` 带码 |
| 枚举集中 | `Enums.Role/ResourceType/Category/AuditStatus/ShelfStatus/BehaviorType/AuditAction`，解析失败抛「非法取值」 |
| 配置外置 | `AppProperties` 绑定 `app.*`，值来自环境变量；代码内无数据库地址、密码、密钥 |
| 存储抽象 | `StorageService` 接口，实现可替换；路径统一相对存储根 |
| SQL 规范 | 动态条件用 `<where>/<if>`，参数一律 `#{}`；单表用 Lambda 条件构造器 |
| 前端约定 | 请求统一走 `http.js`；字典统一走 `dict.js`；带鉴权的文件下载走 `downloadWithToken` |
| 测试 | 后端 JUnit 5（单测 + MockMvc 集成测试），推荐服务 unittest（DB 用桩替代） |
| CI | GitHub Actions 三个 job：`mvn -B test`、`unittest discover`、`npm ci && npm run build` |

## 十二、设计权衡与不足

| 权衡点 | 当前选择 | 代价 | 改进方向 |
| --- | --- | --- | --- |
| 资源合表 vs 分表 | 合表 + `type` 区分 | 单表字段略多，靠业务保证归属字段正确 | 数据量极大时按类型归档 |
| 逻辑外键 vs 物理外键 | 逻辑外键，业务校验 | 数据库层不强制引用完整性 | 关键表加定期一致性巡检 |
| Java 分天统计 vs SQL 分组 | Java 分组，兼容 H2/MySQL | 数据量大时全量拉取 | 下推到 SQL + 时间索引 |
| 实时算相似度 vs 离线矩阵 | 在线计算 + 60s 缓存 | 行为增长后单次计算变慢 | 离线任务 + Redis/向量库 |
| 本地磁盘 vs 对象存储 | 本地磁盘 | 多实例不共享、备份靠运维 | 新增 OSS/MinIO 实现 |
| Caffeine vs Redis | 进程内缓存 | 多实例缓存不一致 | 换 Redis 并保留 `RecommendCache` 接口 |
