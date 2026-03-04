package com.zhixiaoyuan.search.application.orchestrator;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 搜索编排器配置
 * 
 * 从 application.yml 读取配置：
 * search.automation.orchestrator.*
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.orchestrator")
public class SearchOrchestratorConfig {
    
    /**
     * 是否启用缓存（默认 true）
     */
    private boolean enableCache = true;
    
    /**
     * 缓存 TTL（小时，默认 24 小时）
     */
    private long cacheTtlHours = 24;
    
    /**
     * 是否启用结果去重（默认 true）
     */
    private boolean enableDeduplication = true;
    
    /**
     * 是否捕获错误上下文（截图、DOM 快照）（默认 true）
     */
    private boolean enableErrorContextCapture = true;
    
    // Getters and Setters
    
    public boolean isEnableCache() {
        return enableCache;
    }
    
    public void setEnableCache(boolean enableCache) {
        this.enableCache = enableCache;
    }
    
    public long getCacheTtlHours() {
        return cacheTtlHours;
    }
    
    public void setCacheTtlHours(long cacheTtlHours) {
        this.cacheTtlHours = cacheTtlHours;
    }
    
    public boolean isEnableDeduplication() {
        return enableDeduplication;
    }
    
    public void setEnableDeduplication(boolean enableDeduplication) {
        this.enableDeduplication = enableDeduplication;
    }
    
    public boolean isEnableErrorContextCapture() {
        return enableErrorContextCapture;
    }
    
    public void setEnableErrorContextCapture(boolean enableErrorContextCapture) {
        this.enableErrorContextCapture = enableErrorContextCapture;
    }
}
