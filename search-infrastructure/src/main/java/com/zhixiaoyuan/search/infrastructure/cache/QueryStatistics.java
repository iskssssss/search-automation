package com.zhixiaoyuan.search.infrastructure.cache;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.time.Instant;

/**
 * 查询统计信息
 * 
 * 用于跟踪查询的访问频率和最后访问时间，支持预测性缓存决策
 * 支持 Redis 序列化存储
 * 
 * 模块：search-infrastructure
 * 设计特性 6：性能优化 - 预测性缓存
 */
public class QueryStatistics implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private final String engine;
    private final String keyword;
    private long accessCount;
    private Instant lastAccessTime;
    private Instant firstAccessTime;
    
    public QueryStatistics(String engine, String keyword) {
        this.engine = engine;
        this.keyword = keyword;
        this.accessCount = 0;
        this.firstAccessTime = Instant.now();
        this.lastAccessTime = Instant.now();
    }

    @JsonCreator
    public QueryStatistics(
            @JsonProperty("engine") String engine,
            @JsonProperty("keyword") String keyword,
            @JsonProperty("accessCount") long accessCount,
            @JsonProperty("lastAccessTime") Instant lastAccessTime,
            @JsonProperty("firstAccessTime") Instant firstAccessTime
    ) {
        this.engine = engine;
        this.keyword = keyword;
        this.accessCount = accessCount;
        this.lastAccessTime = lastAccessTime;
        this.firstAccessTime = firstAccessTime;
    }
    
    /**
     * 记录一次访问
     */
    public void recordAccess() {
        accessCount++;
        lastAccessTime = Instant.now();
    }
    
    /**
     * 获取访问频率（次/小时）
     */
    public double getAccessFrequency() {
        long durationSeconds = java.time.Duration.between(firstAccessTime, Instant.now()).getSeconds();
        if (durationSeconds == 0) {
            return accessCount;
        }
        double hours = durationSeconds / 3600.0;
        return accessCount / Math.max(hours, 0.01); // 避免除以0
    }
    
    /**
     * 计算热度分数（用于排序）
     * 
     * 热度分数 = 访问次数 * 时间衰减因子
     * 时间衰减因子：最近访问的查询权重更高
     */
    public double getHotScore() {
        long secondsSinceLastAccess = java.time.Duration.between(lastAccessTime, Instant.now()).getSeconds();
        double timeDecayFactor = Math.exp(-secondsSinceLastAccess / 3600.0); // 1小时衰减
        return accessCount * timeDecayFactor;
    }
    
    public String getEngine() {
        return engine;
    }
    
    public String getKeyword() {
        return keyword;
    }
    
    public long getAccessCount() {
        return accessCount;
    }
    
    public Instant getLastAccessTime() {
        return lastAccessTime;
    }
    
    public Instant getFirstAccessTime() {
        return firstAccessTime;
    }
    
    @Override
    public String toString() {
        return String.format("QueryStatistics{engine='%s', keyword='%s', count=%d, frequency=%.2f/h, hotScore=%.2f}",
                engine, keyword, accessCount, getAccessFrequency(), getHotScore());
    }
}
