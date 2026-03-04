package com.zhixiaoyuan.search.application.timeout;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 自适应超时配置
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.timeout")
public class AdaptiveTimeoutConfig {
    
    private boolean adaptive = true;
    private long minSeconds = 10;
    private long maxSeconds = 60;
    private long defaultSeconds = 30;
    private double safetyFactor = 2.0;
    private double alpha = 0.3;
    private int minSamples = 10;
    
    public boolean isEnabled() {
        return adaptive;
    }
    
    public void setAdaptive(boolean adaptive) {
        this.adaptive = adaptive;
    }
    
    public long getMinSeconds() {
        return minSeconds;
    }
    
    public void setMinSeconds(long minSeconds) {
        this.minSeconds = minSeconds;
    }
    
    public long getMaxSeconds() {
        return maxSeconds;
    }
    
    public void setMaxSeconds(long maxSeconds) {
        this.maxSeconds = maxSeconds;
    }
    
    public long getDefaultSeconds() {
        return defaultSeconds;
    }
    
    public void setDefaultSeconds(long defaultSeconds) {
        this.defaultSeconds = defaultSeconds;
    }
    
    public double getSafetyFactor() {
        return safetyFactor;
    }
    
    public void setSafetyFactor(double safetyFactor) {
        this.safetyFactor = safetyFactor;
    }
    
    public double getAlpha() {
        return alpha;
    }
    
    public void setAlpha(double alpha) {
        this.alpha = alpha;
    }
    
    public int getMinSamples() {
        return minSamples;
    }
    
    public void setMinSamples(int minSamples) {
        this.minSamples = minSamples;
    }
}
