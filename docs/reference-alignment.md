# 参考素材采纳说明

两个桌面目录不是“照着抄”，而是用来校准工程规范和答辩口径。下面写清楚**采纳了什么、落在哪个文件、没采纳什么、为什么**，答辩被问“参考了哪些资料”时可以直接讲。

## 一、`实训/Java实训`（主要参考）

| 素材 | 看到的东西 | 采纳方式 |
| --- | --- | --- |
| `mybatis/mybatis-library` | 原生 MyBatis：`MyBatisConfig.xml`、`db.properties`、`log4j.properties`、SQL 脚本 | 新增 `mapper/ResourceSearchMapper.xml`，用 `<where> + <if> + #{}` 写资源多条件检索；日志沿用 SLF4J |
| `springboot-food` | Maven 分层工程、实验报告、MySQL 脚本 | 沿用 `controller / service / mapper / entity` 分层和统一 JSON 返回；数据库脚本单独放 `sql/` |
| `vue10_12` | Vue 单文件组件、请求封装 | 前端按 `views / api / router` 拆分，请求统一走 `src/api/http.js` |
| `小组项目2知识点汇总/用户端后端与数据库-知识点提取.md` | 11 张表的三类划分、逻辑外键、快照复制、答辩追问 | 数据库设计沿用“逻辑外键 + 业务保证完整性”；答辩稿里的“为什么不用物理外键”“为什么计数用 SQL 自增”按这个口径写 |
| `小组项目2知识点汇总/答辩可能被问知识点-QA.md` | 按“先答是什么、再答为什么、最后补改进”组织 | 生成 `docs/defense-qa.md`，全部改成这个项目的真实代码 |

**没有照搬的地方**：实训项目全部用 POST + JSON，本平台按资源语义用 RESTful（GET 查询、POST 创建、PUT 更新、DELETE 删除）。答辩时可以说明：POST 全量接口是课程简化，RESTful 更利于缓存、权限和前端联调；两者都能实现业务。

## 二、`实训/AI实训`（工程结构参考）

`credit_risk_system` 里值得学的是工程化，不是模型：

| 它的做法 | 本项目的对应 |
| --- | --- |
| `.env` + `.env.example`，配置不进代码 | 后端 `backend/.env.example`、推荐服务 `recommend-service/.env.example`；所有地址/密钥/阈值/权重走环境变量 |
| `app/`、`src/`、`configs/`、`tests/`、`logs/` 分目录 | 推荐服务拆 `app/config.py`、`app/cf.py`、`app/main.py`，新增 `tests/test_cf.py` |
| `requirements.txt` 固定依赖 | `recommend-service/requirements.txt` 固定版本 |
| 日志分级、按天落文件 | 推荐服务用标准 logging，`RECO_LOG_LEVEL` 控制级别；Java 用 SLF4J |
| Streamlit 做演示 | **没采纳**：毕设要的是学院内部 Web 平台，前端 Vue + FastAPI 更贴合题目 |

## 三、`从零开始`（方向参考，不是代码参考）

这个目录是深度学习从零实现（CNN、YOLOv1/v5/v8、PCA、pandas+MLP），和资源管理平台没有直接代码关系，所以没有把 notebook 塞进项目。它的价值在两点：

1. 证明“从零手写 + 可视化解释”的做法可行，所以本项目的相似度算法没有直接调库，而是把二元组余弦、Jaccard 手写出来，答辩能讲每一步。
2. 为后续“AI 增强”留了路：如果要把查重从字面相似升级成语义相似，可以复用这里的 PyTorch 环境做文本 embedding；老师提的 RAG 也是同一条线。

## 四、一句话总结

**Java 实训定分层和 MyBatis 写法，AI 实训定配置/测试/日志规范，从零开始定“算法要能手写讲清”的标准；业务和数据模型按毕设题目重新设计，没有直接套用现成项目。**
