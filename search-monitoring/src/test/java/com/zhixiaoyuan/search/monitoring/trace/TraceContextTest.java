package com.zhixiaoyuan.search.monitoring.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TraceContext 单元测试
 * 
 * 测试追踪上下文管理的核心功能：
 * - Trace ID 生成
 * - Trace ID 设置和获取
 * - ThreadLocal 隔离性
 * - 清理机制
 * 
 * @author zhixiaoyuan
 */
class TraceContextTest {
    
    @AfterEach
    void cleanup() {
        // 每个测试后清理 ThreadLocal，避免测试间干扰
        TraceContext.clear();
    }
    
    @Test
    void testGenerateTraceId_shouldReturnValidTraceId() {
        // When: 生成 Trace ID
        String traceId = TraceContext.generateTraceId();
        
        // Then: Trace ID 应该以 "trace-" 开头
        assertNotNull(traceId);
        assertTrue(traceId.startsWith("trace-"));
        assertTrue(traceId.length() > 6); // "trace-" + UUID
    }
    
    @Test
    void testGenerateTraceId_shouldSetTraceIdInThreadLocal() {
        // When: 生成 Trace ID
        String generatedTraceId = TraceContext.generateTraceId();
        
        // Then: 应该能通过 getTraceId() 获取到相同的 Trace ID
        String retrievedTraceId = TraceContext.getTraceId();
        assertEquals(generatedTraceId, retrievedTraceId);
    }
    
    @Test
    void testSetTraceId_shouldStoreTraceIdInThreadLocal() {
        // Given: 一个自定义的 Trace ID
        String customTraceId = "trace-custom-12345";
        
        // When: 设置 Trace ID
        TraceContext.setTraceId(customTraceId);
        
        // Then: 应该能获取到相同的 Trace ID
        assertEquals(customTraceId, TraceContext.getTraceId());
    }
    
    @Test
    void testSetTraceId_withNullValue_shouldThrowException() {
        // When & Then: 设置 null 应该抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            TraceContext.setTraceId(null);
        });
    }
    
    @Test
    void testSetTraceId_withEmptyString_shouldThrowException() {
        // When & Then: 设置空字符串应该抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            TraceContext.setTraceId("");
        });
    }
    
    @Test
    void testSetTraceId_withWhitespaceString_shouldThrowException() {
        // When & Then: 设置空白字符串应该抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            TraceContext.setTraceId("   ");
        });
    }
    
    @Test
    void testGetTraceId_withoutSetting_shouldAutoGenerate() {
        // When: 在没有设置 Trace ID 的情况下获取
        String traceId = TraceContext.getTraceId();
        
        // Then: 应该自动生成一个 Trace ID
        assertNotNull(traceId);
        assertTrue(traceId.startsWith("trace-"));
    }
    
    @Test
    void testGetTraceIdIfPresent_withoutSetting_shouldReturnNull() {
        // When: 在没有设置 Trace ID 的情况下获取
        String traceId = TraceContext.getTraceIdIfPresent();
        
        // Then: 应该返回 null（不自动生成）
        assertNull(traceId);
    }
    
    @Test
    void testGetTraceIdIfPresent_afterSetting_shouldReturnTraceId() {
        // Given: 设置一个 Trace ID
        String expectedTraceId = "trace-test-123";
        TraceContext.setTraceId(expectedTraceId);
        
        // When: 获取 Trace ID
        String traceId = TraceContext.getTraceIdIfPresent();
        
        // Then: 应该返回设置的 Trace ID
        assertEquals(expectedTraceId, traceId);
    }
    
    @Test
    void testHasTraceId_withoutSetting_shouldReturnFalse() {
        // When & Then: 没有设置 Trace ID 时应该返回 false
        assertFalse(TraceContext.hasTraceId());
    }
    
    @Test
    void testHasTraceId_afterSetting_shouldReturnTrue() {
        // Given: 设置一个 Trace ID
        TraceContext.setTraceId("trace-test-456");
        
        // When & Then: 设置后应该返回 true
        assertTrue(TraceContext.hasTraceId());
    }
    
    @Test
    void testClear_shouldRemoveTraceId() {
        // Given: 设置一个 Trace ID
        TraceContext.setTraceId("trace-test-789");
        assertTrue(TraceContext.hasTraceId());
        
        // When: 清除 Trace ID
        TraceContext.clear();
        
        // Then: Trace ID 应该被移除
        assertFalse(TraceContext.hasTraceId());
        assertNull(TraceContext.getTraceIdIfPresent());
    }
    
    @Test
    void testThreadLocalIsolation_differentThreadsShouldHaveDifferentTraceIds() throws InterruptedException {
        // Given: 主线程设置一个 Trace ID
        String mainThreadTraceId = TraceContext.generateTraceId();
        
        // When: 在另一个线程中生成不同的 Trace ID
        AtomicReference<String> otherThreadTraceId = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        
        Thread otherThread = new Thread(() -> {
            String traceId = TraceContext.generateTraceId();
            otherThreadTraceId.set(traceId);
            latch.countDown();
        });
        otherThread.start();
        
        // Then: 等待另一个线程完成
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        
        // 两个线程的 Trace ID 应该不同
        assertNotEquals(mainThreadTraceId, otherThreadTraceId.get());
        
        // 主线程的 Trace ID 应该保持不变
        assertEquals(mainThreadTraceId, TraceContext.getTraceId());
    }
    
    @Test
    void testThreadLocalIsolation_withThreadPool() throws InterruptedException {
        // Given: 创建线程池
        ExecutorService executor = Executors.newFixedThreadPool(3);
        CountDownLatch latch = new CountDownLatch(3);
        
        AtomicReference<String> traceId1 = new AtomicReference<>();
        AtomicReference<String> traceId2 = new AtomicReference<>();
        AtomicReference<String> traceId3 = new AtomicReference<>();
        
        // When: 在不同线程中生成 Trace ID
        executor.submit(() -> {
            try {
                traceId1.set(TraceContext.generateTraceId());
            } finally {
                latch.countDown();
            }
        });
        
        executor.submit(() -> {
            try {
                traceId2.set(TraceContext.generateTraceId());
            } finally {
                latch.countDown();
            }
        });
        
        executor.submit(() -> {
            try {
                traceId3.set(TraceContext.generateTraceId());
            } finally {
                latch.countDown();
            }
        });
        
        // Then: 等待所有任务完成
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        executor.shutdown();
        
        // 所有 Trace ID 应该不同
        assertNotNull(traceId1.get());
        assertNotNull(traceId2.get());
        assertNotNull(traceId3.get());
        assertNotEquals(traceId1.get(), traceId2.get());
        assertNotEquals(traceId2.get(), traceId3.get());
        assertNotEquals(traceId1.get(), traceId3.get());
    }
    
    @Test
    void testTraceIdPropagation_manualPropagation() throws InterruptedException {
        // Given: 主线程生成 Trace ID
        String mainTraceId = TraceContext.generateTraceId();
        
        // When: 手动传递 Trace ID 到另一个线程
        AtomicReference<String> childThreadTraceId = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        
        Thread childThread = new Thread(() -> {
            try {
                // 在子线程中设置相同的 Trace ID（模拟透传）
                TraceContext.setTraceId(mainTraceId);
                childThreadTraceId.set(TraceContext.getTraceId());
            } finally {
                TraceContext.clear();
                latch.countDown();
            }
        });
        childThread.start();
        
        // Then: 等待子线程完成
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        
        // 子线程应该获取到相同的 Trace ID
        assertEquals(mainTraceId, childThreadTraceId.get());
    }
    
    @Test
    void testMultipleGenerateCalls_shouldOverwritePreviousTraceId() {
        // Given: 生成第一个 Trace ID
        String firstTraceId = TraceContext.generateTraceId();
        
        // When: 再次生成 Trace ID
        String secondTraceId = TraceContext.generateTraceId();
        
        // Then: 第二个 Trace ID 应该覆盖第一个
        assertNotEquals(firstTraceId, secondTraceId);
        assertEquals(secondTraceId, TraceContext.getTraceId());
    }
}
