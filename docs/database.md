# 数据库设计说明书

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0；建表脚本 `backend/src/main/resources/schema.sql`（H2）、`backend/sql/mysql-schema.sql`（MySQL 8.0）
> 关联文档：[requirements.md](requirements.md)、[design.md](design.md)、[api.md](api.md)

## 一、设计概述

### 1.1 设计原则

1. **统一资源模型**：教学资源与竞赛资料共用 `resource_item`，用 `type` 区分归属字段。审核、上下架、统计、推荐、行为记录只维护一套逻辑，避免四套重复代码。
2. **状态分离**：`audit_status`（内容是否合规）与 `shelf_status`（当前是否展示）分开。审核通过但过期下架的资源仍保留，重新上架无需再审；驳回则强制下架。
3. **逻辑外键**：表间只存 id，不建物理外键，引用完整性由 Service 层校验（与课程实训项目的工程约定一致），便于批量导入与迁移。
4. **原子计数**：浏览/下载/收藏计数用 SQL 行内自增（`view_count = view_count + 1`），避免并发「读-改-写」丢更新；收藏数用 `CASE WHEN` 兜底不为负。
5. **文件与元数据分离**：数据库只存 `file_path` 相对路径与 `file_name/file_size`，文件落磁盘（或对象存储），下载统一走鉴权接口。
6. **行为即数据**：`user_behavior` 是协同过滤的唯一数据源，与 `favorite` 解耦（收藏是业务状态，行为是推荐信号）。

### 1.2 表清单

共 12 张表，按职责分四组：

| 分组 | 表 | 说明 |
| --- | --- | --- |
| 组织与目录 | `specialty`、`course`、`chapter`、`course_offering`、`competition_category` | 专业方向 → 课程 → 章节 → 学期开课；竞赛分类挂在专业方向下 |
| 账号 | `sys_user` | 用户与角色，密码 BCrypt 哈希 |
| 资源与外链 | `resource_item`、`resource_audit`、`external_link` | 资源主表、审核日志、外部学习链接 |
| 行为与收藏 | `user_behavior`、`favorite`、`link_favorite` | 隐式反馈、资源收藏、链接收藏 |

### 1.3 ER 图

```mermaid
erDiagram
    SPECIALTY ||--o{ COURSE : "开设"
    SPECIALTY ||--o{ COMPETITION_CATEGORY : "归属方向"
    COURSE ||--o{ CHAPTER : "包含章节"
    COURSE ||--o{ COURSE_OFFERING : "学期开课"
    COURSE ||--o{ RESOURCE_ITEM : "教学资源"
    CHAPTER ||--o{ RESOURCE_ITEM : "章节资源"
    COMPETITION_CATEGORY ||--o{ RESOURCE_ITEM : "竞赛资料"
    SYS_USER ||--o{ RESOURCE_ITEM : "上传"
    SYS_USER ||--o{ RESOURCE_AUDIT : "审核"
    RESOURCE_ITEM ||--o{ RESOURCE_AUDIT : "审核记录"
    SYS_USER ||--o{ USER_BEHAVIOR : "产生行为"
    RESOURCE_ITEM ||--o{ USER_BEHAVIOR : "被访问"
    SYS_USER ||--o{ FAVORITE : "收藏资源"
    RESOURCE_ITEM ||--o{ FAVORITE : "被收藏"
    SYS_USER ||--o{ LINK_FAVORITE : "收藏链接"
    EXTERNAL_LINK ||--o{ LINK_FAVORITE : "被收藏"
    SYS_USER ||--o{ EXTERNAL_LINK : "提交链接"
```

说明：图中为逻辑关系（无物理外键）。`resource_item` 与 `course`/`chapter`/`competition_category` 的连线按 `type` 二选一生效：`TEACHING` 使用 `course_id`（可选 `chapter_id`），`COMPETITION` 使用 `competition_category_id`。

## 二、表结构详细设计

> 类型以 MySQL 8.0 脚本为准；H2 脚本使用 `TIMESTAMP`、`DECIMAL` 等兼容写法。所有表均使用 `id BIGINT AUTO_INCREMENT` 主键、`utf8mb4` 字符集、`InnoDB` 引擎。

### 2.1 specialty（专业方向）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| name | VARCHAR(100) | NOT NULL | 专业名称，如「软件工程」 |
| code | VARCHAR(32) | 可空 | 专业代码，如 `SE` |
| description | VARCHAR(500) | 可空 | 专业简介 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

索引：主键。删除前置校验：存在课程时禁止删除（`CatalogService.deleteSpecialty`）。

### 2.2 course（课程）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| specialty_id | BIGINT | 可空，逻辑外键 → `specialty.id` | 所属专业方向 |
| code | VARCHAR(32) | 可空 | 课程代码，如 `SE301` |
| name | VARCHAR(150) | NOT NULL | 课程名称 |
| description | VARCHAR(500) | 可空 | 课程简介 |
| credit | DECIMAL(4,1) | 可空，≥0（DTO 校验） | 学分 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_course_specialty(specialty_id)`，支撑「按专业筛课程」。删除前置校验：存在章节或资源时禁止删除。

### 2.3 chapter（章节）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| course_id | BIGINT | NOT NULL，逻辑外键 → `course.id` | 所属课程 |
| sort_no | INT | 默认 1 | 章节序号，列表按此升序 |
| title | VARCHAR(150) | NOT NULL | 章节标题 |
| description | VARCHAR(500) | 可空 | 章节说明 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_chapter_course(course_id)`。资源上传时若填写 `chapter_id`，Service 会校验章节确实属于所选课程。

### 2.4 course_offering（学期开课）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| course_id | BIGINT | NOT NULL，逻辑外键 | 课程 |
| semester | VARCHAR(32) | NOT NULL | 学期，如 `2026-2027-1` |
| class_name | VARCHAR(64) | 可空 | 班级，如「软件 2301」 |
| teacher_id | BIGINT | 可空，逻辑外键 → `sys_user.id` | 任课教师 |
| status | VARCHAR(16) | 默认 `OPEN` | `OPEN` 开课中 / `CLOSED` 已结课 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_offering_course(course_id, semester)`，支撑按课程+学期查询。

### 2.5 competition_category（竞赛分类）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| name | VARCHAR(150) | NOT NULL | 竞赛名称，如「蓝桥杯全国软件和信息技术专业人才大赛」 |
| level | VARCHAR(32) | 可空 | 级别，前端建议值：国家级/省级/校级/行业级 |
| course_direction_id | BIGINT | 可空，逻辑外键 → `specialty.id` | 关联专业方向 |
| description | VARCHAR(500) | 可空 | 竞赛简介 |
| created_by | BIGINT | 可空 | 创建人（教师或管理员） |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

删除前置校验：存在竞赛资料时禁止删除。

### 2.6 sys_user（用户）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| username | VARCHAR(64) | NOT NULL, UNIQUE | 登录名，3-32 位字母数字下划线 |
| password_hash | VARCHAR(100) | NOT NULL | BCrypt 哈希，`@JsonIgnore` 永不返回 |
| real_name | VARCHAR(64) | 可空 | 姓名 |
| role | VARCHAR(16) | NOT NULL | `ADMIN` / `TEACHER` / `STUDENT` |
| specialty_id | BIGINT | 可空 | 所属专业方向 |
| status | VARCHAR(16) | 默认 `ACTIVE` | `ACTIVE` 正常 / `DISABLED` 停用 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |

索引：`uk`（username 唯一）。业务约束：至少保留一个 `ACTIVE` 的 ADMIN；不能删除当前登录账号；不能取消自己的管理员角色。

### 2.7 resource_item（资源主表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| type | VARCHAR(16) | NOT NULL | `TEACHING` 教学资源 / `COMPETITION` 竞赛资料 |
| category | VARCHAR(32) | NOT NULL | 资源类别，见 3.3 字典 |
| title | VARCHAR(200) | NOT NULL | 标题（查重的主要依据） |
| description | VARCHAR(1000) | 可空 | 说明，同时参与关键词检索 |
| course_id | BIGINT | 可空 | 教学资源所属课程 |
| chapter_id | BIGINT | 可空 | 教学资源所属章节，必须属于 `course_id` |
| competition_category_id | BIGINT | 可空 | 竞赛资料所属竞赛分类 |
| uploader_id | BIGINT | 可空 | 上传者，用于「只能改自己的资源」校验 |
| version | VARCHAR(32) | 可空 | 版本号，如 `v1.0`、`2025` |
| tags | VARCHAR(300) | 可空 | 逗号分隔标签，参与检索与查重 |
| file_name | VARCHAR(255) | 可空 | 原始文件名（下载时回填） |
| file_path | VARCHAR(500) | 可空 | 相对存储路径 `type/yyyy-MM/uuid.ext` |
| file_size | BIGINT | 可空 | 字节数 |
| external_url | VARCHAR(500) | 可空 | 外部链接（可与文件二选一） |
| audit_status | VARCHAR(16) | 默认 `PENDING` | `PENDING` / `APPROVED` / `REJECTED` |
| audit_remark | VARCHAR(500) | 可空 | 最近一次审核备注 |
| shelf_status | VARCHAR(8) | 默认 `OFF` | `ON` 已上架 / `OFF` 已下架 |
| view_count | INT | 默认 0 | 浏览次数 |
| download_count | INT | 默认 0 | 下载次数 |
| favorite_count | INT | 默认 0 | 收藏次数 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | 默认 CURRENT_TIMESTAMP | 更新时间（应用层显式赋值） |

索引：

| 索引 | 字段 | 理由 |
| --- | --- | --- |
| `idx_resource_type_status` | `(type, audit_status, shelf_status)` | 学生端检索固定 `APPROVED + ON`，管理端按审核状态筛，最左前缀可复用 |
| `idx_resource_course` | `course_id` | 按课程筛选、按课程统计 |
| `idx_resource_chapter` | `chapter_id` | 章节维度筛选 |
| `idx_resource_competition` | `competition_category_id` | 竞赛专区聚合与按竞赛统计 |
| `idx_resource_created` | `created_at` | 列表倒序、近 N 天趋势、查重候选集 |

> H2 脚本另外声明了 `idx_behavior_*`、`idx_favorite_user`、`idx_link_favorite_user` 等普通索引；MySQL 脚本中收藏表使用唯一索引，二者语义一致。

### 2.8 resource_audit（审核日志）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| resource_id | BIGINT | NOT NULL | 被审核资源 |
| auditor_id | BIGINT | NOT NULL | 审核人 |
| action | VARCHAR(16) | NOT NULL | `APPROVE` / `REJECT` |
| remark | VARCHAR(500) | 可空 | 审核备注 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 审核时间 |

索引：`idx_audit_resource(resource_id)`。只追加不修改，删除资源时同步清理。该表保证「谁在什么时候以什么理由通过了哪份资源」可追溯。

### 2.9 external_link（外部学习链接）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| title | VARCHAR(200) | NOT NULL | 链接标题 |
| url | VARCHAR(500) | NOT NULL | 仅 http/https，Service 校验 host |
| tags | VARCHAR(300) | 可空 | 标签 |
| description | VARCHAR(500) | 可空 | 说明 |
| submitter_id | BIGINT | 可空 | 提交人 |
| status | VARCHAR(16) | 默认 `PENDING` | `PENDING` / `APPROVED` / `REJECTED` |
| audit_remark | VARCHAR(500) | 可空 | 审核备注 |
| favorite_count | INT | 默认 0 | 收藏数 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 提交时间 |
| updated_at | DATETIME | 默认 CURRENT_TIMESTAMP | 更新时间（审核时刷新） |

索引：`idx_link_status(status, created_at)`，支撑「待审列表 + 时间倒序」。学生提交为 `PENDING`，教师/管理员提交直接 `APPROVED`。

### 2.10 user_behavior（用户行为）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| user_id | BIGINT | NOT NULL | 用户 |
| resource_id | BIGINT | NOT NULL | 资源 |
| behavior_type | VARCHAR(16) | NOT NULL | `VIEW` / `FAVORITE` / `DOWNLOAD` |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 发生时间 |

索引：`idx_behavior_user(user_id)`、`idx_behavior_resource(resource_id)`、`idx_behavior_time(created_at)`。

设计说明：

- **只追加**，不去重、不更新。同一用户多次浏览会产生多条记录，协同过滤按权重累加，天然表达「关注强度」。
- 取消收藏**不删除**历史行为，只移除 `favorite` 记录并维护计数；推荐仍可参考历史兴趣。
- 推荐服务只读取 `APPROVED + ON` 资源的行为（SQL 中 JOIN `resource_item` 过滤）。

### 2.11 favorite（资源收藏）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| user_id | BIGINT | NOT NULL | 用户 |
| resource_id | BIGINT | NOT NULL | 资源 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 收藏时间 |

索引：`UNIQUE KEY uk_favorite_user_resource(user_id, resource_id)`，从数据库层保证「同一用户对同一资源只会有一条收藏」，配合 Service 的先查后插，避免重复收藏与计数漂移。

### 2.12 link_favorite（链接收藏）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| user_id | BIGINT | NOT NULL | 用户 |
| link_id | BIGINT | NOT NULL | 外链 |
| created_at | DATETIME | 默认 CURRENT_TIMESTAMP | 收藏时间 |

索引：`UNIQUE KEY uk_link_favorite(user_id, link_id)`，作用同上。

## 三、枚举字典

> 后端定义于 `com.college.reshub.common.Enums`，前端对应 `frontend/src/utils/dict.js`，两侧必须同步修改。

### 3.1 角色 role

| 值 | 含义 | 说明 |
| --- | --- | --- |
| `ADMIN` | 管理员 | 全部管理权限 |
| `TEACHER` | 教师 | 上传、维护自己资源、维护章节与竞赛分类 |
| `STUDENT` | 学生 | 检索、浏览、下载、收藏、提交外链 |

### 3.2 用户状态 status

| 值 | 含义 |
| --- | --- |
| `ACTIVE` | 正常，可登录 |
| `DISABLED` | 停用，登录返回 403「账号已被停用」 |

### 3.3 资源类型 type

| 值 | 含义 | 归属字段 |
| --- | --- | --- |
| `TEACHING` | 教学资源 | `course_id`（必填）、`chapter_id`（可选） |
| `COMPETITION` | 竞赛资料 | `competition_category_id`（必填） |

### 3.4 资源类别 category

| 值 | 中文 | 典型场景 |
| --- | --- | --- |
| `COURSEWARE` | 课件 | 教学资源 |
| `LAB_GUIDE` | 实验指导 | 教学资源 |
| `CODE_SAMPLE` | 代码示例 | 教学资源 |
| `TRAINING_DOC` | 实训文档 | 教学资源 |
| `EXAM_PAPER` | 试卷/真题 | 教学资源 |
| `NOTICE` | 竞赛通知 | 竞赛资料 |
| `PAST_PAPER` | 历年真题 | 竞赛资料 |
| `PREP_HANDOUT` | 备赛讲义 | 竞赛资料 |
| `AWARD_CASE` | 获奖案例 | 竞赛资料 |

### 3.5 审核状态 audit_status

| 值 | 含义 | 可执行动作 |
| --- | --- | --- |
| `PENDING` | 待审核 | 通过 / 驳回 |
| `APPROVED` | 已通过 | 上架 / 下架；修改后回到 `PENDING` |
| `REJECTED` | 已驳回 | 只能修改后重新提交（回到 `PENDING`） |

### 3.6 上下架状态 shelf_status

| 值 | 含义 | 约束 |
| --- | --- | --- |
| `ON` | 已上架 | 必须 `audit_status='APPROVED'` |
| `OFF` | 已下架 | 新上传、驳回、修改后自动置为 `OFF` |

### 3.7 行为类型 behavior_type

| 值 | 含义 | 推荐权重 |
| --- | --- | --- |
| `VIEW` | 浏览 | 1 |
| `FAVORITE` | 收藏 | 2 |
| `DOWNLOAD` | 下载 | 3 |

### 3.8 审核动作 action

| 值 | 含义 |
| --- | --- |
| `APPROVE` | 通过（资源置 `APPROVED`；外链置 `APPROVED`） |
| `REJECT` | 驳回（资源置 `REJECTED` 并强制下架） |

### 3.9 外链状态 status

与审核状态取值相同：`PENDING` / `APPROVED` / `REJECTED`，但只表示链接可用性。

### 3.10 开课状态 status

| 值 | 含义 |
| --- | --- |
| `OPEN` | 开课中（默认） |
| `CLOSED` | 已结课 |

## 四、典型 SQL 与查询设计

### 4.1 多条件检索（学生端）

对应 `backend/src/main/resources/mapper/ResourceSearchMapper.xml`，非管理员固定追加 `APPROVED + ON`：

```sql
SELECT id, type, category, title, description, course_id, chapter_id,
       competition_category_id, uploader_id, version, tags, file_name,
       file_path, file_size, external_url, audit_status, audit_remark,
       shelf_status, view_count, download_count, favorite_count,
       created_at, updated_at
FROM resource_item
WHERE audit_status = 'APPROVED'
  AND shelf_status = 'ON'
  AND type = 'TEACHING'                    -- 可选：<if test="type != null">
  AND category = 'COURSEWARE'              -- 可选
  AND course_id = 1                        -- 可选
  AND chapter_id = 2                       -- 可选
  AND (title LIKE CONCAT('%', '拦截器', '%')
       OR tags LIKE CONCAT('%', '拦截器', '%')
       OR description LIKE CONCAT('%', '拦截器', '%'))
ORDER BY created_at DESC, id DESC
LIMIT 12 OFFSET 0;
```

索引命中：`idx_resource_type_status` 过滤可见性，`idx_resource_course` 处理课程条件；`LIKE '%关键词%'` 无法走前缀索引，是当前设计的已知代价（资源量为万级时可接受，后续可接全文索引或搜索引擎）。

### 4.2 热门榜（推荐降级与统计共用）

```sql
SELECT *
FROM resource_item
WHERE audit_status = 'APPROVED' AND shelf_status = 'ON'
ORDER BY view_count DESC, download_count DESC, favorite_count DESC
LIMIT 12;
```

### 4.3 低活跃资源

活跃度 = `view_count + download_count * 3 + favorite_count * 2`：

```sql
SELECT id, title, type, category, view_count, download_count, favorite_count,
       (view_count + download_count * 3 + favorite_count * 2) AS activity_score,
       created_at
FROM resource_item
WHERE audit_status = 'APPROVED' AND shelf_status = 'ON'
ORDER BY activity_score ASC
LIMIT 20;
```

`StatsService.topResources` 使用同一表达式改为 `DESC` 得到热门榜；`lowActivityCsv` 复用该结果生成带 UTF-8 BOM 的 CSV。

### 4.4 按课程统计

```sql
SELECT c.id, c.name,
       COUNT(r.id)                                  AS resource_count,
       COALESCE(SUM(r.view_count), 0)               AS view_total,
       COALESCE(SUM(r.download_count), 0)           AS download_total,
       COALESCE(SUM(r.favorite_count), 0)           AS favorite_total,
       COALESCE(SUM(r.view_count + r.download_count * 3 + r.favorite_count * 2), 0) AS activity_score
FROM course c
LEFT JOIN resource_item r ON r.course_id = c.id AND r.type = 'TEACHING'
GROUP BY c.id, c.name
ORDER BY resource_count DESC;
```

> 当前实现由 `StatsService.byCourse` 在 Java 中分组（为兼容 H2 与 MySQL 的日期/聚合差异），SQL 仅作等价说明；数据量增大时应下推到数据库并加索引。

### 4.5 协同过滤行为读取（Python 端）

```sql
SELECT b.user_id, b.resource_id, b.behavior_type
FROM user_behavior b
JOIN resource_item r ON r.id = b.resource_id
WHERE r.audit_status = 'APPROVED' AND r.shelf_status = 'ON';
```

### 4.6 收藏去重与计数

```sql
-- 收藏（先查后插，唯一索引兜底）
INSERT INTO favorite (user_id, resource_id, created_at) VALUES (?, ?, NOW());

-- 计数 +1
UPDATE resource_item SET favorite_count = favorite_count + 1 WHERE id = ?;

-- 取消收藏：计数不为负
UPDATE resource_item
SET favorite_count = CASE WHEN favorite_count > 0 THEN favorite_count - 1 ELSE 0 END
WHERE id = ?;
```

### 4.7 审核落库

```sql
UPDATE resource_item
SET audit_status = 'APPROVED', audit_remark = ?, updated_at = NOW()
WHERE id = ?;

INSERT INTO resource_audit (resource_id, auditor_id, action, remark, created_at)
VALUES (?, ?, 'APPROVE', ?, NOW());
```

## 五、数据一致性与运维

| 关注点 | 处理方式 |
| --- | --- |
| 资源删除 | `ResourceService.delete` 事务内依次删除 `favorite`、`user_behavior`、`resource_audit`、磁盘文件、`resource_item` |
| 外链删除 | 先删 `link_favorite`，再删 `external_link` |
| 审核一致性 | 状态更新与 `resource_audit` 写入在同一事务 |
| 计数漂移 | 计数以 `favorite`/`user_behavior` 为准可重算；当前用原子 SQL 降低漂移概率 |
| 演示数据 | `DataInitializer` 在 `sys_user` 为空且 `SEED_ENABLED=true` 时写入：3 个专业、3 门课程、4 个章节、3 条开课、3 个竞赛分类、7 个用户、9 条资源、14 条行为、3 条外链 |
| 备份 | MySQL 用 `mysqldump`；上传目录直接打包（见 deployment.md） |

**容量估算**（答辩可讲）：千级用户、万级资源、十万级行为时，`resource_item` 约几十 MB、`user_behavior` 约十几 MB，单机 MySQL 完全够用；瓶颈在 Python 每次全量重算相似度，届时改为离线任务 + Redis。

## 六、与代码的对应关系

| 表 | 实体 | Mapper |
| --- | --- | --- |
| `specialty` | `entity/Specialty` | `SpecialtyMapper` |
| `course` | `entity/Course` | `CourseMapper` |
| `chapter` | `entity/Chapter` | `ChapterMapper` |
| `course_offering` | `entity/CourseOffering` | `CourseOfferingMapper` |
| `competition_category` | `entity/CompetitionCategory` | `CompetitionCategoryMapper` |
| `sys_user` | `entity/SysUser` | `SysUserMapper` |
| `resource_item` | `entity/Resource` | `ResourceMapper` + `ResourceSearchMapper`（XML） |
| `resource_audit` | `entity/ResourceAudit` | `ResourceAuditMapper` |
| `external_link` | `entity/ExternalLink` | `ExternalLinkMapper` |
| `user_behavior` | `entity/UserBehavior` | `UserBehaviorMapper` |
| `favorite` | `entity/Favorite` | `FavoriteMapper` |
| `link_favorite` | `entity/LinkFavorite` | `LinkFavoriteMapper` |

MyBatis-Plus 开启 `map-underscore-to-camel-case=true`，数据库 `chapter_id` 自动映射为 `chapterId`；主键策略 `id-type: auto`；分页由 `MybatisPlusConfig` 中的 `PaginationInnerInterceptor` 提供。
