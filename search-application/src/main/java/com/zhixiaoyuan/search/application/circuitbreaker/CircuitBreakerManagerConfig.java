package com.zhixiaoyuan.search.application.circuitbreaker;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 断路器管理器配置
 * 
 * 从 application.yml 读取配置：
 * search.automation.circuitBreaker.*
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "search.automation.circuit-breaker")
public class CircuitBreakerManagerConfig {
    
    /**
     * 失败率阈值（百分比，默认 50%）
     * 
     * 当失败率超过此阈值时，断路器打开
     */
    private float failureRateThreshold = 50.0f;
    
    /**
     * 慢调用率阈值（百分比，默认 100%）
     * 
     * 当慢调用率超过此阈值时，断路器打开
     */
    private float slowCallRateThreshold = 100.0f;
    
    /**
     * 慢调用时长阈值（毫秒，默认 5000ms）
     * 
     * 超过此时长的调用被视为慢调用
     */
    private long slowCallDurationThresholdMillis = 5000;
    
    /**
     * 滑动窗口大小（请求数，默认 10）
     * 
     * 用于统计失败率的滑动窗口大小
     */
    private int slidingWindowSize = 10;
    
    /**
     * 最小调用次数（默认 5）
     * 
     * 达到此次数后才开始计算失败率
     */
    private int minimumNumberOfCalls = 5;
    
    /**
     * 半开状态允许的调用次数（默认 3）
     * 
     * 断路器进入半开状态后，允许此数量的调用通过以测试服务是否恢复
     */
    private int permittedNumberOfCallsInHalfOpenState = 3;
    
    /**
     * 断路器打开后等待时长（毫秒，默认 60000ms = 1分钟）
     * 
     * 断路器打开后，等待此时长后自动进入半开状态
     */
    private long waitDurationInOpenStateMillis = 60000;
    
    /**
     * 是否自动从 OPEN 转换到 HALF_OPEN（默认 true）
     * 
     * 如果为 true，断路器会在等待时长后自动进入半开状态
     * 如果为 false，需要手动触发转换
     */
    private boolean automaticTransitionEnabled = true;
    
    // Getters and Setters
    
    public float getFailureRateThreshold() {
        return failureRateThreshold;
    }
    
    public void setFailureRateThreshold(float failureRateThreshold) {
        this.failureRateThreshold = failureRateThreshold;
    }
    
    public float getSlowCallRateThreshold() {
        return slowCallRateThreshold;
    }
    
    public void setSlowCallRateThreshold(float slowCallRateThreshold) {
        this.slowCallRateThreshold = slowCallRateThreshold;
    }
    
    public long getSlowCallDurationThresholdMillis() {
        return slowCallDurationThresholdMillis;
    }
    
    public void setSlowCallDurationThresholdMillis(long slowCallDurationThresholdMillis) {
        this.slowCallDurationThresholdMillis = slowCallDurationThresholdMillis;
    }
    
    public int getSlidingWindowSize() {
        return slidingWindowSize;
    }
    
    public void setSlidingWindowSize(int slidingWindowSize) {
        this.slidingWindowSize = slidingWindowSize;
    }
    
    public int getMinimumNumberOfCalls() {
        return minimumNumberOfCalls;
    }
    
    public void setMinimumNumberOfCalls(int minimumNumberOfCalls) {
        this.minimumNumberOfCalls = minimumNumberOfCalls;
    }
    
    public int getPermittedNumberOfCallsInHalfOpenState() {
        return permittedNumberOfCallsInHalfOpenState;
    }
    
    public void setPermittedNumberOfCallsInHalfOpenState(int permittedNumberOfCallsInHalfOpenState) {
        this.permittedNumberOfCallsInHalfOpenState = permittedNumberOfCallsInHalfOpenState;
    }
    
    public long getWaitDurationInOpenStateMillis() {
        return waitDurationInOpenStateMillis;
    }
    
    public void setWaitDurationInOpenStateMillis(long waitDurationInOpenStateMillis) {
        this.waitDurationInOpenStateMillis = waitDurationInOpenStateMillis;
    }
    
    public boolean isAutomaticTransitionEnabled() {
        return automaticTransitionEnabled;
    }
    
    public void setAutomaticTransitionEnabled(boolean automaticTransitionEnabled) {
        this.automaticTransitionEnabled = automaticTransitionEnabled;
    }
}
