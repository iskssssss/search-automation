package com.zhixiaoyuan.search.infrastructure.captcha;

import java.time.Instant;
import java.util.UUID;

/**
 * 人工介入任务
 * 
 * 表示一个需要人工处理的验证码任务
 * 
 * @author Search Automation Team
 */
public class ManualInterventionTask {
    
    private final String taskId;
    private final String engineName;
    private final CaptchaType captchaType;
    private final String currentUrl;
    private final byte[] screenshot;
    private final Instant timestamp;
    private volatile TaskStatus status;
    private String solution;
    
    private ManualInterventionTask(Builder builder) {
        this.taskId = UUID.randomUUID().toString();
        this.engineName = builder.engineName;
        this.captchaType = builder.captchaType;
        this.currentUrl = builder.currentUrl;
        this.screenshot = builder.screenshot;
        this.timestamp = builder.timestamp;
        this.status = TaskStatus.PENDING;
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    /**
     * 任务状态枚举
     */
    public enum TaskStatus {
        PENDING,    // 等待处理
        PROCESSING, // 处理中
        RESOLVED,   // 已解决
        FAILED,     // 失败
        TIMEOUT     // 超时
    }
    
    // Getters and Setters
    
    public String getTaskId() {
        return taskId;
    }
    
    public String getEngineName() {
        return engineName;
    }
    
    public CaptchaType getCaptchaType() {
        return captchaType;
    }
    
    public String getCurrentUrl() {
        return currentUrl;
    }
    
    public byte[] getScreenshot() {
        return screenshot;
    }
    
    public Instant getTimestamp() {
        return timestamp;
    }
    
    public TaskStatus getStatus() {
        return status;
    }
    
    public void setStatus(TaskStatus status) {
        this.status = status;
    }
    
    public String getSolution() {
        return solution;
    }
    
    public void setSolution(String solution) {
        this.solution = solution;
    }
    
    /**
     * Builder 类
     */
    public static class Builder {
        private String engineName;
        private CaptchaType captchaType;
        private String currentUrl;
        private byte[] screenshot;
        private Instant timestamp;
        
        public Builder engineName(String engineName) {
            this.engineName = engineName;
            return this;
        }
        
        public Builder captchaType(CaptchaType captchaType) {
            this.captchaType = captchaType;
            return this;
        }
        
        public Builder currentUrl(String currentUrl) {
            this.currentUrl = currentUrl;
            return this;
        }
        
        public Builder screenshot(byte[] screenshot) {
            this.screenshot = screenshot;
            return this;
        }
        
        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        public ManualInterventionTask build() {
            return new ManualInterventionTask(this);
        }
    }
    
    @Override
    public String toString() {
        return "ManualInterventionTask{" +
                "taskId='" + taskId + '\'' +
                ", engineName='" + engineName + '\'' +
                ", captchaType=" + captchaType +
                ", currentUrl='" + currentUrl + '\'' +
                ", timestamp=" + timestamp +
                ", status=" + status +
                '}';
    }
}
