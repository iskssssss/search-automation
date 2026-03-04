package com.zhixiaoyuan.search.application.ratelimiter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * 速率限制管理器配置
 * 
 * 从 application.yml 读取配置：
 * search.automation.rateLimiter.*
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.rate-limiter")
public class RateLimiterManagerConfig {
    
    /**
     * 默认每秒请求数限制（默认 10）
     */
    private int defaultLimitForPeriod = 10;
    
    /**
     * 限制刷新周期（毫秒，默认 1000ms = 1秒）
     * 
     * 每隔此时长，重置可用的请求数
     */
    private long limitRefreshPeriodMillis = 1000;
    
    /**
     * 等待许可的超时时间（毫秒，默认 5000ms = 5秒）
     * 
     * 如果在此时间内无法获取许可，则抛出异常
     */
    private long timeoutDurationMillis = 5000;
    
    /**
     * 按搜索引擎的速率限制配置
     * 
     * 示例配置：
     * search.automation.rateLimiter.engineRateLimits:
     *   google: 5
     *   bing: 10
     *   baidu: 3
     *   duckduckgo: 8
     */
    private Map<String, Integer> engineRateLimits = new HashMap<>();
    
    // Getters and Setters
    
    public int getDefaultLimitForPeriod() {
        return defaultLimitForPeriod;
    }
    
    public void setDefaultLimitForPeriod(int defaultLimitForPeriod) {
        this.defaultLimitForPeriod = defaultLimitForPeriod;
    }
    
    public long getLimitRefreshPeriodMillis() {
        return limitRefreshPeriodMillis;
    }
    
    public void setLimitRefreshPeriodMillis(long limitRefreshPeriodMillis) {
        this.limitRefreshPeriodMillis = limitRefreshPeriodMillis;
    }
    
    public long getTimeoutDurationMillis() {
        return timeoutDurationMillis;
    }
    
    public void setTimeoutDurationMillis(long timeoutDurationMillis) {
        this.timeoutDurationMillis = timeoutDurationMillis;
    }
    
    public Map<String, Integer> getEngineRateLimits() {
        return engineRateLimits;
    }
    
    public void setEngineRateLimits(Map<String, Integer> engineRateLimits) {
        this.engineRateLimits = engineRateLimits;
    }
}
