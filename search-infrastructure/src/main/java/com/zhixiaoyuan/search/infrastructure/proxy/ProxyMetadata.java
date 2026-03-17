package com.zhixiaoyuan.search.infrastructure.proxy;

import lombok.Getter;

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
@Getter
public class ProxyMetadata implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 代理地址
     */
    private final String address;
    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 成功次数
     */
    private int successCount = 0;
    /**
     * 失败次数
     */
    private int failureCount = 0;
    /**
     * 连续失败次数
     */
    private int consecutiveFailures = 0;

    /**
     * 最后使用时间
     */
    private Instant lastUsedAt;
    /**
     * 最后成功时间
     */
    private Instant lastSuccessAt;
    /**
     * 最后失败时间
     */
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

    @Override
    public String toString() {
        return String.format(
                "ProxyMetadata{address='%s', success=%d, failure=%d, consecutiveFailures=%d, successRate=%.2f}",
                address, successCount, failureCount, consecutiveFailures, getSuccessRate()
        );
    }
}
