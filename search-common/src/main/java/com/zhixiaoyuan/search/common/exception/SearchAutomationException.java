package com.zhixiaoyuan.search.common.exception;

/**
 * 搜索自动化系统基础异常类
 * 所有自定义异常都应继承此类
 * 
 * @author Search Automation Team
 */
public class SearchAutomationException extends RuntimeException {
    
    /**
     * 错误码
     */
    private final String errorCode;
    
    /**
     * 是否为瞬态错误（可重试）
     */
    private final boolean transient_;
    
    /**
     * 构造函数
     * 
     * @param message 错误消息
     */
    public SearchAutomationException(String message) {
        this(message, null, null, false);
    }
    
    /**
     * 构造函数
     * 
     * @param message 错误消息
     * @param cause 原始异常
     */
    public SearchAutomationException(String message, Throwable cause) {
        this(message, cause, null, false);
    }
    
    /**
     * 构造函数
     * 
     * @param message 错误消息
     * @param errorCode 错误码
     * @param transient_ 是否为瞬态错误
     */
    public SearchAutomationException(String message, String errorCode, boolean transient_) {
        this(message, null, errorCode, transient_);
    }
    
    /**
     * 完整构造函数
     * 
     * @param message 错误消息
     * @param cause 原始异常
     * @param errorCode 错误码
     * @param transient_ 是否为瞬态错误
     */
    public SearchAutomationException(String message, Throwable cause, String errorCode, boolean transient_) {
        super(message, cause);
        this.errorCode = errorCode;
        this.transient_ = transient_;
    }
    
    /**
     * 获取错误码
     * 
     * @return 错误码
     */
    public String getErrorCode() {
        return errorCode;
    }
    
    /**
     * 判断是否为瞬态错误（可重试）
     * 
     * @return true 如果是瞬态错误
     */
    public boolean isTransient() {
        return transient_;
    }
    
    /**
     * 判断是否为致命错误（不可重试）
     * 
     * @return true 如果是致命错误
     */
    public boolean isFatal() {
        return !transient_;
    }
}
