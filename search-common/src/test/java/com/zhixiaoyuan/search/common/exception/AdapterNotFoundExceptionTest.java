package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AdapterNotFoundException 单元测试
 * 
 * 测试适配器未找到异常的构造和字段访问
 * 
 * @author Search Automation Team
 */
@DisplayName("AdapterNotFoundException 单元测试")
class AdapterNotFoundExceptionTest {
    
    @Test
    @DisplayName("测试构造函数 - 不包含版本号")
    void testConstructorWithoutVersion() {
        // Given
        String engineName = "google";
        
        // When
        AdapterNotFoundException exception = new AdapterNotFoundException(engineName);
        
        // Then
        assertEquals(engineName, exception.getEngineName());
        assertNull(exception.getRequestedVersion());
        assertFalse(exception.hasRequestedVersion());
        assertEquals(AdapterNotFoundException.ERROR_CODE, exception.getErrorCode());
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
    
    @Test
    @DisplayName("测试构造函数 - 包含版本号")
    void testConstructorWithVersion() {
        // Given
        String engineName = "google";
        String version = "2.0";
        
        // When
        AdapterNotFoundException exception = new AdapterNotFoundException(
            engineName, version
        );
        
        // Then
        assertEquals(engineName, exception.getEngineName());
        assertEquals(version, exception.getRequestedVersion());
        assertTrue(exception.hasRequestedVersion());
    }
    
    @Test
    @DisplayName("测试错误消息格式 - 不包含版本号")
    void testErrorMessageFormatWithoutVersion() {
        // Given
        String engineName = "google";
        
        // When
        AdapterNotFoundException exception = new AdapterNotFoundException(engineName);
        
        // Then
        String expectedMessage = String.format(
            "未找到搜索引擎适配器 [引擎=%s]", engineName
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试错误消息格式 - 包含版本号")
    void testErrorMessageFormatWithVersion() {
        // Given
        String engineName = "google";
        String version = "2.0";
        
        // When
        AdapterNotFoundException exception = new AdapterNotFoundException(
            engineName, version
        );
        
        // Then
        String expectedMessage = String.format(
            "未找到搜索引擎适配器 [引擎=%s, 版本=%s]", engineName, version
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试空版本号判断")
    void testEmptyVersion() {
        // Given
        String engineName = "google";
        String emptyVersion = "";
        
        // When
        AdapterNotFoundException exception = new AdapterNotFoundException(
            engineName, emptyVersion
        );
        
        // Then
        assertFalse(exception.hasRequestedVersion());
    }
    
    @Test
    @DisplayName("测试异常为致命错误 - 不可重试")
    void testIsFatalError() {
        // Given
        AdapterNotFoundException exception = new AdapterNotFoundException("google");
        
        // Then
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
}
