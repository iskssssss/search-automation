package com.zhixiaoyuan.search.monitoring.trace;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Trace ID 生成和透传的属性测试
 * 
 * 属性 29: Trace ID 生成和透传
 * 验证需求: 8.1 - 为每次 API 请求分配全局唯一的 Trace_ID，并在所有相关日志和上下文中透传
 * 
 * 测试目标：
 * 1. 验证每个请求生成唯一 Trace ID
 * 2. 验证 Trace ID 在所有日志中透传
 * 3. 验证 Trace ID 在多线程环境下的隔离性
 * 4. 验证 Trace ID 的格式正确性
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
class TraceIdPropertyTest {
    
    private static final Logger logger = LoggerFactory.getLogger(TraceIdPropertyTest.class);
    
    /**
     * 属性 29.1: 每次生成的 Trace ID 都是唯一的
     * 
     * 验证：生成大量 Trace ID，确保没有重复
     */
    @Property(tries = 100)
    @Label("属性 29.1: 每次生成的 Trace ID 都是唯一的")
    void traceIdsShouldBeUnique(@ForAll @IntRange(min = 100, max = 1000) int count) {
        // Arrange & Act: 生成指定数量的 Trace ID
        Set<String> traceIds = new HashSet<>();
        for (int i = 0; i < count; i++) {
            String traceId = TraceContext.generateTraceId();
            traceIds.add(traceId);
            TraceContext.clear(); // 清理以便下次生成
        }
        
        // Assert: 所有 Trace ID 都是唯一的
        assert traceIds.size() == count : 
            String.format("期望生成 %d 个唯一的 Trace ID，但实际只有 %d 个", count, traceIds.size());
    }
    
    /**
     * 属性 29.2: Trace ID 格式正确
     * 
     * 验证：所有生成的 Trace ID 都符合预期格式 "trace-{UUID}"
     */
    @Property(tries = 100)
    @Label("属性 29.2: Trace ID 格式正确")
    void traceIdsShouldHaveCorrectFormat() {
        // Act: 生成 Trace ID
        String traceId = TraceContext.generateTraceId();
        
        try {
            // Assert: 验证格式
            assert traceId != null : "Trace ID 不能为 null";
            assert traceId.startsWith("trace-") : 
                String.format("Trace ID 应该以 'trace-' 开头，但实际是: %s", traceId);
            
            // 验证 UUID 部分的格式（应该是标准的 UUID 格式）
            String uuidPart = traceId.substring("trace-".length());
            assert uuidPart.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") :
                String.format("Trace ID 的 UUID 部分格式不正确: %s", uuidPart);
            
            // 验证可以解析为 UUID
            UUID.fromString(uuidPart);
            
        } finally {
            TraceContext.clear();
        }
    }
    
    /**
     * 属性 29.3: Trace ID 在同一线程内保持一致
     * 
     * 验证：在同一线程内多次获取 Trace ID，应该返回相同的值
     */
    @Property(tries = 100)
    @Label("属性 29.3: Trace ID 在同一线程内保持一致")
    void traceIdShouldBeConsistentWithinSameThread(@ForAll @IntRange(min = 2, max = 20) int retrievalCount) {
        try {
            // Arrange: 生成 Trace ID
            String originalTraceId = TraceContext.generateTraceId();
            
            // Act: 多次获取 Trace ID
            Set<String> retrievedTraceIds = new HashSet<>();
            for (int i = 0; i < retrievalCount; i++) {
                retrievedTraceIds.add(TraceContext.getTraceId());
            }
            
            // Assert: 所有获取的 Trace ID 都应该相同
            assert retrievedTraceIds.size() == 1 : 
                String.format("同一线程内应该返回相同的 Trace ID，但获取到了 %d 个不同的值", retrievedTraceIds.size());
            assert retrievedTraceIds.contains(originalTraceId) :
                "获取的 Trace ID 应该与原始生成的 Trace ID 相同";
            
        } finally {
            TraceContext.clear();
        }
    }
    
    /**
     * 属性 29.4: Trace ID 在不同线程间隔离
     * 
     * 验证：不同线程应该有不同的 Trace ID，互不干扰
     */
    @Property(tries = 50)
    @Label("属性 29.4: Trace ID 在不同线程间隔离")
    void traceIdsShouldBeIsolatedBetweenThreads(@ForAll @IntRange(min = 2, max = 10) int threadCount) 
            throws InterruptedException, ExecutionException {
        
        // Arrange: 创建线程池
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        
        try {
            // Act: 在多个线程中生成 Trace ID
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < threadCount; i++) {
                futures.add(executor.submit(() -> {
                    try {
                        String traceId = TraceContext.generateTraceId();
                        // 模拟一些工作
                        Thread.sleep(10);
                        // 验证 Trace ID 仍然一致
                        String retrievedTraceId = TraceContext.getTraceId();
                        assert traceId.equals(retrievedTraceId) : 
                            "线程内 Trace ID 应该保持一致";
                        return traceId;
                    } finally {
                        TraceContext.clear();
                    }
                }));
            }
            
            // 收集所有线程的 Trace ID
            Set<String> allTraceIds = new HashSet<>();
            for (Future<String> future : futures) {
                allTraceIds.add(future.get());
            }
            
            // Assert: 每个线程应该有唯一的 Trace ID
            assert allTraceIds.size() == threadCount :
                String.format("期望 %d 个线程生成 %d 个唯一的 Trace ID，但实际只有 %d 个",
                    threadCount, threadCount, allTraceIds.size());
            
        } finally {
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
    
    /**
     * 属性 29.5: Trace ID 透传到 MDC（日志上下文）
     * 
     * 验证：设置的 Trace ID 应该能够透传到 SLF4J 的 MDC 中，供日志系统使用
     */
    @Property(tries = 100)
    @Label("属性 29.5: Trace ID 透传到 MDC（日志上下文）")
    void traceIdShouldBePropagatedToMDC() {
        try {
            // Arrange & Act: 生成 Trace ID 并设置到 MDC
            String traceId = TraceContext.generateTraceId();
            MDC.put("traceId", traceId);
            
            // 模拟日志记录
            logger.info("测试日志 - Trace ID 应该在 MDC 中");
            
            // Assert: 验证 MDC 中的 Trace ID
            String mdcTraceId = MDC.get("traceId");
            assert mdcTraceId != null : "MDC 中应该包含 Trace ID";
            assert mdcTraceId.equals(traceId) : 
                String.format("MDC 中的 Trace ID (%s) 应该与生成的 Trace ID (%s) 相同", 
                    mdcTraceId, traceId);
            
        } finally {
            MDC.clear();
            TraceContext.clear();
        }
    }
    
    /**
     * 属性 29.6: Trace ID 可以被显式设置（透传场景）
     * 
     * 验证：支持从外部传入 Trace ID（如从 HTTP Header 中提取）
     */
    @Property(tries = 100)
    @Label("属性 29.6: Trace ID 可以被显式设置（透传场景）")
    void traceIdCanBeExplicitlySet(@ForAll("validTraceIds") String externalTraceId) {
        try {
            // Act: 设置外部传入的 Trace ID
            TraceContext.setTraceId(externalTraceId);
            
            // Assert: 获取的 Trace ID 应该与设置的相同
            String retrievedTraceId = TraceContext.getTraceId();
            assert retrievedTraceId.equals(externalTraceId) :
                String.format("获取的 Trace ID (%s) 应该与设置的 Trace ID (%s) 相同",
                    retrievedTraceId, externalTraceId);
            
        } finally {
            TraceContext.clear();
        }
    }
    
    /**
     * 属性 29.7: 清理 Trace ID 后不会影响其他线程
     * 
     * 验证：清理当前线程的 Trace ID 不会影响其他线程的 Trace ID
     */
    @Property(tries = 50)
    @Label("属性 29.7: 清理 Trace ID 后不会影响其他线程")
    void clearingTraceIdShouldNotAffectOtherThreads(@ForAll @IntRange(min = 3, max = 8) int threadCount)
            throws InterruptedException, ExecutionException {
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        
        try {
            // Arrange: 创建一个共享的标志，用于同步
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(threadCount);
            
            // 用于存储每个线程的 Trace ID
            ConcurrentHashMap<Integer, String> threadTraceIds = new ConcurrentHashMap<>();
            
            // Act: 在多个线程中生成 Trace ID
            for (int i = 0; i < threadCount; i++) {
                final int threadIndex = i;
                executor.submit(() -> {
                    try {
                        // 生成 Trace ID
                        String traceId = TraceContext.generateTraceId();
                        threadTraceIds.put(threadIndex, traceId);
                        
                        // 等待所有线程都生成了 Trace ID
                        startLatch.await();
                        
                        // 第一个线程清理 Trace ID
                        if (threadIndex == 0) {
                            TraceContext.clear();
                            Thread.sleep(50); // 给其他线程时间验证
                        } else {
                            // 其他线程验证 Trace ID 仍然存在
                            Thread.sleep(100);
                            String currentTraceId = TraceContext.getTraceIdIfPresent();
                            assert currentTraceId != null : 
                                String.format("线程 %d 的 Trace ID 不应该被其他线程的清理操作影响", threadIndex);
                            assert currentTraceId.equals(traceId) :
                                String.format("线程 %d 的 Trace ID 应该保持不变", threadIndex);
                        }
                        
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        TraceContext.clear();
                        doneLatch.countDown();
                    }
                });
            }
            
            // 启动所有线程
            startLatch.countDown();
            
            // 等待所有线程完成
            boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
            assert completed : "所有线程应该在超时前完成";
            
        } finally {
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
    
    /**
     * 属性 29.8: Trace ID 在异步操作中的传播
     * 
     * 验证：Trace ID 可以在异步操作中正确传播（需要显式传递）
     */
    @Property(tries = 50)
    @Label("属性 29.8: Trace ID 在异步操作中的传播")
    void traceIdShouldBePropagatedInAsyncOperations(@ForAll @IntRange(min = 2, max = 5) int asyncTaskCount)
            throws InterruptedException, ExecutionException {
        
        ExecutorService executor = Executors.newFixedThreadPool(asyncTaskCount);
        
        try {
            // Arrange: 在主线程生成 Trace ID
            String mainThreadTraceId = TraceContext.generateTraceId();
            
            // Act: 提交异步任务，显式传递 Trace ID
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < asyncTaskCount; i++) {
                final String traceIdToPropagate = mainThreadTraceId;
                futures.add(executor.submit(() -> {
                    try {
                        // 在异步任务中设置 Trace ID（模拟透传）
                        TraceContext.setTraceId(traceIdToPropagate);
                        
                        // 验证 Trace ID 已正确设置
                        String asyncTraceId = TraceContext.getTraceId();
                        return asyncTraceId.equals(traceIdToPropagate);
                        
                    } finally {
                        TraceContext.clear();
                    }
                }));
            }
            
            // Assert: 所有异步任务都应该成功传播 Trace ID
            for (Future<Boolean> future : futures) {
                boolean success = future.get();
                assert success : "异步任务应该成功传播 Trace ID";
            }
            
        } finally {
            TraceContext.clear();
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
    
    /**
     * 属性 29.9: TraceIdGenerator 生成的不同格式 Trace ID 都有效
     * 
     * 验证：TraceIdGenerator 提供的多种生成策略都能生成有效的 Trace ID
     */
    @Property(tries = 100)
    @Label("属性 29.9: TraceIdGenerator 生成的不同格式 Trace ID 都有效")
    void allTraceIdGenerationStrategiesShouldProduceValidIds() {
        // Act: 使用不同的生成策略
        String uuidTraceId = TraceIdGenerator.generateUuidTraceId();
        String compactTraceId = TraceIdGenerator.generateCompactTraceId();
        String timestampedTraceId = TraceIdGenerator.generateTimestampedTraceId();
        
        // Assert: 所有格式都应该有效
        assert TraceIdGenerator.isValidTraceId(uuidTraceId) :
            String.format("UUID 格式的 Trace ID 应该有效: %s", uuidTraceId);
        assert TraceIdGenerator.isValidTraceId(compactTraceId) :
            String.format("紧凑格式的 Trace ID 应该有效: %s", compactTraceId);
        assert TraceIdGenerator.isValidTraceId(timestampedTraceId) :
            String.format("带时间戳的 Trace ID 应该有效: %s", timestampedTraceId);
        
        // 验证它们都是唯一的
        Set<String> allIds = Set.of(uuidTraceId, compactTraceId, timestampedTraceId);
        assert allIds.size() == 3 : "不同策略生成的 Trace ID 应该是唯一的";
    }
    
    /**
     * 属性 29.10: 带时间戳的 Trace ID 可以提取时间信息
     * 
     * 验证：从带时间戳的 Trace ID 中可以正确提取时间戳
     */
    @Property(tries = 100)
    @Label("属性 29.10: 带时间戳的 Trace ID 可以提取时间信息")
    void timestampedTraceIdShouldAllowTimestampExtraction() {
        // Arrange: 记录生成前的时间
        long beforeTimestamp = System.currentTimeMillis();
        
        // Act: 生成带时间戳的 Trace ID
        String timestampedTraceId = TraceIdGenerator.generateTimestampedTraceId();
        
        // 记录生成后的时间
        long afterTimestamp = System.currentTimeMillis();
        
        // 提取时间戳
        Long extractedTimestamp = TraceIdGenerator.extractTimestamp(timestampedTraceId);
        
        // Assert: 提取的时间戳应该在合理范围内
        assert extractedTimestamp != null : 
            String.format("应该能从 Trace ID 中提取时间戳: %s", timestampedTraceId);
        assert extractedTimestamp >= beforeTimestamp && extractedTimestamp <= afterTimestamp :
            String.format("提取的时间戳 (%d) 应该在生成前后的时间范围内 [%d, %d]",
                extractedTimestamp, beforeTimestamp, afterTimestamp);
    }
    
    // ==================== Arbitraries（数据生成器）====================
    
    /**
     * 生成有效的 Trace ID
     */
    @Provide
    Arbitrary<String> validTraceIds() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .numeric()
            .withChars('-')
            .ofMinLength(10)
            .ofMaxLength(50)
            .map(s -> "trace-" + s);
    }
}
