# Docker 构建和部署指南

## 快速开始

### 1. 构建 Docker 镜像

```bash
# 构建镜像
docker build -t search-automation:1.0 .

# 查看镜像
docker images | grep search-automation
```

### 2. 运行容器

```bash
# 基础运行
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -p 8081:8081 \
  search-automation:1.0

# 带环境变量运行
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -p 8081:8081 \
  -e SPRING_PROFILES_ACTIVE=production \
  -e JAVA_OPTS="-Xms1g -Xmx4g" \
  -e REDIS_HOST=redis \
  -e REDIS_PORT=6379 \
  search-automation:1.0
```

### 3. 查看日志

```bash
# 查看实时日志
docker logs -f search-automation

# 查看最近 100 行日志
docker logs --tail 100 search-automation
```

### 4. 健康检查

```bash
# 检查容器健康状态
docker ps --filter name=search-automation

# 访问健康检查端点
curl http://localhost:8081/actuator/health
```

## 环境变量配置

### 应用配置

| 环境变量 | 默认值 | 说明 |
|---------|--------|------|
| `SPRING_PROFILES_ACTIVE` | `production` | Spring 配置文件 |
| `SERVER_PORT` | `8080` | 应用端口 |
| `MANAGEMENT_PORT` | `8081` | 管理端口（Actuator） |
| `JAVA_OPTS` | `-Xms512m -Xmx2048m` | JVM 参数 |

### Chrome 配置

| 环境变量 | 默认值 | 说明 |
|---------|--------|------|
| `CHROME_BIN` | `/usr/bin/chromium-browser` | Chrome 可执行文件路径 |
| `CHROME_DRIVER` | `/usr/bin/chromedriver` | ChromeDriver 路径 |
| `CHROME_FLAGS` | `--no-sandbox --disable-dev-shm-usage` | Chrome 启动参数 |

### Redis 配置

| 环境变量 | 默认值 | 说明 |
|---------|--------|------|
| `REDIS_HOST` | `localhost` | Redis 主机 |
| `REDIS_PORT` | `6379` | Redis 端口 |
| `REDIS_PASSWORD` | - | Redis 密码（可选） |

### WebDriver 配置

| 环境变量 | 默认值 | 说明 |
|---------|--------|------|
| `WEBDRIVER_POOL_SIZE` | `10` | WebDriver 对象池大小 |
| `WEBDRIVER_MAX_USAGE_COUNT` | `100` | 软重置阈值 |
| `WEBDRIVER_ENABLE_STEALTH` | `true` | 启用 Stealth 模式 |

## 高级用法

### 挂载配置文件

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -p 8081:8081 \
  -v $(pwd)/config:/app/config \
  -e SPRING_CONFIG_LOCATION=/app/config/application.yml \
  search-automation:1.0
```

### 挂载日志目录

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -p 8081:8081 \
  -v $(pwd)/logs:/app/logs \
  search-automation:1.0
```

### 连接到外部 Redis

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -p 8081:8081 \
  -e REDIS_HOST=redis.example.com \
  -e REDIS_PORT=6379 \
  -e REDIS_PASSWORD=your_password \
  search-automation:1.0
```

## 多阶段构建优化

Dockerfile 使用多阶段构建，具有以下优势：

1. **构建阶段**（maven:3.9-eclipse-temurin-17-alpine）
   - 下载依赖
   - 编译源代码
   - 打包 JAR 文件

2. **运行阶段**（eclipse-temurin:17-jre-alpine）
   - 仅包含 JRE（无 JDK）
   - 安装 Chrome 和 ChromeDriver
   - 复制构建产物
   - 最终镜像体积更小

## 镜像大小优化

- 基础镜像：`eclipse-temurin:17-jre-alpine`（约 180MB）
- Chrome + ChromeDriver：约 150MB
- 应用 JAR：约 50-100MB
- 总计：约 380-430MB

## 安全最佳实践

1. **非 root 用户运行**
   - 创建 `appuser` 用户（UID 1000）
   - 所有应用进程以非 root 身份运行

2. **Chrome 沙箱配置**
   - 容器环境下使用 `--no-sandbox`
   - 使用 `--disable-dev-shm-usage` 避免共享内存问题

3. **健康检查**
   - 每 30 秒检查一次
   - 启动后 60 秒开始检查
   - 连续失败 3 次标记为不健康

## 故障排查

### 容器无法启动

```bash
# 查看容器日志
docker logs search-automation

# 进入容器调试
docker exec -it search-automation sh
```

### Chrome 无法启动

```bash
# 检查 Chrome 版本
docker exec search-automation chromium-browser --version

# 检查 ChromeDriver 版本
docker exec search-automation chromedriver --version

# 测试 Chrome 启动
docker exec search-automation chromium-browser --headless --no-sandbox --dump-dom https://www.google.com
```

### 内存不足

```bash
# 增加容器内存限制
docker run -d \
  --name search-automation \
  --memory=4g \
  --memory-swap=4g \
  -p 8080:8080 \
  search-automation:1.0
```

## 清理

```bash
# 停止容器
docker stop search-automation

# 删除容器
docker rm search-automation

# 删除镜像
docker rmi search-automation:1.0
```
