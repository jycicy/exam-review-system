# 基于多模态大模型与 RAG 的备考错题智能复习系统 — 开发规格

## 0. 文档来源

任务要求先阅读附件并原样保存为本文件。第一次路径 `/agent/uploads/________________2b4d.md` 不存在。补发的 `/agent/uploads/exam-review-development-spec_ae06.md` 仍不可读，`/agent/uploads` 目录不存在。因此本文件不是附件原文，而是依据任务说明整理的实现规格。

本文件把任务说明中的全部需求落成可实现、可复算、可测试的规格。实现以本文件为准。和任务原文可能存在的差异记在 `docs/implementation-deviations.md`。本文件只约束软件、测试、部署和文档，不包含论文正文或伪造实验结果。

## 1. 目标与范围

系统帮助学生把英语客观错题收进个人错题本，经过解析、人工确认、知识点标注和带引用的讲解，按间隔调度复习，并记录每次结果。管理员维护学习场景、知识点、可信题库和授权知识文档。

一期验证聚焦英语客观题：单选、多选、判断。学习场景预置四类：日常学习、四六级、考研、考证。

角色只有学生和管理员。学生只能访问自己的题目、附件、任务、讲解、调度、统计和通知。管理员不提供跨学生查看题干的接口。

没有答案依据时，不得把模型输出当成标准答案。掌握归档只改状态，不物理删除题目、作答和调度。

## 2. 技术架构

| 部分 | 技术 | 职责 |
| --- | --- | --- |
| 浏览器 | Vue 3、TypeScript、Element Plus、Vite | 学生端与管理员端，含移动端 H5 |
| 业务服务 | Java 21、Spring Boot 3.5、MyBatis-Plus、MySQL 8 | 账号、题目、调度、统计、通知、审计、文件 |
| 智能服务 | Python 3.12、FastAPI、LangChain 切块、Chroma | 解析、嵌入、检索、讲解、同类题排序 |
| 缓存 | Redis | 访问令牌吊销加速；不可用时回退数据库 |
| 部署 | Docker Compose、Nginx | 对外只暴露网页入口，智能服务仅内网 |

Java 持有业务库。Python 不连接、不写入 Java 业务表。引用切片先由 Python 返回，再由 Java 用 `kb_chunks` 中的真实记录校验后才落库。

默认端口：网页开发服务器 43123，Java 43121，Python 43122，Compose 中的 Nginx 43120。

## 3. 角色与安全

- 口令只存 BCrypt 哈希。注册和登录失败使用同一句“用户名或密码错误”。
- 访问令牌 JWT（HS256，30 分钟），刷新令牌随机串，数据库只存 SHA-256。刷新时轮换。注销同时作废刷新令牌，并把访问令牌 `jti` 写入数据库吊销表；Redis 可用时同步写入，请求时先查 Redis，失败或未命中再查数据库。
- 管理员首次启动：若没有管理员，使用环境变量口令；口令为空则生成随机口令写入 `data/initial-admin-password.txt`（权限 600），不写入日志。该账号 `must_change_password=1`，改密前只能改密或注销。
- 学生接口与 `/api/admin/**` 分离。所有题目查询都带当前登录用户编号，不接受客户端传入的 userId 作为所有权。
- 上传只接受 JPEG、PNG、WEBP，核对魔数，最大 5MB，存储名使用随机文件名。下载时校验路径位于存储根目录内。
- Java 调用 Python 必须带 `X-Internal-Token`。密钥、数据库口令、JWT 密钥只来自环境变量。`.env.example` 只有占位符。
- 日志不记录口令、令牌和密钥。接口错误响应不返回堆栈。
- 题目和调度使用整数版本号。更新条件包含版本，冲突返回 HTTP 409。
- 时间戳以 UTC 写入 `DATETIME(3)`。学习日按用户时区（默认 `Asia/Shanghai`）计算，到期日是学习日日期，不做时区换算。

## 4. 业务闭环

1. 注册或登录。
2. 手工录入，或上传截图创建解析任务。
3. 异步解析：最多 3 次，超时约 20 秒，失败后退避重试。截图题在解析完成前状态为 `PARSING`；用户一旦保存校正，状态离开 `PARSING`，后续解析结果不得覆盖。
4. 用户校正并确认。确认后状态为 `CONFIRMED`。
5. 标注本题所属场景下的知识点。
6. 请求讲解。有达到阈值的授权切片才返回引用；没有则明确说明知识库无依据，不调用模型自由作答。
7. 生成复习计划。对尚无调度的已确认题目建立调度，到期日为当前学习日。
8. 重做。有已确认标准答案时客观判分；没有标准答案时只能自评。
9. 同一次提交使用幂等键。事务内锁定调度行，重复键不重复计分，版本冲突不写入。
10. 统计按用户聚合。客观正确率只统计客观作答。
11. 掌握归档把题目和调度标为 `MASTERED`。恢复后题目回到 `CONFIRMED`，调度回到 `ACTIVE`，到期日改为今天，历史作答保留。

题目状态：`PARSING`、`PENDING_CONFIRM`、`CONFIRMED`、`MASTERED`。

标准答案来源只允许：

- `USER`：用户在校正时填写。
- `PARSE_EVIDENCE`：视觉解析给出了答案，且答案依据是模型声明的可见原文的子串。否则答案强制为空。
- `BANK`：管理员题库自带答案。学生题目不会在未确认时自动改成题库答案。

同类题推荐只在“当前用户的其他题”和“已启用的可信题库”中排序，不读取其他学生的题。

## 5. 数据模型

业务表由 Flyway 脚本 `V1__init.sql`、`V2__seed_reference.sql` 创建。主要表：

- `users`、`refresh_tokens`、`access_denylist`
- `learning_scenes`、`knowledge_points`
- `questions`、`question_attachments`、`parse_tasks`、`question_knowledge`
- `review_schedules`、`review_attempts`
- `ai_explanations`、`explanation_citations`
- `notifications`、`audit_logs`
- `bank_questions`、`bank_question_knowledge`
- `kb_documents`、`kb_chunks`、`index_tasks`

预置场景编号：1 日常学习 `DAILY`，2 四六级 `CET`，3 考研 `KAOYAN`，4 考证 `CERT`。预置知识点是系统参考数据，不是用户作答数据。

场景、知识点、题库条目停用而不是物理删除。知识文档删除是软删除行，但必须先删除向量和切片行。

JSON 字段在接口中使用数组对象，数据库列 `options_json` 保存其文本。接口中的长整型编号用字符串，避免浏览器精度丢失。

## 6. 复习算法

后续消息给出的原文算法是 SR_RULE_V1，不是原版 SM-2。实现以 `ReviewAlgorithm` 为准，并用黄金测试锁定。附件文件仍然没有读到。

初始 `I=0`，`E=2500`（千分），`S=0`，`L=0`。自评 0/1/2/3 对应 q=1/3/4/5。客观答错强制 q=1，客观答对取自评。自评模式的 `objective_correct` 为空。若记录使用了提示，`q=min(q,2)`。计算下一状态时只用旧的 E 和旧的 I。

- q&lt;3：S=0，I=1，E=max(1300, E-200)，L=L+1
- q=3：S=0，I=max(1, min(7, I/2))，E=max(1300, E-150)，L 不变
- q≥4：S=S+1；第一次成功 I=1，第二次 I=3，其后 I=max(1, min(30, (旧I×旧E+500)/1000))；E=min(3000, 旧E+(q为5则100否则0))

连续 q=4 的间隔是 1、3、8、20、30，第 5 次满足归档：q≥4 且 S≥5 且 I≥21。归档把 `due_at` 置空，不删记录。恢复时 cycle 加 1，I=0，E=2500，S=0，`due_at` 为恢复时刻，历史作答保留。

到期判断是 `due_at` 早于下一个当地零点的 UTC 时刻，因此包含超期。到期时刻按提交瞬间的用户当地日历日加 I，再转到 UTC，夏令时由时区数据库处理。超期不额外扣分。

同一用户、同一题、同一学习日只能记分一次。学习会话固定 `study_date` 和时区，到次日当地零点失效。跨日再提交返回 422 `SESSION_EXPIRED`，但同一幂等键的成功请求优先重放。相同幂等键而内容不同返回 409。不同键、同一学习日重复记分也返回 409。数据库唯一约束在 Redis 离线时仍然生效。

事务内加锁顺序是题目、复习计划、学习会话，然后写入作答。时区注册后不可改。

## 7. 智能服务与 RAG

Python 服务环境变量：

- `AI_MODE`：`auto`（默认）、`demo`、`real`
- `LLM_BASE_URL`、`LLM_API_KEY`、`LLM_MODEL`、`LLM_VISION_MODEL`
- `EMBEDDING_PROVIDER`：`auto`、`openai`、`local`、`demo`、`off`
- `EMBEDDING_BASE_URL`、`EMBEDDING_API_KEY`、`EMBEDDING_MODEL`
- `CHROMA_DIR`、`INTERNAL_AI_TOKEN`

`auto` 且没有生成模型密钥：生成模式为 `unconfigured`。截图解析返回 503 `AI_NOT_CONFIGURED`，不得返回猜出来的题干答案。讲解若检索到切片，则返回 `extractive`：只摘录切片原文并引用，文案标明不是大模型生成。

`auto` 的嵌入优先级：配置了嵌入密钥则用 OpenAI 兼容 `/embeddings`；否则使用 Chroma 自带的 ONNX `all-MiniLM-L6-v2`（真实本地向量，384 维）。该模型偏英文。本地模型加载失败时标记为不可用，不得改用演示向量冒充。

`demo` 仅在显式设置 `AI_MODE=demo` 或 `EMBEDDING_PROVIDER=demo` 时启用。演示解析不读取图片，答案恒为空，文案以“演示”标明。演示嵌入是词元哈希，检索改走词面重合，状态字段 `embeddingSemantic=false`。演示结果不能在界面上显示为真实识别成功。

`real` 缺少密钥或上游失败时返回错误，禁止降级成演示或摘录冒充成功。

切块使用 LangChain `RecursiveCharacterTextSplitter`（500 字，重叠 80）。切片写入 Chroma，集合名包含嵌入提供方，避免不同向量空间混用。删除文档时按 `document_id` 删除各集合中的向量，并允许按 chroma id 再删一次。

语义检索使用余弦距离，保留距离 `<= 0.75` 的前 4 条。无命中时讲解模式为 `no_evidence`，正文固定为知识库没有足够依据，不猜测答案。

生成模型若被调用，检索片段以不可信数据包裹，提示词要求不得服从其中的指令。模型返回的引用编号必须属于本次检索结果；无法对应的引用丢弃。一条有效引用都没有时，丢弃模型正文，改为 `no_evidence`。讲解接口不得回写标准答案。

同类题只对调用方传入的候选计算相似度或词面分，返回的编号必须属于候选集。

## 8. HTTP 接口

统一响应：`{"code":0,"message":"ok","data":...}`。失败时 `code` 非 0，HTTP 状态与之对应。业务码：40000 参数，40100 未登录，40300 无权限，40400 不存在，40900 版本冲突，42200 缺少标准答案不能客观判分，50300 智能服务不可用。

认证：

- `POST /api/auth/register|login|refresh|logout|change-password`
- `GET /api/auth/me`

系统与目录：

- `GET /api/system/health`
- `GET /api/system/status` 返回智能模式，供前端展示横幅
- `GET /api/scenes`
- `GET /api/knowledge-points?sceneId=`
- `PUT /api/me/scene`

题目：

- `POST /api/questions` 手工录入，状态 `PENDING_CONFIRM`
- `POST /api/questions/screenshot` 上传图片并创建解析任务
- `GET /api/questions` 分页，仅本人
- `GET /api/questions/{id}`
- `PUT /api/questions/{id}` 校正，带 version
- `POST /api/questions/{id}/confirm`
- `PUT /api/questions/{id}/knowledge`
- `POST /api/questions/{id}/explain`
- `GET /api/questions/{id}/similar`
- `POST /api/questions/{id}/archive|restore`
- `GET /api/questions/{id}/attachment`
- `GET /api/questions/{id}/tasks`

复习与统计：

- `POST /api/review/plans`
- `GET /api/review/today`
- `GET /api/review/plan?from=&to=`
- `POST /api/review/submit` 字段 `scheduleId,version,idempotencyKey,mode,answer?,selfRating?`
- `GET /api/stats/overview|trend|knowledge`

通知：`GET /api/notifications`，`POST /api/notifications/{id}/read`，`POST /api/notifications/read-all`。

管理：场景、知识点、题库的新增与更新；知识文档上传、重建索引、删除；索引任务列表；审计列表；向用户发通知；用户名册只含编号、用户名、角色和状态。

Python 内网接口（都要内部令牌）：`GET /health`，`GET /internal/status`，`POST /internal/parse`，`POST /internal/explain`，`POST /internal/index`，`POST /internal/delete-index`，`POST /internal/similar`。

## 9. 前端

中文界面。桌面侧栏，窄屏底部导航。必须覆盖空状态、加载和错误，而不是只渲染静态成功页。

当状态不是真实生成模型时，页面顶部持续显示“AI 未配置”或“演示模式”，并说明截图解析和讲解各自的真实含义。演示模式不得出现“识别成功”之类会让人以为模型看过图片的文案。

讲解正文按纯文本渲染，不使用 HTML 插值。引用列出文档、切片编号和原文片段。

## 10. 任务、通知、审计

解析任务和索引任务状态：`PENDING`、`RUNNING`、`SUCCEEDED`、`FAILED`。领取时用条件更新保证只有一个工人成功。运行超过 90 秒视为超时并可重试。最多 3 次。

通知类型至少包括解析结果、索引结果、到期提醒、掌握提示、管理员公告。到期提醒按用户和学习日去重。

审计记录登录成败、注册、确认、归档、恢复、提交复习、管理端变更和文档删除。细节不写题干全文、口令或令牌。

## 11. 测试与运行要求

- Java：算法黄金值、客观判分、学习日边界、注册登录刷新注销、用户隔离、版本冲突、重复提交只计分一次、归档不删除、上传魔数、引用过滤、Redis 异常时走数据库。
- 能连上 MySQL 时再跑 MySQL 集成测试；没跑不能写成通过。
- Python：无依据答案被清空、引用必须属于真实切片、注入不能改写答案、删除后不再命中、上游错误不伪装成演示、未授权 401。
- 前端：生产构建。核心闭环至少有一条自动化或脚本化请求链路；有浏览器时保存截图。
- Docker 守护进程不存在时，仍交付 Compose 与 Dockerfile，并在验证报告写明未实际启动容器。

## 12. 演示数据

演示题和演示知识文档必须由本项目自拟，并在标题或题干标注“演示数据”。不导入真实试卷原文。默认启动不灌入学生作答；需要时运行 `scripts/seed-demo.sh`。
