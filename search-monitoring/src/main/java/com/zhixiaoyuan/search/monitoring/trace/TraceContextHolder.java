package com.zhixiaoyuan.search.monitoring.trace;

import org.slf4j.MDC;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 追踪上下文持有者（增强版）
 * 
 * 除了 Trace ID，还支持存储额外的追踪元数据，如：
 * - Span ID（子操作标识）
 * - Parent Span ID（父操作标识）
 * - 用户 ID
 * - 请求来源
 * - 自定义标签
 * 
 * 需求: 8.1 - Trace ID 透传机制
 * 
 * 使用示例:
 * <pre>
 * // 创建追踪上下文
 * TraceContextHolder.initialize("user-123", "web-api");
 * 
 * // 添加自定义标签
 * TraceContextHolder.addTag("engine", "google");
 * TraceContextHolder.addTag("keyword", "java");
 * 
 * // 获取上下文信息
 * TraceInfo info = TraceContextHolder.getTraceInfo();
 * 
 * // 清理上下文
 * TraceContextHolder.clear();
 * </pre>
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
public class TraceContextHolder {
    
    /**
     * ThreadLocal 存储完整的追踪信息
     */
    private static final ThreadLocal<TraceInfo> TRACE_INFO_HOLDER = new ThreadLocal<>();
    
    /**
     * 私有构造器，防止实例化
     */
    private TraceContextHolder() {
        throw new UnsupportedOperationException("工具类不能被实例化");
    }
    
    /**
     * 初始化追踪上下文（生成新的 Trace ID）
     * 
     * @param userId 用户 ID（可选）
     * @param source 请求来源（可选）
     * @return 生成的 Trace ID
     */
    public static String initialize(String userId, String source) {
        String traceId = TraceIdGenerator.generateUuidTraceId();
        TraceInfo traceInfo = new TraceInfo(traceId, userId, source);
        TRACE_INFO_HOLDER.set(traceInfo);
        
        // 同步到 TraceContext
        TraceContext.setTraceId(traceId);
        
        return traceId;
    }
    
    /**
     * 初始化追踪上下文（使用指定的 Trace ID）
     * 
     * 用于 Trace ID 透传场景
     * 
     * @param traceId 已有的 Trace ID
     * @param userId 用户 ID（可选）
     * @param source 请求来源（可选）
     */
    public static void initializeWithTraceId(String traceId, String userId, String source) {
        TraceInfo traceInfo = new TraceInfo(traceId, userId, source);
        TRACE_INFO_HOLDER.set(traceInfo);
        
        // 同步到 TraceContext
        TraceContext.setTraceId(traceId);
    }
    
    /**
     * 获取当前追踪信息
     * 
     * @return 追踪信息，如果不存在则返回 null
     */
    public static TraceInfo getTraceInfo() {
        return TRACE_INFO_HOLDER.get();
    }
    
    /**
     * 获取当前 Trace ID
     * 
     * @return Trace ID
     */
    public static String getTraceId() {
        TraceInfo info = TRACE_INFO_HOLDER.get();
        return info != null ? info.getTraceId() : TraceContext.getTraceId();
    }
    
    /**
     * 添加自定义标签
     * 
     * @param key 标签键
     * @param value 标签值
     */
    public static void addTag(String key, String value) {
        TraceInfo info = TRACE_INFO_HOLDER.get();
        if (info != null) {
            info.addTag(key, value);
            // 设置到 MDC（用于日志记录）
            MDC.put(key, value);
        }
    }
    
    /**
     * 获取标签值
     * 
     * @param key 标签键
     * @return 标签值（Optional）
     */
    public static Optional<String> getTag(String key) {
        TraceInfo info = TRACE_INFO_HOLDER.get();
        return info != null ? Optional.ofNullable(info.getTags().get(key)) : Optional.empty();
    }
    
    /**
     * 设置当前 Span ID
     * 
     * @param spanId Span ID
     */
    public static void setSpanId(String spanId) {
        TraceInfo info = TRACE_INFO_HOLDER.get();
        if (info != null) {
            info.setCurrentSpanId(spanId);
        }
    }
    
    /**
     * 获取当前 Span ID
     * 
     * @return Span ID（Optional）
     */
    public static Optional<String> getSpanId() {
        TraceInfo info = TRACE_INFO_HOLDER.get();
        return info != null ? Optional.ofNullable(info.getCurrentSpanId()) : Optional.empty();
    }
    
    /**
     * 清除追踪上下文
     */
    public static void clear() {
        TRACE_INFO_HOLDER.remove();
        TraceContext.clear();
    }
    
    /**
     * 追踪信息数据类
     */
    public static class TraceInfo {
        private final String traceId;
        private final String userId;
        private final String source;
        private final Instant startTime;
        private final Map<String, String> tags;
        private String currentSpanId;
        private String parentSpanId;
        
        public TraceInfo(String traceId, String userId, String source) {
            this.traceId = traceId;
            this.userId = userId;
            this.source = source;
            this.startTime = Instant.now();
            this.tags = new HashMap<>();
        }
        
        public String getTraceId() {
            return traceId;
        }
        
        public String getUserId() {
            return userId;
        }
        
        public String getSource() {
            return source;
        }
        
        public Instant getStartTime() {
            return startTime;
        }
        
        public Map<String, String> getTags() {
            return tags;
        }
        
        public void addTag(String key, String value) {
            tags.put(key, value);
        }
        
        public String getCurrentSpanId() {
            return currentSpanId;
        }
        
        public void setCurrentSpanId(String currentSpanId) {
            this.currentSpanId = currentSpanId;
        }
        
        public String getParentSpanId() {
            return parentSpanId;
        }
        
        public void setParentSpanId(String parentSpanId) {
            this.parentSpanId = parentSpanId;
        }
        
        @Override
        public String toString() {
            return "TraceInfo{" +
                    "traceId='" + traceId + '\'' +
                    ", userId='" + userId + '\'' +
                    ", source='" + source + '\'' +
                    ", startTime=" + startTime +
                    ", currentSpanId='" + currentSpanId + '\'' +
                    ", parentSpanId='" + parentSpanId + '\'' +
                    ", tags=" + tags +
                    '}';
        }
    }
}
