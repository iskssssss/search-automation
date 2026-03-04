package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SearchTimeoutException 单元测试
 * 
 * 测试搜索超时异常的构造和字段访问
 * 验收标准 4.1: 页面加载超时时触发 TimeoutError 并捕获截图及 DOM 快照
 * 验收标准 4.6: 严格区分瞬态错误（可重试）与致命错误（不可重试）
 * 
 * @author Search Automation Team
 */
@DisplayName("SearchTimeoutException 单元测试")
class SearchTimeoutExceptionTest {
    
    @Test
    @DisplayName("测试构造函数 - 不包含截图和 DOM 快照")
    void testConstructorWithoutScreenshotAndDom() {
        // Given
        SearchTimeoutException.TimeoutType timeoutType = 
            SearchTimeoutException.TimeoutType.PAGE_LOAD;
        long timeoutSeconds = 30;
        
        // When
        SearchTimeoutException exception = new SearchTimeoutException(
            timeoutType, timeoutSeconds
        );
        
        // Then
        assertEquals(timeoutType, exception.getTimeoutType());
        assertEquals(timeoutSeconds, exception.getTimeoutSeconds());
        assertNull(exception.getScreenshot());
        assertNull(exception.getDomSnapshot());
        assertFalse(exception.hasScreenshot());
        assertFalse(exception.hasDomSnapshot());
        assertEquals(SearchTimeoutException.ERROR_CODE, exception.getErrorCode());
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
    
    @Test
    @DisplayName("测试构造函数 - 包含截图和 DOM 快照")
    void testConstructorWithScreenshotAndDom() {
        // Given
        SearchTimeoutException.TimeoutType timeoutType = 
            SearchTimeoutException.TimeoutType.ELEMENT_WAIT;
        long timeoutSeconds = 10;
        byte[] screenshot = new byte[]{1, 2, 3, 4, 5};
        String domSnapshot = "<html><body>Test</body></html>";
        
        // When
        SearchTimeoutException exception = new SearchTimeoutException(
            timeoutType, timeoutSeconds, screenshot, domSnapshot
        );
        
        // Then
        assertEquals(timeoutType, exception.getTimeoutType());
        assertEquals(timeoutSeconds, exception.getTimeoutSeconds());
        assertArrayEquals(screenshot, exception.getScreenshot());
        assertEquals(domSnapshot, exception.getDomSnapshot());
        assertTrue(exception.hasScreenshot());
        assertTrue(exception.hasDomSnapshot());
    }
    
    @Test
    @DisplayName("测试错误消息格式")
    void testErrorMessageFormat() {
        // Given
        SearchTimeoutException.TimeoutType timeoutType = 
            SearchTimeoutException.TimeoutType.SEARCH_EXECUTION;
        long timeoutSeconds = 60;
        
        // When
        SearchTimeoutException exception = new SearchTimeoutException(
            timeoutType, timeoutSeconds
        );
        
        // Then
        String expectedMessage = String.format(
            "搜索操作超时 [类型=%s, 超时时长=%d秒]", timeoutType, timeoutSeconds
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试所有超时类型")
    void testAllTimeoutTypes() {
        // Given & When & Then
        for (SearchTimeoutException.TimeoutType type : 
             SearchTimeoutException.TimeoutType.values()) {
            SearchTimeoutException exception = new SearchTimeoutException(type, 30);
            assertEquals(type, exception.getTimeoutType());
        }
    }
    
    @Test
    @DisplayName("测试空截图和空 DOM 快照判断")
    void testEmptyScreenshotAndDom() {
        // Given
        byte[] emptyScreenshot = new byte[0];
        String emptyDom = "";
        
        // When
        SearchTimeoutException exception = new SearchTimeoutException(
            SearchTimeoutException.TimeoutType.PAGE_LOAD, 
            30, 
            emptyScreenshot, 
            emptyDom
        );
        
        // Then
        assertFalse(exception.hasScreenshot());
        assertFalse(exception.hasDomSnapshot());
    }
    
    @Test
    @DisplayName("测试异常为瞬态错误 - 可重试")
    void testIsTransientError() {
        // Given
        SearchTimeoutException exception = new SearchTimeoutException(
            SearchTimeoutException.TimeoutType.PAGE_LOAD, 30
        );
        
        // Then
        assertTrue(exception.isTransient());
        assertFalse(exception.isFatal());
    }
}
