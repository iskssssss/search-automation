package com.zhixiaoyuan.search.application.retry;

import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException.TimeoutType;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 属性测试：重试机制和指数退避
 * 
 * 属性 16: 重试机制和指数退避
 * 验证需求: 4.3
 * 
 * 验证内容：
 * 1. 瞬态错误触发重试
 * 2. 重试次数不超过最大值
 * 3. 重试间隔遵循指数退避
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class RetryMechanismPropertyTest {
    
    private RetryManager createRetryManager() {
        // 创建重试管理器配置
        RetryManagerConfig config = new RetryManagerConfig();
        config.setMaxAttempts(3);  // 最大重试 3 次
        config.setInitialIntervalMillis(100);  // 初始间隔 100ms
        config.setMultiplier(2.0);  // 指数退避乘数 2.0
        
        return new RetryManager(config, null);  // UserBehaviorTracker 为 null（测试环境）
    }
    
    /**
     * 属性 16.1: 瞬态错误触发重试
     * 
     * 验证：当操作抛出瞬态错误时，重试管理器会自动重试
     */
    @Property(tries = 100)
    void transientErrorsShouldTriggerRetry(
            @ForAll @IntRange(min = 1, max = 2) int failureCount
    ) {
        RetryManager retryManager = createRetryManager();
        
        // 创建一个会失败 failureCount 次的操作
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        String result = retryManager.executeWithRetry(() -> {
            int currentAttempt = attemptCount.incrementAndGet();
            
            if (currentAttempt <= failureCount) {
                // 抛出瞬态错误（可重试）
                throw new SearchTimeoutException(TimeoutType.PAGE_LOAD, 30);
            }
            
            return "成功";
        });
        
        // 验证：操作最终成功
        Assertions.assertEquals("成功", result);
        
        // 验证：重试次数 = 失败次数 + 1（最后一次成功）
        Assertions.assertEquals(failureCount + 1, attemptCount.get());
    }
    
    /**
     * 属性 16.2: 重试次数不超过最大值
     * 
     * 验证：即使操作持续失败，重试次数也不会超过配置的最大值
     */
    @Property(tries = 100)
    void retryShouldNotExceedMaxAttempts() {
        RetryManager retryManager = createRetryManager();
        
        // 创建一个总是失败的操作
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        try {
            retryManager.executeWithRetry(() -> {
                attemptCount.incrementAndGet();
                
                // 总是抛出瞬态错误
                throw new SearchTimeoutException(TimeoutType.PAGE_LOAD, 30);
            });
            
            Assertions.fail("应该抛出异常");
            
        } catch (SearchTimeoutException e) {
            // 预期异常
        }
        
        // 验证：重试次数 = maxAttempts（3 次）
        Assertions.assertEquals(3, attemptCount.get());
    }
    
    /**
     * 属性 16.3: 重试间隔遵循指数退避
     * 
     * 验证：重试间隔按照指数退避策略增长
     * 
     * 预期间隔：
     * - 第 1 次重试：100ms
     * - 第 2 次重试：200ms (100 * 2)
     */
    @Property(tries = 50)
    void retryIntervalShouldFollowExponentialBackoff() {
        RetryManager retryManager = createRetryManager();
        
        // 记录每次重试的时间戳
        List<Long> attemptTimestamps = new ArrayList<>();
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        try {
            retryManager.executeWithRetry(() -> {
                attemptTimestamps.add(System.currentTimeMillis());
                attemptCount.incrementAndGet();
                
                // 总是抛出瞬态错误
                throw new SearchTimeoutException(TimeoutType.PAGE_LOAD, 30);
            });
            
        } catch (SearchTimeoutException e) {
            // 预期异常
        }
        
        // 验证：有 3 次尝试
        Assertions.assertEquals(3, attemptTimestamps.size());
        
        // 计算重试间隔
        if (attemptTimestamps.size() >= 2) {
            long firstInterval = attemptTimestamps.get(1) - attemptTimestamps.get(0);
            
            // 验证：第一次重试间隔约为 100ms（允许 ±50ms 误差）
            Assertions.assertTrue(
                    firstInterval >= 50 && firstInterval <= 200,
                    "第一次重试间隔应约为 100ms，实际为 " + firstInterval + "ms"
            );
        }
        
        if (attemptTimestamps.size() >= 3) {
            long secondInterval = attemptTimestamps.get(2) - attemptTimestamps.get(1);
            
            // 验证：第二次重试间隔约为 200ms（允许 ±100ms 误差）
            Assertions.assertTrue(
                    secondInterval >= 100 && secondInterval <= 400,
                    "第二次重试间隔应约为 200ms，实际为 " + secondInterval + "ms"
            );
        }
    }
    
    /**
     * 属性 16.4: 致命错误不触发重试
     * 
     * 验证：当操作抛出致命错误（非瞬态）时，不会触发重试
     */
    @Property(tries = 100)
    void fatalErrorsShouldNotTriggerRetry() {
        RetryManager retryManager = createRetryManager();
        
        // 创建一个抛出致命错误的操作
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        try {
            retryManager.executeWithRetry(() -> {
                attemptCount.incrementAndGet();
                
                // 抛出致命错误（不可重试）
                throw new SearchAutomationException(
                        "模拟致命错误",
                        "FATAL_ERROR",
                        false  // isTransient = false
                );
            });
            
            Assertions.fail("应该抛出异常");
            
        } catch (SearchAutomationException e) {
            // 预期异常
        }
        
        // 验证：只尝试了 1 次（没有重试）
        Assertions.assertEquals(1, attemptCount.get());
    }
    
    /**
     * 属性 16.5: 成功操作不触发重试
     * 
     * 验证：当操作成功时，不会触发重试
     */
    @Property(tries = 100)
    void successfulOperationShouldNotRetry(
            @ForAll String expectedResult
    ) {
        RetryManager retryManager = createRetryManager();
        
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        String result = retryManager.executeWithRetry(() -> {
            attemptCount.incrementAndGet();
            return expectedResult;
        });
        
        // 验证：操作成功
        Assertions.assertEquals(expectedResult, result);
        
        // 验证：只执行了 1 次（没有重试）
        Assertions.assertEquals(1, attemptCount.get());
    }
}
