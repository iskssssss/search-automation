package com.zhixiaoyuan.search.common.exception;

/**
 * WebDriver 获取异常（瞬态错误，可重试）
 * 
 * 当从对象池获取 WebDriver 实例失败时抛出此异常。
 * 此异常通常为瞬态错误，可以通过重试机制恢复。
 * 
 * @author Search Automation Team
 */
public class WebDriverAcquisitionException extends SearchAutomationException {
    
    /**
     * 错误码常量
     */
    public static final String ERROR_CODE = "WEBDRIVER_ACQUISITION_FAILED";
    
    /**
     * 浏览器类型
     */
    private final String browserType;
    
    /**
     * 对象池状态信息
     */
    private final String poolStatus;
    
    /**
     * 构造函数
     * 
     * @param browserType 浏览器类型
     * @param cause 原始异常
     */
    public WebDriverAcquisitionException(String browserType, Throwable cause) {
        this(browserType, null, cause);
    }
    
    /**
     * 构造函数（包含对象池状态）
     * 
     * @param browserType 浏览器类型
     * @param poolStatus 对象池状态信息
     * @param cause 原始异常
     */
    public WebDriverAcquisitionException(String browserType, String poolStatus, Throwable cause) {
        super(
            String.format("获取 WebDriver 实例失败 [浏览器=%s, 对象池状态=%s]", 
                browserType, poolStatus != null ? poolStatus : "未知"),
            cause,
            ERROR_CODE,
            true  // 瞬态错误，可重试
        );
        this.browserType = browserType;
        this.poolStatus = poolStatus;
    }
    
    /**
     * 获取浏览器类型
     * 
     * @return 浏览器类型
     */
    public String getBrowserType() {
        return browserType;
    }
    
    /**
     * 获取对象池状态信息
     * 
     * @return 对象池状态信息（可能为 null）
     */
    public String getPoolStatus() {
        return poolStatus;
    }
    
    /**
     * 判断是否包含对象池状态信息
     * 
     * @return true 如果包含对象池状态信息
     */
    public boolean hasPoolStatus() {
        return poolStatus != null && !poolStatus.isEmpty();
    }
}
