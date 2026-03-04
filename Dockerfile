# Selenium 搜索自动化系统 - Dockerfile
# 基于 eclipse-temurin:17-jre-alpine 构建轻量级生产镜像

# 构建阶段
FROM maven:3.9-eclipse-temurin-17-alpine AS builder

WORKDIR /build

# 复制 POM 文件并下载依赖（利用 Docker 缓存层）
COPY pom.xml .
COPY search-common/pom.xml search-common/
COPY search-domain/pom.xml search-domain/
COPY search-infrastructure/pom.xml search-infrastructure/
COPY search-adapter/pom.xml search-adapter/
COPY search-monitoring/pom.xml search-monitoring/
COPY search-application/pom.xml search-application/
COPY search-api/pom.xml search-api/
COPY search-boot/pom.xml search-boot/

RUN mvn dependency:go-offline -B

# 复制源代码并构建
COPY search-common/src search-common/src
COPY search-domain/src search-domain/src
COPY search-infrastructure/src search-infrastructure/src
COPY search-adapter/src search-adapter/src
COPY search-monitoring/src search-monitoring/src
COPY search-application/src search-application/src
COPY search-api/src search-api/src
COPY search-boot/src search-boot/src

RUN mvn clean package -DskipTests -B

# 运行阶段
FROM eclipse-temurin:17-jre-alpine

# 维护者信息
LABEL maintainer="zhixiaoyuan"
LABEL description="Selenium 搜索自动化系统"
LABEL version="1.0"

# 安装必要的系统依赖和 Chrome
RUN apk update && \
    apk add --no-cache \
    # 基础工具
    curl \
    wget \
    bash \
    procps \
    # Chrome 依赖
    chromium \
    chromium-chromedriver \
    # 字体支持（避免中文乱码）
    font-noto-cjk \
    # 清理缓存
    && rm -rf /var/cache/apk/*

# 配置环境变量
ENV JAVA_OPTS="-Xms512m -Xmx2048m -XX:+UseG1GC -XX:MaxGCPauseMillis=200" \
    SPRING_PROFILES_ACTIVE=production \
    # Chrome 配置
    CHROME_BIN=/usr/bin/chromium-browser \
    CHROME_DRIVER=/usr/bin/chromedriver \
    # 禁用 Chrome 沙箱（容器环境必需）
    CHROME_FLAGS="--no-sandbox --disable-dev-shm-usage --disable-gpu --headless" \
    # 应用配置
    SERVER_PORT=8080 \
    MANAGEMENT_PORT=8081 \
    # 时区配置
    TZ=Asia/Shanghai

# 创建应用用户（安全最佳实践）
RUN addgroup -g 1000 appuser && \
    adduser -D -u 1000 -G appuser appuser

# 创建应用目录
WORKDIR /app

# 从构建阶段复制 JAR 文件
COPY --from=builder /build/search-boot/target/search-boot-*.jar app.jar

# 创建日志目录
RUN mkdir -p /app/logs && \
    chown -R appuser:appuser /app

# 切换到非 root 用户
USER appuser

# 暴露端口
EXPOSE 8080 8081

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8081/actuator/health || exit 1

# 启动命令
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
