package com.zhixiaoyuan.search.infrastructure.pool;

/**
 * 软重置异常
 * 
 * 当 WebDriver 软重置失败时抛出此异常
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
public class SoftResetException extends RuntimeException {
    
    /**
     * 构造函数
     * 
     * @param message 异常消息
     */
    public SoftResetException(String message) {
        super(message);
    }
    
    /**
     * 构造函数
     * 
     * @param message 异常消息
     * @param cause 原因异常
     */
    public SoftResetException(String message, Throwable cause) {
        super(message, cause);
    }
}
