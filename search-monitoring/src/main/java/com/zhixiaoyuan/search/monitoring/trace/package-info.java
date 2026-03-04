/**
 * 追踪上下文管理包
 * 
 * <p>本包提供全链路追踪（Distributed Tracing）的核心功能，用于在整个搜索请求生命周期中
 * 追踪和关联所有相关的操作和日志。
 * 
 * <h2>核心组件</h2>
 * <ul>
 *   <li>{@link com.zhixiaoyuan.search.monitoring.trace.TraceContext} - 
 *       基于 ThreadLocal 的追踪上下文管理器，提供 Trace ID 的生成、存储和透传</li>
 *   <li>{@link com.zhixiaoyuan.search.monitoring.trace.TraceIdGenerator} - 
 *       Trace ID 生成器，支持多种生成策略（UUID、紧凑格式、带时间戳）</li>
 *   <li>{@link com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder} - 
 *       增强版追踪上下文持有者，支持存储额外的元数据（用户ID、来源、标签等）</li>
 * </ul>
 * 
 * <h2>使用场景</h2>
 * 
 * <h3>1. 基本使用（单线程）</h3>
 * <pre>{@code
 * // 在请求开始时生成 Trace ID
 * try {
 *     String traceId = TraceContext.generateTraceId();
 *     logger.info("开始处理搜索请求, traceId={}", traceId);
 *     
 *     // 业务逻辑...
 *     searchService.search(query);
 *     
 * } finally {
 *     // 请求结束时清理 Trace ID
 *     TraceContext.clear();
 * }
 * }</pre>
 * 
 * <h3>2. Trace ID 透传（跨服务调用）</h3>
 * <pre>{@code
 * // 服务 A：生成 Trace ID 并传递给服务 B
 * String traceId = TraceContext.getTraceId();
 * httpHeaders.put("X-Trace-Id", traceId);
 * 
 * // 服务 B：接收并设置 Trace ID
 * String traceId = httpHeaders.get("X-Trace-Id");
 * if (traceId != null) {
 *     TraceContext.setTraceId(traceId);
 * }
 * }</pre>
 * 
 * <h3>3. 增强版上下文（带元数据）</h3>
 * <pre>{@code
 * // 初始化追踪上下文
 * TraceContextHolder.initialize("user-123", "web-api");
 * 
 * // 添加自定义标签
 * TraceContextHolder.addTag("engine", "google");
 * TraceContextHolder.addTag("keyword", "java");
 * 
 * // 获取完整的追踪信息
 * TraceInfo info = TraceContextHolder.getTraceInfo();
 * logger.info("追踪信息: {}", info);
 * 
 * // 清理上下文
 * TraceContextHolder.clear();
 * }</pre>
 * 
 * <h3>4. 异步任务中的 Trace ID 传递</h3>
 * <pre>{@code
 * // 主线程
 * String traceId = TraceContext.getTraceId();
 * 
 * // 提交异步任务
 * executor.submit(() -> {
 *     try {
 *         // 在异步任务中设置 Trace ID
 *         TraceContext.setTraceId(traceId);
 *         
 *         // 执行业务逻辑
 *         asyncOperation();
 *         
 *     } finally {
 *         TraceContext.clear();
 *     }
 * });
 * }</pre>
 * 
 * <h2>设计原则</h2>
 * <ul>
 *   <li><b>线程隔离</b>：使用 ThreadLocal 确保不同线程的 Trace ID 相互独立</li>
 *   <li><b>自动生成</b>：如果未显式设置 Trace ID，系统会自动生成</li>
 *   <li><b>透传支持</b>：支持跨线程、跨服务的 Trace ID 传递</li>
 *   <li><b>资源清理</b>：必须在请求结束时调用 clear() 避免内存泄漏</li>
 * </ul>
 * 
 * <h2>最佳实践</h2>
 * <ol>
 *   <li>在 HTTP Filter 或 Interceptor 中统一管理 Trace ID 的生成和清理</li>
 *   <li>在所有日志输出中包含 Trace ID，便于日志聚合和问题排查</li>
 *   <li>跨服务调用时通过 HTTP Header 传递 Trace ID</li>
 *   <li>异步任务中手动传递 Trace ID，确保追踪链路完整</li>
 *   <li>使用 try-finally 模式确保 Trace ID 被正确清理</li>
 * </ol>
 * 
 * <h2>与日志系统集成</h2>
 * <p>推荐使用 MDC (Mapped Diagnostic Context) 将 Trace ID 自动添加到所有日志中：
 * <pre>{@code
 * // 在 Filter 中设置 MDC
 * String traceId = TraceContext.generateTraceId();
 * MDC.put("traceId", traceId);
 * 
 * try {
 *     // 业务逻辑
 * } finally {
 *     MDC.clear();
 *     TraceContext.clear();
 * }
 * }</pre>
 * 
 * <p>Logback 配置示例：
 * <pre>{@code
 * <pattern>%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} [traceId=%X{traceId}] - %msg%n</pattern>
 * }</pre>
 * 
 * @see com.zhixiaoyuan.search.monitoring.trace.TraceContext
 * @see com.zhixiaoyuan.search.monitoring.trace.TraceIdGenerator
 * @see com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
package com.zhixiaoyuan.search.monitoring.trace;
