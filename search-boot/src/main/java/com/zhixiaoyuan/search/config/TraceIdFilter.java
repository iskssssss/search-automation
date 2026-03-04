package com.zhixiaoyuan.search.config;

import com.zhixiaoyuan.search.monitoring.metrics.MetricsCollector;
import com.zhixiaoyuan.search.monitoring.trace.TraceContext;
import com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

/**
 * Trace ID 过滤器（增强版）
 * 
 * 功能：
 * - 为每个 HTTP 请求生成或提取 Trace ID
 * - 将 Trace ID 设置到 MDC 中（用于日志记录）
 * - 将 Trace ID 添加到响应头中
 * - 记录请求日志
 * - 收集请求指标（使用 MetricsCollector）
 * - 记录请求耗时和状态码
 * 
 * 充分利用 search-monitoring 包的功能：
 * - TraceContext: Trace ID 管理
 * - TraceContextHolder: 增强的追踪上下文（支持标签、用户ID等）
 * - MetricsCollector: Prometheus 指标收集
 * 
 * @author zhixiaoyuan
 * @since 1.0.0
 */
@Component
@Order(1) // 确保最先执行
public class TraceIdFilter implements Filter {
    
    private static final Logger logger = LoggerFactory.getLogger(TraceIdFilter.class);
    
    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    private static final String USER_ID_HEADER = "X-User-Id";
    private static final String SOURCE_HEADER = "X-Source";
    
    private final MetricsCollector metricsCollector;
    
    public TraceIdFilter(MetricsCollector metricsCollector) {
        this.metricsCollector = metricsCollector;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        // 记录请求开始时间
        Instant startTime = Instant.now();
        
        // 1. 从请求头获取 Trace ID，如果没有则生成新的
        String traceId = httpRequest.getHeader(TRACE_ID_HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = TraceContext.generateTraceId();
        }
        
        // 2. 获取用户 ID 和请求来源（可选）
        String userId = httpRequest.getHeader(USER_ID_HEADER);
        String source = httpRequest.getHeader(SOURCE_HEADER);
        if (source == null || source.isBlank()) {
            source = "web-api";
        }
        
        try {
            // 3. 初始化增强的追踪上下文
            TraceContextHolder.initializeWithTraceId(traceId, userId, source);
            
            // 4. 添加请求信息到追踪上下文
            TraceContextHolder.addTag("method", httpRequest.getMethod());
            TraceContextHolder.addTag("uri", httpRequest.getRequestURI());
            TraceContextHolder.addTag("remoteAddr", httpRequest.getRemoteAddr());
            
            // 5. 设置到响应头（用于客户端追踪）
            httpResponse.setHeader(TRACE_ID_HEADER, traceId);
            
            // 6. 记录请求开始日志
            logger.info("HTTP 请求开始: method={}, uri={}, remoteAddr={}, traceId={}", 
                httpRequest.getMethod(), 
                httpRequest.getRequestURI(), 
                httpRequest.getRemoteAddr(),
                traceId);
            
            // 7. 继续处理请求
            chain.doFilter(request, response);
            
            // 8. 计算请求耗时
            Duration duration = Duration.between(startTime, Instant.now());
            
            // 9. 获取响应状态码
            int statusCode = httpResponse.getStatus();
            
            // 10. 添加响应信息到追踪上下文
            TraceContextHolder.addTag("statusCode", String.valueOf(statusCode));
            TraceContextHolder.addTag("durationMs", String.valueOf(duration.toMillis()));
            
            if (statusCode >= 500) {
                logger.error("HTTP 请求失败: method={}, uri={}, statusCode={}, duration={}ms, traceId={}", 
                    httpRequest.getMethod(), 
                    httpRequest.getRequestURI(), 
                    statusCode,
                    duration.toMillis(),
                    traceId);
            } else if (statusCode >= 400) {
                logger.warn("HTTP 请求错误: method={}, uri={}, statusCode={}, duration={}ms, traceId={}", 
                    httpRequest.getMethod(), 
                    httpRequest.getRequestURI(), 
                    statusCode,
                    duration.toMillis(),
                    traceId);
            } else {
                logger.info("HTTP 请求完成: method={}, uri={}, statusCode={}, duration={}ms, traceId={}", 
                    httpRequest.getMethod(), 
                    httpRequest.getRequestURI(), 
                    statusCode,
                    duration.toMillis(),
                    traceId);
            }
            
            // 12. 收集 Prometheus 指标
            String endpoint = normalizeEndpoint(httpRequest.getRequestURI());
            metricsCollector.recordResponseTime(endpoint, duration);
            
            if (statusCode >= 200 && statusCode < 300) {
                metricsCollector.recordSearchSuccess(endpoint);
            } else if (statusCode >= 400) {
                String errorType = statusCode >= 500 ? "server_error" : "client_error";
                metricsCollector.recordSearchFailure(endpoint, errorType);
            }
            
        } catch (Exception e) {
            // 13. 记录异常日志
            Duration duration = Duration.between(startTime, Instant.now());
            logger.error("HTTP 请求异常: method={}, uri={}, duration={}ms, traceId={}, error={}", 
                httpRequest.getMethod(), 
                httpRequest.getRequestURI(), 
                duration.toMillis(),
                traceId,
                e.getMessage());
            
            // 收集异常指标
            String endpoint = normalizeEndpoint(httpRequest.getRequestURI());
            metricsCollector.recordSearchFailure(endpoint, "exception");

            throw e;
        } finally {
            // 14. 清理 MDC 和追踪上下文（避免内存泄漏）
            TraceContext.clear();
            TraceContextHolder.clear();
        }
    }
    
    /**
     * 规范化端点路径（用于指标收集）
     * 
     * 将动态路径参数替换为占位符，避免指标爆炸
     * 例如：/api/search/123 -> /api/search/{id}
     * 
     * @param uri 原始 URI
     * @return 规范化后的端点路径
     */
    private String normalizeEndpoint(String uri) {
        if (uri == null || uri.isBlank()) {
            return "unknown";
        }
        
        // 移除查询参数
        int queryIndex = uri.indexOf('?');
        if (queryIndex > 0) {
            uri = uri.substring(0, queryIndex);
        }
        
        // 替换数字 ID 为占位符
        uri = uri.replaceAll("/\\d+", "/{id}");
        
        // 替换 UUID 为占位符
        uri = uri.replaceAll("/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "/{uuid}");
        
        return uri;
    }
}
