package com.zhixiaoyuan.search.infrastructure.captcha;

import java.time.Instant;

/**
 * 验证码解决结果
 * 
 * 封装验证码解决的结果信息
 * 
 * @author Search Automation Team
 */
public class CaptchaResolutionResult {
    
    private final boolean success;
    private final String solver;
    private final Instant timestamp;
    private final String errorMessage;
    
    private CaptchaResolutionResult(
        boolean success,
        String solver,
        Instant timestamp,
        String errorMessage
    ) {
        this.success = success;
        this.solver = solver;
        this.timestamp = timestamp;
        this.errorMessage = errorMessage;
    }
    
    /**
     * 创建成功结果
     * 
     * @param solver 解决器名称
     * @return 成功结果
     */
    public static CaptchaResolutionResult success(String solver) {
        return new CaptchaResolutionResult(
            true,
            solver,
            Instant.now(),
            null
        );
    }
    
    /**
     * 创建失败结果
     * 
     * @param solver 解决器名称
     * @param errorMessage 错误消息
     * @return 失败结果
     */
    public static CaptchaResolutionResult failure(String solver, String errorMessage) {
        return new CaptchaResolutionResult(
            false,
            solver,
            Instant.now(),
            errorMessage
        );
    }
    
    // Getters
    
    public boolean isSuccess() {
        return success;
    }
    
    public String getSolver() {
        return solver;
    }
    
    public Instant getTimestamp() {
        return timestamp;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    @Override
    public String toString() {
        return "CaptchaResolutionResult{" +
                "success=" + success +
                ", solver='" + solver + '\'' +
                ", timestamp=" + timestamp +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}
