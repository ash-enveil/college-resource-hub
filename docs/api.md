# 接口文档

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0（Spring Boot 3.3.5）
> 关联文档：[requirements.md](requirements.md)、[design.md](design.md)、[database.md](database.md)
> 在线调试：启动后端后访问 `http://127.0.0.1:8080/swagger-ui.html`（OpenAPI 描述：`/v3/api-docs`）

## 一、通用约定

### 1.1 基础信息

| 项 | 值 |
| --- | --- |
| Base URL（开发） | `http://127.0.0.1:8080` |
| Base URL（前端代理） | `/api`（Vite 代理到 8080，Nginx 反向代理到 `backend:8080`） |
| 编码 | UTF-8 |
| 请求体格式 | `application/json`（上传接口为 `multipart/form-data`） |
| 时间格式 | `yyyy-MM-dd HH:mm:ss`（Jackson 全局配置，时区 `Asia/Shanghai`） |
| 认证方式 | `Authorization: Bearer <JWT>` |

### 1.2 统一响应结构

所有 JSON 接口返回 `ApiResult<T>`：

```json
{
  "code": 0,
  "message": "ok",
  "data": {}
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | int | `0` 表示成功；非 0 为业务错误码，含义见第 11 节 |
| `message` | string | 成功固定 `ok`，失败为可读中文提示 |
| `data` | any | 业务数据，失败时为 `null` |

**HTTP 状态码与业务码的关系**：普通业务异常由 `GlobalExceptionHandler` 捕获，HTTP 返回 200，错误信息在 `code/message` 中；只有 `JwtInterceptor` 的未登录/越权会同时返回 HTTP 401/403。前端 `http.js` 两处都处理：HTTP 非 2xx 走错误分支，200 但 `code != 0` 也抛出错误。

### 1.3 分页结构

分页接口（`Page<T>`）的 `data` 结构：

```json
{
  "records": [],
  "total": 42,
  "size": 12,
  "current": 1,
  "pages": 4
}
```

| 参数 | 默认 | 约束 |
| --- | --- | --- |
| `page` | 1 | 最小 1 |
| `size` | 资源 12 / 管理端 20 | 1~100（服务端 `Math.min(100, Math.max(1, size))`） |

### 1.4 权限标记说明

| 标记 | 含义 |
| --- | --- |
| 公开 | 拦截器白名单，无需 token（仅 `/api/auth/login`、`/api/health`、`/api/public/**`） |
| 登录 | 任意已登录用户 |
| TEACHER/ADMIN | 方法或类上标注 `@RequireRole({"TEACHER","ADMIN"})` |
| ADMIN | 仅管理员 |

## 二、认证模块

### 2.1 登录

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `POST /api/auth/login` |
| 权限 | 公开 |
| 请求体 | `{"username":"student","password":"123456"}` |

字段校验：`username`、`password` 均 `@NotBlank`。

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "id": 4,
    "username": "student",
    "realName": "李同学",
    "role": "STUDENT",
    "specialtyId": 1
  }
}
```

错误：

| 场景 | code | message |
| --- | --- | --- |
| 用户名或密码错误 | 401 | 用户名或密码错误 |
| 账号被停用 | 403 | 账号已被停用 |
| 参数为空 | 400 | 用户名不能为空 / 密码不能为空 |

### 2.2 当前登录用户

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/auth/me` |
| 权限 | 登录 |
| 响应 | `LoginUser{id, username, realName, role, specialtyId}` |

### 2.3 健康检查

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/health` |
| 权限 | 公开 |
| 响应 | `{"status":"UP","service":"college-resource-hub"}` |
| 补充 | 容器健康检查使用 `/actuator/health` |

## 三、课程目录模块

> 读接口对所有登录用户开放，写接口按角色限制。专业/课程/开课写操作仅 ADMIN；章节与竞赛分类新增/编辑允许 TEACHER，竞赛分类删除仅 ADMIN。

### 3.1 专业方向

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/catalog/specialties` | 登录 | 列表，按 id 升序 |
| POST | `/api/catalog/specialties` | ADMIN | 新增 |
| PUT | `/api/catalog/specialties/{id}` | ADMIN | 编辑 |
| DELETE | `/api/catalog/specialties/{id}` | ADMIN | 删除（有课程时 400） |

请求体（`CatalogForms.SpecialtyForm`）：

```json
{ "name": "软件工程", "code": "SE", "description": "软件工程专业" }
```

| 字段 | 校验 |
| --- | --- |
| `name` | `@NotBlank`，≤100 |
| `code` | ≤32 |
| `description` | ≤500 |

### 3.2 课程

| 方法 | 路径 | 权限 | 参数/请求体 |
| --- | --- | --- | --- |
| GET | `/api/catalog/courses` | 登录 | `specialtyId`（可选） |
| POST | `/api/catalog/courses` | ADMIN | `CourseForm` |
| PUT | `/api/catalog/courses/{id}` | ADMIN | `CourseForm` |
| DELETE | `/api/catalog/courses/{id}` | ADMIN | 有章节或资源时 400 |

```json
{ "specialtyId": 1, "name": "Java Web 开发", "code": "SE301", "description": "Spring Boot 后端开发", "credit": 3.5 }
```

校验：`specialtyId` 必填且专业存在；`name` 必填 ≤150；`credit` ≥0。

### 3.3 章节

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/catalog/courses/{courseId}/chapters` | 登录 | 按 `sort_no`、`id` 升序 |
| POST | `/api/catalog/chapters` | TEACHER/ADMIN | 新增 |
| PUT | `/api/catalog/chapters/{id}` | TEACHER/ADMIN | 编辑 |
| DELETE | `/api/catalog/chapters/{id}` | TEACHER/ADMIN | 删除 |

```json
{ "courseId": 1, "title": "拦截器与权限控制", "sortNo": 3, "description": "JWT 与角色注解" }
```

### 3.4 学期开课

| 方法 | 路径 | 权限 | 参数 |
| --- | --- | --- | --- |
| GET | `/api/catalog/offerings` | 登录 | `semester`、`courseId`（均可选） |
| POST | `/api/catalog/offerings` | ADMIN | `OfferingForm` |
| PUT | `/api/catalog/offerings/{id}` | ADMIN | `OfferingForm` |
| DELETE | `/api/catalog/offerings/{id}` | ADMIN | — |

```json
{ "courseId": 1, "semester": "2026-2027-1", "className": "软件 2301", "teacherId": 2, "status": "OPEN" }
```

### 3.5 竞赛分类

| 方法 | 路径 | 权限 | 参数 |
| --- | --- | --- | --- |
| GET | `/api/catalog/competitions` | 登录 | `directionId`（可选，按专业方向过滤） |
| POST | `/api/catalog/competitions` | TEACHER/ADMIN | `CompetitionForm` |
| PUT | `/api/catalog/competitions/{id}` | TEACHER/ADMIN | 同上 |
| DELETE | `/api/catalog/competitions/{id}` | ADMIN | 有资料时 400 |

```json
{ "name": "蓝桥杯全国软件和信息技术专业人才大赛", "level": "国家级", "courseDirectionId": 1, "description": "算法与程序设计竞赛" }
```

### 3.6 章节资源地图

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/catalog/courses/{courseId}/map` |
| 权限 | 登录 |
| 说明 | 以章节为骨架聚合该课程已上架资源，计算覆盖率与缺口；课程不存在返回 404「课程不存在」 |

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "course": { "id": 1, "name": "Java Web 开发", "specialtyId": 1 },
    "chapterCount": 4,
    "coveredChapterCount": 3,
    "coverageRate": 75.0,
    "uncoveredChapterCount": 1,
    "resourcesWithoutChapter": 1,
    "nodes": [
      {
        "chapterId": 3,
        "title": "拦截器与权限控制",
        "sortNo": 3,
        "description": "JWT 与角色注解",
        "resourceCount": 2,
        "covered": true,
        "resources": [ { "id": 3, "title": "Spring Boot 登录与 JWT 示例代码" } ]
      }
    ]
  }
}
```

字段规则：只统计 `APPROVED + ON` 资源；`coverageRate` 保留 1 位小数；`resourcesWithoutChapter` 为 `chapter_id` 为空的已上架资源数；`nodes` 按章节 `sort_no` 升序。

## 四、资源检索与交互模块

### 4.1 多条件检索

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/resources` |
| 权限 | 登录 |
| 返回 | `Page<Resource>` |

| 参数 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| `type` | string | 否 | — | `TEACHING` / `COMPETITION` |
| `category` | string | 否 | — | 资源类别枚举 |
| `courseId` | long | 否 | — | 课程 |
| `chapterId` | long | 否 | — | 章节 |
| `competitionCategoryId` | long | 否 | — | 竞赛分类 |
| `keyword` | string | 否 | — | 标题/标签/说明模糊匹配 |
| `page` | long | 否 | 1 | 页码 |
| `size` | long | 否 | 12 | 每页条数，≤100 |

非管理员强制追加 `audit_status='APPROVED' AND shelf_status='ON'`；管理员走同一接口时不过滤，能看到未审核/已下架资源。

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "id": 1,
        "type": "TEACHING",
        "category": "COURSEWARE",
        "title": "Spring Boot 第 3 章 拦截器课件",
        "description": "拦截器与权限控制",
        "courseId": 1,
        "chapterId": 3,
        "competitionCategoryId": null,
        "uploaderId": 2,
        "version": "v1.0",
        "tags": "Spring Boot,拦截器,权限",
        "fileName": null,
        "filePath": "teaching/2026-12/6f1c....md",
        "fileSize": 20480,
        "externalUrl": null,
        "auditStatus": "APPROVED",
        "auditRemark": null,
        "shelfStatus": "ON",
        "viewCount": 128,
        "downloadCount": 32,
        "favoriteCount": 15,
        "createdAt": "2026-12-01 10:12:00",
        "updatedAt": "2026-12-01 10:12:00"
      }
    ],
    "total": 7,
    "size": 12,
    "current": 1,
    "pages": 1
  }
}
```

### 4.2 资源详情

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/resources/{id}` |
| 权限 | 登录 |
| 响应 | `{"resource": {...}, "favorite": true}` |

未上架资源只有上传者本人或管理员可见，其余返回 404「资源不存在或未上架」。

### 4.3 记录浏览

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `POST /api/resources/{id}/view` |
| 权限 | 登录 |
| 副作用 | `view_count + 1`，写 `user_behavior(VIEW)`，失效该用户推荐缓存与热门缓存 |
| 响应 | 更新后的资源对象（`viewCount` 已 +1） |

### 4.4 收藏 / 取消收藏

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `POST /api/resources/{id}/favorite` |
| 权限 | 登录 |
| 响应 | `{"favorite": true}` 表示当前已收藏 |

收藏时写 `favorite` + `favorite_count + 1` + `user_behavior(FAVORITE)`；取消时删除收藏记录、计数 -1（不为负）、清理推荐缓存。

### 4.5 下载文件

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/resources/{id}/download` |
| 权限 | 登录 |
| 响应 | 二进制流，`Content-Type: application/octet-stream`，`Content-Disposition: attachment; filename=...` |
| 副作用 | `download_count + 1`，写 `user_behavior(DOWNLOAD)` |

注意：该接口返回文件流而非 `ApiResult`，前端不能用 `window.open` 直接打开（不带 token 会 401），需用 `format.js` 中的 `downloadWithToken` 通过 `fetch` 带 Authorization 头再生成 Blob 下载。

错误：资源无文件 → 400「该资源没有可下载文件，请访问外部链接」；文件丢失 → 404「资源文件不存在」。

### 4.6 上传资源

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `POST /api/resources` |
| 权限 | TEACHER/ADMIN |
| 请求类型 | `multipart/form-data` |

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `file` | 否（与外链二选一） | 单文件 |
| `type` | 是 | `TEACHING` / `COMPETITION` |
| `category` | 是 | 资源类别枚举 |
| `title` | 是 | ≤200 |
| `description` | 否 | ≤1000 |
| `courseId` | 教学资源必填 | 课程 id |
| `chapterId` | 否 | 章节 id，必须属于 `courseId` |
| `competitionCategoryId` | 竞赛资料必填 | 竞赛分类 id |
| `version` | 否 | ≤32 |
| `tags` | 否 | ≤300，逗号分隔 |
| `externalUrl` | 否 | ≤500 |

响应：`{"resource": {...}}`，其中 `auditStatus=PENDING`、`shelfStatus=OFF`。

### 4.7 批量上传

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `POST /api/resources/batch` |
| 权限 | TEACHER/ADMIN |
| 请求类型 | `multipart/form-data` |
| 参数 | `files`（多个文件）+ 与单文件相同的元数据（无 `externalUrl`） |
| 响应 | `Resource[]` |

规则：多文件时标题取文件名（去扩展名）；单文件且填写了标题时用填写值。

### 4.8 修改资源元数据

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `PUT /api/resources/{id}` |
| 权限 | TEACHER/ADMIN（仅上传者本人或管理员） |
| 请求体 | `ResourceUpdateForm` |

```json
{
  "title": "Spring Boot 第 3 章 拦截器课件（修订版）",
  "description": "补充 JWT 示例",
  "category": "COURSEWARE",
  "courseId": 1,
  "chapterId": 3,
  "competitionCategoryId": null,
  "version": "v1.1",
  "tags": "Spring Boot,拦截器,权限,JWT",
  "externalUrl": null
}
```

校验：`title` 必填 ≤200；`description` ≤1000；`version` ≤32；`tags` ≤300；`externalUrl` ≤500。若原状态为 `APPROVED`，修改后自动变 `PENDING` 且 `OFF`。

### 4.9 删除资源

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `DELETE /api/resources/{id}` |
| 权限 | TEACHER/ADMIN（仅上传者本人或管理员） |
| 副作用 | 删除收藏、行为、审核日志、磁盘文件、主记录 |
| 响应 | `{"code":0,"message":"ok","data":null}` |

### 4.10 上传前查重提示

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/resources/similar-hint` |
| 权限 | TEACHER/ADMIN |

| 参数 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- |
| `title` | 是 | — | 待上传标题 |
| `tags` | 否 | — | 待上传标签 |
| `type` | 否 | — | 限定同类型比较 |
| `excludeId` | 否 | — | 编辑场景排除自身 |
| `limit` | 否 | 5 | 返回条数 |

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "resourceId": 3,
      "title": "Spring Boot 登录与 JWT 示例代码",
      "score": 0.87,
      "reason": "标题相似度 0.85，标签重合度 0.67"
    }
  ]
}
```

## 五、竞赛备赛专区

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/competitions` | 登录 | 各竞赛分类的专区概览 |
| GET | `/api/competitions/{id}` | 登录 | 单个专区详情 |

概览响应元素字段：`id`、`name`、`level`、`description`、`courseDirectionId`、`courseDirectionName`、`resourceCount`、`viewTotal`、`downloadTotal`，按资料数降序。

详情响应字段：`category`、`courseDirectionName`、`resourceCount`、`viewTotal`、`downloadTotal`、`favoriteTotal`、`categoryBreakdown`（九类资源计数，含 0）、`resources`（最近 20 条已上架资料）。

## 六、外部学习链接

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/links` | 登录 | 已通过审核的链接，`keyword` 匹配标题/标签，按收藏数、创建时间降序 |
| GET | `/api/links/mine` | 登录 | 我提交的链接（含待审/驳回） |
| POST | `/api/links` | 登录 | 提交链接 |
| POST | `/api/links/{id}/favorite` | 登录 | 收藏/取消收藏，返回 `{"favorite":bool}` |
| DELETE | `/api/links/{id}` | 登录 | 删除自己提交的链接；管理员可删任意 |

提交请求体（`LinkForm`）：

```json
{ "title": "Spring 官方指南", "url": "https://spring.io/guides", "tags": "Spring,指南", "description": "官方入门文档" }
```

| 字段 | 校验 |
| --- | --- |
| `title` | `@NotBlank`，≤200 |
| `url` | `@NotBlank`，≤500，必须是 http/https 且有 host |
| `tags` | ≤300 |
| `description` | ≤500 |

状态规则：学生提交 → `PENDING`；教师/管理员提交 → `APPROVED`。收藏仅对 `APPROVED` 链接开放。

## 七、推荐模块

| 项 | 内容 |
| --- | --- |
| 方法与路径 | `GET /api/recommend` |
| 权限 | 登录 |
| 参数 | `topN`（可选，默认取 `app.recommend.top-n`=12，服务端限制 1~50） |

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "items": [ { "id": 6, "title": "蓝桥杯 Java 组历年真题（2020-2025）", "viewCount": 320, "...": "..." } ],
    "source": "cf",
    "costMs": 37,
    "scores": { "6": 1.0, "2": 0.62 }
  }
}
```

`source` 取值：

| 值 | 含义 | 前端展示 |
| --- | --- | --- |
| `cf` | Python 协同过滤返回 | 协同过滤 |
| `cf-cache` | 命中 Java 端 30s 用户缓存 | 推荐缓存 |
| `cold-start-hot` | 用户行为数为 0 | 新用户热门 |
| `fallback-empty` | Python 返回空结果（含 `cold`） | 无推荐结果，已降级热门 |
| `fallback-error` | 超时/异常/5xx | 推荐服务异常，已降级热门 |

## 八、管理员：资源审核与查重

> 以下接口位于 `AdminController`，类级 `@RequireRole("ADMIN")`，非管理员一律 HTTP 403。

| 方法 | 路径 | 参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/admin/resources` | `type`、`auditStatus`、`keyword`、`page`=1、`size`=20 | 全量资源分页（不过滤可见性） |
| POST | `/api/admin/resources/{id}/audit` | 请求体 `{action, remark}` | 审核，写 `resource_audit` |
| POST | `/api/admin/resources/{id}/shelf` | `on=true/false` | 上架/下架 |
| GET | `/api/admin/resources/{id}/similar` | `limit`=5 | 疑似重复列表 |
| GET | `/api/admin/links` | `status`、`keyword`、`page`、`size` | 外链分页 |
| POST | `/api/admin/links/{id}/audit` | 请求体 `{action, remark}` | 外链审核 |
| DELETE | `/api/admin/links/{id}` | — | 删除外链（连带收藏） |

审核请求体（`AuditForm`）：`action` 必填（`APPROVE`/`REJECT`），`remark` ≤500。

审核响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": 5,
    "title": "机器学习导论期末试卷（A 卷）",
    "auditStatus": "APPROVED",
    "auditRemark": "内容合规",
    "shelfStatus": "OFF"
  }
}
```

错误：`action` 非法 → 400「审核动作必须是 APPROVE 或 REJECT」；未通过资源上架 → 400「未通过审核的资源不能上架」。

## 九、管理员：统计

| 方法 | 路径 | 参数 | 返回 |
| --- | --- | --- | --- |
| GET | `/api/admin/stats/overview` | — | 15 项指标对象 |
| GET | `/api/admin/stats/trend` | `days`=30（1~90） | `[{date,count}]` |
| GET | `/api/admin/stats/behavior` | `days`=30 | `[{date,VIEW,DOWNLOAD,FAVORITE}]` |
| GET | `/api/admin/stats/by-course` | `limit`=10（1~50） | 课程维度活跃度 |
| GET | `/api/admin/stats/by-competition` | `limit`=10 | 竞赛维度活跃度 |
| GET | `/api/admin/stats/top` | `limit`=10 | 热门资源 |
| GET | `/api/admin/stats/low-activity` | `limit`=20 | 低活跃资源 |
| GET | `/api/admin/stats/low-activity/export` | `limit`=50 | CSV 文件流（UTF-8 BOM） |

概览响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "resourceTotal": 9,
    "teachingTotal": 5,
    "competitionTotal": 4,
    "pendingAudit": 2,
    "approvedTotal": 7,
    "onShelfTotal": 7,
    "courseTotal": 3,
    "competitionCategoryTotal": 3,
    "userTotal": 7,
    "externalLinkTotal": 3,
    "viewTotal": 1076,
    "downloadTotal": 410,
    "favoriteTotal": 158,
    "linkApproved": 3,
    "linkPending": 0
  }
}
```

CSV 表头：`资源ID,标题,类型,类别,浏览,下载,收藏,活跃度,创建时间`，首字节为 BOM（`\uFEFF`），Excel 直接打开不乱码。

## 十、用户管理与个人中心

### 10.1 管理员：账号管理（ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/users` | `keyword`（用户名/姓名）、`role`、`page`、`size` |
| POST | `/api/admin/users` | 新增用户 |
| PUT | `/api/admin/users/{id}` | 编辑姓名/角色/专业/状态 |
| POST | `/api/admin/users/{id}/reset-password` | 重置密码 |
| DELETE | `/api/admin/users/{id}` | 删除用户 |

新增请求体（`UserForms.CreateForm`）：

```json
{ "username": "teacher3", "password": "123456", "realName": "刘老师", "role": "TEACHER", "specialtyId": 1, "status": "ACTIVE" }
```

校验：`username` 匹配 `^[a-zA-Z0-9_]{3,32}$`；`password` 6~64；`realName` 必填 ≤64；`role` 必须是三种角色之一。

列表响应中**不包含** `passwordHash`（`SysUser.passwordHash` 标注 `@JsonIgnore`）。

错误：用户名重复 → 400「用户名已存在」；删自己 → 400「不能删除当前登录账号」；删除最后一个启用管理员 → 400「系统至少需要保留一个启用状态的管理员」；取消自己的管理员角色 → 400「不能取消自己的管理员角色」。

### 10.2 个人中心（登录）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/me` | 概览：`user`、`favoriteCount`、`linkFavoriteCount`、`uploadCount`、`behaviorCount` |
| PUT | `/api/me` | 修改姓名 `{realName}` |
| PUT | `/api/me/password` | 修改密码 `{oldPassword,newPassword}`，新密码 6~64 |
| GET | `/api/me/favorites/resources` | 我收藏的资源（含 `favoritedAt`） |
| GET | `/api/me/favorites/links` | 我收藏的链接 |
| GET | `/api/me/uploads` | 我上传的资源（含待审/驳回） |
| GET | `/api/me/history` | 浏览/下载/收藏历史，`limit` 默认 30（≤100） |

改密错误：原密码错误 → 400「原密码不正确」；新旧相同 → 400「新密码不能与原密码相同」。

## 十一、错误码

| code | 典型场景 | 说明 |
| --- | --- | --- |
| 0 | 成功 | `message=ok` |
| 400 | 参数校验失败、业务规则不满足 | 如「教学资源必须关联课程」「用户名已存在」 |
| 401 | 未登录、token 过期或无效、登录密码错误 | 拦截器场景 HTTP 也是 401 |
| 403 | 角色越权、账号停用、操作他人资源 | 拦截器场景 HTTP 也是 403 |
| 404 | 资源/链接/用户不存在、文件丢失、接口不存在 | — |
| 405 | 请求方法不支持 | 携带具体方法名 |
| 413 | 上传超过大小限制 | 单文件 200MB / 请求 500MB |
| 500 | 未捕获异常 | 堆栈只写日志，前端只见「服务器内部错误」 |

## 十二、Swagger UI 调试

1. 启动后端（默认 8080），打开 `http://127.0.0.1:8080/swagger-ui.html`。
2. 展开 `POST /api/auth/login` → **Try it out** → 填入 `{"username":"admin","password":"123456"}` → Execute，复制返回的 `data.token`。
3. 点击右上角 **Authorize**，在 `bearerAuth` 中粘贴 token（不需要手写 `Bearer ` 前缀，Swagger 会自动加）→ Authorize。
4. 之后所有请求自动带 `Authorization: Bearer <token>`，可直接测试上传之外的 JSON 接口。
5. 上传接口需在 Swagger 中选文件；若浏览器限制，可用 curl：

```bash
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"teacher","password":"123456"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["data"]["token"])')

curl -X POST http://127.0.0.1:8080/api/resources \
  -H "Authorization: Bearer $TOKEN" \
  -F 'file=@./docs/api.md' \
  -F 'type=TEACHING' -F 'category=COURSEWARE' \
  -F 'title=接口文档示例' -F 'courseId=1' -F 'tags=文档,示例'
```

6. 接口分组标签：`课程目录`、`教学与竞赛资源`、`竞赛备赛专区`、`外部学习链接`、`管理员后台`、`用户与个人中心`（由 `@Tag` 定义，Swagger 按字母排序）。

## 十三、调用示例（curl）

```bash
# 1. 登录
curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"student","password":"123456"}'

# 2. 检索（带筛选）
curl -s -G http://127.0.0.1:8080/api/resources \
  -H "Authorization: Bearer $TOKEN" \
  --data-urlencode 'keyword=Spring' \
  --data-urlencode 'type=TEACHING' \
  --data-urlencode 'page=1' --data-urlencode 'size=12'

# 3. 推荐（观察 source 是否为 cf / fallback-error）
curl -s 'http://127.0.0.1:8080/api/recommend?topN=6' \
  -H "Authorization: Bearer $TOKEN"

# 4. 管理员审核
curl -s -X POST http://127.0.0.1:8080/api/admin/resources/5/audit \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"action":"APPROVE","remark":"内容合规"}'

# 5. 上架
curl -s -X POST 'http://127.0.0.1:8080/api/admin/resources/5/shelf?on=true' \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

## 十四、接口与代码对照

| 模块 | 控制器 | 服务 |
| --- | --- | --- |
| 认证 | `AuthController` | `AuthService`、`JwtUtil` |
| 课程目录 | `CatalogController` | `CatalogService` |
| 资源 | `ResourceController` | `ResourceService`、`SimilarityService`、`StorageService` |
| 竞赛专区 | `CompetitionController` | `CompetitionService` |
| 外链 | `LinkController`、`AdminController` | `LinkService` |
| 推荐 | `ResourceController#recommend` | `RecommendService`、`RecommendCache` |
| 统计 | `AdminController` | `StatsService` |
| 用户与个人中心 | `UserController` | `UserService` |
