package com.zhixiaoyuan.search.application.retry;

import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.monitoring.metrics.UserBehaviorTracker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 重试管理器
 * 
 * 基于 Resilience4j 实现的重试机制，支持：
 * - 指数退避策略（带抖动）
 * - 瞬态错误判断逻辑
 * - 最大重试次数限制
 * 
 * 需求：4.3, 4.6
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class RetryManager {
    
    private static final Logger logger = LoggerFactory.getLogger(RetryManager.class);
    
    /**
     * 默认重试配置名称
     */
    private static final String DEFAULT_RETRY_NAME = "searchRetry";
    
    /**
     * Resilience4j 重试注册中心
     */
    private final RetryRegistry retryRegistry;
    
    /**
     * 重试配置
     */
    private final RetryConfig retryConfig;
    
    /**
     * 用户行为追踪器（可选）
     */
    private final UserBehaviorTracker userBehaviorTracker;
    
    /**
     * 构造函数
     * 
     * @param config 重试配置对象
     * @param userBehaviorTracker 用户行为追踪器（可选）
     */
    public RetryManager(RetryManagerConfig config, UserBehaviorTracker userBehaviorTracker) {
        this.userBehaviorTracker = userBehaviorTracker;
        // 构建重试配置
        this.retryConfig = RetryConfig.custom()
                // 最大重试次数
                .maxAttempts(config.getMaxAttempts())
                
                // 指数退避策略（包含初始等待时间和乘数）
                .intervalFunction(io.github.resilience4j.core.IntervalFunction
                        .ofExponentialBackoff(
                                config.getInitialIntervalMillis(),
                                config.getMultiplier()
                        ))
                
                // 瞬态错误判断逻辑：只重试瞬态错误
                .retryOnException(throwable -> {
                    if (throwable instanceof SearchAutomationException) {
                        SearchAutomationException ex = (SearchAutomationException) throwable;
                        boolean shouldRetry = ex.isTransient();
                        
                        if (shouldRetry) {
                            logger.debug("检测到瞬态错误，将触发重试: errorCode={}, message={}", 
                                    ex.getErrorCode(), ex.getMessage());
                        } else {
                            logger.debug("检测到致命错误，不触发重试: errorCode={}, message={}", 
                                    ex.getErrorCode(), ex.getMessage());
                        }
                        
                        return shouldRetry;
                    }
                    
                    // 非 SearchAutomationException 的异常，默认不重试
                    logger.debug("检测到非 SearchAutomationException 异常，不触发重试: {}", 
                            throwable.getClass().getName());
                    return false;
                })
                
                // 重试事件监听
                .build();
        
        // 创建重试注册中心
        this.retryRegistry = RetryRegistry.of(retryConfig);
        
        // 注册事件监听器
        registerEventListeners();
        
        logger.info("RetryManager 初始化完成: maxAttempts={}, initialIntervalMillis={}, multiplier={}", 
                config.getMaxAttempts(), config.getInitialIntervalMillis(), config.getMultiplier());
    }
    
    /**
     * 执行带重试的操作
     * 
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRetry(Supplier<T> operation) {
        return executeWithRetry(DEFAULT_RETRY_NAME, operation);
    }
    
    /**
     * 执行带重试的操作（指定重试名称）
     * 
     * @param retryName 重试名称（用于区分不同的重试策略）
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRetry(String retryName, Supplier<T> operation) {
        // 获取或创建 Retry 实例
        Retry retry = retryRegistry.retry(retryName);
        
        // 装饰操作
        Supplier<T> decoratedOperation = Retry.decorateSupplier(retry, operation);
        
        // 执行操作
        return decoratedOperation.get();
    }
    
    /**
     * 执行带重试的操作（无返回值）
     * 
     * @param operation 操作（Runnable）
     */
    public void executeWithRetry(Runnable operation) {
        executeWithRetry(DEFAULT_RETRY_NAME, operation);
    }
    
    /**
     * 执行带重试的操作（无返回值，指定重试名称）
     * 
     * @param retryName 重试名称
     * @param operation 操作（Runnable）
     */
    public void executeWithRetry(String retryName, Runnable operation) {
        // 获取或创建 Retry 实例
        Retry retry = retryRegistry.retry(retryName);
        
        // 装饰操作
        Runnable decoratedOperation = Retry.decorateRunnable(retry, operation);
        
        // 执行操作
        decoratedOperation.run();
    }
    
    /**
     * 获取 Retry 实例
     * 
     * @param retryName 重试名称
     * @return Retry 实例
     */
    public Retry getRetry(String retryName) {
        return retryRegistry.retry(retryName);
    }
    
    /**
     * 注册事件监听器
     */
    private void registerEventListeners() {
        // 获取默认 Retry 实例
        Retry retry = retryRegistry.retry(DEFAULT_RETRY_NAME);
        
        // 监听重试成功事件
        retry.getEventPublisher().onSuccess(event -> {
            logger.info("重试成功: retryName={}, numberOfAttempts={}", 
                    event.getName(), event.getNumberOfRetryAttempts());
        });
        
        // 监听重试失败事件
        retry.getEventPublisher().onRetry(event -> {
            logger.warn("正在重试: retryName={}, numberOfAttempts={}, waitInterval={}ms, lastException={}", 
                    event.getName(), 
                    event.getNumberOfRetryAttempts(),
                    event.getWaitInterval().toMillis(),
                    event.getLastThrowable().getMessage());
            
            // 记录重试模式到用户行为追踪器
            if (userBehaviorTracker != null) {
                String reason = extractRetryReason(event.getLastThrowable());
                userBehaviorTracker.recordRetry(
                    event.getName(), 
                    reason, 
                    event.getNumberOfRetryAttempts()
                );
            }
        });
        
        // 监听重试耗尽事件
        retry.getEventPublisher().onError(event -> {
            logger.error("重试耗尽，操作最终失败: retryName={}, numberOfAttempts={}, lastException={}", 
                    event.getName(), 
                    event.getNumberOfRetryAttempts(),
                    event.getLastThrowable().getMessage());
        });
    }
    
    /**
     * 获取重试统计信息
     * 
     * @param retryName 重试名称
     * @return 统计信息字符串
     */
    public String getRetryStatistics(String retryName) {
        Retry retry = retryRegistry.retry(retryName);
        Retry.Metrics metrics = retry.getMetrics();
        
        return String.format(
                "Retry Statistics [name=%s, successfulCallsWithoutRetry=%d, successfulCallsWithRetry=%d, failedCallsWithoutRetry=%d, failedCallsWithRetry=%d]",
                retryName,
                metrics.getNumberOfSuccessfulCallsWithoutRetryAttempt(),
                metrics.getNumberOfSuccessfulCallsWithRetryAttempt(),
                metrics.getNumberOfFailedCallsWithoutRetryAttempt(),
                metrics.getNumberOfFailedCallsWithRetryAttempt()
        );
    }
    
    /**
     * 提取重试原因
     * 
     * @param throwable 异常
     * @return 重试原因字符串
     */
    private String extractRetryReason(Throwable throwable) {
        if (throwable instanceof SearchAutomationException) {
            SearchAutomationException ex = (SearchAutomationException) throwable;
            return ex.getErrorCode();
        }
        return throwable.getClass().getSimpleName();
    }
}
