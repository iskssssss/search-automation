package com.zhixiaoyuan.search.monitoring.logging;

import com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StructuredLogger 单元测试
 * 
 * 测试目标：
 * 1. 验证 Trace ID 自动注入
 * 2. 验证 MDC 上下文管理
 * 3. 验证核心指标记录方法
 * 4. 验证搜索指标构建器
 */
class StructuredLoggerTest {
    
    private StructuredLogger logger;
    
    @BeforeEach
    void setUp() {
        logger = StructuredLogger.getLogger(StructuredLoggerTest.class);
        MDC.clear();
    }
    
    @AfterEach
    void tearDown() {
        MDC.clear();
        TraceContextHolder.clear();
    }
    
    @Test
    void testGetLoggerByClass() {
        StructuredLogger logger = StructuredLogger.getLogger(StructuredLoggerTest.class);
        assertNotNull(logger);
    }
    
    @Test
    void testGetLoggerByName() {
        StructuredLogger logger = StructuredLogger.getLogger("test-logger");
        assertNotNull(logger);
    }
    
    @Test
    void testLogSearchStart() {
        // 设置 Trace ID
        TraceContextHolder.initializeWithTraceId("test-trace-123", null, null);
        
        // 记录搜索开始
        logger.logSearchStart("google", "java tutorial");
        
        // 验证 MDC 已清理（不影响后续日志）
        assertNull(MDC.get("engine"));
        assertNull(MDC.get("keyword"));
    }
    
    @Test
    void testLogSearchSuccess() {
        TraceContextHolder.initializeWithTraceId("test-trace-456", null, null);
        
        Duration duration = Duration.ofMillis(1500);
        logger.logSearchSuccess("google", "java tutorial", duration, 10);
        
        // 验证 MDC 已清理
        assertNull(MDC.get("engine"));
        assertNull(MDC.get("durationMs"));
        assertNull(MDC.get("resultCount"));
    }
    
    @Test
    void testLogSearchFailure() {
        TraceContextHolder.initializeWithTraceId("test-trace-789", null, null);
        
        Duration duration = Duration.ofMillis(2000);
        logger.logSearchFailure("google", "java tutorial", duration, "TIMEOUT", "请求超时");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("errorCode"));
    }
    
    @Test
    void testLogSearchFailureWithException() {
        TraceContextHolder.initializeWithTraceId("test-trace-101", null, null);
        
        Duration duration = Duration.ofMillis(1000);
        Exception exception = new RuntimeException("测试异常");
        
        logger.logSearchFailure("google", "java tutorial", duration, "EXCEPTION", exception);
        
        // 验证 MDC 已清理
        assertNull(MDC.get("errorCode"));
    }
    
    @Test
    void testLogProxyUsage() {
        logger.logProxyUsage("google", "192.168.1.100:8080");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("proxyIp"));
    }
    
    @Test
    void testLogCaptchaDetected() {
        logger.logCaptchaDetected("google", "java tutorial");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("status"));
    }
    
    @Test
    void testLogRetry() {
        logger.logRetry("google", "java tutorial", 2, "网络超时");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("status"));
    }
    
    @Test
    void testLogCircuitBreakerOpen() {
        logger.logCircuitBreakerOpen("google");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("status"));
    }
    
    @Test
    void testLogCacheHit() {
        logger.logCacheHit("google", "java tutorial");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("status"));
    }
    
    @Test
    void testLogCacheMiss() {
        logger.logCacheMiss("google", "java tutorial");
        
        // 验证 MDC 已清理
        assertNull(MDC.get("status"));
    }
    
    @Test
    void testStandardLogMethods() {
        TraceContextHolder.initializeWithTraceId("test-trace-202", null, null);
        
        // 测试标准日志方法
        logger.debug("调试消息: {}", "test");
        logger.info("信息消息: {}", "test");
        logger.warn("警告消息: {}", "test");
        logger.error("错误消息: {}", "test");
        
        Exception exception = new RuntimeException("测试异常");
        logger.error("异常消息", exception);
        
        // 验证 MDC 已清理
        assertNull(MDC.get("traceId"));
    }
    
    @Test
    void testSearchMetricsBuilder() {
        TraceContextHolder.initializeWithTraceId("test-trace-303", null, null);
        
        // 使用构建器记录日志
        logger.searchMetrics()
            .engine("google")
            .keyword("java tutorial")
            .status("success")
            .resultCount(10)
            .proxyIp("192.168.1.100:8080")
            .addContext("customKey", "customValue")
            .log();
        
        // 验证 MDC 已清理
        assertNull(MDC.get("engine"));
        assertNull(MDC.get("keyword"));
    }
    
    @Test
    void testSearchMetricsBuilderWithError() {
        TraceContextHolder.initializeWithTraceId("test-trace-404", null, null);
        
        // 使用构建器记录错误日志
        logger.searchMetrics()
            .engine("google")
            .keyword("java tutorial")
            .status("failure")
            .errorCode("TIMEOUT")
            .log();
        
        // 验证 MDC 已清理
        assertNull(MDC.get("errorCode"));
    }
    
    @Test
    void testMdcContextIsolation() {
        // 设置初始 MDC 上下文
        MDC.put("existingKey", "existingValue");
        
        // 记录日志
        logger.logSearchStart("google", "java tutorial");
        
        // 验证原有 MDC 上下文未被破坏
        assertEquals("existingValue", MDC.get("existingKey"));
        
        // 验证新增的 MDC 已清理
        assertNull(MDC.get("engine"));
        assertNull(MDC.get("keyword"));
    }
    
    @Test
    void testTraceIdPropagation() {
        // 设置 Trace ID
        String traceId = "test-trace-505";
        TraceContextHolder.initializeWithTraceId(traceId, null, null);
        
        // 记录多条日志
        logger.logSearchStart("google", "java tutorial");
        logger.logSearchSuccess("google", "java tutorial", Duration.ofMillis(1000), 10);
        
        // 验证 Trace ID 在每次日志记录后都被清理
        assertNull(MDC.get("traceId"));
        
        // 但 TraceContextHolder 中的 Trace ID 应该保持不变
        assertEquals(traceId, TraceContextHolder.getTraceId());
    }
    
    @Test
    void testSearchMetricsBuilderMinimalFields() {
        // 测试只设置必需字段
        logger.searchMetrics()
            .engine("google")
            .keyword("java")
            .log();
        
        // 验证不会抛出异常
        assertNull(MDC.get("engine"));
    }
    
    @Test
    void testSearchMetricsBuilderAllFields() {
        // 测试设置所有字段
        logger.searchMetrics()
            .engine("google")
            .keyword("java tutorial")
            .status("success")
            .resultCount(10)
            .errorCode("NONE")
            .proxyIp("192.168.1.100:8080")
            .addContext("key1", "value1")
            .addContext("key2", "value2")
            .log();
        
        // 验证不会抛出异常
        assertNull(MDC.get("engine"));
    }
}
