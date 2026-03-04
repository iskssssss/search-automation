# Search Application 模块

## 概述

应用服务层（search-application）是搜索自动化系统的核心编排层，负责协调整个搜索流程，集成弹性机制（重试、断路器、速率限制），管理并发执行，确保系统的高可用性和高性能。

## 模块结构

```
search-application/
├── retry/                      # 重试管理
│   ├── RetryManager.java
│   └── RetryManagerConfig.java
├── circuitbreaker/             # 断路器管理
│   ├── CircuitBreakerManager.java
│   └── CircuitBreakerManagerConfig.java
├── ratelimiter/                # 速率限制管理
│   ├── RateLimiterManager.java
│   └── RateLimiterManagerConfig.java
├── concurrency/                # 并发管理
│   ├── ConcurrencyManager.java
│   └── ConcurrencyManagerConfig.java
└── orchestrator/               # 搜索编排
    ├── SearchOrchestrator.java
    └── SearchOrchestratorConfig.java
```

## 核心组件

### 1. RetryManager（重试管理器）

**职责**：
- 基于 Resilience4j 实现的重试机制
- 支持指数退避策略（带抖动）
- 智能判断瞬态错误（可重试）vs 致命错误（不可重试）

**配置示例**：
```yaml
search:
  automation:
    retry:
      maxAttempts: 3                    # 最大重试次数
      initialIntervalMillis: 1000       # 初始等待时间（毫秒）
      multiplier: 2.0                   # 指数退避乘数
      enableJitter: true                # 启用抖动
```

**使用示例**：
```java
// 执行带重试的操作
List<SearchResult> results = retryManager.executeWithRetry(() -> {
    return adapter.executeSearch(driver, query);
});
```

### 2. CircuitBreakerManager（断路器管理器）

**职责**：
- 基于 Resilience4j 实现的断路器模式
- 防止级联故障，快速失败
- 支持自动恢复（半开状态）

**断路器状态转换**：
```
CLOSED（关闭） -> OPEN（打开） -> HALF_OPEN（半开） -> CLOSED
```

**配置示例**：
```yaml
search:
  automation:
    circuit-breaker:
      failureRateThreshold: 50.0              # 失败率阈值（百分比）
      slidingWindowSize: 10                   # 滑动窗口大小
      minimumNumberOfCalls: 5                 # 最小调用次数
      waitDurationInOpenStateMillis: 60000    # 打开状态等待时长（毫秒）
      automaticTransitionEnabled: true        # 自动转换到半开状态
```

**使用示例**：
```java
// 执行带断路器保护的操作
List<SearchResult> results = circuitBreakerManager.executeWithCircuitBreaker("google", () -> {
    return adapter.executeSearch(driver, query);
});
```

### 3. RateLimiterManager（速率限制管理器）

**职责**：
- 基于 Resilience4j 实现的速率限制
- 支持按搜索引擎的独立速率限制
- 防止触发目标网站的反爬机制

**配置示例**：
```yaml
search:
  automation:
    rate-limiter:
      defaultLimitForPeriod: 10               # 默认每秒请求数
      limitRefreshPeriodMillis: 1000          # 限制刷新周期（毫秒）
      timeoutDurationMillis: 5000             # 等待许可超时时间（毫秒）
      engineRateLimits:                       # 按引擎的独立配置
        google: 5
        bing: 10
        baidu: 3
        duckduckgo: 8
```

**使用示例**：
```java
// 执行带速率限制的操作
List<SearchResult> results = rateLimiterManager.executeWithRateLimit("google", () -> {
    return adapter.executeSearch(driver, query);
});
```

### 4. ConcurrencyManager（并发管理器）

**职责**：
- 管理线程池和并发任务执行
- 使用 Semaphore 控制并发数
- 支持任务超时控制和隔离

**配置示例**：
```yaml
search:
  automation:
    concurrency:
      corePoolSize: 5                         # 核心线程数
      maxPoolSize: 20                         # 最大线程数
      maxConcurrentTasks: 10                  # 最大并发任务数
      queueCapacity: 100                      # 任务队列容量
      acquireTimeoutSeconds: 30               # 获取许可超时时间（秒）
```

**使用示例**：
```java
// 执行单个并发任务
SearchResult result = concurrencyManager.executeTask(() -> {
    return adapter.executeSearch(driver, query);
}, 30);

// 批量执行并发任务
List<SearchResult> results = concurrencyManager.executeTasks(tasks, 30);
```

### 5. SearchOrchestrator（搜索编排器）

**职责**：
- 核心编排逻辑，协调整个搜索流程
- 集成重试、断路器、速率限制机制
- 管理 WebDriver 生命周期（获取和释放）
- 实现缓存检查和结果去重
- 捕获错误上下文（截图、DOM 快照）

**搜索流程**：
```
1. 检查缓存
   ↓
2. 速率限制检查
   ↓
3. 断路器检查
   ↓
4. 获取 WebDriver
   ↓
5. 执行搜索（带重试）
   ↓
6. 检测验证码
   ↓
7. 结果去重
   ↓
8. 缓存结果
   ↓
9. 归还 WebDriver（finally 块确保释放）
```

**配置示例**：
```yaml
search:
  automation:
    orchestrator:
      enableCache: true                       # 启用缓存
      cacheTtlHours: 24                       # 缓存 TTL（小时）
      enableDeduplication: true               # 启用结果去重
      enableErrorContextCapture: true         # 启用错误上下文捕获
```

**使用示例**：
```java
// 执行搜索
List<SearchResult> results = searchOrchestrator.search("google", query);
```

## 弹性机制集成

SearchOrchestrator 将三种弹性机制组合使用：

```java
// 速率限制 -> 断路器 -> 重试 -> 实际搜索
rateLimiterManager.executeWithRateLimit(engineName, () ->
    circuitBreakerManager.executeWithCircuitBreaker(engineName, () ->
        retryManager.executeWithRetry(engineName, () ->
            executeSearchInternal(engineName, query)
        )
    )
);
```

**执行顺序**：
1. 速率限制：控制请求频率，避免触发反爬
2. 断路器：快速失败，防止级联故障
3. 重试：处理瞬态错误，提高成功率
4. 实际搜索：执行搜索操作

## 错误处理

### 瞬态错误（可重试）
- `SearchTimeoutException`：搜索超时
- 网络抖动、临时不可用等

### 致命错误（不可重试）
- `CaptchaDetectedException`：检测到验证码
- `AdapterNotFoundException`：适配器不存在
- `ValidationException`：参数校验失败

### 错误上下文捕获
当发生错误时，系统会自动捕获：
- 页面截图（byte[]）
- DOM 快照（String）
- 当前 URL
- 时间戳

## 资源管理

### WebDriver 生命周期
```java
BrowserDriver driver = null;
try {
    // 1. 借用 WebDriver
    driver = webDriverPool.borrowObject(driverKey);
    
    // 2. 执行搜索
    List<SearchResult> results = adapter.executeSearch(driver, query);
    
    return results;
    
} finally {
    // 3. 归还 WebDriver（确保资源释放）
    if (driver != null) {
        webDriverPool.returnObject(driverKey, driver);
    }
}
```

## 监控指标

所有组件都集成了 Resilience4j 的监控指标，可通过 Micrometer 暴露给 Prometheus：

- `resilience4j.retry.*`：重试指标
- `resilience4j.circuitbreaker.*`：断路器指标
- `resilience4j.ratelimiter.*`：速率限制指标
- 线程池统计：活跃任务数、队列大小、完成任务数

## 依赖关系

```
search-application
├── search-domain（领域模型）
├── search-common（公共工具）
├── search-monitoring（监控追踪）
├── search-adapter（适配器注册中心）
└── search-infrastructure（WebDriver 池、缓存服务）
```

## 测试

### 单元测试
- 使用 JUnit 5 和 Mockito
- 测试各组件的独立功能

### 属性测试
- 使用 jqwik 框架
- 验证重试机制、断路器模式、速率限制等正确性属性

### 集成测试
- 测试完整的搜索流程
- 验证弹性机制的集成效果

## 需求映射

| 组件 | 需求 |
|------|------|
| RetryManager | 4.3, 4.6 |
| CircuitBreakerManager | 4.5 |
| RateLimiterManager | 12.1 |
| ConcurrencyManager | 10.1, 10.4 |
| SearchOrchestrator | 1.1, 2.6, 3.2, 4.1 |

## 总结

search-application 模块是系统的核心编排层，通过集成多种弹性机制（重试、断路器、速率限制）和并发管理，确保系统在面对网络抖动、服务故障、高并发等场景时仍能保持高可用性和高性能。SearchOrchestrator 作为核心编排器，协调整个搜索流程，管理资源生命周期，提供统一的搜索接口。
