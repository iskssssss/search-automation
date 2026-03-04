package com.zhixiaoyuan.search.monitoring.health;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 搜索引擎健康状态模型
 * 
 * 设计特性 4：金丝雀监测（主动健康检查）
 * 
 * 职责：
 * - 跟踪引擎健康状态（健康/失败）
 * - 跟踪连续失败次数（线程安全）
 * - 记录最后检查时间、最后成功时间、最后失败时间
 * - 提供状态更新方法（recordSuccess 和 recordFailure）
 * 
 * 需求：8.4, 设计特性 4
 * 
 * @author zhixiaoyuan
 */
public class EngineHealthStatus {
    
    /**
     * 搜索引擎名称
     */
    private final String engineName;
    
    /**
     * 当前健康状态
     * true = 健康, false = 失败
     */
    private volatile boolean healthy;
    
    /**
     * 连续失败次数（线程安全）
     */
    private final AtomicInteger consecutiveFailures;
    
    /**
     * 告警触发次数（线程安全）
     * 用于 Prometheus Gauge 指标：engine.health.alert
     */
    private final AtomicInteger alertCount;
    
    /**
     * 最后检查时间
     */
    private volatile Instant lastCheckTime;
    
    /**
     * 最后成功时间
     */
    private volatile Instant lastSuccessTime;
    
    /**
     * 最后失败时间
     */
    private volatile Instant lastFailureTime;
    
    /**
     * 构造函数
     * 
     * @param engineName 搜索引擎名称
     */
    public EngineHealthStatus(String engineName) {
        this.engineName = engineName;
        this.healthy = true;
        this.consecutiveFailures = new AtomicInteger(0);
        this.alertCount = new AtomicInteger(0);
        this.lastCheckTime = Instant.now();
        this.lastSuccessTime = null;
        this.lastFailureTime = null;
    }
    
    /**
     * 记录成功检查
     * 
     * 操作：
     * - 设置健康状态为 true
     * - 重置连续失败次数为 0
     * - 更新最后检查时间和最后成功时间
     */
    public synchronized void recordSuccess() {
        this.healthy = true;
        this.consecutiveFailures.set(0);
        Instant now = Instant.now();
        this.lastCheckTime = now;
        this.lastSuccessTime = now;
    }
    
    /**
     * 记录失败检查
     * 
     * 操作：
     * - 设置健康状态为 false
     * - 增加连续失败次数
     * - 更新最后检查时间和最后失败时间
     * 
     * @return 当前连续失败次数
     */
    public synchronized int recordFailure() {
        this.healthy = false;
        int failures = this.consecutiveFailures.incrementAndGet();
        Instant now = Instant.now();
        this.lastCheckTime = now;
        this.lastFailureTime = now;
        return failures;
    }
    
    /**
     * 获取搜索引擎名称
     */
    public String getEngineName() {
        return engineName;
    }
    
    /**
     * 获取当前健康状态
     * 
     * @return true = 健康, false = 失败
     */
    public boolean isHealthy() {
        return healthy;
    }
    
    /**
     * 获取连续失败次数
     */
    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }
    
    /**
     * 获取告警触发次数
     */
    public int getAlertCount() {
        return alertCount.get();
    }
    
    /**
     * 增加告警计数
     * 
     * @return 当前告警次数
     */
    public int incrementAlertCount() {
        return alertCount.incrementAndGet();
    }
    
    /**
     * 获取最后检查时间
     */
    public Instant getLastCheckTime() {
        return lastCheckTime;
    }
    
    /**
     * 获取最后成功时间
     */
    public Instant getLastSuccessTime() {
        return lastSuccessTime;
    }
    
    /**
     * 获取最后失败时间
     */
    public Instant getLastFailureTime() {
        return lastFailureTime;
    }
    
    /**
     * 重置健康状态（用于手动恢复）
     */
    public synchronized void reset() {
        this.healthy = true;
        this.consecutiveFailures.set(0);
        this.alertCount.set(0);
        this.lastCheckTime = Instant.now();
    }
    
    @Override
    public String toString() {
        return "EngineHealthStatus{" +
                "engineName='" + engineName + '\'' +
                ", healthy=" + healthy +
                ", consecutiveFailures=" + consecutiveFailures.get() +
                ", alertCount=" + alertCount.get() +
                ", lastCheckTime=" + lastCheckTime +
                ", lastSuccessTime=" + lastSuccessTime +
                ", lastFailureTime=" + lastFailureTime +
                '}';
    }
}
