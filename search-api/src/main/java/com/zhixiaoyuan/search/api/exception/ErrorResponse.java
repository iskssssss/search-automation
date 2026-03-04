package com.zhixiaoyuan.search.api.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Map;

/**
 * 标准化错误响应对象
 * 
 * 提供统一的错误响应格式，包含时间戳、状态码、错误消息、错误码和详细信息。
 * 
 * @author Search Automation Team
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    
    /**
     * 错误发生时间戳
     */
    @JsonProperty("timestamp")
    private Instant timestamp;
    
    /**
     * HTTP 状态码
     */
    @JsonProperty("status")
    private int status;
    
    /**
     * HTTP 状态描述
     */
    @JsonProperty("error")
    private String error;
    
    /**
     * 错误消息
     */
    @JsonProperty("message")
    private String message;
    
    /**
     * 业务错误码
     */
    @JsonProperty("error_code")
    private String errorCode;
    
    /**
     * 请求路径
     */
    @JsonProperty("path")
    private String path;
    
    /**
     * 详细信息（可选）
     */
    @JsonProperty("details")
    private Map<String, Object> details;
    
    /**
     * 默认构造函数
     */
    public ErrorResponse() {
    }
    
    /**
     * 完整构造函数
     */
    public ErrorResponse(Instant timestamp, int status, String error, String message, 
                         String errorCode, String path, Map<String, Object> details) {
        this.timestamp = timestamp;
        this.status = status;
        this.error = error;
        this.message = message;
        this.errorCode = errorCode;
        this.path = path;
        this.details = details;
    }
    
    /**
     * 创建 Builder
     */
    public static Builder builder() {
        return new Builder();
    }
    
    // Getters and Setters
    
    public Instant getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
    
    public int getStatus() {
        return status;
    }
    
    public void setStatus(int status) {
        this.status = status;
    }
    
    public String getError() {
        return error;
    }
    
    public void setError(String error) {
        this.error = error;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
    
    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }
    
    public String getPath() {
        return path;
    }
    
    public void setPath(String path) {
        this.path = path;
    }
    
    public Map<String, Object> getDetails() {
        return details;
    }
    
    public void setDetails(Map<String, Object> details) {
        this.details = details;
    }
    
    /**
     * Builder 类
     */
    public static class Builder {
        private Instant timestamp;
        private int status;
        private String error;
        private String message;
        private String errorCode;
        private String path;
        private Map<String, Object> details;
        
        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        public Builder status(int status) {
            this.status = status;
            return this;
        }
        
        public Builder error(String error) {
            this.error = error;
            return this;
        }
        
        public Builder message(String message) {
            this.message = message;
            return this;
        }
        
        public Builder errorCode(String errorCode) {
            this.errorCode = errorCode;
            return this;
        }
        
        public Builder path(String path) {
            this.path = path;
            return this;
        }
        
        public Builder details(Map<String, Object> details) {
            this.details = details;
            return this;
        }
        
        public ErrorResponse build() {
            return new ErrorResponse(timestamp, status, error, message, errorCode, path, details);
        }
    }
}
