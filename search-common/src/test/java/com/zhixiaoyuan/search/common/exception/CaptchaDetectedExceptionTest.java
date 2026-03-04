package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CaptchaDetectedException 单元测试
 * 
 * 测试验证码检测异常的构造和字段访问
 * 验收标准 4.4: 检测到验证码时抛出 CaptchaDetectedError
 * 验收标准 4.6: 严格区分瞬态错误（可重试）与致命错误（不可重试）
 * 
 * @author Search Automation Team
 */
@DisplayName("CaptchaDetectedException 单元测试")
class CaptchaDetectedExceptionTest {
    
    @Test
    @DisplayName("测试构造函数 - 不包含截图")
    void testConstructorWithoutScreenshot() {
        // Given
        String engineName = "google";
        String currentUrl = "https://www.google.com/search?q=test";
        
        // When
        CaptchaDetectedException exception = new CaptchaDetectedException(
            engineName, currentUrl
        );
        
        // Then
        assertEquals(engineName, exception.getEngineName());
        assertEquals(currentUrl, exception.getCurrentUrl());
        assertNull(exception.getScreenshot());
        assertFalse(exception.hasScreenshot());
        assertEquals(CaptchaDetectedException.ERROR_CODE, exception.getErrorCode());
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
    
    @Test
    @DisplayName("测试构造函数 - 包含截图")
    void testConstructorWithScreenshot() {
        // Given
        String engineName = "google";
        String currentUrl = "https://www.google.com/search?q=test";
        byte[] screenshot = new byte[]{1, 2, 3, 4, 5};
        
        // When
        CaptchaDetectedException exception = new CaptchaDetectedException(
            engineName, currentUrl, screenshot
        );
        
        // Then
        assertEquals(engineName, exception.getEngineName());
        assertEquals(currentUrl, exception.getCurrentUrl());
        assertArrayEquals(screenshot, exception.getScreenshot());
        assertTrue(exception.hasScreenshot());
    }
    
    @Test
    @DisplayName("测试错误消息格式")
    void testErrorMessageFormat() {
        // Given
        String engineName = "google";
        String currentUrl = "https://www.google.com/search?q=test";
        
        // When
        CaptchaDetectedException exception = new CaptchaDetectedException(
            engineName, currentUrl
        );
        
        // Then
        String expectedMessage = String.format(
            "检测到验证码页面 [引擎=%s, URL=%s]", engineName, currentUrl
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试空截图判断")
    void testEmptyScreenshot() {
        // Given
        String engineName = "google";
        String currentUrl = "https://www.google.com/search?q=test";
        byte[] emptyScreenshot = new byte[0];
        
        // When
        CaptchaDetectedException exception = new CaptchaDetectedException(
            engineName, currentUrl, emptyScreenshot
        );
        
        // Then
        assertFalse(exception.hasScreenshot());
    }
    
    @Test
    @DisplayName("测试异常为致命错误 - 不可重试")
    void testIsFatalError() {
        // Given
        CaptchaDetectedException exception = new CaptchaDetectedException(
            "google", "https://www.google.com"
        );
        
        // Then
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
}
