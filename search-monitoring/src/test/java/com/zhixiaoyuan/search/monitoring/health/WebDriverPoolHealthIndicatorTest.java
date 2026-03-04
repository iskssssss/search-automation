package com.zhixiaoyuan.search.monitoring.health;

import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * WebDriverPoolHealthIndicator 单元测试
 * 
 * 测试场景：
 * 1. 池正常状态（活跃数 < 90%）
 * 2. 池接近饱和（活跃数 >= 90%）
 * 3. 池完全饱和（活跃数 = 100%）
 * 4. 获取统计信息失败
 * 
 * 模块：search-monitoring
 * 需求：8.4
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WebDriver 池健康检查指标测试")
class WebDriverPoolHealthIndicatorTest {
    
    @Mock
    private WebDriverPool driverPool;
    
    private WebDriverPoolHealthIndicator healthIndicator;
    
    @BeforeEach
    void setUp() {
        healthIndicator = new WebDriverPoolHealthIndicator(driverPool);
    }
    
    @Test
    @DisplayName("池正常状态 - 应返回 UP")
    void testHealthy_WhenPoolNotSaturated() {
        // Given: 活跃数 5，最大数 10（50% 饱和度）
        Map<String, Object> stats = createStats(5, 3, 10);
        when(driverPool.getPoolStatistics()).thenReturn(stats);
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("active", 5);
        assertThat(health.getDetails()).containsEntry("idle", 3);
        assertThat(health.getDetails()).containsEntry("maxTotalPerKey", 10);
        assertThat(health.getDetails()).containsKey("saturation");
        assertThat(health.getDetails()).containsKey("averageUsageCount");
        assertThat(health.getDetails()).containsKey("averageAgeInSeconds");
    }
    
    @Test
    @DisplayName("池接近饱和 - 应返回 DOWN")
    void testUnhealthy_WhenPoolNearSaturation() {
        // Given: 活跃数 9，最大数 10（90% 饱和度）
        Map<String, Object> stats = createStats(9, 1, 10);
        when(driverPool.getPoolStatistics()).thenReturn(stats);
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("active", 9);
        assertThat(health.getDetails()).containsEntry("idle", 1);
        assertThat(health.getDetails()).containsEntry("maxTotalPerKey", 10);
        assertThat(health.getDetails()).containsEntry("reason", "WebDriver 池接近饱和");
        assertThat(health.getDetails()).containsKey("saturation");
    }
    
    @Test
    @DisplayName("池完全饱和 - 应返回 DOWN")
    void testUnhealthy_WhenPoolFullySaturated() {
        // Given: 活跃数 10，最大数 10（100% 饱和度）
        Map<String, Object> stats = createStats(10, 0, 10);
        when(driverPool.getPoolStatistics()).thenReturn(stats);
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("active", 10);
        assertThat(health.getDetails()).containsEntry("idle", 0);
        assertThat(health.getDetails()).containsEntry("maxTotalPerKey", 10);
        assertThat(health.getDetails()).containsEntry("reason", "WebDriver 池接近饱和");
    }
    
    @Test
    @DisplayName("池空闲 - 应返回 UP")
    void testHealthy_WhenPoolIdle() {
        // Given: 活跃数 0，最大数 10（0% 饱和度）
        Map<String, Object> stats = createStats(0, 10, 10);
        when(driverPool.getPoolStatistics()).thenReturn(stats);
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("active", 0);
        assertThat(health.getDetails()).containsEntry("idle", 10);
    }
    
    @Test
    @DisplayName("获取统计信息失败 - 应返回 DOWN")
    void testUnhealthy_WhenGetStatisticsFails() {
        // Given
        when(driverPool.getPoolStatistics()).thenThrow(new RuntimeException("连接失败"));
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("reason", "健康检查执行失败");
        assertThat(health.getDetails()).containsKey("error");
    }
    
    @Test
    @DisplayName("边界情况 - 89% 饱和度应返回 UP")
    void testHealthy_WhenSaturationJustBelowThreshold() {
        // Given: 活跃数 8，最大数 9（88.9% 饱和度）
        Map<String, Object> stats = createStats(8, 1, 9);
        when(driverPool.getPoolStatistics()).thenReturn(stats);
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
    }
    
    /**
     * 创建模拟的统计信息
     */
    private Map<String, Object> createStats(int active, int idle, int maxTotalPerKey) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeCount", active);
        stats.put("idleCount", idle);
        stats.put("configMaxTotalPerKey", maxTotalPerKey);
        stats.put("averageUsageCount", 10.5);
        stats.put("averageAgeInSeconds", 120.0);
        return stats;
    }
}
