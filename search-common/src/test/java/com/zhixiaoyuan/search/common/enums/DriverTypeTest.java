package com.zhixiaoyuan.search.common.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DriverType 枚举单元测试
 * 
 * 测试驱动类型枚举的值和转换
 * 
 * @author Search Automation Team
 */
@DisplayName("DriverType 枚举单元测试")
class DriverTypeTest {
    
    @Test
    @DisplayName("测试所有枚举值存在")
    void testAllEnumValuesExist() {
        // Given & When
        DriverType[] types = DriverType.values();
        
        // Then
        assertEquals(2, types.length);
        assertNotNull(DriverType.SELENIUM);
        assertNotNull(DriverType.PLAYWRIGHT);
    }
    
    @Test
    @DisplayName("测试 Selenium 驱动属性")
    void testSeleniumProperties() {
        // Given
        DriverType selenium = DriverType.SELENIUM;
        
        // Then
        assertEquals("selenium", selenium.getIdentifier());
        assertEquals("Selenium WebDriver", selenium.getDisplayName());
        assertTrue(selenium.isSupported());
        assertTrue(selenium.isSelenium());
        assertFalse(selenium.isPlaywright());
    }
    
    @Test
    @DisplayName("测试 Playwright 驱动属性")
    void testPlaywrightProperties() {
        // Given
        DriverType playwright = DriverType.PLAYWRIGHT;
        
        // Then
        assertEquals("playwright", playwright.getIdentifier());
        assertEquals("Playwright", playwright.getDisplayName());
        assertFalse(playwright.isSupported());
        assertFalse(playwright.isSelenium());
        assertTrue(playwright.isPlaywright());
    }
    
    @ParameterizedTest
    @CsvSource({
        "selenium, SELENIUM",
        "playwright, PLAYWRIGHT",
        "SELENIUM, SELENIUM",
        "Playwright, PLAYWRIGHT",
        "  selenium  , SELENIUM"
    })
    @DisplayName("测试根据标识符查找驱动类型 - 成功场景")
    void testFromIdentifierSuccess(String identifier, DriverType expected) {
        // When
        DriverType result = DriverType.fromIdentifier(identifier);
        
        // Then
        assertEquals(expected, result);
    }
    
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "webdriver", "puppeteer", "invalid"})
    @DisplayName("测试根据标识符查找驱动类型 - 失败场景")
    void testFromIdentifierFailure(String identifier) {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            DriverType.fromIdentifier(identifier);
        });
    }
    
    @Test
    @DisplayName("测试空标识符抛出异常")
    void testFromIdentifierWithNull() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> DriverType.fromIdentifier(null)
        );
        assertEquals("驱动标识符不能为空", exception.getMessage());
    }
    
    @Test
    @DisplayName("测试无效标识符的错误消息")
    void testFromIdentifierErrorMessage() {
        // Given
        String invalidIdentifier = "puppeteer";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> DriverType.fromIdentifier(invalidIdentifier)
        );
        assertTrue(exception.getMessage().contains("不支持的驱动类型"));
        assertTrue(exception.getMessage().contains("puppeteer"));
    }
    
    @Test
    @DisplayName("测试 Selenium 驱动支持验证 - 成功")
    void testSeleniumValidateSupported() {
        // Given
        DriverType selenium = DriverType.SELENIUM;
        
        // When & Then
        assertDoesNotThrow(selenium::validateSupported);
    }
    
    @Test
    @DisplayName("测试 Playwright 驱动支持验证 - 失败")
    void testPlaywrightValidateSupported() {
        // Given
        DriverType playwright = DriverType.PLAYWRIGHT;
        
        // When & Then
        UnsupportedOperationException exception = assertThrows(
            UnsupportedOperationException.class,
            playwright::validateSupported
        );
        assertTrue(exception.getMessage().contains("当前不支持"));
        assertTrue(exception.getMessage().contains("Playwright"));
    }
    
    @Test
    @DisplayName("测试 toString 方法 - Selenium")
    void testToStringSelenium() {
        // Given
        DriverType selenium = DriverType.SELENIUM;
        
        // When
        String result = selenium.toString();
        
        // Then
        assertEquals("Selenium WebDriver", result);
        assertFalse(result.contains("未支持"));
    }
    
    @Test
    @DisplayName("测试 toString 方法 - Playwright")
    void testToStringPlaywright() {
        // Given
        DriverType playwright = DriverType.PLAYWRIGHT;
        
        // When
        String result = playwright.toString();
        
        // Then
        assertTrue(result.contains("Playwright"));
        assertTrue(result.contains("未支持"));
    }
    
    @Test
    @DisplayName("测试至少有一个驱动类型被支持")
    void testAtLeastOneSupportedDriver() {
        // Given
        DriverType[] types = DriverType.values();
        
        // When
        boolean hasSupported = false;
        for (DriverType type : types) {
            if (type.isSupported()) {
                hasSupported = true;
                break;
            }
        }
        
        // Then
        assertTrue(hasSupported, "至少应该有一个驱动类型被支持");
    }
}
