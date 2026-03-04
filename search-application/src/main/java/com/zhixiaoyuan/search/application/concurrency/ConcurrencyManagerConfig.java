package com.zhixiaoyuan.search.application.concurrency;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 并发管理器配置
 * 
 * 从 application.yml 读取配置：
 * search.automation.concurrency.*
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.concurrency")
public class ConcurrencyManagerConfig {
    
    /**
     * 核心线程数（默认 5）
     * 
     * 线程池中始终保持的线程数
     */
    private int corePoolSize = 5;
    
    /**
     * 最大线程数（默认 20）
     * 
     * 线程池中允许的最大线程数
     */
    private int maxPoolSize = 20;
    
    /**
     * 线程空闲存活时间（秒，默认 60 秒）
     * 
     * 当线程数超过核心线程数时，空闲线程的最大存活时间
     */
    private long keepAliveTimeSeconds = 60;
    
    /**
     * 任务队列容量（默认 100）
     * 
     * 等待执行的任务队列大小
     */
    private int queueCapacity = 100;
    
    /**
     * 最大并发任务数（默认 10）
     * 
     * 同时执行的最大任务数（通过 Semaphore 控制）
     */
    private int maxConcurrentTasks = 10;
    
    /**
     * 获取并发许可的超时时间（秒，默认 30 秒）
     * 
     * 如果在此时间内无法获取许可，则拒绝任务
     */
    private long acquireTimeoutSeconds = 30;
    
    /**
     * 线程池关闭超时时间（秒，默认 60 秒）
     * 
     * 等待所有任务完成的最大时间
     */
    private long shutdownTimeoutSeconds = 60;
    
    // Getters and Setters
    
    public int getCorePoolSize() {
        return corePoolSize;
    }
    
    public void setCorePoolSize(int corePoolSize) {
        this.corePoolSize = corePoolSize;
    }
    
    public int getMaxPoolSize() {
        return maxPoolSize;
    }
    
    public void setMaxPoolSize(int maxPoolSize) {
        this.maxPoolSize = maxPoolSize;
    }
    
    public long getKeepAliveTimeSeconds() {
        return keepAliveTimeSeconds;
    }
    
    public void setKeepAliveTimeSeconds(long keepAliveTimeSeconds) {
        this.keepAliveTimeSeconds = keepAliveTimeSeconds;
    }
    
    public int getQueueCapacity() {
        return queueCapacity;
    }
    
    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }
    
    public int getMaxConcurrentTasks() {
        return maxConcurrentTasks;
    }
    
    public void setMaxConcurrentTasks(int maxConcurrentTasks) {
        this.maxConcurrentTasks = maxConcurrentTasks;
    }
    
    public long getAcquireTimeoutSeconds() {
        return acquireTimeoutSeconds;
    }
    
    public void setAcquireTimeoutSeconds(long acquireTimeoutSeconds) {
        this.acquireTimeoutSeconds = acquireTimeoutSeconds;
    }
    
    public long getShutdownTimeoutSeconds() {
        return shutdownTimeoutSeconds;
    }
    
    public void setShutdownTimeoutSeconds(long shutdownTimeoutSeconds) {
        this.shutdownTimeoutSeconds = shutdownTimeoutSeconds;
    }
}
