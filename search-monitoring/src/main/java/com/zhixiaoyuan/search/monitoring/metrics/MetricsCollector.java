package com.zhixiaoyuan.search.monitoring.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Gauge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Prometheus 指标收集器
 * 
 * 负责收集和暴露以下指标：
 * 1. 搜索成功率/失败率（按搜索引擎分类）
 * 2. 响应时长（平均值、P95、P99）
 * 3. 活跃 WebDriver 实例数
 * 
 * 需求: 8.4
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@Component
public class MetricsCollector {
    
    private static final Logger logger = LoggerFactory.getLogger(MetricsCollector.class);
    
    private final MeterRegistry meterRegistry;
    
    // 搜索成功计数器（按引擎分类）
    private final Map<String, Counter> successCounters = new ConcurrentHashMap<>();
    
    // 搜索失败计数器（按引擎分类）
    private final Map<String, Counter> failureCounters = new ConcurrentHashMap<>();
    
    // 响应时长计时器（按引擎分类）
    private final Map<String, Timer> responseTimers = new ConcurrentHashMap<>();
    
    // 活跃 WebDriver 实例数（可变指标）
    private final AtomicInteger activeDriverCount = new AtomicInteger(0);
    
    public MetricsCollector(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        registerActiveDriverGauge();
        logger.info("MetricsCollector 初始化完成");
    }
    
    /**
     * 注册活跃 WebDriver 实例数 Gauge 指标
     */
    private void registerActiveDriverGauge() {
        Gauge.builder("search.webdriver.active.count", activeDriverCount, AtomicInteger::get)
            .description("当前活跃的 WebDriver 实例数")
            .register(meterRegistry);
        
        logger.debug("已注册 Gauge 指标: search.webdriver.active.count");
    }
    
    /**
     * 记录搜索成功
     * 
     * @param engineName 搜索引擎名称（如 "google", "bing"）
     */
    public void recordSearchSuccess(String engineName) {
        Counter counter = successCounters.computeIfAbsent(engineName, engine ->
            Counter.builder("search.requests.success")
                .description("搜索成功次数")
                .tag("engine", engine)
                .register(meterRegistry)
        );
        counter.increment();
        
        logger.debug("记录搜索成功: engine={}", engineName);
    }
    
    /**
     * 记录搜索失败
     * 
     * @param engineName 搜索引擎名称
     * @param errorType 错误类型（如 "timeout", "captcha", "parse_error"）
     */
    public void recordSearchFailure(String engineName, String errorType) {
        Counter counter = failureCounters.computeIfAbsent(engineName + ":" + errorType, key ->
            Counter.builder("search.requests.failure")
                .description("搜索失败次数")
                .tag("engine", engineName)
                .tag("error_type", errorType)
                .register(meterRegistry)
        );
        counter.increment();
        
        logger.debug("记录搜索失败: engine={}, errorType={}", engineName, errorType);
    }
    
    /**
     * 记录响应时长
     * 
     * 自动计算平均值、P95、P99 等百分位数
     * 
     * @param engineName 搜索引擎名称
     * @param duration 响应时长
     */
    public void recordResponseTime(String engineName, Duration duration) {
        Timer timer = responseTimers.computeIfAbsent(engineName, engine ->
            Timer.builder("search.response.time")
                .description("搜索响应时长")
                .tag("engine", engine)
                .publishPercentiles(0.5, 0.95, 0.99) // P50, P95, P99
                .register(meterRegistry)
        );
        timer.record(duration);
        
        logger.debug("记录响应时长: engine={}, duration={}ms", engineName, duration.toMillis());
    }
    
    /**
     * 增加活跃 WebDriver 实例数
     */
    public void incrementActiveDriverCount() {
        int count = activeDriverCount.incrementAndGet();
        logger.debug("活跃 WebDriver 实例数增加: {}", count);
    }
    
    /**
     * 减少活跃 WebDriver 实例数
     */
    public void decrementActiveDriverCount() {
        int count = activeDriverCount.decrementAndGet();
        logger.debug("活跃 WebDriver 实例数减少: {}", count);
    }
    
    /**
     * 设置活跃 WebDriver 实例数（用于对象池统计）
     * 
     * @param count 当前活跃实例数
     */
    public void setActiveDriverCount(int count) {
        activeDriverCount.set(count);
        logger.debug("设置活跃 WebDriver 实例数: {}", count);
    }
    
    /**
     * 获取当前活跃 WebDriver 实例数
     * 
     * @return 活跃实例数
     */
    public int getActiveDriverCount() {
        return activeDriverCount.get();
    }
    
    /**
     * 获取搜索成功率
     * 
     * @param engineName 搜索引擎名称
     * @return 成功率（0.0 - 1.0），如果没有数据返回 0.0
     */
    public double getSuccessRate(String engineName) {
        Counter successCounter = successCounters.get(engineName);
        
        // 计算该引擎的总失败次数（所有错误类型）
        double totalFailures = failureCounters.entrySet().stream()
            .filter(entry -> entry.getKey().startsWith(engineName + ":"))
            .mapToDouble(entry -> entry.getValue().count())
            .sum();
        
        if (successCounter == null) {
            return totalFailures > 0 ? 0.0 : Double.NaN;
        }
        
        double successCount = successCounter.count();
        double totalCount = successCount + totalFailures;
        
        if (totalCount == 0) {
            return Double.NaN;
        }
        
        return successCount / totalCount;
    }
    
    /**
     * 获取平均响应时长
     * 
     * @param engineName 搜索引擎名称
     * @return 平均响应时长（毫秒），如果没有数据返回 0.0
     */
    public double getAverageResponseTime(String engineName) {
        Timer timer = responseTimers.get(engineName);
        if (timer == null || timer.count() == 0) {
            return 0.0;
        }
        return timer.mean(java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    
    /**
     * 获取 P95 响应时长
     * 
     * @param engineName 搜索引擎名称
     * @return P95 响应时长（毫秒），如果没有数据返回 0.0
     */
    public double getP95ResponseTime(String engineName) {
        Timer timer = responseTimers.get(engineName);
        if (timer == null || timer.count() == 0) {
            return 0.0;
        }
        return timer.percentile(0.95, java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    
    /**
     * 获取 P99 响应时长
     * 
     * @param engineName 搜索引擎名称
     * @return P99 响应时长（毫秒），如果没有数据返回 0.0
     */
    public double getP99ResponseTime(String engineName) {
        Timer timer = responseTimers.get(engineName);
        if (timer == null || timer.count() == 0) {
            return 0.0;
        }
        return timer.percentile(0.99, java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    
    /**
     * 记录引擎降级事件
     * 
     * 用于设计特性 7：优雅降级与备用引擎
     * 
     * @param primaryEngine 主引擎名称
     * @param fallbackEngine 备用引擎名称
     * @param reason 降级原因
     */
    public void recordEngineDegradation(String primaryEngine, String fallbackEngine, String reason) {
        Counter counter = Counter.builder("search.engine.degradation")
            .description("引擎降级事件计数")
            .tag("primary_engine", primaryEngine)
            .tag("fallback_engine", fallbackEngine)
            .tag("reason", reason)
            .register(meterRegistry);
        
        counter.increment();
        
        logger.info("记录引擎降级事件: primary={}, fallback={}, reason={}", 
            primaryEngine, fallbackEngine, reason);
    }
}
