package com.zhixiaoyuan.search.application.timeout;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AdaptiveTimeoutManager 单元测试
 * 
 * 测试场景：
 * 1. 未启用自适应超时时返回默认值
 * 2. 样本不足时返回默认值
 * 3. 样本充足时计算自适应超时
 * 4. 超时值限制在最小/最大边界内
 * 5. 按时段分别统计
 * 6. EMA 算法正确性
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class AdaptiveTimeoutManagerTest {
    
    private AdaptiveTimeoutConfig config;
    private AdaptiveTimeoutManager manager;
    
    @BeforeEach
    void setUp() {
        config = new AdaptiveTimeoutConfig();
        config.setAdaptive(true);
        config.setMinSeconds(10);
        config.setMaxSeconds(60);
        config.setDefaultSeconds(30);
        config.setSafetyFactor(2.0);
        config.setAlpha(0.3);
        config.setMinSamples(10);
        
        manager = new AdaptiveTimeoutManager(config);
    }
    
    @Test
    void testGetAdaptiveTimeout_WhenDisabled_ReturnsDefault() {
        // Given: 禁用自适应超时
        config.setAdaptive(false);
        manager = new AdaptiveTimeoutManager(config);
        
        // When: 获取超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 返回默认值
        assertEquals(30, timeout.getSeconds());
    }
    
    @Test
    void testGetAdaptiveTimeout_WhenInsufficientSamples_ReturnsDefault() {
        // Given: 样本不足（少于 minSamples）
        for (int i = 0; i < 5; i++) {
            manager.recordResponseTime("google", 2000);
        }
        
        // When: 获取超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 返回默认值
        assertEquals(30, timeout.getSeconds());
    }
    
    @Test
    void testGetAdaptiveTimeout_WhenSufficientSamples_ReturnsAdaptiveValue() {
        // Given: 样本充足（>= minSamples）
        // 记录 10 次响应时间，平均约 2 秒
        for (int i = 0; i < 10; i++) {
            manager.recordResponseTime("google", 2000);
        }
        
        // When: 获取超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 返回自适应值（EMA * safetyFactor）
        // EMA ≈ 2 秒，超时 = 2 * 2.0 = 4 秒
        // 但会被限制在 minSeconds (10) 以上
        assertEquals(10, timeout.getSeconds());
    }
    
    @Test
    void testGetAdaptiveTimeout_RespectMinBoundary() {
        // Given: 响应时间很短（1 秒）
        for (int i = 0; i < 10; i++) {
            manager.recordResponseTime("google", 1000);
        }
        
        // When: 获取超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 不低于最小值
        assertTrue(timeout.getSeconds() >= config.getMinSeconds());
    }
    
    @Test
    void testGetAdaptiveTimeout_RespectMaxBoundary() {
        // Given: 响应时间很长（50 秒）
        for (int i = 0; i < 10; i++) {
            manager.recordResponseTime("google", 50000);
        }
        
        // When: 获取超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 不超过最大值
        assertTrue(timeout.getSeconds() <= config.getMaxSeconds());
    }
    
    @Test
    void testRecordResponseTime_UpdatesEMA() {
        // Given: 初始记录
        manager.recordResponseTime("google", 2000);
        
        // When: 记录新值
        manager.recordResponseTime("google", 4000);
        
        // Then: EMA 应该更新
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> stats = manager.getStats("google");
        assertFalse(stats.isEmpty());
        
        // 验证样本计数
        AdaptiveTimeoutManager.ResponseTimeStats morningStats = stats.values().iterator().next();
        assertEquals(2, morningStats.getSampleCount());
        
        // 验证 EMA 在合理范围内（2 到 4 之间）
        double ema = morningStats.getEmaSeconds();
        assertTrue(ema >= 2.0 && ema <= 4.0);
    }
    
    @Test
    void testRecordResponseTime_SeparateByTimePeriod() {
        // Given: 记录响应时间
        manager.recordResponseTime("google", 2000);
        manager.recordResponseTime("bing", 3000);
        
        // When: 获取统计信息
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> googleStats = manager.getStats("google");
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> bingStats = manager.getStats("bing");
        
        // Then: 不同引擎的统计应该独立
        assertFalse(googleStats.isEmpty());
        assertFalse(bingStats.isEmpty());
    }
    
    @Test
    void testEMACalculation() {
        // Given: alpha = 0.3
        double alpha = config.getAlpha();
        
        // 初始值：2 秒
        manager.recordResponseTime("google", 2000);
        
        // 新值：4 秒
        manager.recordResponseTime("google", 4000);
        
        // When: 获取 EMA
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> stats = manager.getStats("google");
        double ema = stats.values().iterator().next().getEmaSeconds();
        
        // Then: EMA = alpha * 4 + (1 - alpha) * 2 = 0.3 * 4 + 0.7 * 2 = 1.2 + 1.4 = 2.6
        assertEquals(2.6, ema, 0.01);
    }
    
    @Test
    void testClearStats() {
        // Given: 记录一些数据
        manager.recordResponseTime("google", 2000);
        manager.recordResponseTime("bing", 3000);
        
        // When: 清除统计
        manager.clearStats();
        
        // Then: 统计应该为空
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> googleStats = manager.getStats("google");
        Map<String, AdaptiveTimeoutManager.ResponseTimeStats> bingStats = manager.getStats("bing");
        
        assertTrue(googleStats.isEmpty());
        assertTrue(bingStats.isEmpty());
    }
    
    @Test
    void testResponseTimeStats_ToString() {
        // Given: 创建统计对象
        AdaptiveTimeoutManager.ResponseTimeStats stats = 
            new AdaptiveTimeoutManager.ResponseTimeStats(2.5, 0.3);
        
        // When: 调用 toString
        String str = stats.toString();
        
        // Then: 应该包含关键信息
        assertTrue(str.contains("emaSeconds=2.50"));
        assertTrue(str.contains("sampleCount=1"));
    }
    
    @Test
    void testAdaptiveTimeout_RealWorldScenario() {
        // Given: 模拟真实场景 - 响应时间逐渐增加
        // 早期响应快（2 秒）
        for (int i = 0; i < 5; i++) {
            manager.recordResponseTime("google", 2000);
        }
        
        // 后期响应慢（5 秒）
        for (int i = 0; i < 5; i++) {
            manager.recordResponseTime("google", 5000);
        }
        
        // When: 获取自适应超时
        Duration timeout = manager.getAdaptiveTimeout("google");
        
        // Then: 超时应该适应变化
        // EMA 应该在 2-5 秒之间，超时 = EMA * 2.0
        assertTrue(timeout.getSeconds() >= 10);  // 至少是最小值
        assertTrue(timeout.getSeconds() <= 20);  // 应该小于 5 * 2.0 = 10，但受最小值限制
    }
}
