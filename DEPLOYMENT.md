# 部署指南

本文档提供 Selenium 搜索自动化系统的完整部署指南，涵盖本地开发环境、Docker 部署和 Kubernetes 生产环境部署。

## 目录

- [前置要求](#前置要求)
- [本地开发环境搭建](#本地开发环境搭建)
- [Docker 部署](#docker-部署)
- [Kubernetes 部署](#kubernetes-部署)
- [配置说明](#配置说明)
- [监控和日志](#监控和日志)
- [故障排查](#故障排查)

---

## 前置要求

### 通用要求

- **操作系统**：Linux (推荐 Ubuntu 20.04+)、macOS 或 Windows 10/11
- **网络**：稳定的互联网连接（用于下载依赖和访问搜索引擎）

### 本地开发环境

- **Java 17** 或更高版本
  ```bash
  java -version
  # 预期输出：openjdk version "17.0.x" 或更高
  ```

- **Maven 3.8+**
  ```bash
  mvn -version
  # 预期输出：Apache Maven 3.8.x 或更高
  ```

- **Chrome 浏览器**（用于 Selenium WebDriver）
  - 下载地址：https://www.google.com/chrome/

- **ChromeDriver**（与 Chrome 版本匹配）
  - 下载地址：https://chromedriver.chromium.org/
  - 或使用 WebDriverManager 自动管理

- **Docker** 和 **Docker Compose**（用于运行依赖服务）
  ```bash
  docker --version
  docker-compose --version
  ```

### Docker 部署

- **Docker 20.10+**
- **Docker Compose 2.0+**
- **至少 4GB 可用内存**
- **至少 10GB 可用磁盘空间**

### Kubernetes 部署

- **Kubernetes 1.24+**
- **kubectl** 命令行工具
- **Helm 3.0+**（可选，用于简化部署）
- **至少 3 个工作节点**（生产环境推荐）
- **每个节点至少 4GB 内存和 2 CPU 核心**

---

## 本地开发环境搭建

### 1. 克隆项目

```bash
git clone https://github.com/zhixiaoyuan/search-automation.git
cd search-automation
```


### 2. 启动依赖服务

使用 Docker Compose 启动 Redis 和其他依赖服务：

```bash
# 启动基础服务（Redis）
docker-compose up -d redis

# 可选：启动 Kafka（如果需要消息推送功能）
docker-compose --profile kafka up -d

# 可选：启动监控服务（Prometheus + Grafana）
docker-compose --profile monitoring up -d

# 可选：启动调试工具（Redis Commander）
docker-compose --profile debug up -d
```

验证服务状态：

```bash
docker-compose ps
```

预期输出：

```
NAME                  IMAGE                    STATUS
search-redis          redis:7-alpine           Up (healthy)
```

### 3. 配置环境变量

创建 `.env` 文件（可选，用于覆盖默认配置）：

```bash
cp .env.example .env
```

编辑 `.env` 文件：

```properties
# Redis 配置
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=

# 日志级别
LOGGING_LEVEL_ROOT=INFO
LOGGING_LEVEL_COM_ZHIXIAOYUAN=DEBUG

# WebDriver 配置
SEARCH_AUTOMATION_WEBDRIVER_POOLSIZE=5
SEARCH_AUTOMATION_WEBDRIVER_HEADLESS=true
```

### 4. 构建项目

```bash
# 清理并构建所有模块
mvn clean install

# 跳过测试（加快构建速度）
mvn clean install -DskipTests
```

构建成功后，预期输出：

```
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Summary:
[INFO] 
[INFO] Search Automation Parent ........................... SUCCESS
[INFO] search-common ...................................... SUCCESS
[INFO] search-domain ...................................... SUCCESS
[INFO] search-infrastructure .............................. SUCCESS
[INFO] search-adapter ..................................... SUCCESS
[INFO] search-monitoring .................................. SUCCESS
[INFO] search-application ................................. SUCCESS
[INFO] search-api ......................................... SUCCESS
[INFO] search-boot ........................................ SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### 5. 运行应用

#### 方式 1：使用 Maven 插件

```bash
cd search-boot
mvn spring-boot:run
```

#### 方式 2：直接运行 JAR 文件

```bash
java -jar search-boot/target/search-boot-1.0-SNAPSHOT.jar
```

#### 方式 3：使用自定义配置文件

```bash
java -jar search-boot/target/search-boot-1.0-SNAPSHOT.jar \
  --spring.profiles.active=development \
  --spring.data.redis.host=localhost
```

### 6. 验证服务

#### 健康检查

```bash
curl http://localhost:8080/actuator/health
```

预期响应：

```json
{
  "status": "UP",
  "components": {
    "diskSpace": {
      "status": "UP"
    },
    "ping": {
      "status": "UP"
    },
    "redis": {
      "status": "UP",
      "details": {
        "version": "7.0.0"
      }
    },
    "webDriverPool": {
      "status": "UP",
      "details": {
        "activeCount": 0,
        "idleCount": 5,
        "totalCount": 5
      }
    }
  }
}
```

#### 执行测试搜索

```bash
curl -X POST http://localhost:8080/api/v1/search \
  -H "Content-Type: application/json" \
  -d '{
    "keyword": "Java 17",
    "engine": "google",
    "maxResults": 5
  }'
```

#### 查看 Prometheus 指标

```bash
curl http://localhost:8080/actuator/prometheus
```

### 7. 访问监控界面（可选）

如果启动了监控服务：

- **Grafana**：http://localhost:3000
  - 默认用户名：`admin`
  - 默认密码：`admin`

- **Prometheus**：http://localhost:9091

- **Redis Commander**：http://localhost:8081

- **Kafka UI**：http://localhost:8090

### 8. 停止服务

```bash
# 停止应用（Ctrl+C）

# 停止 Docker 服务
docker-compose down

# 停止并删除数据卷
docker-compose down -v
```

---

## Docker 部署

### 1. 构建 Docker 镜像

#### 方式 1：使用 Dockerfile

```bash
# 构建镜像
docker build -t search-automation:1.0 .

# 查看镜像
docker images | grep search-automation
```

#### 方式 2：使用 Maven 插件（推荐）

在 `search-boot/pom.xml` 中配置 Jib 插件后：

```bash
mvn clean compile jib:dockerBuild
```

### 2. 运行单个容器

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=production \
  -e REDIS_HOST=host.docker.internal \
  -e REDIS_PORT=6379 \
  search-automation:1.0
```

### 3. 使用 Docker Compose（推荐）

#### 启动完整环境

```bash
# 启动所有服务
docker-compose up -d

# 查看日志
docker-compose logs -f search-automation

# 查看服务状态
docker-compose ps
```

#### 启动特定 Profile

```bash
# 启动基础服务（应用 + Redis）
docker-compose up -d

# 启动包含 Kafka 的完整环境
docker-compose --profile kafka up -d

# 启动包含监控的完整环境
docker-compose --profile monitoring up -d

# 启动所有服务（包括调试工具）
docker-compose --profile kafka --profile monitoring --profile debug up -d
```

### 4. 验证部署

```bash
# 检查容器状态
docker-compose ps

# 查看应用日志
docker-compose logs -f search-automation

# 健康检查
curl http://localhost:8080/actuator/health

# 执行测试搜索
curl -X POST http://localhost:8080/api/v1/search \
  -H "Content-Type: application/json" \
  -d '{"keyword": "Docker", "engine": "google"}'
```

### 5. 资源限制和优化

#### 调整 Docker Compose 资源限制

编辑 `docker-compose.yml`：

```yaml
services:
  search-automation:
    deploy:
      resources:
        limits:
          cpus: '4.0'      # 增加 CPU 限制
          memory: 4G       # 增加内存限制
        reservations:
          cpus: '1.0'
          memory: 2G
```

#### 调整 JVM 参数

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -e JAVA_OPTS="-Xms1g -Xmx4g -XX:+UseG1GC" \
  search-automation:1.0
```

### 6. 数据持久化

#### 挂载日志目录

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -v $(pwd)/logs:/app/logs \
  search-automation:1.0
```

#### 挂载配置文件

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -v $(pwd)/config/application.yml:/app/config/application.yml:ro \
  -v $(pwd)/search-adapter/src/main/resources/locators:/app/config/locators:ro \
  search-automation:1.0
```

### 7. 网络配置

#### 创建自定义网络

```bash
# 创建网络
docker network create search-network

# 启动 Redis
docker run -d \
  --name search-redis \
  --network search-network \
  redis:7-alpine

# 启动应用
docker run -d \
  --name search-automation \
  --network search-network \
  -p 8080:8080 \
  -e REDIS_HOST=search-redis \
  search-automation:1.0
```

### 8. 停止和清理

```bash
# 停止服务
docker-compose stop

# 停止并删除容器
docker-compose down

# 停止并删除容器和数据卷
docker-compose down -v

# 删除镜像
docker rmi search-automation:1.0
```

---

## Kubernetes 部署

### 1. 准备 Kubernetes 集群

#### 验证集群连接

```bash
kubectl cluster-info
kubectl get nodes
```

#### 创建命名空间

```bash
kubectl create namespace search-automation

# 设置默认命名空间
kubectl config set-context --current --namespace=search-automation
```

### 2. 创建 ConfigMap

#### 创建 Locators 配置

```bash
kubectl create configmap locators-config \
  --from-file=search-adapter/src/main/resources/locators/ \
  -n search-automation
```

#### 创建应用配置

创建 `k8s/configmap.yaml`：

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: search-automation-config
  namespace: search-automation
data:
  application.yml: |
    spring:
      application:
        name: search-automation
      profiles:
        active: production
      data:
        redis:
          host: search-redis
          port: 6379
    
    search:
      automation:
        webDriver:
          poolSize: 10
          maxUsageCount: 100
          enableStealth: true
          headless: true
        cache:
          enabled: true
          ttlMinutes: 1440
        healthCheck:
          enabled: true
          intervalMinutes: 15
```

应用配置：

```bash
kubectl apply -f k8s/configmap.yaml
```

### 3. 创建 Secret

```bash
# 创建 Redis 密码 Secret
kubectl create secret generic redis-secret \
  --from-literal=password=your-redis-password \
  -n search-automation

# 创建镜像拉取 Secret（如果使用私有镜像仓库）
kubectl create secret docker-registry regcred \
  --docker-server=your-registry.com \
  --docker-username=your-username \
  --docker-password=your-password \
  --docker-email=your-email@example.com \
  -n search-automation
```

### 4. 部署 Redis

创建 `k8s/redis-deployment.yaml`：

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: search-redis
  namespace: search-automation
spec:
  replicas: 1
  selector:
    matchLabels:
      app: search-redis
  template:
    metadata:
      labels:
        app: search-redis
    spec:
      containers:
      - name: redis
        image: redis:7-alpine
        ports:
        - containerPort: 6379
        resources:
          requests:
            memory: "256Mi"
            cpu: "250m"
          limits:
            memory: "512Mi"
            cpu: "500m"
        volumeMounts:
        - name: redis-data
          mountPath: /data
      volumes:
      - name: redis-data
        persistentVolumeClaim:
          claimName: redis-pvc
---
apiVersion: v1
kind: Service
metadata:
  name: search-redis
  namespace: search-automation
spec:
  selector:
    app: search-redis
  ports:
  - port: 6379
    targetPort: 6379
  type: ClusterIP
---
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: redis-pvc
  namespace: search-automation
spec:
  accessModes:
  - ReadWriteOnce
  resources:
    requests:
      storage: 10Gi
```

应用配置：

```bash
kubectl apply -f k8s/redis-deployment.yaml
```


### 5. 部署应用

创建 `k8s/deployment.yaml`：

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: search-automation
  namespace: search-automation
  labels:
    app: search-automation
    version: v1
spec:
  replicas: 3
  selector:
    matchLabels:
      app: search-automation
  template:
    metadata:
      labels:
        app: search-automation
        version: v1
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/port: "8080"
        prometheus.io/path: "/actuator/prometheus"
    spec:
      containers:
      - name: search-automation
        image: search-automation:1.0
        imagePullPolicy: IfNotPresent
        ports:
        - name: http
          containerPort: 8080
          protocol: TCP
        - name: management
          containerPort: 8081
          protocol: TCP
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "production"
        - name: REDIS_HOST
          value: "search-redis"
        - name: REDIS_PORT
          value: "6379"
        - name: REDIS_PASSWORD
          valueFrom:
            secretKeyRef:
              name: redis-secret
              key: password
        - name: JAVA_OPTS
          value: "-Xms1g -Xmx2g -XX:+UseG1GC -XX:MaxGCPauseMillis=200"
        resources:
          requests:
            memory: "2Gi"
            cpu: "1000m"
          limits:
            memory: "4Gi"
            cpu: "2000m"
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8081
          initialDelaySeconds: 60
          periodSeconds: 10
          timeoutSeconds: 5
          failureThreshold: 3
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8081
          initialDelaySeconds: 30
          periodSeconds: 5
          timeoutSeconds: 3
          failureThreshold: 3
        volumeMounts:
        - name: config
          mountPath: /app/config
          readOnly: true
        - name: locators
          mountPath: /app/config/locators
          readOnly: true
        - name: logs
          mountPath: /app/logs
      volumes:
      - name: config
        configMap:
          name: search-automation-config
      - name: locators
        configMap:
          name: locators-config
      - name: logs
        emptyDir: {}
      imagePullSecrets:
      - name: regcred
---
apiVersion: v1
kind: Service
metadata:
  name: search-automation
  namespace: search-automation
  labels:
    app: search-automation
spec:
  type: LoadBalancer
  selector:
    app: search-automation
  ports:
  - name: http
    port: 80
    targetPort: 8080
    protocol: TCP
  - name: management
    port: 8081
    targetPort: 8081
    protocol: TCP
```

应用配置：

```bash
kubectl apply -f k8s/deployment.yaml
```

### 6. 配置自动扩缩容（HPA）

创建 `k8s/hpa.yaml`：

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: search-automation-hpa
  namespace: search-automation
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: search-automation
  minReplicas: 2
  maxReplicas: 10
  metrics:
  # CPU 使用率
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  # 内存使用率
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  # 自定义指标：请求队列长度（需要 Prometheus Adapter）
  - type: Pods
    pods:
      metric:
        name: search_queue_length
      target:
        type: AverageValue
        averageValue: "100"
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
      - type: Percent
        value: 50
        periodSeconds: 60
    scaleUp:
      stabilizationWindowSeconds: 0
      policies:
      - type: Percent
        value: 100
        periodSeconds: 30
      - type: Pods
        value: 2
        periodSeconds: 30
      selectPolicy: Max
```

应用配置：

```bash
kubectl apply -f k8s/hpa.yaml
```

### 7. 配置 Ingress（可选）

创建 `k8s/ingress.yaml`：

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: search-automation-ingress
  namespace: search-automation
  annotations:
    kubernetes.io/ingress.class: nginx
    cert-manager.io/cluster-issuer: letsencrypt-prod
    nginx.ingress.kubernetes.io/rate-limit: "100"
    nginx.ingress.kubernetes.io/ssl-redirect: "true"
spec:
  tls:
  - hosts:
    - search.example.com
    secretName: search-automation-tls
  rules:
  - host: search.example.com
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: search-automation
            port:
              number: 80
```

应用配置：

```bash
kubectl apply -f k8s/ingress.yaml
```

### 8. 验证部署

#### 检查 Pod 状态

```bash
kubectl get pods -n search-automation
```

预期输出：

```
NAME                                 READY   STATUS    RESTARTS   AGE
search-automation-7d8f9c5b6d-abc12   1/1     Running   0          2m
search-automation-7d8f9c5b6d-def34   1/1     Running   0          2m
search-automation-7d8f9c5b6d-ghi56   1/1     Running   0          2m
search-redis-5f7b8c9d6e-xyz78        1/1     Running   0          5m
```

#### 检查服务状态

```bash
kubectl get svc -n search-automation
```

#### 查看日志

```bash
# 查看特定 Pod 日志
kubectl logs -f search-automation-7d8f9c5b6d-abc12 -n search-automation

# 查看所有 Pod 日志
kubectl logs -f -l app=search-automation -n search-automation
```

#### 执行健康检查

```bash
# 获取 Service 外部 IP
EXTERNAL_IP=$(kubectl get svc search-automation -n search-automation -o jsonpath='{.status.loadBalancer.ingress[0].ip}')

# 健康检查
curl http://$EXTERNAL_IP/actuator/health

# 执行测试搜索
curl -X POST http://$EXTERNAL_IP/api/v1/search \
  -H "Content-Type: application/json" \
  -d '{"keyword": "Kubernetes", "engine": "google"}'
```

### 9. 监控和日志

#### 部署 Prometheus Operator（可选）

```bash
# 添加 Prometheus Operator Helm 仓库
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo update

# 安装 Prometheus Operator
helm install prometheus prometheus-community/kube-prometheus-stack \
  --namespace monitoring \
  --create-namespace
```

#### 配置 ServiceMonitor

创建 `k8s/servicemonitor.yaml`：

```yaml
apiVersion: monitoring.coreos.com/v1
kind: ServiceMonitor
metadata:
  name: search-automation
  namespace: search-automation
  labels:
    app: search-automation
spec:
  selector:
    matchLabels:
      app: search-automation
  endpoints:
  - port: management
    path: /actuator/prometheus
    interval: 30s
```

应用配置：

```bash
kubectl apply -f k8s/servicemonitor.yaml
```

#### 配置日志收集（ELK Stack）

如果使用 ELK Stack，配置 Filebeat DaemonSet 收集日志：

```bash
# 安装 Elastic Operator
kubectl apply -f https://download.elastic.co/downloads/eck/2.10.0/crds.yaml
kubectl apply -f https://download.elastic.co/downloads/eck/2.10.0/operator.yaml

# 部署 Elasticsearch 和 Kibana
kubectl apply -f k8s/elasticsearch.yaml
kubectl apply -f k8s/kibana.yaml
kubectl apply -f k8s/filebeat.yaml
```

### 10. 滚动更新

#### 更新镜像

```bash
# 构建新镜像
docker build -t search-automation:1.1 .

# 推送到镜像仓库
docker push your-registry.com/search-automation:1.1

# 更新 Deployment
kubectl set image deployment/search-automation \
  search-automation=your-registry.com/search-automation:1.1 \
  -n search-automation

# 查看滚动更新状态
kubectl rollout status deployment/search-automation -n search-automation
```

#### 回滚部署

```bash
# 查看历史版本
kubectl rollout history deployment/search-automation -n search-automation

# 回滚到上一个版本
kubectl rollout undo deployment/search-automation -n search-automation

# 回滚到特定版本
kubectl rollout undo deployment/search-automation --to-revision=2 -n search-automation
```

### 11. 清理资源

```bash
# 删除应用
kubectl delete -f k8s/deployment.yaml

# 删除 Redis
kubectl delete -f k8s/redis-deployment.yaml

# 删除 ConfigMap 和 Secret
kubectl delete configmap search-automation-config locators-config -n search-automation
kubectl delete secret redis-secret -n search-automation

# 删除命名空间（会删除所有资源）
kubectl delete namespace search-automation
```

---

## 配置说明

### 核心配置项

#### application.yml

```yaml
spring:
  application:
    name: search-automation
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:development}
  
  # Redis 配置
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      database: 0
      timeout: 5000ms
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
          min-idle: 5
          max-wait: 2000ms
  
  # Kafka 配置（可选）
  kafka:
    enabled: ${KAFKA_ENABLED:false}
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
      acks: all
      retries: 3

# 搜索自动化配置
search:
  automation:
    # WebDriver 配置
    webDriver:
      poolSize: ${WEBDRIVER_POOL_SIZE:10}
      maxUsageCount: ${WEBDRIVER_MAX_USAGE_COUNT:100}
      enableStealth: ${WEBDRIVER_ENABLE_STEALTH:true}
      enableZombieProcessCleaner: ${WEBDRIVER_ENABLE_ZOMBIE_CLEANER:true}
      headless: ${WEBDRIVER_HEADLESS:true}
      timeout: 30s
      
    # 缓存配置
    cache:
      enabled: ${CACHE_ENABLED:true}
      ttlMinutes: ${CACHE_TTL_MINUTES:1440}
      
    # 重试配置
    retry:
      maxAttempts: 3
      initialIntervalMs: 1000
      multiplier: 2.0
      maxIntervalMs: 10000
      
    # 断路器配置
    circuitBreaker:
      failureRateThreshold: 50
      slowCallRateThreshold: 50
      slowCallDurationThresholdSeconds: 5
      waitDurationInOpenStateSeconds: 60
      permittedNumberOfCallsInHalfOpenState: 10
      slidingWindowSize: 100
      minimumNumberOfCalls: 10
      
    # 速率限制配置
    rateLimit:
      requestsPerSecond: ${RATE_LIMIT_RPS:1}
      timeoutDuration: 5s
      
    # 并发配置
    concurrency:
      maxConcurrent: ${MAX_CONCURRENT:10}
      corePoolSize: 5
      maxPoolSize: 20
      queueCapacity: 100
      keepAliveSeconds: 60
      
    # 健康检查配置
    healthCheck:
      enabled: ${HEALTH_CHECK_ENABLED:true}
      intervalMinutes: 15
      alertThreshold: 3
      circuitBreakerThreshold: 5
      benchmarkKeywords:
        - test
        - example
        - hello world

# 监控配置
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
      base-path: /actuator
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}
      environment: ${spring.profiles.active}

# 日志配置
logging:
  level:
    root: ${LOGGING_LEVEL_ROOT:INFO}
    com.zhixiaoyuan.search: ${LOGGING_LEVEL_APP:DEBUG}
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n"
  file:
    name: logs/search-automation.log
    max-size: 100MB
    max-history: 30
```


#### application-production.yml

```yaml
spring:
  # 生产环境 Redis 配置
  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT}
      password: ${REDIS_PASSWORD}
      ssl:
        enabled: true
      lettuce:
        pool:
          max-active: 50
          max-idle: 20
          min-idle: 10
  
  # 生产环境 Kafka 配置
  kafka:
    enabled: true
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}
    properties:
      security.protocol: SASL_SSL
      sasl.mechanism: PLAIN
      sasl.jaas.config: ${KAFKA_SAAS_JAAS_CONFIG}

# 生产环境搜索配置
search:
  automation:
    webDriver:
      poolSize: 20
      maxUsageCount: 100
      enableStealth: true
      enableZombieProcessCleaner: true
      headless: true
    
    cache:
      enabled: true
      ttlMinutes: 1440
    
    retry:
      maxAttempts: 5
    
    circuitBreaker:
      failureRateThreshold: 30
      waitDurationInOpenStateSeconds: 120
    
    rateLimit:
      requestsPerSecond: 2
    
    concurrency:
      maxConcurrent: 50
      corePoolSize: 10
      maxPoolSize: 50

# 生产环境日志配置
logging:
  level:
    root: WARN
    com.zhixiaoyuan.search: INFO
  file:
    name: /app/logs/search-automation.log
    max-size: 500MB
    max-history: 90
```

### 环境变量

支持通过环境变量覆盖配置：

| 环境变量 | 说明 | 默认值 |
|---------|------|--------|
| `SPRING_PROFILES_ACTIVE` | Spring 配置文件 | `development` |
| `REDIS_HOST` | Redis 主机地址 | `localhost` |
| `REDIS_PORT` | Redis 端口 | `6379` |
| `REDIS_PASSWORD` | Redis 密码 | 空 |
| `KAFKA_ENABLED` | 是否启用 Kafka | `false` |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka 服务器地址 | `localhost:9092` |
| `WEBDRIVER_POOL_SIZE` | WebDriver 对象池大小 | `10` |
| `WEBDRIVER_MAX_USAGE_COUNT` | 软重置阈值 | `100` |
| `WEBDRIVER_ENABLE_STEALTH` | 启用 Stealth 脚本 | `true` |
| `WEBDRIVER_ENABLE_ZOMBIE_CLEANER` | 启用僵尸进程清理 | `true` |
| `WEBDRIVER_HEADLESS` | 无头模式 | `true` |
| `CACHE_ENABLED` | 启用缓存 | `true` |
| `CACHE_TTL_MINUTES` | 缓存 TTL（分钟） | `1440` |
| `RATE_LIMIT_RPS` | 速率限制（请求/秒） | `1` |
| `MAX_CONCURRENT` | 最大并发数 | `10` |
| `HEALTH_CHECK_ENABLED` | 启用健康检查 | `true` |
| `LOGGING_LEVEL_ROOT` | 根日志级别 | `INFO` |
| `LOGGING_LEVEL_APP` | 应用日志级别 | `DEBUG` |
| `JAVA_OPTS` | JVM 参数 | `-Xms512m -Xmx2g` |

### Locators 配置

Locators 配置文件位于 `search-adapter/src/main/resources/locators/`，支持热加载。

#### 示例：google-2.0.yaml

```yaml
version: "2.0"
engine: "google"
selectors:
  result_container: "div.g"
  title: "h3"
  url: "a[href]"
  description: "div.VwiC3b"
  display_url: "cite"
  ad_indicator: "span:contains('广告')"
  position_attribute: "data-position"
  
  # 弹窗选择器
  cookie_consent_button: "button#L2AGLb"
  
  # 验证码检测
  captcha_indicator: "div#recaptcha"
```

#### 热加载机制

系统每 60 秒检查一次 Locators 配置文件的变更，自动重新加载。

---

## 监控和日志

### Prometheus 监控

#### 核心指标

| 指标名称 | 类型 | 说明 |
|---------|------|------|
| `search_requests_total` | Counter | 搜索请求总数 |
| `search_duration_seconds` | Histogram | 搜索耗时分布 |
| `search_errors_total` | Counter | 搜索错误总数 |
| `webdriver_pool_active` | Gauge | 活跃 WebDriver 实例数 |
| `webdriver_pool_idle` | Gauge | 空闲 WebDriver 实例数 |
| `engine_health_status` | Gauge | 引擎健康状态（1=健康，0=失败） |
| `engine_health_consecutive_failures` | Gauge | 连续失败次数 |
| `cache_hits_total` | Counter | 缓存命中次数 |
| `cache_misses_total` | Counter | 缓存未命中次数 |

#### Prometheus 配置

`deployment/prometheus/prometheus.yml`：

```yaml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

scrape_configs:
  - job_name: 'search-automation'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['search-automation:8080']
    relabel_configs:
      - source_labels: [__address__]
        target_label: instance
```

#### Grafana 仪表板

导入预配置的 Grafana 仪表板：`deployment/grafana/dashboard.json`

仪表板包含：
- 搜索请求 QPS
- 搜索成功率
- 搜索耗时（P50/P95/P99）
- WebDriver 池状态
- 引擎健康状态
- 缓存命中率

### 结构化日志

#### 日志格式

系统输出 JSON 格式的结构化日志：

```json
{
  "timestamp": "2024-01-15T10:30:00.123Z",
  "level": "INFO",
  "traceId": "550e8400-e29b-41d4-a716-446655440000",
  "spanId": "abc123",
  "thread": "http-nio-8080-exec-1",
  "logger": "com.zhixiaoyuan.search.application.SearchOrchestrator",
  "message": "搜索执行成功",
  "context": {
    "engine": "google",
    "keyword": "Java 17",
    "resultCount": 10,
    "executionTimeMs": 2345,
    "cached": false,
    "userId": "user-123"
  }
}
```

#### Logback 配置

`search-boot/src/main/resources/logback-spring.xml`：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>
    
    <!-- 控制台输出 -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder">
            <includeMdc>true</includeMdc>
            <includeContext>true</includeContext>
            <includeCallerData>false</includeCallerData>
        </encoder>
    </appender>
    
    <!-- 文件输出 -->
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/search-automation.log</file>
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>logs/search-automation-%d{yyyy-MM-dd}.%i.log</fileNamePattern>
            <timeBasedFileNamingAndTriggeringPolicy 
                class="ch.qos.logback.core.rolling.SizeAndTimeBasedFNATP">
                <maxFileSize>100MB</maxFileSize>
            </timeBasedFileNamingAndTriggeringPolicy>
            <maxHistory>30</maxHistory>
        </rollingPolicy>
    </appender>
    
    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
        <appender-ref ref="FILE"/>
    </root>
    
    <logger name="com.zhixiaoyuan.search" level="DEBUG"/>
</configuration>
```

#### ELK Stack 集成

如果使用 ELK Stack，配置 Filebeat 收集日志：

`filebeat.yml`：

```yaml
filebeat.inputs:
- type: log
  enabled: true
  paths:
    - /app/logs/*.log
  json.keys_under_root: true
  json.add_error_key: true

output.elasticsearch:
  hosts: ["elasticsearch:9200"]
  index: "search-automation-%{+yyyy.MM.dd}"

setup.kibana:
  host: "kibana:5601"
```

### 全链路追踪

#### Trace ID 生成

每个搜索请求都会分配唯一的 `traceId`：

```java
String traceId = UUID.randomUUID().toString();
MDC.put("traceId", traceId);
```

#### 追踪上下文透传

`traceId` 会在所有日志、监控指标和响应中透传：

```json
{
  "traceId": "550e8400-e29b-41d4-a716-446655440000",
  "query": {...},
  "results": [...]
}
```

#### Jaeger 集成（可选）

如果需要更详细的分布式追踪，可以集成 Jaeger：

```yaml
# application.yml
spring:
  application:
    name: search-automation
  sleuth:
    sampler:
      probability: 1.0
  zipkin:
    base-url: http://jaeger:9411
```

---

## 故障排查

### 常见问题

#### 1. WebDriver 启动失败

**症状**：
```
WebDriverAcquisitionException: Failed to create WebDriver instance
```

**原因**：
- Chrome 或 ChromeDriver 未安装
- Chrome 和 ChromeDriver 版本不匹配
- 容器环境缺少必要的依赖

**解决方案**：

```bash
# 检查 Chrome 版本
google-chrome --version

# 检查 ChromeDriver 版本
chromedriver --version

# Docker 环境：确保 Dockerfile 安装了 Chrome
RUN apk add --no-cache chromium chromium-chromedriver

# 容器环境：禁用沙箱模式
CHROME_FLAGS="--no-sandbox --disable-dev-shm-usage"
```

#### 2. Redis 连接失败

**症状**：
```
RedisConnectionException: Unable to connect to Redis
```

**原因**：
- Redis 服务未启动
- Redis 主机地址或端口配置错误
- 网络不通

**解决方案**：

```bash
# 检查 Redis 服务状态
docker-compose ps redis

# 测试 Redis 连接
redis-cli -h localhost -p 6379 ping

# 检查环境变量
echo $REDIS_HOST
echo $REDIS_PORT

# 更新配置
export REDIS_HOST=localhost
export REDIS_PORT=6379
```

#### 3. 搜索超时

**症状**：
```
SearchTimeoutException: Search operation timed out after 30 seconds
```

**原因**：
- 网络延迟
- 搜索引擎响应慢
- WebDriver 池耗尽

**解决方案**：

```yaml
# 增加超时时间
search:
  automation:
    webDriver:
      timeout: 60s

# 增加对象池大小
search:
  automation:
    webDriver:
      poolSize: 20
```

#### 4. 验证码检测

**症状**：
```
CaptchaDetectedException: Captcha detected on page
```

**原因**：
- 请求频率过高
- IP 被封禁
- Stealth 脚本未生效

**解决方案**：

```yaml
# 降低请求频率
search:
  automation:
    rateLimit:
      requestsPerSecond: 0.5

# 启用代理轮换
search:
  automation:
    proxy:
      enabled: true
      pool:
        - http://proxy1:8080
        - http://proxy2:8080

# 确保 Stealth 启用
search:
  automation:
    webDriver:
      enableStealth: true
```

#### 5. 内存溢出

**症状**：
```
OutOfMemoryError: Java heap space
```

**原因**：
- JVM 堆内存不足
- WebDriver 实例未释放
- 内存泄漏

**解决方案**：

```bash
# 增加 JVM 堆内存
export JAVA_OPTS="-Xms2g -Xmx4g -XX:+UseG1GC"

# 检查 WebDriver 池状态
curl http://localhost:8080/actuator/health

# 重启应用
docker-compose restart search-automation
```

#### 6. Locator 失效

**症状**：
```
NoSuchElementException: Unable to locate element
```

**原因**：
- 搜索引擎前端改版
- CSS 选择器过时

**解决方案**：

```bash
# 查看引擎健康状态
curl http://localhost:8080/api/health/engines

# 更新 Locators 配置
vim search-adapter/src/main/resources/locators/google-2.0.yaml

# 热加载配置（等待 60 秒）或重启应用
docker-compose restart search-automation
```

### 诊断工具

#### 健康检查

```bash
# 完整健康检查
curl http://localhost:8080/actuator/health

# 特定组件健康检查
curl http://localhost:8080/actuator/health/webDriverPool
curl http://localhost:8080/actuator/health/redis
```

#### 监控指标

```bash
# 查看所有指标
curl http://localhost:8080/actuator/metrics

# 查看特定指标
curl http://localhost:8080/actuator/metrics/search_requests_total
curl http://localhost:8080/actuator/metrics/webdriver_pool_active
```

#### 日志分析

```bash
# 查看最近的错误日志
docker-compose logs search-automation | grep ERROR

# 查看特定 Trace ID 的日志
docker-compose logs search-automation | grep "550e8400-e29b-41d4-a716-446655440000"

# 实时查看日志
docker-compose logs -f search-automation
```

#### 线程转储

```bash
# 生成线程转储
curl http://localhost:8080/actuator/threaddump > threaddump.json

# 分析线程状态
jstack <pid> > threaddump.txt
```

#### 堆转储

```bash
# 生成堆转储
curl http://localhost:8080/actuator/heapdump > heapdump.hprof

# 使用 jmap 生成堆转储
jmap -dump:live,format=b,file=heapdump.hprof <pid>

# 使用 VisualVM 或 Eclipse MAT 分析
```

### 性能调优

#### JVM 调优

```bash
# G1GC 配置（推荐）
JAVA_OPTS="-Xms2g -Xmx4g \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:G1HeapRegionSize=16m \
  -XX:InitiatingHeapOccupancyPercent=45 \
  -XX:+ParallelRefProcEnabled"

# GC 日志
JAVA_OPTS="$JAVA_OPTS \
  -Xlog:gc*:file=logs/gc.log:time,uptime,level,tags \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=logs/heapdump.hprof"
```

#### WebDriver 池调优

```yaml
search:
  automation:
    webDriver:
      poolSize: 20              # 根据并发需求调整
      maxUsageCount: 100        # 软重置阈值
      timeout: 30s              # 超时时间
```

#### 缓存调优

```yaml
search:
  automation:
    cache:
      enabled: true
      ttlMinutes: 1440          # 24 小时
      maxSize: 10000            # 最大缓存条目数
```

#### 并发调优

```yaml
search:
  automation:
    concurrency:
      maxConcurrent: 50         # 最大并发数
      corePoolSize: 10          # 核心线程数
      maxPoolSize: 50           # 最大线程数
      queueCapacity: 100        # 队列容量
```

---

## 安全最佳实践

### 1. 使用非 root 用户运行

Dockerfile 中已配置：

```dockerfile
RUN addgroup -g 1000 appuser && \
    adduser -D -u 1000 -G appuser appuser
USER appuser
```

### 2. 敏感信息管理

使用 Kubernetes Secret 或环境变量管理敏感信息：

```bash
# 创建 Secret
kubectl create secret generic app-secrets \
  --from-literal=redis-password=your-password \
  --from-literal=api-key=your-api-key
```

### 3. 网络隔离

使用 Kubernetes NetworkPolicy 限制网络访问：

```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: search-automation-netpol
spec:
  podSelector:
    matchLabels:
      app: search-automation
  policyTypes:
  - Ingress
  - Egress
  ingress:
  - from:
    - podSelector:
        matchLabels:
          app: ingress-nginx
    ports:
    - protocol: TCP
      port: 8080
  egress:
  - to:
    - podSelector:
        matchLabels:
          app: search-redis
    ports:
    - protocol: TCP
      port: 6379
```

### 4. 资源限制

始终配置资源限制，防止资源耗尽：

```yaml
resources:
  requests:
    memory: "2Gi"
    cpu: "1000m"
  limits:
    memory: "4Gi"
    cpu: "2000m"
```

### 5. 定期更新依赖

```bash
# 检查依赖更新
mvn versions:display-dependency-updates

# 更新依赖
mvn versions:use-latest-releases
```

---

## 备份和恢复

### Redis 数据备份

```bash
# 手动触发 RDB 快照
docker-compose exec redis redis-cli BGSAVE

# 复制 RDB 文件
docker cp search-redis:/data/dump.rdb ./backup/

# 恢复数据
docker cp ./backup/dump.rdb search-redis:/data/
docker-compose restart redis
```

### 配置备份

```bash
# 备份 Locators 配置
tar -czf locators-backup-$(date +%Y%m%d).tar.gz \
  search-adapter/src/main/resources/locators/

# 备份 Kubernetes 配置
kubectl get all -n search-automation -o yaml > k8s-backup.yaml
```

---

## 总结

本部署指南涵盖了 Selenium 搜索自动化系统的完整部署流程，包括：

- ✅ 本地开发环境搭建
- ✅ Docker 容器化部署
- ✅ Kubernetes 生产环境部署
- ✅ 详细的配置说明
- ✅ 监控和日志配置
- ✅ 故障排查指南
- ✅ 性能调优建议
- ✅ 安全最佳实践

如有问题，请参考：
- [README.md](README.md) - 项目概述和快速开始
- [API.md](docs/API.md) - API 文档
- [GitHub Issues](https://github.com/zhixiaoyuan/search-automation/issues) - 问题反馈

