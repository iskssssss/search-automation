# 连接池预热功能文档

## 概述

连接池预热（Connection Pool Warm-up）是设计特性 6 的核心功能之一，旨在通过应用启动时预创建 WebDriver 实例来显著降低首次请求的延迟，提升系统性能和用户体验。

## 设计目标

- **降低冷启动延迟**：WebDriver 实例创建耗时 3-5 秒，预热可将首次请求延迟降低至 1 秒以内
- **按使用频率优化**：支持为不同配置（桌面/移动/平板）预热不同数量的实例
- **自动健康检查**：定期检测并替换失效的实例，确保池中实例始终可用
- **提升用户体验**：避免用户在首次请求时等待过长时间

## 核心功能

### 1. 应用启动时预创建实例

在 Spring Boot 应用启动完成后（`@PostConstruct`），自动触发预热流程：

```java
@PostConstruct
public void init() {
    if (config.isEnableWarmup()) {
        warmUp();
    }
    
    if (config.isEnableHealthCheck()) {
        startHealthCheck();
    }
}
```

### 2. 支持按使用频率预热不同配置

#### 默认预热策略

如果未配置 `warmupConfigs`，系统使用默认策略：预热桌面 Chrome 配置（最常用）

```yaml
search:
  automation:
    webDriver:
      pool:
        enableWarmup: true
        warmupCount: 2  # 预热 2 个桌面 Chrome 实例
```

#### 按配置预热策略

支持为不同配置指定预热数量，根据实际使用频率优化：

```yaml
search:
  automation:
    webDriver:
      pool:
        enableWarmup: true
        warmupConfigs:
          desktop-chrome: 3   # 预热 3 个桌面 Chrome 实例（最常用）
          mobile-chrome: 2    # 预热 2 个移动 Chrome 实例
          tablet-chrome: 1    # 预热 1 个平板 Chrome 实例
```

**支持的配置键格式**：
- `desktop-chrome`：桌面 Chrome
- `mobile-chrome`：移动 Chrome
- `tablet-chrome`：平板 Chrome
- `desktop-firefox`：桌面 Firefox
- `mobile-firefox`：移动 Firefox
- `desktop-edge`：桌面 Edge

### 3. 定期健康检查并替换失效实例

#### 健康检查机制

系统使用独立的调度器定期检查池中实例的健康状态：

```yaml
search:
  automation:
    webDriver:
      pool:
        enableHealthCheck: true
        healthCheckIntervalMillis: 300000  # 5 分钟检查一次
```

#### 健康检查标准

每个 Driver 实例需要通过以下检查：

1. **URL 获取测试**：能够成功获取当前 URL
2. **JavaScript 执行测试**：能够执行简单的 JavaScript 脚本

```java
private boolean isDriverHealthy(BrowserDriver driver) {
    try {
        // 检查 1: 获取当前 URL
        String currentUrl = driver.getCurrentUrl();
        if (currentUrl == null) {
            return false;
        }
        
        // 检查 2: 执行简单的 JavaScript
        Object result = driver.executeScript("return true;");
        if (!Boolean.TRUE.equals(result)) {
            return false;
        }
        
        return true;
        
    } catch (Exception e) {
        return false;
    }
}
```

#### 失效实例处理

当检测到失效实例时：

1. 从元数据映射中移除
2. 尝试关闭失效的 Driver
3. 触发对象池的驱逐检查（`pool.evict()`）
4. 对象池会自动创建新实例补充

## 配置说明

### 完整配置示例

```yaml
search:
  automation:
    webDriver:
      pool:
        # 基础配置
        maxUsageCount: 100                  # 最大使用次数（达到后销毁）
        maxTotalPerKey: 10                  # 每个键的最大实例数
        maxIdlePerKey: 5                    # 每个键的最大空闲实例数
        minIdlePerKey: 2                    # 每个键的最小空闲实例数
        
        # 预热配置
        enableWarmup: true                  # 是否启用预热
        warmupCount: 2                      # 默认预热实例数量
        warmupConfigs:                      # 按使用频率预热不同配置
          desktop-chrome: 3                 # 预热 3 个桌面 Chrome 实例
          mobile-chrome: 2                  # 预热 2 个移动 Chrome 实例
          tablet-chrome: 1                  # 预热 1 个平板 Chrome 实例
        
        # 健康检查配置
        enableHealthCheck: true             # 是否启用定期健康检查
        healthCheckIntervalMillis: 300000   # 健康检查间隔（毫秒，默认 5 分钟）
```

### 配置参数说明

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `enableWarmup` | boolean | true | 是否启用预热 |
| `warmupCount` | int | 2 | 默认预热实例数量 |
| `warmupConfigs` | Map<String, Integer> | {} | 按配置预热映射 |
| `enableHealthCheck` | boolean | true | 是否启用健康检查 |
| `healthCheckIntervalMillis` | long | 300000 | 健康检查间隔（毫秒） |

## 性能优化效果

### 预期性能提升

| 场景 | 无预热 | 有预热 | 提升 |
|------|--------|--------|------|
| 首次请求延迟 | 3-5 秒 | < 1 秒 | 80% |
| 冷启动时间 | 5 秒 | 1 秒 | 80% |
| 用户体验 | 较差 | 良好 | 显著提升 |

### 资源消耗

- **内存消耗**：每个 Chrome 实例约 100-200 MB
- **启动时间**：预热 3 个实例约需 10-15 秒
- **CPU 消耗**：启动时 CPU 使用率较高，稳定后恢复正常

## 使用建议

### 生产环境配置建议

```yaml
search:
  automation:
    webDriver:
      pool:
        enableWarmup: true
        warmupConfigs:
          desktop-chrome: 5   # 根据实际流量调整
          mobile-chrome: 3
        enableHealthCheck: true
        healthCheckIntervalMillis: 300000  # 5 分钟
```

### 开发环境配置建议

```yaml
search:
  automation:
    webDriver:
      pool:
        enableWarmup: true
        warmupCount: 1        # 减少资源消耗
        enableHealthCheck: false  # 开发环境可禁用
```

### 测试环境配置建议

```yaml
search:
  automation:
    webDriver:
      pool:
        enableWarmup: false   # 测试时禁用预热
        enableHealthCheck: false
```

## 监控指标

### 对象池统计

通过 `WebDriverPool.getPoolStatistics()` 获取：

```java
Map<String, Object> stats = pool.getPoolStatistics();
// 返回：
// - activeCount: 活跃实例数
// - idleCount: 空闲实例数
// - totalDrivers: 总实例数
// - averageUsageCount: 平均使用次数
// - maxUsageCount: 最大使用次数
// - averageAgeInSeconds: 平均存活时间
```

### 日志监控

预热和健康检查会输出详细日志：

```
INFO  - WebDriverPool 初始化完成: maxUsageCount=100, maxTotalPerKey=10
INFO  - 开始预热对象池
INFO  - 开始预热配置: key=desktop-chrome, count=3
INFO  - 预热实例创建成功: key=desktop-chrome, index=1/3
INFO  - 配置预热完成: key=desktop-chrome, successCount=3/3
INFO  - 对象池预热完成
INFO  - 健康检查调度器已启动: intervalMillis=300000
DEBUG - 开始执行健康检查
DEBUG - 健康检查完成: totalChecked=5, failedCount=0
```

## 故障排查

### 预热失败

**症状**：启动日志显示预热失败

**可能原因**：
1. ChromeDriver 未安装或路径不正确
2. 系统资源不足（内存/CPU）
3. 防火墙或安全软件阻止

**解决方案**：
1. 检查 ChromeDriver 安装：`chromedriver --version`
2. 增加系统资源配置
3. 检查防火墙设置

### 健康检查频繁失败

**症状**：日志显示大量 Driver 失效

**可能原因**：
1. 网络不稳定
2. Chrome 版本与 ChromeDriver 不匹配
3. 系统资源不足

**解决方案**：
1. 检查网络连接
2. 更新 ChromeDriver 版本
3. 增加健康检查间隔：`healthCheckIntervalMillis: 600000`（10 分钟）

### 预热耗时过长

**症状**：应用启动时间过长

**可能原因**：
1. 预热实例数量过多
2. 系统资源不足

**解决方案**：
1. 减少预热数量：`warmupCount: 1`
2. 使用按配置预热，只预热常用配置
3. 考虑禁用预热：`enableWarmup: false`

## 最佳实践

1. **根据实际流量调整预热数量**：监控实际使用情况，调整各配置的预热数量
2. **生产环境启用健康检查**：确保池中实例始终可用
3. **合理设置健康检查间隔**：平衡资源消耗和检测及时性
4. **监控对象池统计**：定期检查对象池状态，及时发现问题
5. **测试环境禁用预热**：加快测试执行速度

## 相关文档

- [软重置机制文档](./soft-reset-mechanism.md)
- [对象池配置文档](./object-pool-configuration.md)
- [性能优化指南](./performance-optimization-guide.md)

## 版本历史

- **v1.0.0**（2024-01）：初始版本，实现基础预热和健康检查功能
