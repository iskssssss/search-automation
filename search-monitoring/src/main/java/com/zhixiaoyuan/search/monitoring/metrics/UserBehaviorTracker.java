package com.zhixiaoyuan.search.monitoring.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 用户行为追踪器
 * 
 * 负责追踪和统计用户搜索行为模式：
 * 1. 记录搜索关键词分布
 * 2. 统计热门搜索引擎
 * 3. 分析搜索时段分布
 * 4. 追踪重试和失败模式
 * 
 * 设计特性 8：可观测性增强
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@Component
public class UserBehaviorTracker {

    private static final Logger logger = LoggerFactory.getLogger(UserBehaviorTracker.class);

    private final MeterRegistry meterRegistry;

    // 关键词频率计数器（使用 ConcurrentHashMap 存储）
    private final Map<String, AtomicLong> keywordFrequency = new ConcurrentHashMap<>();

    // 搜索引擎使用计数器
    private final Map<String, Counter> engineUsageCounters = new ConcurrentHashMap<>();

    // 时段分布计数器（按小时统计）
    private final Map<Integer, Counter> hourlyDistributionCounters = new ConcurrentHashMap<>();

    // 重试模式计数器
    private final Map<String, Counter> retryPatternCounters = new ConcurrentHashMap<>();

    // 失败模式计数器
    private final Map<String, Counter> failurePatternCounters = new ConcurrentHashMap<>();

    public UserBehaviorTracker(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        logger.info("UserBehaviorTracker 初始化完成");
    }

    /**
     * 记录搜索关键词
     * <p>
     * 统计关键词使用频率，用于分析热门搜索词
     *
     * @param keyword 搜索关键词
     */
    public void recordKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }

        // 标准化关键词（转小写、去除多余空格）
        String normalizedKeyword = normalizeKeyword(keyword);

        // 更新内存中的频率计数
        AtomicLong frequency = keywordFrequency.computeIfAbsent(
                normalizedKeyword,
                k -> new AtomicLong(0)
        );
        long count = frequency.incrementAndGet();

        // 记录到 Micrometer（使用 Counter）
        Counter counter = Counter.builder("search.keyword.frequency")
                .description("搜索关键词使用频率")
                .tag("keyword", truncateKeyword(normalizedKeyword))
                .register(meterRegistry);
        counter.increment();

        logger.debug("记录搜索关键词: keyword={}, frequency={}", normalizedKeyword, count);
    }

    /**
     * 记录搜索引擎使用
     * <p>
     * 统计各搜索引擎的使用频率
     *
     * @param engineName 搜索引擎名称
     */
    public void recordEngineUsage(String engineName) {
        Counter counter = engineUsageCounters.computeIfAbsent(engineName, engine ->
                Counter.builder("search.engine.usage")
                        .description("搜索引擎使用次数")
                        .tag("engine", engine)
                        .register(meterRegistry)
        );
        counter.increment();

        logger.debug("记录搜索引擎使用: engine={}", engineName);
    }

    /**
     * 记录搜索时段
     * <p>
     * 统计不同时段的搜索分布（按小时）
     */
    public void recordSearchTimePeriod() {
        LocalDateTime now = LocalDateTime.now();
        int hour = now.getHour();

        Counter counter = hourlyDistributionCounters.computeIfAbsent(hour, h ->
                Counter.builder("search.time.distribution")
                        .description("搜索时段分布（按小时）")
                        .tag("hour", String.format("%02d", h))
                        .tag("period", getTimePeriodLabel(h))
                        .register(meterRegistry)
        );
        counter.increment();

        logger.debug("记录搜索时段: hour={}, period={}", hour, getTimePeriodLabel(hour));
    }

    /**
     * 记录重试事件
     * <p>
     * 追踪重试模式，包括重试原因和重试次数
     *
     * @param engineName    搜索引擎名称
     * @param reason        重试原因（如 "timeout", "network_error"）
     * @param attemptNumber 重试次数（第几次重试）
     */
    public void recordRetry(String engineName, String reason, int attemptNumber) {
        String key = engineName + ":" + reason;

        Counter counter = retryPatternCounters.computeIfAbsent(key, k ->
                Counter.builder("search.retry.pattern")
                        .description("搜索重试模式统计")
                        .tag("engine", engineName)
                        .tag("reason", reason)
                        .register(meterRegistry)
        );
        counter.increment();

        // 记录重试次数分布
        Counter attemptCounter = Counter.builder("search.retry.attempts")
                .description("重试次数分布")
                .tag("engine", engineName)
                .tag("attempt", String.valueOf(attemptNumber))
                .register(meterRegistry);
        attemptCounter.increment();

        logger.info("记录重试事件: engine={}, reason={}, attempt={}",
                engineName, reason, attemptNumber);
    }

    /**
     * 记录失败模式
     * <p>
     * 追踪失败原因和失败上下文
     *
     * @param engineName  搜索引擎名称
     * @param failureType 失败类型（如 "captcha", "timeout", "parse_error"）
     * @param context     失败上下文（如 "after_retry", "first_attempt"）
     */
    public void recordFailurePattern(String engineName, String failureType, String context) {
        String key = engineName + ":" + failureType + ":" + context;

        Counter counter = failurePatternCounters.computeIfAbsent(key, k ->
                Counter.builder("search.failure.pattern")
                        .description("搜索失败模式统计")
                        .tag("engine", engineName)
                        .tag("failure_type", failureType)
                        .tag("context", context)
                        .register(meterRegistry)
        );
        counter.increment();

        logger.warn("记录失败模式: engine={}, failureType={}, context={}",
                engineName, failureType, context);
    }

    /**
     * 获取关键词使用频率
     *
     * @param keyword 关键词
     * @return 使用频率，如果不存在返回 0
     */
    public long getKeywordFrequency(String keyword) {
        String normalizedKeyword = normalizeKeyword(keyword);
        AtomicLong frequency = keywordFrequency.get(normalizedKeyword);
        return frequency != null ? frequency.get() : 0;
    }

    /**
     * 获取热门关键词列表
     *
     * @param topN 返回前 N 个热门关键词
     * @return 关键词和频率的映射
     */
    public Map<String, Long> getTopKeywords(int topN) {
        return keywordFrequency.entrySet().stream()
                .sorted((e1, e2) -> Long.compare(e2.getValue().get(), e1.getValue().get()))
                .limit(topN)
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().get(),
                        (e1, e2) -> e1,
                        java.util.LinkedHashMap::new
                ));
    }

    /**
     * 获取搜索引擎使用统计
     *
     * @return 引擎名称和使用次数的映射
     */
    public Map<String, Double> getEngineUsageStats() {
        Map<String, Double> stats = new ConcurrentHashMap<>();
        engineUsageCounters.forEach((engine, counter) -> {
            stats.put(engine, counter.count());
        });
        return stats;
    }

    /**
     * 获取时段分布统计
     *
     * @return 小时和搜索次数的映射
     */
    public Map<Integer, Double> getHourlyDistribution() {
        Map<Integer, Double> distribution = new ConcurrentHashMap<>();
        hourlyDistributionCounters.forEach((hour, counter) -> {
            distribution.put(hour, counter.count());
        });
        return distribution;
    }

    /**
     * 标准化关键词
     *
     * @param keyword 原始关键词
     * @return 标准化后的关键词
     */
    private String normalizeKeyword(String keyword) {
        return keyword.trim().toLowerCase();
    }

    /**
     * 截断关键词（用于 Prometheus 标签）
     * <p>
     * Prometheus 标签值不宜过长，截断到 50 个字符
     *
     * @param keyword 关键词
     * @return 截断后的关键词
     */
    private String truncateKeyword(String keyword) {
        if (keyword.length() <= 50) {
            return keyword;
        }
        return keyword.substring(0, 47) + "...";
    }

    /**
     * 获取时段标签
     *
     * @param hour 小时（0-23）
     * @return 时段标签（如 "morning", "afternoon", "evening", "night"）
     */
    private String getTimePeriodLabel(int hour) {
        if (hour >= 6 && hour < 12) {
            return "morning";
        } else if (hour >= 12 && hour < 18) {
            return "afternoon";
        } else if (hour >= 18 && hour < 22) {
            return "evening";
        } else {
            return "night";
        }
    }

    /**
     * 清除统计数据（用于测试或重置）
     */
    public void clearStats() {
        keywordFrequency.clear();
        logger.info("已清除用户行为统计数据");
    }
}
