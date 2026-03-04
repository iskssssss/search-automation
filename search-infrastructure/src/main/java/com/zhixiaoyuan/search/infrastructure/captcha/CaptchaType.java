package com.zhixiaoyuan.search.infrastructure.captcha;

/**
 * 验证码类型枚举
 * 
 * 支持的验证码类型：
 * - reCAPTCHA v2: Google 的图片选择验证码
 * - reCAPTCHA v3: Google 的无感验证码（基于行为分析）
 * - hCaptcha: Cloudflare 的验证码服务
 * - 图片验证码: 传统的字符识别验证码
 * 
 * @author Search Automation Team
 */
public enum CaptchaType {
    
    /**
     * Google reCAPTCHA v2
     * 特征：需要用户点击"我不是机器人"并选择图片
     */
    RECAPTCHA_V2("recaptcha_v2", "Google reCAPTCHA v2"),
    
    /**
     * Google reCAPTCHA v3
     * 特征：无感验证，基于用户行为分析
     */
    RECAPTCHA_V3("recaptcha_v3", "Google reCAPTCHA v3"),
    
    /**
     * hCaptcha
     * 特征：类似 reCAPTCHA v2，但由 Cloudflare 提供
     */
    HCAPTCHA("hcaptcha", "hCaptcha"),
    
    /**
     * 图片验证码
     * 特征：传统的字符识别验证码
     */
    IMAGE_CAPTCHA("image", "图片验证码"),
    
    /**
     * 未知类型
     */
    UNKNOWN("unknown", "未知验证码类型");
    
    private final String code;
    private final String description;
    
    CaptchaType(String code, String description) {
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
     * 从代码获取验证码类型
     * 
     * @param code 验证码类型代码
     * @return 验证码类型
     */
    public static CaptchaType fromCode(String code) {
        for (CaptchaType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return UNKNOWN;
    }
}
