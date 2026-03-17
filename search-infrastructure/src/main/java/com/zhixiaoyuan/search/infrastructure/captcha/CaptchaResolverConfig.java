package com.zhixiaoyuan.search.infrastructure.captcha;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 验证码解析器配置
 * 
 * 配置验证码处理策略和相关参数
 * 
 * @author Search Automation Team
 */
@Setter
@Getter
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

}
