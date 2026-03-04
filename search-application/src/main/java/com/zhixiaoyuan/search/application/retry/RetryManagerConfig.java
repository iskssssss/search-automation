package com.zhixiaoyuan.search.application.retry;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 重试管理器配置
 * 
 * 从 application.yml 读取配置：
 * search.automation.retry.maxAttempts
 * search.automation.retry.initialIntervalMillis
 * search.automation.retry.multiplier
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.retry")
public class RetryManagerConfig {
    
    /**
     * 最大重试次数（默认 3 次）
     */
    private int maxAttempts = 3;
    
    /**
     * 初始等待时间（毫秒，默认 1000ms）
     */
    private long initialIntervalMillis = 1000;
    
    /**
     * 指数退避乘数（默认 2.0）
     * 
     * 重试间隔计算公式：
     * interval = initialIntervalMillis * (multiplier ^ attemptNumber)
     * 
     * 例如：initialIntervalMillis=1000, multiplier=2.0
     * - 第 1 次重试：1000ms
     * - 第 2 次重试：2000ms
     * - 第 3 次重试：4000ms
     */
    private double multiplier = 2.0;
    
    /**
     * 是否启用抖动（Jitter）
     * 
     * 抖动可以避免多个请求同时重试导致的"惊群效应"
     * Resilience4j 默认启用抖动
     */
    private boolean enableJitter = true;
    
    // Getters and Setters
    
    public int getMaxAttempts() {
        return maxAttempts;
    }
    
    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }
    
    public long getInitialIntervalMillis() {
        return initialIntervalMillis;
    }
    
    public void setInitialIntervalMillis(long initialIntervalMillis) {
        this.initialIntervalMillis = initialIntervalMillis;
    }
    
    public double getMultiplier() {
        return multiplier;
    }
    
    public void setMultiplier(double multiplier) {
        this.multiplier = multiplier;
    }
    
    public boolean isEnableJitter() {
        return enableJitter;
    }
    
    public void setEnableJitter(boolean enableJitter) {
        this.enableJitter = enableJitter;
    }
}
