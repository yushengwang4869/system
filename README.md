# 智选报价云（SmartQuote）

面向应急救援训练装备供应商的 AI 智能报价与销售协同平台：客户用自然语言描述需求，系统给出可解释、可审批、可导出、可对比的报价方案。

## 技术栈

- 后端：Java 17 + Spring Boot 3.5 + MyBatis-Plus + MySQL 8 + Redis + RabbitMQ + MinIO
- AI：Python 3.11+ + FastAPI + LangChain/LangGraph + Qdrant + 云端 LLM/Embedding/Rerank
- 前端：Vue 3.4 + TypeScript + Vite + Pinia + Element Plus + ECharts + Three.js + GSAP
- 部署：Docker Compose + Nginx（本地开发先运行基础设施）

## 目录结构

```text
backend/        Java 业务服务
ai-service/     Python AI 服务
frontend/       Vue 3 前端
docker/         本地基础设施 Compose
reference_files/docs/  项目规范（spec/tech/schema/tasks/agent）
```

## 本地启动

1. 启动基础设施（MySQL/Redis/RabbitMQ/MinIO/Qdrant）：

```bash
cd docker
docker compose up -d
```

2. 启动后端：

```bash
cd backend
cp .env.example .env
mvn spring-boot:run
```

健康检查：`http://localhost:8080/api/v1/health`，Swagger：`http://localhost:8080/swagger-ui.html`。

3. 启动 AI 服务：

```bash
cd ai-service
cp .env.example .env
uv venv
uv pip install -r requirements.txt
# Windows PowerShell
.\.venv\Scripts\Activate.ps1
# WSL / macOS
# source .venv/bin/activate
uvicorn app.main:app --reload --port 8000
```

健康检查：`http://localhost:8000/health`。

4. 启动前端：

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。

## 初始账号

数据库初始化脚本位于 `docker/mysql/init/`，MySQL 容器首次启动时按文件名顺序自动执行：

- `01-init.sql`：创建数据库与 30 张业务表
- `02-seed.sql`：角色、权限、初始账号、分类、折扣策略、字典
- `03-demo-data.sql`：商品、客户、报价、订单等演示数据

| 账号 | 密码 | 角色 | 说明 |
| --- | --- | --- | --- |
| `admin` | `admin@wys_4869` | ADMIN | 管理员，拥有全部权限，用于数据维护 |
| `demo` | `Demo@123456` | VIEWER | 展示账号，仅可查看；AI 智能选型可用并限流 |

> 以上为本地开发初始密码，部署到公网前务必修改。脚本使用 `INSERT IGNORE`，可重复执行。
>
> 手工执行脚本时请使用 UTF-8 客户端（如 DBeaver、Navicat，或在 Git Bash / WSL 中通过 `docker exec -i ... mysql` 导入）。避免在 PowerShell 中用 `Get-Content | docker exec` 管道导入，否则中文可能变成乱码。
>
> MySQL 官方镜像仅在数据卷首次初始化时自动执行 `docker-entrypoint-initdb.d`；容器已初始化过时，修改脚本后需手动重新导入。

## 环境变量

- `backend/.env`：数据库、Redis、RabbitMQ、MinIO、JWT、跨域等，参考 `backend/.env.example`。
- `ai-service/.env`：LLM/Embedding/Rerank 密钥占位、Qdrant、数据库 DSN 等，参考 `ai-service/.env.example`。
- 前端环境变量在 `frontend/.env.development` 与 `frontend/.env.production`。

`.env` 不提交到 Git；LLM 等密钥当前为占位值，需要自行填写。

## 项目文档

- [产品需求规格](reference_files/docs/spec.md)
- [技术规范](reference_files/docs/tech.md)
- [数据模型与接口](reference_files/docs/schema.md)
- [任务看板](reference_files/docs/tasks.md)
- [AI 协作提示词](reference_files/docs/agent.md)
