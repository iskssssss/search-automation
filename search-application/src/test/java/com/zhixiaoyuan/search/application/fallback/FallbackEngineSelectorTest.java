package com.zhixiaoyuan.search.application.fallback;

import com.zhixiaoyuan.search.monitoring.metrics.MetricsCollector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * FallbackEngineSelector 单元测试
 * 
 * 测试场景：
 * 1. 基本降级功能
 * 2. 多次降级（排除已失败的引擎）
 * 3. 降级计数和告警
 * 4. 配置管理
 * 
 * 模块：search-application
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("备用引擎选择器测试")
class FallbackEngineSelectorTest {
    
    @Mock
    private MetricsCollector metricsCollector;
    
    private FallbackConfig fallbackConfig;
    private FallbackEngineSelector selector;
    
    @BeforeEach
    void setUp() {
        // 初始化配置
        fallbackConfig = new FallbackConfig();
        fallbackConfig.setEnabled(true);
        fallbackConfig.setAlertThreshold(3);
        fallbackConfig.setEngines(Map.of(
            "google", List.of("bing", "duckduckgo"),
            "bing", List.of("google", "duckduckgo"),
            "baidu", List.of("google", "bing")
        ));
        
        // 初始化选择器
        selector = new FallbackEngineSelector(fallbackConfig, metricsCollector);
    }
    
    @Test
    @DisplayName("基本降级 - 应该返回第一个备用引擎")
    void selectFallbackEngine_shouldReturnFirstFallbackEngine() {
        // When: 选择 google 的备用引擎
        Optional<String> result = selector.selectFallbackEngine(
            "google", 
            DegradationReason.CIRCUIT_BREAKER_OPEN
        );
        
        // Then: 应该返回 bing（第一个备用引擎）
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo("bing");
        
        // 验证指标记录
        verify(metricsCollector).recordEngineDegradation(
            eq("google"), 
            eq("bing"), 
            eq("CIRCUIT_BREAKER_OPEN")
        );
    }
    
    @Test
    @DisplayName("多次降级 - 应该排除已失败的引擎")
    void selectFallbackEngine_shouldExcludeFailedEngines() {
        // Given: bing 已经失败
        List<String> excludedEngines = List.of("bing");
        
        // When: 选择 google 的备用引擎（排除 bing）
        Optional<String> result = selector.selectFallbackEngine(
            "google", 
            excludedEngines,
            DegradationReason.CONSECUTIVE_FAILURES
        );
        
        // Then: 应该返回 duckduckgo（第二个备用引擎）
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo("duckduckgo");
        
        // 验证指标记录
        verify(metricsCollector).recordEngineDegradation(
            eq("google"), 
            eq("duckduckgo"), 
            eq("CONSECUTIVE_FAILURES")
        );
    }
    
    @Test
    @DisplayName("所有备用引擎都失败 - 应该返回空")
    void selectFallbackEngine_shouldReturnEmptyWhenAllFallbacksFailed() {
        // Given: 所有备用引擎都已失败
        List<String> excludedEngines = List.of("bing", "duckduckgo");
        
        // When: 选择 google 的备用引擎（排除所有备用引擎）
        Optional<String> result = selector.selectFallbackEngine(
            "google", 
            excludedEngines,
            DegradationReason.TIMEOUT
        );
        
        // Then: 应该返回空
        assertThat(result).isEmpty();
        
        // 验证不记录指标（因为没有可用的备用引擎）
        verify(metricsCollector, never()).recordEngineDegradation(anyString(), anyString(), anyString());
    }
    
    @Test
    @DisplayName("未配置备用引擎 - 应该返回空")
    void selectFallbackEngine_shouldReturnEmptyWhenNoFallbackConfigured() {
        // When: 选择未配置备用引擎的引擎
        Optional<String> result = selector.selectFallbackEngine(
            "unknown_engine", 
            DegradationReason.HEALTH_CHECK_FAILED
        );
        
        // Then: 应该返回空
        assertThat(result).isEmpty();
        
        // 验证不记录指标
        verify(metricsCollector, never()).recordEngineDegradation(anyString(), anyString(), anyString());
    }
    
    @Test
    @DisplayName("降级功能未启用 - 应该返回空")
    void selectFallbackEngine_shouldReturnEmptyWhenDisabled() {
        // Given: 禁用降级功能
        fallbackConfig.setEnabled(false);
        
        // When: 选择备用引擎
        Optional<String> result = selector.selectFallbackEngine(
            "google", 
            DegradationReason.MANUAL
        );
        
        // Then: 应该返回空
        assertThat(result).isEmpty();
        
        // 验证不记录指标
        verify(metricsCollector, never()).recordEngineDegradation(anyString(), anyString(), anyString());
    }
    
    @Test
    @DisplayName("降级计数 - 应该正确累计")
    void getDegradationCount_shouldAccumulateCorrectly() {
        // Given: 初始计数为 0
        assertThat(selector.getDegradationCount("google")).isEqualTo(0);
        
        // When: 执行 3 次降级
        selector.selectFallbackEngine("google", DegradationReason.TIMEOUT);
        selector.selectFallbackEngine("google", DegradationReason.TIMEOUT);
        selector.selectFallbackEngine("google", DegradationReason.TIMEOUT);
        
        // Then: 计数应该为 3
        assertThat(selector.getDegradationCount("google")).isEqualTo(3);
    }
    
    @Test
    @DisplayName("重置降级计数 - 应该清零")
    void resetDegradationCount_shouldClearCounter() {
        // Given: 执行降级并累计计数
        selector.selectFallbackEngine("google", DegradationReason.TIMEOUT);
        selector.selectFallbackEngine("google", DegradationReason.TIMEOUT);
        assertThat(selector.getDegradationCount("google")).isEqualTo(2);
        
        // When: 重置计数
        selector.resetDegradationCount("google");
        
        // Then: 计数应该为 0
        assertThat(selector.getDegradationCount("google")).isEqualTo(0);
    }
    
    @Test
    @DisplayName("获取所有备用引擎 - 应该返回完整列表")
    void getAllFallbackEngines_shouldReturnCompleteList() {
        // When: 获取 google 的所有备用引擎
        List<String> fallbackEngines = selector.getAllFallbackEngines("google");
        
        // Then: 应该返回 [bing, duckduckgo]
        assertThat(fallbackEngines).containsExactly("bing", "duckduckgo");
    }
    
    @Test
    @DisplayName("检查是否有备用引擎 - 配置了备用引擎应该返回 true")
    void hasFallbackEngines_shouldReturnTrueWhenConfigured() {
        // When & Then
        assertThat(selector.hasFallbackEngines("google")).isTrue();
        assertThat(selector.hasFallbackEngines("bing")).isTrue();
        assertThat(selector.hasFallbackEngines("baidu")).isTrue();
    }
    
    @Test
    @DisplayName("检查是否有备用引擎 - 未配置备用引擎应该返回 false")
    void hasFallbackEngines_shouldReturnFalseWhenNotConfigured() {
        // When & Then
        assertThat(selector.hasFallbackEngines("unknown_engine")).isFalse();
    }
    
    @Test
    @DisplayName("降级原因枚举 - 应该有正确的描述")
    void degradationReason_shouldHaveCorrectDescription() {
        assertThat(DegradationReason.CIRCUIT_BREAKER_OPEN.getDescription()).isEqualTo("断路器打开");
        assertThat(DegradationReason.CONSECUTIVE_FAILURES.getDescription()).isEqualTo("连续失败");
        assertThat(DegradationReason.TIMEOUT.getDescription()).isEqualTo("响应超时");
        assertThat(DegradationReason.CAPTCHA_DETECTED.getDescription()).isEqualTo("验证码检测");
        assertThat(DegradationReason.RATE_LIMITED.getDescription()).isEqualTo("速率限制");
        assertThat(DegradationReason.HEALTH_CHECK_FAILED.getDescription()).isEqualTo("健康检查失败");
        assertThat(DegradationReason.MANUAL.getDescription()).isEqualTo("手动降级");
        assertThat(DegradationReason.OTHER.getDescription()).isEqualTo("其他原因");
    }
}
