package com.zhixiaoyuan.search.common.exception;

/**
 * 验证码检测异常（致命错误，不可重试）
 * 
 * 当系统检测到搜索引擎返回验证码页面时抛出此异常。
 * 此异常为致命错误，需要人工介入或切换代理/User-Agent。
 * 
 * 验收标准 4.4: 检测到验证码时抛出 CaptchaDetectedError
 * 验收标准 4.6: 严格区分瞬态错误（可重试）与致命错误（不可重试）
 * 
 * @author Search Automation Team
 */
public class CaptchaDetectedException extends SearchAutomationException {
    
    /**
     * 错误码常量
     */
    public static final String ERROR_CODE = "CAPTCHA_DETECTED";
    
    /**
     * 搜索引擎名称
     */
    private final String engineName;
    
    /**
     * 当前页面 URL
     */
    private final String currentUrl;
    
    /**
     * 页面截图（Base64 编码）
     */
    private final byte[] screenshot;
    
    /**
     * 构造函数
     * 
     * @param engineName 搜索引擎名称
     * @param currentUrl 当前页面 URL
     */
    public CaptchaDetectedException(String engineName, String currentUrl) {
        this(engineName, currentUrl, null);
    }
    
    /**
     * 构造函数（包含截图）
     * 
     * @param engineName 搜索引擎名称
     * @param currentUrl 当前页面 URL
     * @param screenshot 页面截图
     */
    public CaptchaDetectedException(String engineName, String currentUrl, byte[] screenshot) {
        super(
            String.format("检测到验证码页面 [引擎=%s, URL=%s]", engineName, currentUrl),
            ERROR_CODE,
            false  // 致命错误，不可重试
        );
        this.engineName = engineName;
        this.currentUrl = currentUrl;
        this.screenshot = screenshot;
    }
    
    /**
     * 获取搜索引擎名称
     * 
     * @return 搜索引擎名称
     */
    public String getEngineName() {
        return engineName;
    }
    
    /**
     * 获取当前页面 URL
     * 
     * @return 当前页面 URL
     */
    public String getCurrentUrl() {
        return currentUrl;
    }
    
    /**
     * 获取页面截图
     * 
     * @return 页面截图（可能为 null）
     */
    public byte[] getScreenshot() {
        return screenshot;
    }
    
    /**
     * 判断是否包含截图
     * 
     * @return true 如果包含截图
     */
    public boolean hasScreenshot() {
        return screenshot != null && screenshot.length > 0;
    }
}
