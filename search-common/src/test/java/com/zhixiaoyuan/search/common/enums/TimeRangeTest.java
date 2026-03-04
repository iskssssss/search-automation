package com.zhixiaoyuan.search.common.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TimeRange 枚举单元测试
 * 
 * 测试时间范围枚举的值和转换
 * 验收标准 6.1: SHALL 支持时间范围（如 `past_24h`, `past_year`）
 * 
 * @author Search Automation Team
 */
@DisplayName("TimeRange 枚举单元测试")
class TimeRangeTest {
    
    @Test
    @DisplayName("测试所有枚举值存在")
    void testAllEnumValuesExist() {
        // Given & When
        TimeRange[] ranges = TimeRange.values();
        
        // Then
        assertEquals(6, ranges.length);
        assertNotNull(TimeRange.ANY);
        assertNotNull(TimeRange.PAST_HOUR);
        assertNotNull(TimeRange.PAST_24H);
        assertNotNull(TimeRange.PAST_WEEK);
        assertNotNull(TimeRange.PAST_MONTH);
        assertNotNull(TimeRange.PAST_YEAR);
    }
    
    @Test
    @DisplayName("测试任意时间属性")
    void testAnyProperties() {
        // Given
        TimeRange any = TimeRange.ANY;
        
        // Then
        assertEquals("any", any.getIdentifier());
        assertEquals("任意时间", any.getDisplayName());
        assertNull(any.getGoogleTbsValue());
        assertFalse(any.hasGoogleTbsValue());
        assertTrue(any.isAny());
        assertFalse(any.hasTimeRestriction());
    }
    
    @Test
    @DisplayName("测试过去 1 小时属性")
    void testPastHourProperties() {
        // Given
        TimeRange pastHour = TimeRange.PAST_HOUR;
        
        // Then
        assertEquals("past_hour", pastHour.getIdentifier());
        assertEquals("过去 1 小时", pastHour.getDisplayName());
        assertEquals("qdr:h", pastHour.getGoogleTbsValue());
        assertTrue(pastHour.hasGoogleTbsValue());
        assertFalse(pastHour.isAny());
        assertTrue(pastHour.hasTimeRestriction());
    }
    
    @Test
    @DisplayName("测试过去 24 小时属性")
    void testPast24HProperties() {
        // Given
        TimeRange past24h = TimeRange.PAST_24H;
        
        // Then
        assertEquals("past_24h", past24h.getIdentifier());
        assertEquals("过去 24 小时", past24h.getDisplayName());
        assertEquals("qdr:d", past24h.getGoogleTbsValue());
        assertTrue(past24h.hasGoogleTbsValue());
    }
    
    @Test
    @DisplayName("测试过去 1 周属性")
    void testPastWeekProperties() {
        // Given
        TimeRange pastWeek = TimeRange.PAST_WEEK;
        
        // Then
        assertEquals("past_week", pastWeek.getIdentifier());
        assertEquals("过去 1 周", pastWeek.getDisplayName());
        assertEquals("qdr:w", pastWeek.getGoogleTbsValue());
        assertTrue(pastWeek.hasGoogleTbsValue());
    }
    
    @Test
    @DisplayName("测试过去 1 个月属性")
    void testPastMonthProperties() {
        // Given
        TimeRange pastMonth = TimeRange.PAST_MONTH;
        
        // Then
        assertEquals("past_month", pastMonth.getIdentifier());
        assertEquals("过去 1 个月", pastMonth.getDisplayName());
        assertEquals("qdr:m", pastMonth.getGoogleTbsValue());
        assertTrue(pastMonth.hasGoogleTbsValue());
    }
    
    @Test
    @DisplayName("测试过去 1 年属性")
    void testPastYearProperties() {
        // Given
        TimeRange pastYear = TimeRange.PAST_YEAR;
        
        // Then
        assertEquals("past_year", pastYear.getIdentifier());
        assertEquals("过去 1 年", pastYear.getDisplayName());
        assertEquals("qdr:y", pastYear.getGoogleTbsValue());
        assertTrue(pastYear.hasGoogleTbsValue());
    }
    
    @ParameterizedTest
    @CsvSource({
        "any, ANY",
        "past_hour, PAST_HOUR",
        "past_24h, PAST_24H",
        "past_week, PAST_WEEK",
        "past_month, PAST_MONTH",
        "past_year, PAST_YEAR",
        "ANY, ANY",
        "Past_Hour, PAST_HOUR",
        "  past_24h  , PAST_24H"
    })
    @DisplayName("测试根据标识符查找时间范围 - 成功场景")
    void testFromIdentifierSuccess(String identifier, TimeRange expected) {
        // When
        TimeRange result = TimeRange.fromIdentifier(identifier);
        
        // Then
        assertEquals(expected, result);
    }
    
    @ParameterizedTest
    @ValueSource(strings = {"past_day", "last_week", "invalid"})
    @DisplayName("测试根据标识符查找时间范围 - 失败场景")
    void testFromIdentifierFailure(String identifier) {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            TimeRange.fromIdentifier(identifier);
        });
    }
    
    @Test
    @DisplayName("测试空标识符返回默认值 ANY")
    void testFromIdentifierWithNull() {
        // When
        TimeRange result1 = TimeRange.fromIdentifier(null);
        TimeRange result2 = TimeRange.fromIdentifier("");
        
        // Then
        assertEquals(TimeRange.ANY, result1);
        assertEquals(TimeRange.ANY, result2);
    }
    
    @Test
    @DisplayName("测试空白字符标识符抛出异常")
    void testFromIdentifierWithWhitespace() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            TimeRange.fromIdentifier("   ");
        });
    }
    
    @Test
    @DisplayName("测试无效标识符的错误消息")
    void testFromIdentifierErrorMessage() {
        // Given
        String invalidIdentifier = "last_week";
        
        // When & Then
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> TimeRange.fromIdentifier(invalidIdentifier)
        );
        assertTrue(exception.getMessage().contains("不支持的时间范围"));
        assertTrue(exception.getMessage().contains("last_week"));
    }
    
    @Test
    @DisplayName("测试所有非 ANY 时间范围都有 Google TBS 值")
    void testAllNonAnyHaveGoogleTbsValue() {
        // Given & When & Then
        for (TimeRange range : TimeRange.values()) {
            if (range != TimeRange.ANY) {
                assertTrue(range.hasGoogleTbsValue(), 
                    range.name() + " 应该有 Google TBS 值");
                assertNotNull(range.getGoogleTbsValue());
            }
        }
    }
    
    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        // Given & When & Then
        assertEquals("任意时间", TimeRange.ANY.toString());
        assertEquals("过去 1 小时", TimeRange.PAST_HOUR.toString());
        assertEquals("过去 24 小时", TimeRange.PAST_24H.toString());
        assertEquals("过去 1 周", TimeRange.PAST_WEEK.toString());
        assertEquals("过去 1 个月", TimeRange.PAST_MONTH.toString());
        assertEquals("过去 1 年", TimeRange.PAST_YEAR.toString());
    }
    
    @Test
    @DisplayName("测试时间限制判断")
    void testTimeRestriction() {
        // Given & When & Then
        assertFalse(TimeRange.ANY.hasTimeRestriction());
        assertTrue(TimeRange.PAST_HOUR.hasTimeRestriction());
        assertTrue(TimeRange.PAST_24H.hasTimeRestriction());
        assertTrue(TimeRange.PAST_WEEK.hasTimeRestriction());
        assertTrue(TimeRange.PAST_MONTH.hasTimeRestriction());
        assertTrue(TimeRange.PAST_YEAR.hasTimeRestriction());
    }
}
