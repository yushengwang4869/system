# 本地开发环境（Docker）

本目录只负责本地基础设施：MySQL、Redis、RabbitMQ、MinIO、Qdrant。Java、Python、Node 服务在宿主机运行，后续再接入 Compose。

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

# 启动全部基础设施
docker compose up -d

# 查看状态
docker compose ps
```

全部容器为 `Up`（MySQL/Redis/RabbitMQ 为 `healthy`）即启动成功。

## 3. 服务与端口

| 服务 | 容器名 | 端口 | 账号 / 说明 |
| --- | --- | --- | --- |
| MySQL | `smartquote-mysql` | 3306 | 库 `smartquote`；用户 `smartquote` / `smartquote_dev`；root 密码见 `.env.example` |
| Redis | `smartquote-redis` | 6379 | 密码 `smartquote_dev` |
| RabbitMQ | `smartquote-rabbitmq` | 5672 / 15672 | 管理台 http://localhost:15672；用户 `smartquote` / `smartquote_dev` |
| MinIO | `smartquote-minio` | 9000 / 9001 | 控制台 http://localhost:9001；账号见 `.env.example` |
| Qdrant | `smartquote-qdrant` | 6333 / 6334 | Dashboard http://localhost:6333/dashboard |

端口冲突时，修改 `.env` 中对应的 `*_PORT` 后重新 `docker compose up -d`。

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
- 生产部署的 Nginx、应用镜像与 2C4G 资源限制在后续部署阶段加入。
