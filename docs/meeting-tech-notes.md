# 往期腾讯会议中的技术线索（毕设选题相关）

> 检索时间：2026-12-03；检索范围：2026-09-04 至 2026-12-03 的会议录制/转写。
> 说明：腾讯会议 CLI 在后续精确检索时触发了当月调用次数上限，因此下面的内容是已成功检索到的片段，不是全部课程的完整技术清单。

## 一、与技术栈直接相关的记录

| 日期 | 会议 | 讲到的技术点 | 转写片段（节选） |
| --- | --- | --- | --- |
| 2026-10-19 | 拔尖人才5、6班 | Spring Boot 请求映射：`@RequestMapping`、`@RestController`；MyBatis 配置；log4j 数据库日志；`WebMvcConfigurer#addInterceptors` | “使用 `@RequestMapping` 注解配置请求的 URL 路径，后续在 Spring Boot 中可结合 `@RestController` 使用”“咱们做了 MyBatis 的一个配置？然后咱们做 log4j 做了数据库的配置？现在咱们配置 MVC” |
| 2026-10-23 | 拔尖人才5、6班 | 前后端两套拦截器；Vue 端路由/请求拦截；后端 HandlerInterceptor 关卡模型；不同角色登录后页面不同 | “这是咱们的 Vue 端的，这就是咱们讲的前端的处理，拦截器是咱们后端的一个处理……当所有的关卡都通过了，他才会找到他的目标资源”“普通人登录之后拿到的页面和管理员登录之后拿到的页面……不能相同” |
| 2026-11-04 | 王志勇的个人会议室 | Spring Boot + Vue 组合；Python Web（Django/Flask、模板引擎）作为另一条路线；模板变量拼提示词 | “大家之前 Vue 都做过……用 Python 语言也能做，很强大的网站……能做出和 Spring Boot 差不多” |
| 2026-11-16 | 王志勇的个人会议室 | Java 项目 + Python 框架的混合架构；Spring Boot 是在成熟框架上做二次开发 | “Java 项目加 Python 框架”“Spring Boot 更多是框架，你在那框架上面你就改”“复杂路由和架构需求推荐使用 Spring Boot 或 Django 等成熟框架” |
| 2026-11-18 | 王志勇的个人会议室 | 毕设选题方向：RAG、大模型、YOLO/Transformer；传统推荐算法题目被认为偏旧 | “各个学校本科生的毕业设计都是 YOLO 加上 Transformer……从去年开始 RAG 开始火”“推荐算法……这个选题做了没有 15 年，有 10 年……这类题目有点偏简单” |
| 2026-11-20 | 王志勇的个人会议室 | 选 Spring Boot 方向要在系统里加“智能/推荐”内容；毕设项目与论文的关系 | “如果你选了 Spring Boot……这里边要加智能加人工智能的内容，就这里推荐”“毕设项目写完，项目写完就做完一半了” |
| 2026-11-09 | 王志勇的个人会议室 | KNN 的距离/相似度度量，可用于分类与回归 | “KNN 算法的关键就是相似度算法或者距离算法……可以用于分类任务，也可以用于回归任务” |

## 二、从记录里读出的三条硬约束

1. **技术栈就是 Spring Boot + Vue + MySQL/MyBatis 这一套**，老师明确说“在框架上面改”，所以后台不要自造轮子，鉴权、拦截器、MVC 配置都按课上的写法来。
2. **不能只是“商城 + 推荐算法”**。记录里两次点名“推荐算法/商城”题目偏旧、偏简单；11-20 又说 Spring Boot 选题“要加智能/人工智能的内容”。因此本项目的推荐模块要作为“可解释的协同过滤 + 降级策略”来讲，并预留 RAG/大模型增强的扩展位。
3. **前后端分离、拦截器做权限**是课上反复示范的工程做法，本项目沿用：JWT + `HandlerInterceptor` + `@RequireRole`，前端路由守卫只做体验层拦截，真正的权限在后端。

## 三、这些技术在本项目中的落点

| 课上技术 | 本项目落点 |
| --- | --- |
| Spring Boot MVC / `@RestController` | `controller/` 下 8 个 REST 控制器 |
| `WebMvcConfigurer` + 拦截器 | `config/WebConfig.java`、`security/JwtInterceptor.java` |
| MyBatis / 数据库配置 | MyBatis-Plus `mapper/`，H2/MySQL 双配置 |
| Vue 前端 + 前端拦截器 | `frontend/src/api/http.js` 统一带 token、401 跳登录 |
| Python 侧能力 | `recommend-service/` 物品协同过滤接口 |
| 相似度/距离度量 | `service/SimilarityService.java` 字符二元组余弦 + 标签 Jaccard |
| “加智能”要求 | 推荐结果带 `source` 字段，可解释；预留 RAG 扩展目录说明 |
