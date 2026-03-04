package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SearchAutomationException 单元测试
 * 
 * 测试基础异常类的构造和字段访问
 * 
 * @author Search Automation Team
 */
@DisplayName("SearchAutomationException 单元测试")
class SearchAutomationExceptionTest {
    
    @Test
    @DisplayName("测试简单构造函数 - 仅消息")
    void testSimpleConstructor() {
        // Given
        String message = "测试异常消息";
        
        // When
        SearchAutomationException exception = new SearchAutomationException(message);
        
        // Then
        assertEquals(message, exception.getMessage());
        assertNull(exception.getErrorCode());
        assertFalse(exception.isTransient());
        assertTrue(exception.isFatal());
        assertNull(exception.getCause());
    }
    
    @Test
    @DisplayName("测试构造函数 - 消息和原因")
    void testConstructorWithCause() {
        // Given
        String message = "测试异常消息";
        Throwable cause = new RuntimeException("原始异常");
        
        // When
        SearchAutomationException exception = new SearchAutomationException(message, cause);
        
        // Then
        assertEquals(message, exception.getMessage());
        assertEquals(cause, exception.getCause());
        assertNull(exception.getErrorCode());
        assertFalse(exception.isTransient());
    }
    
    @Test
    @DisplayName("测试构造函数 - 消息、错误码和瞬态标志")
    void testConstructorWithErrorCodeAndTransient() {
        // Given
        String message = "测试异常消息";
        String errorCode = "TEST_ERROR";
        boolean isTransient = true;
        
        // When
        SearchAutomationException exception = new SearchAutomationException(
            message, errorCode, isTransient
        );
        
        // Then
        assertEquals(message, exception.getMessage());
        assertEquals(errorCode, exception.getErrorCode());
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
    
    @Test
    @DisplayName("测试完整构造函数 - 所有参数")
    void testFullConstructor() {
        // Given
        String message = "测试异常消息";
        Throwable cause = new RuntimeException("原始异常");
        String errorCode = "TEST_ERROR";
        boolean isTransient = false;
        
        // When
        SearchAutomationException exception = new SearchAutomationException(
            message, cause, errorCode, isTransient
        );
        
        // Then
        assertEquals(message, exception.getMessage());
        assertEquals(cause, exception.getCause());
        assertEquals(errorCode, exception.getErrorCode());
        assertFalse(exception.isTransient());
        assertTrue(exception.isFatal());
    }
    
    @Test
    @DisplayName("测试瞬态错误标志 - 可重试")
    void testTransientError() {
        // Given
        SearchAutomationException exception = new SearchAutomationException(
            "瞬态错误", "TRANSIENT_ERROR", true
        );
        
        // Then
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
    
    @Test
    @DisplayName("测试致命错误标志 - 不可重试")
    void testFatalError() {
        // Given
        SearchAutomationException exception = new SearchAutomationException(
            "致命错误", "FATAL_ERROR", false
        );
        
        // Then
        assertFalse(exception.isTransient());
        assertTrue(exception.isFatal());
    }
}
