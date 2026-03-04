package com.zhixiaoyuan.search.domain.adapter;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;

/**
 * 验证码检测器接口（可选）
 * 
 * 搜索引擎适配器可以实现此接口以提供更精确的验证码类型检测
 * 
 * @author Search Automation Team
 */
public interface CaptchaDetector {
    
    /**
     * 检测验证码类型
     * 
     * @param driver BrowserDriver 实例
     * @return 验证码类型代码（如 "recaptcha_v2", "hcaptcha" 等）
     */
    String detectCaptchaType(BrowserDriver driver);
}
