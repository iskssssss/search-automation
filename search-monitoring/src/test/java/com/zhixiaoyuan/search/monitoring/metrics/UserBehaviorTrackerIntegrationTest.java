package com.zhixiaoyuan.search.monitoring.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UserBehaviorTracker 集成测试
 * 
 * 模拟真实的搜索流程，验证用户行为追踪功能的完整性
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
class UserBehaviorTrackerIntegrationTest {
    
    private MeterRegistry meterRegistry;
    private UserBehaviorTracker tracker;
    
    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        tracker = new UserBehaviorTracker(meterRegistry);
    }
    
    /**
     * 测试完整的搜索流程追踪
     * 
     * 模拟场景：
     * 1. 用户搜索 "java" 关键词
     * 2. 使用 Google 搜索引擎
     * 3. 在上午时段搜索
     * 4. 搜索成功
     */
    @Test
    void testCompleteSearchFlowTracking() {
        // 模拟搜索流程
        String keyword = "java";
        String engine = "google";
        
        // 1. 记录关键词
        tracker.recordKeyword(keyword);
        
        // 2. 记录引擎使用
        tracker.recordEngineUsage(engine);
        
        // 3. 记录搜索时段
        tracker.recordSearchTimePeriod();
        
        // 验证关键词被记录
        assertEquals(1, tracker.getKeywordFrequency(keyword));
        
        // 验证引擎使用被记录
        Map<String, Double> engineUsage = tracker.getEngineUsageStats();
        assertEquals(1.0, engineUsage.get(engine));
        
        // 验证时段分布被记录
        Map<Integer, Double> distribution = tracker.getHourlyDistribution();
        assertFalse(distribution.isEmpty());
    }
    
    /**
     * 测试重试场景的追踪
     * 
     * 模拟场景：
     * 1. 第一次搜索超时
     * 2. 第一次重试
     * 3. 第二次重试
     * 4. 最终成功
     */
    @Test
    void testRetryScenarioTracking() {
        String engine = "google";
        String keyword = "python";
        
        // 记录初始搜索
        tracker.recordKeyword(keyword);
        tracker.recordEngineUsage(engine);
        tracker.recordSearchTimePeriod();
        
        // 模拟第一次重试（超时）
        tracker.recordRetry(engine, "timeout", 1);
        
        // 模拟第二次重试（超时）
        tracker.recordRetry(engine, "timeout", 2);
        
        // 验证重试被记录
        double retryCount = meterRegistry.counter(
            "search.retry.pattern",
            "engine", engine,
            "reason", "timeout"
        ).count();
        
        assertEquals(2.0, retryCount);
        
        // 验证重试次数分布
        double attempt1Count = meterRegistry.counter(
            "search.retry.attempts",
            "engine", engine,
            "attempt", "1"
        ).count();
        
        double attempt2Count = meterRegistry.counter(
            "search.retry.attempts",
            "engine", engine,
            "attempt", "2"
        ).count();
        
        assertEquals(1.0, attempt1Count);
        assertEquals(1.0, attempt2Count);
    }
    
    /**
     * 测试失败场景的追踪
     * 
     * 模拟场景：
     * 1. 搜索遇到验证码
     * 2. 验证码检测失败（致命错误）
     */
    @Test
    void testFailureScenarioTracking() {
        String engine = "google";
        String keyword = "test";
        
        // 记录初始搜索
        tracker.recordKeyword(keyword);
        tracker.recordEngineUsage(engine);
        tracker.recordSearchTimePeriod();
        
        // 模拟验证码失败
        tracker.recordFailurePattern(engine, "captcha", "fatal_error");
        
        // 验证失败被记录
        double failureCount = meterRegistry.counter(
            "search.failure.pattern",
            "engine", engine,
            "failure_type", "captcha",
            "context", "fatal_error"
        ).count();
        
        assertEquals(1.0, failureCount);
    }
    
    /**
     * 测试多用户并发搜索场景
     * 
     * 模拟场景：
     * 1. 多个用户同时搜索不同关键词
     * 2. 使用不同的搜索引擎
     * 3. 在不同时段搜索
     */
    @Test
    void testConcurrentSearchTracking() {
        // 用户 1：搜索 "java"，使用 Google
        tracker.recordKeyword("java");
        tracker.recordEngineUsage("google");
        tracker.recordSearchTimePeriod();
        
        // 用户 2：搜索 "python"，使用 Bing
        tracker.recordKeyword("python");
        tracker.recordEngineUsage("bing");
        tracker.recordSearchTimePeriod();
        
        // 用户 3：再次搜索 "java"，使用 Google
        tracker.recordKeyword("java");
        tracker.recordEngineUsage("google");
        tracker.recordSearchTimePeriod();
        
        // 验证关键词频率
        assertEquals(2, tracker.getKeywordFrequency("java"));
        assertEquals(1, tracker.getKeywordFrequency("python"));
        
        // 验证引擎使用统计
        Map<String, Double> engineUsage = tracker.getEngineUsageStats();
        assertEquals(2.0, engineUsage.get("google"));
        assertEquals(1.0, engineUsage.get("bing"));
        
        // 验证时段分布
        Map<Integer, Double> distribution = tracker.getHourlyDistribution();
        int currentHour = java.time.LocalDateTime.now().getHour();
        assertEquals(3.0, distribution.get(currentHour));
    }
    
    /**
     * 测试热门关键词统计
     * 
     * 模拟场景：
     * 1. 多个用户搜索不同关键词
     * 2. 统计热门关键词
     */
    @Test
    void testTopKeywordsTracking() {
        // 模拟多次搜索
        tracker.recordKeyword("java");
        tracker.recordKeyword("java");
        tracker.recordKeyword("java");
        tracker.recordKeyword("python");
        tracker.recordKeyword("python");
        tracker.recordKeyword("javascript");
        
        // 获取前 2 个热门关键词
        Map<String, Long> topKeywords = tracker.getTopKeywords(2);
        
        assertEquals(2, topKeywords.size());
        assertTrue(topKeywords.containsKey("java"));
        assertTrue(topKeywords.containsKey("python"));
        assertEquals(3L, topKeywords.get("java"));
        assertEquals(2L, topKeywords.get("python"));
    }
    
    /**
     * 测试完整的失败-重试-成功流程
     * 
     * 模拟场景：
     * 1. 第一次搜索超时（瞬态错误）
     * 2. 第一次重试
     * 3. 第二次重试
     * 4. 最终成功
     */
    @Test
    void testCompleteFailureRetrySuccessFlow() {
        String engine = "google";
        String keyword = "test";
        
        // 1. 记录初始搜索
        tracker.recordKeyword(keyword);
        tracker.recordEngineUsage(engine);
        tracker.recordSearchTimePeriod();
        
        // 2. 第一次失败（超时）
        tracker.recordFailurePattern(engine, "timeout", "transient_error");
        
        // 3. 第一次重试
        tracker.recordRetry(engine, "timeout", 1);
        
        // 4. 第二次失败（超时）
        tracker.recordFailurePattern(engine, "timeout", "transient_error");
        
        // 5. 第二次重试
        tracker.recordRetry(engine, "timeout", 2);
        
        // 6. 最终成功（再次记录引擎使用）
        tracker.recordEngineUsage(engine);
        
        // 验证失败被记录
        double failureCount = meterRegistry.counter(
            "search.failure.pattern",
            "engine", engine,
            "failure_type", "timeout",
            "context", "transient_error"
        ).count();
        
        assertEquals(2.0, failureCount);
        
        // 验证重试被记录
        double retryCount = meterRegistry.counter(
            "search.retry.pattern",
            "engine", engine,
            "reason", "timeout"
        ).count();
        
        assertEquals(2.0, retryCount);
        
        // 验证引擎使用被记录（初始 + 成功）
        Map<String, Double> engineUsage = tracker.getEngineUsageStats();
        assertEquals(2.0, engineUsage.get(engine));
    }
}
