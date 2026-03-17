package com.zhixiaoyuan.search.infrastructure.cache;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 预测性缓存配置
 * 
 * 模块：search-infrastructure
 * 设计特性 6：性能优化 - 预测性缓存
 */
@Setter
@Getter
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
