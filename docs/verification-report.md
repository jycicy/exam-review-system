# 验证报告

记录的是这次环境里实际执行过的命令。没跑过的项写成未测，不记为通过。

## 原文档

- 路径 `/agent/uploads/________________2b4d.md`：目录不存在。
- 补发路径 `/agent/uploads/exam-review-development-spec_ae06.md`：`ls` 返回 `No such file or directory`，`/agent/uploads` 本身不存在。
- 没有再全盘搜索。当前规格仍是 `docs/development-spec.md`，不是原文副本。

## 已实现

- 学生注册、登录、刷新、注销、改密；管理员首次口令必须修改。
- 手工录入、截图上传与异步解析任务、人工校正确认、知识点标注。
- 复习计划、客观判分、自评、幂等提交、版本冲突、统计、掌握归档与恢复。归档不删行。
- 管理员维护场景、知识点、可信题库、txt/md 知识文档、索引任务、审计和站内通知。
- 同类题只在本人题目和题库中排序。
- 无依据时不写标准答案。讲解引用必须对应 `kb_chunks`。删除文档后向量不再被引用。
- 本地真实嵌入 `all-MiniLM-L6-v2`。未配置生成模型时界面写明“AI 未配置”，讲解是原文摘录。
- Redis 不可用时注销仍写入数据库，旧访问令牌会被拒绝。

## 未实现或未用真实密钥验证

- 没有生成模型密钥，所以没有对真实视觉模型做过成功解析。未配置时任务失败，不返回猜出来的答案。`AI_MODE=real` 且上游不可达时返回 502，这项有 Python 测试。
- 知识文档不支持 PDF。
- Docker Compose 没有在本机启动。`docker` 命令不存在。
- 原开发文档未能读到，若其中的复习公式或表名不同，需要再改 `ReviewAlgorithm` 和黄金测试。

## 命令结果

Java，工作目录 `backend`，2026-11-21：

```text
DB_PASSWORD=exam_local_dev_only DB_USER=exam mvn -q test
JAVA_EXIT:0
```

包含 `ReviewAlgorithmTest`、`AnswerAndClockTest`、`CoreFlowTest`、`DenylistFallbackTest`、`MysqlMigrationTest`。MySQL 日志为：`Successfully validated 2 migrations`，`Current version of schema exam_review: 2`，`Schema is up to date`。H2 用例覆盖注册登录刷新注销、越权 404、管理员接口 403、重复提交同一作答、过期版本 409、无标准答案时客观判分 422、非图片上传 400、归档后题目行仍在。

Python，工作目录 `ai-service`：

```text
.venv/bin/python -m pytest -q
13 passed in 1.08s
```

覆盖无依据答案清空、伪造引用丢弃、演示解析不给答案、未配置解析返回 503、索引后引用真实切片、删除后不再命中、同类题不越出候选、真实模式上游失败不降级成演示、本地嵌入同类题 `retrievalMode=semantic`。

前端，工作目录 `frontend`：

```text
npm test
Test Files  1 passed (1)
Tests  2 passed (2)
npm run build
✓ built in 3.77s
```

## 联调

Java `43121`、Python `43122`、Vite `43123` 同时启动。`bash scripts/demo-flow.sh` 结果：

- 自拟演示题确认、标注知识点 201、生成计划。
- 客观答对，`intervalDays=1`，`dueOn=2026-11-22`（学习日为上海时区的 2026-11-21）。
- 同一幂等键再次提交 `replay=true`。
- 归档后恢复为 `CONFIRMED`。
- 状态为 `llmMode=unconfigured`，`embeddingMode=local-minilm`，`embeddingSemantic=true`。

随后上传自拟 `tense.md`，文档状态变为 `INDEXED`，`embeddingProvider=local-minilm`，切片数 1。讲解模式 `extractive`，检索 `semantic`，引用 1 条，正文标明不是大模型生成，并带上已确认答案 B。删除该文档后，同样题干的讲解变为 `no_evidence`，引用为空。

同类题接口在修复余弦计算后返回 `retrievalMode=semantic`，原因是“按本地或已配置嵌入的余弦相似度排序，未生成新题。”

Redis：执行 `redis-cli shutdown nosave` 后，管理员仍能登录（HTTP 200），注销成功，原访问令牌再访问 `/api/auth/me` 得到 HTTP 401、`code=40100`、`登录已注销`。之后 Redis 已重新启动，`PING` 为 `PONG`。

## 浏览器

Puppeteer 使用本机 `/opt/google/chrome/chrome` 打开正在运行的页面并点击登录。截图：

- `/opt/cursor/artifacts/screenshots/01-login-desktop.png`
- `/opt/cursor/artifacts/screenshots/02-login-mobile.png`
- `/opt/cursor/artifacts/screenshots/03-home.png`
- `/opt/cursor/artifacts/screenshots/04-questions.png`
- `/opt/cursor/artifacts/screenshots/05-review.png`
- `/opt/cursor/artifacts/screenshots/06-stats.png`
- `/opt/cursor/artifacts/screenshots/07-entry.png`
- `/opt/cursor/artifacts/screenshots/08-admin.png`

首页横幅文字是“AI 未配置”，并说明本地嵌入是 all-MiniLM-L6-v2。错题列表标明“演示数据”。

## 2026-11-21 收尾核对

按消息中的 SR_RULE_V1 改了调度，不再使用早先写的原版 SM-2。MySQL 上一次失败的 V3 已清掉半成品列后重跑。

```text
cd backend && DB_PASSWORD=exam_local_dev_only DB_USER=exam mvn -q test
退出码 0
Flyway: Successfully applied 1 migration, now at version v3
```

黄金测试覆盖连续 q=4 的间隔 1、3、8、20、30 与第 5 次归档，答错后的 E=2300，以及提示压分和困难自评。核心流程测试里，同一幂等键重放成功，未达归档条件的手工归档被拒绝。

```text
cd frontend && npm test && npm run build
Test Files  1 passed (1)
Tests  2 passed (2)
vite build 成功
```

界面按移动优先重做。390 宽使用底部 Tab：今日、错题、录入、统计、我的。答题页提交栏固定在底部。1440 宽使用左侧导航。截图是视口截图，不是把固定栏拍进长图中部：

- `/opt/cursor/artifacts/screenshots/1440-login.png`
- `/opt/cursor/artifacts/screenshots/1440-today.png`
- `/opt/cursor/artifacts/screenshots/1440-questions.png`
- `/opt/cursor/artifacts/screenshots/1440-entry.png`
- `/opt/cursor/artifacts/screenshots/1440-review.png`
- `/opt/cursor/artifacts/screenshots/1440-stats.png`
- `/opt/cursor/artifacts/screenshots/1440-admin.png`
- `/opt/cursor/artifacts/screenshots/390-login.png`
- `/opt/cursor/artifacts/screenshots/390-today.png`
- `/opt/cursor/artifacts/screenshots/390-questions.png`
- `/opt/cursor/artifacts/screenshots/390-entry.png`
- `/opt/cursor/artifacts/screenshots/390-review.png`
- `/opt/cursor/artifacts/screenshots/390-stats.png`
- `/opt/cursor/artifacts/screenshots/390-admin.png`

## 仍未完成

- 原附件文件仍未读到。表名映射和算法以消息中的约束为准，见 `docs/implementation-deviations.md`。
- 没有 `ai_call_log` 独立表，也没有通用 `idempotency_record` 表。
- 真实视觉模型未配置，截图解析的成功路径未测。
- Docker 仍未安装，Compose 未运行。
- 时区注册后锁定，没有做到“延迟到下一学习日再生效”。

## Docker

```text
docker --version
command not found
```

2026-11-21 再次执行，仍然是 `command not found`。Compose 与 Dockerfile 已提交，未在本环境构建或启动。

## 2026-11-21 安卓 debug APK

学生端用 Capacitor 8.6.2 打进安卓工程。包名 `edu.examreview.student`。这是 `assembleDebug` 的调试签名包，不是应用商店包。

```text
cd frontend && npm test && npm run build
Test Files  2 passed (2)
Tests  5 passed (5)
vite build 成功

bash scripts/build-android-apk.sh
BUILD SUCCESSFUL
```

产物：

- 路径：`/opt/cursor/artifacts/exam-review-student-debug.apk`
- 大小：9015446 字节
- SHA-256：`e37040fdea78f290747fad985117c532fbfb81c49bf7e55a910eb7f57cddd9ba`
- 签名：Android Debug（`C=US, O=Android, CN=Android Debug`）。证书 SHA-256 `243e812fbbcc11cf5fc2acf6a8c6f01ffda327689c37f3a9464f2dbbbbd77378`
- minSdk 24，targetSdk 36，compileSdk 36
- 权限：`INTERNET`、`CAMERA`。相册走系统照片选择器，没有额外的存储读权限
- `src/main` 禁止明文 HTTP。`src/debug` 允许明文，因为 Android 网络安全配置不能按局域网网段放行。页面在 `https://localhost`，调试包打开了 WebView 混合内容，否则访问不了 `http://10.0.2.2`

Java 在改了 CORS（增加 `https://localhost`、`http://localhost`、`capacitor://localhost`）后重新启动。`mvn -q test` 退出码 0，Flyway 仍是 schema version 3。Python `pytest` 13 passed。

从本机用 `Origin: https://localhost` 实测：

- `OPTIONS/GET /api/system/health` 返回 `Access-Control-Allow-Origin: https://localhost`
- `Origin: https://evil.example` 的健康检查没有该允许头，HTTP 403
- 注册、登录、场景列表、截图上传、附件下载都带上了该允许头
- 上传 1×1 PNG 后任务错误是“未配置视觉模型，不能解析截图，也不会猜测题目或标准答案。”下载字节与上传一致
- 注销后原访问令牌访问 `/api/auth/me` 为 401“登录已注销”，刷新也为 401

模拟器：API 34 Google APIs、Pixel 6，KVM 可用，已安装并启动该 APK。`adb shell` 访问 `http://10.0.2.2:43121/api/system/health` 返回 200。App 内登录同一账号 `apk_1795261936` 后看到今日页、错题列表里的“（等待解析）”、录入页的拍照/相册、统计里的 1 道题，以及“AI 未配置”。设置页“保存并测试连接”出现“已连上这台服务器”。填写 `http://127.0.0.1:43121` 时页面写明手机上的 localhost 不是开发电脑。强制停止再打开仍停留在今日页；点“退出登录”后回到登录页，再强制停止打开仍是登录页，服务器地址仍保留为 `http://10.0.2.2:43121`。

截图（模拟器 WebView 或系统界面，不是浏览器里的 H5）：

- `/opt/cursor/artifacts/screenshots/apk-01-login.png`
- `/opt/cursor/artifacts/screenshots/apk-02-connection-error.png`
- `/opt/cursor/artifacts/screenshots/apk-03-today.png`
- `/opt/cursor/artifacts/screenshots/apk-04-questions.png`
- `/opt/cursor/artifacts/screenshots/apk-05-entry.png`
- `/opt/cursor/artifacts/screenshots/apk-06-stats.png`
- `/opt/cursor/artifacts/screenshots/apk-07-settings.png`
- `/opt/cursor/artifacts/screenshots/apk-11-camera-permission.png`
- `/opt/cursor/artifacts/screenshots/apk-10-photo-picker.png`
- `/opt/cursor/artifacts/screenshots/apk-13-relaunch.png`
- `/opt/cursor/artifacts/screenshots/apk-14-logout.png`

### 安卓这项没有测过，不能写成通过

- 没有用相机真正拍到一张照片，也没有从相册选中图片再上传。模拟器相册是空的（“No photos or videos”）。系统弹出了相机权限框；拒绝后 `dumpsys` 里 `CAMERA granted=false`。拒绝后的中文提示没有在页面上被记录到，不能算这条提示已在真机上验收。
- 软键盘没有做遮挡检查。Android 的 `Keyboard.setResizeMode` 在当前插件里返回未实现，高度靠 Activity 的 `adjustResize`。模拟器 WebView 113 的控制台有一条“Error injecting safe area CSS”，页面仍能显示，状态栏没有盖住内容。
- 返回键只确认监听被调用（登录页 `canGoBack=false`），没有做多级页面返回的完整点击验收。
- 没有真机，没有发布签名，没有 `assembleRelease`。
- 真实视觉模型仍未配置。Docker 仍未运行。原附件仍未读到。没有 `ai_call_log` 表，没有通用幂等表。时区仍是注册后锁定。
