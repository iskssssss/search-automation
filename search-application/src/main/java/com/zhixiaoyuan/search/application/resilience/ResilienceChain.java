package com.zhixiaoyuan.search.application.resilience;

import com.zhixiaoyuan.search.application.circuitbreaker.CircuitBreakerManager;
import com.zhixiaoyuan.search.application.ratelimiter.RateLimiterManager;
import com.zhixiaoyuan.search.application.retry.RetryManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * 弹性机制链
 * 
 * 封装重试、断路器、速率限制等弹性机制的组合调用，
 * 简化调用方的复杂度，使用 Builder 模式构建弹性机制链。
 * 
 * 使用示例：
 * <pre>
 * ResilienceChain chain = ResilienceChain.builder()
 *     .withRetry(retryManager)
 *     .withCircuitBreaker(circuitBreakerManager)
 *     .withRateLimit(rateLimiterManager)
 *     .build();
 * 
 * List<SearchResult> results = chain.execute("google", () -> {
 *     // 实际的搜索逻辑
 *     return adapter.executeSearch(driver, query);
 * });
 * </pre>
 * 
 * 模块：search-application
 */
public class ResilienceChain {
    
    private static final Logger logger = LoggerFactory.getLogger(ResilienceChain.class);
    
    private final RetryManager retryManager;
    private final CircuitBreakerManager circuitBreakerManager;
    private final RateLimiterManager rateLimiterManager;
    
    private final boolean retryEnabled;
    private final boolean circuitBreakerEnabled;
    private final boolean rateLimitEnabled;
    
    private ResilienceChain(Builder builder) {
        this.retryManager = builder.retryManager;
        this.circuitBreakerManager = builder.circuitBreakerManager;
        this.rateLimiterManager = builder.rateLimiterManager;
        this.retryEnabled = builder.retryEnabled;
        this.circuitBreakerEnabled = builder.circuitBreakerEnabled;
        this.rateLimitEnabled = builder.rateLimitEnabled;
    }
    
    /**
     * 执行带弹性机制的操作
     * 
     * 弹性机制堆栈（从外到内）：
     * 速率限制 → 断路器 → 重试 → 实际操作
     * 
     * @param engineName 搜索引擎名称（用于区分不同引擎的弹性配置）
     * @param operation 实际操作
     * @param <T> 返回值类型
     * @return 操作结果
     */
    public <T> T execute(String engineName, Supplier<T> operation) {
        logger.debug("执行弹性机制链: engineName={}, retry={}, circuitBreaker={}, rateLimit={}",
                engineName, retryEnabled, circuitBreakerEnabled, rateLimitEnabled);
        
        Supplier<T> wrappedOperation = operation;
        
        // 从内到外包装：重试 → 断路器 → 速率限制
        
        // 1. 重试（最内层）
        if (retryEnabled && retryManager != null) {
            Supplier<T> finalWrappedOperation = wrappedOperation;
            wrappedOperation = () -> retryManager.executeWithRetry(engineName, finalWrappedOperation);
        }
        
        // 2. 断路器（中间层）
        if (circuitBreakerEnabled && circuitBreakerManager != null) {
            Supplier<T> finalWrappedOperation = wrappedOperation;
            wrappedOperation = () -> circuitBreakerManager.executeWithCircuitBreaker(engineName, finalWrappedOperation);
        }
        
        // 3. 速率限制（最外层）
        if (rateLimitEnabled && rateLimiterManager != null) {
            Supplier<T> finalWrappedOperation = wrappedOperation;
            wrappedOperation = () -> rateLimiterManager.executeWithRateLimit(engineName, finalWrappedOperation);
        }
        
        return wrappedOperation.get();
    }
    
    /**
     * 创建构建器
     */
    public static Builder builder() {
        return new Builder();
    }
    
    /**
     * 构建器
     */
    public static class Builder {
        private RetryManager retryManager;
        private CircuitBreakerManager circuitBreakerManager;
        private RateLimiterManager rateLimiterManager;
        
        private boolean retryEnabled = true;
        private boolean circuitBreakerEnabled = true;
        private boolean rateLimitEnabled = true;
        
        /**
         * 配置重试管理器
         */
        public Builder withRetry(RetryManager retryManager) {
            this.retryManager = retryManager;
            return this;
        }
        
        /**
         * 配置断路器管理器
         */
        public Builder withCircuitBreaker(CircuitBreakerManager circuitBreakerManager) {
            this.circuitBreakerManager = circuitBreakerManager;
            return this;
        }
        
        /**
         * 配置速率限制管理器
         */
        public Builder withRateLimit(RateLimiterManager rateLimiterManager) {
            this.rateLimiterManager = rateLimiterManager;
            return this;
        }
        
        /**
         * 启用/禁用重试
         */
        public Builder enableRetry(boolean enabled) {
            this.retryEnabled = enabled;
            return this;
        }
        
        /**
         * 启用/禁用断路器
         */
        public Builder enableCircuitBreaker(boolean enabled) {
            this.circuitBreakerEnabled = enabled;
            return this;
        }
        
        /**
         * 启用/禁用速率限制
         */
        public Builder enableRateLimit(boolean enabled) {
            this.rateLimitEnabled = enabled;
            return this;
        }
        
        /**
         * 构建弹性机制链
         */
        public ResilienceChain build() {
            return new ResilienceChain(this);
        }
    }
}
