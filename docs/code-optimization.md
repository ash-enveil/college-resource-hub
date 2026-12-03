# 代码优化说明

> 对象：本仓库全部源码（`backend/`、`frontend/`、`recommend-service/`）
> 对照基准：优化前快照 `项目源码.zip`（137 个文件，随答辩材料包提供）
> 优化范围：`backend`（Spring Boot 3.3.5）、`frontend`（Vue 3 + Vite 6）、`recommend-service`（FastAPI + 纯 Python item-CF）
> 改动规模：**28 个文件修改 + 2 个文件新增，+843 / −504 行**；`pom.xml`、`package.json`、`requirements.txt` 均未改动，**零新增依赖**

## 一、优化原则与边界

在不改变业务逻辑、接口契约、返回结构、数据库写入结果与副作用的前提下做四类工作：

1. **可读性**：命名、注释、重复代码抽取、常量集中，结构不变。
2. **性能**：减少重复计算、合并 SQL 往返、把查找从线性降为 O(1)。
3. **健壮性**：对空值、越界、外部依赖失败补校验，不新增业务分支。
4. **验证**：单测 + 构建 + 「原始版 vs 优化版」逐字节响应比对 + 接口耗时基准。

明确没做的事：不改表结构、不改接口路径与参数、不改错误码与文案、不改排序规则、不换技术栈、不引第三方库、不重构目录层级。

## 二、改动总览

| 模块 | 文件 | 主要优化点 | 类别 |
| --- | --- | --- | --- |
| backend | `common/TextUtils.java`（新增） | 抽出 `upper` / `normalizeTags` / `baseName` 三个原本在 4 个 Service 里各自复制的私有方法 | 可读 |
| backend | `common/Statuses.java`（新增） | 状态字面量集中定义，替换 60 余处手写 `"APPROVED"`、`"ON"` | 可读 |
| backend | `service/StatsService.java` | 概览 13 次查询合并为 6 次；列表只取需要的列；CSV 预分配；提取行构造方法 | 性能 + 可读 |
| backend | `service/SimilarityService.java` | 待查标题只向量化一次；模长随向量预算；余弦遍历较小一侧；Jaccard 用公式省并集；正则预编译 | 性能 |
| backend | `service/ResourceService.java` | 状态常量、`parseCategory`/`isVisible`/`isAdmin` 抽取、`batchCreate` 显式循环、`view` 消除 NPE | 可读 + 健壮 |
| backend | `service/CompetitionService.java` | 专区详情改为 SQL 过滤（不再全量加载后内存筛选）；分组/求和/课程名查表提取 | 性能 + 可读 |
| backend | `service/CatalogService.java` | 去掉「先赋值再判空」的绕路；章节节点构造提取；`hasText` 统一 | 可读 |
| backend | `service/UserService.java` | 收藏/历史批量取数建索引；`pair` 统一行结构；管理员删除校验只在必要时查计数 | 可读 + 性能 |
| backend | `service/LinkService.java` | URL 归一化、权限判断、行构造提取；`Objects.equals` 防 NPE | 可读 + 健壮 |
| backend | `service/LocalStorageService.java` | 越界路径校验统一为 `resolveWithinRoot`；扩展名白名单大小写不敏感 | 可读 + 健壮 |
| backend | `service/RecommendCache.java` | `keySet().removeIf` 替代「边遍历边失效」；缓存 key 生成方法化 | 性能 + 可读 |
| backend | `service/RecommendService.java` | 推荐结果回填过滤空项、按需预分配 Map、`elapsed`/`hot` 提取 | 健壮 + 可读 |
| backend | `service/ResourceQuery.java` | 新增 `forMember` / `forAdmin` 静态工厂，调用处不再出现一长串 `null` | 可读 |
| backend | `security/JwtInterceptor.java` | 令牌提取、角色判定、拒绝响应各自成方法；注解优先级不变 | 可读 |
| backend | `common/GlobalExceptionHandler.java` | 两个校验异常统一取值；错误列表为空时回退文案 | 可读 + 健壮 |
| backend | `config/TraceIdFilter.java` | traceId 生成与常量提取 | 可读 |
| backend | `init/DataInitializer.java` | 默认密码告警改为比较配置值（原实现与 BCrypt 哈希比较，恒为 false） | 缺陷修复 |
| backend | `controller/ResourceController`、`controller/AdminController` | 改用 `ResourceQuery` 工厂方法 | 可读 |
| frontend | `api/http.js` | 401 处理抽成 `clearSession()` | 可读 |
| frontend | `utils/format.js` | `pad2` / `toDate` 提取，两个格式化函数共用 | 可读 |
| frontend | `views/ResourceList.vue` | 课程/竞赛名改 `computed` Map 索引，替代每格 `array.find`；检索参数组装提取 | 性能 + 可读 |
| frontend | `views/Favorites.vue` | 4 个 Tab 由配置表驱动，删除重复加载逻辑 | 可读 |
| frontend | `views/Audit.vue`、`views/Stats.vue`、`views/Users.vue` | 查询参数/图表 resize/专业名查表分别提取与索引化 | 可读 + 性能 |
| recommend | `app/cf.py` | `item_similarity` 预建倒排表、用户集合与模长；`load_model` 双重检查提取 | 性能 |
| recommend | `app/main.py` | 503 响应构造统一为 `_unavailable`，detail 文案格式不变 | 可读 |
| recommend | `eval/evaluate.py` | 相似度矩阵与热门基线移到用户循环外，只算一次 | 性能 |

## 三、性能优化与实测

### 3.1 数据库往返：统计概览 13 次 → 6 次

原实现逐个指标查询：资源总数、教学数、竞赛数、待审、通过、上架、课程数、竞赛分类数、活跃用户、外链总数、浏览总和、下载总和、收藏总和。

现在把资源维度 9 项合并为一条 `SELECT COUNT(*), COALESCE(SUM(CASE WHEN ...))` 聚合，外链维度 3 项合并为一条，课程/竞赛分类/用户各一条，共 6 条。`selectMaps` 的别名大小写在 H2 与 MySQL 上不一致，用 `firstRow` 统一转小写再做取值。

实测（同一份种子库，各接口预热 15 次后取 60 次中位数，单机 H2）：

| 接口 | 优化前 | 优化后 | 变化 |
| --- | --- | --- | --- |
| `GET /api/admin/stats/overview` | 5.73 ms | 3.40 ms | **−40.7%** |
| `GET /api/admin/stats/competitions` | 1.70 ms | 1.48 ms | −12.9% |
| `GET /api/resources?keyword=Spring` | 4.39 ms | 3.75 ms | −14.5% |
| `GET /api/resources/1/similar?limit=5` | 1.53 ms | 1.35 ms | −11.6% |
| `GET /api/admin/stats/trend?days=7` | 2.44 ms | 2.41 ms | 持平 |
| `GET /api/admin/stats/courses` | 1.65 ms | 1.64 ms | 持平 |
| `GET /api/resources?page=1&size=10` | 4.22 ms | 3.97 ms | −5.9% |
| `GET /api/catalog/courses/1/map` | 1.91 ms | 1.95 ms | 噪声 |
| `GET /api/competitions` | 1.75 ms | 1.85 ms | 噪声 |
| `GET /api/resources/1` | 1.85 ms | 2.01 ms | 噪声 |

说明：种子库只有 8 条资源，亚毫秒级差异主要来自进程抖动；统计概览的 40% 降幅与「13 条 SQL 变 6 条」直接对应，是本次最确定的收益。数据量越大，往返次数的差距越明显。

### 3.2 相似度计算：候选不重复分词

`similar(title, tags)` 命中 500 个候选时，原实现每个候选都要把「待查标题」重新归一化、重新切二元组、重新算模长——同一份输入算 500 遍。

现在待查标题只算一次，候选侧一次预算「词频 + 模长」，余弦遍历较小的一侧 Map，Jaccard 用 `|A∩B| / (|A|+|B|−|A∩B|)` 不再构建并集。权重是整数、求和不引入浮点漂移，所以打分结果逐位一致（4 个相似度单测 + 线上探针均为同一输出）。

### 3.3 Python 协同过滤：相似度矩阵只算一次

`item_similarity` 里对每一对物品重复做 `set()` 转换，改成循环外预建 `user_sets` / `norms` / `item_list`，双循环用下标访问，并把 `denom == 0` 的判空提前跳过。

基准（80 用户 × 60 物品 × 每人 18 条行为，3536 个相似对，7 次取中位数）：

| 指标 | 优化前 | 优化后 | 说明 |
| --- | --- | --- | --- |
| `item_similarity(matrix)` | 4.1 ms | 2.8 ms（**1.45×**） | 输出矩阵逐项相等 |
| `recommend_for_user` × 80 用户 | 6.2 ms | 6.3 ms | 主要耗时在排序，与本次改动无关 |

`eval/evaluate.py` 的留一法评估原先在**每个用户循环里**重算一次相似度矩阵和热门榜，现在移到循环外只算一次，评估用户数越多收益越大。

## 四、健壮性补充

只加「不改结果」的守卫，不加业务分支：

- `ResourceService.view`：`viewCount` 为 null 时按 0 处理再 +1（列为 `NOT NULL DEFAULT 0`，正常不可达）。
- `LocalStorageService.resolve/delete`：路径越界或空路径统一返回 null，不再依赖调用方各自判断 `startsWith(root)`。
- `UserService.history`：`resourceId` 为 null 的行为记录在批量查询前过滤掉，避免 `IN (null)`。
- `JwtInterceptor`：`Authorization` 头缺失、前缀不符统一走 `bearerToken()` 返回 null，`substring(7)` 行为保持原样（不 trim、不对空串特判）。
- `GlobalExceptionHandler`：校验错误列表为空时回退「参数校验失败」，原实现会 `get(0)` 越界。
- `RecommendService.mapResources`：推荐服务返回 null 项时跳过，不再 NPE。

## 五、唯一两处有意为之的可观测差异

除下面两条，其余改动对外表现完全一致（证据见第六节）。

1. **默认密码告警**（`DataInitializer`）：原代码 `"123456".equals(password)` 里的 `password` 已经是 BCrypt 哈希，比较恒为 false，告警永远不会打印。现改为比较 `properties.getSeed().getPassword()`，只用默认密码时多打一条 WARN 日志，不影响接口与数据。
2. **上传扩展名白名单**（`LocalStorageService`）：由 `List.contains` 改为 `equalsIgnoreCase`。默认配置全是小写，行为不变；只有当运维把 `storage.allowed-extensions` 配成 `PDF` 这类大写时，原先会误判为不支持、现在按预期放行。

## 六、验证证据

### 6.1 自动化测试与构建

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| 后端 | `JAVA_HOME=<jdk21> mvn -o clean package` | `Tests run: 16, Failures: 0, Errors: 0`（12 集成 + 4 相似度），BUILD SUCCESS |
| 推荐服务 | `python3 -m unittest discover -s tests -v` | `Ran 7 tests ... OK` |
| 前端 | `npm run build` | `✓ built in 5.31s`，dist 产物正常 |

### 6.2 行为一致性探针（原始 jar vs 优化后 jar）

用同一份种子库副本分别启动两个 jar（端口 18081 / 18082，推荐服务地址指向不可用端口以固定降级路径），跑 99 条请求，逐字节比对响应：

- 覆盖：三角色登录与错误登录、无 token / 坏 token、资源检索（类型/分类/课程/竞赛/关键字/分页/超大 size）、详情 404、浏览与收藏切换、相似推荐（含空标题、越权）、推荐（topN 0/6/999）、个人中心 6 个接口、改密错误、课程目录全量、竞赛概览/专区/404、外链列表/我的/创建（学生待审、教师直通）/非法 URL/收藏、管理端资源/外链/审核/上下架/越权、统计 7 个接口 + CSV 导出、用户管理（重复用户名/非法角色/重置密码/删自己/删有资源的用户）、三类上传（无文件/坏后缀/正常）、缺参、405、未知接口。
- 归一化规则：只掩码三类每次运行必然不同的值——JWT `token`、`costMs`、上传落盘的随机文件名；另加运行窗口内新写入的 39 个时间戳。
- 结果：**99 条请求状态码全部一致（93×200 + 3×401 + 3×403，均为设计内），响应体 diff 为 0 行**；种子数据的 116 个时间戳按原值逐字比对，全部相同。

### 6.3 静态检查

- 扫描全部改动文件的 import，无未使用导入（`SimilarityService` 曾多引一个 `TextUtils`，已移除）。
- `python3 -m py_compile` 覆盖 `app/`、`eval/`、`tests/` 全部文件，无语法错误。
- 未新增依赖：三个模块的依赖清单文件均未出现在 diff 中。
- 代码风格沿用原项目：4 空格缩进、包结构不变、新增类放在 `common` 包、注释用中文并只解释「为什么」。

## 七、给答辩的一句话口径

> 这一轮没有新增功能，只做了一件事：把原来「一个指标查一次库、一个候选算一遍相似度」的实现，改成「一次聚合、一次向量化」，同时把散落在各 Service 里的空值判断和重复工具方法收敛。改完之后原有的 16 个后端测试、7 个推荐测试、前端构建全部通过，并且用 99 条请求把原始版本和优化版本的响应逐字节比对过，除了运行时产生的时间戳，输出完全一致；统计概览接口耗时下降约 40%，推荐服务的相似度矩阵计算快约 1.45 倍。

## 八、二次检查清单（交付前逐项确认）

| # | 检查项 | 检查方式 | 结论 |
| --- | --- | --- | --- |
| 1 | 功能点符合需求 | 8 个 Controller 共 69 条路由逐一对照 `docs/api.md` 与需求说明的七大模块；Controller 层 diff 只有两处 `ResourceQuery` 工厂替换，无路由/参数/角色注解变更 | 通过 |
| 2 | 逻辑完整无遗漏 | 全量 `git diff` 逐文件走查；删除 1 处不可达分支（`parseCategory` 的 null 判断，`Enums.parse` 对空值返回兜底、对非法值直接抛异常）；两个新增工具类的所有调用点均已替换原私有实现，无重复定义 | 通过 |
| 3 | 边界条件 | 99 条主探针 + 8 条补充探针：无 token / 坏 token / 越权 403 / 不存在 404 / 缺参 400 / 405 / 空标题 / 分页 size=999 / topN 0 与 999 / 批量上传 0、1、多文件 / 坏扩展名 / 非法 URL / 下载无文件与外链型资源 | 通过，与原始版逐字节一致 |
| 4 | 语法与格式规范 | `mvn -o clean package`（含 16 个测试）无错误、无警告失败；`python3 -m py_compile` 覆盖全部 `.py`；`npm run build` 通过；脚本扫描改动文件无未使用 import；命名、缩进、注释语言沿用原项目风格 | 通过 |
| 5 | 潜在逻辑漏洞 | 检查 5 处 `.last()` 拼接，参数均为 `clamp` / `Math.max` 处理后的整数或类内常量，无外部字符串进入 SQL；文件访问统一走 `resolveWithinRoot`，保留路径穿越防护；`@RequireRole` 仍是方法注解优先；`@Transactional` 边界未改动 | 通过 |
| 6 | 依赖与配置 | `pom.xml`、`package.json`、`package-lock.json`、`requirements.txt` 均不在 diff 中；`application.yml` 的 25 个环境变量占位符未增删；`docker-compose.yml`、`.env.example`、`docs/deployment.md` 三处口径一致；JWT 密钥、数据库口令仍只来自环境变量 | 通过 |

补充说明：

- 仓库当前是**工作区改动**状态（`git status` 30 项），未做 `git commit`，答辩前可自行提交；若要回退到优化前，`git checkout -- .` 恢复被改文件后，再删除新增的 `common/TextUtils.java`、`common/Statuses.java` 即可与 `项目源码.zip` 完全一致。
- 本轮所有验证都在本机完成：JDK 21.0.6、Node 20、Python 3.12（虚拟环境）与系统 Python 3.12 各跑过一遍算法测试。
