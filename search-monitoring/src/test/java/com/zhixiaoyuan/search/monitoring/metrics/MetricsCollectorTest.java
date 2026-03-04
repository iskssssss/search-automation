package com.zhixiaoyuan.search.monitoring.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MetricsCollector 单元测试
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@DisplayName("MetricsCollector 单元测试")
class MetricsCollectorTest {
    
    private MeterRegistry meterRegistry;
    private MetricsCollector metricsCollector;
    
    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metricsCollector = new MetricsCollector(meterRegistry);
    }
    
    @Test
    @DisplayName("应该正确记录搜索成功")
    void shouldRecordSearchSuccess() {
        // Given
        String engineName = "google";
        
        // When
        metricsCollector.recordSearchSuccess(engineName);
        metricsCollector.recordSearchSuccess(engineName);
        metricsCollector.recordSearchSuccess(engineName);
        
        // Then
        double count = meterRegistry.counter("search.requests.success", "engine", engineName).count();
        assertEquals(3.0, count, "成功计数应该为 3");
    }
    
    @Test
    @DisplayName("应该正确记录搜索失败")
    void shouldRecordSearchFailure() {
        // Given
        String engineName = "bing";
        String errorType = "timeout";
        
        // When
        metricsCollector.recordSearchFailure(engineName, errorType);
        metricsCollector.recordSearchFailure(engineName, errorType);
        
        // Then
        double count = meterRegistry.counter("search.requests.failure", 
            "engine", engineName, 
            "error_type", errorType).count();
        assertEquals(2.0, count, "失败计数应该为 2");
    }
    
    @Test
    @DisplayName("应该按错误类型分别记录失败")
    void shouldRecordFailuresByErrorType() {
        // Given
        String engineName = "google";
        
        // When
        metricsCollector.recordSearchFailure(engineName, "timeout");
        metricsCollector.recordSearchFailure(engineName, "timeout");
        metricsCollector.recordSearchFailure(engineName, "captcha");
        
        // Then
        double timeoutCount = meterRegistry.counter("search.requests.failure", 
            "engine", engineName, 
            "error_type", "timeout").count();
        double captchaCount = meterRegistry.counter("search.requests.failure", 
            "engine", engineName, 
            "error_type", "captcha").count();
        
        assertEquals(2.0, timeoutCount, "timeout 失败计数应该为 2");
        assertEquals(1.0, captchaCount, "captcha 失败计数应该为 1");
    }
    
    @Test
    @DisplayName("应该正确记录响应时长")
    void shouldRecordResponseTime() {
        // Given
        String engineName = "google";
        Duration duration1 = Duration.ofMillis(1000);
        Duration duration2 = Duration.ofMillis(2000);
        Duration duration3 = Duration.ofMillis(3000);
        
        // When
        metricsCollector.recordResponseTime(engineName, duration1);
        metricsCollector.recordResponseTime(engineName, duration2);
        metricsCollector.recordResponseTime(engineName, duration3);
        
        // Then
        double avgTime = metricsCollector.getAverageResponseTime(engineName);
        assertTrue(avgTime > 0, "平均响应时长应该大于 0");
        assertTrue(avgTime >= 1000 && avgTime <= 3000, "平均响应时长应该在 1000-3000ms 之间");
    }
    
    @Test
    @DisplayName("应该正确计算搜索成功率")
    void shouldCalculateSuccessRate() {
        // Given
        String engineName = "google";
        
        // When
        metricsCollector.recordSearchSuccess(engineName);
        metricsCollector.recordSearchSuccess(engineName);
        metricsCollector.recordSearchSuccess(engineName);
        metricsCollector.recordSearchFailure(engineName, "timeout");
        
        // Then
        double successRate = metricsCollector.getSuccessRate(engineName);
        assertEquals(0.75, successRate, 0.01, "成功率应该为 75%");
    }
    
    @Test
    @DisplayName("应该在没有数据时返回 NaN 成功率")
    void shouldReturnNaNSuccessRateWhenNoData() {
        // Given
        String engineName = "unknown";
        
        // When
        double successRate = metricsCollector.getSuccessRate(engineName);
        
        // Then
        assertTrue(Double.isNaN(successRate), "没有数据时应该返回 NaN");
    }
    
    @Test
    @DisplayName("应该正确增加活跃 WebDriver 实例数")
    void shouldIncrementActiveDriverCount() {
        // Given
        int initialCount = metricsCollector.getActiveDriverCount();
        
        // When
        metricsCollector.incrementActiveDriverCount();
        metricsCollector.incrementActiveDriverCount();
        
        // Then
        int finalCount = metricsCollector.getActiveDriverCount();
        assertEquals(initialCount + 2, finalCount, "活跃实例数应该增加 2");
    }
    
    @Test
    @DisplayName("应该正确减少活跃 WebDriver 实例数")
    void shouldDecrementActiveDriverCount() {
        // Given
        metricsCollector.setActiveDriverCount(5);
        
        // When
        metricsCollector.decrementActiveDriverCount();
        metricsCollector.decrementActiveDriverCount();
        
        // Then
        int finalCount = metricsCollector.getActiveDriverCount();
        assertEquals(3, finalCount, "活跃实例数应该减少到 3");
    }
    
    @Test
    @DisplayName("应该正确设置活跃 WebDriver 实例数")
    void shouldSetActiveDriverCount() {
        // When
        metricsCollector.setActiveDriverCount(10);
        
        // Then
        int count = metricsCollector.getActiveDriverCount();
        assertEquals(10, count, "活跃实例数应该设置为 10");
    }
    
    @Test
    @DisplayName("应该为不同引擎分别记录指标")
    void shouldRecordMetricsSeparatelyForDifferentEngines() {
        // Given
        String google = "google";
        String bing = "bing";
        
        // When
        metricsCollector.recordSearchSuccess(google);
        metricsCollector.recordSearchSuccess(google);
        metricsCollector.recordSearchSuccess(bing);
        
        // Then
        double googleCount = meterRegistry.counter("search.requests.success", "engine", google).count();
        double bingCount = meterRegistry.counter("search.requests.success", "engine", bing).count();
        
        assertEquals(2.0, googleCount, "Google 成功计数应该为 2");
        assertEquals(1.0, bingCount, "Bing 成功计数应该为 1");
    }
    
    @Test
    @DisplayName("应该正确获取 P95 响应时长")
    void shouldGetP95ResponseTime() {
        // Given
        String engineName = "google";
        
        // When - 记录多个响应时长
        for (int i = 1; i <= 100; i++) {
            metricsCollector.recordResponseTime(engineName, Duration.ofMillis(i * 10));
        }
        
        // Then
        double p95 = metricsCollector.getP95ResponseTime(engineName);
        assertTrue(p95 > 0, "P95 响应时长应该大于 0");
        assertTrue(p95 >= 900, "P95 响应时长应该接近 950ms");
    }
    
    @Test
    @DisplayName("应该正确获取 P99 响应时长")
    void shouldGetP99ResponseTime() {
        // Given
        String engineName = "google";
        
        // When - 记录多个响应时长
        for (int i = 1; i <= 100; i++) {
            metricsCollector.recordResponseTime(engineName, Duration.ofMillis(i * 10));
        }
        
        // Then
        double p99 = metricsCollector.getP99ResponseTime(engineName);
        assertTrue(p99 > 0, "P99 响应时长应该大于 0");
        assertTrue(p99 >= 980, "P99 响应时长应该接近 990ms");
    }
    
    @Test
    @DisplayName("应该在没有响应时长数据时返回 0")
    void shouldReturnZeroWhenNoResponseTimeData() {
        // Given
        String engineName = "unknown";
        
        // When
        double avgTime = metricsCollector.getAverageResponseTime(engineName);
        double p95 = metricsCollector.getP95ResponseTime(engineName);
        double p99 = metricsCollector.getP99ResponseTime(engineName);
        
        // Then
        assertEquals(0.0, avgTime, "平均响应时长应该为 0");
        assertEquals(0.0, p95, "P95 响应时长应该为 0");
        assertEquals(0.0, p99, "P99 响应时长应该为 0");
    }
    
    @Test
    @DisplayName("应该在只有失败没有成功时返回 0 成功率")
    void shouldReturnZeroSuccessRateWhenOnlyFailures() {
        // Given
        String engineName = "google";
        
        // When
        metricsCollector.recordSearchFailure(engineName, "timeout");
        metricsCollector.recordSearchFailure(engineName, "captcha");
        
        // Then
        double successRate = metricsCollector.getSuccessRate(engineName);
        assertEquals(0.0, successRate, "只有失败时成功率应该为 0");
    }
}
