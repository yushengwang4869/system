# 本地开发环境（Docker）

本目录负责完整运行环境：MySQL、Redis、RabbitMQ、MinIO、Qdrant 五个基础设施，以及后端、AI 服务、前端 Nginx 三个应用容器。应用镜像通过 Dockerfile 构建，生产与本地联调共用同一套 Compose。

## 1. 环境要求

| 项 | 建议版本 | 说明 |
| --- | --- | --- |
| WSL | Ubuntu 22.04 LTS | Docker 运行在 WSL 内 |
| Docker Engine | 24+ | WSL 内安装或使用 Docker Desktop 的 WSL 集成 |
| Docker Compose | v2.20+ | 使用 `docker compose`，不是旧版 `docker-compose` |
| JDK | 17 或 21 LTS | 项目以 Java 17 编译；不建议用 24+ 构建，Lombok/构建插件可能不兼容 |
| Node.js | 20 或 22 LTS | 不建议使用 23/25 等奇数版本；Vite 5 对非 LTS 支持不稳定 |
| Python | 3.11（3.12 可用） | 3.13/3.14 可能缺少部分依赖轮子，不建议 |

> 宿主机版本高于建议版本时，优先使用 LTS；Java 25、Node 25、Python 3.14 这类过新的版本不作为本项目基线。

## 2. 启动

```bash
# 进入本目录（路径按你的仓库位置调整）
cd /mnt/d/codetest/system/docker

# 可选：复制环境变量文件；不复制也能用 compose 内置默认值启动
cp .env.example .env

# 下载镜像
docker compose pull

# 启动全部服务（首次会构建后端、AI、前端镜像）
docker compose up -d --build

# 只启动基础设施（开发时 Java/Python/Node 在宿主机运行）
docker compose up -d mysql redis rabbitmq qdrant minio

# 查看状态
docker compose ps
```

全部容器为 `Up` 且自带健康检查的容器为 `healthy` 即启动成功。

## 3. 服务与端口

| 服务 | 容器名 | 端口 | 账号 / 说明 |
| --- | --- | --- | --- |
| MySQL | `smartquote-mysql` | 3306 | 库 `smartquote`；用户 `smartquote` / `smartquote_dev`；root 密码见 `.env.example` |
| Redis | `smartquote-redis` | 6379 | 密码 `smartquote_dev` |
| RabbitMQ | `smartquote-rabbitmq` | 5672 / 15672 | 管理台 http://localhost:15672；用户 `smartquote` / `smartquote_dev` |
| MinIO | `smartquote-minio` | 9000 / 9001 | 控制台 http://localhost:9001；账号见 `.env.example` |
| Qdrant | `smartquote-qdrant` | 6333 / 6334 | Dashboard http://localhost:6333/dashboard |
| 后端 | `smartquote-backend` | 8080 → 容器 8080 | Spring Boot，健康检查 `/api/v1/health` |
| AI 服务 | `smartquote-ai` | 8000 → 容器 8000 | FastAPI，健康检查 `/health` |
| 前端 | `smartquote-frontend` | 80 → 容器 80 | Nginx 托管 dist，反代 `/api`、`/ai-api` |

端口冲突时，修改 `.env` 中对应的 `*_PORT` 或 `BACKEND_PORT` / `AI_PORT` / `FRONTEND_PORT` 后重新 `docker compose up -d`。

```powershell
# PowerShell 临时覆盖端口示例
$env:BACKEND_PORT='8081'; $env:AI_PORT='8001'; $env:FRONTEND_PORT='8082'
docker compose up -d --build
```

## 4. 健康检查

```bash
# 容器状态
docker compose ps

# MySQL
docker compose exec mysql mysqladmin ping -h 127.0.0.1 -uroot -p"$MYSQL_ROOT_PASSWORD"

# Redis
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" ping

# RabbitMQ
docker compose exec rabbitmq rabbitmq-diagnostics -q ping

# MinIO
curl -f http://localhost:9000/minio/health/live

# Qdrant
curl -f http://localhost:6333/healthz
```

## 5. 从 Windows 访问

WSL2 默认会把端口转发到 Windows 的 `localhost`，直接使用 `127.0.0.1:端口` 即可。

如果访问不到：

```bash
# 在 WSL 中查看 IP
hostname -I
```

然后用 `http://<WSL-IP>:端口` 访问，并确认 Windows 防火墙允许。

## 6. RabbitMQ 延迟消息插件

延迟消息是审批超时功能需要的。默认没有挂载 `enabled_plugins`，避免镜像差异导致启动失败。

方式一（推荐，先确认镜像自带插件）：

```bash
docker compose exec rabbitmq rabbitmq-plugins enable rabbitmq_delayed_message_exchange
docker compose exec rabbitmq rabbitmq-plugins list | grep delayed
```

方式二：确认插件存在后，取消 `docker-compose.yml` 中下面这行注释，再重建容器：

```yaml
- ./rabbitmq/enabled_plugins:/etc/rabbitmq/enabled_plugins:ro
```

## 7. 停止与清理

```bash
# 停止并保留数据
docker compose down

# 停止并删除所有数据卷（会清空 MySQL/Redis/RabbitMQ/MinIO/Qdrant 数据）
docker compose down -v
```

MySQL 初始化脚本只在数据卷第一次创建时执行。需要重新初始化时，执行 `docker compose down -v` 后再启动。

## 8. 说明

- MinIO 官方镜像 `minio/minio` 已从 Docker Hub 与 Quay 全部下架（2026 起匿名拉取返回 401），本项目改用 Chainguard 从官方源码构建的免费镜像 `cgr.dev/chainguard/minio:latest`，环境变量与启动命令与原官方镜像一致。
- `docker-compose.yml` 中的密码都有开发默认值，方便直接启动；正式部署必须通过环境变量覆盖。
- `.env` 含密码，不要提交；根目录 `.gitignore` 已忽略 `docker/.env`。
- 业务库表结构与种子数据由 `mysql/init/` 下三个脚本管理：`01-init.sql`（30 张表）、`02-seed.sql`（角色/权限/账号/字典）、`03-demo-data.sql`（演示数据），容器首次初始化时按文件名顺序自动执行。初始账号见根目录 README。
- 应用镜像：后端 `backend/Dockerfile`（Maven 构建 + JRE 运行）、AI `ai-service/Dockerfile`、前端 `frontend/Dockerfile`（Vite 构建 + Nginx）。Nginx 配置见 `frontend/nginx.conf`，SSE 已关闭缓冲。
- 国内构建默认使用 PyPI 清华源、npm 华为/淘宝镜像、Maven 阿里云镜像；海外环境可删除 `backend/maven-settings.xml` 或通过 `.env` 覆盖 `PIP_INDEX_URL` / `NPM_REGISTRY`。

## 9. 2C4G / 4C4G 资源限制

Compose 已为 8 个容器设置内存上限（合计 3392m，约 3.31G），预留系统开销，可稳定运行于 2C4G 或 4C4G 单机：

| 容器 | 上限 | 容器 | 上限 |
| --- | --- | --- | --- |
| MySQL | 768m | 后端 | 576m |
| Redis | 192m | AI 服务 | 768m |
| RabbitMQ | 384m | 前端 Nginx | 64m |
| MinIO | 256m | Qdrant | 384m |

Java 使用 `-XX:MaxRAMPercentage=70` 自适应容器内存。`docker stats` 可查看实时占用。

## 10. 备份与恢复演练

```bash
# 备份（在 docker 目录执行；使用容器内环境变量，避免明文密码落盘）
docker compose exec -T mysql sh -c 'mysqldump -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF "$MYSQL_DATABASE"' > backup.sql

# 恢复到临时库并核对（示例）
docker compose exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "CREATE DATABASE smartquote_restore_t72;"'
docker exec -i smartquote-mysql mysql -uroot -p"$MYSQL_ROOT_PASSWORD" smartquote_restore_t72 < backup.sql
```

恢复后核对表数量（30）与核心表行数一致，再删除临时库。生产建议每日全量备份并保留 7 天。

## 11. 压测与长稳

核心读接口压测（商品、分类、客户、报价、订单）建议 50 并发、持续 1 分钟：

```bash
# 示例（需先准备有效 JWT）
ab -n 20000 -c 50 -H "Authorization: Bearer <token>" http://127.0.0.1/api/v1/products?page=1\&size=10
```

验收基线：错误率 <1%，P95 <300ms；容器无重启、无 OOM。24 小时长稳需在生产服务器持续观察 `docker stats` 与容器重启次数。

2C2G 轻量部署按 20 并发验收：错误率 <1%，P95 <500ms；AI 指标保持不变。

## 12. 轻量部署（2C2G）

`docker-compose.lite.yml` 只启动 6 个容器：MySQL、Redis、Qdrant、后端、AI、前端，去掉了 RabbitMQ 和 MinIO：

- 审批提醒与超时改由后端 `ApprovalDeadlineJob` 每分钟扫描 `approval_task.deadline`，业务行为不变。
- 上传文件写入 Docker 卷 `file-data`，通过 `/files/**` 访问，不再需要对象存储。
- 内存上限合计 1296m（MySQL 352m、后端 384m、AI 288m、Qdrant 160m、Redis 64m、前端 48m），实测常驻约 650MB。

```bash
cd docker
docker compose -f docker-compose.lite.yml up -d --wait
```

注意事项：

1. 服务器上不要构建镜像。Vite/Maven 构建峰值会超过 2GB，请在本地或 CI 构建后推送镜像，服务器只执行 `docker compose -f docker-compose.lite.yml pull`。
2. 建议 2C2G 服务器额外配置 2GB swap，避免构建缓存或流量尖峰触发 OOM。
3. 本地文件卷备份：
   ```bash
   docker run --rm -v system_file-data:/data -v "$PWD":/backup alpine \
     tar czf /backup/files-$(date +%F).tar.gz -C /data .
   ```
4. 升级回完整版：停掉轻量栈后执行 `docker compose -f docker-compose.yml up -d`，两个 Compose 共用 `system_*` 数据卷。
5. 2C2G 下建议把后端和 AI 的副本数固定为 1，不要启用多 worker。
