package com.zhixiaoyuan.search.infrastructure.pool;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Driver 元数据类
 * 
 * 用于跟踪 WebDriver 实例的使用情况和生命周期信息
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * - 跟踪每个 Driver 的使用次数
 * - 记录创建时间
 * - 支持线程安全的使用计数
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
public class DriverMetadata {
    
    /**
     * 使用次数计数器（线程安全）
     */
    private final AtomicInteger usageCount;
    
    /**
     * Driver 创建时间
     */
    private final Instant createdAt;
    
    /**
     * 构造函数
     */
    public DriverMetadata() {
        this.usageCount = new AtomicInteger(0);
        this.createdAt = Instant.now();
    }
    
    /**
     * 增加使用次数
     * 
     * @return 增加后的使用次数
     */
    public int incrementUsageCount() {
        return usageCount.incrementAndGet();
    }
    
    /**
     * 获取当前使用次数
     * 
     * @return 使用次数
     */
    public int getUsageCount() {
        return usageCount.get();
    }
    
    /**
     * 获取创建时间
     * 
     * @return 创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    /**
     * 获取 Driver 存活时长（秒）
     * 
     * @return 存活时长（秒）
     */
    public long getAgeInSeconds() {
        return Instant.now().getEpochSecond() - createdAt.getEpochSecond();
    }
    
    /**
     * 重置使用次数（用于测试）
     */
    void resetUsageCount() {
        usageCount.set(0);
    }
    
    @Override
    public String toString() {
        return String.format("DriverMetadata{usageCount=%d, createdAt=%s, ageInSeconds=%d}",
                usageCount.get(), createdAt, getAgeInSeconds());
    }
}
