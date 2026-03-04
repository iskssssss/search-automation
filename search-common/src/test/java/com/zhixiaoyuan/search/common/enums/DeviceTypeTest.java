package com.zhixiaoyuan.search.common.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DeviceType 枚举单元测试
 * 
 * 测试设备类型枚举的值和转换
 * 验收标准 1.6: 系统 SHALL 支持设备模拟（Device Emulation）
 * 
 * @author Search Automation Team
 */
@DisplayName("DeviceType 枚举单元测试")
class DeviceTypeTest {
    
    @Test
    @DisplayName("测试所有枚举值存在")
    void testAllEnumValuesExist() {
        // Given & When
        DeviceType[] types = DeviceType.values();
        
        // Then
        assertEquals(3, types.length);
        assertNotNull(DeviceType.DESKTOP);
        assertNotNull(DeviceType.MOBILE);
        assertNotNull(DeviceType.TABLET);
    }
    
    @Test
    @DisplayName("测试桌面设备属性")
    void testDesktopProperties() {
        // Given
        DeviceType desktop = DeviceType.DESKTOP;
        
        // Then
        assertEquals("desktop", desktop.getIdentifier());
        assertEquals("桌面设备", desktop.getDisplayName());
        assertEquals(1920, desktop.getDefaultWidth());
        assertEquals(1080, desktop.getDefaultHeight());
        assertNotNull(desktop.getDefaultUserAgent());
        assertTrue(desktop.getDefaultUserAgent().contains("Windows"));
        assertTrue(desktop.isDesktop());
        assertFalse(desktop.isMobile());
        assertFalse(desktop.isTablet());
    }
    
    @Test
    @DisplayName("测试移动设备属性")
    void testMobileProperties() {
        // Given
        DeviceType mobile = DeviceType.MOBILE;
        
        // Then
        assertEquals("mobile", mobile.getIdentifier());
        assertEquals("移动设备", mobile.getDisplayName());
        assertEquals(375, mobile.getDefaultWidth());
        assertEquals(812, mobile.getDefaultHeight());
        assertNotNull(mobile.getDefaultUserAgent());
        assertTrue(mobile.getDefaultUserAgent().contains("Mobile"));
        assertFalse(mobile.isDesktop());
        assertTrue(mobile.isMobile());
        assertFalse(mobile.isTablet());
    }
    
    @Test
    @DisplayName("测试平板设备属性")
    void testTabletProperties() {
        // Given
        DeviceType tablet = DeviceType.TABLET;
        
        // Then
        assertEquals("tablet", tablet.getIdentifier());
        assertEquals("平板设备", tablet.getDisplayName());
        assertEquals(768, tablet.getDefaultWidth());
        assertEquals(1024, tablet.getDefaultHeight());
        assertNotNull(tablet.getDefaultUserAgent());
        assertTrue(tablet.getDefaultUserAgent().contains("iPad"));
        assertFalse(tablet.isDesktop());
        assertFalse(tablet.isMobile());
        assertTrue(tablet.isTablet());
    }
    
    @ParameterizedTest
    @CsvSource({
        "desktop, DESKTOP",
        "mobile, MOBILE",
        "tablet, TABLET",
        "DESKTOP, DESKTOP",
        "Mobile, MOBILE",
        "  tablet  , TABLET"
    })
    @DisplayName("测试根据标识符查找设备类型 - 成功场景")
    void testFromIdentifierSuccess(String identifier, DeviceType expected) {
        // When
        DeviceType result = DeviceType.fromIdentifier(identifier);
        
        // Then
        assertEquals(expected, result);
    }
    
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "phone", "laptop", "invalid"})
    @DisplayName("测试根据标识符查找设备类型 - 失败场景")
    void testFromIdentifierFailure(String identifier) {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            DeviceType.fromIdentifier(identifier);
        });
    }
    
    @Test
    @DisplayName("测试空标识符抛出异常")
    void testFromIdentifierWithNull() {
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> DeviceType.fromIdentifier(null)
        );
        assertEquals("设备标识符不能为空", exception.getMessage());
    }
    
    @Test
    @DisplayName("测试无效标识符的错误消息")
    void testFromIdentifierErrorMessage() {
        // Given
        String invalidIdentifier = "phone";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> DeviceType.fromIdentifier(invalidIdentifier)
        );
        assertTrue(exception.getMessage().contains("不支持的设备类型"));
        assertTrue(exception.getMessage().contains("phone"));
    }
    
    @Test
    @DisplayName("测试 User-Agent 字符串非空")
    void testUserAgentNotEmpty() {
        // Given & When & Then
        for (DeviceType type : DeviceType.values()) {
            assertNotNull(type.getDefaultUserAgent());
            assertFalse(type.getDefaultUserAgent().isEmpty());
        }
    }
    
    @Test
    @DisplayName("测试屏幕尺寸为正数")
    void testScreenDimensionsPositive() {
        // Given & When & Then
        for (DeviceType type : DeviceType.values()) {
            assertTrue(type.getDefaultWidth() > 0);
            assertTrue(type.getDefaultHeight() > 0);
        }
    }
    
    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        // Given & When & Then
        assertEquals("桌面设备", DeviceType.DESKTOP.toString());
        assertEquals("移动设备", DeviceType.MOBILE.toString());
        assertEquals("平板设备", DeviceType.TABLET.toString());
    }
}
