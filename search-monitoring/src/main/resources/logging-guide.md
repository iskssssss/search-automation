# 结构化日志使用指南

## 概述

本模块提供结构化日志工具 `StructuredLogger`，支持：

1. **自动注入 Trace ID**：每条日志自动包含全链路追踪 ID
2. **核心指标记录**：记录引擎、关键词、耗时等业务指标
3. **JSON 格式输出**：生产环境输出 JSON 格式日志，便于日志聚合系统解析
4. **MDC 上下文管理**：自动管理 MDC 上下文，避免上下文污染

## 快速开始

### 1. 创建 Logger 实例

```java
import com.zhixiaoyuan.search.monitoring.logging.StructuredLogger;

public class MyService {
    private static final StructuredLogger logger = StructuredLogger.getLogger(MyService.class);
}
```

### 2. 记录搜索事件

```java
// 搜索开始
logger.logSearchStart("google", "java tutorial");

// 搜索成功
Duration duration = Duration.ofMillis(1500);
logger.logSearchSuccess("google", "java tutorial", duration, 10);

// 搜索失败
logger.logSearchFailure("google", "java tutorial", duration, "TIMEOUT", "请求超时");

// 搜索失败（带异常）
logger.logSearchFailure("google", "java tutorial", duration, "EXCEPTION", exception);
```

### 3. 记录其他事件

```java
// 代理使用
logger.logProxyUsage("google", "192.168.1.100:8080");

// 验证码检测
logger.logCaptchaDetected("google", "java tutorial");

// 重试
logger.logRetry("google", "java tutorial", 2, "网络超时");

// 断路器打开
logger.logCircuitBreakerOpen("google");

// 缓存命中
logger.logCacheHit("google", "java tutorial");

// 缓存未命中
logger.logCacheMiss("google", "java tutorial");
```

### 4. 使用标准日志方法

```java
logger.debug("调试消息: {}", value);
logger.info("信息消息: {}", value);
logger.warn("警告消息: {}", value);
logger.error("错误消息: {}", value);
logger.error("异常消息", exception);
```

### 5. 使用搜索指标构建器

```java
// 构建复杂的搜索日志
logger.searchMetrics()
    .engine("google")
    .keyword("java tutorial")
    .status("success")
    .resultCount(10)
    .proxyIp("192.168.1.100:8080")
    .addContext("customKey", "customValue")
    .log();
```

## 日志格式

### 开发环境（文本格式）

```
2024-01-15 10:30:45.123 [main] INFO  c.z.s.a.SearchOrchestrator [traceId=abc-123] - 搜索开始: engine=google, keyword=java tutorial
```

### 生产环境（JSON 格式）

```json
{
  "@timestamp": "2024-01-15T10:30:45.123+0800",
  "level": "INFO",
  "logger_name": "com.zhixiaoyuan.search.application.SearchOrchestrator",
  "thread_name": "main",
  "message": "搜索开始: engine=google, keyword=java tutorial",
  "application": "search-automation",
  "module": "search-monitoring",
  "traceId": "abc-123",
  "engine": "google",
  "keyword": "java tutorial",
  "status": "started"
}
```

## MDC 字段说明

| 字段 | 说明 | 示例 |
|------|------|------|
| traceId | 全链路追踪 ID | abc-123 |
| engine | 搜索引擎名称 | google |
| keyword | 搜索关键词 | java tutorial |
| durationMs | 执行耗时（毫秒） | 1500 |
| status | 操作状态 | success, failure, retry |
| errorCode | 错误码 | TIMEOUT, CAPTCHA |
| proxyIp | 代理 IP | 192.168.1.100:8080 |
| resultCount | 结果数量 | 10 |

## 日志级别

- **DEBUG**：详细的调试信息（开发环境）
- **INFO**：正常的业务流程信息
- **WARN**：警告信息（重试、验证码检测）
- **ERROR**：错误信息（搜索失败、断路器打开）

## 日志文件

### 开发环境

- 控制台输出：可读的文本格式
- 文件输出：`logs/search-automation.log`

### 生产环境

- 控制台输出：可读的文本格式
- JSON 文件：`logs/search-automation.json`（用于日志聚合系统）
- 文本文件：`logs/search-automation.log`（备用）

### 日志滚动策略

- 按天滚动
- 单个文件最大 100MB
- 保留 30 天
- 总大小上限 10GB
- 自动压缩为 .gz 格式

## 配置

### 日志级别配置

在 `application.yml` 中配置：

```yaml
logging:
  level:
    root: INFO
    com.zhixiaoyuan.search: DEBUG
    org.springframework: INFO
```

### 日志路径配置

```yaml
logging:
  file:
    path: /var/log/search-automation
    name: search-automation
```

### 环境配置

- **dev**：开发环境，输出到控制台和文本文件
- **production**：生产环境，输出到控制台、JSON 文件和文本文件
- **test**：测试环境，仅输出到控制台

## 最佳实践

### 1. 始终使用 StructuredLogger

```java
// 推荐
private static final StructuredLogger logger = StructuredLogger.getLogger(MyClass.class);

// 不推荐
private static final Logger logger = LoggerFactory.getLogger(MyClass.class);
```

### 2. 使用专用方法记录搜索事件

```java
// 推荐：使用专用方法
logger.logSearchSuccess("google", "java tutorial", duration, 10);

// 不推荐：使用通用方法
logger.info("搜索成功: engine={}, keyword={}", "google", "java tutorial");
```

### 3. 使用构建器记录复杂日志

```java
// 推荐：使用构建器
logger.searchMetrics()
    .engine("google")
    .keyword("java tutorial")
    .status("success")
    .resultCount(10)
    .log();

// 不推荐：手动拼接
logger.info("搜索成功: engine={}, keyword={}, resultCount={}", 
    "google", "java tutorial", 10);
```

### 4. 避免敏感信息泄露

```java
// 推荐：脱敏处理
logger.logSearchStart("google", maskSensitiveKeyword(keyword));

// 不推荐：直接记录敏感信息
logger.logSearchStart("google", userPassword);
```

### 5. 合理使用日志级别

```java
// DEBUG：详细的调试信息
logger.debug("解析结果: {}", result);

// INFO：正常的业务流程
logger.logSearchSuccess("google", "java tutorial", duration, 10);

// WARN：警告信息
logger.logRetry("google", "java tutorial", 2, "网络超时");

// ERROR：错误信息
logger.logSearchFailure("google", "java tutorial", duration, "TIMEOUT", "请求超时");
```

## 集成日志聚合系统

### ELK Stack

1. 配置 Filebeat 收集 JSON 日志文件
2. 发送到 Logstash 进行处理
3. 存储到 Elasticsearch
4. 使用 Kibana 进行可视化分析

### Datadog

1. 安装 Datadog Agent
2. 配置日志收集路径
3. 使用 Datadog 控制台进行分析

### Splunk

1. 配置 Splunk Forwarder
2. 收集 JSON 日志文件
3. 使用 Splunk 进行分析

## 故障排查

### 问题：日志中没有 Trace ID

**原因**：TraceContextHolder 未设置 Trace ID

**解决方案**：
```java
// 在请求入口处设置 Trace ID
TraceContextHolder.setTraceId(UUID.randomUUID().toString());
```

### 问题：MDC 上下文污染

**原因**：手动设置 MDC 后未清理

**解决方案**：使用 StructuredLogger，它会自动管理 MDC 上下文

### 问题：日志文件过大

**原因**：日志级别设置过低或日志量过大

**解决方案**：
1. 调整日志级别（生产环境使用 INFO）
2. 调整滚动策略（减小单个文件大小或保留天数）
3. 使用日志采样（只记录部分日志）

## 性能考虑

### 异步日志

生产环境使用异步 Appender，避免日志记录阻塞业务线程：

```xml
<appender name="ASYNC_JSON" class="ch.qos.logback.classic.AsyncAppender">
    <queueSize>512</queueSize>
    <discardingThreshold>0</discardingThreshold>
    <appender-ref ref="JSON_FILE"/>
</appender>
```

### 日志采样

对于高频日志，可以使用采样策略：

```java
// 只记录 10% 的日志
if (random.nextDouble() < 0.1) {
    logger.debug("高频调试信息: {}", value);
}
```

### 避免昂贵的字符串拼接

```java
// 推荐：使用占位符
logger.debug("结果: {}", result);

// 不推荐：字符串拼接
logger.debug("结果: " + result.toString());
```

## 参考资料

- [Logback 官方文档](https://logback.qos.ch/documentation.html)
- [Logstash Logback Encoder](https://github.com/logfellow/logstash-logback-encoder)
- [SLF4J 官方文档](https://www.slf4j.org/manual.html)
- [MDC 使用指南](https://logback.qos.ch/manual/mdc.html)
