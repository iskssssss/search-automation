package com.zhixiaoyuan.search.application.ratelimiter;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 速率限制管理器
 * 
 * 基于 Resilience4j 实现的速率限制，支持：
 * - 每秒请求数限制（QPS）
 * - 按搜索引擎的独立速率限制
 * - 动态配置和调整
 * 
 * 需求：12.1
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class RateLimiterManager {
    
    private static final Logger logger = LoggerFactory.getLogger(RateLimiterManager.class);
    
    /**
     * 默认速率限制器名称
     */
    private static final String DEFAULT_RATE_LIMITER_NAME = "searchRateLimiter";
    
    /**
     * Resilience4j 速率限制器注册中心
     */
    private final RateLimiterRegistry rateLimiterRegistry;
    
    /**
     * 默认速率限制器配置
     */
    private final RateLimiterConfig defaultRateLimiterConfig;
    
    /**
     * 按搜索引擎的速率限制配置
     * Key: 搜索引擎名称（如 "google", "bing"）
     * Value: 每秒请求数限制
     */
    private final Map<String, Integer> engineRateLimits;
    
    /**
     * 配置对象
     */
    private final RateLimiterManagerConfig config;
    
    /**
     * 构造函数
     * 
     * @param config 速率限制器配置对象
     */
    public RateLimiterManager(RateLimiterManagerConfig config) {
        this.config = config;
        this.engineRateLimits = new ConcurrentHashMap<>(config.getEngineRateLimits());
        
        // 构建默认速率限制器配置
        this.defaultRateLimiterConfig = RateLimiterConfig.custom()
                // 限制周期（默认 1 秒）
                .limitRefreshPeriod(Duration.ofMillis(config.getLimitRefreshPeriodMillis()))
                
                // 每个周期允许的请求数
                .limitForPeriod(config.getDefaultLimitForPeriod())
                
                // 等待许可的超时时间（默认 5 秒）
                .timeoutDuration(Duration.ofMillis(config.getTimeoutDurationMillis()))
                
                .build();
        
        // 创建速率限制器注册中心
        this.rateLimiterRegistry = RateLimiterRegistry.of(defaultRateLimiterConfig);
        
        // 注册事件监听器
        registerEventListeners();
        
        logger.info("RateLimiterManager 初始化完成: defaultLimitForPeriod={}, limitRefreshPeriodMillis={}ms, engineRateLimits={}", 
                config.getDefaultLimitForPeriod(), config.getLimitRefreshPeriodMillis(), engineRateLimits);
    }
    
    /**
     * 执行带速率限制的操作
     * 
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRateLimit(Supplier<T> operation) {
        return executeWithRateLimit(DEFAULT_RATE_LIMITER_NAME, operation);
    }
    
    /**
     * 执行带速率限制的操作（指定速率限制器名称）
     * 
     * @param rateLimiterName 速率限制器名称（通常为搜索引擎名称）
     * @param operation 操作（Supplier）
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRateLimit(String rateLimiterName, Supplier<T> operation) {
        // 获取或创建 RateLimiter 实例
        RateLimiter rateLimiter = getRateLimiterForEngine(rateLimiterName);
        
        // 装饰操作
        Supplier<T> decoratedOperation = RateLimiter.decorateSupplier(rateLimiter, operation);
        
        // 执行操作
        return decoratedOperation.get();
    }
    
    /**
     * 执行带速率限制的操作（无返回值）
     * 
     * @param operation 操作（Runnable）
     */
    public void executeWithRateLimit(Runnable operation) {
        executeWithRateLimit(DEFAULT_RATE_LIMITER_NAME, operation);
    }
    
    /**
     * 执行带速率限制的操作（无返回值，指定速率限制器名称）
     * 
     * @param rateLimiterName 速率限制器名称
     * @param operation 操作（Runnable）
     */
    public void executeWithRateLimit(String rateLimiterName, Runnable operation) {
        // 获取或创建 RateLimiter 实例
        RateLimiter rateLimiter = getRateLimiterForEngine(rateLimiterName);
        
        // 装饰操作
        Runnable decoratedOperation = RateLimiter.decorateRunnable(rateLimiter, operation);
        
        // 执行操作
        decoratedOperation.run();
    }
    
    /**
     * 获取指定搜索引擎的速率限制器
     * 
     * 如果该引擎有独立的速率限制配置，则使用独立配置
     * 否则使用默认配置
     * 
     * @param engineName 搜索引擎名称
     * @return RateLimiter 实例
     */
    private RateLimiter getRateLimiterForEngine(String engineName) {
        // 检查是否有该引擎的独立配置
        if (engineRateLimits.containsKey(engineName)) {
            int limitForPeriod = engineRateLimits.get(engineName);
            
            // 创建该引擎的独立配置
            RateLimiterConfig engineConfig = RateLimiterConfig.custom()
                    .limitRefreshPeriod(Duration.ofMillis(config.getLimitRefreshPeriodMillis()))
                    .limitForPeriod(limitForPeriod)
                    .timeoutDuration(Duration.ofMillis(config.getTimeoutDurationMillis()))
                    .build();
            
            // 获取或创建该引擎的速率限制器
            return rateLimiterRegistry.rateLimiter(engineName, engineConfig);
        }
        
        // 使用默认配置
        return rateLimiterRegistry.rateLimiter(engineName);
    }
    
    /**
     * 获取 RateLimiter 实例
     * 
     * @param rateLimiterName 速率限制器名称
     * @return RateLimiter 实例
     */
    public RateLimiter getRateLimiter(String rateLimiterName) {
        return getRateLimiterForEngine(rateLimiterName);
    }
    
    /**
     * 动态更新搜索引擎的速率限制
     * 
     * @param engineName 搜索引擎名称
     * @param limitForPeriod 每秒请求数限制
     */
    public void updateEngineRateLimit(String engineName, int limitForPeriod) {
        engineRateLimits.put(engineName, limitForPeriod);
        
        // 创建新的配置
        RateLimiterConfig newConfig = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofMillis(config.getLimitRefreshPeriodMillis()))
                .limitForPeriod(limitForPeriod)
                .timeoutDuration(Duration.ofMillis(config.getTimeoutDurationMillis()))
                .build();
        
        // 替换现有的速率限制器
        rateLimiterRegistry.replace(engineName, RateLimiter.of(engineName, newConfig));
        
        logger.info("更新搜索引擎速率限制: engineName={}, limitForPeriod={}", engineName, limitForPeriod);
    }
    
    /**
     * 移除搜索引擎的独立速率限制配置
     * 
     * @param engineName 搜索引擎名称
     */
    public void removeEngineRateLimit(String engineName) {
        engineRateLimits.remove(engineName);
        rateLimiterRegistry.remove(engineName);
        
        logger.info("移除搜索引擎速率限制配置: engineName={}", engineName);
    }
    
    /**
     * 获取所有搜索引擎的速率限制配置
     * 
     * @return 速率限制配置 Map
     */
    public Map<String, Integer> getEngineRateLimits() {
        return new ConcurrentHashMap<>(engineRateLimits);
    }
    
    /**
     * 注册事件监听器
     */
    private void registerEventListeners() {
        // 获取默认 RateLimiter 实例
        RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(DEFAULT_RATE_LIMITER_NAME);
        
        // 监听成功获取许可事件
        rateLimiter.getEventPublisher().onSuccess(event -> {
            logger.debug("速率限制器获取许可成功: rateLimiterName={}", event.getRateLimiterName());
        });
        
        // 监听获取许可失败事件（超时）
        rateLimiter.getEventPublisher().onFailure(event -> {
            logger.warn("速率限制器获取许可失败（超时）: rateLimiterName={}", event.getRateLimiterName());
        });
    }
    
    /**
     * 获取速率限制器统计信息
     * 
     * @param rateLimiterName 速率限制器名称
     * @return 统计信息字符串
     */
    public String getRateLimiterStatistics(String rateLimiterName) {
        RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(rateLimiterName);
        RateLimiter.Metrics metrics = rateLimiter.getMetrics();
        
        return String.format(
                "RateLimiter Statistics [name=%s, availablePermissions=%d, numberOfWaitingThreads=%d]",
                rateLimiterName,
                metrics.getAvailablePermissions(),
                metrics.getNumberOfWaitingThreads()
        );
    }
}
