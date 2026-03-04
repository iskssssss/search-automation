package com.zhixiaoyuan.search.monitoring.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UserBehaviorTracker 单元测试
 * 
 * 测试用户行为追踪功能：
 * - 关键词频率统计
 * - 搜索引擎使用统计
 * - 时段分布统计
 * - 重试和失败模式追踪
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
class UserBehaviorTrackerTest {
    
    private MeterRegistry meterRegistry;
    private UserBehaviorTracker tracker;
    
    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        tracker = new UserBehaviorTracker(meterRegistry);
    }
    
    @Test
    void testRecordKeyword() {
        // 记录关键词
        tracker.recordKeyword("java");
        tracker.recordKeyword("Java");  // 应该被标准化为 "java"
        tracker.recordKeyword("python");
        
        // 验证频率
        assertEquals(2, tracker.getKeywordFrequency("java"));
        assertEquals(1, tracker.getKeywordFrequency("python"));
        assertEquals(0, tracker.getKeywordFrequency("nonexistent"));
    }
    
    @Test
    void testRecordKeywordWithNullOrBlank() {
        // 记录 null 或空白关键词应该被忽略
        tracker.recordKeyword(null);
        tracker.recordKeyword("");
        tracker.recordKeyword("   ");
        
        // 验证没有记录任何关键词
        Map<String, Long> topKeywords = tracker.getTopKeywords(10);
        assertTrue(topKeywords.isEmpty());
    }
    
    @Test
    void testGetTopKeywords() {
        // 记录多个关键词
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
    
    @Test
    void testRecordEngineUsage() {
        // 记录搜索引擎使用
        tracker.recordEngineUsage("google");
        tracker.recordEngineUsage("google");
        tracker.recordEngineUsage("bing");
        
        // 获取使用统计
        Map<String, Double> usageStats = tracker.getEngineUsageStats();
        
        assertEquals(2, usageStats.size());
        assertEquals(2.0, usageStats.get("google"));
        assertEquals(1.0, usageStats.get("bing"));
    }
    
    @Test
    void testRecordSearchTimePeriod() {
        // 记录搜索时段（当前时间）
        tracker.recordSearchTimePeriod();
        tracker.recordSearchTimePeriod();
        
        // 获取时段分布
        Map<Integer, Double> distribution = tracker.getHourlyDistribution();
        
        // 应该有当前小时的记录
        assertFalse(distribution.isEmpty());
        
        // 当前小时应该有 2 次搜索
        int currentHour = java.time.LocalDateTime.now().getHour();
        assertEquals(2.0, distribution.get(currentHour));
    }
    
    @Test
    void testRecordRetry() {
        // 记录重试事件
        tracker.recordRetry("google", "timeout", 1);
        tracker.recordRetry("google", "timeout", 2);
        tracker.recordRetry("bing", "network_error", 1);
        
        // 验证 Micrometer 计数器已更新
        double googleTimeoutRetries = meterRegistry.counter(
            "search.retry.pattern",
            "engine", "google",
            "reason", "timeout"
        ).count();
        
        assertEquals(2.0, googleTimeoutRetries);
        
        double bingNetworkRetries = meterRegistry.counter(
            "search.retry.pattern",
            "engine", "bing",
            "reason", "network_error"
        ).count();
        
        assertEquals(1.0, bingNetworkRetries);
    }
    
    @Test
    void testRecordFailurePattern() {
        // 记录失败模式
        tracker.recordFailurePattern("google", "captcha", "fatal_error");
        tracker.recordFailurePattern("google", "timeout", "transient_error");
        tracker.recordFailurePattern("google", "timeout", "transient_error");
        
        // 验证 Micrometer 计数器已更新
        double captchaFailures = meterRegistry.counter(
            "search.failure.pattern",
            "engine", "google",
            "failure_type", "captcha",
            "context", "fatal_error"
        ).count();
        
        assertEquals(1.0, captchaFailures);
        
        double timeoutFailures = meterRegistry.counter(
            "search.failure.pattern",
            "engine", "google",
            "failure_type", "timeout",
            "context", "transient_error"
        ).count();
        
        assertEquals(2.0, timeoutFailures);
    }
    
    @Test
    void testClearStats() {
        // 记录一些数据
        tracker.recordKeyword("java");
        tracker.recordKeyword("python");
        tracker.recordEngineUsage("google");
        
        // 验证数据存在
        assertEquals(1, tracker.getKeywordFrequency("java"));
        assertFalse(tracker.getEngineUsageStats().isEmpty());
        
        // 清除统计数据
        tracker.clearStats();
        
        // 验证关键词数据已清除
        assertEquals(0, tracker.getKeywordFrequency("java"));
        assertTrue(tracker.getTopKeywords(10).isEmpty());
        
        // 注意：Micrometer 计数器不会被清除（这是预期行为）
    }
    
    @Test
    void testKeywordNormalization() {
        // 测试关键词标准化（转小写、去除空格）
        tracker.recordKeyword("  Java Programming  ");
        tracker.recordKeyword("java programming");
        tracker.recordKeyword("JAVA PROGRAMMING");
        
        // 所有变体应该被标准化为同一个关键词
        assertEquals(3, tracker.getKeywordFrequency("java programming"));
    }
    
    @Test
    void testLongKeywordTruncation() {
        // 测试超长关键词截断（用于 Prometheus 标签）
        String longKeyword = "a".repeat(100);
        
        // 应该不会抛出异常
        assertDoesNotThrow(() -> tracker.recordKeyword(longKeyword));
        
        // 验证关键词被记录
        assertEquals(1, tracker.getKeywordFrequency(longKeyword));
    }
}
