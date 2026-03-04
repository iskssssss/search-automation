package com.zhixiaoyuan.search.common.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BrowserType 枚举单元测试
 * 
 * 测试浏览器类型枚举的值和转换
 * 验收标准 3.3: SHALL 支持主流浏览器：Chrome, Firefox, Edge
 * 
 * @author Search Automation Team
 */
@DisplayName("BrowserType 枚举单元测试")
class BrowserTypeTest {
    
    @Test
    @DisplayName("测试所有枚举值存在")
    void testAllEnumValuesExist() {
        // Given & When
        BrowserType[] types = BrowserType.values();
        
        // Then
        assertEquals(3, types.length);
        assertNotNull(BrowserType.CHROME);
        assertNotNull(BrowserType.FIREFOX);
        assertNotNull(BrowserType.EDGE);
    }
    
    @Test
    @DisplayName("测试 Chrome 浏览器属性")
    void testChromeProperties() {
        // Given
        BrowserType chrome = BrowserType.CHROME;
        
        // Then
        assertEquals("chrome", chrome.getIdentifier());
        assertEquals("Google Chrome", chrome.getDisplayName());
        assertTrue(chrome.isChrome());
        assertFalse(chrome.isFirefox());
        assertFalse(chrome.isEdge());
    }
    
    @Test
    @DisplayName("测试 Firefox 浏览器属性")
    void testFirefoxProperties() {
        // Given
        BrowserType firefox = BrowserType.FIREFOX;
        
        // Then
        assertEquals("firefox", firefox.getIdentifier());
        assertEquals("Mozilla Firefox", firefox.getDisplayName());
        assertFalse(firefox.isChrome());
        assertTrue(firefox.isFirefox());
        assertFalse(firefox.isEdge());
    }
    
    @Test
    @DisplayName("测试 Edge 浏览器属性")
    void testEdgeProperties() {
        // Given
        BrowserType edge = BrowserType.EDGE;
        
        // Then
        assertEquals("edge", edge.getIdentifier());
        assertEquals("Microsoft Edge", edge.getDisplayName());
        assertFalse(edge.isChrome());
        assertFalse(edge.isFirefox());
        assertTrue(edge.isEdge());
    }
    
    @ParameterizedTest
    @CsvSource({
        "chrome, CHROME",
        "firefox, FIREFOX",
        "edge, EDGE",
        "CHROME, CHROME",
        "Chrome, CHROME",
        "  firefox  , FIREFOX"
    })
    @DisplayName("测试根据标识符查找浏览器类型 - 成功场景")
    void testFromIdentifierSuccess(String identifier, BrowserType expected) {
        // When
        BrowserType result = BrowserType.fromIdentifier(identifier);
        
        // Then
        assertEquals(expected, result);
    }
    
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "safari", "opera", "invalid"})
    @DisplayName("测试根据标识符查找浏览器类型 - 失败场景")
    void testFromIdentifierFailure(String identifier) {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            BrowserType.fromIdentifier(identifier);
        });
    }
    
    @Test
    @DisplayName("测试空标识符抛出异常")
    void testFromIdentifierWithNull() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> BrowserType.fromIdentifier(null)
        );
        assertEquals("浏览器标识符不能为空", exception.getMessage());
    }
    
    @Test
    @DisplayName("测试无效标识符的错误消息")
    void testFromIdentifierErrorMessage() {
        // Given
        String invalidIdentifier = "safari";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> BrowserType.fromIdentifier(invalidIdentifier)
        );
        assertTrue(exception.getMessage().contains("不支持的浏览器类型"));
        assertTrue(exception.getMessage().contains("safari"));
    }
    
    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        // Given & When & Then
        assertEquals("Google Chrome", BrowserType.CHROME.toString());
        assertEquals("Mozilla Firefox", BrowserType.FIREFOX.toString());
        assertEquals("Microsoft Edge", BrowserType.EDGE.toString());
    }
    
    @Test
    @DisplayName("测试枚举值的唯一性")
    void testEnumUniqueness() {
        // Given
        BrowserType[] types = BrowserType.values();
        
        // Then
        assertEquals(3, types.length);
        assertNotEquals(types[0], types[1]);
        assertNotEquals(types[1], types[2]);
        assertNotEquals(types[0], types[2]);
    }
}
