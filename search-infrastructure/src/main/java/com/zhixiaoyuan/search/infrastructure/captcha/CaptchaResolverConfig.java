package com.zhixiaoyuan.search.infrastructure.captcha;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 验证码解析器配置
 * 
 * 配置验证码处理策略和相关参数
 * 
 * @author Search Automation Team
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.captcha")
public class CaptchaResolverConfig {
    
    /**
     * 验证码解决策略
     * 可选值：manual, 2captcha, anti-captcha, auto-switch
     */
    private String resolver = "manual";
    
    /**
     * 人工介入超时时间（秒）
     */
    private int manualInterventionTimeoutSeconds = 300;
    
    /**
     * 2Captcha API Key
     */
    private String twoCaptchaApiKey;
    
    /**
     * Anti-Captcha API Key
     */
    private String antiCaptchaApiKey;
    
    /**
     * 验证码解决超时时间（秒）
     */
    private int solvingTimeoutSeconds = 120;
    
    /**
     * 是否在验证码检测后自动切换代理
     */
    private boolean autoSwitchProxy = true;
    
    /**
     * 是否在验证码检测后自动切换 User-Agent
     */
    private boolean autoSwitchUserAgent = true;
    
    /**
     * 验证码检测后的冷却时间（秒）
     * 在此时间内不会再次尝试访问该引擎
     */
    private int cooldownSeconds = 60;
    
    /**
     * 获取验证码解决策略
     * 
     * @return 验证码解决策略
     */
    public CaptchaResolverStrategy getStrategy() {
        return CaptchaResolverStrategy.fromCode(resolver);
    }
    
    // Getters and Setters
    
    public String getResolver() {
        return resolver;
    }
    
    public void setResolver(String resolver) {
        this.resolver = resolver;
    }
    
    public int getManualInterventionTimeoutSeconds() {
        return manualInterventionTimeoutSeconds;
    }
    
    public void setManualInterventionTimeoutSeconds(int manualInterventionTimeoutSeconds) {
        this.manualInterventionTimeoutSeconds = manualInterventionTimeoutSeconds;
    }
    
    public String getTwoCaptchaApiKey() {
        return twoCaptchaApiKey;
    }
    
    public void setTwoCaptchaApiKey(String twoCaptchaApiKey) {
        this.twoCaptchaApiKey = twoCaptchaApiKey;
    }
    
    public String getAntiCaptchaApiKey() {
        return antiCaptchaApiKey;
    }
    
    public void setAntiCaptchaApiKey(String antiCaptchaApiKey) {
        this.antiCaptchaApiKey = antiCaptchaApiKey;
    }
    
    public int getSolvingTimeoutSeconds() {
        return solvingTimeoutSeconds;
    }
    
    public void setSolvingTimeoutSeconds(int solvingTimeoutSeconds) {
        this.solvingTimeoutSeconds = solvingTimeoutSeconds;
    }
    
    public boolean isAutoSwitchProxy() {
        return autoSwitchProxy;
    }
    
    public void setAutoSwitchProxy(boolean autoSwitchProxy) {
        this.autoSwitchProxy = autoSwitchProxy;
    }
    
    public boolean isAutoSwitchUserAgent() {
        return autoSwitchUserAgent;
    }
    
    public void setAutoSwitchUserAgent(boolean autoSwitchUserAgent) {
        this.autoSwitchUserAgent = autoSwitchUserAgent;
    }
    
    public int getCooldownSeconds() {
        return cooldownSeconds;
    }
    
    public void setCooldownSeconds(int cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }
}
