# 备考错题智能复习系统

英语客观错题的录入、确认、带引用讲解和间隔复习。学生与管理员分权。Java 保存业务数据，Python 只做解析、嵌入、检索和讲解，不写业务表。

本环境两次都没有挂上原开发文档（`/agent/uploads` 不存在）。`docs/development-spec.md` 是根据任务说明整理的实现规格，不是原文副本。差异见 `docs/implementation-deviations.md`。

## 快速开始

```bash
git clone https://github.com/jycicy/exam-review-system.git
cd exam-review-system
cp .env.example .env
```

`.env.example` 只有占位符。至少改 `DB_PASSWORD`、`JWT_SECRET`（至少 32 字符）和 `INTERNAL_AI_TOKEN`。不要把填好的 `.env` 提交进仓库。先让本机 MySQL 8 和 Redis 7 已在监听，再分三个终端启动（安装命令、库用户和端口见下文）：

```bash
cd ai-service
python3 -m venv .venv && .venv/bin/pip install -r requirements.lock
set -a && source ../.env && set +a
.venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 43122
```

```bash
set -a && source .env && set +a
cd backend && mvn spring-boot:run
```

```bash
cd frontend && npm install && npm run dev
```

浏览器打开 http://127.0.0.1:43123 。没有生成模型密钥时，手工录入、确认、计划、判分、统计、归档仍可用；截图解析会失败并说明未配置，不会猜答案。

安卓安装包不在 git 里，也不能从聊天记录下载。在仓库根目录本地打包：

```bash
bash scripts/build-android-apk.sh
```

产物是 debug 签名，只适合毕设演示，不能上架。手机上的 `localhost` 不是开发电脑。说明见 `docs/android-install.md`。

## 环境与安装

需要 JDK 21、Maven、Python 3.12、Node.js 22、MySQL 8、Redis 7。Ubuntu 上可以：

```bash
sudo apt-get update
sudo apt-get install -y openjdk-21-jdk maven python3 python3-venv python3-pip mysql-server redis-server
```

Node 使用已安装的 22。可选 Docker；本机没有 Docker 时不要用 Compose 冒充已经启动。

初次启动顺序：先让 MySQL 和 Redis 监听本机，再装 Python 依赖、前端依赖，最后同时启动智能服务、Java、网页。Java 第一次启动会用 Flyway 建表。

```bash
cd ai-service
python3 -m venv .venv
.venv/bin/pip install -r requirements.lock
cd ../frontend
npm install
```

端口：网页 `43123`，Java `43121`，Python `43122`。Compose 对外只开 Nginx `43120`。

## 配置

```bash
cp .env.example .env
```

至少修改：

- `DB_PASSWORD`
- `JWT_SECRET`（至少 32 字符）
- `INTERNAL_AI_TOKEN`

`.env.example` 只有占位符。不要把真实密钥提交到仓库。

MySQL 需要已有库和用户，例如：

```sql
CREATE DATABASE exam_review CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'exam'@'%' IDENTIFIED BY '你的口令';
GRANT ALL ON exam_review.* TO 'exam'@'%';
```

表结构由 Java 启动时的 Flyway 迁移创建。时间戳按 UTC 写入，学习日按用户时区计算，默认 `Asia/Shanghai`。

## 启动

三个终端分别执行：

```bash
set -a && source .env && set +a
cd ai-service && .venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 43122
```

```bash
set -a && source .env && set +a
cd backend && mvn spring-boot:run
```

```bash
cd frontend && npm install && npm run dev
```

浏览器打开 [http://127.0.0.1:43123](http://127.0.0.1:43123)。

安卓学生端是可安装的 debug APK，不是再开一个网页。构建、权限、模拟器和局域网地址见 `docs/android-install.md`。重复打包：

```bash
bash scripts/build-android-apk.sh
```

交付的 APK 使用 Android 调试证书，只适合毕设演示，不能上架。手机上的 `localhost` 不是开发电脑。

首次启动若没有管理员：

- 设置了 `ADMIN_INITIAL_PASSWORD` 就用它。
- 留空则生成随机口令，写入 `data/initial-admin-password.txt`，权限仅所有者可读，不写入日志。
- 该账号 `mustChangePassword=1`，改密前只能改密或注销。

Python 虚拟环境：

```bash
cd ai-service
python3 -m venv .venv
.venv/bin/pip install -r requirements.lock
```

没有生成模型密钥时可以启动。手工录入、确认、计划、判分、统计、归档都可用。截图解析会失败并说明未配置，不会猜答案。知识文档仍可用本地真实嵌入 `all-MiniLM-L6-v2` 建索引；讲解在没有模型时只摘录命中的原文。

## 测试

```bash
cd backend && mvn test
cd ai-service && .venv/bin/python -m pytest -q
cd frontend && npm test && npm run build
```

连真实 MySQL 时：

```bash
cd backend && DB_PASSWORD='你的口令' DB_USER=exam mvn test
```

`MysqlMigrationTest` 在没有 `DB_PASSWORD` 时会跳过，不能把跳过写成通过。

核心接口演练：

```bash
bash scripts/demo-flow.sh
```

## 真实模型

在 `.env` 中填写 OpenAI 兼容接口，不要把密钥写进代码：

```bash
AI_MODE=real
LLM_BASE_URL=https://api.example.com/v1
LLM_API_KEY=你的密钥
LLM_MODEL=你的对话模型
LLM_VISION_MODEL=你的视觉模型
EMBEDDING_PROVIDER=openai
EMBEDDING_BASE_URL=https://api.example.com/v1
EMBEDDING_API_KEY=你的密钥
EMBEDDING_MODEL=你的嵌入模型
```

`AI_MODE=auto` 且只有嵌入密钥时，生成模型仍显示未配置。`AI_MODE=demo` 会明确标注演示：不读取图片，嵌入不是语义向量。上游失败不会改成演示结果。

本地嵌入默认是 Chroma 自带的 ONNX `all-MiniLM-L6-v2`，英文短文本更合适。中文语义检索请改用兼容嵌入接口。

## 演示数据

预置场景和知识点是系统参考数据。学生作答不会自动灌入。`scripts/demo-flow.sh` 会注册一个临时学生并写入题干以“【演示数据·自拟】”开头的自拟英语题，不是真题。

## 部署

```bash
docker compose --env-file .env up --build
```

网页入口是 `http://127.0.0.1:43120`。智能服务不映射到宿主机。本仓库的 Dockerfile 与 Compose 已写好；若当前机器没有 Docker，容器本身没有在这里启动。

## 备份与排查

- 备份 MySQL：`mysqldump -u exam -p exam_review > exam_review.sql`
- 向量在 `CHROMA_DIR`，上传文件在 `STORAGE_DIR`。删除知识文档必须走管理接口，才会同步删除向量。
- Redis 挂了时，登录仍可用，注销名单以数据库为准。接口会变慢，但不会把已注销令牌放行。
- 智能服务没起来时，`/api/system/status` 会说明未连接。手工流程不受影响。
- 版本冲突返回 HTTP 409。用同一幂等键重复提交不会第二次计分。
- 日志不记录口令、令牌和密钥。

## 文档

- `docs/development-spec.md`：当前实现规格
- `docs/implementation-deviations.md`：和任务说明、未能读到的原文之间的差异
- `docs/verification-report.md`：实际跑过的命令和结果
- `docs/demo-script.md`：演示步骤
- `docs/android-install.md`：安卓 debug APK 的构建、安装、权限和连接说明
