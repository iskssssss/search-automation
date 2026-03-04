# Logback 日志配置说明

## 概述

本系统使用 Logback 作为日志框架，支持多种输出格式和环境配置。

## 配置文件

- **logback-spring.xml**: 主配置文件，位于 `src/main/resources/`

## 日志格式

### 开发环境（default, dev）
- 使用人类可读的文本格式
- 输出到控制台和文件
- 日志级别：DEBUG

### 生产环境（production, prod）
- 使用 JSON 格式（便于 ELK/Datadog 集成）
- 输出到控制台（JSON）和文件（JSON）
- 日志级别：INFO
- 包含全链路 Trace ID

### 测试环境（test）
- 最小日志输出
- 仅输出到控制台
- 日志级别：WARN

## 日志文件

### 主日志文件
- **search-automation.log**: 人类可读格式（开发环境）
- **search-automation-json.log**: JSON 格式（生产环境）
- 滚动策略：按日期和大小滚动
- 单文件最大：100MB
- 保留天数：30 天
- 总大小上限：3GB

### 错误日志文件
- **search-automation-error.log**: 仅记录 ERROR 级别
- JSON 格式
- 单文件最大：50MB
- 保留天数：60 天
- 总大小上限：1GB

## JSON 日志字段

### 标准字段
- `@timestamp`: 时间戳（ISO 8601 格式）
- `message`: 日志消息
- `logger`: Logger 名称
- `thread`: 线程名称
- `level`: 日志级别
- `level_value`: 日志级别数值
- `stack_trace`: 异常堆栈（如果有）

### MDC 上下文字段
- `traceId`: 全链路追踪 ID
- `spanId`: Span ID
- `engine`: 搜索引擎名称
- `keyword`: 搜索关键词
- `duration`: 操作耗时（毫秒）
- `proxyIp`: 代理 IP
- `statusCode`: HTTP 状态码

### 自定义字段
- `application`: "search-automation"
- `version`: "1.0.0"
- `log_type`: "error"（仅错误日志）

## 使用示例

### Java 代码中使用 MDC

```java
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

public class SearchService {
    private static final Logger logger = LoggerFactory.getLogger(SearchService.class);
    
    public void search(String keyword) {
        // 设置 MDC 上下文
        MDC.put("traceId", UUID.randomUUID().toString());
        MDC.put("keyword", keyword);
        MDC.put("engine", "google");
        
        try {
            long startTime = System.currentTimeMillis();
            
            // 执行搜索
            logger.info("开始搜索: {}", keyword);
            
            // ... 搜索逻辑 ...
            
            long duration = System.currentTimeMillis() - startTime;
            MDC.put("duration", String.valueOf(duration));
            
            logger.info("搜索完成，耗时: {}ms", duration);
            
        } catch (Exception e) {
            logger.error("搜索失败", e);
        } finally {
            // 清理 MDC
            MDC.clear();
        }
    }
}
```

### JSON 日志输出示例

```json
{
  "@timestamp": "2024-01-15T10:30:45.123+08:00",
  "message": "搜索完成，耗时: 1234ms",
  "logger": "com.zhixiaoyuan.search.application.SearchService",
  "thread": "search-executor-1",
  "level": "INFO",
  "level_value": 20000,
  "application": "search-automation",
  "version": "1.0.0",
  "traceId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "keyword": "java tutorial",
  "engine": "google",
  "duration": "1234"
}
```

## 环境切换

### 通过 Spring Profile 切换

```bash
# 开发环境（人类可读格式）
java -jar search-automation.jar --spring.profiles.active=dev

# 生产环境（JSON 格式）
java -jar search-automation.jar --spring.profiles.active=production

# 测试环境（最小日志）
java -jar search-automation.jar --spring.profiles.active=test
```

### 通过环境变量切换

```bash
export SPRING_PROFILES_ACTIVE=production
java -jar search-automation.jar
```

## 日志级别配置

可以在 `application.yml` 中动态调整日志级别：

```yaml
logging:
  level:
    root: INFO
    com.zhixiaoyuan.search: DEBUG
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: INFO
    org.springframework: INFO
    org.openqa.selenium: WARN
```

## 性能优化

### 异步日志
- 使用 `AsyncAppender` 提升性能
- 队列大小：512（JSON 日志）、256（错误日志）
- `discardingThreshold=0`：不丢弃任何日志

### 日志滚动
- 按日期和大小滚动，避免单文件过大
- 自动压缩历史日志
- 自动清理过期日志

## 集成 ELK Stack

### Elasticsearch 索引映射建议

```json
{
  "mappings": {
    "properties": {
      "@timestamp": { "type": "date" },
      "message": { "type": "text" },
      "logger": { "type": "keyword" },
      "level": { "type": "keyword" },
      "traceId": { "type": "keyword" },
      "keyword": { "type": "keyword" },
      "engine": { "type": "keyword" },
      "duration": { "type": "long" }
    }
  }
}
```

### Logstash 配置示例

```ruby
input {
  file {
    path => "/var/log/search-automation/search-automation-json.log"
    codec => json
  }
}

filter {
  # 可选：添加额外的字段或转换
}

output {
  elasticsearch {
    hosts => ["localhost:9200"]
    index => "search-automation-%{+YYYY.MM.dd}"
  }
}
```

## 故障排查

### 日志文件未生成
1. 检查 `LOG_PATH` 环境变量或使用默认路径 `/tmp`
2. 检查文件系统权限
3. 检查磁盘空间

### JSON 格式错误
1. 确保 `logstash-logback-encoder` 依赖已添加
2. 检查 Maven 依赖是否正确下载
3. 查看启动日志中的错误信息

### 性能问题
1. 调整异步队列大小
2. 降低日志级别（如从 DEBUG 改为 INFO）
3. 增加日志滚动频率

## 相关文档

- [Logback 官方文档](https://logback.qos.ch/documentation.html)
- [Logstash Logback Encoder](https://github.com/logfellow/logstash-logback-encoder)
- [Spring Boot Logging](https://docs.spring.io/spring-boot/docs/current/reference/html/features.html#features.logging)
