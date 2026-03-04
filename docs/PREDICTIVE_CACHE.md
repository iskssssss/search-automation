# 预测性缓存（Predictive Caching）

## 概述

预测性缓存是搜索自动化系统的性能优化特性之一（设计特性 6），通过分析历史查询模式自动识别热门查询并预加载结果，显著提升缓存命中率和系统响应速度。

## 核心功能

### 1. 查询模式分析

系统自动跟踪每个查询的访问统计信息：
- **访问次数**：记录查询被执行的总次数
- **访问频率**：计算单位时间内的访问次数（次/小时）
- **热度分数**：综合访问次数和时间衰减因子的评分指标
- **最后访问时间**：用于计算时间衰减

### 2. LRU 淘汰策略

为避免统计信息无限增长，系统采用 LRU（Least Recently Used）策略：
- 维护固定容量的统计信息池（默认 1000 条）
- 当容量达到上限时，自动淘汰最久未访问的统计信息
- 保证内存占用可控

### 3. 热门查询识别

系统根据以下规则识别热门查询：
- **访问次数阈值**：访问次数 >= 配置的阈值（默认 5 次）
- **热度分数排序**：按热度分数降序排列
- **时间衰减**：最近访问的查询权重更高

热度分数计算公式：
```
hotScore = accessCount × e^(-secondsSinceLastAccess / 3600)
```

### 4. 自动预热任务

系统定期执行缓存预热任务（默认每 30 分钟）：
1. 识别前 N 个热门查询（默认 20 个）
2. 检查缓存是否已存在
3. 对未缓存的热门查询触发预加载
4. 记录预热统计信息

## 配置说明

### application.yml 配置

```yaml
search:
  automation:
    cache:
      predictive:
        enabled: true                       # 是否启用预测性缓存
        maxStatisticsSize: 1000             # 最大统计信息数量（LRU 容量）
        hotQueryThreshold: 5                # 热门查询阈值（访问次数）
        preloadTopN: 20                     # 预加载前 N 个热门查询
        warmupIntervalMinutes: 30           # 预热间隔时间（分钟）
        warmupCacheTtlHours: 24             # 预热缓存 TTL（小时）
        warmupOnStartup: false              # 是否在启动时预热
```

### 配置参数说明

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `enabled` | boolean | true | 是否启用预测性缓存功能 |
| `maxStatisticsSize` | int | 1000 | LRU 容量，超过此数量将淘汰最久未访问的统计信息 |
| `hotQueryThreshold` | int | 5 | 热门查询的最低访问次数阈值 |
| `preloadTopN` | int | 20 | 每次预热任务预加载的热门查询数量 |
| `warmupIntervalMinutes` | int | 30 | 自动预热任务的执行间隔（分钟） |
| `warmupCacheTtlHours` | int | 24 | 预热缓存的过期时间（小时） |
| `warmupOnStartup` | boolean | false | 是否在应用启动时立即执行预热 |

## REST API

### 1. 获取缓存统计信息

```http
GET /api/v1/cache/statistics
```

**响应示例：**
```json
{
  "enabled": true,
  "totalQueries": 156,
  "maxStatisticsSize": 1000,
  "hotQueryThreshold": 5,
  "preloadTopN": 20,
  "top10HotQueries": [
    {
      "engine": "google",
      "keyword": "java",
      "accessCount": 45,
      "hotScore": 42.3
    },
    {
      "engine": "google",
      "keyword": "python",
      "accessCount": 38,
      "hotScore": 35.7
    }
  ]
}
```

### 2. 获取热门查询列表

```http
GET /api/v1/cache/hot-queries?topN=20
```

**查询参数：**
- `topN`（可选）：返回前 N 个热门查询，默认 20

**响应示例：**
```json
[
  {
    "engine": "google",
    "keyword": "java",
    "accessCount": 45,
    "lastAccessTime": "2024-01-15T10:30:00Z",
    "firstAccessTime": "2024-01-10T08:00:00Z"
  },
  {
    "engine": "google",
    "keyword": "python",
    "accessCount": 38,
    "lastAccessTime": "2024-01-15T10:25:00Z",
    "firstAccessTime": "2024-01-11T09:15:00Z"
  }
]
```

### 3. 获取预加载建议

```http
GET /api/v1/cache/preload-suggestions
```

返回需要预加载的热门查询列表（缓存不存在且热度高）。

### 4. 手动触发预热

```http
POST /api/v1/cache/warmup
```

**响应示例：**
```json
{
  "status": "success",
  "message": "缓存预热任务已触发"
}
```

### 5. 清空统计信息

```http
DELETE /api/v1/cache/statistics
```

**响应示例：**
```json
{
  "status": "success",
  "message": "查询统计信息已清空"
}
```

## 使用示例

### 编程方式集成

```java
@Service
public class SearchService {
    
    private final PredictiveCacheService predictiveCacheService;
    private final SearchOrchestrator searchOrchestrator;
    
    public List<SearchResult> search(String engine, String keyword) {
        // 1. 记录查询访问（用于统计）
        predictiveCacheService.recordQueryAccess(engine, keyword);
        
        // 2. 执行搜索（会自动使用缓存）
        SearchQuery query = new SearchQuery(keyword);
        return searchOrchestrator.executeSearch(engine, query);
    }
    
    // 手动预加载热门查询
    public void preloadHotQueries() {
        List<QueryStatistics> suggestions = predictiveCacheService.getPreloadSuggestions();
        
        for (QueryStatistics stats : suggestions) {
            predictiveCacheService.preloadQuery(
                stats.getEngine(),
                stats.getKeyword(),
                query -> searchOrchestrator.executeSearch(stats.getEngine(), query)
            );
        }
    }
}
```

## 性能指标

### 预期效果

- **缓存命中率提升**：从 30% 提升到 70%
- **平均响应时间**：热门查询响应时间降低 80%
- **系统吞吐量**：提升 2-3 倍

### 监控指标

系统自动记录以下指标：
- `cache.predictive.statistics.total`：总统计信息数量
- `cache.predictive.hot_queries.count`：热门查询数量
- `cache.predictive.warmup.success`：预热成功次数
- `cache.predictive.warmup.failure`：预热失败次数

## 最佳实践

### 1. 合理设置阈值

根据业务特点调整热门查询阈值：
- **高流量系统**：提高阈值（如 10-20 次），避免预热过多查询
- **低流量系统**：降低阈值（如 3-5 次），提高缓存覆盖率

### 2. 调整预热间隔

根据查询模式变化频率调整预热间隔：
- **查询模式稳定**：延长间隔（如 60 分钟），减少系统开销
- **查询模式多变**：缩短间隔（如 15 分钟），快速响应变化

### 3. 监控统计信息容量

定期检查统计信息数量：
- 如果频繁触发 LRU 淘汰，考虑增加 `maxStatisticsSize`
- 如果统计信息数量远低于容量，考虑降低 `maxStatisticsSize` 节省内存

### 4. 结合业务场景

针对特定业务场景优化：
- **搜索引擎对比**：为每个引擎单独配置阈值
- **时段性流量**：在高峰时段前手动触发预热
- **特定关键词**：手动预加载重要关键词

## 故障排查

### 问题：预热任务未执行

**可能原因：**
1. `enabled` 配置为 false
2. 没有满足阈值的热门查询
3. 定时任务线程池已满

**解决方案：**
1. 检查配置：`search.automation.cache.predictive.enabled`
2. 降低热门查询阈值：`hotQueryThreshold`
3. 增加定时任务线程池大小：`spring.task.scheduling.pool.size`

### 问题：统计信息丢失

**可能原因：**
1. 触发了 LRU 淘汰
2. 手动清空了统计信息
3. 应用重启（统计信息存储在内存中）

**解决方案：**
1. 增加 `maxStatisticsSize`
2. 避免频繁清空统计信息
3. 考虑将统计信息持久化到 Redis（未来增强）

### 问题：预热效果不明显

**可能原因：**
1. 预热的查询不是真正的热门查询
2. 预热间隔过长，缓存已过期
3. 缓存 TTL 设置过短

**解决方案：**
1. 调整热度分数计算算法
2. 缩短预热间隔
3. 延长缓存 TTL：`warmupCacheTtlHours`

## 未来增强

1. **持久化统计信息**：将统计信息存储到 Redis，支持跨实例共享和重启恢复
2. **智能预测算法**：引入机器学习模型，预测未来热门查询
3. **分时段预热**：根据历史数据识别高峰时段，提前预热
4. **自适应阈值**：根据系统负载自动调整热门查询阈值
5. **预热优先级**：为不同查询设置预热优先级，优先预热高价值查询

## 参考资料

- [设计文档 - 设计特性 6：性能优化](../design.md#设计特性-6性能优化)
- [任务列表 - 17.2 预测性缓存](../.kiro/specs/selenium-search-automation/tasks.md)
- [缓存服务接口](../search-domain/src/main/java/com/zhixiaoyuan/search/domain/service/CacheService.java)
