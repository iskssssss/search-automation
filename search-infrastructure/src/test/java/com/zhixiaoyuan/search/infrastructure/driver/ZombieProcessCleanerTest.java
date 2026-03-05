package com.zhixiaoyuan.search.infrastructure.driver;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ZombieProcessCleaner 单元测试
 * 
 * 测试范围：
 * - 生命周期方法（startCleaning, stopCleaning）
 * - 配置参数加载
 * - 运行状态管理
 * - 操作系统检测
 * 
 * 模块：search-infrastructure
 */
@DisplayName("ZombieProcessCleaner 单元测试")
class ZombieProcessCleanerTest {
    
    private ZombieProcessCleaner cleaner;
    
    @BeforeEach
    void setUp() throws Exception {
        cleaner = new ZombieProcessCleaner();
        
        // 设置默认配置
        setField(cleaner, "enabled", true);
        setField(cleaner, "cleaningIntervalMs", 300000L);
        setField(cleaner, "zombieThresholdSeconds", 3600L);
    }
    
    /**
     * 辅助方法：使用反射设置私有字段
     */
    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
    
    @Test
    @DisplayName("启动清理器 - 应该设置运行状态为 true")
    void testStartCleaning_ShouldSetRunningToTrue() throws Exception {
        // When
        cleaner.destroy();
        
        // Then
        assertTrue(cleaner.isRunning(), "清理器应该处于运行状态");
    }
    
    @Test
    @DisplayName("停止清理器 - 应该设置运行状态为 false")
    void testStopCleaning_ShouldSetRunningToFalse() throws Exception {
        // Given
        cleaner.destroy();
        assertTrue(cleaner.isRunning());
        
        // When
        cleaner.run(null);
        
        // Then
        assertFalse(cleaner.isRunning(), "清理器应该停止运行");
    }
    
    @Test
    @DisplayName("禁用清理器 - 启动时应该跳过")
    void testStartCleaning_WhenDisabled_ShouldSkip() throws Exception {
        // Given
        setField(cleaner, "enabled", false);
        
        // When
        cleaner.run(null);
        
        // Then
        assertFalse(cleaner.isRunning(), "禁用时清理器不应该运行");
    }
    
    @Test
    @DisplayName("停止未运行的清理器 - 应该正常处理")
    void testStopCleaning_WhenNotRunning_ShouldHandleGracefully() {
        // Given
        assertFalse(cleaner.isRunning());
        
        // When & Then - 不应该抛出异常
        assertDoesNotThrow(() -> cleaner.destroy());
    }
    
    @Test
    @DisplayName("清理任务 - 禁用时应该跳过执行")
    void testCleanZombieProcesses_WhenDisabled_ShouldSkip() throws Exception {
        // Given
        setField(cleaner, "enabled", false);
        
        // When & Then - 不应该抛出异常
        assertDoesNotThrow(() -> cleaner.cleanZombieProcesses());
    }
    
    @Test
    @DisplayName("清理任务 - 未运行时应该跳过执行")
    void testCleanZombieProcesses_WhenNotRunning_ShouldSkip() {
        // Given
        assertFalse(cleaner.isRunning());
        
        // When & Then - 不应该抛出异常
        assertDoesNotThrow(() -> cleaner.cleanZombieProcesses());
    }
    
    @Test
    @DisplayName("清理任务 - 运行时应该正常执行")
    void testCleanZombieProcesses_WhenRunning_ShouldExecute() throws Exception {
        // Given
        cleaner.destroy();
        assertTrue(cleaner.isRunning());
        
        // When & Then - 不应该抛出异常
        assertDoesNotThrow(() -> cleaner.cleanZombieProcesses());
    }
    
    @Test
    @DisplayName("获取启用状态 - 应该返回配置值")
    void testIsEnabled_ShouldReturnConfiguredValue() throws Exception {
        // Given
        setField(cleaner, "enabled", true);
        
        // Then
        assertTrue(cleaner.isEnabled());
        
        // Given
        setField(cleaner, "enabled", false);
        
        // Then
        assertFalse(cleaner.isEnabled());
    }
    
    @Test
    @DisplayName("生命周期 - 启动后停止应该正常工作")
    void testLifecycle_StartThenStop_ShouldWork() throws Exception {
        // When
        cleaner.destroy();
        
        // Then
        assertTrue(cleaner.isRunning());
        
        // When
        cleaner.run(null);
        
        // Then
        assertFalse(cleaner.isRunning());
    }
    
    @Test
    @DisplayName("多次启动 - 应该保持运行状态")
    void testMultipleStarts_ShouldMaintainRunningState() throws Exception {
        // When
        cleaner.destroy();
        cleaner.destroy();
        cleaner.destroy();
        
        // Then
        assertTrue(cleaner.isRunning());
    }
    
    @Test
    @DisplayName("多次停止 - 应该保持停止状态")
    void testMultipleStops_ShouldMaintainStoppedState() throws Exception {
        // Given
        cleaner.destroy();
        
        // When
        cleaner.run(null);
        cleaner.run(null);
        cleaner.run(null);
        
        // Then
        assertFalse(cleaner.isRunning());
    }
    
    // ==================== Unix/Linux 进程清理测试 ====================
    
    @Test
    @DisplayName("解析运行时间 - MM:SS 格式")
    void testParseElapsedTime_MinutesSeconds() throws Exception {
        // Given
        String elapsedTime = "05:30"; // 5分30秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(330, seconds, "5分30秒应该等于 330 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - HH:MM:SS 格式")
    void testParseElapsedTime_HoursMinutesSeconds() throws Exception {
        // Given
        String elapsedTime = "01:05:30"; // 1小时5分30秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(3930, seconds, "1小时5分30秒应该等于 3930 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - DD-HH:MM:SS 格式")
    void testParseElapsedTime_DaysHoursMinutesSeconds() throws Exception {
        // Given
        String elapsedTime = "02-03:05:30"; // 2天3小时5分30秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(183930, seconds, "2天3小时5分30秒应该等于 183930 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - 1小时整")
    void testParseElapsedTime_ExactlyOneHour() throws Exception {
        // Given
        String elapsedTime = "01:00:00"; // 1小时
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(3600, seconds, "1小时应该等于 3600 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - 超过1小时")
    void testParseElapsedTime_MoreThanOneHour() throws Exception {
        // Given
        String elapsedTime = "02:30:45"; // 2小时30分45秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(9045, seconds, "2小时30分45秒应该等于 9045 秒");
        assertTrue(seconds > 3600, "应该超过 1 小时（3600 秒）");
    }
    
    @Test
    @DisplayName("解析运行时间 - 多天格式")
    void testParseElapsedTime_MultipleDays() throws Exception {
        // Given
        String elapsedTime = "10-12:30:45"; // 10天12小时30分45秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        long expected = 10 * 86400 + 12 * 3600 + 30 * 60 + 45;
        assertEquals(expected, seconds, "10天12小时30分45秒应该等于 " + expected + " 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - 零值")
    void testParseElapsedTime_ZeroValues() throws Exception {
        // Given
        String elapsedTime = "00:00:00"; // 0秒
        
        // When
        long seconds = invokeParseElapsedTime(elapsedTime);
        
        // Then
        assertEquals(0, seconds, "00:00:00 应该等于 0 秒");
    }
    
    @Test
    @DisplayName("解析运行时间 - 不支持的格式应该抛出异常")
    void testParseElapsedTime_InvalidFormat_ShouldThrowException() {
        // Given
        String invalidFormat = "invalid";
        
        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            invokeParseElapsedTime(invalidFormat);
        });
        
        // 反射调用可能会包装异常，检查原因链
        Throwable cause = exception.getCause();
        if (cause != null) {
            assertNotNull(cause.getMessage(), "异常消息不应该为空");
            assertTrue(cause.getMessage().contains("不支持的运行时间格式"), 
                       "应该抛出不支持格式的异常，实际消息: " + cause.getMessage());
        } else {
            assertNotNull(exception.getMessage(), "异常消息不应该为空");
            assertTrue(exception.getMessage().contains("不支持的运行时间格式"), 
                       "应该抛出不支持格式的异常，实际消息: " + exception.getMessage());
        }
    }
    
    @Test
    @DisplayName("解析运行时间 - 边界值测试")
    void testParseElapsedTime_BoundaryValues() throws Exception {
        // 测试 59 分 59 秒
        assertEquals(3599, invokeParseElapsedTime("59:59"));
        
        // 测试 23 小时 59 分 59 秒
        assertEquals(86399, invokeParseElapsedTime("23:59:59"));
        
        // 测试 1 天 0 小时 0 分 0 秒
        assertEquals(86400, invokeParseElapsedTime("01-00:00:00"));
    }
    
    /**
     * 辅助方法：使用反射调用私有方法 parseElapsedTime
     */
    private long invokeParseElapsedTime(String elapsedTimeStr) throws Exception {
        Method method = ZombieProcessCleaner.class.getDeclaredMethod("parseElapsedTime", String.class);
        method.setAccessible(true);
        return (long) method.invoke(cleaner, elapsedTimeStr);
    }
}
