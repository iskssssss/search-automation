package com.zhixiaoyuan.search.infrastructure.proxy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ProxyMetadata 单元测试
 * 
 * 测试代理元数据的统计功能
 */
@DisplayName("代理元数据测试")
class ProxyMetadataTest {
    
    private ProxyMetadata metadata;
    
    @BeforeEach
    void setUp() {
        metadata = new ProxyMetadata("192.168.1.1:8080");
    }
    
    @Test
    @DisplayName("应该初始化为零计数")
    void shouldInitializeWithZeroCounts() {
        assertEquals(0, metadata.getSuccessCount());
        assertEquals(0, metadata.getFailureCount());
        assertEquals(0, metadata.getConsecutiveFailures());
        assertEquals(0.0, metadata.getSuccessRate());
        assertEquals(0.0, metadata.getFailureRate());
    }
    
    @Test
    @DisplayName("应该正确记录成功")
    void shouldRecordSuccess() {
        metadata.recordSuccess();
        metadata.recordSuccess();
        
        assertEquals(2, metadata.getSuccessCount());
        assertEquals(0, metadata.getFailureCount());
        assertEquals(1.0, metadata.getSuccessRate(), 0.01);
        assertNotNull(metadata.getLastSuccessAt());
    }
    
    @Test
    @DisplayName("应该正确记录失败")
    void shouldRecordFailure() {
        metadata.recordFailure();
        metadata.recordFailure();
        
        assertEquals(0, metadata.getSuccessCount());
        assertEquals(2, metadata.getFailureCount());
        assertEquals(2, metadata.getConsecutiveFailures());
        assertEquals(1.0, metadata.getFailureRate(), 0.01);
        assertNotNull(metadata.getLastFailureAt());
    }
    
    @Test
    @DisplayName("成功应该重置连续失败计数")
    void shouldResetConsecutiveFailuresOnSuccess() {
        metadata.recordFailure();
        metadata.recordFailure();
        metadata.recordFailure();
        
        assertEquals(3, metadata.getConsecutiveFailures());
        
        metadata.recordSuccess();
        
        assertEquals(0, metadata.getConsecutiveFailures());
    }
    
    @Test
    @DisplayName("应该正确计算成功率")
    void shouldCalculateSuccessRateCorrectly() {
        // 7 次成功，3 次失败
        for (int i = 0; i < 7; i++) {
            metadata.recordSuccess();
        }
        for (int i = 0; i < 3; i++) {
            metadata.recordFailure();
        }
        
        assertEquals(0.7, metadata.getSuccessRate(), 0.01);
        assertEquals(0.3, metadata.getFailureRate(), 0.01);
    }
    
    @Test
    @DisplayName("应该正确计算失败率")
    void shouldCalculateFailureRateCorrectly() {
        // 2 次成功，8 次失败
        metadata.recordSuccess();
        metadata.recordSuccess();
        for (int i = 0; i < 8; i++) {
            metadata.recordFailure();
        }
        
        assertEquals(0.2, metadata.getSuccessRate(), 0.01);
        assertEquals(0.8, metadata.getFailureRate(), 0.01);
    }
    
    @Test
    @DisplayName("应该更新最后使用时间")
    void shouldUpdateLastUsedTime() {
        assertNotNull(metadata.getLastUsedAt());
        
        metadata.recordSuccess();
        assertNotNull(metadata.getLastUsedAt());
        
        metadata.recordFailure();
        assertNotNull(metadata.getLastUsedAt());
    }
    
    @Test
    @DisplayName("toString 应该包含关键信息")
    void toStringShouldContainKeyInformation() {
        metadata.recordSuccess();
        metadata.recordFailure();
        
        String str = metadata.toString();
        
        assertTrue(str.contains("192.168.1.1:8080"));
        assertTrue(str.contains("success=1"));
        assertTrue(str.contains("failure=1"));
    }
}
