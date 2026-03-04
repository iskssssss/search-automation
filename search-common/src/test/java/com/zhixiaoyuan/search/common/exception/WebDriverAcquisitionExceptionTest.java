package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WebDriverAcquisitionException 单元测试
 * 
 * 测试 WebDriver 获取异常的构造和字段访问
 * 
 * @author Search Automation Team
 */
@DisplayName("WebDriverAcquisitionException 单元测试")
class WebDriverAcquisitionExceptionTest {
    
    @Test
    @DisplayName("测试构造函数 - 不包含对象池状态")
    void testConstructorWithoutPoolStatus() {
        // Given
        String browserType = "chrome";
        Throwable cause = new RuntimeException("连接失败");
        
        // When
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            browserType, cause
        );
        
        // Then
        assertEquals(browserType, exception.getBrowserType());
        assertEquals(cause, exception.getCause());
        assertNull(exception.getPoolStatus());
        assertFalse(exception.hasPoolStatus());
        assertEquals(WebDriverAcquisitionException.ERROR_CODE, exception.getErrorCode());
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
    
    @Test
    @DisplayName("测试构造函数 - 包含对象池状态")
    void testConstructorWithPoolStatus() {
        // Given
        String browserType = "chrome";
        String poolStatus = "active=5, idle=0, max=10";
        Throwable cause = new RuntimeException("连接失败");
        
        // When
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            browserType, poolStatus, cause
        );
        
        // Then
        assertEquals(browserType, exception.getBrowserType());
        assertEquals(poolStatus, exception.getPoolStatus());
        assertEquals(cause, exception.getCause());
        assertTrue(exception.hasPoolStatus());
    }
    
    @Test
    @DisplayName("测试错误消息格式 - 不包含对象池状态")
    void testErrorMessageFormatWithoutPoolStatus() {
        // Given
        String browserType = "chrome";
        Throwable cause = new RuntimeException("连接失败");
        
        // When
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            browserType, cause
        );
        
        // Then
        String expectedMessage = String.format(
            "获取 WebDriver 实例失败 [浏览器=%s, 对象池状态=%s]", 
            browserType, "未知"
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试错误消息格式 - 包含对象池状态")
    void testErrorMessageFormatWithPoolStatus() {
        // Given
        String browserType = "chrome";
        String poolStatus = "active=5, idle=0, max=10";
        Throwable cause = new RuntimeException("连接失败");
        
        // When
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            browserType, poolStatus, cause
        );
        
        // Then
        String expectedMessage = String.format(
            "获取 WebDriver 实例失败 [浏览器=%s, 对象池状态=%s]", 
            browserType, poolStatus
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试空对象池状态判断")
    void testEmptyPoolStatus() {
        // Given
        String browserType = "chrome";
        String emptyPoolStatus = "";
        Throwable cause = new RuntimeException("连接失败");
        
        // When
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            browserType, emptyPoolStatus, cause
        );
        
        // Then
        assertFalse(exception.hasPoolStatus());
    }
    
    @Test
    @DisplayName("测试异常为瞬态错误 - 可重试")
    void testIsTransientError() {
        // Given
        WebDriverAcquisitionException exception = new WebDriverAcquisitionException(
            "chrome", new RuntimeException("连接失败")
        );
        
        // Then
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
}
