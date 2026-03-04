package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.api.dto.EngineHealthStatusDTO;
import com.zhixiaoyuan.search.monitoring.health.EngineHealthStatus;
import com.zhixiaoyuan.search.monitoring.health.LocatorHealthChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * EngineHealthController 单元测试
 * 
 * 测试目标：
 * - 验证 GET /api/health/engines 返回所有引擎状态
 * - 验证 GET /api/health/engines/{name} 返回单个引擎状态
 * - 验证 POST /api/health/check 触发健康检查
 * - 验证错误处理（引擎不存在、异常情况）
 * 
 * @author zhixiaoyuan
 */
@ExtendWith(MockitoExtension.class)
class EngineHealthControllerTest {
    
    @Mock
    private LocatorHealthChecker healthChecker;
    
    @InjectMocks
    private EngineHealthController controller;
    
    private EngineHealthStatus googleStatus;
    private EngineHealthStatus bingStatus;
    
    @BeforeEach
    void setUp() {
        // 创建测试数据
        googleStatus = new EngineHealthStatus("google");
        googleStatus.recordSuccess();
        
        bingStatus = new EngineHealthStatus("bing");
        bingStatus.recordFailure();
        bingStatus.recordFailure();
        bingStatus.recordFailure();
    }
    
    @Test
    void testGetAllEngineHealthStatus_Success() {
        // Given: Mock 返回所有引擎状态
        when(healthChecker.getAllHealthStatus()).thenReturn(Map.of(
            "google", googleStatus,
            "bing", bingStatus
        ));
        
        // When: 调用 API
        ResponseEntity<Map<String, Object>> response = controller.getAllEngineHealthStatus();
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(2, body.get("total"));
        assertEquals(1L, body.get("healthy_count"));
        assertEquals(1L, body.get("unhealthy_count"));
        
        @SuppressWarnings("unchecked")
        List<EngineHealthStatusDTO> engines = (List<EngineHealthStatusDTO>) body.get("engines");
        assertEquals(2, engines.size());
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).getAllHealthStatus();
    }
    
    @Test
    void testGetAllEngineHealthStatus_EmptyList() {
        // Given: Mock 返回空列表
        when(healthChecker.getAllHealthStatus()).thenReturn(Map.of());
        
        // When: 调用 API
        ResponseEntity<Map<String, Object>> response = controller.getAllEngineHealthStatus();
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(0, body.get("total"));
        assertEquals(0L, body.get("healthy_count"));
        assertEquals(0L, body.get("unhealthy_count"));
    }
    
    @Test
    void testGetEngineHealthStatus_Success() {
        // Given: Mock 返回指定引擎状态
        when(healthChecker.getHealthStatus("google")).thenReturn(googleStatus);
        
        // When: 调用 API
        ResponseEntity<?> response = controller.getEngineHealthStatus("google");
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        EngineHealthStatusDTO dto = (EngineHealthStatusDTO) response.getBody();
        assertNotNull(dto);
        assertEquals("google", dto.engineName());
        assertTrue(dto.healthy());
        assertEquals(0, dto.consecutiveFailures());
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).getHealthStatus("google");
    }
    
    @Test
    void testGetEngineHealthStatus_NotFound() {
        // Given: Mock 返回 null（引擎不存在）
        when(healthChecker.getHealthStatus("unknown")).thenReturn(null);
        
        // When: 调用 API
        ResponseEntity<?> response = controller.getEngineHealthStatus("unknown");
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertNotNull(body);
        assertEquals("引擎不存在", body.get("error"));
        assertEquals("unknown", body.get("engine_name"));
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).getHealthStatus("unknown");
    }
    
    @Test
    void testTriggerHealthCheck_AllEngines() {
        // Given: 不传入请求体（检查所有引擎）
        doNothing().when(healthChecker).triggerManualCheck();
        
        // When: 调用 API
        ResponseEntity<Map<String, Object>> response = controller.triggerHealthCheck(null);
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals("健康检查已触发", body.get("message"));
        assertEquals("all", body.get("scope"));
        assertNotNull(body.get("triggered_at"));
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).triggerManualCheck();
        verify(healthChecker, never()).resetHealthStatus(anyString());
    }
    
    @Test
    void testTriggerHealthCheck_SingleEngine() {
        // Given: 传入指定引擎名称
        when(healthChecker.getHealthStatus("google")).thenReturn(googleStatus);
        doNothing().when(healthChecker).resetHealthStatus("google");
        doNothing().when(healthChecker).triggerManualCheck();
        
        Map<String, String> requestBody = Map.of("engine_name", "google");
        
        // When: 调用 API
        ResponseEntity<Map<String, Object>> response = controller.triggerHealthCheck(requestBody);
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals("健康检查已触发", body.get("message"));
        assertEquals("single", body.get("scope"));
        assertEquals("google", body.get("engine_name"));
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).getHealthStatus("google");
        verify(healthChecker, times(1)).resetHealthStatus("google");
        verify(healthChecker, times(1)).triggerManualCheck();
    }
    
    @Test
    void testTriggerHealthCheck_SingleEngine_NotFound() {
        // Given: 指定的引擎不存在
        when(healthChecker.getHealthStatus("unknown")).thenReturn(null);
        
        Map<String, String> requestBody = Map.of("engine_name", "unknown");
        
        // When: 调用 API
        ResponseEntity<Map<String, Object>> response = controller.triggerHealthCheck(requestBody);
        
        // Then: 验证响应
        assertNotNull(response);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals("引擎不存在", body.get("error"));
        assertEquals("unknown", body.get("engine_name"));
        
        // 验证 Mock 调用
        verify(healthChecker, times(1)).getHealthStatus("unknown");
        verify(healthChecker, never()).resetHealthStatus(anyString());
        verify(healthChecker, never()).triggerManualCheck();
    }
}
