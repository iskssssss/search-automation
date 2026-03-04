package com.zhixiaoyuan.search.infrastructure.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 预测性缓存配置
 * 
 * 模块：search-infrastructure
 * 设计特性 6：性能优化 - 预测性缓存
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.cache.predictive")
public class PredictiveCacheConfig {
    
    /**
     * 是否启用预测性缓存
     */
    private boolean enabled = true;
    
    /**
     * 最大统计信息数量（LRU 容量）
     */
    private int maxStatisticsSize = 1000;
    
    /**
     * 热门查询阈值（访问次数）
     */
    private int hotQueryThreshold = 5;
    
    /**
     * 预加载前 N 个热门查询
     */
    private int preloadTopN = 20;
    
    /**
     * 预热间隔时间（分钟）
     */
    private int warmupIntervalMinutes = 30;
    
    /**
     * 预热缓存 TTL（小时）
     */
    private int warmupCacheTtlHours = 24;
    
    /**
     * 是否在启动时预热
     */
    private boolean warmupOnStartup = false;
    
    // Getters and Setters
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public int getMaxStatisticsSize() {
        return maxStatisticsSize;
    }
    
    public void setMaxStatisticsSize(int maxStatisticsSize) {
        this.maxStatisticsSize = maxStatisticsSize;
    }
    
    public int getHotQueryThreshold() {
        return hotQueryThreshold;
    }
    
    public void setHotQueryThreshold(int hotQueryThreshold) {
        this.hotQueryThreshold = hotQueryThreshold;
    }
    
    public int getPreloadTopN() {
        return preloadTopN;
    }
    
    public void setPreloadTopN(int preloadTopN) {
        this.preloadTopN = preloadTopN;
    }
    
    public int getWarmupIntervalMinutes() {
        return warmupIntervalMinutes;
    }
    
    public void setWarmupIntervalMinutes(int warmupIntervalMinutes) {
        this.warmupIntervalMinutes = warmupIntervalMinutes;
    }
    
    public int getWarmupCacheTtlHours() {
        return warmupCacheTtlHours;
    }
    
    public void setWarmupCacheTtlHours(int warmupCacheTtlHours) {
        this.warmupCacheTtlHours = warmupCacheTtlHours;
    }
    
    public boolean isWarmupOnStartup() {
        return warmupOnStartup;
    }
    
    public void setWarmupOnStartup(boolean warmupOnStartup) {
        this.warmupOnStartup = warmupOnStartup;
    }
    
    @Override
    public String toString() {
        return "PredictiveCacheConfig{" +
                "enabled=" + enabled +
                ", maxStatisticsSize=" + maxStatisticsSize +
                ", hotQueryThreshold=" + hotQueryThreshold +
                ", preloadTopN=" + preloadTopN +
                ", warmupIntervalMinutes=" + warmupIntervalMinutes +
                ", warmupCacheTtlHours=" + warmupCacheTtlHours +
                ", warmupOnStartup=" + warmupOnStartup +
                '}';
    }
}
