# MetricsCollector 使用指南

## 概述

`MetricsCollector` 是一个基于 Micrometer 的 Prometheus 指标收集器，用于收集和暴露搜索自动化系统的关键性能指标。

## 功能特性

### 1. 搜索成功率/失败率指标

按搜索引擎分类统计搜索请求的成功和失败次数。

**指标名称**：
- `search.requests.success{engine="google"}` - 搜索成功计数
- `search.requests.failure{engine="google", error_type="timeout"}` - 搜索失败计数（按错误类型分类）

**使用示例**：
```java
@Autowired
private MetricsCollector metricsCollector;

// 记录搜索成功
metricsCollector.recordSearchSuccess("google");

// 记录搜索失败
metricsCollector.recordSearchFailure("google", "timeout");
metricsCollector.recordSearchFailure("google", "captcha");
metricsCollector.recordSearchFailure("google", "parse_error");

// 获取成功率
double successRate = metricsCollector.getSuccessRate("google");
System.out.println("Google 搜索成功率: " + (successRate * 100) + "%");
```

### 2. 响应时长指标

记录搜索请求的响应时长，自动计算平均值、P95、P99 等百分位数。

**指标名称**：
- `search.response.time{engine="google"}` - 响应时长分布
- `search.response.time{engine="google", quantile="0.5"}` - P50（中位数）
- `search.response.time{engine="google", quantile="0.95"}` - P95
- `search.response.time{engine="google", quantile="0.99"}` - P99

**使用示例**：
```java
// 记录响应时长
long startTime = System.currentTimeMillis();
// ... 执行搜索 ...
long endTime = System.currentTimeMillis();
Duration duration = Duration.ofMillis(endTime - startTime);
metricsCollector.recordResponseTime("google", duration);

// 获取统计数据
double avgTime = metricsCollector.getAverageResponseTime("google");
double p95 = metricsCollector.getP95ResponseTime("google");
double p99 = metricsCollector.getP99ResponseTime("google");

System.out.println("平均响应时长: " + avgTime + "ms");
System.out.println("P95 响应时长: " + p95 + "ms");
System.out.println("P99 响应时长: " + p99 + "ms");
```

### 3. 活跃 WebDriver 实例数指标

跟踪当前活跃的 WebDriver 实例数量，用于监控资源使用情况。

**指标名称**：
- `search.webdriver.active.count` - 活跃 WebDriver 实例数

**使用示例**：
```java
// 增加活跃实例数（获取 WebDriver 时）
metricsCollector.incrementActiveDriverCount();

try {
    // ... 使用 WebDriver ...
} finally {
    // 减少活跃实例数（释放 WebDriver 时）
    metricsCollector.decrementActiveDriverCount();
}

// 或者直接设置实例数（从对象池获取统计数据）
int activeCount = webDriverPool.getActiveCount();
metricsCollector.setActiveDriverCount(activeCount);

// 获取当前活跃实例数
int count = metricsCollector.getActiveDriverCount();
System.out.println("当前活跃 WebDriver 实例数: " + count);
```

## 完整使用示例

### 在搜索编排器中集成

```java
@Service
public class SearchOrchestrator {
    
    @Autowired
    private MetricsCollector metricsCollector;
    
    @Autowired
    private WebDriverPool webDriverPool;
    
    @Autowired
    private SearchEngineAdapter adapter;
    
    public List<SearchResult> executeSearch(SearchQuery query) {
        String engineName = adapter.getName();
        long startTime = System.currentTimeMillis();
        
        BrowserDriver driver = null;
        try {
            // 获取 WebDriver
            driver = webDriverPool.borrowObject();
            metricsCollector.incrementActiveDriverCount();
            
            // 执行搜索
            List<SearchResult> results = adapter.executeSearch(driver, query);
            
            // 记录成功
            metricsCollector.recordSearchSuccess(engineName);
            
            // 记录响应时长
            long endTime = System.currentTimeMillis();
            Duration duration = Duration.ofMillis(endTime - startTime);
            metricsCollector.recordResponseTime(engineName, duration);
            
            return results;
            
        } catch (CaptchaDetectedException e) {
            metricsCollector.recordSearchFailure(engineName, "captcha");
            throw e;
            
        } catch (SearchTimeoutException e) {
            metricsCollector.recordSearchFailure(engineName, "timeout");
            throw e;
            
        } catch (Exception e) {
            metricsCollector.recordSearchFailure(engineName, "unknown");
            throw e;
            
        } finally {
            // 释放 WebDriver
            if (driver != null) {
                webDriverPool.returnObject(driver);
                metricsCollector.decrementActiveDriverCount();
            }
        }
    }
}
```

## Prometheus 查询示例

### 1. 查询搜索成功率

```promql
# 计算 Google 搜索成功率（过去 5 分钟）
sum(rate(search_requests_success{engine="google"}[5m])) 
/ 
(sum(rate(search_requests_success{engine="google"}[5m])) + sum(rate(search_requests_failure{engine="google"}[5m])))
```

### 2. 查询平均响应时长

```promql
# Google 搜索平均响应时长（过去 5 分钟）
rate(search_response_time_sum{engine="google"}[5m]) 
/ 
rate(search_response_time_count{engine="google"}[5m])
```

### 3. 查询 P95 响应时长

```promql
# Google 搜索 P95 响应时长
search_response_time{engine="google", quantile="0.95"}
```

### 4. 查询活跃 WebDriver 实例数

```promql
# 当前活跃 WebDriver 实例数
search_webdriver_active_count
```

### 5. 按错误类型统计失败率

```promql
# 按错误类型统计失败次数（过去 5 分钟）
sum by (error_type) (rate(search_requests_failure{engine="google"}[5m]))
```

## Grafana 仪表盘配置

### 推荐面板

1. **搜索成功率面板**
   - 类型：Gauge
   - 查询：搜索成功率 PromQL
   - 阈值：绿色 > 95%，黄色 90-95%，红色 < 90%

2. **响应时长面板**
   - 类型：Graph
   - 查询：平均响应时长、P95、P99
   - Y 轴单位：毫秒

3. **活跃实例数面板**
   - 类型：Stat
   - 查询：`search_webdriver_active_count`
   - 显示当前值

4. **失败类型分布面板**
   - 类型：Pie Chart
   - 查询：按错误类型统计失败次数
   - 显示各错误类型占比

## 告警规则示例

### Prometheus 告警规则

```yaml
groups:
  - name: search_automation_alerts
    interval: 30s
    rules:
      # 搜索成功率低于 90%
      - alert: LowSearchSuccessRate
        expr: |
          sum(rate(search_requests_success{engine="google"}[5m])) 
          / 
          (sum(rate(search_requests_success{engine="google"}[5m])) + sum(rate(search_requests_failure{engine="google"}[5m]))) 
          < 0.9
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Google 搜索成功率低于 90%"
          description: "过去 5 分钟 Google 搜索成功率为 {{ $value | humanizePercentage }}"
      
      # P95 响应时长超过 5 秒
      - alert: HighResponseTime
        expr: search_response_time{engine="google", quantile="0.95"} > 5000
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Google 搜索 P95 响应时长超过 5 秒"
          description: "当前 P95 响应时长为 {{ $value }}ms"
      
      # 活跃 WebDriver 实例数超过阈值
      - alert: TooManyActiveDrivers
        expr: search_webdriver_active_count > 50
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "活跃 WebDriver 实例数过多"
          description: "当前活跃实例数为 {{ $value }}，可能存在资源泄漏"
```

## 最佳实践

1. **及时记录指标**：在搜索操作的关键节点（开始、成功、失败）及时记录指标
2. **使用 try-finally**：确保在异常情况下也能正确更新活跃实例数
3. **细化错误类型**：使用具体的错误类型（如 "timeout", "captcha", "parse_error"）而不是通用的 "error"
4. **定期监控**：设置合理的告警阈值，及时发现性能问题
5. **结合日志**：指标和日志结合使用，便于问题排查

## 注意事项

1. **线程安全**：`MetricsCollector` 是线程安全的，可以在多线程环境中使用
2. **内存占用**：Micrometer 会保留一定时间窗口的数据用于计算百分位数，注意内存占用
3. **指标命名**：遵循 Prometheus 命名规范（小写字母、下划线分隔）
4. **标签使用**：合理使用标签（如 engine, error_type），避免标签基数过高
