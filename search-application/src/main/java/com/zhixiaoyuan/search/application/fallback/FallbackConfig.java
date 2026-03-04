package com.zhixiaoyuan.search.application.fallback;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 备用引擎配置
 * 
 * 从 application.yml 加载配置：
 * 
 * search.automation.fallback:
 *   enabled: true
 *   alertThreshold: 10
 *   engines:
 *     google: [bing, duckduckgo]
 *     bing: [google, duckduckgo]
 *     baidu: [google, bing]
 *     duckduckgo: [google, bing]
 * 
 * 模块：search-application
 */
@Component
@ConfigurationProperties(prefix = "search.automation.fallback")
public class FallbackConfig {
    
    /**
     * 是否启用降级功能
     */
    private boolean enabled = true;
    
    /**
     * 告警阈值（累计降级次数超过此值时触发告警）
     */
    private int alertThreshold = 10;
    
    /**
     * 引擎优先级列表
     * 
     * Key: 主引擎名称
     * Value: 备用引擎列表（按优先级排序）
     */
    private Map<String, List<String>> engines = new HashMap<>();
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public int getAlertThreshold() {
        return alertThreshold;
    }
    
    public void setAlertThreshold(int alertThreshold) {
        this.alertThreshold = alertThreshold;
    }
    
    public Map<String, List<String>> getEngines() {
        return engines;
    }
    
    public void setEngines(Map<String, List<String>> engines) {
        this.engines = engines;
    }
    
    /**
     * 获取指定引擎的备用引擎列表
     * 
     * @param engineName 主引擎名称
     * @return 备用引擎列表（如果未配置则返回空列表）
     */
    public List<String> getFallbackEngines(String engineName) {
        return engines.getOrDefault(engineName, List.of());
    }
}
