package com.zhixiaoyuan.search.monitoring.metrics;

import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.monitoring.metrics.SearchIntentClassifier.SearchIntent;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 业务指标收集器
 * 
 * 负责收集和暴露以下业务指标：
 * 1. 搜索结果质量评分（基于结果数量、完整性、富文本片段）
 * 2. 广告结果占比统计
 * 3. 搜索意图分类统计
 * 
 * 暴露的 Prometheus 指标：
 * - search.result.quality.score{engine="google"} = 0.95
 * - search.result.ad.ratio{engine="google"} = 0.15
 * - search.intent.distribution{intent="informational"} = 0.60
 * 
 * 设计特性 8：可观测性增强 - 业务指标监控
 * 需求: 8.4
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@Component
public class BusinessMetricsCollector {
    
    private static final Logger logger = LoggerFactory.getLogger(BusinessMetricsCollector.class);
    
    private final MeterRegistry meterRegistry;
    private final SearchResultQualityCalculator qualityCalculator;
    private final SearchIntentClassifier intentClassifier;
    
    // 质量评分缓存（按引擎）
    private final Map<String, Double> qualityScores = new ConcurrentHashMap<>();
    
    // 广告占比缓存（按引擎）
    private final Map<String, Double> adRatios = new ConcurrentHashMap<>();
    
    // 搜索意图计数器
    private final Map<SearchIntent, AtomicInteger> intentCounts = new ConcurrentHashMap<>();
    
    // 总搜索次数（用于计算意图分布）
    private final AtomicInteger totalSearchCount = new AtomicInteger(0);
    
    public BusinessMetricsCollector(
        MeterRegistry meterRegistry,
        SearchResultQualityCalculator qualityCalculator,
        SearchIntentClassifier intentClassifier
    ) {
        this.meterRegistry = meterRegistry;
        this.qualityCalculator = qualityCalculator;
        this.intentClassifier = intentClassifier;
        
        initializeIntentCounters();
        registerIntentDistributionGauges();
        
        logger.info("BusinessMetricsCollector 初始化完成");
    }
    
    /**
     * 初始化搜索意图计数器
     */
    private void initializeIntentCounters() {
        for (SearchIntent intent : SearchIntent.values()) {
            intentCounts.put(intent, new AtomicInteger(0));
        }
    }
    
    /**
     * 注册搜索意图分布 Gauge 指标
     */
    private void registerIntentDistributionGauges() {
        for (SearchIntent intent : SearchIntent.values()) {
            Gauge.builder("search.intent.distribution", this, 
                    collector -> collector.getIntentDistribution(intent))
                .description("搜索意图分布比例")
                .tag("intent", intent.name().toLowerCase())
                .register(meterRegistry);
            
            logger.debug("已注册 Gauge 指标: search.intent.distribution{intent={}}", 
                intent.name().toLowerCase());
        }
    }
    
    /**
     * 记录搜索结果指标
     * 
     * 包括：
     * 1. 质量评分
     * 2. 广告占比
     * 
     * @param engineName 搜索引擎名称
     * @param results 搜索结果列表
     */
    public void recordSearchResults(String engineName, List<SearchResult> results) {
        if (results == null || results.isEmpty()) {
            logger.debug("搜索结果为空，跳过指标记录: engine={}", engineName);
            return;
        }
        
        // 1. 计算并记录质量评分
        double qualityScore = qualityCalculator.calculateQualityScore(results);
        recordQualityScore(engineName, qualityScore);
        
        // 2. 计算并记录广告占比
        double adRatio = calculateAdRatio(results);
        recordAdRatio(engineName, adRatio);
        
        logger.debug("记录搜索结果指标: engine={}, qualityScore={}, adRatio={}", 
            engineName, qualityScore, adRatio);
    }
    
    /**
     * 记录搜索意图
     * 
     * @param keyword 搜索关键词
     */
    public void recordSearchIntent(String keyword) {
        SearchIntent intent = intentClassifier.classifyIntent(keyword);
        
        intentCounts.get(intent).incrementAndGet();
        totalSearchCount.incrementAndGet();
        
        logger.debug("记录搜索意图: keyword={}, intent={}", keyword, intent);
    }
    
    /**
     * 记录质量评分
     * 
     * @param engineName 搜索引擎名称
     * @param score 质量评分（0.0 - 1.0）
     */
    private void recordQualityScore(String engineName, double score) {
        qualityScores.put(engineName, score);
        
        // 注册或更新 Gauge 指标
        Gauge.builder("search.result.quality.score", () -> qualityScores.getOrDefault(engineName, 0.0))
            .description("搜索结果质量评分")
            .tag("engine", engineName)
            .register(meterRegistry);
    }
    
    /**
     * 记录广告占比
     * 
     * @param engineName 搜索引擎名称
     * @param ratio 广告占比（0.0 - 1.0）
     */
    private void recordAdRatio(String engineName, double ratio) {
        adRatios.put(engineName, ratio);
        
        // 注册或更新 Gauge 指标
        Gauge.builder("search.result.ad.ratio", () -> adRatios.getOrDefault(engineName, 0.0))
            .description("广告结果占比")
            .tag("engine", engineName)
            .register(meterRegistry);
    }
    
    /**
     * 计算广告结果占比
     * 
     * @param results 搜索结果列表
     * @return 广告占比（0.0 - 1.0）
     */
    private double calculateAdRatio(List<SearchResult> results) {
        if (results.isEmpty()) {
            return 0.0;
        }
        
        long adCount = results.stream()
            .filter(result -> result.isAd() != null && result.isAd())
            .count();
        
        return (double) adCount / results.size();
    }
    
    /**
     * 获取搜索意图分布比例
     * 
     * @param intent 搜索意图
     * @return 分布比例（0.0 - 1.0）
     */
    private double getIntentDistribution(SearchIntent intent) {
        int total = totalSearchCount.get();
        if (total == 0) {
            return 0.0;
        }
        
        int count = intentCounts.get(intent).get();
        return (double) count / total;
    }
    
    /**
     * 获取质量评分
     * 
     * @param engineName 搜索引擎名称
     * @return 质量评分（0.0 - 1.0），如果没有数据返回 0.0
     */
    public double getQualityScore(String engineName) {
        return qualityScores.getOrDefault(engineName, 0.0);
    }
    
    /**
     * 获取广告占比
     * 
     * @param engineName 搜索引擎名称
     * @return 广告占比（0.0 - 1.0），如果没有数据返回 0.0
     */
    public double getAdRatio(String engineName) {
        return adRatios.getOrDefault(engineName, 0.0);
    }
    
    /**
     * 获取搜索意图计数
     * 
     * @param intent 搜索意图
     * @return 计数
     */
    public int getIntentCount(SearchIntent intent) {
        return intentCounts.get(intent).get();
    }
    
    /**
     * 获取总搜索次数
     * 
     * @return 总搜索次数
     */
    public int getTotalSearchCount() {
        return totalSearchCount.get();
    }
}
