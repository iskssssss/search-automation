package com.zhixiaoyuan.search.monitoring.health;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EngineHealthStatus 单元测试
 * 
 * 测试覆盖：
 * - 初始状态验证
 * - 成功记录功能
 * - 失败记录功能
 * - 连续失败计数
 * - 时间戳更新
 * - 重置功能
 * - 线程安全性
 */
@DisplayName("EngineHealthStatus 单元测试")
class EngineHealthStatusTest {
    
    private EngineHealthStatus healthStatus;
    
    @BeforeEach
    void setUp() {
        healthStatus = new EngineHealthStatus("google");
    }
    
    @Test
    @DisplayName("初始状态应该是健康的")
    void testInitialState() {
        // 验证初始状态
        assertEquals("google", healthStatus.getEngineName());
        assertTrue(healthStatus.isHealthy(), "初始状态应该是健康的");
        assertEquals(0, healthStatus.getConsecutiveFailures(), "初始连续失败次数应该为 0");
        assertNotNull(healthStatus.getLastCheckTime(), "最后检查时间应该被初始化");
        assertNull(healthStatus.getLastSuccessTime(), "最后成功时间初始应该为 null");
        assertNull(healthStatus.getLastFailureTime(), "最后失败时间初始应该为 null");
    }
    
    @Test
    @DisplayName("recordSuccess 应该重置失败计数并更新时间戳")
    void testRecordSuccess() throws InterruptedException {
        // 先记录一些失败
        healthStatus.recordFailure();
        healthStatus.recordFailure();
        assertEquals(2, healthStatus.getConsecutiveFailures());
        assertFalse(healthStatus.isHealthy());
        
        // 等待一小段时间以确保时间戳不同
        Thread.sleep(10);
        
        // 记录成功
        Instant beforeSuccess = Instant.now();
        healthStatus.recordSuccess();
        Instant afterSuccess = Instant.now();
        
        // 验证状态
        assertTrue(healthStatus.isHealthy(), "记录成功后应该是健康的");
        assertEquals(0, healthStatus.getConsecutiveFailures(), "连续失败次数应该被重置为 0");
        
        // 验证时间戳
        assertNotNull(healthStatus.getLastSuccessTime());
        assertNotNull(healthStatus.getLastCheckTime());
        
        // 验证时间戳在合理范围内
        assertTrue(
            !healthStatus.getLastSuccessTime().isBefore(beforeSuccess) &&
            !healthStatus.getLastSuccessTime().isAfter(afterSuccess),
            "最后成功时间应该在调用前后之间"
        );
        
        assertEquals(
            healthStatus.getLastSuccessTime(),
            healthStatus.getLastCheckTime(),
            "成功时，最后检查时间应该等于最后成功时间"
        );
    }
    
    @Test
    @DisplayName("recordFailure 应该增加失败计数并更新时间戳")
    void testRecordFailure() throws InterruptedException {
        // 先记录一次成功
        healthStatus.recordSuccess();
        assertTrue(healthStatus.isHealthy());
        
        // 等待一小段时间
        Thread.sleep(10);
        
        // 记录失败
        Instant beforeFailure = Instant.now();
        int failures = healthStatus.recordFailure();
        Instant afterFailure = Instant.now();
        
        // 验证状态
        assertFalse(healthStatus.isHealthy(), "记录失败后应该是不健康的");
        assertEquals(1, failures, "应该返回当前失败次数");
        assertEquals(1, healthStatus.getConsecutiveFailures());
        
        // 验证时间戳
        assertNotNull(healthStatus.getLastFailureTime());
        assertNotNull(healthStatus.getLastCheckTime());
        
        // 验证时间戳在合理范围内
        assertTrue(
            !healthStatus.getLastFailureTime().isBefore(beforeFailure) &&
            !healthStatus.getLastFailureTime().isAfter(afterFailure),
            "最后失败时间应该在调用前后之间"
        );
        
        assertEquals(
            healthStatus.getLastFailureTime(),
            healthStatus.getLastCheckTime(),
            "失败时，最后检查时间应该等于最后失败时间"
        );
    }
    
    @Test
    @DisplayName("连续失败应该正确累加")
    void testConsecutiveFailures() {
        // 记录多次失败
        assertEquals(1, healthStatus.recordFailure());
        assertEquals(2, healthStatus.recordFailure());
        assertEquals(3, healthStatus.recordFailure());
        assertEquals(4, healthStatus.recordFailure());
        assertEquals(5, healthStatus.recordFailure());
        
        assertEquals(5, healthStatus.getConsecutiveFailures());
        assertFalse(healthStatus.isHealthy());
    }
    
    @Test
    @DisplayName("成功后再失败应该重新开始计数")
    void testFailureCountResetAfterSuccess() {
        // 记录失败
        healthStatus.recordFailure();
        healthStatus.recordFailure();
        assertEquals(2, healthStatus.getConsecutiveFailures());
        
        // 记录成功（重置计数）
        healthStatus.recordSuccess();
        assertEquals(0, healthStatus.getConsecutiveFailures());
        
        // 再次记录失败
        healthStatus.recordFailure();
        assertEquals(1, healthStatus.getConsecutiveFailures(), "失败计数应该从 1 重新开始");
    }
    
    @Test
    @DisplayName("reset 方法应该重置所有状态")
    void testReset() throws InterruptedException {
        // 记录一些失败
        healthStatus.recordFailure();
        healthStatus.recordFailure();
        healthStatus.recordFailure();
        
        assertEquals(3, healthStatus.getConsecutiveFailures());
        assertFalse(healthStatus.isHealthy());
        
        // 等待一小段时间
        Thread.sleep(10);
        
        // 重置
        Instant beforeReset = Instant.now();
        healthStatus.reset();
        Instant afterReset = Instant.now();
        
        // 验证状态被重置
        assertTrue(healthStatus.isHealthy(), "重置后应该是健康的");
        assertEquals(0, healthStatus.getConsecutiveFailures(), "重置后失败计数应该为 0");
        
        // 验证最后检查时间被更新
        assertNotNull(healthStatus.getLastCheckTime());
        assertTrue(
            !healthStatus.getLastCheckTime().isBefore(beforeReset) &&
            !healthStatus.getLastCheckTime().isAfter(afterReset),
            "重置后最后检查时间应该被更新"
        );
    }
    
    @Test
    @DisplayName("toString 应该包含所有关键信息")
    void testToString() {
        healthStatus.recordFailure();
        
        String result = healthStatus.toString();
        
        // 验证包含关键字段
        assertTrue(result.contains("engineName='google'"));
        assertTrue(result.contains("healthy=false"));
        assertTrue(result.contains("consecutiveFailures=1"));
        assertTrue(result.contains("lastCheckTime="));
    }
    
    @Test
    @DisplayName("并发场景下的线程安全性测试")
    void testThreadSafety() throws InterruptedException {
        int threadCount = 10;
        int operationsPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        
        // 启动多个线程并发操作
        for (int i = 0; i < threadCount; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                try {
                    for (int j = 0; j < operationsPerThread; j++) {
                        if (threadIndex % 2 == 0) {
                            healthStatus.recordFailure();
                        } else {
                            healthStatus.recordSuccess();
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        // 等待所有线程完成
        assertTrue(latch.await(10, TimeUnit.SECONDS), "所有线程应该在超时前完成");
        executor.shutdown();
        
        // 验证状态一致性（不应该抛出异常或出现不一致）
        int failures = healthStatus.getConsecutiveFailures();
        assertTrue(failures >= 0, "失败计数应该是非负数");
        
        // 验证时间戳不为 null
        assertNotNull(healthStatus.getLastCheckTime());
    }
    
    @Test
    @DisplayName("多次成功记录应该保持失败计数为 0")
    void testMultipleSuccessRecords() {
        healthStatus.recordSuccess();
        healthStatus.recordSuccess();
        healthStatus.recordSuccess();
        
        assertEquals(0, healthStatus.getConsecutiveFailures());
        assertTrue(healthStatus.isHealthy());
    }
    
    @Test
    @DisplayName("最后成功时间和最后失败时间应该独立更新")
    void testIndependentTimestamps() throws InterruptedException {
        // 记录成功
        healthStatus.recordSuccess();
        Instant firstSuccessTime = healthStatus.getLastSuccessTime();
        assertNotNull(firstSuccessTime);
        assertNull(healthStatus.getLastFailureTime());
        
        Thread.sleep(10);
        
        // 记录失败
        healthStatus.recordFailure();
        Instant firstFailureTime = healthStatus.getLastFailureTime();
        assertNotNull(firstFailureTime);
        assertEquals(firstSuccessTime, healthStatus.getLastSuccessTime(), 
            "最后成功时间不应该被失败记录改变");
        
        Thread.sleep(10);
        
        // 再次记录成功
        healthStatus.recordSuccess();
        Instant secondSuccessTime = healthStatus.getLastSuccessTime();
        assertTrue(secondSuccessTime.isAfter(firstSuccessTime), 
            "第二次成功时间应该晚于第一次");
        assertEquals(firstFailureTime, healthStatus.getLastFailureTime(), 
            "最后失败时间不应该被成功记录改变");
    }
}
