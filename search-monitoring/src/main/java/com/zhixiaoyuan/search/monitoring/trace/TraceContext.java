package com.zhixiaoyuan.search.monitoring.trace;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * 追踪上下文管理器
 * 
 * 使用 ThreadLocal 存储 Trace ID，确保在同一线程内的所有操作都能访问到相同的 Trace ID。
 * Trace ID 用于全链路追踪，帮助关联一次搜索请求的所有日志和操作。
 * 
 * 需求: 8.1 - 为每次 API 请求分配全局唯一的 Trace_ID，并在所有相关日志和上下文中透传
 * 
 * 使用示例:
 * <pre>
 * // 在请求开始时生成 Trace ID
 * String traceId = TraceContext.generateTraceId();
 * 
 * // 在业务逻辑中获取 Trace ID
 * String currentTraceId = TraceContext.getTraceId();
 * 
 * // 在请求结束时清理 Trace ID
 * TraceContext.clear();
 * </pre>
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
public class TraceContext {
    
    /**
     * ThreadLocal 存储 Trace ID
     * 每个线程拥有独立的 Trace ID 副本，避免线程间干扰
     */
    private static final ThreadLocal<String> TRACE_ID_HOLDER = new ThreadLocal<>();
    
    /**
     * Trace ID 的前缀，用于标识这是一个追踪 ID
     */
    private static final String TRACE_ID_PREFIX = "trace-";
    
    /**
     * 私有构造器，防止实例化
     * TraceContext 是一个工具类，所有方法都是静态的
     */
    private TraceContext() {
        throw new UnsupportedOperationException("工具类不能被实例化");
    }
    
    /**
     * 生成新的 Trace ID 并设置到当前线程上下文
     * 
     * Trace ID 格式: trace-{UUID}
     * 例如: trace-550e8400-e29b-41d4-a716-446655440000
     * 
     * @return 生成的 Trace ID
     */
    public static String generateTraceId() {
        String traceId = TRACE_ID_PREFIX + UUID.randomUUID();
        setTraceId(traceId);
        return traceId;
    }
    
    /**
     * 设置指定的 Trace ID 到当前线程上下文
     * 
     * 用于 Trace ID 透传场景，例如：
     * - 从 HTTP Header 中提取已有的 Trace ID
     * - 从消息队列消息中提取 Trace ID
     * - 跨服务调用时传递 Trace ID
     * 
     * @param traceId 要设置的 Trace ID
     * @throws IllegalArgumentException 如果 traceId 为 null 或空字符串
     */
    public static void setTraceId(String traceId) {
        if (traceId == null || traceId.trim().isEmpty()) {
            throw new IllegalArgumentException("Trace ID 不能为空");
        }
        TRACE_ID_HOLDER.set(traceId);
        // 设置到 MDC（用于日志记录）
        MDC.put("traceId", traceId);
    }
    
    /**
     * 获取当前线程的 Trace ID
     * 
     * 如果当前线程没有设置 Trace ID，则自动生成一个新的 Trace ID。
     * 这确保了即使忘记显式生成 Trace ID，系统也能正常工作。
     * 
     * @return 当前线程的 Trace ID
     */
    public static String getTraceId() {
        String traceId = TRACE_ID_HOLDER.get();
        if (traceId == null || traceId.isBlank()) {
            // 如果没有设置 Trace ID，自动生成一个
            traceId = generateTraceId();
        }
        return traceId;
    }
    
    /**
     * 获取当前线程的 Trace ID（如果存在）
     * 
     * 与 getTraceId() 不同，此方法不会自动生成 Trace ID。
     * 如果当前线程没有设置 Trace ID，则返回 null。
     * 
     * 用于检查是否已经设置了 Trace ID，而不触发自动生成。
     * 
     * @return 当前线程的 Trace ID，如果不存在则返回 null
     */
    public static String getTraceIdIfPresent() {
        return TRACE_ID_HOLDER.get();
    }
    
    /**
     * 清除当前线程的 Trace ID
     * 
     * 重要：必须在请求处理完成后调用此方法，避免内存泄漏。
     * 
     * 在以下场景中必须调用 clear():
     * - HTTP 请求处理完成后（通常在 Filter 或 Interceptor 的 finally 块中）
     * - 异步任务执行完成后
     * - 线程池中的任务执行完成后
     * 
     * 推荐使用 try-finally 模式:
     * <pre>
     * try {
     *     TraceContext.generateTraceId();
     *     // 业务逻辑
     * } finally {
     *     TraceContext.clear();
     * }
     * </pre>
     */
    public static void clear() {
        TRACE_ID_HOLDER.remove();
    }
    
    /**
     * 检查当前线程是否已设置 Trace ID
     * 
     * @return true 如果已设置 Trace ID，否则返回 false
     */
    public static boolean hasTraceId() {
        return TRACE_ID_HOLDER.get() != null;
    }
}
