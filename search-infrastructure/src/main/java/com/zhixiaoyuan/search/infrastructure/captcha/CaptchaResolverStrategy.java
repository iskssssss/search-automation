package com.zhixiaoyuan.search.infrastructure.captcha;

/**
 * 验证码解决策略枚举
 * 
 * 定义了系统处理验证码的不同策略
 * 
 * @author Search Automation Team
 */
public enum CaptchaResolverStrategy {
    
    /**
     * 人工介入
     * 将验证码任务加入队列，等待人工处理
     */
    MANUAL("manual", "人工介入"),
    
    /**
     * 2Captcha 服务
     * 使用 2Captcha API 自动解决验证码
     */
    TWO_CAPTCHA("2captcha", "2Captcha 服务"),
    
    /**
     * Anti-Captcha 服务
     * 使用 Anti-Captcha API 自动解决验证码
     */
    ANTI_CAPTCHA("anti-captcha", "Anti-Captcha 服务"),
    
    /**
     * 自动切换
     * 检测到验证码后自动切换代理和 User-Agent，然后重试
     */
    AUTO_SWITCH("auto-switch", "自动切换代理和 User-Agent");
    
    private final String code;
    private final String description;
    
    CaptchaResolverStrategy(String code, String description) {
        this.code = code;
        this.description = description;
    }
    
    public String getCode() {
        return code;
    }
    
    public String getDescription() {
        return description;
    }
    
    /**
     * 从代码获取策略
     * 
     * @param code 策略代码
     * @return 验证码解决策略
     */
    public static CaptchaResolverStrategy fromCode(String code) {
        for (CaptchaResolverStrategy strategy : values()) {
            if (strategy.code.equalsIgnoreCase(code)) {
                return strategy;
            }
        }
        return MANUAL; // 默认使用人工介入
    }
}
