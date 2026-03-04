package com.zhixiaoyuan.search.adapter.registry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GrayscaleManager 单元测试
 * 
 * 测试场景：
 * 1. 灰度配置管理
 * 2. 版本选择逻辑
 * 3. 流量百分比调整
 * 4. 启用/禁用灰度
 * 
 * 模块：search-adapter
 * 需求：5.5
 */
@DisplayName("灰度发布管理器测试")
class GrayscaleManagerTest {
    
    private GrayscaleManager manager;
    
    @BeforeEach
    void setUp() {
        manager = new GrayscaleManager();
    }
    
    @Test
    @DisplayName("应该成功设置灰度配置")
    void shouldSetGrayscaleConfig() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, true);
        
        // When
        manager.setGrayscaleConfig(config);
        
        // Then
        assertTrue(manager.hasGrayscaleConfig("google"));
        GrayscaleConfig retrieved = manager.getGrayscaleConfig("google");
        assertNotNull(retrieved);
        assertEquals("google", retrieved.getEngineName());
        assertEquals("2.0", retrieved.getNewVersion());
        assertEquals("1.0", retrieved.getOldVersion());
        assertEquals(0.5, retrieved.getNewVersionTrafficPercentage());
        assertTrue(retrieved.isEnabled());
    }
    
    @Test
    @DisplayName("应该成功移除灰度配置")
    void shouldRemoveGrayscaleConfig() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, true);
        manager.setGrayscaleConfig(config);
        assertTrue(manager.hasGrayscaleConfig("google"));
        
        // When
        manager.removeGrayscaleConfig("google");
        
        // Then
        assertFalse(manager.hasGrayscaleConfig("google"));
        assertNull(manager.getGrayscaleConfig("google"));
    }
    
    @Test
    @DisplayName("无灰度配置时应该返回null")
    void shouldReturnNullWhenNoGrayscaleConfig() {
        // When
        String version = manager.selectVersion("google");
        
        // Then
        assertNull(version);
    }
    
    @Test
    @DisplayName("灰度未启用时应该返回null")
    void shouldReturnNullWhenGrayscaleDisabled() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, false);
        manager.setGrayscaleConfig(config);
        
        // When
        String version = manager.selectVersion("google");
        
        // Then
        assertNull(version);
    }
    
    @Test
    @DisplayName("流量百分比为0时应该总是返回旧版本")
    void shouldAlwaysReturnOldVersionWhenTrafficIsZero() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.0, true);
        manager.setGrayscaleConfig(config);
        
        // When & Then - 重复测试100次确保稳定性
        for (int i = 0; i < 100; i++) {
            String version = manager.selectVersion("google");
            assertEquals("1.0", version, "应该总是返回旧版本");
        }
    }
    
    @Test
    @DisplayName("流量百分比为1时应该总是返回新版本")
    void shouldAlwaysReturnNewVersionWhenTrafficIsOne() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 1.0, true);
        manager.setGrayscaleConfig(config);
        
        // When & Then - 重复测试100次确保稳定性
        for (int i = 0; i < 100; i++) {
            String version = manager.selectVersion("google");
            assertEquals("2.0", version, "应该总是返回新版本");
        }
    }
    
    @Test
    @DisplayName("流量百分比为0.5时应该大致均匀分布")
    void shouldDistributeEvenlyWhenTrafficIsHalf() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, true);
        manager.setGrayscaleConfig(config);
        
        // When - 执行1000次选择
        int newVersionCount = 0;
        int oldVersionCount = 0;
        int iterations = 1000;
        
        for (int i = 0; i < iterations; i++) {
            String version = manager.selectVersion("google");
            if ("2.0".equals(version)) {
                newVersionCount++;
            } else if ("1.0".equals(version)) {
                oldVersionCount++;
            }
        }
        
        // Then - 验证分布大致均匀（允许10%误差）
        double newVersionRatio = (double) newVersionCount / iterations;
        assertTrue(newVersionRatio >= 0.4 && newVersionRatio <= 0.6, 
            "新版本流量应该在40%-60%之间，实际: " + newVersionRatio);
    }
    
    @Test
    @DisplayName("应该成功启用灰度")
    void shouldEnableGrayscale() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, false);
        manager.setGrayscaleConfig(config);
        assertFalse(manager.getGrayscaleConfig("google").isEnabled());
        
        // When
        manager.enableGrayscale("google");
        
        // Then
        assertTrue(manager.getGrayscaleConfig("google").isEnabled());
    }
    
    @Test
    @DisplayName("应该成功禁用灰度")
    void shouldDisableGrayscale() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, true);
        manager.setGrayscaleConfig(config);
        assertTrue(manager.getGrayscaleConfig("google").isEnabled());
        
        // When
        manager.disableGrayscale("google");
        
        // Then
        assertFalse(manager.getGrayscaleConfig("google").isEnabled());
    }
    
    @Test
    @DisplayName("应该成功调整流量百分比")
    void shouldAdjustTrafficPercentage() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.5, true);
        manager.setGrayscaleConfig(config);
        assertEquals(0.5, manager.getGrayscaleConfig("google").getNewVersionTrafficPercentage());
        
        // When
        manager.adjustTrafficPercentage("google", 0.8);
        
        // Then
        assertEquals(0.8, manager.getGrayscaleConfig("google").getNewVersionTrafficPercentage());
    }
    
    @Test
    @DisplayName("调整流量百分比后应该影响版本选择")
    void shouldAffectVersionSelectionAfterAdjustingTraffic() {
        // Given
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 0.1, true);
        manager.setGrayscaleConfig(config);
        
        // When - 调整为90%新版本流量
        manager.adjustTrafficPercentage("google", 0.9);
        
        // Then - 执行100次选择，验证新版本占比接近90%
        int newVersionCount = 0;
        int iterations = 100;
        
        for (int i = 0; i < iterations; i++) {
            String version = manager.selectVersion("google");
            if ("2.0".equals(version)) {
                newVersionCount++;
            }
        }
        
        double newVersionRatio = (double) newVersionCount / iterations;
        assertTrue(newVersionRatio >= 0.8, 
            "新版本流量应该 >= 80%，实际: " + newVersionRatio);
    }
    
    @Test
    @DisplayName("流量百分比应该被限制在0-1之间")
    void shouldClampTrafficPercentageBetweenZeroAndOne() {
        // Given
        GrayscaleConfig config1 = new GrayscaleConfig("google", "2.0", "1.0", -0.5, true);
        GrayscaleConfig config2 = new GrayscaleConfig("bing", "2.0", "1.0", 1.5, true);
        
        // When
        manager.setGrayscaleConfig(config1);
        manager.setGrayscaleConfig(config2);
        
        // Then
        assertEquals(0.0, manager.getGrayscaleConfig("google").getNewVersionTrafficPercentage());
        assertEquals(1.0, manager.getGrayscaleConfig("bing").getNewVersionTrafficPercentage());
    }
}
