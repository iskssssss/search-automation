package com.zhixiaoyuan.search.monitoring.trace;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TraceIdGenerator 单元测试
 * 
 * @author zhixiaoyuan
 */
class TraceIdGeneratorTest {
    
    @Test
    void testGenerateUuidTraceId_shouldReturnValidFormat() {
        // When: 生成 UUID 格式的 Trace ID
        String traceId = TraceIdGenerator.generateUuidTraceId();
        
        // Then: 应该符合格式 trace-{UUID}
        assertNotNull(traceId);
        assertTrue(traceId.startsWith("trace-"));
        assertTrue(traceId.contains("-")); // UUID 包含连字符
        assertEquals(42, traceId.length()); // "trace-" (6) + UUID (36)
    }
    
    @Test
    void testGenerateUuidTraceId_shouldGenerateUniqueIds() {
        // When: 生成多个 Trace ID
        String traceId1 = TraceIdGenerator.generateUuidTraceId();
        String traceId2 = TraceIdGenerator.generateUuidTraceId();
        String traceId3 = TraceIdGenerator.generateUuidTraceId();
        
        // Then: 所有 Trace ID 应该不同
        assertNotEquals(traceId1, traceId2);
        assertNotEquals(traceId2, traceId3);
        assertNotEquals(traceId1, traceId3);
    }
    
    @Test
    void testGenerateCompactTraceId_shouldReturnValidFormat() {
        // When: 生成紧凑格式的 Trace ID
        String traceId = TraceIdGenerator.generateCompactTraceId();
        
        // Then: 应该符合格式 trace-{UUID without hyphens}
        assertNotNull(traceId);
        assertTrue(traceId.startsWith("trace-"));
        
        // 移除前缀后不应该包含连字符
        String withoutPrefix = traceId.substring(6);
        assertFalse(withoutPrefix.contains("-"));
        assertEquals(32, withoutPrefix.length()); // UUID 去掉连字符后是 32 个字符
    }
    
    @Test
    void testGenerateTimestampedTraceId_shouldReturnValidFormat() {
        // When: 生成带时间戳的 Trace ID
        String traceId = TraceIdGenerator.generateTimestampedTraceId();
        
        // Then: 应该符合格式 trace-{timestamp}-{random}
        assertNotNull(traceId);
        assertTrue(traceId.startsWith("trace-"));
        
        String withoutPrefix = traceId.substring(6);
        assertTrue(withoutPrefix.contains("-")); // 时间戳和随机部分之间有连字符
        
        // 应该能提取出时间戳
        String[] parts = withoutPrefix.split("-");
        assertEquals(2, parts.length);
        
        // 第一部分应该是数字（时间戳）
        assertDoesNotThrow(() -> Long.parseLong(parts[0]));
        
        // 第二部分应该是 8 位十六进制字符串
        assertEquals(8, parts[1].length());
        assertTrue(parts[1].matches("[0-9a-f]+"));
    }
    
    @Test
    void testGenerateTimestampedTraceId_timestampShouldBeReasonable() {
        // When: 生成带时间戳的 Trace ID
        long beforeGeneration = System.currentTimeMillis();
        String traceId = TraceIdGenerator.generateTimestampedTraceId();
        long afterGeneration = System.currentTimeMillis();
        
        // Then: 提取的时间戳应该在合理范围内
        Long timestamp = TraceIdGenerator.extractTimestamp(traceId);
        assertNotNull(timestamp);
        assertTrue(timestamp >= beforeGeneration);
        assertTrue(timestamp <= afterGeneration);
    }
    
    @Test
    void testGenerateSpanId_shouldReturnValidFormat() {
        // When: 生成 Span ID
        String spanId = TraceIdGenerator.generateSpanId();
        
        // Then: 应该符合格式 span-{16 hex chars}
        assertNotNull(spanId);
        assertTrue(spanId.startsWith("span-"));
        
        String withoutPrefix = spanId.substring(5);
        assertEquals(16, withoutPrefix.length());
        assertTrue(withoutPrefix.matches("[0-9a-f]+"));
    }
    
    @Test
    void testGenerateSpanId_shouldGenerateUniqueIds() {
        // When: 生成多个 Span ID
        String spanId1 = TraceIdGenerator.generateSpanId();
        String spanId2 = TraceIdGenerator.generateSpanId();
        String spanId3 = TraceIdGenerator.generateSpanId();
        
        // Then: 所有 Span ID 应该不同
        assertNotEquals(spanId1, spanId2);
        assertNotEquals(spanId2, spanId3);
        assertNotEquals(spanId1, spanId3);
    }
    
    @Test
    void testExtractTimestamp_fromTimestampedTraceId_shouldReturnTimestamp() {
        // Given: 生成带时间戳的 Trace ID
        String traceId = TraceIdGenerator.generateTimestampedTraceId();
        
        // When: 提取时间戳
        Long timestamp = TraceIdGenerator.extractTimestamp(traceId);
        
        // Then: 应该成功提取时间戳
        assertNotNull(timestamp);
        assertTrue(timestamp > 0);
    }
    
    @Test
    void testExtractTimestamp_fromUuidTraceId_shouldReturnNull() {
        // Given: UUID 格式的 Trace ID（不包含时间戳）
        String traceId = TraceIdGenerator.generateUuidTraceId();
        
        // When: 尝试提取时间戳
        Long timestamp = TraceIdGenerator.extractTimestamp(traceId);
        
        // Then: 应该返回 null
        assertNull(timestamp);
    }
    
    @Test
    void testExtractTimestamp_fromInvalidTraceId_shouldReturnNull() {
        // When & Then: 无效的 Trace ID 应该返回 null
        assertNull(TraceIdGenerator.extractTimestamp(null));
        assertNull(TraceIdGenerator.extractTimestamp(""));
        assertNull(TraceIdGenerator.extractTimestamp("invalid-trace-id"));
        assertNull(TraceIdGenerator.extractTimestamp("trace-invalid"));
    }
    
    @Test
    void testIsValidTraceId_withValidTraceIds_shouldReturnTrue() {
        // Given: 各种有效的 Trace ID
        String uuidTraceId = TraceIdGenerator.generateUuidTraceId();
        String compactTraceId = TraceIdGenerator.generateCompactTraceId();
        String timestampedTraceId = TraceIdGenerator.generateTimestampedTraceId();
        String customTraceId = "trace-custom-12345";
        
        // When & Then: 所有有效的 Trace ID 都应该通过验证
        assertTrue(TraceIdGenerator.isValidTraceId(uuidTraceId));
        assertTrue(TraceIdGenerator.isValidTraceId(compactTraceId));
        assertTrue(TraceIdGenerator.isValidTraceId(timestampedTraceId));
        assertTrue(TraceIdGenerator.isValidTraceId(customTraceId));
    }
    
    @Test
    void testIsValidTraceId_withInvalidTraceIds_shouldReturnFalse() {
        // When & Then: 无效的 Trace ID 应该返回 false
        assertFalse(TraceIdGenerator.isValidTraceId(null));
        assertFalse(TraceIdGenerator.isValidTraceId(""));
        assertFalse(TraceIdGenerator.isValidTraceId("   "));
        assertFalse(TraceIdGenerator.isValidTraceId("invalid-trace-id"));
        assertFalse(TraceIdGenerator.isValidTraceId("span-12345")); // 不是 trace- 前缀
        assertFalse(TraceIdGenerator.isValidTraceId("trace-")); // 只有前缀，没有内容
    }
    
    @Test
    void testIsValidTraceId_withMinimalValidTraceId_shouldReturnTrue() {
        // Given: 最小有效的 Trace ID（前缀 + 至少一个字符）
        String minimalTraceId = "trace-1";
        
        // When & Then: 应该通过验证
        assertTrue(TraceIdGenerator.isValidTraceId(minimalTraceId));
    }
}
