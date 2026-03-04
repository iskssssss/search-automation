package com.zhixiaoyuan.search.monitoring.trace;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Trace ID 生成器
 * 
 * 提供多种 Trace ID 生成策略，支持不同的追踪场景。
 * 
 * 需求: 8.1 - Trace ID 生成逻辑
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
public class TraceIdGenerator {
    
    private static final String TRACE_ID_PREFIX = "trace-";
    private static final String SPAN_ID_PREFIX = "span-";
    
    /**
     * 私有构造器，防止实例化
     */
    private TraceIdGenerator() {
        throw new UnsupportedOperationException("工具类不能被实例化");
    }
    
    /**
     * 生成标准的 UUID 格式 Trace ID
     * 
     * 格式: trace-{UUID}
     * 例如: trace-550e8400-e29b-41d4-a716-446655440000
     * 
     * 优点：
     * - 全局唯一性保证
     * - 标准格式，易于识别
     * - 无需中心化协调
     * 
     * @return UUID 格式的 Trace ID
     */
    public static String generateUuidTraceId() {
        return TRACE_ID_PREFIX + UUID.randomUUID().toString();
    }
    
    /**
     * 生成紧凑格式的 Trace ID（无连字符）
     * 
     * 格式: trace-{UUID without hyphens}
     * 例如: trace-550e8400e29b41d4a716446655440000
     * 
     * 优点：
     * - 更短的字符串长度
     * - 节省存储空间
     * - 适合 URL 传递
     * 
     * @return 紧凑格式的 Trace ID
     */
    public static String generateCompactTraceId() {
        return TRACE_ID_PREFIX + UUID.randomUUID().toString().replace("-", "");
    }
    
    /**
     * 生成带时间戳的 Trace ID
     * 
     * 格式: trace-{timestamp}-{random}
     * 例如: trace-1704067200000-a1b2c3d4
     * 
     * 优点：
     * - 包含时间信息，便于按时间范围查询
     * - 可以从 Trace ID 直接推断请求时间
     * - 有序性，便于数据库索引
     * 
     * @return 带时间戳的 Trace ID
     */
    public static String generateTimestampedTraceId() {
        long timestamp = Instant.now().toEpochMilli();
        String randomPart = generateRandomHex(8);
        return TRACE_ID_PREFIX + timestamp + "-" + randomPart;
    }
    
    /**
     * 生成 Span ID（用于分布式追踪中的子操作标识）
     * 
     * Span ID 用于标识一次 Trace 中的具体操作步骤。
     * 例如：一次搜索请求可能包含多个 Span：
     * - span-1: 参数校验
     * - span-2: 缓存查询
     * - span-3: WebDriver 获取
     * - span-4: 搜索执行
     * - span-5: 结果解析
     * 
     * @return Span ID
     */
    public static String generateSpanId() {
        return SPAN_ID_PREFIX + generateRandomHex(16);
    }
    
    /**
     * 从现有 Trace ID 中提取时间戳（如果是带时间戳格式）
     * 
     * @param traceId Trace ID
     * @return 时间戳（毫秒），如果无法提取则返回 null
     */
    public static Long extractTimestamp(String traceId) {
        if (traceId == null || !traceId.startsWith(TRACE_ID_PREFIX)) {
            return null;
        }
        
        try {
            String withoutPrefix = traceId.substring(TRACE_ID_PREFIX.length());
            int dashIndex = withoutPrefix.indexOf('-');
            if (dashIndex > 0) {
                String timestampStr = withoutPrefix.substring(0, dashIndex);
                return Long.parseLong(timestampStr);
            }
        } catch (Exception e) {
            // 忽略解析错误
        }
        
        return null;
    }
    
    /**
     * 验证 Trace ID 格式是否有效
     * 
     * @param traceId 要验证的 Trace ID
     * @return true 如果格式有效
     */
    public static boolean isValidTraceId(String traceId) {
        if (traceId == null || traceId.trim().isEmpty()) {
            return false;
        }
        
        // 检查是否以正确的前缀开头
        if (!traceId.startsWith(TRACE_ID_PREFIX)) {
            return false;
        }
        
        // 检查长度是否合理（至少要有前缀 + 一些内容）
        return traceId.length() > TRACE_ID_PREFIX.length();
    }
    
    /**
     * 生成指定长度的随机十六进制字符串
     * 
     * @param length 字符串长度
     * @return 随机十六进制字符串
     */
    private static String generateRandomHex(int length) {
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        
        for (int i = 0; i < length; i++) {
            int value = random.nextInt(16);
            sb.append(Integer.toHexString(value));
        }
        
        return sb.toString();
    }
}
