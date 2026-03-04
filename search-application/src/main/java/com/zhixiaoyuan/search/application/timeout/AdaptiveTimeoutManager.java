package com.zhixiaoyuan.search.application.timeout;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 自适应超时管理器
 * 
 * 设计特性 7：可靠性增强 - 自适应超时
 * 
 * 功能：
 * 1. 根据历史响应时间动态调整超时阈值
 * 2. 按搜索引擎和时段分别统计
 * 3. 使用移动平均算法平滑波动
 * 4. 支持配置最小/最大超时边界
 * 
 * 算法：
 * - 使用指数移动平均（EMA）计算平滑响应时间
 * - 超时阈值 = EMA * 安全系数（默认 2.0）
 * - 按时段（早/午/晚/夜）分别统计，适应不同时段的网络状况
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class AdaptiveTimeoutManager {
    
    private static final Logger logger = LoggerFactory.getLogger(AdaptiveTimeoutManager.class);
    
    /**
     * 配置对象
     */
    private final AdaptiveTimeoutConfig config;
    
    /**
     * 响应时间统计存储
     * Key: engineName + "_" + timePeriod
     * Value: ResponseTimeStats
     */
    private final Map<String, ResponseTimeStats> statsMap = new ConcurrentHashMap<>();
    
    /**
     * 构造函数
     */
    public AdaptiveTimeoutManager(AdaptiveTimeoutConfig config) {
        this.config = config;
        logger.info("自适应超时管理器初始化: enabled={}, minSeconds={}, maxSeconds={}, safetyFactor={}, alpha={}", 
                config.isEnabled(), 
                config.getMinSeconds(), 
                config.getMaxSeconds(), 
                config.getSafetyFactor(),
                config.getAlpha());
    }
    
    /**
     * 获取自适应超时时长
     * 
     * @param engineName 搜索引擎名称
     * @return 超时时长
     */
    public Duration getAdaptiveTimeout(String engineName) {
        if (!config.isEnabled()) {
            // 未启用自适应超时，返回默认值
            return Duration.ofSeconds(config.getDefaultSeconds());
        }
        
        String timePeriod = getCurrentTimePeriod();
        String key = buildKey(engineName, timePeriod);
        
        ResponseTimeStats stats = statsMap.get(key);
        
        if (stats == null || stats.getSampleCount() < config.getMinSamples()) {
            // 样本不足，返回默认值
            logger.debug("样本不足，使用默认超时: engineName={}, timePeriod={}, sampleCount={}", 
                    engineName, timePeriod, stats == null ? 0 : stats.getSampleCount());
            return Duration.ofSeconds(config.getDefaultSeconds());
        }
        
        // 计算自适应超时：EMA * 安全系数
        double emaSeconds = stats.getEmaSeconds();
        long adaptiveSeconds = Math.round(emaSeconds * config.getSafetyFactor());
        
        // 限制在最小/最大边界内
        adaptiveSeconds = Math.max(config.getMinSeconds(), adaptiveSeconds);
        adaptiveSeconds = Math.min(config.getMaxSeconds(), adaptiveSeconds);
        
        logger.debug("计算自适应超时: engineName={}, timePeriod={}, emaSeconds={}, adaptiveSeconds={}", 
                engineName, timePeriod, emaSeconds, adaptiveSeconds);
        
        return Duration.ofSeconds(adaptiveSeconds);
    }
    
    /**
     * 记录响应时间
     * 
     * @param engineName 搜索引擎名称
     * @param responseTimeMs 响应时间（毫秒）
     */
    public void recordResponseTime(String engineName, long responseTimeMs) {
        if (!config.isEnabled()) {
            return;
        }
        
        String timePeriod = getCurrentTimePeriod();
        String key = buildKey(engineName, timePeriod);
        
        double responseTimeSeconds = responseTimeMs / 1000.0;
        
        statsMap.compute(key, (k, stats) -> {
            if (stats == null) {
                // 首次记录，初始化统计对象
                stats = new ResponseTimeStats(responseTimeSeconds, config.getAlpha());
                logger.info("初始化响应时间统计: engineName={}, timePeriod={}, initialValue={}", 
                        engineName, timePeriod, responseTimeSeconds);
            } else {
                // 更新 EMA
                stats.update(responseTimeSeconds);
            }
            return stats;
        });
        
        ResponseTimeStats updatedStats = statsMap.get(key);
        logger.debug("记录响应时间: engineName={}, timePeriod={}, responseTimeMs={}, emaSeconds={}, sampleCount={}", 
                engineName, timePeriod, responseTimeMs, updatedStats.getEmaSeconds(), updatedStats.getSampleCount());
    }
    
    /**
     * 获取当前时段
     * 
     * 时段划分：
     * - MORNING: 06:00 - 12:00
     * - AFTERNOON: 12:00 - 18:00
     * - EVENING: 18:00 - 24:00
     * - NIGHT: 00:00 - 06:00
     * 
     * @return 时段标识
     */
    private String getCurrentTimePeriod() {
        LocalTime now = LocalTime.now();
        int hour = now.getHour();
        
        if (hour >= 6 && hour < 12) {
            return "MORNING";
        } else if (hour >= 12 && hour < 18) {
            return "AFTERNOON";
        } else if (hour >= 18 && hour < 24) {
            return "EVENING";
        } else {
            return "NIGHT";
        }
    }
    
    /**
     * 构建统计键
     * 
     * @param engineName 搜索引擎名称
     * @param timePeriod 时段
     * @return 统计键
     */
    private String buildKey(String engineName, String timePeriod) {
        return engineName + "_" + timePeriod;
    }
    
    /**
     * 获取统计信息（用于监控和调试）
     * 
     * @param engineName 搜索引擎名称
     * @return 统计信息映射
     */
    public Map<String, ResponseTimeStats> getStats(String engineName) {
        Map<String, ResponseTimeStats> result = new ConcurrentHashMap<>();
        
        for (String timePeriod : new String[]{"MORNING", "AFTERNOON", "EVENING", "NIGHT"}) {
            String key = buildKey(engineName, timePeriod);
            ResponseTimeStats stats = statsMap.get(key);
            if (stats != null) {
                result.put(timePeriod, stats);
            }
        }
        
        return result;
    }
    
    /**
     * 清除统计数据（用于测试或重置）
     */
    public void clearStats() {
        statsMap.clear();
        logger.info("清除所有响应时间统计数据");
    }
    
    /**
     * 响应时间统计对象
     * 
     * 使用指数移动平均（EMA）算法平滑波动
     */
    public static class ResponseTimeStats {
        
        /**
         * 指数移动平均值（秒）
         */
        private double emaSeconds;
        
        /**
         * 样本计数
         */
        private long sampleCount;
        
        /**
         * 平滑系数（alpha）
         * 取值范围：0 < alpha <= 1
         * - alpha 越大，对新数据越敏感
         * - alpha 越小，对历史数据越依赖
         */
        private final double alpha;
        
        /**
         * 最后更新时间
         */
        private LocalDateTime lastUpdateTime;
        
        /**
         * 构造函数
         * 
         * @param initialValue 初始值（秒）
         * @param alpha 平滑系数
         */
        public ResponseTimeStats(double initialValue, double alpha) {
            this.emaSeconds = initialValue;
            this.sampleCount = 1;
            this.alpha = alpha;
            this.lastUpdateTime = LocalDateTime.now();
        }
        
        /**
         * 更新 EMA
         * 
         * EMA 公式：
         * EMA(t) = alpha * value(t) + (1 - alpha) * EMA(t-1)
         * 
         * @param newValue 新的响应时间（秒）
         */
        public void update(double newValue) {
            this.emaSeconds = alpha * newValue + (1 - alpha) * this.emaSeconds;
            this.sampleCount++;
            this.lastUpdateTime = LocalDateTime.now();
        }
        
        /**
         * 获取 EMA 值（秒）
         */
        public double getEmaSeconds() {
            return emaSeconds;
        }
        
        /**
         * 获取样本计数
         */
        public long getSampleCount() {
            return sampleCount;
        }
        
        /**
         * 获取最后更新时间
         */
        public LocalDateTime getLastUpdateTime() {
            return lastUpdateTime;
        }
        
        @Override
        public String toString() {
            return String.format("ResponseTimeStats{emaSeconds=%.2f, sampleCount=%d, lastUpdateTime=%s}", 
                    emaSeconds, sampleCount, lastUpdateTime);
        }
    }
}
