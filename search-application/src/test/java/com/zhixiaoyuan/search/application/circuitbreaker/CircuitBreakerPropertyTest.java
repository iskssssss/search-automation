package com.zhixiaoyuan.search.application.circuitbreaker;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 属性测试：断路器模式
 * 
 * 属性 18: 断路器模式
 * 验证需求: 4.5
 * 
 * 验证内容：
 * 1. 连续失败后断路器打开
 * 2. 打开状态下请求快速失败
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class CircuitBreakerPropertyTest {
    
    private CircuitBreakerManager createCircuitBreakerManager() {
        // 创建断路器管理器配置
        CircuitBreakerManagerConfig config = new CircuitBreakerManagerConfig();
        config.setFailureRateThreshold(50.0f);  // 失败率阈值 50%
        config.setSlidingWindowSize(10);  // 滑动窗口大小 10
        config.setMinimumNumberOfCalls(5);  // 最小调用次数 5
        config.setWaitDurationInOpenStateMillis(1000);  // 打开状态等待时间 1 秒
        config.setPermittedNumberOfCallsInHalfOpenState(3);  // 半开状态允许调用次数 3
        config.setAutomaticTransitionEnabled(false);  // 禁用自动转换（便于测试）
        
        return new CircuitBreakerManager(config);
    }
    
    /**
     * 属性 18.1: 连续失败后断路器打开
     * 
     * 验证：当失败率超过阈值时，断路器自动打开
     */
    @Property(tries = 50)
    void circuitBreakerShouldOpenAfterConsecutiveFailures(
            @ForAll @IntRange(min = 5, max = 10) int failureCount
    ) {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        AtomicInteger attemptCount = new AtomicInteger(0);
        
        // 执行多次失败操作
        for (int i = 0; i < failureCount; i++) {
            try {
                circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                    attemptCount.incrementAndGet();
                    throw new RuntimeException("模拟失败");
                });
            } catch (Exception e) {
                // 预期异常（RuntimeException 或 CallNotPermittedException）
            }
        }
        
        // 验证：断路器状态为 OPEN
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.OPEN, state);
        
        // 验证：实际执行次数至少达到最小调用次数（5次）
        // 一旦断路器打开，后续调用不会执行实际操作
        Assertions.assertTrue(attemptCount.get() >= 5, 
                "实际执行次数应至少为最小调用次数(5)，实际为: " + attemptCount.get());
    }
    
    /**
     * 属性 18.2: 打开状态下请求快速失败
     * 
     * 验证：当断路器打开时，后续请求立即失败，不执行实际操作
     */
    @Property(tries = 50)
    void openCircuitBreakerShouldRejectCallsImmediately() {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        AtomicInteger executionCount = new AtomicInteger(0);
        
        // 1. 先触发断路器打开（执行 10 次失败操作）
        for (int i = 0; i < 10; i++) {
            try {
                circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                    executionCount.incrementAndGet();
                    throw new RuntimeException("模拟失败");
                });
            } catch (RuntimeException e) {
                // 预期异常
            }
        }
        
        // 验证：断路器已打开
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.OPEN, state);
        
        int executionCountBeforeOpen = executionCount.get();
        
        // 2. 断路器打开后，尝试执行新操作
        try {
            circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                executionCount.incrementAndGet();
                return "不应该执行";
            });
            
            Assertions.fail("应该抛出 CallNotPermittedException");
            
        } catch (CallNotPermittedException e) {
            // 预期异常：断路器打开，请求被拒绝
        }
        
        // 验证：操作没有被执行（executionCount 没有增加）
        Assertions.assertEquals(executionCountBeforeOpen, executionCount.get());
    }
    
    /**
     * 属性 18.3: 失败率低于阈值时断路器保持关闭
     * 
     * 验证：当失败率低于阈值时，断路器保持关闭状态
     */
    @Property(tries = 50)
    void circuitBreakerShouldStayClosedWhenFailureRateBelowThreshold(
            @ForAll @IntRange(min = 1, max = 4) int failureCount
    ) {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        
        // 先执行足够的成功操作，确保失败率低于阈值
        // 执行 10 次成功操作
        for (int i = 0; i < 10; i++) {
            circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                return "成功";
            });
        }
        
        // 然后执行少量失败操作（1-4次）
        // 总共 11-14 次调用，失败率为 7%-28%，远低于 50% 阈值
        for (int i = 0; i < failureCount; i++) {
            try {
                circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                    throw new RuntimeException("模拟失败");
                });
            } catch (RuntimeException e) {
                // 预期异常
            }
        }
        
        // 验证：断路器状态为 CLOSED
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.CLOSED, state);
    }
    
    /**
     * 属性 18.4: 手动打开断路器
     * 
     * 验证：可以手动打开断路器，后续请求被拒绝
     */
    @Property(tries = 50)
    void manuallyOpenedCircuitBreakerShouldRejectCalls() {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        AtomicInteger executionCount = new AtomicInteger(0);
        
        // 手动打开断路器
        circuitBreakerManager.transitionToOpenState(circuitBreakerName);
        
        // 验证：断路器状态为 OPEN
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.OPEN, state);
        
        // 尝试执行操作
        try {
            circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                executionCount.incrementAndGet();
                return "不应该执行";
            });
            
            Assertions.fail("应该抛出 CallNotPermittedException");
            
        } catch (CallNotPermittedException e) {
            // 预期异常
        }
        
        // 验证：操作没有被执行
        Assertions.assertEquals(0, executionCount.get());
    }
    
    /**
     * 属性 18.5: 手动关闭断路器
     * 
     * 验证：可以手动关闭断路器，恢复正常操作
     */
    @Property(tries = 50)
    void manuallyClosedCircuitBreakerShouldAllowCalls() {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        
        // 1. 先手动打开断路器
        circuitBreakerManager.transitionToOpenState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.OPEN, 
                circuitBreakerManager.getCircuitBreakerState(circuitBreakerName));
        
        // 2. 手动关闭断路器
        circuitBreakerManager.transitionToClosedState(circuitBreakerName);
        
        // 验证：断路器状态为 CLOSED
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.CLOSED, state);
        
        // 3. 执行操作应该成功
        String result = circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
            return "成功";
        });
        
        Assertions.assertEquals("成功", result);
    }
    
    /**
     * 属性 18.6: 重置断路器
     * 
     * 验证：重置断路器会清除统计数据并关闭断路器
     */
    @Property(tries = 50)
    void resetCircuitBreakerShouldClearStatistics() {
        CircuitBreakerManager circuitBreakerManager = createCircuitBreakerManager();
        String circuitBreakerName = "test-cb-" + System.nanoTime();
        
        // 1. 执行一些失败操作
        for (int i = 0; i < 10; i++) {
            try {
                circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
                    throw new RuntimeException("模拟失败");
                });
            } catch (RuntimeException e) {
                // 预期异常
            }
        }
        
        // 验证：断路器已打开
        Assertions.assertEquals(CircuitBreaker.State.OPEN, 
                circuitBreakerManager.getCircuitBreakerState(circuitBreakerName));
        
        // 2. 重置断路器
        circuitBreakerManager.reset(circuitBreakerName);
        
        // 验证：断路器状态为 CLOSED
        CircuitBreaker.State state = circuitBreakerManager.getCircuitBreakerState(circuitBreakerName);
        Assertions.assertEquals(CircuitBreaker.State.CLOSED, state);
        
        // 3. 执行操作应该成功
        String result = circuitBreakerManager.executeWithCircuitBreaker(circuitBreakerName, () -> {
            return "成功";
        });
        
        Assertions.assertEquals("成功", result);
    }
}
