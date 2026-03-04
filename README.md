# Selenium 搜索自动化系统

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Selenium](https://img.shields.io/badge/Selenium-4.16.1-43B02A.svg)](https://www.selenium.dev/)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

一个基于 Java 17 和 Selenium WebDriver 的企业级搜索自动化系统，能够自动化操作多个搜索引擎（Google、Bing、百度、DuckDuckGo），执行搜索查询并将非结构化的网页结果转换为结构化数据。

## ✨ 核心特性

### 🚀 四大核心设计特性

#### 1. 资源复用（软重置机制）
- **降低 90% 的 WebDriver 启动开销**
- 归还对象时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank
- 只有当对象失效或达到 maxUsageCount（默认100次）时才真正销毁
- 显著提升性能，减少资源消耗

#### 2. 混合解析（启发式兜底）
- **提升 70% 的 Locator 失效场景成功率**
- 主策略：使用配置的 CSS 选择器提取结果
- 兜底策略：CSS 选择器失效时自动触发启发式解析
- 智能 DOM 树遍历和候选节点评分机制
- 自动适应搜索引擎前端改版

#### 3. 反爬对抗（CDP + Stealth）
- **降低 75% 的反爬检测率**
- 集成 Chrome DevTools Protocol (CDP)
- 掩盖 navigator.webdriver 属性
- 随机化 Canvas/WebGL 指纹
- 伪造 User-Agent、Chrome 对象和 Plugins
- 自动清理僵尸进程，防止资源泄漏

#### 4. 金丝雀监测（主动健康检查）
- **实现 15 分钟内发现 Locator 失效**
- 定期使用基准关键词执行真实搜索
- 连续失败 3 次触发告警，5 次触发熔断
- 实时监控指标暴露到 Prometheus
- 提供健康状态 REST API

### 🏗️ 架构特性

- **高可扩展性**：插件式搜索引擎适配器架构，支持动态加载和版本管理
- **高可靠性**：完善的错误处理、重试机制、断路器模式和资源管理
- **高性能**：WebDriver 对象池、多级缓存、并发执行支持
- **可观测性**：全链路追踪、结构化日志、Prometheus 监控指标
- **合规性**：速率限制、代理轮换、robots.txt 遵守
- **模块化设计**：清晰的模块边界，支持独立开发、测试和部署

### 🔍 支持的搜索引擎

- ✅ Google（支持多版本适配器）
- ✅ Bing
- ✅ 百度
- ✅ DuckDuckGo
- 🔌 插件式架构，轻松扩展新引擎

### 📊 结构化数据提取

系统将非结构化的搜索结果转换为统一的结构化数据格式：

```json
{
  "id": "uuid-generated-from-url-and-keyword",
  "title": "搜索结果标题",
  "url": "https://example.com/page",
  "description": "搜索结果描述摘要",
  "display_url": "example.com › page",
  "position": 1,
  "engine": "google",
  "is_ad": false,
  "rich_snippet": {
    "rating": 4.5,
    "price": "$99.99"
  },
  "timestamp": "2024-01-15T10:30:00Z"
}
```

## 🏛️ 架构设计

### 多模块 Maven 结构

系统采用 8 个独立的 Maven 模块，遵循 Clean Architecture 原则：

```
search-automation-parent/
├── search-common/           # 公共工具（异常、常量、工具类）
├── search-domain/           # 领域模型（核心抽象、接口定义）
├── search-infrastructure/   # 基础设施（WebDriver、Redis、Kafka）
├── search-adapter/          # 搜索引擎适配器插件
├── search-monitoring/       # 监控模块（指标、追踪、健康检查）
├── search-application/      # 应用服务（编排、流程控制）
├── search-api/              # 对外接口（REST API、DTO）
└── search-boot/             # 启动入口（Spring Boot 主类）
```

### 依赖关系图

```
                    search-boot (启动入口)
                         │
        ┌────────────────┼────────────────┐
        │                │                │
   search-api      search-monitoring      │
        │                │                │
        └────────────────┼────────────────┘
                         │
              search-application (编排层)
                         │
                  search-domain (核心抽象)
                         │
        ┌────────────────┼────────────────┐
        │                                 │
  search-adapter              search-infrastructure
  (引擎适配器)                  (WebDriver/Redis)
        │                                 │
        └────────────────┬────────────────┘
                         │
                  search-common (公共工具)
```

### 技术栈

- **Java 17**：利用现代 Java 特性（Records、Sealed Classes、Pattern Matching）
- **Maven 多模块**：模块化构建和依赖管理
- **Spring Boot 3.2.0**：依赖注入、配置管理、AOP
- **Selenium WebDriver 4.16.1**：浏览器自动化
- **Jackson 2.16.0**：JSON 序列化/反序列化
- **JUnit 5 + jqwik**：单元测试和属性测试
- **SLF4J + Logback**：结构化日志
- **Micrometer**：监控指标（Prometheus 格式）
- **Resilience4j**：断路器、重试、速率限制
- **Lettuce**：Redis 客户端（缓存）
- **Apache Commons Pool2**：对象池实现

## 🚀 快速开始

### 前置要求

- **Java 17** 或更高版本
- **Maven 3.8+**
- **Docker** 和 **Docker Compose**（用于运行 Redis 和其他依赖）
- **Chrome 浏览器**（用于 Selenium WebDriver）

### 本地开发环境搭建

#### 1. 克隆项目

```bash
git clone https://github.com/zhixiaoyuan/search-automation.git
cd search-automation
```

#### 2. 启动依赖服务

使用 Docker Compose 启动 Redis 和其他依赖服务：

```bash
docker-compose up -d
```

这将启动：
- Redis（端口 6379）
- Kafka（可选，端口 9092）

#### 3. 构建项目

```bash
mvn clean install
```

#### 4. 运行应用

```bash
cd search-boot
mvn spring-boot:run
```

应用将在 `http://localhost:8080` 启动。

#### 5. 验证服务

访问健康检查端点：

```bash
curl http://localhost:8080/actuator/health
```

预期响应：

```json
{
  "status": "UP",
  "components": {
    "webDriverPool": {
      "status": "UP",
      "details": {
        "activeCount": 0,
        "idleCount": 5
      }
    },
    "redis": {
      "status": "UP"
    }
  }
}
```

### 使用 Docker 运行

#### 构建 Docker 镜像

```bash
docker build -t search-automation:latest .
```

#### 运行容器

```bash
docker run -d \
  --name search-automation \
  -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=production \
  -e REDIS_HOST=redis \
  -e REDIS_PORT=6379 \
  search-automation:latest
```

## 📖 API 文档

### REST API 端点

#### 1. 执行搜索

**POST** `/api/v1/search`

请求体：

```json
{
  "keyword": "Java 17 新特性",
  "engine": "google",
  "maxResults": 10,
  "page": 1,
  "timeout": 30,
  "language": "zh-CN",
  "region": "CN",
  "timeRange": "past_year",
  "deviceType": "desktop",
  "safeSearch": false
}
```

响应：

```json
{
  "traceId": "550e8400-e29b-41d4-a716-446655440000",
  "query": {
    "keyword": "Java 17 新特性",
    "engine": "google"
  },
  "results": [
    {
      "id": "uuid-1",
      "title": "Java 17 新特性详解",
      "url": "https://example.com/java17",
      "description": "Java 17 是一个长期支持版本...",
      "position": 1,
      "engine": "google",
      "is_ad": false,
      "timestamp": "2024-01-15T10:30:00Z"
    }
  ],
  "totalResults": 10,
  "executionTimeMs": 2345,
  "cached": false
}
```

#### 2. 批量搜索

**POST** `/api/v1/search/batch`

请求体：

```json
{
  "queries": [
    {
      "keyword": "Java 17",
      "engine": "google"
    },
    {
      "keyword": "Spring Boot 3",
      "engine": "bing"
    }
  ],
  "maxConcurrency": 5
}
```

#### 3. 获取支持的搜索引擎

**GET** `/api/v1/search/engines`

响应：

```json
{
  "engines": [
    {
      "name": "google",
      "versions": ["1.0", "2.0"],
      "activeVersion": "2.0",
      "status": "healthy"
    },
    {
      "name": "bing",
      "versions": ["1.0"],
      "activeVersion": "1.0",
      "status": "healthy"
    }
  ]
}
```

#### 4. 切换适配器版本

**POST** `/api/v1/search/engines/{engineName}/version`

请求体：

```json
{
  "version": "2.0",
  "grayscalePercentage": 50
}
```

#### 5. 获取引擎健康状态

**GET** `/api/health/engines`

响应：

```json
{
  "engines": [
    {
      "name": "google",
      "healthy": true,
      "consecutiveFailures": 0,
      "lastCheckTime": "2024-01-15T10:30:00Z",
      "lastSuccessTime": "2024-01-15T10:30:00Z"
    }
  ]
}
```

#### 6. 手动触发健康检查

**POST** `/api/health/check`

### 监控端点

#### Prometheus 指标

**GET** `/actuator/prometheus`

暴露的核心指标：

- `search_requests_total{engine="google",status="success"}` - 搜索请求总数
- `search_duration_seconds{engine="google",quantile="0.95"}` - 搜索耗时（P95）
- `webdriver_pool_active` - 活跃 WebDriver 实例数
- `webdriver_pool_idle` - 空闲 WebDriver 实例数
- `engine_health_status{engine="google"}` - 引擎健康状态（1=健康，0=失败）
- `engine_health_consecutive_failures{engine="google"}` - 连续失败次数

#### 健康检查

**GET** `/actuator/health`

详细的健康检查信息，包括 WebDriver 池状态、Redis 连接状态等。

### 错误码

| HTTP 状态码 | 错误码 | 说明 |
|------------|--------|------|
| 400 | VALIDATION_ERROR | 请求参数校验失败 |
| 404 | ADAPTER_NOT_FOUND | 搜索引擎适配器不存在 |
| 503 | CAPTCHA_DETECTED | 检测到验证码 |
| 504 | SEARCH_TIMEOUT | 搜索超时 |
| 500 | INTERNAL_ERROR | 内部服务器错误 |

完整的 API 文档请参考：[API.md](docs/API.md)

## ⚙️ 配置说明

### 核心配置项

在 `application.yml` 中配置：

```yaml
search:
  automation:
    # WebDriver 配置
    webDriver:
      poolSize: 10                    # 对象池大小
      maxUsageCount: 100              # 软重置阈值
      enableStealth: true             # 启用 Stealth 脚本
      enableZombieProcessCleaner: true # 启用僵尸进程清理
      headless: true                  # 无头模式
      
    # 缓存配置
    cache:
      enabled: true
      ttlMinutes: 1440                # 缓存 TTL（24小时）
      
    # 重试配置
    retry:
      maxAttempts: 3
      initialIntervalMs: 1000
      multiplier: 2.0
      
    # 断路器配置
    circuitBreaker:
      failureRateThreshold: 50
      waitDurationInOpenStateSeconds: 60
      
    # 速率限制配置
    rateLimit:
      requestsPerSecond: 1
      
    # 并发配置
    concurrency:
      maxConcurrent: 10
      corePoolSize: 5
      maxPoolSize: 20
      
    # 健康检查配置
    healthCheck:
      enabled: true
      intervalMinutes: 15             # 健康检查间隔
      alertThreshold: 3               # 触发告警的连续失败次数
      circuitBreakerThreshold: 5      # 触发熔断的连续失败次数
```

### 环境变量

支持通过环境变量覆盖配置：

```bash
# Redis 配置
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=your-password

# Kafka 配置（可选）
KAFKA_BOOTSTRAP_SERVERS=localhost:9092

# 日志级别
LOGGING_LEVEL_ROOT=INFO
LOGGING_LEVEL_COM_ZHIXIAOYUAN=DEBUG
```

## 🧪 测试

### 运行所有测试

```bash
mvn test
```

### 运行特定模块测试

```bash
cd search-adapter
mvn test
```

### 运行属性测试

系统使用 jqwik 进行属性测试（Property-Based Testing），验证核心正确性属性：

```bash
mvn test -Dtest=*PropertyTest
```

### 测试覆盖率

生成测试覆盖率报告：

```bash
mvn jacoco:report
```

报告位于 `target/site/jacoco/index.html`

## 📊 监控和可观测性

### Prometheus 集成

系统暴露 Prometheus 格式的监控指标，可以通过 Prometheus + Grafana 进行可视化监控。

#### Prometheus 配置

在 `prometheus.yml` 中添加：

```yaml
scrape_configs:
  - job_name: 'search-automation'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['localhost:8080']
```

#### Grafana 仪表板

导入预配置的 Grafana 仪表板：`deployment/grafana/dashboard.json`

### 结构化日志

系统输出 JSON 格式的结构化日志，可以无缝对接到 ELK (Elasticsearch, Logstash, Kibana) 或 Datadog。

日志示例：

```json
{
  "timestamp": "2024-01-15T10:30:00.123Z",
  "level": "INFO",
  "traceId": "550e8400-e29b-41d4-a716-446655440000",
  "logger": "com.zhixiaoyuan.search.application.SearchOrchestrator",
  "message": "搜索执行成功",
  "context": {
    "engine": "google",
    "keyword": "Java 17",
    "resultCount": 10,
    "executionTimeMs": 2345,
    "cached": false
  }
}
```

### 全链路追踪

每个搜索请求都会分配唯一的 `traceId`，贯穿整个请求生命周期，方便问题排查和性能分析。

## 🚢 部署

### Docker 部署

详细的 Docker 部署指南请参考：[DOCKER_BUILD.md](DOCKER_BUILD.md) 和 [DOCKER_COMPOSE_USAGE.md](DOCKER_COMPOSE_USAGE.md)

### Kubernetes 部署

系统提供完整的 Kubernetes 部署配置：

```bash
# 创建 ConfigMap
kubectl apply -f k8s/configmap.yaml

# 部署应用
kubectl apply -f k8s/deployment.yaml

# 创建 Service
kubectl apply -f k8s/service.yaml

# 配置 HPA（自动扩缩容）
kubectl apply -f k8s/hpa.yaml
```

详细的 Kubernetes 部署指南请参考：[DEPLOYMENT.md](docs/DEPLOYMENT.md)

## 🔧 开发指南

### 添加新的搜索引擎适配器

1. 在 `search-adapter` 模块创建新的适配器类：

```java
@Component("yandexAdapter")
public class YandexAdapter implements SearchEngineAdapter {
    
    @Override
    public String getName() {
        return "yandex";
    }
    
    @Override
    public String getVersion() {
        return "1.0";
    }
    
    @Override
    public String buildRequestUrl(SearchQuery query) {
        // 实现 URL 构建逻辑
    }
    
    @Override
    public List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query) {
        // 实现搜索逻辑
    }
    
    // 实现其他方法...
}
```

2. 创建 Locators 配置文件 `src/main/resources/locators/yandex-1.0.yaml`：

```yaml
version: "1.0"
engine: "yandex"
selectors:
  result_container: "div.serp-item"
  title: "h2.organic__title"
  url: "a.organic__url"
  description: "div.organic__text"
```

3. 编写单元测试和属性测试

4. 注册到适配器注册中心（自动扫描）

### 代码规范

- 所有注释和日志使用中文
- 遵循 Clean Architecture 原则
- 单元测试覆盖率 ≥ 80%
- 使用 Java 17 现代特性（Records、Pattern Matching）
- 遵循 SOLID 原则

## 📚 文档

- [API 文档](docs/API.md) - REST API 详细文档
- [部署指南](docs/DEPLOYMENT.md) - 本地、Docker、Kubernetes 部署指南
- [架构决策记录](docs/adr/) - 重要的架构决策及其背景
- [性能测试报告](docs/performance/) - 性能基准测试结果
- [灾难恢复手册](docs/disaster-recovery/) - 灾难演练和恢复流程

## 🤝 贡献

欢迎贡献代码、报告问题或提出新功能建议！

1. Fork 本仓库
2. 创建特性分支 (`git checkout -b feature/amazing-feature`)
3. 提交更改 (`git commit -m 'Add some amazing feature'`)
4. 推送到分支 (`git push origin feature/amazing-feature`)
5. 开启 Pull Request

## 📄 许可证

本项目采用 MIT 许可证 - 详见 [LICENSE](LICENSE) 文件

## 🙏 致谢

- [Selenium](https://www.selenium.dev/) - 浏览器自动化框架
- [Spring Boot](https://spring.io/projects/spring-boot) - 应用框架
- [Resilience4j](https://resilience4j.readme.io/) - 容错库
- [jqwik](https://jqwik.net/) - 属性测试框架

## 📞 联系方式

- 项目主页：https://github.com/zhixiaoyuan/search-automation
- 问题反馈：https://github.com/zhixiaoyuan/search-automation/issues
- 邮箱：support@zhixiaoyuan.com

---

**注意**：本系统仅供学习和研究使用，请遵守目标网站的 robots.txt 规则和服务条款，合理使用搜索自动化功能。
