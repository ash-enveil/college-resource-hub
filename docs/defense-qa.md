# 毕设答辩速查（按本项目真实代码准备）

> 文档版本：v1.1（2026-12）
> 适用代码版本：`backend` 0.1.0、`recommend-service` 1.0.0、`frontend` 0.1.0
> 用法：每题先答“是什么”，再答“为什么这么做”，最后补一句“不足/改进”。标 ⚠️ 的是容易被追问的点。

## 一、整体与架构

**Q1 这个系统解决什么问题？**
学院资料散在教师电脑和聊天群，学生找课件、竞赛真题靠问人。平台把教学资源、竞赛资料、外部链接收口到一套课程/竞赛分类体系里，教师上传、管理员审核上下架、学生按课程检索，并用行为数据做推荐。

**Q2 分层怎么分？**
Controller 只接参数、校验、返统一结果；Service 写业务规则和事务；Mapper 管 SQL；entity 对应表；`dto` 包里的 record 充当入参（`CatalogForms`、`ResourceUpdateForm`、`LinkForm`、`AuditForm`、`UserForms`）。和实训里 `controller / service / mapper / po / dto` 的分层是同一套思路，只是把 PO 命名成了 entity。这样客户端改不了 `auditStatus`、`createdAt` 这类不该由前端决定的字段。

**Q3 为什么用 Spring Boot 3 + MyBatis-Plus，课上讲的是 Spring Boot 2 + 原生 MyBatis？** ⚠️
Boot 3 是当前主流，JDK 21 长期支持；MyBatis-Plus 只是把单表 CRUD 少写样板代码，**复杂查询仍然走 XML 动态 SQL**（`resources/mapper/ResourceSearchMapper.xml` 的 `<where> + <if> + #{}`），所以课上的 MyBatis 知识点没有丢。答辩时可以现场打开这个 XML 讲动态 SQL 和 `#{}` 预编译防注入。

**Q4 为什么不用 JPA？**
资源检索是多条件可选拼接，SQL 更直观；统计要写聚合和排序表达式，MyBatis 更可控。JPA 在对象关联复杂的场景更省事，但本项目表之间是弱关联（逻辑外键），没必要引入关联管理。

## 二、数据库设计

**Q5 为什么教学资源和竞赛资料放一张表？** ⚠️
两者字段 90% 重合（标题、类别、版本、标签、文件、审核状态、上下架、计数），只是归属不同：教学挂 `course_id`，竞赛挂 `competition_category_id`。合表后审核、统计、推荐、行为记录只写一套逻辑；分表会导致四套代码重复。用 `type` 区分，查询时按 `type` 过滤。

**Q6 审核状态和上下架状态为什么要分开？**
审核是“内容/版权是否合规”，上下架是“现在要不要展示”。审核通过但过期下架的资源仍要保留，重新上架不用再审；驳回则强制下架。两个状态机混在一起会丢历史。

**Q7 为什么不用物理外键？**
和实训项目一致：逻辑外键，完整性由业务层保证。物理外键在批量导入、删改时约束成本高，互联网项目普遍这么做。答辩时补一句“课程演示环境与生产取舍”。

**Q8 计数字段（浏览/下载/收藏）为什么用 SQL 自增而不是先查再写？** ⚠️
`update ... set view_count = view_count + 1` 是数据库行内原子操作，避免并发下“读-改-写”丢更新；收藏数用 `CASE WHEN` 兜底不为负。Java 里先 `get` 再 `set` 在并发时会少计。

**Q9 资源表为什么存 `file_path` 而不是文件本身？**
文件落磁盘/对象存储，数据库只存相对路径和元数据。路径对外不可直接访问，下载走接口鉴权；`resolveFile` 里做 `normalize + startsWith(root)` 防目录穿越。

## 三、权限与安全

**Q10 JWT 和 Session 怎么选？为什么？**
JWT 无状态，前端每次带 `Authorization: Bearer`，服务端不存会话，适合前后端分离；代价是注销不可即时生效，本项目用短有效期（默认 12 小时）+ 重新登录解决。Session 更适合同域单体页面，但横向扩容要共享会话。

**Q11 前端路由守卫算权限控制吗？** ⚠️
不算，只是体验层。真正的权限在后端 `JwtInterceptor` + `@RequireRole`，即使绕过前端直接调接口也会被拦。这是课上前端拦截器/后端拦截器一起讲的原因。

**Q12 密码怎么存？**
BCrypt 加盐哈希，数据库不存明文；登录用 `matches` 校验。演示账号的初始密码来自 `SEED_PASSWORD` 环境变量，不写死在代码里。

**Q13 上传怎么防攻击？**
扩展名白名单（`UPLOAD_ALLOWED_EXT`）、UUID 重命名、按类型/月份分目录、路径归一化后校验必须落在存储根目录内、大小由 Spring multipart 限制。生产还应加病毒扫描和内容审核。

## 四、相似度与推荐

**Q14 查重怎么算的？为什么不用编辑距离？** ⚠️
标题做字符二元组余弦（对中文无需分词），标签做 Jaccard，按 0.65/0.35 加权，阈值 0.6。编辑距离对“版本号、括号”太敏感，而且长标题计算慢；二元组余弦对词序和少量增删更稳。缺点是不懂语义，“机器学习”和“ML”判不出来，改进方向是向量模型。

**Q15 为什么只提示不自动合并？**
资源是否重复涉及版本、版权、教师归属，机器只能给线索，最终要管理员确认。系统输出相似度和依据（标题相似度、标签重合度），审核页可一键查看。

**Q16 协同过滤怎么做的？** ⚠️
物品基于内容的 item-CF：用户-物品隐式反馈矩阵（浏览 1、下载 3、收藏 2），两两算物品余弦相似度，再用用户看过的物品加权汇总候选，过滤已看过，归一化打分。数据量小，Python 纯实现即可，不引第三方推荐库。

**Q17 新用户怎么办？服务挂了怎么办？** ⚠️
行为数少于阈值直接返回热门榜（`cold-start-hot`）；调用 Python 超时/503/空结果时 Java 捕获异常返回热门（`fallback-error` / `fallback-empty`），响应里带 `source` 和 `costMs`。答辩时可以现场停掉 Python 服务演示降级。

**Q18 推荐性能怎么优化？**
现在是每次请求全量读行为表，数据量大时改成离线算相似度矩阵存 Redis，在线只做加权汇总；再加行为表按时间分区、热门榜定时预计算。这是论文“优化”章节的素材。

## 五、统计与工程

**Q19 低活跃资源怎么定义？**
活跃度 = 浏览 + 下载×3 + 收藏×2，在已通过且上架的资源里按升序取前 N。只做参考清单，不自动下架，避免误伤新课资源（新课天然浏览少）。

**Q20 事务加在哪？**
审核（改状态 + 写审核日志）、收藏（写收藏表 + 改计数）、上传批量（逐个落库）加了 `@Transactional`。推荐调用不加事务，它是只读且允许失败降级，不能被主链路事务拖住。

**Q21 为什么统计趋势在 Java 里按天分组，不写 SQL GROUP BY？**
H2 和 MySQL 的日期函数写法有差异，Java 分组可以两边通用；数据量大时应下推到 SQL 并加时间索引。这是一个明确的取舍，不是不会写。

**Q22 这个项目最大的不足？**
三点：相似度是字面匹配、推荐没有离线评估（只有离线矩阵的雏形）、文件存本地磁盘没上对象存储。前两点是下一步最值得做的，第三点换 `StorageService` 实现即可。

## 六、补充问答（工程化与实现细节）

**Q23 为什么选 item-based CF，而不是 user-based 或矩阵分解？** ⚠️
三个原因：① 学院场景用户数远大于物品数，且物品（课程资料、真题）生命周期长，物品相似度比用户相似度稳定；② 用户行为稀疏，user-based 需要找「相似用户」，新用户很难匹配，item-based 只要用户看过一个物品就能借它的相似物品推荐；③ 可解释——能回答「因为你下载过 A，而 A 与 B 相似」，矩阵分解是隐向量，讲不清理由。数据量小时也不值得引入 Spark/推荐库，`recommend-service/app/cf.py` 纯 Python 手写矩阵与余弦，答辩能逐行讲。局限是没有离线评估，只有 `tests/test_cf.py` 的行为断言。

**Q24 缓存在哪、怎么失效？** ⚠️
两处。① Java 侧 `service/RecommendCache.java`，两个 Caffeine：`hotCache` 热门榜 Key `hot:{size}`，TTL 60s（`CACHE_HOT_SECONDS`），最大 32 项；`userCache` 用户推荐 Key `{userId}:{size}`，TTL 30s（`CACHE_RECOMMEND_SECONDS`），最大 2000 项。失效策略：用户产生浏览/下载/收藏行为时 `ResourceService.recordBehavior` 调 `evictUser(userId)`，按前缀删该用户所有推荐缓存，并 `hotCache.invalidateAll()` 清热门榜；取消收藏也会 `evictUser`。② Python 侧 `cf._cache` 保存矩阵与相似度，TTL `RECO_CACHE_TTL_SECONDS`（默认 60s），`threading.Lock` 双检防并发重算，`clear_cache()` 可手动作废。缓存只存可重算的只读结果，不做写缓存，所以不存在一致性回写问题。

**Q25 已通过审核的资源，修改后为什么必须重新审核？** ⚠️
否则审核形同虚设：教师可以先传一份合规文件过审上架，再把文件/标题/说明改成任意内容，等于绕过管理员。`ResourceService.update` 里判断原状态是 `APPROVED` 时，强制 `setAuditStatus("PENDING")` + `setShelfStatus("OFF")`，学生端立刻看不到，必须重新走审核-上架。代价是教师改个错别字也要重审，但学院场景合规优先；如果以后要放宽，可以只对「文件替换」重审、对「标题/标签」轻量审核。

**Q26 静态文件为什么不直接暴露？** ⚠️
上传目录里既有已上架资源，也有待审、已驳回、已下架的文件。如果把 `STORAGE_ROOT` 映射成静态资源目录，任何人猜到路径就能下载未审核内容，等于绕开审核与权限。所以下载统一走 `GET /api/resources/{id}/download`：先 `UserContext.require()` 确认登录，再 `detailFor` 校验「已通过+已上架」或「本人/管理员」，然后 `LocalStorageService.resolve` 把相对路径 `normalize()` 后校验 `startsWith(root)`，防 `../` 目录穿越。前端也不能用 `window.open`，必须用 `utils/format.js#downloadWithToken` 带 Bearer 头取 Blob。

**Q27 CORS 为什么不能长期写成 `*`？**
`*` 表示任何站点都能在浏览器里带着用户凭证调我们的接口。虽然本项目 token 存在 `localStorage`、不自动随请求发送，风险比 Cookie 模式低，但仍会被恶意页面诱导发起请求、探测接口。正确做法是 `WebConfig#addCorsMappings` 用 `allowedOriginPatterns` 读取 `CORS_ALLOWED_ORIGINS`，开发默认 `*` 方便联调，生产在 `.env`/Compose 里收敛成 `https://reshub.example.edu.cn` 这类实际域名。另外注意 `allowedOrigins("*")` 与 `allowCredentials(true)` 不能共存，Spring 会直接抛异常，这是常见坑。

**Q28 怎么保证推荐服务挂了页面不白屏？** ⚠️
四层兜底，全部在 `service/RecommendService.java`：① 用户行为数为 0 时直接 `cold-start-hot` 返回热门，不调 Python；② `RestClient` 设连接 300ms、读取 800ms，超时不会拖住请求；③ Python 返回空或 `cold` 时，`mapResources` 得到空列表 → `fallback-empty` → 热门；④ 任何异常（连接拒绝、503、解析失败）被 catch → WARN 日志 → `fallback-error` → 热门。所有分支都返回 `RecommendResult(items, source, costMs, scores)`，HTTP 仍是 200，前端 `ResourceList.vue` 只根据 `source` 显示标签。现场演示：`Ctrl+C` 停掉 uvicorn，点「换一批」，标签变成「推荐服务异常，已降级热门」，列表照常显示。

**Q29 项目工程化体现在哪里？** ⚠️
可以按六点答：① 分层与 DTO 隔离，入参不碰实体；② 统一返回 `ApiResult{code,message,data}` + `GlobalExceptionHandler` 覆盖 11 类异常（业务、校验、绑定、参数缺失、类型错误、请求体不可读、上传超限、方法不支持、静态资源不存在、兜底等）+ `BizException` 带码；③ 配置全外置（`AppProperties` 绑定 `app.*`，数据库/JWT/存储/超时/阈值/缓存/CORS/种子数据全走环境变量，代码里没有地址和密码）；④ 存储抽象 `StorageService` + `LocalStorageService`，换 OSS 只加实现类；⑤ 可观测：`TraceIdFilter` 生成 traceId 写 MDC 与 `X-Trace-Id`，Logback 按天/20MB 滚动保留 14 天，Actuator 健康检查，Swagger 在线文档；⑥ 交付：`docker-compose.yml` 四容器 + 健康检查 + 数据卷，`.github/workflows/ci.yml` 三个 job（`mvn test`、`unittest`、`npm ci && npm run build`）。

**Q30 测试怎么做的？** ⚠️
分四层：① 相似度单元测试 `SimilarityServiceTest` 4 个，直接 new 服务（Mapper 传 null），验证完全相同 >0.99、只差版本号 >0.8、跨领域 <0.2、有标签比无标签高 0.15 以上；② 集成测试 `ApiIntegrationTest` 12 个，`@SpringBootTest + MockMvc + @Transactional`，跑在 H2 内存库上，覆盖登录检索、未登录 401、推荐降级（测试 profile 把推荐地址指到 `127.0.0.1:1` 必然失败）、上传-审核-上架、外链审核、密码脱敏、查重提示、学生 403、CSV 导出、章节地图、章节/用户删除保护；③ 推荐算法 `tests/test_cf.py` 7 个，用桩替代 `pymysql` 并替换 `load_behaviors`，验证只推未见物品、不推已看、分数归一化、冷启动返回空、TTL 内复用缓存、相似物品不含自身、模型统计结构；④ 接口冒烟与页面用例，curl/Swagger 调真实 HTTP 链路，页面按 MT-01~08 清单复跑。结果：后端 16 个、推荐 7 个全部通过，0 失败 0 跳过。

**Q31 为什么相似度只提示、不自动合并？**
资源是否重复涉及版本迭代（v1.0 与 v1.1 是两份合法的）、版权归属、不同教师对同一门课的不同讲义。机器只能给线索，自动合并会误删。系统输出相似度与依据（「标题相似度 0.85，标签重合度 0.67」），审核页一键查看，最终由管理员决定。这也是把算法定位成「辅助审核」而不是「自动裁决」的原因。

**Q32 审核状态和上下架状态为什么拆成两个字段？**
审核回答「内容/版权是否合规」，上下架回答「现在要不要展示」。一门课结课后资源下架但审核结论仍然有效，下学期重新上架不必再审；如果合成一个状态，就分不清「没审过」和「审过但暂时不展示」，历史也会丢。代码里 `shelf(id, true)` 还会校验 `audit_status == APPROVED`，保证顺序不能反。

**Q33 统计接口为什么在 Java 里按天分组，不写 SQL `GROUP BY`？**
H2 与 MySQL 的日期函数写法不同（`DATE_FORMAT` vs `FORMATDATETIME`），Java 里 `LocalDate` 分组两边通用，测试也能跑。代价是把区间内的记录全量拉到内存，数据量大时要下推 SQL 并给 `created_at` 建索引。这是明确的取舍，答辩时主动说「知道更好的写法，当前规模选了实现成本最低的」。

**Q34 章节资源地图是做什么的？**
它是课程目录之外的「建设度量」视图：`GET /api/catalog/courses/{courseId}/map` → `CatalogService.courseMap`，按章节聚合该课程**已通过且已上架**的资源，返回 `chapterCount`、`coveredChapterCount`、`coverageRate`（保留 1 位小数）、`uncoveredChapterCount`、`resourcesWithoutChapter` 和每个章节的 `nodes`（含该章节的资源列表）。用途是让教师/管理员一眼看到「哪一章还没有资料」「哪些资源上传了但没挂章节」，前端 `CourseMap.vue` 用 5 个指标卡 + 覆盖率进度条 + 章节列表呈现。它不新增数据表，完全是聚合查询，所以不影响统一资源模型。

**Q35 前端按角色显示菜单，为什么还说权限在后端？**
前端有两层体验控制：`Layout.vue` 根据 `user.role` 决定菜单项是否渲染；`router/index.js` 的 `beforeEach` 检查 `meta.roles`，不匹配就回 `/resources`（例如学生访问 `/stats`）。但这两层都能被改 localStorage 或直接调接口绕过，所以真正的权限在 `JwtInterceptor` + `@RequireRole`：`AdminController` 类级 `@RequireRole("ADMIN")`，章节与竞赛分类写操作 `@RequireRole({"TEACHER","ADMIN"})`。数据级再校验一次归属（只能改自己上传的资源/链接）。答辩时可以现场用学生 token 调 `/api/admin/stats/overview` 演示 403。

## 七、现场演示顺序（3 分钟）

1. 学生登录 → 检索“Spring” → 看推荐区来源标签。
2. 教师上传一份 md → 管理员审核通过 → 上架。
3. 管理员点“查重” → 展示相似度和依据。
4. 停掉 Python 服务 → 刷新推荐 → 显示“已降级热门”。
5. 统计页看趋势图和低活跃清单。
