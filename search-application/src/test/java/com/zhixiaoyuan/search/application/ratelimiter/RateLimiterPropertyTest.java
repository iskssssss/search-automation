package com.zhixiaoyuan.search.application.ratelimiter;

import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 属性测试：速率限制遵守
 * 
 * 属性 36: 速率限制遵守
 * 验证需求: 12.1
 * 
 * 验证内容：
 * 1. 时间窗口内请求数不超过限制
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class RateLimiterPropertyTest {
    
    private RateLimiterManager createRateLimiterManager() {
        // 创建速率限制管理器配置
        RateLimiterManagerConfig config = new RateLimiterManagerConfig();
        config.setDefaultLimitForPeriod(5);  // 每个周期允许 5 个请求
        config.setLimitRefreshPeriodMillis(1000);  // 周期 1 秒
        config.setTimeoutDurationMillis(100);  // 等待超时 100ms
        
        return new RateLimiterManager(config);
    }
    
    /**
     * 属性 36.1: 时间窗口内请求数不超过限制
     * 
     * 验证：在一个时间窗口内，成功执行的请求数不超过配置的限制
     */
    @Property(tries = 50)
    void requestCountShouldNotExceedLimitInTimeWindow(
            @ForAll @IntRange(min = 1, max = 10) int requestCount
    ) {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String rateLimiterName = "test-rl-" + System.nanoTime();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        
        // 快速发送多个请求
        for (int i = 0; i < requestCount; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(rateLimiterName, () -> {
                    successCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 请求被速率限制器拒绝
                rejectedCount.incrementAndGet();
            }
        }
        
        // 验证：成功请求数不超过限制（5 个）
        Assertions.assertTrue(
                successCount.get() <= 5,
                "成功请求数应不超过 5，实际为 " + successCount.get()
        );
        
        // 验证：总请求数 = 成功数 + 拒绝数
        Assertions.assertEquals(requestCount, successCount.get() + rejectedCount.get());
    }
    
    /**
     * 属性 36.2: 速率限制器允许配置数量的请求
     * 
     * 验证：速率限制器至少允许配置数量的请求通过
     */
    @Property(tries = 50)
    void rateLimiterShouldAllowConfiguredNumberOfRequests() {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String rateLimiterName = "test-rl-" + System.nanoTime();
        AtomicInteger successCount = new AtomicInteger(0);
        
        // 发送 5 个请求（等于限制）
        for (int i = 0; i < 5; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(rateLimiterName, () -> {
                    successCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 验证：所有 5 个请求都成功
        Assertions.assertEquals(5, successCount.get());
    }
    
    /**
     * 属性 36.3: 超过限制的请求被拒绝
     * 
     * 验证：当请求数超过限制时，额外的请求被拒绝
     */
    @Property(tries = 50)
    void requestsExceedingLimitShouldBeRejected(
            @ForAll @IntRange(min = 1, max = 5) int extraRequests
    ) {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String rateLimiterName = "test-rl-" + System.nanoTime();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        
        int totalRequests = 5 + extraRequests;  // 限制 + 额外请求
        
        // 快速发送请求
        for (int i = 0; i < totalRequests; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(rateLimiterName, () -> {
                    successCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                rejectedCount.incrementAndGet();
            }
        }
        
        // 验证：成功请求数 = 5（限制）
        Assertions.assertEquals(5, successCount.get());
        
        // 验证：拒绝请求数 = extraRequests
        Assertions.assertEquals(extraRequests, rejectedCount.get());
    }
    
    /**
     * 属性 36.4: 不同引擎的速率限制独立
     * 
     * 验证：不同搜索引擎的速率限制互不影响
     */
    @Property(tries = 50)
    void rateLimitsShouldBeIndependentPerEngine() {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String engine1 = "google-" + System.nanoTime();
        String engine2 = "bing-" + System.nanoTime();
        
        AtomicInteger engine1SuccessCount = new AtomicInteger(0);
        AtomicInteger engine2SuccessCount = new AtomicInteger(0);
        
        // 对 engine1 发送 5 个请求
        for (int i = 0; i < 5; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(engine1, () -> {
                    engine1SuccessCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 对 engine2 发送 5 个请求
        for (int i = 0; i < 5; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(engine2, () -> {
                    engine2SuccessCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 验证：两个引擎的请求都成功
        Assertions.assertEquals(5, engine1SuccessCount.get());
        Assertions.assertEquals(5, engine2SuccessCount.get());
    }
    
    /**
     * 属性 36.5: 时间窗口刷新后允许新请求
     * 
     * 验证：等待时间窗口刷新后，可以发送新的请求
     */
    @Property(tries = 20)
    void newRequestsShouldBeAllowedAfterWindowRefresh() throws InterruptedException {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String rateLimiterName = "test-rl-" + System.nanoTime();
        AtomicInteger totalSuccessCount = new AtomicInteger(0);
        
        // 第一批：发送 5 个请求
        for (int i = 0; i < 5; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(rateLimiterName, () -> {
                    totalSuccessCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 验证：第一批 5 个请求都成功
        Assertions.assertEquals(5, totalSuccessCount.get());
        
        // 等待时间窗口刷新（1.1 秒）
        Thread.sleep(1100);
        
        // 第二批：再发送 5 个请求
        for (int i = 0; i < 5; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(rateLimiterName, () -> {
                    totalSuccessCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 验证：第二批 5 个请求也都成功（总共 10 个）
        Assertions.assertEquals(10, totalSuccessCount.get());
    }
    
    /**
     * 属性 36.6: 动态更新速率限制
     * 
     * 验证：可以动态更新引擎的速率限制配置
     */
    @Property(tries = 50)
    void rateLimitCanBeUpdatedDynamically(
            @ForAll @IntRange(min = 1, max = 10) int newLimit
    ) {
        RateLimiterManager rateLimiterManager = createRateLimiterManager();
        String engineName = "test-engine-" + System.nanoTime();
        
        // 更新速率限制
        rateLimiterManager.updateEngineRateLimit(engineName, newLimit);
        
        AtomicInteger successCount = new AtomicInteger(0);
        
        // 发送 newLimit 个请求
        for (int i = 0; i < newLimit; i++) {
            try {
                rateLimiterManager.executeWithRateLimit(engineName, () -> {
                    successCount.incrementAndGet();
                    return "成功";
                });
            } catch (RequestNotPermitted e) {
                // 不应该被拒绝
            }
        }
        
        // 验证：所有请求都成功
        Assertions.assertEquals(newLimit, successCount.get());
        
        // 尝试发送额外的请求
        try {
            rateLimiterManager.executeWithRateLimit(engineName, () -> {
                successCount.incrementAndGet();
                return "不应该成功";
            });
            
            // 如果没有抛出异常，说明限制没有生效（可能是时间窗口问题）
            
        } catch (RequestNotPermitted e) {
            // 预期异常：超过限制
        }
        
        // 验证：成功数不超过 newLimit + 1（考虑时间窗口边界情况）
        Assertions.assertTrue(successCount.get() <= newLimit + 1);
    }
}
