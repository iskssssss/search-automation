package com.zhixiaoyuan.search.application.circuitbreaker;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 断路器管理器
 * 
 * 基于 Resilience4j 实现的断路器模式，支持：
 * - 失败率阈值配置
 * - 滑动窗口统计
 * - 断路器状态监听和日志记录
 * - 半开状态自动恢复
 * 
 * 断路器状态转换：
 * CLOSED（关闭） -> OPEN（打开） -> HALF_OPEN（半开） -> CLOSED
 * 
 * 需求：4.5
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class CircuitBreakerManager {
    
    private static final Logger logger = LoggerFactory.getLogger(CircuitBreakerManager.class);
    
    /**
     * 默认断路器名称
     */
    private static final String DEFAULT_CIRCUIT_BREAKER_NAME = "searchCircuitBreaker";
    
    /**
     * Resilience4j 断路器注册中心
     */
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    
    /**
     * 断路器配置
     */
    private final CircuitBreakerConfig circuitBreakerConfig;
    
    /**
     * 构造函数
     * 
     * @param config 断路器配置对象
     */
    public CircuitBreakerManager(CircuitBreakerManagerConfig config) {
        // 构建断路器配置
        this.circuitBreakerConfig = CircuitBreakerConfig.custom()
                // 失败率阈值（百分比）
                .failureRateThreshold(config.getFailureRateThreshold())
                
                // 慢调用率阈值（百分比）
                .slowCallRateThreshold(config.getSlowCallRateThreshold())
                
                // 慢调用时长阈值
                .slowCallDurationThreshold(Duration.ofMillis(config.getSlowCallDurationThresholdMillis()))
                
                // 滑动窗口类型（COUNT_BASED 或 TIME_BASED）
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                
                // 滑动窗口大小（请求数）
                .slidingWindowSize(config.getSlidingWindowSize())
                
                // 最小调用次数（达到此次数后才开始计算失败率）
                .minimumNumberOfCalls(config.getMinimumNumberOfCalls())
                
                // 半开状态允许的调用次数
                .permittedNumberOfCallsInHalfOpenState(config.getPermittedNumberOfCallsInHalfOpenState())
                
                // 断路器打开后等待时长（进入半开状态前的等待时间）
                .waitDurationInOpenState(Duration.ofMillis(config.getWaitDurationInOpenStateMillis()))
                
                // 自动从 OPEN 转换到 HALF_OPEN
                .automaticTransitionFromOpenToHalfOpenEnabled(config.isAutomaticTransitionEnabled())
                
                // 记录异常的谓词（所有异常都记录）
                .recordExceptions(Exception.class)
                
                .build();
        
        // 创建断路器注册中心
        this.circuitBreakerRegistry = CircuitBreakerRegistry.of(circuitBreakerConfig);
        
        // 注册事件监听器
        registerEventListeners();
        
        logger.info("CircuitBreakerManager 初始化完成: failureRateThreshold={}%, slidingWindowSize={}, waitDurationInOpenStateMillis={}ms", 
                config.getFailureRateThreshold(), config.getSlidingWindowSize(), config.getWaitDurationInOpenStateMillis());
    }
    
    /**
     * 执行带断路器保护的操作
     * 
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithCircuitBreaker(Supplier<T> operation) {
        return executeWithCircuitBreaker(DEFAULT_CIRCUIT_BREAKER_NAME, operation);
    }
    
    /**
     * 执行带断路器保护的操作（指定断路器名称）
     * 
     * @param circuitBreakerName 断路器名称（用于区分不同的断路器，如按搜索引擎）
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithCircuitBreaker(String circuitBreakerName, Supplier<T> operation) {
        // 获取或创建 CircuitBreaker 实例
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        
        // 装饰操作
        Supplier<T> decoratedOperation = CircuitBreaker.decorateSupplier(circuitBreaker, operation);
        
        // 执行操作
        return decoratedOperation.get();
    }
    
    /**
     * 执行带断路器保护的操作（无返回值）
     * 
     * @param operation 操作（Runnable）
     */
    public void executeWithCircuitBreaker(Runnable operation) {
        executeWithCircuitBreaker(DEFAULT_CIRCUIT_BREAKER_NAME, operation);
    }
    
    /**
     * 执行带断路器保护的操作（无返回值，指定断路器名称）
     * 
     * @param circuitBreakerName 断路器名称
     * @param operation 操作（Runnable）
     */
    public void executeWithCircuitBreaker(String circuitBreakerName, Runnable operation) {
        // 获取或创建 CircuitBreaker 实例
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        
        // 装饰操作
        Runnable decoratedOperation = CircuitBreaker.decorateRunnable(circuitBreaker, operation);
        
        // 执行操作
        decoratedOperation.run();
    }
    
    /**
     * 获取 CircuitBreaker 实例
     * 
     * @param circuitBreakerName 断路器名称
     * @return CircuitBreaker 实例
     */
    public CircuitBreaker getCircuitBreaker(String circuitBreakerName) {
        return circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
    }
    
    /**
     * 获取断路器状态
     * 
     * @param circuitBreakerName 断路器名称
     * @return 断路器状态（CLOSED, OPEN, HALF_OPEN）
     */
    public CircuitBreaker.State getCircuitBreakerState(String circuitBreakerName) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        return circuitBreaker.getState();
    }
    
    /**
     * 手动打开断路器（用于测试或紧急熔断）
     * 
     * @param circuitBreakerName 断路器名称
     */
    public void transitionToOpenState(String circuitBreakerName) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        circuitBreaker.transitionToOpenState();
        logger.warn("断路器已手动打开: circuitBreakerName={}", circuitBreakerName);
    }
    
    /**
     * 手动关闭断路器（用于测试或手动恢复）
     * 
     * @param circuitBreakerName 断路器名称
     */
    public void transitionToClosedState(String circuitBreakerName) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        circuitBreaker.transitionToClosedState();
        logger.info("断路器已手动关闭: circuitBreakerName={}", circuitBreakerName);
    }
    
    /**
     * 重置断路器（清除统计数据）
     * 
     * @param circuitBreakerName 断路器名称
     */
    public void reset(String circuitBreakerName) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        circuitBreaker.reset();
        logger.info("断路器已重置: circuitBreakerName={}", circuitBreakerName);
    }
    
    /**
     * 注册事件监听器
     */
    private void registerEventListeners() {
        // 获取默认 CircuitBreaker 实例
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(DEFAULT_CIRCUIT_BREAKER_NAME);
        
        // 监听断路器状态转换事件
        circuitBreaker.getEventPublisher().onStateTransition(event -> {
            logger.warn("断路器状态转换: circuitBreakerName={}, fromState={}, toState={}", 
                    event.getCircuitBreakerName(), 
                    event.getStateTransition().getFromState(),
                    event.getStateTransition().getToState());
        });
        
        // 监听断路器打开事件
        circuitBreaker.getEventPublisher().onCallNotPermitted(event -> {
            logger.error("断路器已打开，请求被拒绝: circuitBreakerName={}", 
                    event.getCircuitBreakerName());
        });
        
        // 监听成功调用事件
        circuitBreaker.getEventPublisher().onSuccess(event -> {
            logger.debug("断路器调用成功: circuitBreakerName={}, elapsedDuration={}ms", 
                    event.getCircuitBreakerName(), 
                    event.getElapsedDuration().toMillis());
        });
        
        // 监听失败调用事件
        circuitBreaker.getEventPublisher().onError(event -> {
            logger.warn("断路器调用失败: circuitBreakerName={}, elapsedDuration={}ms, throwable={}", 
                    event.getCircuitBreakerName(), 
                    event.getElapsedDuration().toMillis(),
                    event.getThrowable().getMessage());
        });
        
        // 监听慢调用事件
        circuitBreaker.getEventPublisher().onSlowCallRateExceeded(event -> {
            logger.warn("断路器慢调用率超过阈值: circuitBreakerName={}, slowCallRate={}%", 
                    event.getCircuitBreakerName(), 
                    event.getSlowCallRate());
        });
        
        // 监听失败率超过阈值事件
        circuitBreaker.getEventPublisher().onFailureRateExceeded(event -> {
            logger.error("断路器失败率超过阈值: circuitBreakerName={}, failureRate={}%", 
                    event.getCircuitBreakerName(), 
                    event.getFailureRate());
        });
    }
    
    /**
     * 获取断路器统计信息
     * 
     * @param circuitBreakerName 断路器名称
     * @return 统计信息字符串
     */
    public String getCircuitBreakerStatistics(String circuitBreakerName) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(circuitBreakerName);
        CircuitBreaker.Metrics metrics = circuitBreaker.getMetrics();
        
        return String.format(
                "CircuitBreaker Statistics [name=%s, state=%s, failureRate=%.2f%%, slowCallRate=%.2f%%, numberOfSuccessfulCalls=%d, numberOfFailedCalls=%d, numberOfSlowCalls=%d, numberOfNotPermittedCalls=%d]",
                circuitBreakerName,
                circuitBreaker.getState(),
                metrics.getFailureRate(),
                metrics.getSlowCallRate(),
                metrics.getNumberOfSuccessfulCalls(),
                metrics.getNumberOfFailedCalls(),
                metrics.getNumberOfSlowCalls(),
                metrics.getNumberOfNotPermittedCalls()
        );
    }
}
