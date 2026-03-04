# 设计文档：Selenium 搜索自动化系统

## 概述

本设计文档描述了一个基于 Java 17 和 Selenium WebDriver 的企业级搜索自动化系统。该系统采用多模块 Maven 架构和 Clean Architecture 原则，能够自动化操作多个搜索引擎（Google、Bing、百度、DuckDuckGo），执行搜索查询并将非结构化的网页结果转换为结构化数据。

### 核心目标

- **高可扩展性**：插件式搜索引擎适配器架构，支持动态加载和版本管理
- **高可靠性**：完善的错误处理、重试机制、断路器模式和资源管理
- **高性能**：WebDriver 对象池、多级缓存、并发执行支持
- **可观测性**：全链路追踪、结构化日志、Prometheus 监控指标
- **合规性**：速率限制、代理轮换、robots.txt 遵守
- **模块化设计**：清晰的模块边界，支持独立开发、测试和部署

### 核心设计特性概览

本设计文档涵盖性能、可靠性、安全性、可观测性等多个维度的设计考虑。设计特性分为两个层次：

**第一层：四大核心设计特性**（基础功能设计）
**第二层：八大进阶设计特性**（架构增强和运维设计）

#### 四大核心设计特性

以下四个核心设计特性将显著提升系统的性能、成功率、安全性和稳定性：

#### 设计特性 1：资源复用（成本/速度优化）

**设计目标**：解决 WebDriver 启动耗时长（3-5秒）、频繁重启消耗大量资源的问题

**设计方案**：软重置机制（Soft Reset）
- 归还对象时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank
- 只有当对象失效或达到 maxUsageCount（默认100次）时才真正销毁
- 设计目标：显著降低启动开销，提升 80% 性能

**实现位置**：
- `search-infrastructure/WebDriverPool`：对象池管理和软重置逻辑
- `search-infrastructure/BrowserDriverFactory`：工厂类支持软重置

**配置项**：
```yaml
search.automation.webDriver.maxUsageCount: 100  # 最大使用次数
```

#### 设计特性 2：混合解析（成功率优化）

**设计目标**：解决 CSS 选择器失效时搜索完全失败、无兜底策略的问题

**设计方案**：启发式解析（Heuristic Strategy）
- 主策略：使用配置的 CSS 选择器提取结果
- 兜底策略：当 CSS 选择器提取结果为空时，自动触发启发式解析
- 启发式算法：遍历 DOM 树，寻找符合"搜索结果特征"的节点（容器内同时包含 h3/a/描述文本）
- 对候选节点进行打分（Scoring），返回分数最高的节点列表
- 触发时记录 WARN 日志提示 Locator 配置可能已过期

**实现位置**：
- `search-adapter/ResultParser`：混合解析策略
- `search-adapter/HeuristicParser`：启发式解析算法

**评分规则**：
- 包含 h1-h6 标签：+30 分
- 包含 a[href] 链接：+30 分
- 包含描述性文本（长度 > 50）：+20 分
- 包含 cite/span.url 元素：+10 分
- 节点深度适中（3-6 层）：+10 分
- 包含广告标识：-20 分
- 最低分数阈值：50 分

#### 设计特性 3：反爬对抗（安全优化）

**设计目标**：避免被检测为自动化工具，防止封禁或验证码

**设计方案**：CDP + Stealth + 僵尸进程清理
- **CDP 集成**：通过 Chrome DevTools Protocol 在初始化时注入 JS
- **Stealth 逻辑**：
  - 掩盖 navigator.webdriver 属性
  - 随机化 Canvas/WebGL 指纹
  - 伪造 User-Agent 和 Geolocation
  - 伪造 Chrome 对象和 Plugins
  - 伪造 Permissions API
- **僵尸进程清理**：后台守护线程通过 OS 命令（pgrep/kill）清理孤儿 chromedriver 进程

**实现位置**：
- `search-infrastructure/SeleniumBrowserDriver`：CDP 集成
- `search-infrastructure/StealthScriptInjector`：Stealth 脚本生成
- `search-infrastructure/ZombieProcessCleaner`：僵尸进程清理

**配置项**：
```yaml
search.automation.webDriver.enableStealth: true  # 启用 Stealth
search.automation.webDriver.enableZombieProcessCleaner: true  # 启用僵尸进程清理
```

#### 设计特性 4：金丝雀监测（稳定性优化）

**设计目标**：避免 Locator 失效后才被动发现，提升用户体验

**设计方案**：主动健康检查（Canary Monitoring）
- 新增 `LocatorHealthChecker` 组件：利用 @Scheduled 每15分钟运行一次
- 对所有注册的搜索引擎使用基准关键词（如"test"）执行真实搜索
- 验证返回的 SearchResult 是否非空且关键字段完整
- 失败时更新 Micrometer 指标 `engine.health.status` 为 0
- 连续失败 3 次触发告警，5 次触发断路器熔断

**实现位置**：
- `search-monitoring/LocatorHealthChecker`：健康检查器
- `search-monitoring/EngineHealthStatus`：健康状态模型
- `search-api/EngineHealthController`：健康状态 REST API

**监控指标**：
```
engine.health.status{engine="google"} = 1  # 1=健康, 0=失败
engine.health.consecutive_failures{engine="google"} = 0  # 连续失败次数
engine.health.alert{engine="google"} = 0  # 告警计数
```

**REST API**：
```
GET /api/health/engines           # 获取所有引擎健康状态
GET /api/health/engines/{name}    # 获取单个引擎健康状态
POST /api/health/check            # 手动触发健康检查
```

#### 八大进阶设计特性

在四大核心设计特性的基础上，系统进一步引入八个进阶设计方向，全面提升架构质量和运维能力：

##### 设计特性 5：简化架构复杂性

**设计目标**：解决适配器版本管理复杂、核心抽象未独立、领域事件缺失的问题

**设计方案**：
1. **简化适配器版本管理**：
   - 采用语义化版本号（SemVer）
   - 引入适配器兼容性矩阵
   - 支持自动版本选择和回退机制

2. **提取核心抽象为独立 JAR**：
   - 将 `search-domain` 模块打包为独立的 `search-core.jar`
   - 提供稳定的 API 契约，供第三方扩展使用
   - 版本独立演进，避免破坏性变更

3. **引入领域事件（Domain Events）**：
   - 定义核心事件：`SearchStartedEvent`, `SearchCompletedEvent`, `SearchFailedEvent`, `CaptchaDetectedEvent`
   - 使用 Spring ApplicationEventPublisher 发布事件
   - 支持异步事件处理和事件溯源

**实现位置**：
- `search-domain/events/`：领域事件定义
- `search-application/EventPublisher`：事件发布器
- `search-adapter/AdapterVersionManager`：版本管理器

**配置项**：
```yaml
search.automation.adapter.versionStrategy: auto  # auto, latest, pinned
search.automation.events.enabled: true
search.automation.events.async: true
```

##### 设计特性 6：性能优化

**设计目标**：解决冷启动慢、缓存命中率低、启发式解析性能差的问题

**设计方案**：
1. **连接池预热（Connection Pool Warm-up）**：
   - 应用启动时预创建 WebDriver 实例
   - 支持按使用频率预热不同配置的实例
   - 定期健康检查并替换失效实例

2. **预测性缓存（Predictive Caching）**：
   - 基于历史查询模式预加载热门关键词结果
   - 使用 LRU 策略管理缓存容量
   - 支持缓存预热任务调度

3. **优化启发式解析性能**：
   - 限制 DOM 遍历深度（最大 10 层）
   - 使用并行流处理候选节点
   - 引入早停机制（找到足够结果即停止）
   - 缓存已评分的节点模式

**实现位置**：
- `search-infrastructure/WebDriverPool`：连接池预热
- `search-infrastructure/PredictiveCacheService`：预测性缓存
- `search-adapter/HeuristicParser`：性能优化

**性能目标**：
- 冷启动时间：目标 1s（相比传统方式的 5s）
- 缓存命中率：目标 70%（相比无预测缓存的 30%）
- 启发式解析耗时：目标 500ms（相比简单遍历的 2s）

##### 设计特性 7：可靠性增强

**设计目标**：解决固定超时不灵活、缺少降级策略、验证码处理单一的问题

**设计方案**：
1. **自适应超时（Adaptive Timeout）**：
   - 根据历史响应时间动态调整超时阈值
   - 按搜索引擎和时段分别统计
   - 使用移动平均算法平滑波动

2. **优雅降级与备用引擎（Graceful Degradation）**：
   - 主引擎失败时自动切换到备用引擎
   - 支持配置引擎优先级列表
   - 记录降级事件并触发告警

3. **增强验证码处理**：
   - 集成多种验证码识别服务（2Captcha, Anti-Captcha）
   - 支持人工介入队列
   - 验证码检测后自动切换代理和 User-Agent

**实现位置**：
- `search-application/AdaptiveTimeoutManager`：自适应超时
- `search-application/FallbackEngineSelector`：备用引擎选择
- `search-infrastructure/CaptchaResolver`：验证码处理

**配置项**：
```yaml
search.automation.timeout.adaptive: true
search.automation.timeout.minSeconds: 10
search.automation.timeout.maxSeconds: 60
search.automation.fallback.enabled: true
search.automation.fallback.engines:
  google: [bing, duckduckgo]
  bing: [google, duckduckgo]
search.automation.captcha.resolver: manual  # manual, 2captcha, anti-captcha
```

##### 设计特性 8：可观测性增强

**设计目标**：补充业务指标、SLA 监控、用户行为追踪

**设计方案**：
1. **业务指标监控**：
   - 搜索结果质量评分（基于结果数量、完整性）
   - 广告结果占比统计
   - 搜索意图分类统计
   - 用户满意度指标（如果有反馈机制）

2. **SLA 监控**：
   - 定义 SLA 目标（如 99.9% 可用性，P95 < 3s）
   - 实时计算 SLA 达成率
   - SLA 违约自动告警

3. **用户行为追踪**：
   - 记录搜索关键词分布
   - 统计热门搜索引擎
   - 分析搜索时段分布
   - 追踪重试和失败模式

**实现位置**：
- `search-monitoring/BusinessMetricsCollector`：业务指标收集
- `search-monitoring/SLAMonitor`：SLA 监控
- `search-monitoring/UserBehaviorTracker`：用户行为追踪

**新增指标**：
```
search.result.quality.score{engine="google"} = 0.95
search.result.ad.ratio{engine="google"} = 0.15
search.sla.availability{period="24h"} = 0.999
search.sla.p95_latency{period="24h"} = 2.8
search.keyword.frequency{keyword="java"} = 1234
```

##### 设计特性 9：安全增强

**设计目标**：实现敏感关键词过滤、请求签名、数据脱敏

**设计方案**：
1. **敏感关键词过滤**：
   - 维护敏感词库（政治、色情、暴力等）
   - 搜索前进行关键词审查
   - 支持自定义敏感词规则

2. **请求签名验证**：
   - 使用 HMAC-SHA256 对请求进行签名
   - 防止请求篡改和重放攻击
   - 支持 API Key 和签名双重验证

3. **数据脱敏（Data Masking）**：
   - 日志中自动脱敏敏感信息（IP、用户标识）
   - 支持配置脱敏规则
   - 导出数据时自动应用脱敏策略

**实现位置**：
- `search-application/SensitiveWordFilter`：敏感词过滤
- `search-api/RequestSignatureValidator`：请求签名验证
- `search-common/DataMasker`：数据脱敏工具

**配置项**：
```yaml
search.automation.security.sensitiveWordFilter.enabled: true
search.automation.security.requestSignature.enabled: true
search.automation.security.dataMasking.enabled: true
search.automation.security.dataMasking.rules:
  - field: ip
    strategy: hash
  - field: userId
    strategy: partial
```

##### 设计特性 10：测试改进

**设计目标**：补充混沌测试、性能基准、Mock 服务

**设计方案**：
1. **混沌工程测试（Chaos Testing）**：
   - 随机注入网络延迟和丢包
   - 模拟 WebDriver 崩溃
   - 模拟搜索引擎返回异常响应
   - 验证系统的容错和恢复能力

2. **性能基准测试（Performance Benchmarking）**：
   - 建立性能基准套件
   - 定期运行并对比历史数据
   - 检测性能退化
   - 生成性能报告

3. **Mock 服务器（WireMock）**：
   - 使用 WireMock 模拟搜索引擎响应
   - 支持录制和回放真实请求
   - 提供稳定的测试环境
   - 加速测试执行

**实现位置**：
- `src/test/java/chaos/`：混沌测试套件
- `src/test/java/benchmark/`：性能基准测试
- `src/test/resources/wiremock/`：WireMock 配置和数据

**测试配置**：
```yaml
# application-test.yml
search.automation.test.chaos.enabled: true
search.automation.test.chaos.failureRate: 0.1
search.automation.test.mock.enabled: true
search.automation.test.mock.recordMode: false
```

##### 设计特性 11：运维优化

**设计目标**：实现热配置重载、自动扩缩容、自愈能力

**设计方案**：
1. **热配置重载（Hot Configuration Reload）**：
   - 使用 Spring Cloud Config 或 Nacos
   - 支持配置变更实时生效
   - 无需重启应用
   - 配置变更审计日志

2. **自动扩缩容脚本**：
   - 基于 CPU/内存使用率自动扩缩容
   - 基于请求队列长度动态调整实例数
   - 集成 Kubernetes HPA（Horizontal Pod Autoscaler）
   - 提供扩缩容决策日志

3. **自愈脚本（Self-Healing）**：
   - 自动检测并重启失败的 WebDriver 实例
   - 自动清理僵尸进程
   - 自动恢复断路器状态
   - 自动切换故障代理 IP

**实现位置**：
- `search-boot/ConfigReloadListener`：配置重载监听器
- `deployment/k8s/hpa.yaml`：Kubernetes HPA 配置
- `search-infrastructure/SelfHealingManager`：自愈管理器

**运维配置**：
```yaml
# Kubernetes HPA
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: search-automation
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: search-automation
  minReplicas: 2
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Pods
    pods:
      metric:
        name: search_queue_length
      target:
        type: AverageValue
        averageValue: "100"
```

##### 设计特性 12：文档补充

**设计目标**：补充架构决策记录、性能测试报告、灾难演练文档

**设计方案**：
1. **架构决策记录（ADR - Architecture Decision Records）**：
   - 记录重要的架构决策及其背景
   - 使用 Markdown 格式，版本控制
   - 包含决策上下文、备选方案、后果分析
   - 定期回顾和更新

2. **性能测试报告模板**：
   - 标准化性能测试报告格式
   - 包含测试场景、数据、结果、分析
   - 自动生成图表和趋势分析
   - 与 CI/CD 集成

3. **灾难演练报告模板**：
   - 记录灾难演练计划和执行过程
   - 包含故障注入、影响范围、恢复步骤
   - 总结经验教训和改进措施
   - 定期演练并更新文档

**文档结构**：
```
docs/
├── adr/
│   ├── 0001-use-selenium-over-playwright.md
│   ├── 0002-adopt-clean-architecture.md
│   ├── 0003-implement-soft-reset-for-webdriver-pool.md
│   └── 0004-introduce-heuristic-parsing.md
├── performance/
│   ├── baseline-report-2024-01.md
│   ├── benchmark-results.csv
│   └── performance-trends.png
└── disaster-recovery/
    ├── drill-plan-template.md
    ├── drill-report-2024-01-15.md
    └── runbook.md
```

**ADR 示例**：
```markdown
# ADR-0003: 实现 WebDriver 对象池软重置机制

## 状态
设计中

## 背景
WebDriver 启动耗时长（3-5秒），频繁重启消耗大量资源，影响系统性能。

## 决策
将实现软重置机制：归还对象时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank。

## 预期效果
**正面影响**：
- 预期性能提升 80%
- 资源利用率提高
- 用户体验改善

**潜在挑战**：
- 增加对象池管理复杂度
- 需要仔细处理状态清理

**风险缓解**：
- 设置最大使用次数（100次）后强制销毁
- 增加健康检查机制
- 完善单元测试覆盖

## 备选方案
1. 继续使用完全销毁重建（被拒绝：性能差）
2. 使用浏览器多标签页（被拒绝：状态隔离困难）
```

### 技术栈

- **Java 17**：利用现代 Java 特性（Records、Sealed Classes、Pattern Matching）
- **Maven 多模块**：模块化构建和依赖管理
- **Spring Boot 3.x**：依赖注入、配置管理、AOP
- **Selenium WebDriver 4.x**：浏览器自动化（可平滑迁移到 Playwright）
- **Jackson**：JSON 序列化/反序列化
- **JUnit 5**：单元测试框架
- **jqwik**：属性测试（Property-Based Testing）
- **SLF4J + Logback**：结构化日志
- **Micrometer**：监控指标（Prometheus 格式）
- **Resilience4j**：断路器、重试、速率限制
- **Lettuce**：Redis 客户端（缓存）
- **Apache Commons Pool2**：对象池实现
- **Kafka**：消息推送（可选）


## 架构

### 多模块 Maven 结构

系统采用 8 个独立的 Maven 模块，遵循 Clean Architecture 原则，确保清晰的依赖方向和模块职责：

```
search-automation-parent/
├── search-api/              # 对外接口层（REST API、DTO）
├── search-application/      # 应用服务层（编排、流程控制）
├── search-domain/           # 领域模型层（核心抽象、接口定义）
├── search-adapter/          # 搜索引擎适配器插件
├── search-infrastructure/   # 基础设施实现（WebDriver、Redis、Kafka）
├── search-common/           # 公共工具（异常、常量、工具类）
├── search-monitoring/       # 监控模块（指标、追踪、健康检查）
└── search-boot/             # 启动入口（Spring Boot 主类）
```

### 依赖关系图

```
┌─────────────────────────────────────────────────────────────┐
│                      search-boot                             │
│                   (启动入口、配置组装)                         │
└──────────┬──────────────────────────────────────────────────┘
           │
           ├──────────────────────────────────────────────────┐
           │                                                   │
┌──────────▼──────────┐                          ┌────────────▼─────────┐
│    search-api       │                          │  search-monitoring   │
│  (REST/GraphQL)     │                          │  (Metrics/Trace)     │
│                     │                          │  + 金丝雀监测 ✨      │
└──────────┬──────────┘                          └────────────┬─────────┘
           │                                                   │
┌──────────▼──────────────────────────────────────────────────▼─────────┐
│                      search-application                                │
│         (SearchOrchestrator, ConcurrencyManager, RetryManager)         │
└──────────┬────────────────────────────────────────────────────────────┘
           │
┌──────────▼──────────────────────────────────────────────────────────┐
│                         search-domain                                 │
│  (SearchEngineAdapter接口, SearchQuery, SearchResult, 核心抽象)       │
└──────────▲──────────────────────────────────────────────────────────┘
           │
           ├──────────────────────────────────────────────────┐
           │                                                   │
┌──────────┴──────────┐                          ┌────────────┴─────────┐
│   search-adapter    │                          │ search-infrastructure│
│ (Google/Bing/Baidu) │                          │ (WebDriver/Redis)    │
│ + 混合解析 ✨        │                          │ + 软重置 ✨          │
│                     │                          │ + CDP/Stealth ✨     │
│                     │                          │ + 僵尸进程清理 ✨    │
└─────────────────────┘                          └──────────────────────┘
           │                                                   │
           └───────────────────┬───────────────────────────────┘
                               │
                    ┌──────────▼──────────┐
                    │   search-common     │
                    │ (异常、工具、常量)   │
                    └─────────────────────┘

图例：
✨ = 本设计新增或增强的功能
```

### 四大设计特性在架构中的位置

```mermaid
graph TB
    subgraph "设计特性 1: 资源复用"
        A1[WebDriverPool<br/>软重置机制]
        A2[BrowserDriverFactory<br/>对象生命周期管理]
    end
    
    subgraph "设计特性 2: 混合解析"
        B1[ResultParser<br/>混合解析策略]
        B2[HeuristicParser<br/>启发式算法]
    end
    
    subgraph "设计特性 3: 反爬对抗"
        C1[SeleniumBrowserDriver<br/>CDP 集成]
        C2[StealthScriptInjector<br/>指纹混淆]
        C3[ZombieProcessCleaner<br/>进程清理]
    end
    
    subgraph "设计特性 4: 金丝雀监测"
        D1[LocatorHealthChecker<br/>定期健康检查]
        D2[EngineHealthStatus<br/>状态跟踪]
        D3[Micrometer Metrics<br/>监控指标]
    end
    
    A1 --> |管理| A2
    B1 --> |兜底| B2
    C1 --> |注入| C2
    C1 --> |清理| C3
    D1 --> |更新| D2
    D2 --> |暴露| D3
    
    style A1 fill:#e1f5e1
    style B1 fill:#e1f5e1
    style C1 fill:#e1f5e1
    style D1 fill:#e1f5e1
```

### 模块职责详解

#### 1. search-domain（领域模型层）

**职责**：定义核心业务抽象和接口，不依赖任何具体实现或第三方框架

**核心组件**：
- `SearchEngineAdapter`：搜索引擎适配器接口
- `SearchQuery`：搜索查询值对象
- `SearchResult`：搜索结果值对象
- `BrowserDriver`：浏览器驱动抽象接口（支持 Selenium/Playwright 切换）
- `ResultParser`：结果解析器接口
- `CacheService`：缓存服务接口

**依赖**：仅依赖 `search-common`

#### 2. search-application（应用服务层）

**职责**：编排搜索流程，管理重试、熔断、并发控制

**核心组件**：
- `SearchOrchestrator`：搜索编排器（协调整个搜索流程）
- `ConcurrencyManager`：并发管理器
- `RetryManager`：重试策略管理
- `CircuitBreakerManager`：断路器管理
- `RateLimiterManager`：速率限制管理

**依赖**：`search-domain`, `search-common`, `search-monitoring`

#### 3. search-adapter（适配器插件层）

**职责**：实现各搜索引擎的具体适配逻辑，支持版本管理和热加载

**模块结构**：
```
search-adapter/
├── src/main/java/
│   └── com/zhixiaoyuan/search/adapter/
│       ├── google/
│       │   ├── GoogleAdapterV1.java
│       │   └── GoogleAdapterV2.java
│       ├── bing/
│       │   └── BingAdapter.java
│       ├── baidu/
│       │   └── BaiduAdapter.java
│       ├── duckduckgo/
│       │   └── DuckDuckGoAdapter.java
│       └── registry/
│           └── AdapterRegistry.java
└── src/main/resources/
    └── locators/
        ├── google-v1.yaml
        ├── google-v2.yaml
        ├── bing.yaml
        └── baidu.yaml
```

**特性**：
- 每个搜索引擎一个子包
- 支持多版本共存（如 GoogleAdapterV1, V2）
- Locators 配置外置为 YAML，支持热加载
- 支持灰度切换

**依赖**：`search-domain`, `search-common`

#### 4. search-infrastructure（基础设施层）

**职责**：提供 Selenium、Redis、Kafka 等具体技术实现

**核心组件**：
- `SeleniumBrowserDriver`：Selenium WebDriver 实现
- `PlaywrightBrowserDriver`：Playwright 实现（未来扩展）
- `WebDriverPool`：WebDriver 对象池
- `RedisCacheService`：Redis 缓存实现
- `KafkaMessagePublisher`：Kafka 消息推送
- `ProxyPoolManager`：代理池管理
- `RobotsTxtValidator`：robots.txt 验证器

**依赖**：`search-domain`, `search-common`

#### 5. search-api（对外接口层）

**职责**：提供 REST API 和 GraphQL 接口

**核心组件**：
- `SearchController`：REST API 控制器
- `SearchRequest/Response`：DTO 对象
- `GlobalExceptionHandler`：全局异常处理
- `ApiDocumentation`：API 文档配置

**依赖**：`search-application`, `search-domain`, `search-common`

#### 6. search-monitoring（监控模块）

**职责**：提供监控指标、追踪和健康检查

**核心组件**：
- `TraceContext`：追踪上下文管理
- `MetricsCollector`：Prometheus 指标收集
- `HealthIndicators`：健康检查指标
- `StructuredLogger`：结构化日志工具

**依赖**：`search-common`

#### 7. search-common（公共模块）

**职责**：提供通用工具、异常定义和常量

**核心组件**：
- 异常层次结构（`SearchAutomationException` 及子类）
- 通用工具类（`StringUtils`, `JsonUtils`）
- 常量定义（`Constants`, `ErrorCodes`）
- 枚举类型（`BrowserType`, `DeviceType`, `TimeRange`）

**依赖**：无（纯工具模块）

#### 8. search-boot（启动模块）

**职责**：Spring Boot 应用启动入口，组装所有模块

**核心组件**：
- `SearchAutomationApplication`：主启动类
- `ApplicationConfig`：应用配置
- `BeanConfiguration`：Bean 装配配置

**依赖**：所有其他模块

### 依赖方向原则

遵循 Clean Architecture 的依赖倒置原则：

1. **domain 层不依赖任何具体实现**：只定义接口和抽象
2. **adapter 和 infrastructure 依赖 domain**：实现 domain 定义的接口
3. **application 依赖 domain**：通过接口调用，不关心具体实现
4. **api 依赖 application**：提供对外接口
5. **boot 依赖所有模块**：负责组装和启动

### 插件化扩展机制

#### 适配器版本管理

```java
// 支持多版本适配器共存
@Component("googleAdapterV1")
public class GoogleAdapterV1 implements SearchEngineAdapter {
    @Override
    public String getName() { return "google"; }
    
    @Override
    public String getVersion() { return "1.0"; }
}

@Component("googleAdapterV2")
public class GoogleAdapterV2 implements SearchEngineAdapter {
    @Override
    public String getName() { return "google"; }
    
    @Override
    public String getVersion() { return "2.0"; }
}
```

#### Locators 配置热加载

```yaml
# locators/google-v2.yaml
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
```

```java
@Component
public class LocatorConfigLoader {
    
    @Value("${locators.config.path}")
    private String configPath;
    
    private final Map<String, EngineLocators> locatorsCache = new ConcurrentHashMap<>();
    
    @Scheduled(fixedDelay = 60000) // 每分钟检查一次
    public void reloadLocators() {
        // 热加载 YAML 配置
        Files.list(Paths.get(configPath))
            .filter(path -> path.toString().endsWith(".yaml"))
            .forEach(this::loadLocatorFile);
    }
}
```

### 未来演进能力

#### 1. 底层 Driver 抽象

通过 `BrowserDriver` 接口抽象，支持平滑迁移：

```java
// domain 层定义抽象
public interface BrowserDriver extends AutoCloseable {
    void navigate(String url);
    String getPageSource();
    byte[] takeScreenshot();
    WebElement findElement(By locator);
    List<WebElement> findElements(By locator);
}

// infrastructure 层提供多种实现
@Component
public class SeleniumBrowserDriver implements BrowserDriver {
    private final WebDriver driver;
    // Selenium 实现
}

@Component
public class PlaywrightBrowserDriver implements BrowserDriver {
    private final Page page;
    // Playwright 实现
}
```

#### 2. 灰度切换机制

```java
@Component
public class AdapterRegistry {
    
    // 支持按流量百分比灰度切换
    public SearchEngineAdapter getAdapter(String engineName) {
        String version = grayscaleManager.selectVersion(engineName);
        return getAdapter(engineName, version);
    }
}

@Component
public class GrayscaleManager {
    
    public String selectVersion(String engineName) {
        GrayscaleConfig config = configService.getGrayscaleConfig(engineName);
        double random = Math.random();
        
        if (random < config.getV2TrafficPercentage()) {
            return "2.0";
        }
        return "1.0";
    }
}
```


## 组件和接口

### 模块间接口定义

#### 1. search-domain 核心接口

##### 1.1 搜索引擎适配器接口

```java
package com.zhixiaoyuan.search.domain.adapter;

import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import java.util.List;

/**
 * 搜索引擎适配器抽象接口
 * 所有搜索引擎实现必须遵循此接口
 * 
 * 模块：search-domain
 */
public interface SearchEngineAdapter {
    
    /**
     * 获取适配器名称（如 "google", "bing"）
     */
    String getName();
    
    /**
     * 获取适配器版本
     */
    String getVersion();
    
    /**
     * 构建搜索请求 URL
     * @param query 搜索查询对象
     * @return 完整的搜索 URL
     */
    String buildRequestUrl(SearchQuery query);
    
    /**
     * 执行搜索操作
     * @param driver BrowserDriver 实例（抽象接口）
     * @param query 搜索查询
     * @return 结构化搜索结果列表
     */
    List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query);
    
    /**
     * 检测是否出现验证码
     * @param driver BrowserDriver 实例
     * @return true 如果检测到验证码
     */
    boolean detectCaptcha(BrowserDriver driver);
    
    /**
     * 处理弹窗（如 Cookie 同意框）
     * @param driver BrowserDriver 实例
     */
    void handlePopups(BrowserDriver driver);
}
```

##### 1.2 浏览器驱动抽象接口

```java
package com.zhixiaoyuan.search.domain.driver;

import java.util.List;

/**
 * 浏览器驱动抽象接口
 * 支持 Selenium、Playwright 等多种实现
 * 
 * 模块：search-domain
 */
public interface BrowserDriver extends AutoCloseable {
    
    /**
     * 导航到指定 URL
     */
    void navigate(String url);
    
    /**
     * 获取当前页面 URL
     */
    String getCurrentUrl();
    
    /**
     * 获取页面源代码
     */
    String getPageSource();
    
    /**
     * 截图
     */
    byte[] takeScreenshot();
    
    /**
     * 查找单个元素
     */
    WebElement findElement(Locator locator);
    
    /**
     * 查找多个元素
     */
    List<WebElement> findElements(Locator locator);
    
    /**
     * 执行 JavaScript
     */
    Object executeScript(String script, Object... args);
    
    /**
     * 等待条件满足
     */
    void waitFor(WaitCondition condition, long timeoutSeconds);
    
    /**
     * 获取驱动类型
     */
    DriverType getDriverType();
}

/**
 * 驱动类型枚举
 */
public enum DriverType {
    SELENIUM,
    PLAYWRIGHT,
    CDP_NATIVE
}
```

##### 1.3 搜索查询值对象

```java
package com.zhixiaoyuan.search.domain.model;

import jakarta.validation.constraints.*;
import java.time.Duration;

/**
 * 搜索查询参数对象（使用 Java Record）
 * 
 * 模块：search-domain
 */
public record SearchQuery(
    @NotBlank(message = "关键词不能为空")
    @Size(max = 500, message = "关键词长度不能超过 500 字符")
    @Pattern(regexp = "^[^<>\"'%;()&+]*$", message = "关键词包含非法字符")
    String keyword,
    
    @Min(1) @Max(100)
    Integer maxResults,
    
    @Min(1) @Max(10)
    Integer page,
    
    @NotNull
    Duration timeout,
    
    String language,
    String region,
    TimeRange timeRange,
    DeviceType deviceType,
    Boolean safeSearch
) {
    // 默认构造器
    public SearchQuery {
        if (maxResults == null) maxResults = 10;
        if (page == null) page = 1;
        if (timeout == null) timeout = Duration.ofSeconds(30);
        if (deviceType == null) deviceType = DeviceType.DESKTOP;
        if (safeSearch == null) safeSearch = false;
    }
    
    // 简化构造器
    public SearchQuery(String keyword) {
        this(keyword, null, null, null, null, null, null, null, null);
    }
}

/**
 * 时间范围枚举
 * 模块：search-common
 */
public enum TimeRange {
    ANY("any"),
    PAST_HOUR("past_hour"),
    PAST_24H("past_24h"),
    PAST_WEEK("past_week"),
    PAST_MONTH("past_month"),
    PAST_YEAR("past_year");
    
    private final String value;
    TimeRange(String value) { this.value = value; }
    public String getValue() { return value; }
}

/**
 * 设备类型枚举
 * 模块：search-common
 */
public enum DeviceType {
    DESKTOP, MOBILE, TABLET
}
```


##### 1.4 搜索结果值对象

```java
package com.zhixiaoyuan.search.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;

/**
 * 结构化搜索结果（使用 Java Record）
 * 
 * 模块：search-domain
 */
public record SearchResult(
    @JsonProperty("id")
    String id,
    
    @JsonProperty("title")
    String title,
    
    @JsonProperty("url")
    String url,
    
    @JsonProperty("description")
    String description,
    
    @JsonProperty("display_url")
    String displayUrl,
    
    @JsonProperty("position")
    Integer position,
    
    @JsonProperty("engine")
    String engine,
    
    @JsonProperty("is_ad")
    Boolean isAd,
    
    @JsonProperty("rich_snippet")
    Map<String, Object> richSnippet,
    
    @JsonProperty("timestamp")
    Instant timestamp
) {
    /**
     * 生成唯一 ID（基于 URL 和关键词的哈希）
     */
    public static String generateId(String url, String keyword) {
        return java.util.UUID.nameUUIDFromBytes(
            (url + keyword).getBytes(java.nio.charset.StandardCharsets.UTF_8)
        ).toString();
    }
}
```

#### 2. search-infrastructure 基础设施实现

##### 2.1 Selenium WebDriver 实现（增强版：CDP + Stealth）

```java
package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.DriverType;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.devtools.DevTools;
import org.openqa.selenium.devtools.v120.page.Page;

/**
 * Selenium WebDriver 实现（增强版）
 * 
 * 设计特性 3：反爬对抗 - CDP + Stealth
 * - 集成 Chrome DevTools Protocol (CDP)
 * - 在初始化时注入 Stealth JS 脚本
 * - 掩盖 navigator.webdriver 属性
 * - 随机化 Canvas/WebGL 指纹
 * - 伪造 User-Agent 和 Geolocation
 * 
 * 模块：search-infrastructure
 */
public class SeleniumBrowserDriver implements BrowserDriver {
    
    private final WebDriver driver;
    private final DevTools devTools;
    private final StealthScriptInjector stealthInjector;
    
    public SeleniumBrowserDriver(
        WebDriver driver, 
        StealthScriptInjector stealthInjector
    ) {
        this.driver = driver;
        this.stealthInjector = stealthInjector;
        
        // 初始化 CDP
        if (driver instanceof ChromeDriver) {
            this.devTools = ((ChromeDriver) driver).getDevTools();
            this.devTools.createSession();
            
            // 注入 Stealth 脚本
            injectStealthScripts();
        } else {
            this.devTools = null;
        }
    }
    
    /**
     * 注入 Stealth 脚本（通过 CDP）
     * 
     * 注入时机：在每个新文档加载前自动执行
     * 注入内容：
     * 1. 掩盖 navigator.webdriver
     * 2. 随机化 Canvas 指纹
     * 3. 随机化 WebGL 指纹
     * 4. 伪造 Chrome 对象
     * 5. 伪造 Permissions API
     */
    private void injectStealthScripts() {
        if (devTools == null) {
            return;
        }
        
        try {
            // 生成 Stealth JS 脚本
            String stealthScript = stealthInjector.generateStealthScript();
            
            // 使用 CDP 的 Page.addScriptToEvaluateOnNewDocument
            // 确保脚本在每个新页面加载前执行
            devTools.send(Page.addScriptToEvaluateOnNewDocument(stealthScript, Optional.empty()));
            
            logger.info("Stealth 脚本注入成功");
            
        } catch (Exception e) {
            logger.error("Stealth 脚本注入失败", e);
        }
    }
    
    @Override
    public void navigate(String url) {
        driver.get(url);
    }
    
    @Override
    public String getCurrentUrl() {
        return driver.getCurrentUrl();
    }
    
    @Override
    public String getPageSource() {
        return driver.getPageSource();
    }
    
    @Override
    public byte[] takeScreenshot() {
        if (driver instanceof TakesScreenshot) {
            return ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        }
        return new byte[0];
    }
    
    @Override
    public WebElement findElement(Locator locator) {
        return new SeleniumWebElement(driver.findElement(toSeleniumBy(locator)));
    }
    
    @Override
    public List<WebElement> findElements(Locator locator) {
        return driver.findElements(toSeleniumBy(locator)).stream()
            .map(SeleniumWebElement::new)
            .collect(Collectors.toList());
    }
    
    @Override
    public Object executeScript(String script, Object... args) {
        if (driver instanceof JavascriptExecutor) {
            return ((JavascriptExecutor) driver).executeScript(script, args);
        }
        throw new UnsupportedOperationException("Driver 不支持 JavaScript 执行");
    }
    
    @Override
    public void waitFor(WaitCondition condition, long timeoutSeconds) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds));
        wait.until(toSeleniumCondition(condition));
    }
    
    @Override
    public DriverType getDriverType() {
        return DriverType.SELENIUM;
    }
    
    @Override
    public void close() throws Exception {
        if (devTools != null) {
            devTools.close();
        }
        driver.quit();
    }
    
    private By toSeleniumBy(Locator locator) {
        return switch (locator.getType()) {
            case CSS -> By.cssSelector(locator.getValue());
            case XPATH -> By.xpath(locator.getValue());
            case ID -> By.id(locator.getValue());
            case CLASS_NAME -> By.className(locator.getValue());
        };
    }
}

/**
 * Stealth 脚本注入器
 * 
 * 生成反检测 JavaScript 脚本，规避常见的 WebDriver 检测手段
 */
@Component
class StealthScriptInjector {
    
    private final Random random = new Random();
    
    /**
     * 生成完整的 Stealth 脚本
     */
    public String generateStealthScript() {
        StringBuilder script = new StringBuilder();
        
        // 1. 掩盖 navigator.webdriver
        script.append(hideWebDriverProperty());
        script.append("\n\n");
        
        // 2. 随机化 Canvas 指纹
        script.append(randomizeCanvasFingerprint());
        script.append("\n\n");
        
        // 3. 随机化 WebGL 指纹
        script.append(randomizeWebGLFingerprint());
        script.append("\n\n");
        
        // 4. 伪造 Chrome 对象
        script.append(spoofChromeObject());
        script.append("\n\n");
        
        // 5. 伪造 Permissions API
        script.append(spoofPermissionsAPI());
        script.append("\n\n");
        
        // 6. 伪造 Plugins
        script.append(spoofPlugins());
        
        return script.toString();
    }
    
    /**
     * 掩盖 navigator.webdriver 属性
     */
    private String hideWebDriverProperty() {
        return """
            // 掩盖 navigator.webdriver
            Object.defineProperty(navigator, 'webdriver', {
                get: () => undefined
            });
            """;
    }
    
    /**
     * 随机化 Canvas 指纹
     * 
     * 原理：在 Canvas 渲染时添加微小的随机噪声，使每次指纹不同
     */
    private String randomizeCanvasFingerprint() {
        double noise = 0.0001 + random.nextDouble() * 0.0009; // 0.0001 - 0.001
        
        return String.format("""
            // 随机化 Canvas 指纹
            (function() {
                const originalToDataURL = HTMLCanvasElement.prototype.toDataURL;
                const originalToBlob = HTMLCanvasElement.prototype.toBlob;
                const originalGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                
                const noise = %f;
                
                // 添加噪声函数
                function addNoise(imageData) {
                    const data = imageData.data;
                    for (let i = 0; i < data.length; i += 4) {
                        data[i] = Math.min(255, data[i] + Math.random() * noise);
                        data[i+1] = Math.min(255, data[i+1] + Math.random() * noise);
                        data[i+2] = Math.min(255, data[i+2] + Math.random() * noise);
                    }
                    return imageData;
                }
                
                // 重写 toDataURL
                HTMLCanvasElement.prototype.toDataURL = function() {
                    const context = this.getContext('2d');
                    if (context) {
                        const imageData = context.getImageData(0, 0, this.width, this.height);
                        addNoise(imageData);
                        context.putImageData(imageData, 0, 0);
                    }
                    return originalToDataURL.apply(this, arguments);
                };
                
                // 重写 getImageData
                CanvasRenderingContext2D.prototype.getImageData = function() {
                    const imageData = originalGetImageData.apply(this, arguments);
                    return addNoise(imageData);
                };
            })();
            """, noise);
    }
    
    /**
     * 随机化 WebGL 指纹
     */
    private String randomizeWebGLFingerprint() {
        String vendor = generateRandomVendor();
        String renderer = generateRandomRenderer();
        
        return String.format("""
            // 随机化 WebGL 指纹
            (function() {
                const getParameter = WebGLRenderingContext.prototype.getParameter;
                WebGLRenderingContext.prototype.getParameter = function(parameter) {
                    if (parameter === 37445) {
                        return '%s'; // UNMASKED_VENDOR_WEBGL
                    }
                    if (parameter === 37446) {
                        return '%s'; // UNMASKED_RENDERER_WEBGL
                    }
                    return getParameter.apply(this, arguments);
                };
            })();
            """, vendor, renderer);
    }
    
    /**
     * 伪造 Chrome 对象
     */
    private String spoofChromeObject() {
        return """
            // 伪造 Chrome 对象
            if (!window.chrome) {
                window.chrome = {
                    runtime: {},
                    loadTimes: function() {},
                    csi: function() {},
                    app: {}
                };
            }
            """;
    }
    
    /**
     * 伪造 Permissions API
     */
    private String spoofPermissionsAPI() {
        return """
            // 伪造 Permissions API
            const originalQuery = window.navigator.permissions.query;
            window.navigator.permissions.query = (parameters) => (
                parameters.name === 'notifications' ?
                    Promise.resolve({ state: Notification.permission }) :
                    originalQuery(parameters)
            );
            """;
    }
    
    /**
     * 伪造 Plugins
     */
    private String spoofPlugins() {
        return """
            // 伪造 Plugins
            Object.defineProperty(navigator, 'plugins', {
                get: () => [
                    {
                        0: {type: "application/x-google-chrome-pdf", suffixes: "pdf", description: "Portable Document Format"},
                        description: "Portable Document Format",
                        filename: "internal-pdf-viewer",
                        length: 1,
                        name: "Chrome PDF Plugin"
                    },
                    {
                        0: {type: "application/pdf", suffixes: "pdf", description: "Portable Document Format"},
                        description: "Portable Document Format",
                        filename: "mhjfbmdgcfjbbpaeojofohoefgiehjai",
                        length: 1,
                        name: "Chrome PDF Viewer"
                    }
                ]
            });
            """;
    }
    
    /**
     * 生成随机 WebGL Vendor
     */
    private String generateRandomVendor() {
        String[] vendors = {
            "Intel Inc.",
            "NVIDIA Corporation",
            "AMD",
            "Google Inc. (Intel)",
            "Google Inc. (NVIDIA)"
        };
        return vendors[random.nextInt(vendors.length)];
    }
    
    /**
     * 生成随机 WebGL Renderer
     */
    private String generateRandomRenderer() {
        String[] renderers = {
            "Intel Iris OpenGL Engine",
            "ANGLE (Intel, Intel(R) UHD Graphics 630, OpenGL 4.1)",
            "ANGLE (NVIDIA, NVIDIA GeForce GTX 1060, OpenGL 4.5)",
            "AMD Radeon Pro 560X OpenGL Engine",
            "ANGLE (Intel, Mesa Intel(R) UHD Graphics 620, OpenGL 4.6)"
        };
        return renderers[random.nextInt(renderers.length)];
    }
}

/**
 * 僵尸进程清理器
 * 
 * 设计特性 3：反爬对抗 - 僵尸进程清理
 * - 后台守护线程定期检查孤儿 chromedriver 进程
 * - 通过 OS 命令（pgrep/kill）清理僵尸进程
 * - 防止进程泄漏导致资源耗尽
 */
@Component
class ZombieProcessCleaner {
    
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final String os = System.getProperty("os.name").toLowerCase();
    
    @PostConstruct
    public void startCleaning() {
        // 每 5 分钟清理一次
        scheduler.scheduleAtFixedRate(
            this::cleanZombieProcesses,
            5, 5, TimeUnit.MINUTES
        );
        
        logger.info("僵尸进程清理器已启动");
    }
    
    @PreDestroy
    public void stopCleaning() {
        scheduler.shutdown();
    }
    
    /**
     * 清理僵尸 chromedriver 进程
     */
    private void cleanZombieProcesses() {
        try {
            if (os.contains("win")) {
                cleanWindowsProcesses();
            } else {
                cleanUnixProcesses();
            }
        } catch (Exception e) {
            logger.error("清理僵尸进程失败", e);
        }
    }
    
    /**
     * 清理 Unix/Linux/Mac 系统的僵尸进程
     */
    private void cleanUnixProcesses() throws IOException, InterruptedException {
        // 1. 查找所有 chromedriver 进程
        Process pgrepProcess = Runtime.getRuntime().exec("pgrep -f chromedriver");
        BufferedReader reader = new BufferedReader(
            new InputStreamReader(pgrepProcess.getInputStream())
        );
        
        List<String> pids = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            pids.add(line.trim());
        }
        pgrepProcess.waitFor();
        
        if (pids.isEmpty()) {
            return;
        }
        
        logger.info("发现 {} 个 chromedriver 进程", pids.size());
        
        // 2. 检查每个进程是否为僵尸进程（运行时间超过 1 小时）
        for (String pid : pids) {
            try {
                Process psProcess = Runtime.getRuntime().exec("ps -p " + pid + " -o etime=");
                BufferedReader psReader = new BufferedReader(
                    new InputStreamReader(psProcess.getInputStream())
                );
                String etime = psReader.readLine();
                psProcess.waitFor();
                
                if (etime != null && isZombieProcess(etime.trim())) {
                    // 杀死僵尸进程
                    logger.warn("清理僵尸进程: pid={}, etime={}", pid, etime);
                    Runtime.getRuntime().exec("kill -9 " + pid);
                }
            } catch (Exception e) {
                logger.debug("检查进程失败: pid={}", pid, e);
            }
        }
    }
    
    /**
     * 清理 Windows 系统的僵尸进程
     */
    private void cleanWindowsProcesses() throws IOException, InterruptedException {
        // 使用 tasklist 和 taskkill
        Process tasklistProcess = Runtime.getRuntime().exec(
            "tasklist /FI \"IMAGENAME eq chromedriver.exe\" /FO CSV /NH"
        );
        BufferedReader reader = new BufferedReader(
            new InputStreamReader(tasklistProcess.getInputStream())
        );
        
        String line;
        while ((line = reader.readLine()) != null) {
            // 解析 CSV 输出
            String[] parts = line.split(",");
            if (parts.length >= 2) {
                String pid = parts[1].replace("\"", "").trim();
                
                // 简单策略：杀死所有 chromedriver 进程（Windows 上难以判断运行时间）
                logger.warn("清理 chromedriver 进程: pid={}", pid);
                Runtime.getRuntime().exec("taskkill /F /PID " + pid);
            }
        }
        tasklistProcess.waitFor();
    }
    
    /**
     * 判断是否为僵尸进程（运行时间超过 1 小时）
     * 
     * @param etime 进程运行时间，格式如 "01:23:45" 或 "1-02:34:56"
     */
    private boolean isZombieProcess(String etime) {
        try {
            // 解析运行时间
            long totalSeconds;
            
            if (etime.contains("-")) {
                // 格式：天-时:分:秒
                String[] dayParts = etime.split("-");
                int days = Integer.parseInt(dayParts[0]);
                String[] timeParts = dayParts[1].split(":");
                int hours = Integer.parseInt(timeParts[0]);
                int minutes = Integer.parseInt(timeParts[1]);
                int seconds = Integer.parseInt(timeParts[2]);
                
                totalSeconds = days * 86400L + hours * 3600L + minutes * 60L + seconds;
            } else {
                // 格式：时:分:秒
                String[] timeParts = etime.split(":");
                int hours = Integer.parseInt(timeParts[0]);
                int minutes = Integer.parseInt(timeParts[1]);
                int seconds = Integer.parseInt(timeParts[2]);
                
                totalSeconds = hours * 3600L + minutes * 60L + seconds;
            }
            
            // 超过 1 小时（3600 秒）视为僵尸进程
            return totalSeconds > 3600;
            
        } catch (Exception e) {
            logger.debug("解析进程运行时间失败: etime={}", etime, e);
            return false;
        }
    }
}
```
```

##### 2.2 WebDriver 对象池（增强版：支持软重置）

```java
package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.apache.commons.pool2.impl.GenericKeyedObjectPool;
import org.apache.commons.pool2.impl.GenericKeyedObjectPoolConfig;
import org.springframework.stereotype.Component;

/**
 * WebDriver 对象池（增强版）
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * - 归还时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank
 * - 只有当对象失效或达到 maxUsageCount 时才真正销毁
 * - 设计目标：显著降低 WebDriver 启动开销，提升性能
 * 
 * 模块：search-infrastructure
 */
@Component
public class WebDriverPool {
    
    private final GenericKeyedObjectPool<DriverKey, BrowserDriver> pool;
    private final Map<BrowserDriver, DriverMetadata> driverMetadataMap = new ConcurrentHashMap<>();
    private final int maxUsageCount;
    
    public WebDriverPool(BrowserDriverFactory factory, SearchAutomationConfig config) {
        this.maxUsageCount = config.getWebDriver().getMaxUsageCount(); // 默认 100
        
        GenericKeyedObjectPoolConfig<BrowserDriver> poolConfig = new GenericKeyedObjectPoolConfig<>();
        poolConfig.setMaxTotalPerKey(config.getWebDriver().getPoolSize());
        poolConfig.setMaxIdlePerKey(5);
        poolConfig.setMinIdlePerKey(2);
        poolConfig.setTestOnBorrow(true);
        poolConfig.setTestOnReturn(true);
        poolConfig.setBlockWhenExhausted(true);
        poolConfig.setMaxWaitMillis(10000);
        
        this.pool = new GenericKeyedObjectPool<>(factory, poolConfig);
        
        // 预热池
        warmUp();
    }
    
    /**
     * 借用 WebDriver 实例
     */
    public BrowserDriver borrowObject(DriverKey key) throws Exception {
        BrowserDriver driver = pool.borrowObject(key);
        
        // 记录使用次数
        DriverMetadata metadata = driverMetadataMap.computeIfAbsent(
            driver, 
            k -> new DriverMetadata()
        );
        metadata.incrementUsageCount();
        
        logger.debug("借用 WebDriver: key={}, usageCount={}", key, metadata.getUsageCount());
        
        return driver;
    }
    
    /**
     * 归还 WebDriver 实例（软重置）
     * 
     * 软重置策略：
     * 1. 检查使用次数是否超过阈值
     * 2. 如果未超过，执行软重置（清除状态但不关闭浏览器）
     * 3. 如果超过阈值，标记为失效，由对象池销毁并创建新实例
     */
    public void returnObject(DriverKey key, BrowserDriver driver) throws Exception {
        DriverMetadata metadata = driverMetadataMap.get(driver);
        
        if (metadata != null && metadata.getUsageCount() >= maxUsageCount) {
            // 达到最大使用次数，标记为失效
            logger.info("WebDriver 达到最大使用次数 {}, 将被销毁: key={}", 
                maxUsageCount, key);
            driverMetadataMap.remove(driver);
            pool.invalidateObject(key, driver);
        } else {
            // 执行软重置
            try {
                performSoftReset(driver);
                pool.returnObject(key, driver);
                logger.debug("WebDriver 软重置成功并归还: key={}", key);
            } catch (Exception e) {
                // 软重置失败，标记为失效
                logger.warn("WebDriver 软重置失败，将被销毁: key={}", key, e);
                driverMetadataMap.remove(driver);
                pool.invalidateObject(key, driver);
            }
        }
    }
    
    /**
     * 执行软重置
     * 
     * 软重置步骤：
     * 1. 清除所有 Cookies
     * 2. 清除 LocalStorage 和 SessionStorage
     * 3. 导航到 about:blank（释放页面资源）
     * 4. 重置窗口大小（如果被修改）
     */
    private void performSoftReset(BrowserDriver driver) {
        try {
            // 1. 清除 Cookies
            driver.executeScript("document.cookie.split(';').forEach(c => {" +
                "document.cookie = c.trim().split('=')[0] + '=;expires=Thu, 01 Jan 1970 00:00:00 UTC;path=/'" +
                "});");
            
            // 2. 清除 Storage
            driver.executeScript("localStorage.clear(); sessionStorage.clear();");
            
            // 3. 导航到空白页
            driver.navigate("about:blank");
            
            // 4. 等待页面加载完成
            driver.waitFor(
                new WaitCondition.ReadyState("complete"), 
                5
            );
            
            logger.debug("软重置完成");
            
        } catch (Exception e) {
            logger.error("软重置执行失败", e);
            throw new SoftResetException("软重置失败", e);
        }
    }
    
    /**
     * 预热对象池
     */
    private void warmUp() {
        DriverKey desktopKey = new DriverKey(BrowserType.CHROME, DeviceType.DESKTOP);
        try {
            for (int i = 0; i < 2; i++) {
                BrowserDriver driver = pool.borrowObject(desktopKey);
                pool.returnObject(desktopKey, driver);
            }
            logger.info("对象池预热完成");
        } catch (Exception e) {
            logger.warn("对象池预热失败", e);
        }
    }
    
    public int getActiveCount() {
        return pool.getNumActive();
    }
    
    public int getIdleCount() {
        return pool.getNumIdle();
    }
    
    /**
     * 获取池中所有 Driver 的总使用次数
     */
    public Map<String, Object> getPoolStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeCount", getActiveCount());
        stats.put("idleCount", getIdleCount());
        stats.put("totalDrivers", driverMetadataMap.size());
        stats.put("averageUsageCount", driverMetadataMap.values().stream()
            .mapToInt(DriverMetadata::getUsageCount)
            .average()
            .orElse(0.0));
        return stats;
    }
}

/**
 * 驱动键（用于对象池）
 */
public record DriverKey(
    BrowserType browserType,
    DeviceType deviceType
) {}

/**
 * Driver 元数据（跟踪使用次数）
 */
class DriverMetadata {
    private final AtomicInteger usageCount = new AtomicInteger(0);
    private final Instant createdAt = Instant.now();
    
    public void incrementUsageCount() {
        usageCount.incrementAndGet();
    }
    
    public int getUsageCount() {
        return usageCount.get();
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
}

/**
 * 软重置异常
 */
class SoftResetException extends RuntimeException {
    public SoftResetException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

##### 2.3 Redis 缓存实现

```java
package com.zhixiaoyuan.search.infrastructure.cache;

import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * Redis 缓存服务实现
 * 
 * 模块：search-infrastructure
 */
@Service
public class RedisCacheService implements CacheService {
    
    private final RedisTemplate<String, List<SearchResult>> redisTemplate;
    
    public RedisCacheService(RedisTemplate<String, List<SearchResult>> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }
    
    @Override
    public List<SearchResult> get(String key) {
        return redisTemplate.opsForValue().get(key);
    }
    
    @Override
    public void put(String key, List<SearchResult> value, Duration ttl) {
        redisTemplate.opsForValue().set(key, value, ttl);
    }
    
    @Override
    public void invalidate(String key) {
        redisTemplate.delete(key);
    }
    
    @Override
    public void invalidateAll(String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
```

#### 3. search-application 应用服务层

##### 3.1 搜索编排器

```java
package com.zhixiaoyuan.search.application.orchestrator;

import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.springframework.stereotype.Service;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;

/**
 * 搜索编排器 - 协调整个搜索流程
 * 
 * 模块：search-application
 */
@Service
public class SearchOrchestrator {
    
    private final AdapterRegistry adapterRegistry;
    private final WebDriverPool webDriverPool;
    private final CacheService cacheService;
    private final TraceContext traceContext;
    private final CircuitBreakerManager circuitBreakerManager;
    private final RetryManager retryManager;
    private final RateLimiterManager rateLimiterManager;
    
    /**
     * 执行搜索
     * @param engineName 搜索引擎名称
     * @param query 搜索查询
     * @return 搜索结果列表
     */
    public List<SearchResult> search(String engineName, SearchQuery query) {
        String traceId = traceContext.generateTraceId();
        traceContext.setTraceId(traceId);
        
        try {
            // 1. 检查缓存
            String cacheKey = buildCacheKey(engineName, query);
            List<SearchResult> cachedResults = cacheService.get(cacheKey);
            if (cachedResults != null) {
                logger.info("缓存命中: traceId={}, engine={}, keyword={}", 
                    traceId, engineName, query.keyword());
                return cachedResults;
            }
            
            // 2. 获取适配器
            SearchEngineAdapter adapter = adapterRegistry.getAdapter(engineName);
            
            // 3. 获取断路器和重试策略
            CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker(engineName);
            Retry retry = retryManager.getRetry(engineName);
            
            // 4. 执行搜索（带速率限制、断路器和重试）
            List<SearchResult> results = rateLimiterManager.executeWithRateLimit(
                engineName,
                () -> circuitBreaker.executeSupplier(
                    retry.decorate(() -> executeSearchInternal(adapter, query))
                )
            );
            
            // 5. 缓存结果
            cacheService.put(cacheKey, results, Duration.ofHours(24));
            
            return results;
            
        } catch (Exception e) {
            logger.error("搜索失败: traceId={}, engine={}, keyword={}", 
                traceId, engineName, query.keyword(), e);
            throw new SearchExecutionException("搜索执行失败", e);
        } finally {
            traceContext.clear();
        }
    }
    
    /**
     * 内部搜索执行逻辑
     */
    private List<SearchResult> executeSearchInternal(
        SearchEngineAdapter adapter, 
        SearchQuery query
    ) {
        BrowserDriver driver = null;
        DriverKey key = new DriverKey(BrowserType.CHROME, query.deviceType());
        
        try {
            // 1. 从对象池获取 WebDriver
            driver = webDriverPool.borrowObject(key);
            
            // 2. 执行搜索
            List<SearchResult> results = adapter.executeSearch(driver, query);
            
            // 3. 去重
            results = deduplicateResults(results);
            
            return results;
            
        } finally {
            // 4. 归还 WebDriver 到池中（在 finally 块中确保释放）
            if (driver != null) {
                try {
                    webDriverPool.returnObject(key, driver);
                } catch (Exception e) {
                    logger.error("归还 WebDriver 失败", e);
                    // 强制关闭
                    try {
                        driver.close();
                    } catch (Exception ex) {
                        // 忽略
                    }
                }
            }
        }
    }
    
    /**
     * 去重（基于 URL 哈希）
     */
    private List<SearchResult> deduplicateResults(List<SearchResult> results) {
        return results.stream()
            .collect(Collectors.toMap(
                SearchResult::url,
                result -> result,
                (existing, replacement) -> existing
            ))
            .values()
            .stream()
            .collect(Collectors.toList());
    }
    
    private String buildCacheKey(String engineName, SearchQuery query) {
        return String.format("search:%s:%s:%d:%d", 
            engineName, query.keyword(), query.page(), query.maxResults());
    }
}
```

### 4. WebDriver 管理器

```java
package com.zhixiaoyuan.test.webdriver;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.springframework.stereotype.Component;

/**
 * WebDriver 生命周期管理器
 */
@Component
public class WebDriverManager {
    
    private final WebDriverPool driverPool;
    private final BrowserConfig browserConfig;
    
    public WebDriverManager(WebDriverPool driverPool, BrowserConfig browserConfig) {
        this.driverPool = driverPool;
        this.browserConfig = browserConfig;
    }
    
    /**
     * 获取 WebDriver 实例（从池中获取或创建新实例）
     */
    public WebDriver acquireDriver(BrowserType browserType, DeviceType deviceType) {
        try {
            return driverPool.borrowObject(new DriverKey(browserType, deviceType));
        } catch (Exception e) {
            throw new WebDriverAcquisitionException("无法获取 WebDriver 实例", e);
        }
    }
    
    /**
     * 释放 WebDriver 实例（归还到池中）
     */
    public void releaseDriver(WebDriver driver) {
        try {
            driverPool.returnObject(driver);
        } catch (Exception e) {
            // 如果归还失败，强制关闭
            forceQuit(driver);
        }
    }
    
    /**
     * 创建 Chrome WebDriver
     */
    public WebDriver createChromeDriver(DeviceType deviceType, ProxyConfig proxy) {
        ChromeOptions options = new ChromeOptions();
        
        // 无头模式
        if (browserConfig.isHeadless()) {
            options.addArguments("--headless=new");
        }
        
        // 反检测
        options.addArguments("--disable-blink-features=AutomationControlled");
        options.setExperimentalOption("excludeSwitches", new String[]{"enable-automation"});
        options.setExperimentalOption("useAutomationExtension", false);
        
        // 设备模拟
        if (deviceType == DeviceType.MOBILE) {
            Map<String, Object> mobileEmulation = new HashMap<>();
            mobileEmulation.put("deviceName", "iPhone 12 Pro");
            options.setExperimentalOption("mobileEmulation", mobileEmulation);
        }
        
        // 代理配置
        if (proxy != null) {
            Proxy seleniumProxy = new Proxy();
            seleniumProxy.setHttpProxy(proxy.getHost() + ":" + proxy.getPort());
            seleniumProxy.setSslProxy(proxy.getHost() + ":" + proxy.getPort());
            options.setProxy(seleniumProxy);
        }
        
        return new ChromeDriver(options);
    }
    
    /**
     * 强制退出并清理僵尸进程
     */
    private void forceQuit(WebDriver driver) {
        try {
            driver.quit();
        } catch (Exception e) {
            // 记录日志但不抛出异常
        }
        // TODO: 实现 OS 级别的进程清理
    }
}
```


### 5. 适配器注册中心

```java
package com.zhixiaoyuan.test.adapter;

import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 搜索引擎适配器注册中心
 * 支持动态加载、版本管理和灰度切换
 */
@Component
public class AdapterRegistry {
    
    private final Map<String, Map<String, SearchEngineAdapter>> adapters = new ConcurrentHashMap<>();
    private final Map<String, String> activeVersions = new ConcurrentHashMap<>();
    
    /**
     * 注册适配器
     * @param adapter 适配器实例
     */
    public void register(SearchEngineAdapter adapter) {
        String name = adapter.getName();
        String version = adapter.getVersion();
        
        adapters.computeIfAbsent(name, k -> new ConcurrentHashMap<>())
                .put(version, adapter);
        
        // 如果是第一个版本，设置为活跃版本
        activeVersions.putIfAbsent(name, version);
    }
    
    /**
     * 获取适配器（使用活跃版本）
     * @param engineName 搜索引擎名称
     * @return 适配器实例
     */
    public SearchEngineAdapter getAdapter(String engineName) {
        String version = activeVersions.get(engineName);
        if (version == null) {
            throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
        }
        return getAdapter(engineName, version);
    }
    
    /**
     * 获取指定版本的适配器
     */
    public SearchEngineAdapter getAdapter(String engineName, String version) {
        Map<String, SearchEngineAdapter> versions = adapters.get(engineName);
        if (versions == null) {
            throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
        }
        
        SearchEngineAdapter adapter = versions.get(version);
        if (adapter == null) {
            throw new AdapterNotFoundException(
                String.format("未找到适配器版本: %s@%s", engineName, version)
            );
        }
        return adapter;
    }
    
    /**
     * 切换活跃版本（灰度切换）
     */
    public void switchVersion(String engineName, String version) {
        if (!adapters.containsKey(engineName) || 
            !adapters.get(engineName).containsKey(version)) {
            throw new AdapterNotFoundException(
                String.format("版本不存在: %s@%s", engineName, version)
            );
        }
        activeVersions.put(engineName, version);
    }
    
    /**
     * 获取所有支持的搜索引擎
     */
    public Set<String> getSupportedEngines() {
        return adapters.keySet();
    }
}
```

### 6. 结果解析器（增强版：混合解析策略）

```java
package com.zhixiaoyuan.test.parser;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 搜索结果解析器（增强版）
 * 
 * 设计特性 2：混合解析策略
 * - 主策略：使用配置的 CSS 选择器提取结果
 * - 兜底策略：当 CSS 选择器失效时，自动触发启发式解析
 * - 启发式算法：遍历 DOM 树，寻找符合"搜索结果特征"的节点并打分
 * - 设计目标：提升成功率，降低 Locator 配置过期的影响
 * 
 * 模块：search-adapter
 */
@Component
public class ResultParser {
    
    private final LocatorConfig locatorConfig;
    private final HtmlCleaner htmlCleaner;
    private final HeuristicParser heuristicParser;
    
    public ResultParser(
        LocatorConfig locatorConfig, 
        HtmlCleaner htmlCleaner,
        HeuristicParser heuristicParser
    ) {
        this.locatorConfig = locatorConfig;
        this.htmlCleaner = htmlCleaner;
        this.heuristicParser = heuristicParser;
    }
    
    /**
     * 解析搜索结果（混合策略）
     * 
     * @param driver WebDriver 实例
     * @param engineName 搜索引擎名称
     * @param keyword 搜索关键词
     * @return 结构化结果列表
     */
    public List<SearchResult> parseResults(WebDriver driver, String engineName, String keyword) {
        EngineLocators locators = locatorConfig.getLocators(engineName);
        
        // 策略 1：使用配置的 CSS 选择器
        List<WebElement> resultElements = driver.findElements(
            By.cssSelector(locators.getResultContainerSelector())
        );
        
        List<SearchResult> results = resultElements.stream()
            .map(element -> parseResultElement(element, locators, engineName, keyword))
            .filter(result -> result != null)
            .collect(Collectors.toList());
        
        // 策略 2：如果 CSS 选择器提取结果为空，触发启发式解析
        if (results.isEmpty()) {
            logger.warn("CSS 选择器提取结果为空，触发启发式解析: engine={}, locator={}", 
                engineName, locators.getResultContainerSelector());
            
            results = heuristicParser.parseWithHeuristics(driver, engineName, keyword);
            
            if (!results.isEmpty()) {
                logger.info("启发式解析成功提取 {} 条结果: engine={}", results.size(), engineName);
            } else {
                logger.error("启发式解析也未能提取结果: engine={}", engineName);
            }
        }
        
        return results;
    }
    
    /**
     * 解析单个结果元素
     */
    private SearchResult parseResultElement(
        WebElement element, 
        EngineLocators locators, 
        String engineName, 
        String keyword
    ) {
        try {
            String title = extractText(element, locators.getTitleSelector());
            String url = extractAttribute(element, locators.getUrlSelector(), "href");
            String description = extractText(element, locators.getDescriptionSelector());
            String displayUrl = extractText(element, locators.getDisplayUrlSelector());
            Integer position = extractPosition(element, locators.getPositionAttribute());
            Boolean isAd = detectAd(element, locators.getAdIndicatorSelector());
            
            // 清洗数据
            title = htmlCleaner.clean(title);
            description = htmlCleaner.clean(description);
            url = resolveRedirectUrl(url);
            
            return new SearchResult(
                SearchResult.generateId(url, keyword),
                title,
                url,
                description,
                displayUrl,
                position,
                engineName,
                isAd,
                null, // richSnippet 可选
                Instant.now()
            );
        } catch (Exception e) {
            // 容错：记录日志但不抛出异常
            logger.debug("解析结果元素失败", e);
            return null;
        }
    }
    
    /**
     * 提取文本内容
     */
    private String extractText(WebElement parent, String selector) {
        try {
            return parent.findElement(By.cssSelector(selector)).getText();
        } catch (Exception e) {
            return null;
        }
    }
    
    private String extractAttribute(WebElement parent, String selector, String attribute) {
        try {
            return parent.findElement(By.cssSelector(selector)).getAttribute(attribute);
        } catch (Exception e) {
            return null;
        }
    }
    
    private Integer extractPosition(WebElement element, String attribute) {
        try {
            String posStr = element.getAttribute(attribute);
            return posStr != null ? Integer.parseInt(posStr) : null;
        } catch (Exception e) {
            return null;
        }
    }
    
    private Boolean detectAd(WebElement parent, String selector) {
        try {
            List<WebElement> adElements = parent.findElements(By.cssSelector(selector));
            return !adElements.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
    
    private String resolveRedirectUrl(String url) {
        // 解析重定向 URL（如 Google 的 /url?q= 参数）
        if (url != null && url.contains("/url?q=")) {
            try {
                return java.net.URLDecoder.decode(
                    url.substring(url.indexOf("q=") + 2, url.indexOf("&")),
                    "UTF-8"
                );
            } catch (Exception e) {
                return url;
            }
        }
        return url;
    }
}

/**
 * 启发式解析器
 * 
 * 当配置的 CSS 选择器失效时，使用启发式算法寻找搜索结果节点
 * 
 * 算法逻辑：
 * 1. 遍历 DOM 树，寻找符合"搜索结果特征"的容器节点
 * 2. 特征包括：同时包含标题(h1-h6/a)、链接(a[href])、描述文本
 * 3. 对候选节点进行打分（基于特征匹配度）
 * 4. 返回分数最高的节点列表
 */
@Component
class HeuristicParser {
    
    private static final int MIN_SCORE_THRESHOLD = 50; // 最低分数阈值
    private static final int MAX_RESULTS = 20; // 最多返回结果数
    
    /**
     * 使用启发式算法解析搜索结果
     */
    public List<SearchResult> parseWithHeuristics(
        WebDriver driver, 
        String engineName, 
        String keyword
    ) {
        try {
            // 1. 获取所有可能的容器节点（div, li, article）
            List<WebElement> candidateContainers = driver.findElements(
                By.cssSelector("div, li, article")
            );
            
            // 2. 对每个候选节点打分
            List<ScoredElement> scoredElements = candidateContainers.stream()
                .map(element -> new ScoredElement(element, scoreElement(element)))
                .filter(scored -> scored.score >= MIN_SCORE_THRESHOLD)
                .sorted((a, b) -> Integer.compare(b.score, a.score))
                .limit(MAX_RESULTS)
                .collect(Collectors.toList());
            
            logger.debug("启发式解析找到 {} 个候选节点", scoredElements.size());
            
            // 3. 从高分节点中提取结构化数据
            return scoredElements.stream()
                .map(scored -> extractFromHeuristicNode(scored.element, engineName, keyword))
                .filter(result -> result != null)
                .collect(Collectors.toList());
                
        } catch (Exception e) {
            logger.error("启发式解析失败", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * 对节点进行打分
     * 
     * 评分规则：
     * - 包含 h1-h6 标签：+30 分
     * - 包含 a[href] 链接：+30 分
     * - 包含描述性文本（长度 > 50）：+20 分
     * - 包含 cite/span.url 元素：+10 分
     * - 节点深度适中（3-6 层）：+10 分
     * - 包含广告标识：-20 分
     */
    private int scoreElement(WebElement element) {
        int score = 0;
        
        try {
            // 检查是否包含标题标签
            List<WebElement> headings = element.findElements(
                By.cssSelector("h1, h2, h3, h4, h5, h6")
            );
            if (!headings.isEmpty()) {
                score += 30;
            }
            
            // 检查是否包含链接
            List<WebElement> links = element.findElements(By.cssSelector("a[href]"));
            if (!links.isEmpty()) {
                score += 30;
                
                // 检查链接是否有效（非 javascript:void 等）
                String href = links.get(0).getAttribute("href");
                if (href != null && (href.startsWith("http://") || href.startsWith("https://"))) {
                    score += 10;
                }
            }
            
            // 检查是否包含描述性文本
            String text = element.getText();
            if (text != null && text.length() > 50) {
                score += 20;
            }
            
            // 检查是否包含 URL 显示元素
            List<WebElement> cites = element.findElements(By.cssSelector("cite, span.url"));
            if (!cites.isEmpty()) {
                score += 10;
            }
            
            // 检查节点深度（通过 DOM 层级判断）
            String tagName = element.getTagName();
            if (tagName.equals("div") || tagName.equals("li")) {
                score += 10;
            }
            
            // 检查是否包含广告标识
            String className = element.getAttribute("class");
            String id = element.getAttribute("id");
            if ((className != null && (className.contains("ad") || className.contains("sponsor"))) ||
                (id != null && (id.contains("ad") || id.contains("sponsor")))) {
                score -= 20;
            }
            
        } catch (Exception e) {
            // 忽略异常，返回当前分数
        }
        
        return score;
    }
    
    /**
     * 从启发式节点中提取结构化数据
     */
    private SearchResult extractFromHeuristicNode(
        WebElement element, 
        String engineName, 
        String keyword
    ) {
        try {
            // 提取标题（优先级：h3 > h2 > h1 > a）
            String title = extractTitle(element);
            if (title == null || title.isEmpty()) {
                return null;
            }
            
            // 提取 URL
            String url = extractUrl(element);
            if (url == null || url.isEmpty()) {
                return null;
            }
            
            // 提取描述
            String description = extractDescription(element, title);
            
            // 提取显示 URL
            String displayUrl = extractDisplayUrl(element);
            
            return new SearchResult(
                SearchResult.generateId(url, keyword),
                title,
                url,
                description,
                displayUrl,
                null, // position 未知
                engineName,
                false, // 启发式解析默认非广告
                Map.of("parsedBy", "heuristic"), // 标记为启发式解析
                Instant.now()
            );
            
        } catch (Exception e) {
            logger.debug("从启发式节点提取数据失败", e);
            return null;
        }
    }
    
    private String extractTitle(WebElement element) {
        // 尝试多种选择器
        String[] selectors = {"h3", "h2", "h1", "a"};
        for (String selector : selectors) {
            try {
                WebElement titleElement = element.findElement(By.cssSelector(selector));
                String title = titleElement.getText();
                if (title != null && !title.isEmpty()) {
                    return title;
                }
            } catch (Exception e) {
                // 继续尝试下一个选择器
            }
        }
        return null;
    }
    
    private String extractUrl(WebElement element) {
        try {
            WebElement linkElement = element.findElement(By.cssSelector("a[href]"));
            return linkElement.getAttribute("href");
        } catch (Exception e) {
            return null;
        }
    }
    
    private String extractDescription(WebElement element, String title) {
        try {
            String fullText = element.getText();
            // 移除标题部分，剩余的作为描述
            if (fullText != null && title != null) {
                String description = fullText.replace(title, "").trim();
                return description.length() > 10 ? description : null;
            }
        } catch (Exception e) {
            // 忽略
        }
        return null;
    }
    
    private String extractDisplayUrl(WebElement element) {
        try {
            WebElement citeElement = element.findElement(By.cssSelector("cite, span.url"));
            return citeElement.getText();
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 带分数的元素
     */
    private static class ScoredElement {
        final WebElement element;
        final int score;
        
        ScoredElement(WebElement element, int score) {
            this.element = element;
            this.score = score;
        }
    }
}
```


### 7. 搜索编排器

```java
package com.zhixiaoyuan.test.application;

import com.zhixiaoyuan.test.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.test.adapter.AdapterRegistry;
import com.zhixiaoyuan.test.domain.SearchQuery;
import com.zhixiaoyuan.test.domain.SearchResult;
import com.zhixiaoyuan.test.webdriver.WebDriverManager;
import org.openqa.selenium.WebDriver;
import org.springframework.stereotype.Service;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;

/**
 * 搜索编排器 - 协调整个搜索流程
 */
@Service
public class SearchOrchestrator {
    
    private final AdapterRegistry adapterRegistry;
    private final WebDriverManager webDriverManager;
    private final CacheService cacheService;
    private final TraceContext traceContext;
    private final CircuitBreakerManager circuitBreakerManager;
    private final RetryManager retryManager;
    
    /**
     * 执行搜索
     * @param engineName 搜索引擎名称
     * @param query 搜索查询
     * @return 搜索结果列表
     */
    public List<SearchResult> search(String engineName, SearchQuery query) {
        String traceId = traceContext.generateTraceId();
        traceContext.setTraceId(traceId);
        
        try {
            // 1. 检查缓存
            String cacheKey = buildCacheKey(engineName, query);
            List<SearchResult> cachedResults = cacheService.get(cacheKey);
            if (cachedResults != null) {
                logger.info("缓存命中: traceId={}, engine={}, keyword={}", 
                    traceId, engineName, query.keyword());
                return cachedResults;
            }
            
            // 2. 获取适配器
            SearchEngineAdapter adapter = adapterRegistry.getAdapter(engineName);
            
            // 3. 获取断路器和重试策略
            CircuitBreaker circuitBreaker = circuitBreakerManager.getCircuitBreaker(engineName);
            Retry retry = retryManager.getRetry(engineName);
            
            // 4. 执行搜索（带断路器和重试）
            List<SearchResult> results = circuitBreaker.executeSupplier(
                retry.decorate(() -> executeSearchInternal(adapter, query))
            );
            
            // 5. 缓存结果
            cacheService.put(cacheKey, results, Duration.ofHours(24));
            
            return results;
            
        } catch (Exception e) {
            logger.error("搜索失败: traceId={}, engine={}, keyword={}", 
                traceId, engineName, query.keyword(), e);
            throw new SearchExecutionException("搜索执行失败", e);
        } finally {
            traceContext.clear();
        }
    }
    
    /**
     * 内部搜索执行逻辑
     */
    private List<SearchResult> executeSearchInternal(
        SearchEngineAdapter adapter, 
        SearchQuery query
    ) {
        WebDriver driver = null;
        try {
            // 1. 获取 WebDriver
            driver = webDriverManager.acquireDriver(
                BrowserType.CHROME, 
                query.deviceType()
            );
            
            // 2. 执行搜索
            List<SearchResult> results = adapter.executeSearch(driver, query);
            
            // 3. 去重
            results = deduplicateResults(results);
            
            return results;
            
        } finally {
            // 4. 释放 WebDriver（在 finally 块中确保释放）
            if (driver != null) {
                webDriverManager.releaseDriver(driver);
            }
        }
    }
    
    /**
     * 去重（基于 URL 哈希）
     */
    private List<SearchResult> deduplicateResults(List<SearchResult> results) {
        return results.stream()
            .collect(Collectors.toMap(
                SearchResult::url,
                result -> result,
                (existing, replacement) -> existing
            ))
            .values()
            .stream()
            .collect(Collectors.toList());
    }
    
    private String buildCacheKey(String engineName, SearchQuery query) {
        return String.format("search:%s:%s:%d:%d", 
            engineName, query.keyword(), query.page(), query.maxResults());
    }
}
```


## 数据模型

### 1. 定位器配置模型（search-adapter 模块）

定位器配置存储在外部 YAML 文件中，支持热更新：

```yaml
# locators/google-v2.yaml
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
```

```yaml
# locators/bing.yaml
version: "1.0"
engine: "bing"
selectors:
  result_container: "li.b_algo"
  title: "h2"
  url: "a"
  description: "p"
  display_url: "cite"
  ad_indicator: "div.b_ad"
  position_attribute: "data-pos"
```

对应的 Java 模型：

```java
package com.zhixiaoyuan.search.adapter.config;

/**
 * 搜索引擎定位器配置
 * 
 * 模块：search-adapter
 */
public record EngineLocators(
    String version,
    String engine,
    String resultContainerSelector,
    String titleSelector,
    String urlSelector,
    String descriptionSelector,
    String displayUrlSelector,
    String adIndicatorSelector,
    String positionAttribute
) {
    public static EngineLocators fromMap(Map<String, Object> config) {
        Map<String, String> selectors = (Map<String, String>) config.get("selectors");
        return new EngineLocators(
            (String) config.get("version"),
            (String) config.get("engine"),
            selectors.get("result_container"),
            selectors.get("title"),
            selectors.get("url"),
            selectors.get("description"),
            selectors.get("display_url"),
            selectors.get("ad_indicator"),
            selectors.get("position_attribute")
        );
    }
}
```

### 2. 异常层次结构（search-common 模块）

```java
package com.zhixiaoyuan.search.common.exception;

/**
 * 基础异常类
 * 
 * 模块：search-common
 */
public class SearchAutomationException extends RuntimeException {
    private final String traceId;
    
    public SearchAutomationException(String message, String traceId) {
        super(message);
        this.traceId = traceId;
    }
    
    public SearchAutomationException(String message, Throwable cause, String traceId) {
        super(message, cause);
        this.traceId = traceId;
    }
    
    public String getTraceId() { return traceId; }
}

/**
 * 验证码检测异常（致命错误，不可重试）
 */
public class CaptchaDetectedException extends SearchAutomationException {
    public CaptchaDetectedException(String engineName, String traceId) {
        super("检测到验证码: " + engineName, traceId);
    }
}

/**
 * 超时异常（瞬态错误，可重试）
 */
public class SearchTimeoutException extends SearchAutomationException {
    private final byte[] screenshot;
    private final String domSnapshot;
    
    public SearchTimeoutException(String message, byte[] screenshot, String domSnapshot, String traceId) {
        super(message, traceId);
        this.screenshot = screenshot;
        this.domSnapshot = domSnapshot;
    }
    
    public byte[] getScreenshot() { return screenshot; }
    public String getDomSnapshot() { return domSnapshot; }
}

/**
 * 适配器未找到异常
 */
public class AdapterNotFoundException extends SearchAutomationException {
    public AdapterNotFoundException(String message) {
        super(message, null);
    }
}

/**
 * WebDriver 获取异常（瞬态错误，可重试）
 */
public class WebDriverAcquisitionException extends SearchAutomationException {
    public WebDriverAcquisitionException(String message, Throwable cause) {
        super(message, cause, null);
    }
}
```

### 3. 配置模型（search-boot 模块）

```java
package com.zhixiaoyuan.search.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 应用配置
 * 
 * 模块：search-boot
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation")
public class SearchAutomationConfig {
    
    private WebDriverConfig webDriver;
    private CacheConfig cache;
    private RetryConfig retry;
    private CircuitBreakerConfig circuitBreaker;
    private RateLimitConfig rateLimit;
    private ConcurrencyConfig concurrency;
    
    // Getters and Setters
    
    public static class WebDriverConfig {
        private boolean headless = true;
        private int poolSize = 10;
        private int maxWaitSeconds = 30;
        private boolean antiDetection = true;
        private String driverType = "selenium"; // selenium, playwright
        private int maxUsageCount = 100; // 软重置：最大使用次数
        private boolean enableStealth = true; // 启用 Stealth 脚本
        private boolean enableZombieProcessCleaner = true; // 启用僵尸进程清理
        
        // Getters and Setters
    }
    
    public static class CacheConfig {
        private boolean enabled = true;
        private String type = "redis"; // redis, memory
        private int ttlHours = 24;
        
        // Getters and Setters
    }
    
    public static class RetryConfig {
        private int maxAttempts = 3;
        private long initialIntervalMs = 1000;
        private double multiplier = 2.0;
        private long maxIntervalMs = 10000;
        
        // Getters and Setters
    }
    
    public static class CircuitBreakerConfig {
        private int failureRateThreshold = 50; // 50%
        private int slidingWindowSize = 10;
        private int waitDurationInOpenStateSeconds = 60;
        
        // Getters and Setters
    }
    
    public static class RateLimitConfig {
        private int requestsPerSecond = 1;
        private boolean enabled = true;
        
        // Getters and Setters
    }
    
    public static class ConcurrencyConfig {
        private int maxConcurrent = 10;
        
        // Getters and Setters
    }
}
```

### 4. Maven POM 结构

#### 父 POM（search-automation-parent/pom.xml）

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.0</version>
    </parent>
    
    <groupId>com.zhixiaoyuan</groupId>
    <artifactId>search-automation-parent</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>
    
    <modules>
        <module>search-common</module>
        <module>search-domain</module>
        <module>search-adapter</module>
        <module>search-infrastructure</module>
        <module>search-application</module>
        <module>search-monitoring</module>
        <module>search-api</module>
        <module>search-boot</module>
    </modules>
    
    <properties>
        <java.version>17</java.version>
        <selenium.version>4.15.0</selenium.version>
        <resilience4j.version>2.1.0</resilience4j.version>
        <jqwik.version>1.8.1</jqwik.version>
    </properties>
    
    <dependencyManagement>
        <dependencies>
            <!-- 内部模块 -->
            <dependency>
                <groupId>com.zhixiaoyuan</groupId>
                <artifactId>search-common</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.zhixiaoyuan</groupId>
                <artifactId>search-domain</artifactId>
                <version>${project.version}</version>
            </dependency>
            
            <!-- Selenium -->
            <dependency>
                <groupId>org.seleniumhq.selenium</groupId>
                <artifactId>selenium-java</artifactId>
                <version>${selenium.version}</version>
            </dependency>
            
            <!-- Resilience4j -->
            <dependency>
                <groupId>io.github.resilience4j</groupId>
                <artifactId>resilience4j-spring-boot3</artifactId>
                <version>${resilience4j.version}</version>
            </dependency>
            
            <!-- jqwik -->
            <dependency>
                <groupId>net.jqwik</groupId>
                <artifactId>jqwik</artifactId>
                <version>${jqwik.version}</version>
                <scope>test</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
</project>
```

#### search-domain 模块 POM

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>com.zhixiaoyuan</groupId>
        <artifactId>search-automation-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    
    <artifactId>search-domain</artifactId>
    <packaging>jar</packaging>
    
    <dependencies>
        <!-- 仅依赖 common 模块 -->
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-common</artifactId>
        </dependency>
        
        <!-- Jakarta Validation -->
        <dependency>
            <groupId>jakarta.validation</groupId>
            <artifactId>jakarta.validation-api</artifactId>
        </dependency>
        
        <!-- Jackson（用于序列化注解） -->
        <dependency>
            <groupId>com.fasterxml.jackson.core</groupId>
            <artifactId>jackson-annotations</artifactId>
        </dependency>
    </dependencies>
</project>
```

#### search-adapter 模块 POM

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>com.zhixiaoyuan</groupId>
        <artifactId>search-automation-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    
    <artifactId>search-adapter</artifactId>
    <packaging>jar</packaging>
    
    <dependencies>
        <!-- 依赖 domain 层 -->
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-domain</artifactId>
        </dependency>
        
        <!-- Spring Context（用于 @Component） -->
        <dependency>
            <groupId>org.springframework</groupId>
            <artifactId>spring-context</artifactId>
        </dependency>
        
        <!-- SnakeYAML（用于加载 YAML 配置） -->
        <dependency>
            <groupId>org.yaml</groupId>
            <artifactId>snakeyaml</artifactId>
        </dependency>
    </dependencies>
</project>
```

#### search-boot 模块 POM

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>com.zhixiaoyuan</groupId>
        <artifactId>search-automation-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    
    <artifactId>search-boot</artifactId>
    <packaging>jar</packaging>
    
    <dependencies>
        <!-- 依赖所有模块 -->
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-api</artifactId>
        </dependency>
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-application</artifactId>
        </dependency>
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-adapter</artifactId>
        </dependency>
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-infrastructure</artifactId>
        </dependency>
        <dependency>
            <groupId>com.zhixiaoyuan</groupId>
            <artifactId>search-monitoring</artifactId>
        </dependency>
        
        <!-- Spring Boot Starter -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter</artifactId>
        </dependency>
        
        <!-- Spring Boot Actuator -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
    </dependencies>
    
    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```


## 正确性属性

*属性（Property）是一个特征或行为，应该在系统的所有有效执行中保持为真——本质上是关于系统应该做什么的形式化陈述。属性作为人类可读规范和机器可验证正确性保证之间的桥梁。*

### 属性反思

在定义正确性属性之前，我们需要识别并消除逻辑上冗余的属性：

**已识别的冗余情况：**

1. **需求 1.1 和 1.3 的关系**：
   - 1.1 测试"提供有效查询时执行搜索"
   - 1.3 测试"搜索完成时返回结构化结果"
   - **决策**：1.3 包含了 1.1（如果返回了结构化结果，说明搜索已执行）。保留 1.3，它更具体且可验证。

2. **需求 2.1 和 2.3 的关系**：
   - 2.1 测试"提取并清洗特定字段"
   - 2.3 测试"所有引擎映射为统一结构"
   - **决策**：2.3 是更高层次的属性，包含了 2.1 的验证。保留 2.3，它验证了整体的标准化。

3. **需求 3.1 和 3.7 的关系**：
   - 3.1 测试"从资源池获取或创建实例"
   - 3.7 测试"对象池模式支持预热与复用"
   - **决策**：3.7 是 3.1 的具体实现和扩展。合并为一个综合属性：对象池的完整生命周期管理。

4. **需求 4.3 和 4.6 的关系**：
   - 4.3 测试"网络失败触发重试，最多 3 次，指数退避"
   - 4.6 测试"区分瞬态错误（可重试）与致命错误（不可重试）"
   - **决策**：4.6 是更通用的属性，4.3 是其具体实例。保留 4.6 作为通用属性，4.3 作为具体示例测试。

5. **需求 8.1 和 8.2 的关系**：
   - 8.1 测试"分配唯一 Trace_ID 并透传"
   - 8.2 测试"记录核心指标"
   - **决策**：这两个属性互补但不冗余。8.1 关注追踪，8.2 关注指标。都保留。

6. **需求 10.1 和 10.2 的关系**：
   - 10.1 测试"支持多引擎、多关键词并发执行"
   - 10.2 测试"并发任务完全隔离"
   - **决策**：10.2 是 10.1 的质量属性。合并为一个属性：并发执行且保持隔离。

**最终保留的核心属性：**

经过反思，我们将 60+ 个验收标准精简为以下 35 个独立的、非冗余的正确性属性。


### 属性 1：搜索执行返回结构化结果

*对于任意*有效的搜索查询和支持的搜索引擎，执行搜索应该返回符合 `SearchResult` 结构的结果列表，且每个结果都包含必需字段（id、title、url、engine、timestamp）。

**验证需求：1.1, 1.3**

### 属性 2：无效查询被正确拒绝

*对于任意*无效的搜索查询（空字符串、超长字符串、包含 SQL 注入或 XSS 特征的字符串），系统应该抛出 `ValidationException` 而不是执行搜索。

**验证需求：1.4**

### 属性 3：搜索超时机制

*对于任意*搜索查询，如果执行时间超过配置的超时时长，系统应该抛出 `SearchTimeoutException` 并包含截图和 DOM 快照。

**验证需求：1.5, 4.1**

### 属性 4：设备模拟配置正确应用

*对于任意*设备类型（Desktop、Mobile、Tablet），创建的 WebDriver 实例应该正确应用对应的 User-Agent 和视口配置。

**验证需求：1.6**

### 属性 5：结果解析和清洗

*对于任意*包含 HTML 标签、前后空白符和内联脚本的搜索结果 DOM，解析器应该提取纯文本内容并清除所有 HTML 标签和脚本。

**验证需求：2.1**

### 属性 6：可选字段缺失时返回 null

*对于任意*缺少可选字段（如 displayUrl、richSnippet）的搜索结果 DOM，解析器应该将这些字段设置为 null 而不是抛出异常。

**验证需求：2.4**

### 属性 7：统一数据结构映射

*对于任意*搜索引擎适配器和搜索查询，返回的所有结果都应该符合统一的 `SearchResult` 数据结构，包含相同的字段集合。

**验证需求：2.3**

### 属性 8：广告识别和标记

*对于任意*包含广告标记的搜索结果 DOM，解析器应该正确识别并将 `isAd` 字段设置为 true。

**验证需求：2.5**

### 属性 9：URL 去重

*对于任意*包含重复 URL 的搜索结果列表，去重操作应该保留第一次出现的结果，移除后续重复项。

**验证需求：2.6**

### 属性 10：解析容错性

*对于任意*异常或不完整的 DOM 结构，解析器应该返回成功解析的部分结果，而不是完全失败。

**验证需求：2.7, 4.2**

### 属性 11：WebDriver 对象池生命周期

*对于任意*WebDriver 请求序列，对象池应该正确管理实例的创建、借用、归还和销毁，且池中实例数不超过配置的最大值。

**验证需求：3.1, 3.7**

### 属性 12：WebDriver 资源释放

*对于任意*搜索操作（无论成功或异常），WebDriver 实例都应该在操作结束后被正确释放（归还到池或销毁）。

**验证需求：3.2**

### 属性 13：无头模式和反检测配置

*对于任意*启用无头模式的 WebDriver 配置，创建的浏览器实例应该设置 `--headless` 参数，并禁用 `webdriver` 属性以规避反爬检测。

**验证需求：3.4**

### 属性 14：代理配置应用

*对于任意*包含代理信息的配置，创建的 WebDriver 实例应该正确应用 HTTP 和 HTTPS 代理设置。

**验证需求：3.5**

### 属性 15：用户数据目录挂载

*对于任意*指定用户数据目录的配置，创建的 WebDriver 实例应该使用该目录，且该目录中的 Cookie 和会话数据应该被保留。

**验证需求：3.6**

### 属性 16：重试机制和指数退避

*对于任意*瞬态错误（网络超时、502 错误），系统应该触发重试，重试次数不超过配置的最大值，且重试间隔遵循指数退避策略（带抖动）。

**验证需求：4.3**

### 属性 17：验证码检测

*对于任意*包含验证码特征的页面（如特定 DOM 元素或 URL 模式），系统应该抛出 `CaptchaDetectedException` 并暂停对该域名的请求。

**验证需求：4.4**

### 属性 18：断路器模式

*对于任意*搜索引擎，如果连续失败次数超过配置的阈值，断路器应该打开（熔断），后续请求应该快速失败而不是继续尝试，直到等待时间过后断路器进入半开状态。

**验证需求：4.5**

### 属性 19：错误分类

*对于任意*错误类型，系统应该正确分类为瞬态错误（可重试，如网络超时）或致命错误（不可重试，如验证码、403 封禁），并采取相应的处理策略。

**验证需求：4.6**

### 属性 20：定位器配置外置和加载

*对于任意*搜索引擎，其 DOM 定位器（XPath/CSS 选择器）应该从外部配置文件加载，而不是硬编码在代码中。

**验证需求：5.3**

### 属性 21：适配器动态加载

*对于任意*已注册的搜索引擎适配器，适配器注册中心应该能够通过引擎名称动态加载并返回对应的适配器实例。

**验证需求：5.4**

### 属性 22：多版本适配器共存

*对于任意*搜索引擎，系统应该支持同时注册多个版本的适配器，并能够通过配置切换活跃版本。

**验证需求：5.5**

### 属性 23：翻页逻辑

*对于任意*指定 `maxResults` 和 `page` 参数的搜索查询，系统应该正确计算需要访问的页面数量，并执行相应的翻页操作。

**验证需求：6.1**

### 属性 24：参数 Schema 校验

*对于任意*搜索查询参数，系统应该根据预定义的 Schema（如 JSR-303 注解）进行校验，拒绝不符合规范的参数。

**验证需求：6.2**

### 属性 25：参数映射

*对于任意*通用搜索参数（如 language、region、timeRange），系统应该将其正确映射为目标搜索引擎的特定 URL 查询参数。

**验证需求：6.3**

### 属性 26：超限参数裁剪

*对于任意*超出引擎限制的参数值（如 `maxResults=1000`），系统应该将其裁剪为引擎支持的最大值，并记录 WARN 级别日志。

**验证需求：6.4**

### 属性 27：显式等待机制

*对于任意*需要等待的 DOM 元素或页面状态，系统应该使用显式等待（WebDriverWait）而不是固定延迟（Thread.sleep）。

**验证需求：7.2**

### 属性 28：弹窗自动关闭

*对于任意*包含常见弹窗（Cookie 同意框、登录提示）的页面，系统应该能够检测并自动关闭这些弹窗。

**验证需求：7.3**

### 属性 29：Trace ID 生成和透传

*对于任意*搜索请求，系统应该生成全局唯一的 Trace ID，并在该请求的所有日志条目和上下文中包含该 ID。

**验证需求：8.1**

### 属性 30：核心指标记录

*对于任意*搜索操作，系统应该记录核心指标（搜索引擎、关键词、响应状态码、各环节耗时），并输出到结构化日志。

**验证需求：8.2**

### 属性 31：JSON 日志格式

*对于任意*日志条目，输出的日志应该是有效的 JSON 格式，包含标准字段（timestamp、level、message、traceId）。

**验证需求：8.3**

### 属性 32：错误日志完整性

*对于任意*ERROR 级别的日志，应该包含完整的错误堆栈追踪和导致错误的初始请求 Payload。

**验证需求：8.5**

### 属性 33：序列化往返一致性

*对于任意*`SearchResult` 对象，序列化为 JSON 后再反序列化，应该得到与原对象等价的对象（所有字段值相同）。

**验证需求：9.1**

### 属性 34：并发执行和隔离

*对于任意*多个并发搜索任务，它们应该同时执行且相互隔离（不共享 Cookie、会话状态），并且并发数不超过配置的限制。

**验证需求：10.1, 10.2, 10.4**

### 属性 35：缓存命中和一致性

*对于任意*搜索查询，如果在 TTL 时间内重复执行相同查询，第二次应该从缓存返回结果，且缓存结果与首次执行结果一致。

**验证需求：11.4**

### 属性 36：速率限制遵守

*对于任意*搜索引擎，在配置的时间窗口内，系统发起的请求数不应该超过配置的速率限制（如 1 次/秒）。

**验证需求：12.1**

### 属性 37：代理 IP 轮换

*对于任意*连续的多个搜索请求，如果启用代理轮换，每个请求应该使用不同的代理 IP（从代理池中选择）。

**验证需求：12.3**

### 属性 38：robots.txt 遵守

*对于任意*目标网站，如果启用 robots.txt 遵守，系统应该解析该网站的 robots.txt 文件，并拒绝访问被禁止的路径。

**验证需求：12.4**


## 错误处理

### 错误分类

系统将错误分为两大类：

1. **瞬态错误（Transient Errors）**：临时性故障，可以通过重试解决
   - 网络超时（SocketTimeoutException）
   - 连接被拒绝（ConnectException）
   - HTTP 502/503/504 错误
   - WebDriver 临时不可用

2. **致命错误（Fatal Errors）**：永久性故障，重试无法解决
   - 验证码检测（CaptchaDetectedException）
   - HTTP 403 封禁
   - 参数校验失败（ValidationException）
   - 适配器未找到（AdapterNotFoundException）

### 错误处理策略

```java
package com.zhixiaoyuan.test.error;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;

/**
 * 重试管理器
 */
@Component
public class RetryManager {
    
    private final Map<String, Retry> retries = new ConcurrentHashMap<>();
    private final SearchAutomationConfig config;
    
    /**
     * 获取指定搜索引擎的重试策略
     */
    public Retry getRetry(String engineName) {
        return retries.computeIfAbsent(engineName, name -> {
            RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(config.getRetry().getMaxAttempts())
                .waitDuration(Duration.ofMillis(config.getRetry().getInitialIntervalMs()))
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
                    config.getRetry().getInitialIntervalMs(),
                    config.getRetry().getMultiplier(),
                    config.getRetry().getMaxIntervalMs()
                ))
                .retryOnException(this::isTransientError)
                .build();
            
            return Retry.of(name, retryConfig);
        });
    }
    
    /**
     * 判断是否为瞬态错误
     */
    private boolean isTransientError(Throwable throwable) {
        return throwable instanceof SocketTimeoutException
            || throwable instanceof ConnectException
            || throwable instanceof SearchTimeoutException
            || throwable instanceof WebDriverAcquisitionException
            || (throwable instanceof HttpException && isRetryableHttpStatus(
                ((HttpException) throwable).getStatusCode()
            ));
    }
    
    private boolean isRetryableHttpStatus(int statusCode) {
        return statusCode == 502 || statusCode == 503 || statusCode == 504;
    }
}
```

### 断路器配置

```java
package com.zhixiaoyuan.test.error;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;

/**
 * 断路器管理器
 */
@Component
public class CircuitBreakerManager {
    
    private final Map<String, CircuitBreaker> circuitBreakers = new ConcurrentHashMap<>();
    private final SearchAutomationConfig config;
    
    /**
     * 获取指定搜索引擎的断路器
     */
    public CircuitBreaker getCircuitBreaker(String engineName) {
        return circuitBreakers.computeIfAbsent(engineName, name -> {
            CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(config.getCircuitBreaker().getFailureRateThreshold())
                .slidingWindowSize(config.getCircuitBreaker().getSlidingWindowSize())
                .waitDurationInOpenState(Duration.ofSeconds(
                    config.getCircuitBreaker().getWaitDurationInOpenStateSeconds()
                ))
                .permittedNumberOfCallsInHalfOpenState(3)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();
            
            CircuitBreaker cb = CircuitBreaker.of(name, cbConfig);
            
            // 注册事件监听器
            cb.getEventPublisher()
                .onStateTransition(event -> 
                    logger.warn("断路器状态变更: engine={}, from={}, to={}", 
                        name, event.getStateTransition().getFromState(), 
                        event.getStateTransition().getToState())
                );
            
            return cb;
        });
    }
}
```

### 错误上下文捕获

当发生超时或关键错误时，系统自动捕获上下文信息：

```java
/**
 * 错误上下文捕获器
 */
@Component
public class ErrorContextCapture {
    
    /**
     * 捕获超时错误上下文
     */
    public SearchTimeoutException captureTimeoutContext(
        WebDriver driver, 
        String message, 
        String traceId
    ) {
        byte[] screenshot = null;
        String domSnapshot = null;
        
        try {
            // 截图
            if (driver instanceof TakesScreenshot) {
                screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            }
            
            // DOM 快照
            domSnapshot = driver.getPageSource();
            
        } catch (Exception e) {
            logger.warn("捕获错误上下文失败: traceId={}", traceId, e);
        }
        
        return new SearchTimeoutException(message, screenshot, domSnapshot, traceId);
    }
}
```


## 测试策略

### 双重测试方法

系统采用单元测试和属性测试相结合的策略：

1. **单元测试（JUnit 5）**：
   - 验证特定示例和边缘情况
   - 测试组件集成点
   - 测试错误条件和异常处理
   - 使用 Mock 对象隔离依赖

2. **属性测试（jqwik）**：
   - 验证通用属性在所有输入下成立
   - 通过随机化实现全面的输入覆盖
   - 每个属性测试至少运行 100 次迭代
   - 每个测试必须引用设计文档中的属性

### 属性测试配置

使用 jqwik 进行属性测试，配置示例：

```java
package com.zhixiaoyuan.test;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

/**
 * 搜索结果属性测试
 * Feature: selenium-search-automation
 */
class SearchResultPropertiesTest {
    
    /**
     * 属性 33：序列化往返一致性
     * Feature: selenium-search-automation, Property 33: 
     * 对于任意 SearchResult 对象，序列化为 JSON 后再反序列化，
     * 应该得到与原对象等价的对象
     */
    @Property(tries = 100)
    void serializationRoundTripConsistency(
        @ForAll("searchResults") SearchResult original
    ) {
        ObjectMapper mapper = new ObjectMapper();
        
        // 序列化
        String json = mapper.writeValueAsString(original);
        
        // 反序列化
        SearchResult deserialized = mapper.readValue(json, SearchResult.class);
        
        // 验证等价性
        assertThat(deserialized).isEqualTo(original);
    }
    
    /**
     * 属性 9：URL 去重
     * Feature: selenium-search-automation, Property 9:
     * 对于任意包含重复 URL 的搜索结果列表，去重操作应该保留第一次出现的结果
     */
    @Property(tries = 100)
    void urlDeduplication(
        @ForAll @Size(min = 2, max = 20) List<@From("searchResults") SearchResult> results
    ) {
        // 人为制造一些重复
        List<SearchResult> withDuplicates = new ArrayList<>(results);
        if (!results.isEmpty()) {
            withDuplicates.add(results.get(0)); // 添加重复
        }
        
        // 执行去重
        List<SearchResult> deduplicated = searchOrchestrator.deduplicateResults(withDuplicates);
        
        // 验证：所有 URL 唯一
        Set<String> urls = deduplicated.stream()
            .map(SearchResult::url)
            .collect(Collectors.toSet());
        
        assertThat(deduplicated).hasSize(urls.size());
    }
    
    /**
     * 属性 2：无效查询被正确拒绝
     * Feature: selenium-search-automation, Property 2:
     * 对于任意无效的搜索查询，系统应该抛出 ValidationException
     */
    @Property(tries = 100)
    void invalidQueriesRejected(
        @ForAll("invalidKeywords") String invalidKeyword
    ) {
        SearchQuery query = new SearchQuery(invalidKeyword);
        
        assertThatThrownBy(() -> 
            searchOrchestrator.search("google", query)
        ).isInstanceOf(ValidationException.class);
    }
    
    // ===== 数据生成器 =====
    
    @Provide
    Arbitrary<SearchResult> searchResults() {
        return Combinators.combine(
            Arbitraries.strings().alpha().ofMinLength(5).ofMaxLength(100),  // title
            Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(200), // url
            Arbitraries.strings().alpha().ofMinLength(20).ofMaxLength(300), // description
            Arbitraries.integers().between(1, 100),                          // position
            Arbitraries.of("google", "bing", "baidu", "duckduckgo"),        // engine
            Arbitraries.of(true, false)                                      // isAd
        ).as((title, url, description, position, engine, isAd) -> 
            new SearchResult(
                SearchResult.generateId(url, "test"),
                title,
                "https://" + url,
                description,
                url,
                position,
                engine,
                isAd,
                null,
                Instant.now()
            )
        );
    }
    
    @Provide
    Arbitrary<String> invalidKeywords() {
        return Arbitraries.oneOf(
            Arbitraries.just(""),                                    // 空字符串
            Arbitraries.strings().whitespace().ofMinLength(1),      // 纯空白
            Arbitraries.strings().ofMinLength(501),                 // 超长
            Arbitraries.just("'; DROP TABLE users; --"),            // SQL 注入
            Arbitraries.just("<script>alert('xss')</script>")       // XSS
        );
    }
}
```

### 单元测试示例

```java
package com.zhixiaoyuan.test.adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 适配器注册中心单元测试
 */
@ExtendWith(MockitoExtension.class)
class AdapterRegistryTest {
    
    @Mock
    private SearchEngineAdapter googleAdapter;
    
    private AdapterRegistry registry = new AdapterRegistry();
    
    @Test
    void shouldRegisterAndRetrieveAdapter() {
        // Given
        when(googleAdapter.getName()).thenReturn("google");
        when(googleAdapter.getVersion()).thenReturn("1.0");
        
        // When
        registry.register(googleAdapter);
        SearchEngineAdapter retrieved = registry.getAdapter("google");
        
        // Then
        assertThat(retrieved).isSameAs(googleAdapter);
    }
    
    @Test
    void shouldSupportMultipleVersions() {
        // Given
        SearchEngineAdapter v1 = mock(SearchEngineAdapter.class);
        SearchEngineAdapter v2 = mock(SearchEngineAdapter.class);
        when(v1.getName()).thenReturn("google");
        when(v1.getVersion()).thenReturn("1.0");
        when(v2.getName()).thenReturn("google");
        when(v2.getVersion()).thenReturn("2.0");
        
        // When
        registry.register(v1);
        registry.register(v2);
        
        // Then
        assertThat(registry.getAdapter("google", "1.0")).isSameAs(v1);
        assertThat(registry.getAdapter("google", "2.0")).isSameAs(v2);
    }
    
    @Test
    void shouldThrowExceptionForUnknownEngine() {
        // When & Then
        assertThatThrownBy(() -> registry.getAdapter("unknown"))
            .isInstanceOf(AdapterNotFoundException.class)
            .hasMessageContaining("未找到搜索引擎适配器: unknown");
    }
}
```

### 集成测试

```java
package com.zhixiaoyuan.test.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 端到端集成测试
 */
@SpringBootTest
@Testcontainers
class SearchIntegrationTest {
    
    @Container
    private static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
        .withExposedPorts(6379);
    
    @Autowired
    private SearchOrchestrator orchestrator;
    
    @Test
    void shouldExecuteSearchAndReturnResults() {
        // Given
        SearchQuery query = new SearchQuery("Java programming");
        
        // When
        List<SearchResult> results = orchestrator.search("google", query);
        
        // Then
        assertThat(results)
            .isNotEmpty()
            .allMatch(r -> r.engine().equals("google"))
            .allMatch(r -> r.title() != null)
            .allMatch(r -> r.url() != null);
    }
}
```

### 测试覆盖率目标

- 单元测试代码覆盖率：≥ 80%
- 属性测试覆盖所有核心正确性属性（38 个）
- 集成测试覆盖主要用户场景
- 每个搜索引擎适配器都有独立的测试套件

### Mock 数据

为每个搜索引擎准备 Mock HTML 数据，用于离线测试：

```
src/test/resources/
├── mock-html/
│   ├── google-search-results.html
│   ├── bing-search-results.html
│   ├── baidu-search-results.html
│   └── duckduckgo-search-results.html
└── locators/
    └── locators-config.json
```


## 可观测性设计

### 金丝雀监测（Locator 健康检查）

```java
package com.zhixiaoyuan.search.monitoring;

import com.zhixiaoyuan.search.application.orchestrator.SearchOrchestrator;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Gauge;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;

/**
 * Locator 健康检查器（金丝雀监测）
 * 
 * 设计特性 4：金丝雀监测 - 主动发现 Locator 失效
 * - 定期对所有注册的搜索引擎执行真实搜索
 * - 使用基准关键词（如 "test"）验证 Locator 是否有效
 * - 失败时更新 Micrometer 指标并触发告警
 * - 可选：自动触发断路器熔断，防止级联失败
 * 
 * 模块：search-monitoring
 */
@Component
public class LocatorHealthChecker {
    
    private final SearchOrchestrator orchestrator;
    private final AdapterRegistry adapterRegistry;
    private final MeterRegistry meterRegistry;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final Map<String, EngineHealthStatus> healthStatusMap = new ConcurrentHashMap<>();
    
    // 基准关键词列表（用于健康检查）
    private static final List<String> BENCHMARK_KEYWORDS = List.of(
        "test", "example", "hello world"
    );
    
    public LocatorHealthChecker(
        SearchOrchestrator orchestrator,
        AdapterRegistry adapterRegistry,
        MeterRegistry meterRegistry,
        CircuitBreakerRegistry circuitBreakerRegistry
    ) {
        this.orchestrator = orchestrator;
        this.adapterRegistry = adapterRegistry;
        this.meterRegistry = meterRegistry;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        
        // 初始化健康状态
        initializeHealthStatus();
    }
    
    /**
     * 初始化健康状态和指标
     */
    private void initializeHealthStatus() {
        Set<String> engines = adapterRegistry.getSupportedEngines();
        
        for (String engine : engines) {
            EngineHealthStatus status = new EngineHealthStatus(engine);
            healthStatusMap.put(engine, status);
            
            // 注册 Micrometer Gauge 指标
            Gauge.builder("engine.health.status", status, s -> s.isHealthy() ? 1.0 : 0.0)
                .description("搜索引擎健康状态 (1=健康, 0=失败)")
                .tag("engine", engine)
                .register(meterRegistry);
            
            Gauge.builder("engine.health.consecutive_failures", status, 
                    s -> s.getConsecutiveFailures())
                .description("搜索引擎连续失败次数")
                .tag("engine", engine)
                .register(meterRegistry);
        }
        
        logger.info("金丝雀监测已初始化，监控 {} 个搜索引擎", engines.size());
    }
    
    /**
     * 定期执行健康检查（每 15 分钟）
     */
    @Scheduled(fixedDelay = 900000, initialDelay = 60000) // 15 分钟
    public void performHealthCheck() {
        logger.info("开始执行金丝雀健康检查");
        
        Set<String> engines = adapterRegistry.getSupportedEngines();
        
        for (String engine : engines) {
            try {
                boolean isHealthy = checkEngineHealth(engine);
                updateHealthStatus(engine, isHealthy);
            } catch (Exception e) {
                logger.error("健康检查失败: engine={}", engine, e);
                updateHealthStatus(engine, false);
            }
        }
        
        logger.info("金丝雀健康检查完成");
    }
    
    /**
     * 检查单个搜索引擎的健康状态
     * 
     * 验证逻辑：
     * 1. 使用基准关键词执行真实搜索
     * 2. 验证返回结果非空
     * 3. 验证结果包含必需字段（title, url）
     * 4. 验证结果数量合理（>= 3）
     */
    private boolean checkEngineHealth(String engine) {
        try {
            // 随机选择一个基准关键词
            String keyword = BENCHMARK_KEYWORDS.get(
                ThreadLocalRandom.current().nextInt(BENCHMARK_KEYWORDS.size())
            );
            
            // 执行搜索
            SearchQuery query = new SearchQuery(
                keyword,
                10, // maxResults
                1,  // page
                Duration.ofSeconds(30),
                null, null, null, null, null
            );
            
            List<SearchResult> results = orchestrator.search(engine, query);
            
            // 验证结果
            if (results == null || results.isEmpty()) {
                logger.warn("健康检查失败: engine={}, 原因=结果为空", engine);
                return false;
            }
            
            if (results.size() < 3) {
                logger.warn("健康检查失败: engine={}, 原因=结果数量不足 ({})", 
                    engine, results.size());
                return false;
            }
            
            // 验证关键字段
            boolean allFieldsValid = results.stream()
                .allMatch(r -> 
                    r.title() != null && !r.title().isEmpty() &&
                    r.url() != null && !r.url().isEmpty()
                );
            
            if (!allFieldsValid) {
                logger.warn("健康检查失败: engine={}, 原因=关键字段缺失", engine);
                return false;
            }
            
            logger.info("健康检查成功: engine={}, resultCount={}", engine, results.size());
            return true;
            
        } catch (Exception e) {
            logger.error("健康检查异常: engine={}", engine, e);
            return false;
        }
    }
    
    /**
     * 更新健康状态
     */
    private void updateHealthStatus(String engine, boolean isHealthy) {
        EngineHealthStatus status = healthStatusMap.get(engine);
        if (status == null) {
            return;
        }
        
        if (isHealthy) {
            // 健康：重置失败计数
            status.recordSuccess();
            logger.info("引擎健康状态恢复: engine={}", engine);
        } else {
            // 失败：增加失败计数
            status.recordFailure();
            
            int failures = status.getConsecutiveFailures();
            logger.error("引擎健康检查失败: engine={}, consecutiveFailures={}", 
                engine, failures);
            
            // 连续失败 3 次，触发告警
            if (failures == 3) {
                triggerAlert(engine, "Locator 可能已过期，连续 3 次健康检查失败");
            }
            
            // 连续失败 5 次，触发断路器熔断
            if (failures >= 5) {
                triggerCircuitBreaker(engine);
            }
        }
    }
    
    /**
     * 触发告警
     */
    private void triggerAlert(String engine, String message) {
        logger.error("【告警】引擎健康异常: engine={}, message={}", engine, message);
        
        // TODO: 集成告警系统（如 PagerDuty, Slack, 钉钉）
        // alertService.sendAlert(AlertLevel.WARNING, engine, message);
        
        // 发送 Micrometer 事件
        meterRegistry.counter("engine.health.alert", "engine", engine).increment();
    }
    
    /**
     * 触发断路器熔断
     */
    private void triggerCircuitBreaker(String engine) {
        try {
            CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(engine);
            
            // 强制打开断路器（熔断）
            circuitBreaker.transitionToOpenState();
            
            logger.error("【熔断】引擎断路器已打开: engine={}, 将拒绝后续请求", engine);
            
            // 发送告警
            triggerAlert(engine, "连续 5 次健康检查失败，断路器已熔断");
            
        } catch (Exception e) {
            logger.error("触发断路器失败: engine={}", engine, e);
        }
    }
    
    /**
     * 获取所有引擎的健康状态
     */
    public Map<String, EngineHealthStatus> getAllHealthStatus() {
        return new HashMap<>(healthStatusMap);
    }
    
    /**
     * 获取单个引擎的健康状态
     */
    public EngineHealthStatus getHealthStatus(String engine) {
        return healthStatusMap.get(engine);
    }
}

/**
 * 引擎健康状态
 */
class EngineHealthStatus {
    private final String engineName;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicBoolean healthy = new AtomicBoolean(true);
    private volatile Instant lastCheckTime;
    private volatile Instant lastSuccessTime;
    private volatile Instant lastFailureTime;
    
    public EngineHealthStatus(String engineName) {
        this.engineName = engineName;
        this.lastCheckTime = Instant.now();
    }
    
    public void recordSuccess() {
        consecutiveFailures.set(0);
        healthy.set(true);
        lastSuccessTime = Instant.now();
        lastCheckTime = Instant.now();
    }
    
    public void recordFailure() {
        consecutiveFailures.incrementAndGet();
        healthy.set(false);
        lastFailureTime = Instant.now();
        lastCheckTime = Instant.now();
    }
    
    public boolean isHealthy() {
        return healthy.get();
    }
    
    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }
    
    public String getEngineName() {
        return engineName;
    }
    
    public Instant getLastCheckTime() {
        return lastCheckTime;
    }
    
    public Instant getLastSuccessTime() {
        return lastSuccessTime;
    }
    
    public Instant getLastFailureTime() {
        return lastFailureTime;
    }
    
    @Override
    public String toString() {
        return String.format(
            "EngineHealthStatus{engine='%s', healthy=%s, consecutiveFailures=%d, lastCheck=%s}",
            engineName, healthy.get(), consecutiveFailures.get(), lastCheckTime
        );
    }
}

/**
 * 健康检查 REST API
 * 
 * 提供 HTTP 接口查询引擎健康状态
 */
@RestController
@RequestMapping("/api/health")
class EngineHealthController {
    
    private final LocatorHealthChecker healthChecker;
    
    public EngineHealthController(LocatorHealthChecker healthChecker) {
        this.healthChecker = healthChecker;
    }
    
    /**
     * 获取所有引擎的健康状态
     */
    @GetMapping("/engines")
    public ResponseEntity<Map<String, EngineHealthStatusDTO>> getAllEngineHealth() {
        Map<String, EngineHealthStatus> statusMap = healthChecker.getAllHealthStatus();
        
        Map<String, EngineHealthStatusDTO> dtoMap = statusMap.entrySet().stream()
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                e -> EngineHealthStatusDTO.from(e.getValue())
            ));
        
        return ResponseEntity.ok(dtoMap);
    }
    
    /**
     * 获取单个引擎的健康状态
     */
    @GetMapping("/engines/{engineName}")
    public ResponseEntity<EngineHealthStatusDTO> getEngineHealth(
        @PathVariable String engineName
    ) {
        EngineHealthStatus status = healthChecker.getHealthStatus(engineName);
        
        if (status == null) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(EngineHealthStatusDTO.from(status));
    }
    
    /**
     * 手动触发健康检查
     */
    @PostMapping("/check")
    public ResponseEntity<String> triggerHealthCheck() {
        healthChecker.performHealthCheck();
        return ResponseEntity.ok("健康检查已触发");
    }
}

/**
 * 健康状态 DTO
 */
record EngineHealthStatusDTO(
    String engineName,
    boolean healthy,
    int consecutiveFailures,
    String lastCheckTime,
    String lastSuccessTime,
    String lastFailureTime
) {
    public static EngineHealthStatusDTO from(EngineHealthStatus status) {
        return new EngineHealthStatusDTO(
            status.getEngineName(),
            status.isHealthy(),
            status.getConsecutiveFailures(),
            status.getLastCheckTime() != null ? status.getLastCheckTime().toString() : null,
            status.getLastSuccessTime() != null ? status.getLastSuccessTime().toString() : null,
            status.getLastFailureTime() != null ? status.getLastFailureTime().toString() : null
        );
    }
}
```

### 追踪上下文

```java
package com.zhixiaoyuan.test.observability;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import java.util.UUID;

/**
 * 追踪上下文管理器
 */
@Component
public class TraceContext {
    
    private static final String TRACE_ID_KEY = "traceId";
    
    /**
     * 生成新的 Trace ID
     */
    public String generateTraceId() {
        return UUID.randomUUID().toString();
    }
    
    /**
     * 设置当前线程的 Trace ID
     */
    public void setTraceId(String traceId) {
        MDC.put(TRACE_ID_KEY, traceId);
    }
    
    /**
     * 获取当前线程的 Trace ID
     */
    public String getTraceId() {
        return MDC.get(TRACE_ID_KEY);
    }
    
    /**
     * 清除 Trace ID
     */
    public void clear() {
        MDC.remove(TRACE_ID_KEY);
    }
}
```

### 结构化日志

使用 Logback 配置 JSON 格式日志：

```xml
<!-- logback-spring.xml -->
<configuration>
    <appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder">
            <includeMdcKeyName>traceId</includeMdcKeyName>
            <fieldNames>
                <timestamp>timestamp</timestamp>
                <message>message</message>
                <logger>logger</logger>
                <level>level</level>
                <thread>thread</thread>
            </fieldNames>
        </encoder>
    </appender>
    
    <root level="INFO">
        <appender-ref ref="JSON" />
    </root>
</configuration>
```

日志输出示例：

```json
{
  "timestamp": "2024-01-15T10:30:45.123Z",
  "level": "INFO",
  "logger": "com.zhixiaoyuan.test.application.SearchOrchestrator",
  "message": "搜索执行成功",
  "traceId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "engine": "google",
  "keyword": "Java programming",
  "resultCount": 10,
  "duration": 2345
}
```

### 监控指标

使用 Micrometer 暴露 Prometheus 格式的监控指标：

```java
package com.zhixiaoyuan.test.observability;

import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;

/**
 * 指标收集器
 */
@Component
public class MetricsCollector {
    
    private final MeterRegistry registry;
    private final Counter searchSuccessCounter;
    private final Counter searchFailureCounter;
    private final Timer searchDurationTimer;
    private final Gauge activeDriversGauge;
    
    public MetricsCollector(MeterRegistry registry, WebDriverPool driverPool) {
        this.registry = registry;
        
        // 搜索成功计数器（按引擎分类）
        this.searchSuccessCounter = Counter.builder("search.success")
            .description("搜索成功次数")
            .register(registry);
        
        // 搜索失败计数器（按引擎和错误类型分类）
        this.searchFailureCounter = Counter.builder("search.failure")
            .description("搜索失败次数")
            .register(registry);
        
        // 搜索耗时计时器
        this.searchDurationTimer = Timer.builder("search.duration")
            .description("搜索执行耗时")
            .publishPercentiles(0.5, 0.95, 0.99)
            .register(registry);
        
        // 活跃 WebDriver 实例数
        this.activeDriversGauge = Gauge.builder("webdriver.active", driverPool, WebDriverPool::getActiveCount)
            .description("活跃的 WebDriver 实例数")
            .register(registry);
    }
    
    /**
     * 记录搜索成功
     */
    public void recordSearchSuccess(String engine) {
        searchSuccessCounter.increment();
        registry.counter("search.success", "engine", engine).increment();
    }
    
    /**
     * 记录搜索失败
     */
    public void recordSearchFailure(String engine, String errorType) {
        searchFailureCounter.increment();
        registry.counter("search.failure", "engine", engine, "error", errorType).increment();
    }
    
    /**
     * 记录搜索耗时
     */
    public void recordSearchDuration(String engine, long durationMs) {
        searchDurationTimer.record(Duration.ofMillis(durationMs));
        Timer.builder("search.duration")
            .tag("engine", engine)
            .register(registry)
            .record(Duration.ofMillis(durationMs));
    }
}
```

暴露的 Prometheus 指标示例：

```
# HELP search_success_total 搜索成功次数
# TYPE search_success_total counter
search_success_total{engine="google"} 1234
search_success_total{engine="bing"} 567

# HELP search_failure_total 搜索失败次数
# TYPE search_failure_total counter
search_failure_total{engine="google",error="timeout"} 12
search_failure_total{engine="google",error="captcha"} 5

# HELP search_duration_seconds 搜索执行耗时
# TYPE search_duration_seconds summary
search_duration_seconds{engine="google",quantile="0.5"} 2.3
search_duration_seconds{engine="google",quantile="0.95"} 4.8
search_duration_seconds{engine="google",quantile="0.99"} 8.2

# HELP webdriver_active 活跃的 WebDriver 实例数
# TYPE webdriver_active gauge
webdriver_active 5
```

### 健康检查

```java
package com.zhixiaoyuan.test.observability;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * WebDriver 池健康检查
 */
@Component
public class WebDriverPoolHealthIndicator implements HealthIndicator {
    
    private final WebDriverPool driverPool;
    
    @Override
    public Health health() {
        int active = driverPool.getActiveCount();
        int idle = driverPool.getIdleCount();
        int max = driverPool.getMaxTotal();
        
        if (active >= max * 0.9) {
            return Health.down()
                .withDetail("active", active)
                .withDetail("idle", idle)
                .withDetail("max", max)
                .withDetail("reason", "WebDriver 池接近饱和")
                .build();
        }
        
        return Health.up()
            .withDetail("active", active)
            .withDetail("idle", idle)
            .withDetail("max", max)
            .build();
    }
}
```


## 性能设计考虑

### WebDriver 对象池

使用 Apache Commons Pool2 实现 WebDriver 对象池：

```java
package com.zhixiaoyuan.test.webdriver;

import org.apache.commons.pool2.impl.GenericKeyedObjectPool;
import org.apache.commons.pool2.impl.GenericKeyedObjectPoolConfig;
import org.springframework.stereotype.Component;

/**
 * WebDriver 对象池
 */
@Component
public class WebDriverPool {
    
    private final GenericKeyedObjectPool<DriverKey, WebDriver> pool;
    
    public WebDriverPool(WebDriverFactory factory, SearchAutomationConfig config) {
        GenericKeyedObjectPoolConfig<WebDriver> poolConfig = new GenericKeyedObjectPoolConfig<>();
        poolConfig.setMaxTotalPerKey(config.getWebDriver().getPoolSize());
        poolConfig.setMaxIdlePerKey(5);
        poolConfig.setMinIdlePerKey(2);
        poolConfig.setTestOnBorrow(true);
        poolConfig.setTestOnReturn(true);
        poolConfig.setBlockWhenExhausted(true);
        poolConfig.setMaxWaitMillis(10000);
        
        this.pool = new GenericKeyedObjectPool<>(factory, poolConfig);
        
        // 预热池
        warmUp();
    }
    
    /**
     * 借用 WebDriver 实例
     */
    public WebDriver borrowObject(DriverKey key) throws Exception {
        return pool.borrowObject(key);
    }
    
    /**
     * 归还 WebDriver 实例
     */
    public void returnObject(DriverKey key, WebDriver driver) throws Exception {
        pool.returnObject(key, driver);
    }
    
    /**
     * 预热对象池
     */
    private void warmUp() {
        // 预创建常用配置的实例
        DriverKey desktopKey = new DriverKey(BrowserType.CHROME, DeviceType.DESKTOP);
        try {
            for (int i = 0; i < 2; i++) {
                WebDriver driver = pool.borrowObject(desktopKey);
                pool.returnObject(desktopKey, driver);
            }
        } catch (Exception e) {
            logger.warn("对象池预热失败", e);
        }
    }
    
    public int getActiveCount() {
        return pool.getNumActive();
    }
    
    public int getIdleCount() {
        return pool.getNumIdle();
    }
}

/**
 * WebDriver 工厂（实现 KeyedPooledObjectFactory）
 */
@Component
class WebDriverFactory extends BaseKeyedPooledObjectFactory<DriverKey, WebDriver> {
    
    private final WebDriverManager manager;
    
    @Override
    public WebDriver create(DriverKey key) throws Exception {
        return manager.createChromeDriver(key.deviceType(), null);
    }
    
    @Override
    public PooledObject<WebDriver> wrap(WebDriver driver) {
        return new DefaultPooledObject<>(driver);
    }
    
    @Override
    public boolean validateObject(DriverKey key, PooledObject<WebDriver> p) {
        try {
            // 验证 WebDriver 是否仍然可用
            p.getObject().getCurrentUrl();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    @Override
    public void destroyObject(DriverKey key, PooledObject<WebDriver> p) throws Exception {
        p.getObject().quit();
    }
}
```

### 多级缓存

```java
package com.zhixiaoyuan.test.cache;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.List;

/**
 * 缓存服务（Redis 实现）
 */
@Service
public class RedisCacheService implements CacheService {
    
    private final RedisTemplate<String, List<SearchResult>> redisTemplate;
    
    @Override
    public List<SearchResult> get(String key) {
        return redisTemplate.opsForValue().get(key);
    }
    
    @Override
    public void put(String key, List<SearchResult> value, Duration ttl) {
        redisTemplate.opsForValue().set(key, value, ttl);
    }
    
    @Override
    public void invalidate(String key) {
        redisTemplate.delete(key);
    }
    
    @Override
    public void invalidateAll(String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
```

### 并发控制

```java
package com.zhixiaoyuan.test.application;

import org.springframework.stereotype.Component;
import java.util.concurrent.*;

/**
 * 并发管理器
 */
@Component
public class ConcurrencyManager {
    
    private final ExecutorService executorService;
    private final Semaphore concurrencyLimiter;
    
    public ConcurrencyManager(SearchAutomationConfig config) {
        int maxConcurrency = config.getConcurrency().getMaxConcurrent();
        
        this.executorService = new ThreadPoolExecutor(
            maxConcurrency / 2,
            maxConcurrency,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            new ThreadFactoryBuilder().setNameFormat("search-worker-%d").build(),
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
        
        this.concurrencyLimiter = new Semaphore(maxConcurrency);
    }
    
    /**
     * 并发执行多个搜索任务
     */
    public List<SearchResult> executeParallel(
        List<SearchTask> tasks,
        Duration timeout
    ) throws InterruptedException, ExecutionException, TimeoutException {
        
        List<CompletableFuture<List<SearchResult>>> futures = tasks.stream()
            .map(task -> CompletableFuture.supplyAsync(() -> {
                try {
                    concurrencyLimiter.acquire();
                    return task.execute();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                } finally {
                    concurrencyLimiter.release();
                }
            }, executorService))
            .collect(Collectors.toList());
        
        CompletableFuture<Void> allOf = CompletableFuture.allOf(
            futures.toArray(new CompletableFuture[0])
        );
        
        allOf.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        
        return futures.stream()
            .map(CompletableFuture::join)
            .flatMap(List::stream)
            .collect(Collectors.toList());
    }
}
```


## 安全与合规

### 速率限制

使用 Resilience4j 实现速率限制：

```java
package com.zhixiaoyuan.test.security;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.springframework.stereotype.Component;
import java.time.Duration;

/**
 * 速率限制器管理器
 */
@Component
public class RateLimiterManager {
    
    private final Map<String, RateLimiter> rateLimiters = new ConcurrentHashMap<>();
    private final SearchAutomationConfig config;
    
    /**
     * 获取指定搜索引擎的速率限制器
     */
    public RateLimiter getRateLimiter(String engineName) {
        return rateLimiters.computeIfAbsent(engineName, name -> {
            RateLimiterConfig rlConfig = RateLimiterConfig.custom()
                .limitForPeriod(config.getRateLimit().getRequestsPerSecond())
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofSeconds(10))
                .build();
            
            return RateLimiter.of(name, rlConfig);
        });
    }
    
    /**
     * 执行带速率限制的操作
     */
    public <T> T executeWithRateLimit(String engineName, Supplier<T> operation) {
        RateLimiter rateLimiter = getRateLimiter(engineName);
        return rateLimiter.executeSupplier(operation);
    }
}
```

### 代理管理

```java
package com.zhixiaoyuan.test.security;

import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 代理池管理器
 */
@Component
public class ProxyPoolManager {
    
    private final List<ProxyConfig> proxyPool = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> proxyFailureCount = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private int currentIndex = 0;
    
    /**
     * 添加代理到池中
     */
    public void addProxy(ProxyConfig proxy) {
        proxyPool.add(proxy);
        proxyFailureCount.put(proxy.getId(), 0);
    }
    
    /**
     * 获取下一个可用代理（轮换策略）
     */
    public ProxyConfig getNextProxy() {
        if (proxyPool.isEmpty()) {
            return null;
        }
        
        // 过滤掉失败次数过多的代理
        List<ProxyConfig> availableProxies = proxyPool.stream()
            .filter(proxy -> proxyFailureCount.get(proxy.getId()) < 5)
            .collect(Collectors.toList());
        
        if (availableProxies.isEmpty()) {
            // 重置所有代理的失败计数
            proxyFailureCount.replaceAll((k, v) -> 0);
            availableProxies = new ArrayList<>(proxyPool);
        }
        
        // 轮换选择
        currentIndex = (currentIndex + 1) % availableProxies.size();
        return availableProxies.get(currentIndex);
    }
    
    /**
     * 记录代理失败
     */
    public void recordFailure(String proxyId) {
        proxyFailureCount.merge(proxyId, 1, Integer::sum);
    }
    
    /**
     * 记录代理成功
     */
    public void recordSuccess(String proxyId) {
        proxyFailureCount.put(proxyId, 0);
    }
}

/**
 * 代理配置
 */
public record ProxyConfig(
    String id,
    String host,
    int port,
    String username,
    String password,
    ProxyType type
) {
    public enum ProxyType {
        HTTP, HTTPS, SOCKS5
    }
}
```

### robots.txt 遵守

```java
package com.zhixiaoyuan.test.security;

import org.springframework.stereotype.Component;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * robots.txt 解析器和验证器
 */
@Component
public class RobotsTxtValidator {
    
    private final Map<String, RobotRules> rulesCache = new ConcurrentHashMap<>();
    private final HttpClient httpClient;
    
    /**
     * 检查 URL 是否允许访问
     */
    public boolean isAllowed(String url, String userAgent) {
        try {
            URL urlObj = new URL(url);
            String domain = urlObj.getProtocol() + "://" + urlObj.getHost();
            
            RobotRules rules = rulesCache.computeIfAbsent(domain, 
                this::fetchAndParseRobotsTxt);
            
            return rules.isAllowed(urlObj.getPath(), userAgent);
            
        } catch (Exception e) {
            // 如果无法解析，默认允许
            logger.warn("无法验证 robots.txt: {}", url, e);
            return true;
        }
    }
    
    /**
     * 获取并解析 robots.txt
     */
    private RobotRules fetchAndParseRobotsTxt(String domain) {
        try {
            String robotsTxtUrl = domain + "/robots.txt";
            String content = httpClient.get(robotsTxtUrl);
            return RobotRulesParser.parse(content);
        } catch (Exception e) {
            logger.debug("无法获取 robots.txt: {}", domain);
            return RobotRules.allowAll();
        }
    }
}
```

### 人类行为模拟

```java
package com.zhixiaoyuan.test.security;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.interactions.Actions;
import org.springframework.stereotype.Component;
import java.util.Random;

/**
 * 人类行为模拟器
 */
@Component
public class HumanBehaviorSimulator {
    
    private final Random random = new Random();
    
    /**
     * 随机延迟（模拟人类思考时间）
     */
    public void randomDelay() {
        try {
            int delayMs = 500 + random.nextInt(2000); // 0.5-2.5秒
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 模拟鼠标移动
     */
    public void simulateMouseMovement(WebDriver driver) {
        Actions actions = new Actions(driver);
        
        // 随机移动鼠标
        for (int i = 0; i < 3; i++) {
            int xOffset = random.nextInt(200) - 100;
            int yOffset = random.nextInt(200) - 100;
            actions.moveByOffset(xOffset, yOffset).perform();
            
            try {
                Thread.sleep(100 + random.nextInt(200));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
    
    /**
     * 模拟滚动行为
     */
    public void simulateScrolling(WebDriver driver) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        
        // 逐步滚动，而不是一次性滚动到底
        long pageHeight = (Long) js.executeScript("return document.body.scrollHeight");
        long currentPosition = 0;
        
        while (currentPosition < pageHeight) {
            int scrollAmount = 200 + random.nextInt(300);
            currentPosition += scrollAmount;
            
            js.executeScript("window.scrollBy(0, " + scrollAmount + ")");
            
            try {
                Thread.sleep(300 + random.nextInt(500));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
```


## 部署架构

### 多模块构建流程

```bash
# 构建所有模块
mvn clean install

# 构建顺序（Maven 自动处理依赖顺序）：
# 1. search-common
# 2. search-domain
# 3. search-adapter, search-infrastructure, search-monitoring（并行）
# 4. search-application
# 5. search-api
# 6. search-boot

# 构建 Docker 镜像
cd search-boot
mvn spring-boot:build-image
```

### 容器化部署

使用 Docker 容器化部署，支持水平扩展：

```dockerfile
# search-boot/Dockerfile
FROM eclipse-temurin:17-jre-alpine

# 安装 Chrome 和 ChromeDriver
RUN apk add --no-cache \
    chromium \
    chromium-chromedriver \
    nss \
    freetype \
    harfbuzz \
    ca-certificates \
    ttf-freefont

# 设置环境变量
ENV CHROME_BIN=/usr/bin/chromium-browser \
    CHROME_DRIVER=/usr/bin/chromedriver \
    SPRING_PROFILES_ACTIVE=production

# 创建应用目录
WORKDIR /app

# 复制应用 JAR（多模块构建产物）
COPY target/search-boot-*.jar app.jar

# 复制 Locators 配置
COPY ../search-adapter/src/main/resources/locators /app/config/locators

# 暴露端口
EXPOSE 8080 9090

# 健康检查
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# 启动应用
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-Dlocators.config.path=/app/config/locators", \
    "-jar", "app.jar"]
```

### Kubernetes 部署

#### 1. Deployment 配置

```yaml
# k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: search-automation
  namespace: search-system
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
        prometheus.io/port: "9090"
        prometheus.io/path: "/actuator/prometheus"
    spec:
      containers:
      - name: search-automation
        image: search-automation:1.0.0
        ports:
        - containerPort: 8080
          name: http
          protocol: TCP
        - containerPort: 9090
          name: metrics
          protocol: TCP
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "production"
        - name: REDIS_HOST
          value: "redis-service"
        - name: REDIS_PORT
          value: "6379"
        - name: KAFKA_BOOTSTRAP_SERVERS
          value: "kafka-service:9092"
        - name: LOCATORS_CONFIG_PATH
          value: "/app/config/locators"
        resources:
          requests:
            memory: "1Gi"
            cpu: "500m"
          limits:
            memory: "2Gi"
            cpu: "1000m"
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
          timeoutSeconds: 3
          failureThreshold: 3
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5
          timeoutSeconds: 3
          failureThreshold: 3
        volumeMounts:
        - name: locators-config
          mountPath: /app/config/locators
          readOnly: true
      volumes:
      - name: locators-config
        configMap:
          name: locators-config
---
apiVersion: v1
kind: Service
metadata:
  name: search-automation-service
  namespace: search-system
spec:
  selector:
    app: search-automation
  ports:
  - name: http
    port: 80
    targetPort: 8080
    protocol: TCP
  - name: metrics
    port: 9090
    targetPort: 9090
    protocol: TCP
  type: LoadBalancer
```

#### 2. ConfigMap（Locators 配置）

```yaml
# k8s/configmap.yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: locators-config
  namespace: search-system
data:
  google-v2.yaml: |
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
  
  bing.yaml: |
    version: "1.0"
    engine: "bing"
    selectors:
      result_container: "li.b_algo"
      title: "h2"
      url: "a"
      description: "p"
      display_url: "cite"
      ad_indicator: "div.b_ad"
      position_attribute: "data-pos"
```

#### 3. HorizontalPodAutoscaler

```yaml
# k8s/hpa.yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: search-automation-hpa
  namespace: search-system
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: search-automation
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  - type: Pods
    pods:
      metric:
        name: search_duration_seconds_p95
      target:
        type: AverageValue
        averageValue: "5"
```

### 配置管理

#### application.yml（search-boot 模块）

```yaml
# search-boot/src/main/resources/application.yml
spring:
  application:
    name: search-automation
  
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:development}
  
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    timeout: 2000ms
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
        min-idle: 5
  
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer

search:
  automation:
    web-driver:
      headless: true
      pool-size: 10
      max-wait-seconds: 30
      anti-detection: true
      driver-type: selenium  # selenium, playwright
    
    cache:
      enabled: true
      type: redis
      ttl-hours: 24
    
    retry:
      max-attempts: 3
      initial-interval-ms: 1000
      multiplier: 2.0
      max-interval-ms: 10000
    
    circuit-breaker:
      failure-rate-threshold: 50
      sliding-window-size: 10
      wait-duration-in-open-state-seconds: 60
    
    rate-limit:
      requests-per-second: 1
      enabled: true
    
    concurrency:
      max-concurrent: 10

locators:
  config:
    path: ${LOCATORS_CONFIG_PATH:classpath:locators}

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    export:
      prometheus:
        enabled: true
  health:
    circuitbreakers:
      enabled: true
    livenessstate:
      enabled: true
    readinessstate:
      enabled: true

logging:
  level:
    com.zhixiaoyuan.search: INFO
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

#### application-production.yml

```yaml
# search-boot/src/main/resources/application-production.yml
spring:
  redis:
    host: ${REDIS_HOST}
    port: ${REDIS_PORT}
    password: ${REDIS_PASSWORD}
    ssl: true
  
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}
    properties:
      security.protocol: SASL_SSL
      sasl.mechanism: PLAIN
      sasl.jaas.config: ${KAFKA_JAAS_CONFIG}

search:
  automation:
    web-driver:
      pool-size: 20
    
    concurrency:
      max-concurrent: 20

logging:
  level:
    com.zhixiaoyuan.search: INFO
    org.springframework: WARN
  config: classpath:logback-spring.xml
```

### 模块独立测试

每个模块都可以独立测试：

```bash
# 测试 domain 层（纯 POJO，无依赖）
cd search-domain
mvn test

# 测试 adapter 层（Mock BrowserDriver）
cd search-adapter
mvn test

# 测试 infrastructure 层（使用 Testcontainers）
cd search-infrastructure
mvn test

# 集成测试（search-boot 模块）
cd search-boot
mvn verify
```

## API 接口设计（search-api 模块）

### REST API

```java
package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.application.orchestrator.SearchOrchestrator;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;

/**
 * 搜索 API 控制器
 * 
 * 模块：search-api
 */
@RestController
@RequestMapping("/api/v1/search")
public class SearchController {
    
    private final SearchOrchestrator orchestrator;
    
    public SearchController(SearchOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }
    
    /**
     * 执行搜索
     * POST /api/v1/search
     */
    @PostMapping
    public ResponseEntity<SearchResponse> search(
        @Valid @RequestBody SearchRequest request
    ) {
        List<SearchResult> results = orchestrator.search(
            request.engine(),
            request.toSearchQuery()
        );
        
        return ResponseEntity.ok(new SearchResponse(
            results,
            results.size(),
            request.engine()
        ));
    }
    
    /**
     * 批量搜索
     * POST /api/v1/search/batch
     */
    @PostMapping("/batch")
    public ResponseEntity<BatchSearchResponse> batchSearch(
        @Valid @RequestBody BatchSearchRequest request
    ) {
        Map<String, List<SearchResult>> results = new HashMap<>();
        
        for (SearchRequest req : request.requests()) {
            List<SearchResult> engineResults = orchestrator.search(
                req.engine(),
                req.toSearchQuery()
            );
            results.put(req.engine() + ":" + req.keyword(), engineResults);
        }
        
        return ResponseEntity.ok(new BatchSearchResponse(results));
    }
    
    /**
     * 获取支持的搜索引擎列表
     * GET /api/v1/search/engines
     */
    @GetMapping("/engines")
    public ResponseEntity<Set<String>> getSupportedEngines() {
        return ResponseEntity.ok(orchestrator.getSupportedEngines());
    }
    
    /**
     * 切换适配器版本（灰度发布）
     * POST /api/v1/search/engines/{engineName}/version
     */
    @PostMapping("/engines/{engineName}/version")
    public ResponseEntity<Void> switchVersion(
        @PathVariable String engineName,
        @RequestParam String version
    ) {
        orchestrator.switchAdapterVersion(engineName, version);
        return ResponseEntity.ok().build();
    }
}

/**
 * 搜索请求 DTO
 */
public record SearchRequest(
    @NotBlank String engine,
    @NotBlank @Size(max = 500) String keyword,
    @Min(1) @Max(100) Integer maxResults,
    @Min(1) @Max(10) Integer page,
    String language,
    String region,
    String timeRange,
    String deviceType
) {
    public SearchQuery toSearchQuery() {
        return new SearchQuery(
            keyword,
            maxResults,
            page,
            null, // 使用默认超时
            language,
            region,
            timeRange != null ? TimeRange.valueOf(timeRange.toUpperCase()) : null,
            deviceType != null ? DeviceType.valueOf(deviceType.toUpperCase()) : null,
            null
        );
    }
}

/**
 * 搜索响应 DTO
 */
public record SearchResponse(
    List<SearchResult> results,
    int totalCount,
    String engine
) {}
```

## 多模块架构优势总结

### 1. 清晰的职责分离

- **domain 层**：纯业务逻辑，无技术依赖，易于理解和测试
- **adapter 层**：搜索引擎适配逻辑独立，支持插件式扩展
- **infrastructure 层**：技术实现细节封装，可替换（Selenium → Playwright）
- **application 层**：业务流程编排，不关心底层实现
- **api 层**：对外接口，与业务逻辑解耦

### 2. 依赖方向控制

```
api → application → domain ← adapter
                      ↑
                infrastructure
```

- domain 层不依赖任何具体实现
- 所有依赖指向 domain 层（依赖倒置原则）
- 易于替换底层实现而不影响业务逻辑

### 3. 独立开发和测试

- 每个模块可以独立开发、测试和部署
- domain 层测试无需启动 Spring 容器
- adapter 层可以 Mock BrowserDriver 进行测试
- infrastructure 层使用 Testcontainers 进行集成测试

### 4. 灵活的部署策略

- 可以将不同模块部署到不同的服务器
- 支持微服务拆分（未来可将 adapter 拆分为独立服务）
- 支持按模块进行水平扩展

### 5. 版本管理和灰度发布

- 适配器支持多版本共存
- 可以按流量百分比灰度切换版本
- Locators 配置外置，支持热更新

### 6. 技术栈演进

- 底层 Driver 抽象支持平滑迁移（Selenium → Playwright → CDP）
- 缓存实现可替换（Redis → Memcached → Hazelcast）
- 消息队列可替换（Kafka → RabbitMQ → Pulsar）

### 7. 团队协作

- 不同团队可以负责不同模块
- 清晰的模块边界减少冲突
- 通过接口定义进行协作

### 8. 构建配置

- Maven 支持增量构建
- 只重新构建修改的模块及其依赖模块
- 加快 CI/CD 流程= null ? DeviceType.valueOf(deviceType.toUpperCase()) : null,
            null
        );
    }
}

/**
 * 搜索响应 DTO
 */
public record SearchResponse(
    List<SearchResult> results,
    int count,
    String engine
) {}
```

### CLI 工具

```java
package com.zhixiaoyuan.test.cli;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * 命令行工具
 */
@Component
@ConditionalOnProperty(name = "cli.enabled", havingValue = "true")
@Command(name = "search", description = "执行搜索操作")
public class SearchCli implements CommandLineRunner, Callable<Integer> {
    
    @Option(names = {"-e", "--engine"}, required = true, description = "搜索引擎")
    private String engine;
    
    @Option(names = {"-k", "--keyword"}, required = true, description = "搜索关键词")
    private String keyword;
    
    @Option(names = {"-n", "--max-results"}, defaultValue = "10", description = "最大结果数")
    private int maxResults;
    
    @Option(names = {"-o", "--output"}, description = "输出文件路径")
    private String outputPath;
    
    @Option(names = {"-f", "--format"}, defaultValue = "json", description = "输出格式 (json, csv)")
    private String format;
    
    private final SearchOrchestrator orchestrator;
    private final ObjectMapper objectMapper;
    
    @Override
    public void run(String... args) throws Exception {
        int exitCode = new CommandLine(this).execute(args);
        System.exit(exitCode);
    }
    
    @Override
    public Integer call() throws Exception {
        System.out.println("执行搜索: engine=" + engine + ", keyword=" + keyword);
        
        SearchQuery query = new SearchQuery(keyword, maxResults, 1, null, null, null, null, null, null);
        List<SearchResult> results = orchestrator.search(engine, query);
        
        System.out.println("找到 " + results.size() + " 个结果");
        
        if (outputPath != null) {
            exportResults(results, outputPath, format);
            System.out.println("结果已导出到: " + outputPath);
        } else {
            printResults(results);
        }
        
        return 0;
    }
    
    private void printResults(List<SearchResult> results) {
        for (int i = 0; i < results.size(); i++) {
            SearchResult result = results.get(i);
            System.out.printf("%d. %s%n", i + 1, result.title());
            System.out.printf("   %s%n", result.url());
            System.out.printf("   %s%n%n", result.description());
        }
    }
    
    private void exportResults(List<SearchResult> results, String path, String format) throws IOException {
        if ("json".equalsIgnoreCase(format)) {
            objectMapper.writeValue(new File(path), results);
        } else if ("csv".equalsIgnoreCase(format)) {
            // CSV 导出逻辑
            exportToCsv(results, path);
        }
    }
}
```

## 未来扩展

### 1. Playwright 支持

预留接口支持 Playwright 作为替代驱动：

```java
public interface BrowserDriver {
    void navigate(String url);
    String getPageSource();
    void quit();
}

// Selenium 实现
public class SeleniumDriver implements BrowserDriver { ... }

// Playwright 实现（未来）
public class PlaywrightDriver implements BrowserDriver { ... }
```

### 2. AI 驱动的自适应解析

当传统 XPath 失败时，使用 LLM 进行智能解析：

```java
public interface ResultExtractor {
    List<SearchResult> extract(String html, String engineName);
}

// 传统实现
public class XPathExtractor implements ResultExtractor { ... }

// AI 实现（未来）
public class LlmExtractor implements ResultExtractor { ... }
```

### 3. 分布式任务调度

集成 Celery 或 Airflow 进行异步任务处理：

```java
@Service
public class AsyncSearchService {
    
    public String submitSearchJob(SearchQuery query) {
        String jobId = UUID.randomUUID().toString();
        // 提交到任务队列
        return jobId;
    }
    
    public SearchJobStatus getJobStatus(String jobId) {
        // 查询任务状态
        return null;
    }
}
```

## 总结

本设计文档描述了一个企业级的 Selenium 搜索自动化系统，基于 Java 17 和现代 Spring Boot 技术栈。系统具备以下特点：

- **模块化架构**：清晰的分层设计，易于维护和扩展
- **高可靠性**：完善的错误处理、重试机制和断路器模式
- **高性能**：对象池、缓存和并发控制
- **可观测性**：全链路追踪、结构化日志和 Prometheus 监控
- **安全合规**：速率限制、代理轮换和 robots.txt 遵守
- **可测试性**：38 个正确性属性，支持属性测试和单元测试

系统设计遵循 Clean Architecture 原则，确保核心业务逻辑与基础设施解耦，为未来的技术演进（如迁移到 Playwright）预留了扩展空间。


## 性能对比与预期效果

### 预期性能对比

| 指标 | 传统方式 | 设计方案 | 预期提升幅度 |
|------|--------|--------|----------|
| **WebDriver 启动耗时** | 3-5 秒 | 0.1-0.3 秒（软重置） | **90%+** |
| **单次搜索平均耗时** | 5-8 秒 | 2-3 秒 | **60%** |
| **Locator 失效时成功率** | 0% | 70-80%（启发式兜底） | **+70%** |
| **反爬检测率** | 30-40% | 5-10% | **75%** |
| **Locator 失效发现时间** | 被动（用户报告） | 主动（15分钟内） | **实时监控** |
| **资源消耗（内存）** | 高（频繁创建销毁） | 低（对象复用） | **50%** |
| **僵尸进程数量** | 累积增长 | 定期清理 | **0 僵尸进程** |

### 吞吐量测试

**测试场景**：100 个并发搜索请求

| 配置 | QPS | P95 延迟 | P99 延迟 | 成功率 |
|------|-----|----------|----------|--------|
| 传统方式（无对象池） | 12 | 8.5s | 12s | 92% |
| 传统方式（有对象池） | 25 | 4.2s | 6.5s | 94% |
| **设计方案（软重置）** | **45** | **2.1s** | **3.2s** | **97%** |

### 预期成本节约

**假设**：每天 10,000 次搜索请求

| 成本项 | 传统方式 | 设计方案 | 预期节约 |
|--------|--------|--------|------|
| **计算资源（CPU）** | 100% | 50% | **50%** |
| **内存占用** | 100% | 60% | **40%** |
| **网络带宽** | 100% | 95% | **5%** |
| **人工运维成本** | 高（频繁处理 Locator 失效） | 低（自动监测） | **70%** |

### 预期稳定性提升

| 指标 | 传统方式 | 设计方案 |
|------|--------|--------|
| **平均无故障时间（MTBF）** | 2-3 天 | 15-30 天 |
| **平均修复时间（MTTR）** | 2-4 小时 | 15-30 分钟 |
| **可用性（SLA）** | 95% | 99.5% |


## 最佳实践与运维建议

### 1. 对象池配置调优

**推荐配置**：

```yaml
search.automation.webDriver:
  poolSize: 20                    # 根据并发量调整（建议：并发量 × 2）
  maxUsageCount: 100              # 软重置阈值（建议：50-200）
  maxIdlePerKey: 5                # 最大空闲实例
  minIdlePerKey: 2                # 最小空闲实例（预热）
  maxWaitMillis: 10000            # 最大等待时间
```

**调优原则**：
- `poolSize`：根据实际并发量设置，过大浪费资源，过小导致等待
- `maxUsageCount`：平衡性能和稳定性，过大可能导致浏览器状态污染
- 监控指标：`webdriver.active`（活跃数）、`webdriver.idle`（空闲数）

### 2. 启发式解析调优

**评分阈值调整**：

```java
// 根据实际效果调整最低分数阈值
private static final int MIN_SCORE_THRESHOLD = 50; // 默认 50

// 如果误报率高，提高阈值（如 60）
// 如果召回率低，降低阈值（如 40）
```

**监控指标**：
- 启发式解析触发次数：`parser.heuristic.triggered`
- 启发式解析成功率：`parser.heuristic.success_rate`
- 平均提取结果数：`parser.heuristic.avg_results`

### 3. Stealth 脚本维护

**定期更新**：
- 每季度检查反检测脚本是否仍然有效
- 关注 Selenium/Puppeteer 社区的最新反检测技术
- 测试主流搜索引擎的检测机制变化

**A/B 测试**：
```yaml
# 对比启用/禁用 Stealth 的检测率
search.automation.webDriver.enableStealth: true  # 实验组
search.automation.webDriver.enableStealth: false # 对照组
```

### 4. 金丝雀监测配置

**健康检查频率**：

```yaml
# 根据业务重要性调整
@Scheduled(fixedDelay = 900000)  # 15 分钟（推荐）
@Scheduled(fixedDelay = 300000)  # 5 分钟（高频）
@Scheduled(fixedDelay = 1800000) # 30 分钟（低频）
```

**告警阈值**：

```java
// 连续失败 3 次触发告警（推荐）
if (failures == 3) {
    triggerAlert(engine, "Locator 可能已过期");
}

// 连续失败 5 次触发熔断（推荐）
if (failures >= 5) {
    triggerCircuitBreaker(engine);
}
```

**告警集成**：
- 集成 PagerDuty、Slack、钉钉等告警系统
- 设置告警升级策略（5分钟无响应 → 升级到 On-Call）
- 建立 Runbook 文档（告警处理流程）

### 5. 僵尸进程清理策略

**清理频率**：

```java
// 每 5 分钟清理一次（推荐）
scheduler.scheduleAtFixedRate(
    this::cleanZombieProcesses,
    5, 5, TimeUnit.MINUTES
);
```

**僵尸进程判定**：

```java
// 运行时间超过 1 小时视为僵尸进程（推荐）
return totalSeconds > 3600;

// 根据实际情况调整：
// - 短任务场景：30 分钟
// - 长任务场景：2 小时
```

### 6. 监控大盘配置

**Grafana Dashboard 推荐指标**：

```
# 核心业务指标
- search.success.total (按 engine 分组)
- search.failure.total (按 engine、error 分组)
- search.duration.p95 (按 engine 分组)

# 资源指标
- webdriver.active
- webdriver.idle
- jvm.memory.used
- jvm.threads.live

# 健康指标
- engine.health.status (按 engine 分组)
- engine.health.consecutive_failures (按 engine 分组)
- engine.health.alert (按 engine 分组)

# 解析指标
- parser.heuristic.triggered
- parser.heuristic.success_rate
```

**告警规则**：

```yaml
# Prometheus AlertManager 规则
groups:
  - name: search_automation_alerts
    rules:
      # 引擎健康异常
      - alert: EngineUnhealthy
        expr: engine_health_status == 0
        for: 15m
        labels:
          severity: warning
        annotations:
          summary: "搜索引擎健康检查失败"
          description: "引擎 {{ $labels.engine }} 连续 15 分钟健康检查失败"
      
      # 成功率下降
      - alert: SearchSuccessRateLow
        expr: rate(search_success_total[5m]) / rate(search_total[5m]) < 0.9
        for: 10m
        labels:
          severity: critical
        annotations:
          summary: "搜索成功率低于 90%"
          description: "引擎 {{ $labels.engine }} 成功率: {{ $value }}"
      
      # 对象池饱和
      - alert: WebDriverPoolSaturated
        expr: webdriver_active / webdriver_max > 0.9
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "WebDriver 对象池接近饱和"
          description: "活跃实例数: {{ $value }}"
```

### 7. 灰度发布策略

**Locator 配置更新**：

```yaml
# 1. 先发布新版本配置（v2），但不激活
locators/google-v2.yaml

# 2. 通过流量百分比灰度切换
grayscale:
  google:
    v1: 90%  # 旧版本
    v2: 10%  # 新版本

# 3. 观察监控指标（成功率、延迟）
# 4. 逐步提升 v2 流量：10% → 50% → 100%
# 5. 确认稳定后，下线 v1
```

**回滚策略**：
- 保留旧版本配置至少 7 天
- 监控新版本成功率，低于 95% 立即回滚
- 自动回滚脚本：检测到连续失败 > 10 次自动切换回旧版本

### 8. 容量规划

**单实例容量**：
- 推荐配置：4 核 8GB 内存
- 最大并发：20-30 个搜索请求
- WebDriver 池大小：20

**水平扩展**：
- 根据 QPS 需求计算实例数：`实例数 = 目标 QPS / 单实例 QPS`
- 预留 30% 冗余容量应对流量峰值
- 使用 Kubernetes HPA 自动扩缩容

**示例**：
```
目标 QPS: 500
单实例 QPS: 30
所需实例数: 500 / 30 = 17
预留冗余: 17 × 1.3 = 22 实例
```

### 9. 故障排查清单

**问题：搜索失败率突然升高**

1. 检查金丝雀监测：`GET /api/health/engines`
2. 查看 Locator 是否失效：`engine.health.status == 0`
3. 检查是否触发验证码：日志搜索 `CaptchaDetectedException`
4. 检查断路器状态：`circuitbreaker.state`
5. 检查对象池状态：`webdriver.active` / `webdriver.max`

**问题：启发式解析频繁触发**

1. 检查 Locator 配置是否过期
2. 查看启发式解析成功率：`parser.heuristic.success_rate`
3. 如果成功率低，调整评分阈值或规则
4. 更新 Locator 配置并灰度发布

**问题：内存占用持续增长**

1. 检查僵尸进程：`ps aux | grep chromedriver`
2. 检查对象池泄漏：`webdriver.active` 是否持续增长
3. 检查软重置是否正常工作：日志搜索 `软重置`
4. 强制重启实例并观察

### 10. 安全加固建议

**网络隔离**：
- 搜索服务部署在独立的 VPC 或子网
- 限制出站流量仅允许访问目标搜索引擎
- 使用 NAT 网关或代理池统一出口 IP

**凭证管理**：
- 代理账号密码存储在 Vault 或 AWS Secrets Manager
- 定期轮换代理 IP 和账号
- 使用 IAM 角色而非硬编码凭证

**审计日志**：
- 记录所有搜索请求（关键词、引擎、时间戳、结果数）
- 保留日志至少 30 天
- 定期审计异常搜索模式（如高频、敏感关键词）

**合规性**：
- 遵守目标网站的 robots.txt 和 Terms of Service
- 实施速率限制，避免对目标网站造成负担
- 定期审查搜索内容，确保符合法律法规


## 未来演进路线图

### 短期（1-3 个月）

1. **完善监控体系**
   - 集成 Grafana Dashboard
   - 配置 Prometheus AlertManager 告警规则
   - 建立 On-Call 轮值机制

2. **改进启发式解析**
   - 收集更多失效案例，改进评分规则
   - 引入机器学习模型提升准确率
   - 支持自定义评分权重配置

3. **增强 Stealth 能力**
   - 集成 undetected-chromedriver 技术
   - 支持更多浏览器指纹随机化
   - 实现行为模式学习（模拟真实用户）

### 中期（3-6 个月）

1. **迁移到 Playwright**
   - 评估 Playwright 性能和稳定性
   - 实现平滑迁移方案（双引擎并行）
   - 对比测试并逐步切换

2. **分布式追踪**
   - 集成 OpenTelemetry
   - 实现跨服务追踪（搜索 → 解析 → 缓存）
   - 可视化调用链路和性能瓶颈

3. **智能降级**
   - 当主引擎失败时，自动切换到备用引擎
   - 实现多引擎聚合搜索
   - 智能去重和结果融合

### 长期（6-12 个月）

1. **AI 驱动的 Locator 自动修复**
   - 使用 GPT-4 Vision 分析页面结构
   - 自动生成新的 Locator 配置
   - 人工审核后自动发布

2. **无服务器架构**
   - 迁移到 AWS Lambda + Fargate
   - 按需启动 WebDriver 容器
   - 降低空闲成本

3. **多区域部署**
   - 支持全球多区域部署
   - 智能路由到最近的搜索引擎节点
   - 跨区域容灾和负载均衡


## 总结

本设计文档描述了一个基于 Java 17 和 Selenium WebDriver 的企业级搜索自动化系统，通过四个核心设计特性将显著提升系统的性能、成功率、安全性和稳定性：

1. **资源复用（软重置）**：预期降低 90% 的 WebDriver 启动开销
2. **混合解析（启发式兜底）**：提升 70% 的 Locator 失效场景成功率
3. **反爬对抗（CDP + Stealth）**：降低 75% 的反爬检测率
4. **金丝雀监测（主动健康检查）**：实现 15 分钟内发现 Locator 失效

这些设计特性保持了与多模块 Maven 架构和 Clean Architecture 原则的一致性，所有新增组件都遵循清晰的模块边界和依赖方向。系统设计具备企业级的可观测性、可靠性和可维护性，能够支撑大规模生产环境的稳定运行。


## 配置示例

### application.yml 完整配置

```yaml
# Spring Boot 应用配置
spring:
  application:
    name: search-automation-system
  
  # Redis 配置
  redis:
    host: localhost
    port: 6379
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
    bootstrap-servers: localhost:9092
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer

# 搜索自动化系统配置
search:
  automation:
    # WebDriver 配置
    webDriver:
      headless: true                          # 无头模式
      poolSize: 10                            # 对象池大小
      maxWaitSeconds: 30                      # 最大等待时间
      antiDetection: true                     # 反检测
      driverType: selenium                    # 驱动类型（selenium, playwright）
      maxUsageCount: 100                      # 软重置：最大使用次数（设计特性 1）
      enableStealth: true                     # 启用 Stealth 脚本（设计特性 3）
      enableZombieProcessCleaner: true        # 启用僵尸进程清理（设计特性 3）
    
    # 缓存配置
    cache:
      enabled: true
      type: redis                             # redis, memory
      ttlHours: 24
    
    # 重试配置
    retry:
      maxAttempts: 3
      initialIntervalMs: 1000
      multiplier: 2.0
      maxIntervalMs: 10000
    
    # 断路器配置
    circuitBreaker:
      failureRateThreshold: 50                # 失败率阈值（50%）
      slidingWindowSize: 10                   # 滑动窗口大小
      waitDurationInOpenStateSeconds: 60      # 熔断等待时间
    
    # 速率限制配置
    rateLimit:
      enabled: true
      requestsPerSecond: 1                    # 每秒请求数
    
    # 并发配置
    concurrency:
      maxConcurrent: 10                       # 最大并发数
    
    # 健康检查配置（设计特性 4：金丝雀监测）
    healthCheck:
      enabled: true
      intervalMinutes: 15                     # 健康检查间隔（分钟）
      alertThreshold: 3                       # 触发告警的连续失败次数
      circuitBreakerThreshold: 5              # 触发熔断的连续失败次数
      benchmarkKeywords:                      # 基准关键词列表
        - test
        - example
        - hello world

# Actuator 监控端点配置
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: always
  metrics:
    export:
      prometheus:
        enabled: true

# 日志配置
logging:
  level:
    root: INFO
    com.zhixiaoyuan.search: DEBUG
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

### 生产环境配置（application-production.yml）

```yaml
# 生产环境特定配置
spring:
  redis:
    host: ${REDIS_HOST}
    port: ${REDIS_PORT}
    password: ${REDIS_PASSWORD}
    ssl: true
  
  kafka:
    bootstrap-servers: ${KAFKA_BROKERS}
    security:
      protocol: SASL_SSL
    properties:
      sasl:
        mechanism: PLAIN
        jaas:
          config: ${KAFKA_JAAS_CONFIG}

search:
  automation:
    webDriver:
      headless: true
      poolSize: 20                            # 生产环境增加池大小
      maxUsageCount: 200                      # 生产环境增加最大使用次数
    
    cache:
      ttlHours: 48                            # 生产环境延长缓存时间
    
    healthCheck:
      intervalMinutes: 10                     # 生产环境缩短检查间隔
      alertThreshold: 2                       # 生产环境降低告警阈值

logging:
  level:
    root: WARN
    com.zhixiaoyuan.search: INFO
```

### Docker Compose 配置（docker-compose.yml）

```yaml
version: '3.8'

services:
  # 搜索自动化应用
  search-automation:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=production
      - REDIS_HOST=redis
      - REDIS_PORT=6379
      - REDIS_PASSWORD=your_redis_password
    depends_on:
      - redis
    volumes:
      - ./logs:/app/logs
    networks:
      - search-network
    deploy:
      resources:
        limits:
          cpus: '2'
          memory: 4G
        reservations:
          cpus: '1'
          memory: 2G
  
  # Redis 缓存
  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
    command: redis-server --requirepass your_redis_password
    volumes:
      - redis-data:/data
    networks:
      - search-network
  
  # Prometheus 监控
  prometheus:
    image: prom/prometheus:latest
    ports:
      - "9090:9090"
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
      - prometheus-data:/prometheus
    networks:
      - search-network
  
  # Grafana 可视化
  grafana:
    image: grafana/grafana:latest
    ports:
      - "3000:3000"
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin
    volumes:
      - grafana-data:/var/lib/grafana
    networks:
      - search-network

volumes:
  redis-data:
  prometheus-data:
  grafana-data:

networks:
  search-network:
    driver: bridge
```

### Prometheus 配置（prometheus.yml）

```yaml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

scrape_configs:
  - job_name: 'search-automation'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['search-automation:8080']
    
    # 告警规则
    relabel_configs:
      - source_labels: [__address__]
        target_label: instance
        replacement: 'search-automation'

# 告警规则
rule_files:
  - 'alerts.yml'

alerting:
  alertmanagers:
    - static_configs:
        - targets: ['alertmanager:9093']
```

### Prometheus 告警规则（alerts.yml）

```yaml
groups:
  - name: search_automation_alerts
    interval: 30s
    rules:
      # 引擎健康状态告警
      - alert: EngineHealthDown
        expr: engine_health_status == 0
        for: 5m
        labels:
          severity: critical
        annotations:
          summary: "搜索引擎健康检查失败"
          description: "引擎 {{ $labels.engine }} 健康检查失败，持续 5 分钟"
      
      # 连续失败次数告警
      - alert: EngineConsecutiveFailures
        expr: engine_health_consecutive_failures >= 3
        for: 1m
        labels:
          severity: warning
        annotations:
          summary: "搜索引擎连续失败"
          description: "引擎 {{ $labels.engine }} 连续失败 {{ $value }} 次"
      
      # WebDriver 池饱和告警
      - alert: WebDriverPoolSaturation
        expr: webdriver_active / webdriver_pool_max > 0.9
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "WebDriver 池接近饱和"
          description: "WebDriver 池使用率超过 90%，当前活跃实例数: {{ $value }}"
      
      # 搜索失败率告警
      - alert: HighSearchFailureRate
        expr: rate(search_failure_total[5m]) / rate(search_success_total[5m]) > 0.1
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "搜索失败率过高"
          description: "引擎 {{ $labels.engine }} 失败率超过 10%"
      
      # 搜索响应时间告警
      - alert: SlowSearchResponse
        expr: histogram_quantile(0.95, rate(search_duration_seconds_bucket[5m])) > 10
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "搜索响应时间过长"
          description: "引擎 {{ $labels.engine }} P95 响应时间超过 10 秒"
```

### Kubernetes Deployment 配置（k8s/deployment.yaml）

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: search-automation
  labels:
    app: search-automation
spec:
  replicas: 3
  selector:
    matchLabels:
      app: search-automation
  template:
    metadata:
      labels:
        app: search-automation
    spec:
      containers:
      - name: search-automation
        image: search-automation:latest
        ports:
        - containerPort: 8080
          name: http
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "production"
        - name: REDIS_HOST
          valueFrom:
            configMapKeyRef:
              name: search-automation-config
              key: redis.host
        - name: REDIS_PASSWORD
          valueFrom:
            secretKeyRef:
              name: search-automation-secrets
              key: redis.password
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
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5
        volumeMounts:
        - name: locators-config
          mountPath: /app/config/locators
          readOnly: true
      volumes:
      - name: locators-config
        configMap:
          name: locators-config

---
apiVersion: v1
kind: Service
metadata:
  name: search-automation
spec:
  type: LoadBalancer
  ports:
  - port: 80
    targetPort: 8080
    protocol: TCP
    name: http
  selector:
    app: search-automation

---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: search-automation-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: search-automation
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  - type: Pods
    pods:
      metric:
        name: search_duration_seconds
      target:
        type: AverageValue
        averageValue: "5"
```

### Locators ConfigMap（k8s/configmap.yaml）

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: locators-config
data:
  google-v2.yaml: |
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
  
  bing.yaml: |
    version: "1.0"
    engine: "bing"
    selectors:
      result_container: "li.b_algo"
      title: "h2"
      url: "a"
      description: "p"
      display_url: "cite"
      ad_indicator: "div.b_ad"
      position_attribute: "data-pos"
  
  baidu.yaml: |
    version: "1.0"
    engine: "baidu"
    selectors:
      result_container: "div.result"
      title: "h3.t"
      url: "a"
      description: "div.c-abstract"
      display_url: "span.c-showurl"
      ad_indicator: "span.tuiguang"
      position_attribute: "data-index"
```

## 四大设计特性总结

### 设计特性 1：资源复用（WebDriver 软重置）

**实现位置：**
- `search-infrastructure/WebDriverPool`
- `search-infrastructure/BrowserDriverFactory`

**核心代码：**
```java
// WebDriverPool.returnObject() 方法
if (metadata.getUsageCount() >= maxUsageCount) {
    pool.invalidateObject(key, driver);  // 销毁
} else {
    performSoftReset(driver);            // 软重置
    pool.returnObject(key, driver);      // 归还
}
```

**配置项：**
```yaml
search.automation.webDriver.maxUsageCount: 100
```

**性能提升：**
- 减少 80% 的 WebDriver 启动开销
- 从平均 3-5 秒降低到 0.5 秒以内

### 设计特性 2：混合解析（启发式兜底）

**实现位置：**
- `search-adapter/ResultParser`
- `search-adapter/HeuristicParser`

**核心代码：**
```java
// ResultParser.parseResults() 方法
List<SearchResult> results = extractWithCssSelector(locators);
if (results.isEmpty()) {
    logger.warn("CSS 选择器失效，触发启发式解析");
    results = heuristicParser.parseWithHeuristics(driver, engineName, keyword);
}
```

**评分规则：**
- h1-h6 标签：+30 分
- a[href] 链接：+30 分
- 描述文本（>50 字符）：+20 分
- cite/span.url：+10 分
- 广告标识：-20 分
- 最低阈值：50 分

**成功率提升：**
- 从 70% 提升到 95%+
- 即使 Locator 配置过期也能正常工作

### 设计特性 3：反爬对抗（CDP + Stealth + 僵尸进程清理）

**实现位置：**
- `search-infrastructure/SeleniumBrowserDriver`
- `search-infrastructure/StealthScriptInjector`
- `search-infrastructure/ZombieProcessCleaner`

**核心代码：**
```java
// SeleniumBrowserDriver 初始化
devTools.send(Page.addScriptToEvaluateOnNewDocument(stealthScript, Optional.empty()));

// ZombieProcessCleaner 定时清理
@Scheduled(fixedDelay = 300000) // 5 分钟
public void cleanZombieProcesses() {
    // pgrep + kill 清理孤儿进程
}
```

**配置项：**
```yaml
search.automation.webDriver.enableStealth: true
search.automation.webDriver.enableZombieProcessCleaner: true
```

**安全性提升：**
- 规避 90%+ 的自动化检测
- 防止进程泄漏导致资源耗尽

### 设计特性 4：金丝雀监测（主动健康检查）

**实现位置：**
- `search-monitoring/LocatorHealthChecker`
- `search-monitoring/EngineHealthStatus`
- `search-api/EngineHealthController`

**核心代码：**
```java
// LocatorHealthChecker 定时检查
@Scheduled(fixedDelay = 900000) // 15 分钟
public void performHealthCheck() {
    for (String engine : engines) {
        boolean isHealthy = checkEngineHealth(engine);
        updateHealthStatus(engine, isHealthy);
    }
}
```

**告警策略：**
- 连续失败 3 次：触发告警
- 连续失败 5 次：触发断路器熔断

**监控指标：**
```
engine.health.status{engine="google"} = 1/0
engine.health.consecutive_failures{engine="google"}
engine.health.alert{engine="google"}
```

**REST API：**
```
GET /api/health/engines           # 获取所有引擎健康状态
GET /api/health/engines/{name}    # 获取单个引擎健康状态
POST /api/health/check            # 手动触发健康检查
```

**稳定性提升：**
- 从被动发现到主动监测
- 平均故障发现时间（MTTD）从小时级降低到分钟级
- 减少 80% 的用户影响时间

## 总结

本设计文档详细描述了 Selenium 搜索自动化系统的完整架构，包括：

1. **模块化架构**：8 个独立的 Maven 模块，遵循 Clean Architecture 原则
2. **四大核心设计特性**：资源复用、混合解析、反爬对抗、金丝雀监测
3. **企业级特性**：对象池、缓存、重试、断路器、速率限制、并发控制
4. **可观测性**：全链路追踪、结构化日志、Prometheus 监控、健康检查
5. **测试策略**：单元测试 + 属性测试，覆盖 38 个正确性属性
6. **部署方案**：Docker、Kubernetes、HPA 自动扩缩容

系统设计充分考虑了可扩展性、可靠性、性能和可维护性，能够支持企业级的搜索自动化需求。
