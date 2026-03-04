# Docker Compose 使用指南

本文档说明如何使用 Docker Compose 在本地开发环境中运行 Selenium 搜索自动化系统。

## 前置要求

- Docker Engine 20.10+
- Docker Compose 2.0+
- 至少 4GB 可用内存
- 至少 10GB 可用磁盘空间

## 快速开始

### 1. 基础启动（仅应用 + Redis）

```bash
# 启动应用和 Redis
docker-compose up -d

# 查看日志
docker-compose logs -f search-automation

# 查看所有服务状态
docker-compose ps
```

访问应用：
- REST API: http://localhost:8080
- 健康检查: http://localhost:8080/actuator/health
- Prometheus 指标: http://localhost:8080/actuator/prometheus

### 2. 启动 Kafka（可选）

```bash
# 启动应用 + Redis + Kafka + Zookeeper
docker-compose --profile kafka up -d

# 查看 Kafka 日志
docker-compose logs -f kafka

# 访问 Kafka UI（如果启用）
# http://localhost:8090
```

### 3. 启动监控栈（可选）

```bash
# 启动应用 + Redis + Prometheus + Grafana
docker-compose --profile monitoring up -d

# 访问 Grafana
# http://localhost:3000
# 默认用户名/密码: admin/admin
```

### 4. 启动调试工具（可选）

```bash
# 启动 Redis Commander
docker-compose --profile debug up -d

# 访问 Redis Commander
# http://localhost:8081
```

### 5. 启动所有服务

```bash
# 启动所有服务（包括 Kafka 和监控）
docker-compose --profile kafka --profile monitoring --profile debug up -d
```

## 服务端口映射

| 服务 | 容器端口 | 主机端口 | 说明 |
|------|---------|---------|------|
| search-automation | 8080 | 8080 | REST API |
| redis | 6379 | 6379 | Redis 缓存 |
| kafka | 9092 | 9093 | Kafka 消息队列 |
| kafka-ui | 8080 | 8090 | Kafka 管理界面 |
| redis-commander | 8081 | 8081 | Redis 管理界面 |
| prometheus | 9090 | 9091 | Prometheus 监控 |
| grafana | 3000 | 3000 | Grafana 可视化 |

## 常用命令

### 启动和停止

```bash
# 启动所有服务（后台运行）
docker-compose up -d

# 启动特定服务
docker-compose up -d search-automation redis

# 停止所有服务
docker-compose stop

# 停止并删除容器
docker-compose down

# 停止并删除容器、网络、卷
docker-compose down -v
```

### 日志查看

```bash
# 查看所有服务日志
docker-compose logs

# 查看特定服务日志
docker-compose logs search-automation

# 实时跟踪日志
docker-compose logs -f search-automation

# 查看最近 100 行日志
docker-compose logs --tail=100 search-automation
```

### 服务管理

```bash
# 重启服务
docker-compose restart search-automation

# 重新构建并启动
docker-compose up -d --build

# 查看服务状态
docker-compose ps

# 查看资源使用情况
docker stats
```

### 进入容器

```bash
# 进入应用容器
docker-compose exec search-automation bash

# 进入 Redis 容器
docker-compose exec redis redis-cli

# 进入 Kafka 容器
docker-compose exec kafka bash
```

## 配置说明

### 环境变量

可以通过创建 `.env` 文件来覆盖默认配置：

```bash
# .env 文件示例
SPRING_PROFILES_ACTIVE=development
SEARCH_AUTOMATION_WEBDRIVER_POOLSIZE=10
SEARCH_AUTOMATION_WEBDRIVER_HEADLESS=true
REDIS_MAX_MEMORY=1gb
KAFKA_LOG_RETENTION_HOURS=72
```

### 卷挂载

以下目录会被挂载到主机：

- `./logs` - 应用日志
- `./search-adapter/src/main/resources/locators` - Locators 配置（支持热加载）
- `./data/user-data` - 浏览器用户数据目录

### 资源限制

默认资源限制：

- **search-automation**: 2 CPU, 3GB 内存
- **redis**: 0.5 CPU, 512MB 内存
- **kafka**: 1 CPU, 1GB 内存

可以在 `docker-compose.yml` 中调整 `deploy.resources` 配置。

## 健康检查

所有服务都配置了健康检查：

```bash
# 查看健康状态
docker-compose ps

# 查看应用健康检查详情
curl http://localhost:8080/actuator/health

# 查看 Redis 健康状态
docker-compose exec redis redis-cli ping
```

## 故障排查

### 应用无法启动

```bash
# 查看详细日志
docker-compose logs search-automation

# 检查依赖服务是否健康
docker-compose ps

# 重新构建镜像
docker-compose build --no-cache search-automation
docker-compose up -d search-automation
```

### Redis 连接失败

```bash
# 检查 Redis 是否运行
docker-compose ps redis

# 测试 Redis 连接
docker-compose exec redis redis-cli ping

# 查看 Redis 日志
docker-compose logs redis
```

### Kafka 连接失败

```bash
# 检查 Kafka 和 Zookeeper 是否运行
docker-compose ps kafka zookeeper

# 查看 Kafka 日志
docker-compose logs kafka

# 测试 Kafka 连接
docker-compose exec kafka kafka-broker-api-versions --bootstrap-server localhost:9092
```

### 内存不足

```bash
# 查看资源使用情况
docker stats

# 减少服务数量（禁用 Kafka 和监控）
docker-compose down
docker-compose up -d search-automation redis

# 调整资源限制（编辑 docker-compose.yml）
```

## 开发工作流

### 1. 代码修改后重新部署

```bash
# 重新构建并启动
docker-compose up -d --build search-automation

# 查看启动日志
docker-compose logs -f search-automation
```

### 2. 修改 Locators 配置

Locators 配置支持热加载，修改后无需重启：

```bash
# 编辑配置文件
vim search-adapter/src/main/resources/locators/google-1.0.yaml

# 等待 60 秒（默认热加载间隔）
# 或手动触发重载（如果实现了 API）
curl -X POST http://localhost:8080/api/admin/reload-locators
```

### 3. 调试和测试

```bash
# 启动调试工具
docker-compose --profile debug up -d

# 访问 Redis Commander 查看缓存
# http://localhost:8081

# 执行测试搜索
curl -X POST http://localhost:8080/api/v1/search \
  -H "Content-Type: application/json" \
  -d '{"keyword": "test", "engine": "google", "maxResults": 10}'
```

## 生产环境注意事项

本 docker-compose 配置仅用于本地开发，生产环境请使用 Kubernetes 部署：

- 使用 `k8s/deployment.yaml` 进行生产部署
- 配置外部 Redis 集群（高可用）
- 配置外部 Kafka 集群（高可用）
- 启用 TLS/SSL 加密
- 配置资源限制和自动扩缩容
- 配置持久化存储和备份策略

## 清理

### 停止并删除所有容器

```bash
docker-compose down
```

### 删除所有数据卷

```bash
docker-compose down -v
```

### 删除所有镜像

```bash
docker-compose down --rmi all
```

### 完全清理

```bash
# 停止并删除所有容器、网络、卷、镜像
docker-compose down -v --rmi all

# 删除日志和数据目录
rm -rf logs/ data/
```

## 参考资料

- [Docker Compose 官方文档](https://docs.docker.com/compose/)
- [Spring Boot Docker 指南](https://spring.io/guides/gs/spring-boot-docker/)
- [Selenium Docker 镜像](https://github.com/SeleniumHQ/docker-selenium)
- [Redis Docker 镜像](https://hub.docker.com/_/redis)
- [Kafka Docker 镜像](https://hub.docker.com/r/confluentinc/cp-kafka)
