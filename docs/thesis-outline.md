# 毕业论文写作提纲与素材

> 文档版本：v1.0（2026-12）
> 适用代码版本：`backend` 0.1.0、`recommend-service` 1.0.0、`frontend` 0.1.0
> 关联文档：[requirements.md](requirements.md)、[design.md](design.md)、[database.md](database.md)、[test-report.md](test-report.md)、[defense-qa.md](defense-qa.md)

## 一、论文题目与定位

**题目**：基于 Spring Boot 的学院课程与竞赛资源管理平台的设计与实现

**一句话定位**：面向学院内部，把「课程目录 + 教学资源 + 竞赛备赛资料 + 外部学习链接」收口到统一模型，配套审核、查重、检索、协同过滤推荐与统计分析的 Web 平台。

**不要写成**：通用文件网盘、在线课程平台、商城推荐系统。论文里要反复强调「学院场景 + 资源治理 + 可解释推荐」。

## 二、摘要要点

按「背景问题 → 做了什么 → 怎么做的 → 结果与价值」四段式，控制在 400~600 字：

1. **背景**：教学资料分散在教师电脑与聊天群，版本混乱、重复上传、竞赛资料靠私下传递；管理员缺少资源建设与使用情况的度量手段。
2. **工作**：设计并实现 B/S 平台，包含课程目录、教学资源、竞赛资料、外部链接、审核与查重、检索与推荐、统计七个模块，配套用户管理与个人中心。
3. **技术**：后端 Spring Boot 3.3 + MyBatis-Plus + MySQL/H2，前端 Vue 3 + Element Plus + ECharts，算法侧 Python FastAPI 实现 item-based 协同过滤；JWT + RBAC 做权限，Caffeine 做缓存，Docker Compose 部署。
4. **关键设计**：教学资源与竞赛资料共用 `resource_item` 表；审核与上下架状态分离；修改已通过资源强制重新审核；标题字符二元组余弦 + 标签 Jaccard 做查重提示；推荐服务超时/异常/空结果统一降级热门榜，并在响应中标记来源。
5. **结果**：后端 16 个测试与推荐服务 7 个测试全部通过；推荐服务停止时接口仍在百毫秒内返回热门榜；完成 Docker 一键部署与 CI。
6. **价值**：资源从「个人保存」变为「学院资产」，审核链路可追溯，推荐结果可解释、可降级。

**关键词**：Spring Boot；资源管理；协同过滤；文本相似度；Vue 3；推荐系统降级

**Abstract / Keywords**：对应翻译即可，关键词建议 `Spring Boot; Resource Management; Item-based Collaborative Filtering; Text Similarity; Vue 3; Graceful Degradation`。

## 三、章节结构与写作要点

建议总字数 1.5 万~2 万字，章节配比如下。

### 第 1 章 绪论（约 2000 字，10%）

| 小节 | 写作要点 | 可引用事实 |
| --- | --- | --- |
| 1.1 研究背景 | 学院资料分散、版本失控、竞赛资料缺入口、缺少度量 | 需求文档 2.1 节的四类问题 |
| 1.2 研究意义 | 资源治理 + 审核合规 + 数据驱动建设 | 审核日志表、统计接口 |
| 1.3 国内外现状 | 通用网盘/课程平台偏存储与播放，缺少「课程-章节-竞赛」目录与审核；推荐系统多在电商场景 | 对比时只做定性描述，不虚构数据 |
| 1.4 主要工作 | 五条：统一资源模型、审核与查重、推荐与降级、统计度量、工程化交付 | 对应本文 4~6 章 |
| 1.5 论文结构 | 简述各章 | — |

### 第 2 章 相关技术（约 2500 字，12%）

| 小节 | 要点 | 落到项目里的证据 |
| --- | --- | --- |
| 2.1 Spring Boot 与 Spring MVC | 自动装配、REST、拦截器 | `WebConfig`、`JwtInterceptor` |
| 2.2 MyBatis-Plus 与动态 SQL | Lambda 条件构造器 + XML `<where>/<if>` | `ResourceSearchMapper.xml` |
| 2.3 Vue 3 与 Element Plus | 组合式 API、路由守卫、请求拦截 | `http.js`、`router/index.js` |
| 2.4 JWT 与 RBAC | 无状态认证、claims、角色注解 | `JwtUtil`、`@RequireRole` |
| 2.5 文本相似度 | 字符 n-gram、余弦、Jaccard | `SimilarityService` |
| 2.6 协同过滤 | 用户-物品矩阵、item-based、隐式反馈权重 | `cf.py` |
| 2.7 缓存与部署 | Caffeine、Docker Compose、GitHub Actions | `RecommendCache`、`docker-compose.yml`、`ci.yml` |

写作提示：本章不要堆百科式介绍，每小节最后一句落到「本项目用它解决什么问题」。技术版本集中放一张表（可直接引用 [tech-stack.md](tech-stack.md) 的表格）。

### 第 3 章 需求分析（约 3000 字，15%）

| 小节 | 要点 | 素材 |
| --- | --- | --- |
| 3.1 角色与权限 | 管理员/教师/学生三角色，权限矩阵 | requirements.md 第 3 节 |
| 3.2 功能性需求 | 七个模块 + 用户管理，每个模块一张需求表 | requirements.md 第 4 节 |
| 3.3 用例分析 | 用例图 + 2~3 个详细用例（上传审核、推荐降级） | 用例图、UC-2.1/UC-2.2 |
| 3.4 非功能性需求 | 性能、安全、可用性、可维护性、兼容性 | requirements.md 第 5 节 |
| 3.5 需求追踪 | 需求→接口→页面→测试矩阵 | requirements.md 第 6 节 |

### 第 4 章 系统设计（约 4000 字，20%）

| 小节 | 要点 | 素材 |
| --- | --- | --- |
| 4.1 总体架构 | 三层 + 独立推荐服务，画出部署与调用关系 | design.md 1.1/1.2 架构图 |
| 4.2 功能模块划分 | 控制器/服务职责表 | design.md 第 3 节 |
| 4.3 数据库设计 | ER 图、统一资源模型、状态分离、索引 | database.md 第 1~2 节 |
| 4.4 关键流程设计 | 登录鉴权、上传审核、推荐降级、外链审核四张时序图 | design.md 第 4 节 |
| 4.5 相似度算法设计 | 公式、权重、阈值、候选集、复杂度 | design.md 第 5 节 |
| 4.6 协同过滤设计 | 矩阵、余弦、加权打分、冷启动、缓存 | design.md 第 6 节 |
| 4.7 权限与异常设计 | JWT claims、拦截链路、异常码表、降级点 | design.md 第 7~8 节 |
| 4.8 缓存与可观测性 | 两级 Caffeine + traceId + Actuator | design.md 第 9~10 节 |

**这一章是论文核心**。每张图后必须有一段文字解释「为什么这样设计、替代方案是什么、代价是什么」，例如：为什么合表、为什么逻辑外键、为什么推荐独立进程、为什么只提示不自动合并。

### 第 5 章 系统实现（约 4500 字，22%）

按「页面/接口 → 关键代码 → 效果」组织，避免贴大段代码，单段代码不超过 15 行。

| 小节 | 要点 | 可写的实现细节 |
| --- | --- | --- |
| 5.1 开发环境与工程结构 | 目录树、依赖版本 | 根目录结构、`pom.xml`、`package.json` |
| 5.2 认证与权限实现 | 登录签发、拦截器、ThreadLocal、前端守卫 | `AuthController`、`JwtInterceptor`、`UserContext` |
| 5.3 课程目录实现 | 四级目录 + 删除前置校验 | `CatalogService` |
| 5.4 资源管理实现 | 上传落盘、批量、审核、上下架、修改重审 | `ResourceService`、`LocalStorageService` |
| 5.5 竞赛专区实现 | 按分类聚合、类别分布统计 | `CompetitionService` |
| 5.6 外链管理实现 | 只存 URL、角色决定状态、URL 校验 | `LinkService` |
| 5.7 查重实现 | 归一化、二元组、Jaccard、加权、候选集 | `SimilarityService` |
| 5.8 推荐实现 | Java 调用、结果映射、缓存、降级 | `RecommendService`、`RecommendCache`、`cf.py` |
| 5.9 统计实现 | 15 项概览、趋势补零、活跃度、CSV BOM | `StatsService` |
| 5.10 用户与个人中心 | BCrypt、最后管理员保护、收藏/历史 | `UserService` |
| 5.11 前端页面 | 检索页推荐区、章节地图、竞赛专区、上传页、审核页、统计页截图 | `views/*.vue`（11 条业务路由） |

写作提示：每个功能点给出「接口路径 + 关键类 + 一句话原理」，例如「收藏采用先查后插 + 唯一索引兜底，计数用 SQL 原子自增，避免并发丢更新」。

### 第 6 章 系统测试（约 2500 字，12%）

| 小节 | 要点 | 素材 |
| --- | --- | --- |
| 6.1 测试环境与方法 | JDK21/Maven3.9/Node20/Python3.12/H2/MySQL8；单元/集成/接口/页面四层 | test-report.md 第一、二节 |
| 6.2 功能测试 | 12 个集成用例表 + 7 个推荐用例表 | test-report.md 第三节 |
| 6.3 算法测试 | 相似度 4 个边界用例 | test-report.md 3.2 |
| 6.4 权限与安全测试 | 401/403、密码哈希、文件下载鉴权 | BT-02/06/08、D-01/D-02 |
| 6.5 缺陷与修复 | 选取 5~6 条真实问题，写「现象-根因-修复-验证」 | test-report.md 第六节 |
| 6.6 测试结论 | 13+7 全通过；遗留问题如实写 | test-report.md 第七节 |

### 第 7 章 总结与展望（约 1500 字，8%）

| 小节 | 要点 |
| --- | --- |
| 7.1 工作总结 | 对照绪论的五条工作逐条回应，给出可量化结果（测试数、降级耗时、接口数量） |
| 7.2 不足 | 字面相似不懂语义；推荐无离线评估；文件本地存储；统计趋势在 Java 侧分组；前端 element/echarts 产物体积偏大 |
| 7.3 展望 | 语义向量查重、离线相似度矩阵 + Redis、对象存储、RAG 资源问答、推荐效果评估指标 |

**注意**：展望里的内容必须明确写成「尚未实现」，不能与第 5 章的实现混淆。

## 四、创新点与特色（答辩可讲 4 条）

| 序号 | 创新点 | 具体说明 | 证据 |
| --- | --- | --- | --- |
| 1 | 统一资源模型 | 教学资源与竞赛资料共用 `resource_item`，用 `type` 区分归属，审核/上下架/统计/推荐/行为只写一套逻辑，避免四套重复代码 | database.md 2.7、design.md 12 |
| 2 | 可解释的 item-CF + 多层降级 | 返回 `source`（cf/cf-cache/cold-start-hot/fallback-empty/fallback-error）、`costMs` 与每个物品的 `score`；超时 300/800ms，失败回落热门，页面不白屏 | design.md 4.3、6.5 |
| 3 | 相似度「提示而非裁决」 | 标题二元组余弦 0.65 + 标签 Jaccard 0.35，阈值 0.6，输出相似度与判断依据，由管理员人工确认，符合资源版本与版权实际 | design.md 第 5 节 |
| 4 | 工程化可观测 | traceId（MDC + `X-Trace-Id`）、结构化滚动日志、Swagger、Actuator、Docker Compose、三 job CI、配置全外置 | design.md 第 10~11 节 |

补充可讲的「设计取舍」：审核/上下架状态分离、修改已通过资源强制重审、计数 SQL 原子自增、逻辑外键、Caffeine 而非 Redis、Java 侧按天分组兼容 H2/MySQL。

## 五、图表清单

| 编号 | 名称 | 类型 | 出处 | 建议放置章节 |
| --- | --- | --- | --- | --- |
| 图 3-1 | 系统用例图 | Mermaid flowchart | requirements.md 3.3 | 3.3 |
| 图 4-1 | 总体架构图 | Mermaid flowchart | design.md 1.1 | 4.1 |
| 图 4-2 | 数据库 ER 图 | Mermaid erDiagram | database.md 1.3 | 4.3 |
| 图 4-3 | 登录鉴权时序图 | Mermaid sequence | design.md 4.1 | 4.4 |
| 图 4-4 | 资源上传审核时序图 | Mermaid sequence | design.md 4.2 | 4.4 |
| 图 4-5 | 推荐调用与降级时序图 | Mermaid sequence | design.md 4.3 | 4.4 |
| 图 4-6 | 外链审核时序图 | Mermaid sequence | design.md 4.4 | 4.4 |
| 图 4-7 | 权限校验流程图 | Mermaid flowchart | design.md 7.2 | 4.7 |
| 图 5-1~5-7 | 登录页、资源检索页（推荐区）、章节地图、竞赛专区、上传页、审核页、统计页 | 系统截图 | 本地运行后截取 | 5.11 |
| 表 2-1 | 技术栈与版本 | 表格 | tech-stack.md | 2.1 |
| 表 3-1 | 角色权限矩阵 | 表格 | requirements.md 3.2 | 3.1 |
| 表 4-1 | 数据表清单 | 表格 | database.md 1.2 | 4.3 |
| 表 4-2 | 枚举字典 | 表格 | database.md 第 3 节 | 4.3 |
| 表 4-3 | 索引设计与理由 | 表格 | database.md 2.7 | 4.3 |
| 表 4-4 | 推荐来源标记 | 表格 | design.md 6.5 | 4.6 |
| 表 6-1 | 后端测试用例 | 表格 | test-report.md 3.1 | 6.2 |
| 表 6-2 | 推荐服务测试用例 | 表格 | test-report.md 3.3 | 6.2 |
| 表 6-3 | 缺陷与修复记录 | 表格 | test-report.md 第六节 | 6.5 |

Mermaid 图在 Word 中的处理：可用 VS Code Markdown Preview Mermaid 插件导出 SVG/PNG，或在 `mermaid.live` 渲染后截图，保证字体清晰。

## 六、可直接引用的项目事实（写作时避免口误）

| 事实 | 数值/位置 |
| --- | --- |
| 后端测试 | 16 个（集成 12 + 相似度 4），0 失败 |
| 推荐服务测试 | 7 个，0 失败 |
| 推荐超时 | 连接 300ms、读取 800ms |
| 缓存 TTL | 用户推荐 30s、热门榜 60s、Python 相似度矩阵 60s |
| 行为权重 | VIEW=1、FAVORITE=2、DOWNLOAD=3 |
| 查重权重 | 标题 0.65、标签 0.35，阈值 0.6，候选 500 |
| 活跃度 | 浏览 + 下载×3 + 收藏×2 |
| 上传限制 | 单文件 200MB、请求 500MB、扩展名白名单 |
| JWT | HS256，默认 720 分钟 |
| 数据表 | 12 张（目录 5 + 用户 1 + 资源 3 + 行为收藏 3） |
| 接口分组 | 8 个控制器：Auth/Catalog/Resource/Competition/Link/Admin/User/Health |
| 前端 | 14 个 `.vue` 页面，11 条业务路由，`npm run build` 5.70s 通过 |
| 部署 | 4 容器：mysql / recommend / backend / web |
| 演示账号 | admin、teacher、student，密码默认 123456 |

## 七、写作与查重注意事项

1. **代码引用要短**：核心片段 ≤15 行，剩余用「关键类 + 方法名 + 一句话说明」。
2. **数据要真实**：测试数量、耗时、阈值、权重必须与代码一致；不要写「准确率 95%」这类没有实验支撑的数字。
3. **区分实现与展望**：第 7 章展望部分明确写「尚未实现」，避免被问「这个功能在哪」。
4. **术语统一**：全文统一用「教学资源/竞赛资料」「审核状态/上下架状态」「协同过滤」，不要混用「课件/资料/文件」指代同一概念。
5. **图表编号连续**：图、表分别编号，正文先引用后出现。
6. **参考文献**：建议覆盖 Spring Boot、MyBatis、Vue、推荐系统（协同过滤）、文本相似度、软件测试六类，正文引用与文末列表一一对应。

## 八、时间安排建议

| 阶段 | 产出 | 对应文档 |
| --- | --- | --- |
| 第 1~2 周 | 需求与用例定稿 | requirements.md |
| 第 3~4 周 | 架构、数据库、接口设计 | design.md、database.md、api.md |
| 第 5~8 周 | 编码与联调 | 代码 + Swagger |
| 第 9 周 | 测试与缺陷修复 | test-report.md |
| 第 10 周 | 部署与演示脚本 | deployment.md、defense-qa.md |
| 第 11~12 周 | 论文撰写与查重 | 本文提纲 |
