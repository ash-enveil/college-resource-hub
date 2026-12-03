# 需求规格说明书

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0（Spring Boot 3.3.5 / Java 21）、`frontend` 0.1.0、`recommend-service` 1.0.0
> 关联文档：[tech-stack.md](tech-stack.md)、[design.md](design.md)、[database.md](database.md)、[api.md](api.md)、[test-report.md](test-report.md)

## 一、引言

### 1.1 编写目的

本文档面向本科毕业设计答辩与后续维护，用统一的口径描述「学院课程与竞赛资源管理平台」要解决的问题、面向的用户、已实现的功能边界以及质量约束。文中所有功能与接口均能在当前代码中找到对应实现，未实现的内容统一放在第 7 节「边界与假设」中说明，不写成已完成需求。

### 1.2 项目范围

系统是一个部署在学院内网的 Web 平台，覆盖三件事：

1. **把课程体系数字化**：专业方向 → 课程 → 章节 → 学期开课四级目录，竞赛类别作为独立分类挂在专业方向下。
2. **把教学与竞赛资料收口**：教师上传课件/实验指导/代码示例/实训文档/试卷，管理员审核后上架；竞赛资料按竞赛分类聚合，形成备赛专区。
3. **让资料可检索、可推荐、可度量**：多条件检索 + 关键词分页；基于用户行为的物品协同过滤推荐，推荐服务异常时降级热门榜；管理员查看概览、趋势、课程/竞赛分布、热门与低活跃清单。

不包含：在线课程播放、作业提交与批改、即时通讯、第三方内容抓取（外链只存 URL）、支付与计费。

### 1.3 术语与缩略语

| 术语 | 说明 |
| --- | --- |
| 教学资源 TEACHING | 与课程/章节绑定的资料，`resource_item.type='TEACHING'` |
| 竞赛资料 COMPETITION | 与竞赛分类绑定的资料，`resource_item.type='COMPETITION'` |
| 审核状态 | `PENDING` 待审核 / `APPROVED` 已通过 / `REJECTED` 已驳回 |
| 上下架状态 | `ON` 已上架 / `OFF` 已下架，与审核状态相互独立 |
| 行为 | `VIEW` 浏览、`FAVORITE` 收藏、`DOWNLOAD` 下载，写入 `user_behavior` |
| 冷启动 | 用户行为数为 0，无法做协同过滤，直接返回热门榜 |
| 降级 | 推荐服务超时/异常/空结果时，Java 端返回热门榜并标记来源 |
| item-CF | 基于物品的协同过滤，用物品相似度做推荐 |
| JWT | JSON Web Token，登录后签发的无状态令牌 |
| RBAC | 基于角色的访问控制，本系统角色为 ADMIN / TEACHER / STUDENT |

### 1.4 参考资料

- `docs/tech-stack.md`：技术选型与版本清单。
- `docs/meeting-tech-notes.md`：往期课程会议中确定的技术路线（Spring Boot + Vue + Python、相似度度量、"要加智能内容"）。
- `docs/reference-alignment.md`：桌面参考素材的采纳与取舍。
- `backend/src/main/resources/schema.sql`、`backend/sql/mysql-schema.sql`：数据模型的事实来源。
- `backend/src/test/java/com/college/reshub/**`、`recommend-service/tests/test_cf.py`：可执行的需求证据。

## 二、项目背景与目标

### 2.1 背景

学院的教学资料长期分散在教师个人电脑、课程群文件和公共网盘里：同一门课的课件有多个版本，学生问"哪份是最新的"；竞赛真题、备赛讲义靠学长私下传递，缺少统一入口；管理员想统计"哪些课程资源建设得好、哪些资料上传后没人看"，只能人工翻文件夹。另一方面，资料重复上传、旧版本覆盖新版本、外链失效等问题缺乏审核环节。

### 2.2 建设目标

| 编号 | 目标 | 可验证的结果 |
| --- | --- | --- |
| G1 | 统一目录体系 | 专业方向/课程/章节/学期开课/竞赛分类五类主数据可维护，资源必须挂到课程或竞赛分类上 |
| G2 | 统一资源模型 | 教学资源与竞赛资料共用 `resource_item`，审核、上下架、统计、推荐只写一套逻辑 |
| G3 | 有审核链 | 上传即 `PENDING`，管理员通过/驳回，通过后才能上架；已通过资源被修改需重新审核 |
| G4 | 有查重提示 | 标题二元组余弦 + 标签 Jaccard 加权打分，超过阈值只提示，由管理员人工确认 |
| G5 | 有个性化推荐 | 基于 `user_behavior` 的 item-CF，返回结果带 `source` 与 `costMs`，服务不可用时降级热门 |
| G6 | 有统计度量 | 概览指标、近 N 天趋势、课程/竞赛分布、热门榜、低活跃清单及 CSV 导出 |
| G7 | 工程可答辩 | JWT + RBAC、统一返回、统一异常、traceId 日志、Swagger、Docker Compose、CI |

## 三、用户角色与权限

### 3.1 角色定义

| 角色 | 代码 | 说明 | 典型操作 |
| --- | --- | --- | --- |
| 管理员 | `ADMIN` | 学院教学管理人员 | 维护目录、审核资源与外链、上下架、查重、用户管理、统计导出 |
| 教师 | `TEACHER` | 任课教师 | 上传/批量上传资源、修改与删除自己上传的资源、上传前查重、维护章节与竞赛分类 |
| 学生 | `STUDENT` | 在校学生 | 检索、查看详情、浏览/下载/收藏、看推荐、提交外链、个人中心 |

### 3.2 权限矩阵

权限由后端 `JwtInterceptor` + `@RequireRole` 强制执行，前端路由 `meta.roles` 只负责隐藏入口。

| 功能 | 游客 | 学生 | 教师 | 管理员 |
| --- | :---: | :---: | :---: | :---: |
| 登录 `/api/auth/login`、健康检查 `/api/health` | ✅ | ✅ | ✅ | ✅ |
| 资源检索/详情/推荐 | ❌ | ✅ | ✅ | ✅ |
| 浏览、下载、收藏资源 | ❌ | ✅ | ✅ | ✅ |
| 上传资源（单/批量） | ❌ | ❌ | ✅ | ✅ |
| 修改/删除资源 | ❌ | ❌ | 仅自己上传 | 全部 |
| 上传前查重 `/api/resources/similar-hint` | ❌ | ❌ | ✅ | ✅ |
| 章节维护 `/api/catalog/chapters` | ❌ | ❌ | ✅ | ✅ |
| 竞赛分类新增/编辑 | ❌ | ❌ | ✅ | ✅ |
| 竞赛分类删除 | ❌ | ❌ | ❌ | ✅ |
| 专业/课程/学期开课维护 | ❌ | ❌ | ❌ | ✅ |
| 资源审核、上下架、查重详情 | ❌ | ❌ | ❌ | ✅ |
| 外链提交 | ❌ | ✅（待审） | ✅（直接通过） | ✅（直接通过） |
| 外链收藏、删除自己提交的链接 | ❌ | ✅ | ✅ | ✅ |
| 外链审核/删除任意链接 | ❌ | ❌ | ❌ | ✅ |
| 统计接口与 CSV 导出 | ❌ | ❌ | ❌ | ✅ |
| 用户管理 | ❌ | ❌ | ❌ | ✅ |
| 个人中心（资料/改密/收藏/上传/历史） | ❌ | ✅ | ✅ | ✅ |

### 3.3 用例图

```mermaid
flowchart LR
    Student(["学生 STUDENT"])
    Teacher(["教师 TEACHER"])
    Admin(["管理员 ADMIN"])

    subgraph SYS["学院课程与竞赛资源管理平台"]
        UC1["登录 / 获取当前用户"]
        UC2["多条件检索资源"]
        UC3["查看资源详情"]
        UC4["浏览 / 下载 / 收藏"]
        UC5["获取个性化推荐"]
        UC6["提交外部学习链接"]
        UC7["个人中心"]
        UC8["上传教学 / 竞赛资源"]
        UC9["修改或删除自己上传的资源"]
        UC10["上传前查重提示"]
        UC11["维护课程章节"]
        UC12["维护竞赛分类"]
        UC13["维护专业 / 课程 / 开课"]
        UC14["审核资源并上下架"]
        UC15["审核外部链接"]
        UC16["查看疑似重复资源"]
        UC17["统计数据与 CSV 导出"]
        UC18["用户管理"]
        UC19["查看竞赛备赛专区"]
    end

    Student --> UC1
    Student --> UC2
    Student --> UC3
    Student --> UC4
    Student --> UC5
    Student --> UC6
    Student --> UC7
    Student --> UC19

    Teacher --> UC1
    Teacher --> UC8
    Teacher --> UC9
    Teacher --> UC10
    Teacher --> UC11
    Teacher --> UC12

    Admin --> UC13
    Admin --> UC14
    Admin --> UC15
    Admin --> UC16
    Admin --> UC17
    Admin --> UC18
    Admin --> UC8
```

## 四、功能性需求

### 4.1 课程信息管理（FR-1）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-1.1 | 专业方向列表、新增、编辑、删除 | `/api/catalog/specialties` |
| FR-1.2 | 课程列表（可按专业过滤）、增删改 | `/api/catalog/courses` |
| FR-1.3 | 章节列表（按课程）、增删改 | `/api/catalog/courses/{courseId}/chapters`、`/api/catalog/chapters` |
| FR-1.4 | 学期开课列表（按学期/课程过滤）、增删改 | `/api/catalog/offerings` |
| FR-1.5 | 竞赛分类（名称、级别、所属专业方向）增删改查 | `/api/catalog/competitions` |
| FR-1.6 | 章节资源地图：按课程聚合章节与已上架资源，计算覆盖率、缺口章节、未归章节资源数 | `GET /api/catalog/courses/{courseId}/map` |

**业务规则**

- 删除专业前校验其下无课程：`CatalogService.deleteSpecialty` 统计 `course` 数量，>0 抛出「该专业下仍有课程，无法删除」。
- 删除课程前校验其下无章节且无资源：`CatalogService.deleteCourse` 同时检查 `chapter` 与 `resource_item.course_id`。
- 删除竞赛分类前校验其下无资料：`CatalogService.deleteCompetition` 检查 `resource_item.competition_category_id`。
- 章节排序按 `sort_no` 升序、`id` 升序；`sortNo` 为空时默认 1。
- 开课记录 `semester` 必填，`status` 为空时默认 `OPEN`。
- 章节资源地图只统计 `APPROVED + ON` 的资源，覆盖率 = 有资源的章节数 / 章节总数，保留 1 位小数（`Math.round(covered * 1000.0 / total) / 10.0`）；未归属章节的资源单独计数，供管理员补录章节。

**用例 UC-1.1：维护课程章节**

| 项 | 内容 |
| --- | --- |
| 参与者 | 教师 / 管理员 |
| 前置条件 | 已登录；目标课程已存在 |
| 主流程 | 1. 前端选择课程，请求 `GET /api/catalog/courses/{courseId}/chapters` 展示章节列表；2. 填写标题与序号，提交 `POST /api/catalog/chapters`；3. 服务端校验课程存在，写入 `chapter`；4. 返回章节对象，列表刷新 |
| 异常流 | E1 课程不存在 → 业务码 400「章节所属课程不存在」；E2 标题为空 → 参数校验 400；E3 未登录 → HTTP 401；E4 学生调用 → HTTP 403 |
| 后置条件 | 章节落库，资源上传时可按该章节关联 |

### 4.2 教学资源管理（FR-2）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-2.1 | 单文件上传，关联课程（可选章节）、版本、标签、说明、外部链接 | `POST /api/resources` |
| FR-2.2 | 批量上传，标题缺省取文件名（去扩展名） | `POST /api/resources/batch` |
| FR-2.3 | 修改资源元数据（标题、说明、类别、课程、章节、竞赛、版本、标签、外部链接） | `PUT /api/resources/{id}` |
| FR-2.4 | 删除资源（连带删除收藏、行为、审核记录与磁盘文件） | `DELETE /api/resources/{id}` |
| FR-2.5 | 管理员审核（通过/驳回）并记录审核日志 | `POST /api/admin/resources/{id}/audit` |
| FR-2.6 | 管理员上架/下架 | `POST /api/admin/resources/{id}/shelf` |

**业务规则**

| 规则 | 实现位置 |
| --- | --- |
| 资源类型必须是 `TEACHING` 或 `COMPETITION`，类别必须是 `Enums.Category` 之一 | `ResourceService.create` |
| 教学资源必须关联存在的课程；填写章节时章节必须属于该课程 | `ResourceService.validateAssociation` |
| 竞赛资料必须关联存在的竞赛分类 | `ResourceService.validateAssociation` |
| 文件或外部链接至少提供一个 | `ResourceService.create` |
| 新上传资源固定 `PENDING` + `OFF`，计数置 0 | `ResourceService.create` |
| 只有上传者本人或管理员可修改/删除 | `ResourceService.update/delete` |
| 已通过（`APPROVED`）的资源被修改后回到 `PENDING` 且下架，防止绕过审核 | `ResourceService.update` |
| 未通过审核的资源不能上架 | `ResourceService.shelf` |
| 驳回时强制下架 | `ResourceService.audit` |

**用例 UC-2.1：教师上传资源并送审**

| 项 | 内容 |
| --- | --- |
| 参与者 | 教师 |
| 前置条件 | 已登录且角色为 TEACHER 或 ADMIN；课程已存在 |
| 主流程 | 1. 上传页选择类型、类别、课程/竞赛、标题、版本、标签，选择文件；2. `POST /api/resources`（multipart，单文件字段 `file`）；3. `LocalStorageService.store` 校验扩展名白名单，按 `类型/年-月/UUID.扩展名` 落盘；4. 服务端写入 `resource_item`，审核状态 `PENDING`、上下架 `OFF`；5. 返回资源对象，页面提示「已提交，等待管理员审核」 |
| 异常流 | E1 扩展名不在 `UPLOAD_ALLOWED_EXT` → 400「不支持的文件类型: xxx」；E2 既无文件也无外链 → 400「请上传文件或填写外部链接」；E3 教学资源未选课程 → 400「教学资源必须关联课程」；E4 文件超过 200MB → 413「文件超过上传大小限制」；E5 学生调用 → 403 |
| 后置条件 | 资源进入待审队列；磁盘多一个 UUID 命名的文件 |

**用例 UC-2.2：管理员审核并上架**

| 项 | 内容 |
| --- | --- |
| 参与者 | 管理员 |
| 前置条件 | 存在 `PENDING` 资源 |
| 主流程 | 1. `GET /api/admin/resources?auditStatus=PENDING` 列出待审；2. 需要时点「查重」，调用 `GET /api/admin/resources/{id}/similar`；3. 提交 `POST /api/admin/resources/{id}/audit`，`action=APPROVE`；4. 服务端置 `APPROVED`，写入 `resource_audit` 一条 `APPROVE` 日志；5. 提交 `POST /api/admin/resources/{id}/shelf?on=true` 上架；6. 学生在检索接口可见 |
| 异常流 | E1 `action` 不是 APPROVE/REJECT → 400；E2 对未通过资源上架 → 400「未通过审核的资源不能上架」；E3 非管理员 → 403；E4 资源不存在 → 404 |
| 后置条件 | 资源 `APPROVED` + `ON`，审核日志可追溯 |

### 4.3 学科竞赛资料管理（FR-3）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-3.1 | 竞赛分类维护（名称、级别、所属专业方向） | `/api/catalog/competitions` |
| FR-3.2 | 上传竞赛资料，`type=COMPETITION`，必须关联竞赛分类 | `POST /api/resources`、`POST /api/resources/batch` |
| FR-3.3 | 竞赛备赛专区概览：按竞赛分类聚合已通过且上架的资料，给出资料数、浏览、下载、课程方向名 | `GET /api/competitions` |
| FR-3.4 | 单个竞赛专区详情：资料按创建时间倒序（最多 20 条）、类别分布、浏览/下载/收藏合计 | `GET /api/competitions/{id}` |

**业务规则**

- 竞赛资料与教学资源共用 `resource_item`，仅 `type` 与归属字段不同（`competition_category_id`）。
- 专区只统计 `APPROVED` + `ON` 的资源，未审核/已下架资料不出现在学生端。
- 竞赛资料类别使用 `NOTICE`（竞赛通知）、`PAST_PAPER`（历年真题）、`PREP_HANDOUT`（备赛讲义）、`AWARD_CASE`（获奖案例）等。

### 4.4 外部学习链接管理（FR-4）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-4.1 | 提交链接：标题、URL、标签、说明 | `POST /api/links` |
| FR-4.2 | 已通过链接列表，支持按标题/标签关键词过滤，按收藏数、创建时间倒序 | `GET /api/links` |
| FR-4.3 | 查看我提交的链接（含待审、驳回） | `GET /api/links/mine` |
| FR-4.4 | 收藏/取消收藏链接 | `POST /api/links/{id}/favorite` |
| FR-4.5 | 删除自己提交的链接（管理员可删任意链接） | `DELETE /api/links/{id}` |
| FR-4.6 | 管理员外链分页（按状态/关键词）与审核 | `GET /api/admin/links`、`POST /api/admin/links/{id}/audit` |

**业务规则**

- 只保存 `title / url / tags / description`，**不抓取第三方页面内容**，避免版权与安全风险。
- URL 必须是 `http` 或 `https` 且包含主机名：`LinkService.normalizeUrl` 校验，否则 400。
- 学生提交为 `PENDING`；教师与管理员提交直接 `APPROVED`（`LinkService.create` 判断角色）。
- 收藏只对 `APPROVED` 链接开放，未通过返回 404。
- 收藏计数用 SQL 自增/减，减到 0 为止。

### 4.5 资源审核与相似度提示（FR-5）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-5.1 | 管理员资源分页列表（类型、审核状态、关键词） | `GET /api/admin/resources` |
| FR-5.2 | 管理员审核并写审核日志 | `POST /api/admin/resources/{id}/audit` |
| FR-5.3 | 查看某资源的疑似重复列表（相似度 + 判断依据） | `GET /api/admin/resources/{id}/similar` |
| FR-5.4 | 上传前查重提示（标题、标签、类型、排除自身） | `GET /api/resources/similar-hint` |
| FR-5.5 | 外链审核 | `POST /api/admin/links/{id}/audit` |

**算法规则（详见 design.md 第 5 节）**

- 标题：先归一化（转小写、去除非汉字/字母/数字），再取字符二元组，计算余弦相似度。
- 标签：按 `, ， ; ； 、` 切分，转小写去空，计算 Jaccard 系数。
- 综合分：`0.65 × 标题相似度 + 0.35 × 标签 Jaccard`；任一方无标签时退化为纯标题相似度。
- 阈值：`app.similarity.threshold` 默认 0.6；候选集先按同类型、按创建时间倒序取 `candidate-limit`（默认 500）条，再打分排序取前 N。
- **只提示，不自动合并、不自动删除**，最终由管理员判断。

### 4.6 检索浏览与 AI 个性化推荐（FR-6）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-6.1 | 多条件检索：类型、类别、课程、章节、竞赛分类、关键词，分页 | `GET /api/resources` |
| FR-6.2 | 资源详情（含是否已收藏） | `GET /api/resources/{id}` |
| FR-6.3 | 记录浏览（计数 +1 并写行为） | `POST /api/resources/{id}/view` |
| FR-6.4 | 收藏/取消收藏（计数同步，行为落库） | `POST /api/resources/{id}/favorite` |
| FR-6.5 | 下载文件（计数 +1 并写行为，需登录） | `GET /api/resources/{id}/download` |
| FR-6.6 | 个性化推荐，可指定条数 | `GET /api/recommend?topN=` |

**检索规则**

- 非管理员只能看到 `audit_status='APPROVED' AND shelf_status='ON'` 的资源；管理员走同一接口时不过滤，便于预览。
- 关键词对 `title / tags / description` 三列做 `LIKE` 模糊匹配，条件由 MyBatis XML 的 `<where> + <if>` 动态拼接，参数用 `#{}` 预编译。
- 排序固定 `created_at DESC, id DESC`；`page` 最小 1，`size` 限制在 1~100（默认 12）。
- 详情接口对未上架资源只允许上传者本人或管理员查看，其他人得到 404「资源不存在或未上架」。

**推荐规则**

| 场景 | 判定 | 返回来源标记 |
| --- | --- | --- |
| 用户行为数为 0 | `ResourceService.countBehaviors == 0` | `cold-start-hot` |
| 命中 30s 用户推荐缓存 | `RecommendCache.user` | `cf-cache` |
| Python 正常返回 | item-CF 结果非空 | `cf` |
| Python 返回空列表 | `mapResources` 为空 | `fallback-empty` |
| 连接失败/超时/5xx | 捕获异常 | `fallback-error` |

- 行为权重：`VIEW=1`、`FAVORITE=2`、`DOWNLOAD=3`（`recommend-service/app/config.py`）。
- 推荐结果只保留 `APPROVED` + `ON` 的资源，并按 Python 返回顺序重排。
- `topN` 缺省取 `app.recommend.top-n`（12），并限制在 1~50。
- 返回体带 `costMs`（Java 端整体耗时），前端据此展示「耗时 xx ms」与来源标签。

### 4.7 统计管理（FR-7）

| 需求编号 | 需求描述 | 接口 | 关键实现 |
| --- | --- | --- | --- |
| FR-7.1 | 概览 15 项指标 | `/api/admin/stats/overview` | `StatsService.overview` |
| FR-7.2 | 近 N 天上传趋势（默认 30，范围 1~90） | `/api/admin/stats/trend` | `dailyUploads`，Java 按天补零 |
| FR-7.3 | 近 N 天行为趋势（VIEW/DOWNLOAD/FAVORITE） | `/api/admin/stats/behavior` | `behaviorTrend` |
| FR-7.4 | 按课程统计（资源数、浏览、下载、收藏、活跃度） | `/api/admin/stats/by-course` | `byCourse` |
| FR-7.5 | 按竞赛统计 | `/api/admin/stats/by-competition` | `byCompetition` |
| FR-7.6 | 热门资源 TOP N | `/api/admin/stats/top` | 活跃度降序 |
| FR-7.7 | 低活跃资源清单 | `/api/admin/stats/low-activity` | 活跃度升序 |
| FR-7.8 | 低活跃清单 CSV 导出（带 UTF-8 BOM） | `/api/admin/stats/low-activity/export` | `lowActivityCsv` |

- 活跃度公式：`浏览 + 下载×3 + 收藏×2`，与推荐权重保持一致的业务含义。
- 概览 15 项：`resourceTotal`、`teachingTotal`、`competitionTotal`、`pendingAudit`、`approvedTotal`、`onShelfTotal`、`courseTotal`、`competitionCategoryTotal`、`userTotal`（仅 ACTIVE）、`externalLinkTotal`、`viewTotal`、`downloadTotal`、`favoriteTotal`、`linkApproved`、`linkPending`。
- 低活跃清单只做参考，不自动下架，避免误伤新建课程资源。
- `limit` 统一限制在 1~50。

### 4.8 用户管理与个人中心（FR-8）

| 需求编号 | 需求描述 | 接口 |
| --- | --- | --- |
| FR-8.1 | 用户分页列表（关键词匹配用户名/姓名，角色过滤） | `GET /api/admin/users` |
| FR-8.2 | 新增用户（用户名 3-32 位字母数字下划线，密码 6-64 位） | `POST /api/admin/users` |
| FR-8.3 | 编辑用户（姓名、角色、专业、状态） | `PUT /api/admin/users/{id}` |
| FR-8.4 | 重置密码 | `POST /api/admin/users/{id}/reset-password` |
| FR-8.5 | 删除用户（不能删自己，不能删掉最后一个启用管理员） | `DELETE /api/admin/users/{id}` |
| FR-8.6 | 个人中心概览（用户信息 + 收藏数/链接收藏数/上传数/行为数） | `GET /api/me` |
| FR-8.7 | 修改姓名、修改密码（校验原密码、新旧不能相同） | `PUT /api/me`、`PUT /api/me/password` |
| FR-8.8 | 我的资源收藏、链接收藏、我上传的资源、浏览下载历史 | `/api/me/favorites/resources`、`/api/me/favorites/links`、`/api/me/uploads`、`/api/me/history` |

**业务规则**

- 密码使用 BCrypt 加盐哈希，实体 `SysUser.passwordHash` 标注 `@JsonIgnore`，任何接口都不会返回哈希。
- 管理员不能取消自己的管理员角色：`UserService.update` 校验。
- 用户名唯一，重复时 400「用户名已存在」。
- 状态只允许 `ACTIVE` / `DISABLED`；停用账号登录返回 403「账号已被停用」。

## 五、非功能性需求

### 5.1 性能

| 编号 | 指标 | 当前实现 |
| --- | --- | --- |
| NFR-P1 | 推荐调用不拖垮页面 | RestClient 连接超时 300ms、读超时 800ms（`app.recommend`） |
| NFR-P2 | 高频查询命中缓存 | 热门榜 Caffeine 60s（`maximumSize=32`），用户推荐 30s（`maximumSize=2000`） |
| NFR-P3 | 相似度计算可控 | 候选集上限 500 条，避免全表两两比较 |
| NFR-P4 | 分页上限 | 资源/用户/外链 `size` 最大 100，统计 `limit` 最大 50 |
| NFR-P5 | Python 相似度矩阵复用 | `RECO_CACHE_TTL_SECONDS` 默认 60s，线程锁双检避免重复计算 |

### 5.2 安全

| 编号 | 要求 | 实现 |
| --- | --- | --- |
| NFR-S1 | 认证 | JWT HS256，claims 含 `sub/username/realName/role/specialtyId`，默认 720 分钟过期 |
| NFR-S2 | 授权 | 后端 `JwtInterceptor` + `@RequireRole`，未登录 401、越权 403 |
| NFR-S3 | 密码存储 | BCrypt，禁止明文与哈希外泄 |
| NFR-S4 | SQL 注入 | 全部使用 MyBatis `#{}` 预编译参数，动态 SQL 只拼接固定片段 |
| NFR-S5 | 文件安全 | 扩展名白名单、UUID 重命名、`normalize + startsWith(root)` 防目录穿越，下载必须带 token 走接口 |
| NFR-S6 | 上传大小 | `max-file-size=200MB`、`max-request-size=500MB`，超限 413 |
| NFR-S7 | 外链安全 | 仅允许 http/https，不抓取内容；前端 `rel="noopener"` |
| NFR-S8 | 跨域 | `CORS_ALLOWED_ORIGINS` 外置，生产需收敛为实际域名 |

### 5.3 可用性

- 推荐是增强功能：Python 服务未启动时页面仍可检索、浏览、下载，推荐区显示「已降级热门」。
- 单个资源文件丢失不影响列表与详情，下载时返回 404「资源文件不存在」。
- 删除资源采取「先清关联、再删文件、再删主记录」，避免悬挂数据。
- 统一异常处理把未捕获异常转成 500 + 「服务器内部错误」，不向前端暴露堆栈。

### 5.4 可维护性

- 分层：`controller → service → mapper → entity`，入参用 `dto` 包中的 record，实体不直接接收外部参数。
- 配置外置：数据库、JWT、存储目录、扩展名、超时、阈值、缓存时长、CORS、种子数据全部走环境变量。
- 存储抽象：`StorageService` 接口 + `LocalStorageService` 实现，换 MinIO/OSS 只加实现类。
- 统一返回 `ApiResult<T>`、统一异常 `GlobalExceptionHandler`、业务异常 `BizException` 带错误码。
- 字典集中：`frontend/src/utils/dict.js` 与后端 `Enums.java` 一一对应。

### 5.5 兼容性

| 项 | 要求 |
| --- | --- |
| 浏览器 | Chrome / Edge 近两年版本（Vue 3 + ES2020） |
| JDK | 21（Lombok 1.18.34 在 JDK 23+ 存在兼容问题） |
| 数据库 | 开发 H2 2.2（MySQL 兼容模式），生产 MySQL 8.0，切换只改 4 个环境变量 |
| 部署 | 支持本地三进程启动，也支持 Docker Compose 一键四容器 |
| 接口风格 | RESTful + JSON，统一 `{code,message,data}`，便于前端与第三方复用 |

## 六、需求追踪矩阵

| 需求编号 | 需求 | 接口 | 前端页面/位置 | 验证用例 |
| --- | --- | --- | --- | --- |
| FR-1.1~1.5 | 课程目录与竞赛分类维护 | `/api/catalog/**` | `Catalog.vue`（`/catalog`，ADMIN/TEACHER） | BT-04（取课程列表） |
| FR-1.6 | 章节资源地图 | `GET /api/catalog/courses/{courseId}/map` | `CourseMap.vue`（`/course-map`） | MT-09 |
| FR-2.1/2.2 | 单文件与批量上传 | `POST /api/resources`、`/batch` | `Upload.vue` | BT-04、MT-04 |
| FR-2.3 | 修改元数据并重新审核 | `PUT /api/resources/{id}` | `Upload.vue` / 详情页编辑 | 代码审查 + MT-05 |
| FR-2.4 | 删除资源 | `DELETE /api/resources/{id}` | `Upload.vue` / 详情页 | 手工验证 |
| FR-2.5/2.6 | 审核与上下架 | `/api/admin/resources/{id}/audit`、`/shelf` | `Audit.vue` | BT-04、MT-05 |
| FR-3.1~3.4 | 竞赛资料与备赛专区 | `/api/catalog/competitions`、`/api/competitions` | `CompetitionZone.vue`（`/competitions`）、`Catalog.vue` | 手工验证 + Swagger |
| FR-4.1~4.6 | 外部学习链接 | `/api/links`、`/api/admin/links` | `Links.vue`（`/links`）、`Audit.vue` 外链页签 | BT-05、MT-10 |
| FR-5.1~5.5 | 审核与相似度提示 | `/api/admin/resources/{id}/similar`、`/api/resources/similar-hint` | `Audit.vue` 查重弹窗、`ResourceDetail.vue` 相似资源卡片 | BT-07、ST-01~04 |
| FR-6.1/6.2 | 多条件检索与详情 | `GET /api/resources`、`/api/resources/{id}` | `ResourceList.vue`、`ResourceDetail.vue` | BT-01、MT-02 |
| FR-6.3~6.5 | 浏览/收藏/下载 | `/view`、`/favorite`、`/download` | `ResourceList.vue`、`ResourceDetail.vue` | MT-02 |
| FR-6.6 | 个性化推荐与降级 | `GET /api/recommend` | `ResourceList.vue` 推荐区 | BT-03、PT-01~07 |
| FR-7.1~7.8 | 统计与导出 | `/api/admin/stats/**` | `Stats.vue` | BT-09、MT-06 |
| FR-8.1~8.5 | 用户管理 | `/api/admin/users/**` | `Users.vue`（`/users`） | BT-06、BT-08 |
| FR-8.6~8.8 | 个人中心 | `/api/me/**` | `Favorites.vue`（`/favorites`） | MT-10 |
| NFR-S1/S2 | 认证与授权 | 拦截器 | 路由守卫 `router/index.js` | BT-02、BT-08 |
| NFR-P1/P2 | 推荐超时与缓存 | `RecommendService`、`RecommendCache` | 推荐区来源标签 | BT-03、PT-05 |

## 七、边界、假设与约束

### 7.1 已明确的边界

1. **外链不抓取内容**：只保存标题、标签、URL，因此不存在第三方页面快照与全文检索。
2. **推荐冷启动分两层**：Java 端在行为数为 0 时直接返回热门；Python 端在用户物品数小于 `MIN_BEHAVIORS`（默认 2）时返回 `cold` 与空列表，Java 会把它当作空结果降级为 `fallback-empty`。行为数为 1 的用户因此展示热门榜，而不是报错。
3. **文件存本地磁盘**：当前 `LocalStorageService` 落盘，未接对象存储；数据库只存相对路径。
4. **统计趋势在 Java 侧按天分组**：为兼容 H2 与 MySQL 的日期函数差异，数据量大时应下推到 SQL（见 design.md 第 9 节）。
5. **前端页面覆盖**：`frontend/src/views` 共 14 个页面文件，`router/index.js` 配置 11 条业务路由（资源检索、资源详情、竞赛专区、章节地图、学习链接、个人中心、上传、审核、统计、课程目录、用户管理），前端构建产物可通过 `npm run build` 生成；角色菜单由 `meta.roles` 控制显示，真实权限仍由后端 `@RequireRole` 判定。

### 7.2 假设

- 学院用户规模为千级，资源量为万级，单机部署即可满足；因此缓存选 Caffeine 而非 Redis。
- 资源上传以课件、讲义、真题、代码包为主，单文件不超过 200MB。
- 用户行为可视为隐式反馈（浏览/收藏/下载），不采集评分与评论。

### 7.3 后续可扩展方向（未实现）

- 相似度从字面匹配升级为语义向量（embedding），解决「机器学习」与「ML」判不出的问题。
- 推荐离线评估（Precision@K / Recall@K）与相似度矩阵离线预计算 + Redis。
- 对象存储替换本地磁盘（新增 `StorageService` 实现即可）。
- 基于资源摘要的 RAG 问答与标签补全。

## 八、验收标准

| 编号 | 验收项 | 通过条件 |
| --- | --- | --- |
| AC-1 | 登录与鉴权 | 三类账号可登录；未登录访问业务接口返回 401；学生访问 `/api/admin/**` 返回 403 |
| AC-2 | 上传-审核-上架 | 教师上传后为 `PENDING`/`OFF`；管理员通过并上架后学生检索可见 |
| AC-3 | 修改重审 | 已通过资源被上传者修改后回到 `PENDING` 且 `OFF` |
| AC-4 | 外链审核 | 学生提交为 `PENDING`，管理员通过后出现在 `GET /api/links` |
| AC-5 | 查重提示 | 标题高度相似的资源在 `/similar` 与 `/similar-hint` 中返回相似度与依据 |
| AC-6 | 推荐与降级 | Python 正常时 `source=cf`；停止 Python 后 `source=fallback-error` 且返回热门资源；新用户 `cold-start-hot` |
| AC-7 | 统计 | 概览返回 15 项指标；趋势天数补齐；低活跃 CSV 可下载且 Excel 打开不乱码 |
| AC-8 | 数据安全 | 用户列表不返回 `passwordHash`；下载文件必须带 token |
| AC-9 | 自动化测试 | 后端 16 个测试、推荐服务 7 个测试全部通过（见 test-report.md） |
