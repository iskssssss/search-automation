# WebDriver 对象池实现文档

## 概述

本模块实现了基于 Apache Commons Pool2 的 WebDriver 对象池，采用软重置机制显著降低 WebDriver 启动开销。

**设计特性 1：资源复用 - 软重置机制**
- 归还时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank
- 只有达到 maxUsageCount 或验证失败时才真正销毁
- 预期效果：降低 90% 的 WebDriver 启动开销

## 核心组件

### 1. DriverMetadata
**职责**：跟踪 WebDriver 实例的使用情况和生命周期信息

**核心功能**：
- 使用 AtomicInteger 线程安全地跟踪使用次数
- 记录创建时间
- 计算存活时长

**使用示例**：
```java
DriverMetadata metadata = new DriverMetadata();
int count = metadata.incrementUsageCount();
long age = metadata.getAgeInSeconds();
```

### 2. DriverKey
**职责**：作为对象池的键，区分不同配置的 WebDriver 实例

**核心功能**：
- 使用 Java Record 实现不可变键值对象
- 组合浏览器类型和设备类型
- 提供便捷的工厂方法

**使用示例**：
```java
DriverKey key1 = DriverKey.desktopChrome();
DriverKey key2 = new DriverKey(BrowserType.CHROME, DeviceType.MOBILE);
```

### 3. SoftResetHelper
**职责**：提供 WebDriver 软重置功能

**软重置步骤**：
1. 清除所有 Cookies（通过 JavaScript）
2. 清除 LocalStorage 和 SessionStorage
3. 导航到 about:blank 释放页面资源
4. 等待页面加载完成（ReadyState = complete）

**使用示例**：
```java
try {
    SoftResetHelper.performSoftReset(driver);
    boolean isValid = SoftResetHelper.validateSoftReset(driver);
} catch (SoftResetException e) {
    // 软重置失败，需要销毁 Driver
}
```

### 4. WebDriverFactory
**职责**：实现 Apache Commons Pool2 的 KeyedPooledObjectFactory 接口

**核心方法**：
- `create(DriverKey)`: 创建新的 WebDriver 实例
- `wrap(BrowserDriver)`: 包装为 PooledObject
- `validateObject(...)`: 验证 Driver 是否可用
- `destroyObject(...)`: 销毁 Driver 实例

### 5. WebDriverPool
**职责**：管理 WebDriver 对象池，提供借用和归还接口

**核心功能**：
- 基于 GenericKeyedObjectPool 实现
- 借用时增加使用计数
- 归还时判断是否软重置或销毁
- 支持预热机制
- 提供统计信息

**使用示例**：
```java
@Autowired
private WebDriverPool pool;

// 借用 Driver
DriverKey key = DriverKey.desktopChrome();
BrowserDriver driver = pool.borrowObject(key);

try {
    // 使用 Driver 执行搜索
    driver.navigate("https://www.google.com");
    // ...
} finally {
    // 归还 Driver（自动软重置）
    pool.returnObject(key, driver);
}

// 获取统计信息
Map<String, Object> stats = pool.getPoolStatistics();
System.out.println("Active: " + stats.get("activeCount"));
System.out.println("Average usage: " + stats.get("averageUsageCount"));
```

### 6. WebDriverPoolConfig
**职责**：配置对象池参数

**核心配置项**：
- `maxUsageCount`: 最大使用次数（默认 100）
- `maxTotalPerKey`: 每个键的最大实例数（默认 10）
- `maxIdlePerKey`: 每个键的最大空闲实例数（默认 5）
- `minIdlePerKey`: 每个键的最小空闲实例数（默认 2）
- `enableWarmup`: 是否启用预热（默认 true）

## 软重置机制详解

### 为什么需要软重置？

传统方式：每次使用后关闭浏览器，下次使用时重新启动
- 启动耗时：3-5 秒
- 资源消耗：大量 CPU 和内存

软重置方式：清除状态但不关闭浏览器
- 重置耗时：< 0.5 秒
- 资源消耗：极小
- 性能提升：80-90%

### 软重置 vs 完全销毁

**软重置触发条件**：
- 使用次数 < maxUsageCount
- 软重置执行成功
- 验证通过

**完全销毁触发条件**：
- 使用次数 >= maxUsageCount
- 软重置失败
- 验证失败

### 软重置流程图

```
归还 Driver
    ↓
检查使用次数
    ↓
┌─────────────────────┐
│ 使用次数 >= 100?    │
└─────────────────────┘
    ↓ 是              ↓ 否
销毁并创建新实例    执行软重置
                        ↓
                    验证成功?
                        ↓ 是              ↓ 否
                    归还到池中        销毁并创建新实例
```

## 配置示例

```yaml
search:
  automation:
    webdriver:
      pool:
        # 软重置配置
        max-usage-count: 100
        
        # 容量配置
        max-total-per-key: 10
        max-idle-per-key: 5
        min-idle-per-key: 2
        
        # 验证配置
        test-on-borrow: true
        test-on-return: true
        
        # 预热配置
        enable-warmup: true
        warmup-count: 2
```

## 性能优化建议

### 高并发场景
```yaml
max-total-per-key: 20
max-idle-per-key: 10
warmup-count: 5
```

### 资源受限场景
```yaml
max-total-per-key: 5
max-idle-per-key: 2
warmup-count: 1
```

### 稳定性优先场景
```yaml
max-usage-count: 50
test-while-idle: true
min-evictable-idle-time-millis: 180000
```

### 性能优先场景
```yaml
max-usage-count: 200
test-while-idle: false
min-evictable-idle-time-millis: 600000
```

## 监控指标

通过 `getPoolStatistics()` 方法获取：

- `activeCount`: 活跃实例数
- `idleCount`: 空闲实例数
- `totalDrivers`: 总实例数
- `averageUsageCount`: 平均使用次数
- `maxUsageCount`: 最大使用次数
- `averageAgeInSeconds`: 平均存活时间

## 故障排查

### 问题 1: 软重置频繁失败
**原因**：Driver 状态异常或网络问题
**解决**：
- 检查日志中的 SoftResetException
- 降低 maxUsageCount
- 增加验证频率

### 问题 2: 池满导致等待
**原因**：并发请求超过池容量
**解决**：
- 增加 maxTotalPerKey
- 增加 maxWaitMillis
- 检查是否有 Driver 泄漏

### 问题 3: 内存占用过高
**原因**：空闲实例过多
**解决**：
- 减少 maxIdlePerKey
- 减少 minEvictableIdleTimeMillis
- 启用 test-while-idle

## 测试建议

### 单元测试
- 测试 DriverMetadata 的使用计数
- 测试 SoftResetHelper 的重置逻辑
- 测试 WebDriverFactory 的创建和销毁

### 集成测试
- 测试对象池的借用和归还
- 测试软重置机制
- 测试达到 maxUsageCount 后的销毁

### 属性测试
- 验证池中实例数不超过最大值
- 验证借用和归还操作的正确性
- 验证软重置机制正常工作

## 依赖关系

```
WebDriverPool
    ├── WebDriverFactory
    │   └── BrowserDriverFactory
    ├── WebDriverPoolConfig
    ├── DriverMetadata
    ├── DriverKey
    └── SoftResetHelper
        └── SoftResetException
```

## 相关文档

- [Apache Commons Pool2 文档](https://commons.apache.org/proper/commons-pool/apidocs/org/apache/commons/pool2/package-summary.html)
- [设计文档](../../../../../.kiro/specs/selenium-search-automation/design.md)
- [任务列表](../../../../../.kiro/specs/selenium-search-automation/tasks.md)
- [需求文档](../../../../../.kiro/specs/selenium-search-automation/requirements.md)
