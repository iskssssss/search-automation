# 僵尸进程清理器配置指南

## 概述

僵尸进程清理器是系统的重要组件，用于定期扫描并清理孤儿 chromedriver/geckodriver 进程，防止进程泄漏导致的资源耗尽。

**设计特性 3：反爬对抗 - 僵尸进程清理**
**需求：3.2, 设计特性 3**

## 配置项说明

### 1. enableZombieProcessCleaner

**类型**：`boolean`  
**默认值**：`true`  
**说明**：是否启用僵尸进程清理器

**使用场景**：
- **启用（true）**：生产环境和长时间运行的开发环境，推荐启用
- **禁用（false）**：短期测试或调试场景，可以临时禁用

**示例**：
```yaml
search.automation.webDriver.enableZombieProcessCleaner: true
```

### 2. zombieProcessCleanerIntervalMs

**类型**：`long`  
**默认值**：`300000`（5 分钟）  
**单位**：毫秒  
**说明**：定时任务执行间隔

**推荐值**：
- **开发环境**：60000 - 120000（1-2 分钟）
- **测试环境**：180000 - 300000（3-5 分钟）
- **生产环境**：300000 - 600000（5-10 分钟）

**注意事项**：
- 间隔过短会增加系统开销（频繁执行 OS 命令）
- 间隔过长可能导致僵尸进程积累，占用系统资源
- 建议根据系统负载和进程泄漏频率调整

**示例**：
```yaml
# 开发环境：1 分钟
search.automation.webDriver.zombieProcessCleanerIntervalMs: 60000

# 生产环境：5 分钟
search.automation.webDriver.zombieProcessCleanerIntervalMs: 300000
```

### 3. zombieProcessThresholdSeconds

**类型**：`long`  
**默认值**：`3600`（1 小时）  
**单位**：秒  
**说明**：僵尸进程判定阈值，运行时间超过此阈值的进程将被清理

**推荐值**：
- **开发环境**：600 - 1800（10-30 分钟）
- **测试环境**：1800 - 3600（30-60 分钟）
- **生产环境**：3600 - 7200（1-2 小时）

**注意事项**：
- 阈值过小可能误杀正常的长时间运行进程
- 阈值过大可能导致僵尸进程长时间占用资源
- 建议根据实际搜索任务的平均执行时间设置（通常搜索任务不超过 5 分钟）

**示例**：
```yaml
# 开发环境：10 分钟
search.automation.webDriver.zombieProcessThresholdSeconds: 600

# 生产环境：1 小时
search.automation.webDriver.zombieProcessThresholdSeconds: 3600
```

## 日志级别配置

### 推荐日志级别

**开发环境**：
```yaml
logging:
  level:
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: DEBUG
```

**生产环境**：
```yaml
logging:
  level:
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: INFO
```

### 日志输出说明

#### INFO 级别日志

- **启动日志**：
  ```
  ZombieProcessCleaner 已启动，清理间隔: 300000 毫秒，僵尸进程阈值: 3600 秒
  ```

- **清理成功日志**：
  ```
  僵尸进程清理完成，共清理 2 个进程
  成功清理僵尸进程 PID=12345
  ```

#### WARN 级别日志

- **发现僵尸进程**：
  ```
  发现僵尸进程 PID=12345, 运行时间=4500 秒 (阈值=3600 秒)
  ```

- **命令执行异常**：
  ```
  pgrep 命令执行异常，退出码: 1
  ```

#### ERROR 级别日志

- **清理失败**：
  ```
  清理僵尸进程失败 PID=12345
  僵尸进程清理失败
  ```

#### DEBUG 级别日志

- **扫描过程**：
  ```
  开始扫描僵尸进程...
  发现 5 个 chromedriver 进程
  进程 PID=12345 运行时间=1800 秒，未超过阈值
  未发现僵尸进程
  ```

## 环境配置示例

### 开发环境（application-dev.yml）

```yaml
search:
  automation:
    webDriver:
      enableZombieProcessCleaner: true
      zombieProcessCleanerIntervalMs: 60000  # 1 分钟
      zombieProcessThresholdSeconds: 600  # 10 分钟

logging:
  level:
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: DEBUG
```

**特点**：
- 更频繁的清理（1 分钟）
- 更短的阈值（10 分钟）
- 详细的 DEBUG 日志

### 测试环境（application-test.yml）

```yaml
search:
  automation:
    webDriver:
      enableZombieProcessCleaner: true
      zombieProcessCleanerIntervalMs: 180000  # 3 分钟
      zombieProcessThresholdSeconds: 1800  # 30 分钟

logging:
  level:
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: INFO
```

**特点**：
- 适中的清理频率（3 分钟）
- 适中的阈值（30 分钟）
- INFO 级别日志

### 生产环境（application-production.yml）

```yaml
search:
  automation:
    webDriver:
      enableZombieProcessCleaner: true
      zombieProcessCleanerIntervalMs: 300000  # 5 分钟
      zombieProcessThresholdSeconds: 3600  # 1 小时

logging:
  level:
    com.zhixiaoyuan.search.infrastructure.driver.ZombieProcessCleaner: INFO
  file:
    name: /var/log/search-automation/application.log
```

**特点**：
- 标准清理频率（5 分钟）
- 保守的阈值（1 小时）
- INFO 级别日志，输出到文件

## 监控和告警

### 推荐监控指标

1. **清理的进程数量**：
   - 监控每次清理的进程数量
   - 如果持续出现大量僵尸进程，说明可能存在进程泄漏问题

2. **清理失败次数**：
   - 监控清理失败的次数
   - 如果频繁失败，可能需要检查权限或系统状态

3. **清理器运行状态**：
   - 监控清理器是否正常运行
   - 可以通过日志或健康检查端点监控

### 告警规则建议

1. **僵尸进程数量告警**：
   - 条件：单次清理进程数 > 10
   - 级别：WARNING
   - 说明：可能存在进程泄漏问题

2. **清理失败告警**：
   - 条件：连续 3 次清理失败
   - 级别：ERROR
   - 说明：清理器可能无法正常工作

3. **清理器停止告警**：
   - 条件：超过 2 个清理周期未执行
   - 级别：CRITICAL
   - 说明：清理器可能已停止

## 故障排查

### 问题 1：清理器未启动

**症状**：日志中没有 "ZombieProcessCleaner 已启动" 消息

**可能原因**：
1. `enableZombieProcessCleaner` 配置为 `false`
2. Spring 调度器未启用
3. Bean 未正确注册

**解决方案**：
1. 检查配置文件，确保 `enableZombieProcessCleaner: true`
2. 确保主类上有 `@EnableScheduling` 注解
3. 检查 Spring 日志，确认 Bean 是否正确加载

### 问题 2：清理失败

**症状**：日志中出现 "清理僵尸进程失败" 错误

**可能原因**：
1. 权限不足（无法执行 kill/taskkill 命令）
2. 进程已不存在
3. 系统命令不可用

**解决方案**：
1. 确保应用有足够的权限执行系统命令
2. 检查 ERROR 日志中的详细错误信息
3. 手动测试系统命令是否可用（pgrep, kill, tasklist, taskkill）

### 问题 3：误杀正常进程

**症状**：正常运行的 WebDriver 进程被清理

**可能原因**：
1. `zombieProcessThresholdSeconds` 设置过小
2. 搜索任务执行时间超过阈值

**解决方案**：
1. 增加 `zombieProcessThresholdSeconds` 的值
2. 分析搜索任务的平均执行时间，设置合理的阈值
3. 考虑使用更精确的进程识别逻辑（如检查进程的父进程）

## 性能影响

### 资源消耗

- **CPU**：每次扫描消耗约 0.1-0.5% CPU（取决于进程数量）
- **内存**：几乎无额外内存消耗
- **I/O**：执行系统命令会产生少量 I/O

### 性能优化建议

1. **调整清理间隔**：
   - 如果系统负载高，可以适当增加清理间隔
   - 如果进程泄漏频繁，可以适当减少清理间隔

2. **优化日志级别**：
   - 生产环境使用 INFO 级别，避免 DEBUG 日志的性能开销

3. **监控系统资源**：
   - 定期检查系统资源使用情况
   - 如果发现清理器占用过多资源，考虑调整配置

## 最佳实践

1. **根据环境调整配置**：
   - 开发环境：频繁清理 + 短阈值 + 详细日志
   - 生产环境：适度清理 + 保守阈值 + 简洁日志

2. **定期检查日志**：
   - 关注 WARN 和 ERROR 级别日志
   - 分析僵尸进程的产生模式

3. **结合监控告警**：
   - 设置合理的告警规则
   - 及时发现和处理异常情况

4. **定期审查配置**：
   - 根据系统运行情况调整配置
   - 优化清理策略

## 相关文档

- 需求文档：`requirements.md` - 需求 3.2
- 设计文档：`design.md` - 设计特性 3
- 实现任务：`tasks.md` - 任务 4.5
