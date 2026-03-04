package com.zhixiaoyuan.search.api.dto;

import com.zhixiaoyuan.search.monitoring.health.EngineHealthStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EngineHealthStatusDTO 单元测试
 * 
 * 测试目标：
 * - 验证 from 静态方法正确转换 EngineHealthStatus
 * - 验证 DTO 字段映射正确
 * - 验证 null 处理
 * 
 * @author zhixiaoyuan
 */
class EngineHealthStatusDTOTest {
    
    @Test
    void testFromHealthyStatus() {
        // Given: 创建健康的引擎状态
        EngineHealthStatus status = new EngineHealthStatus("google");
        status.recordSuccess();
        
        // When: 转换为 DTO
        EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(status);
        
        // Then: 验证字段映射正确
        assertNotNull(dto);
        assertEquals("google", dto.engineName());
        assertTrue(dto.healthy());
        assertEquals(0, dto.consecutiveFailures());
        assertEquals(0, dto.alertCount());
        assertNotNull(dto.lastCheckTime());
        assertNotNull(dto.lastSuccessTime());
        assertNull(dto.lastFailureTime());
    }
    
    @Test
    void testFromUnhealthyStatus() {
        // Given: 创建失败的引擎状态
        EngineHealthStatus status = new EngineHealthStatus("bing");
        status.recordFailure();
        status.recordFailure();
        status.recordFailure();
        
        // When: 转换为 DTO
        EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(status);
        
        // Then: 验证字段映射正确
        assertNotNull(dto);
        assertEquals("bing", dto.engineName());
        assertFalse(dto.healthy());
        assertEquals(3, dto.consecutiveFailures());
        assertNotNull(dto.lastCheckTime());
        assertNull(dto.lastSuccessTime());
        assertNotNull(dto.lastFailureTime());
    }
    
    @Test
    void testFromNullStatus() {
        // When: 传入 null
        EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(null);
        
        // Then: 返回 null
        assertNull(dto);
    }
    
    @Test
    void testFromStatusWithAlerts() {
        // Given: 创建有告警的引擎状态
        EngineHealthStatus status = new EngineHealthStatus("baidu");
        status.recordFailure();
        status.recordFailure();
        status.recordFailure();
        status.incrementAlertCount();
        
        // When: 转换为 DTO
        EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(status);
        
        // Then: 验证告警计数正确
        assertNotNull(dto);
        assertEquals("baidu", dto.engineName());
        assertEquals(3, dto.consecutiveFailures());
        assertEquals(1, dto.alertCount());
    }
    
    @Test
    void testFromStatusAfterRecovery() {
        // Given: 创建先失败后恢复的引擎状态
        EngineHealthStatus status = new EngineHealthStatus("duckduckgo");
        status.recordFailure();
        status.recordFailure();
        status.recordSuccess(); // 恢复
        
        // When: 转换为 DTO
        EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(status);
        
        // Then: 验证状态已恢复
        assertNotNull(dto);
        assertEquals("duckduckgo", dto.engineName());
        assertTrue(dto.healthy());
        assertEquals(0, dto.consecutiveFailures());
        assertNotNull(dto.lastSuccessTime());
        assertNotNull(dto.lastFailureTime()); // 仍然保留最后失败时间
    }
}
