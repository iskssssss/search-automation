package com.zhixiaoyuan.search.infrastructure.proxy;

import java.io.Serializable;
import java.time.Instant;

/**
 * 代理元数据
 * 
 * 跟踪单个代理的使用统计信息：
 * - 成功次数
 * - 失败次数
 * - 连续失败次数
 * - 创建时间
 * - 最后使用时间
 * - 最后成功时间
 * - 最后失败时间
 * 
 * 支持 Redis 序列化存储
 * 
 * 模块：search-infrastructure
 */
public class ProxyMetadata implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private final String address;
    private final Instant createdAt;
    
    private int successCount = 0;
    private int failureCount = 0;
    private int consecutiveFailures = 0;
    
    private Instant lastUsedAt;
    private Instant lastSuccessAt;
    private Instant lastFailureAt;
    
    /**
     * 构造函数
     * 
     * @param address 代理地址
     */
    public ProxyMetadata(String address) {
        this.address = address;
        this.createdAt = Instant.now();
        this.lastUsedAt = this.createdAt;
    }
    
    /**
     * 记录成功
     */
    public void recordSuccess() {
        successCount++;
        consecutiveFailures = 0; // 重置连续失败计数
        lastSuccessAt = Instant.now();
        lastUsedAt = lastSuccessAt;
    }
    
    /**
     * 记录失败
     */
    public void recordFailure() {
        failureCount++;
        consecutiveFailures++;
        lastFailureAt = Instant.now();
        lastUsedAt = lastFailureAt;
    }
    
    /**
     * 获取成功次数
     */
    public int getSuccessCount() {
        return successCount;
    }
    
    /**
     * 获取失败次数
     */
    public int getFailureCount() {
        return failureCount;
    }
    
    /**
     * 获取连续失败次数
     */
    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }
    
    /**
     * 获取失败率（0.0 - 1.0）
     */
    public double getFailureRate() {
        int total = successCount + failureCount;
        if (total == 0) {
            return 0.0;
        }
        return (double) failureCount / total;
    }
    
    /**
     * 获取成功率（0.0 - 1.0）
     */
    public double getSuccessRate() {
        int total = successCount + failureCount;
        if (total == 0) {
            return 0.0;
        }
        return (double) successCount / total;
    }
    
    /**
     * 获取代理地址
     */
    public String getAddress() {
        return address;
    }
    
    /**
     * 获取创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    /**
     * 获取最后使用时间
     */
    public Instant getLastUsedAt() {
        return lastUsedAt;
    }
    
    /**
     * 获取最后成功时间
     */
    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }
    
    /**
     * 获取最后失败时间
     */
    public Instant getLastFailureAt() {
        return lastFailureAt;
    }
    
    @Override
    public String toString() {
        return String.format(
            "ProxyMetadata{address='%s', success=%d, failure=%d, consecutiveFailures=%d, successRate=%.2f}",
            address, successCount, failureCount, consecutiveFailures, getSuccessRate()
        );
    }
}
