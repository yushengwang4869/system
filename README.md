# 智选报价云（SmartQuote）

面向应急救援训练装备供应商的 AI 智能报价与销售协同平台：客户用自然语言描述需求，系统给出可解释、可审批、可导出、可对比的报价方案。

主要能力：商品与阶梯价、客户与商机、报价算价与版本快照、折扣审批、订单状态机、Excel/PDF 导出、免登录分享、经营大屏、知识库检索与 AI 智能选型。

## 技术栈

- 后端：Java 17 + Spring Boot 3.5 + MyBatis-Plus + MySQL 8 + Redis + RabbitMQ + MinIO
- AI：Python 3.11 + FastAPI + LangChain/LangGraph + Qdrant + 云端 LLM/Embedding/Rerank
- 前端：Vue 3.4 + TypeScript + Vite + Pinia + Element Plus + ECharts + Canvas 2D
- 部署：Docker Compose + Nginx，适配 2C4G / 4C4G 单机

## 目录结构

```text
backend/             Java 业务服务与生产 Dockerfile
ai-service/          Python AI 服务与生产 Dockerfile
frontend/            Vue 3 前端、Nginx 配置与生产 Dockerfile
docker/              八容器 Compose、MySQL 初始化与部署说明
reference_files/docs/  项目规范、任务看板与最终验收清单
```

## 一键部署

准备 Docker 与 Docker Compose，然后执行：

```bash
cd docker
cp .env.example .env
# 编辑 .env：至少修改 JWT_SECRET，并填写 LLM/Embedding/Rerank 云端配置
docker compose up -d --build
```

启动后包含 MySQL、Redis、RabbitMQ、MinIO、Qdrant、后端、AI、前端 Nginx 共 8 个容器：

| 服务 | 默认地址 | 说明 |
| --- | --- | --- |
| 前端 | http://localhost | SPA、 `/api` 与 `/ai-api` 反向代理 |
| 后端健康检查 | http://localhost:8080/api/v1/health | 也可经前端 `/api/v1/health` 访问 |
| AI 健康检查 | http://localhost:8000/health | FastAPI |
| RabbitMQ 管理台 | http://localhost:15672 | 本地开发使用 |
| MinIO 控制台 | http://localhost:9001 | 本地开发使用 |
| Qdrant Dashboard | http://localhost:6333/dashboard | 向量库 |

端口可通过 `BACKEND_PORT`、`AI_PORT`、`FRONTEND_PORT` 等覆盖。详细资源限制、镜像源、备份恢复与压测命令见 [docker/README.md](docker/README.md)。

> MySQL 首次启动自动执行 `docker/mysql/init/` 下的建表、角色权限与演示数据脚本。已有数据卷时不会重复初始化，修改脚本后需手工导入。

## 本地开发

1. 只启动基础设施：

```bash
cd docker
docker compose up -d mysql redis rabbitmq minio qdrant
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
# WSL / macOS：source .venv/bin/activate
uvicorn app.main:app --reload --port 8000
```

健康检查：`http://localhost:8000/health`。

4. 启动前端：

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。前端通过 Vite 代理访问后端与 AI 服务。

## 演示账号

| 账号 | 密码 | 角色 | 说明 |
| --- | --- | --- | --- |
| `admin` | `admin@wys_4869` | ADMIN | 管理员，拥有全部权限，用于数据维护 |
| `demo` | `Demo@123456` | VIEWER | 只读展示；AI 智能选型可用并限流，不可加入报价 |

> 以上仅为本地开发初始密码，部署到公网前务必修改。种子脚本使用 `INSERT IGNORE`，可重复执行。

## 环境变量

- `backend/.env`：MySQL、Redis、RabbitMQ、MinIO、JWT、CORS 等，参考 `backend/.env.example`。
- `ai-service/.env`：LLM/Embedding/Rerank、Qdrant、数据库 DSN 等，参考 `ai-service/.env.example`。
- `docker/.env`：八容器部署与构建参数，参考 `docker/.env.example`。
- 前端：`frontend/.env.development` 与 `frontend/.env.production`。

`.env` 不提交 Git；示例文件只保留占位符。AI 云端密钥未配置时，商品筛选仍可使用，但 AI 对话不可用。

## 测试与构建

```bash
# 后端
cd backend
mvn -B -ntp test

# AI
cd ai-service
pytest

# 前端
cd frontend
npm run lint
npm run test:unit
npm run build
```

当前回归结果：后端 224/224、AI 32/32、前端 27/27；后端核心行覆盖 79.0%、AI 总行覆盖 57%、前端 utils 行覆盖 75.89%。

最终验收状态与证据见 [验收清单](reference_files/docs/acceptance.md)。功能、质量、普通接口与 AI 性能、部署检查均已通过；20 次真实 SSE 首字 P95 501ms、完整响应最大 10500ms。24 小时长稳仍为生产放行观察项。

## 项目文档

- [产品需求规格](reference_files/docs/spec.md)
- [技术规范](reference_files/docs/tech.md)
- [数据模型与接口](reference_files/docs/schema.md)
- [任务看板](reference_files/docs/tasks.md)
- [最终验收清单](reference_files/docs/acceptance.md)
- [AI 协作提示词](reference_files/docs/agent.md)
- [Docker 部署说明](docker/README.md)
