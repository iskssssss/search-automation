package com.zhixiaoyuan.search.application.fallback;

/**
 * 降级原因枚举
 * 
 * 用于记录和分类引擎降级的原因
 * 
 * 模块：search-application
 */
public enum DegradationReason {
    
    /**
     * 断路器打开
     */
    CIRCUIT_BREAKER_OPEN("断路器打开"),
    
    /**
     * 连续失败
     */
    CONSECUTIVE_FAILURES("连续失败"),
    
    /**
     * 响应超时
     */
    TIMEOUT("响应超时"),
    
    /**
     * 验证码检测
     */
    CAPTCHA_DETECTED("验证码检测"),
    
    /**
     * 速率限制
     */
    RATE_LIMITED("速率限制"),
    
    /**
     * 健康检查失败
     */
    HEALTH_CHECK_FAILED("健康检查失败"),
    
    /**
     * 手动降级
     */
    MANUAL("手动降级"),
    
    /**
     * 其他原因
     */
    OTHER("其他原因");
    
    private final String description;
    
    DegradationReason(String description) {
        this.description = description;
    }
    
    public String getDescription() {
        return description;
    }
    
    @Override
    public String toString() {
        return description;
    }
}
