package com.zhixiaoyuan.search.monitoring.metrics;

import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.monitoring.metrics.SearchIntentClassifier.SearchIntent;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BusinessMetricsCollector 单元测试
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@DisplayName("业务指标收集器测试")
class BusinessMetricsCollectorTest {
    
    private BusinessMetricsCollector collector;
    private MeterRegistry meterRegistry;
    private SearchResultQualityCalculator qualityCalculator;
    private SearchIntentClassifier intentClassifier;
    
    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        qualityCalculator = new SearchResultQualityCalculator();
        intentClassifier = new SearchIntentClassifier();
        collector = new BusinessMetricsCollector(meterRegistry, qualityCalculator, intentClassifier);
    }
    
    @Test
    @DisplayName("记录搜索结果应更新质量评分和广告占比")
    void testRecordSearchResults() {
        List<SearchResult> results = createMixedResults(10, 2); // 10个结果，2个广告
        
        collector.recordSearchResults("google", results);
        
        // 验证质量评分已记录
        double qualityScore = collector.getQualityScore("google");
        assertTrue(qualityScore > 0.0, "质量评分应大于 0");
        
        // 验证广告占比已记录
        double adRatio = collector.getAdRatio("google");
        assertEquals(0.2, adRatio, 0.001, "广告占比应为 20%");
    }
    
    @Test
    @DisplayName("空结果列表应跳过指标记录")
    void testRecordEmptyResults() {
        List<SearchResult> results = new ArrayList<>();
        
        collector.recordSearchResults("google", results);
        
        // 验证质量评分为默认值
        double qualityScore = collector.getQualityScore("google");
        assertEquals(0.0, qualityScore, 0.001);
        
        // 验证广告占比为默认值
        double adRatio = collector.getAdRatio("google");
        assertEquals(0.0, adRatio, 0.001);
    }
    
    @Test
    @DisplayName("null 结果列表应跳过指标记录")
    void testRecordNullResults() {
        collector.recordSearchResults("google", null);
        
        // 验证质量评分为默认值
        double qualityScore = collector.getQualityScore("google");
        assertEquals(0.0, qualityScore, 0.001);
    }
    
    @Test
    @DisplayName("记录搜索意图应更新意图计数")
    void testRecordSearchIntent() {
        // 记录多个搜索意图
        collector.recordSearchIntent("what is java");  // INFORMATIONAL
        collector.recordSearchIntent("how to learn python");  // INFORMATIONAL
        collector.recordSearchIntent("google login");  // NAVIGATIONAL
        collector.recordSearchIntent("buy iphone");  // TRANSACTIONAL
        
        // 验证意图计数
        assertEquals(2, collector.getIntentCount(SearchIntent.INFORMATIONAL));
        assertEquals(1, collector.getIntentCount(SearchIntent.NAVIGATIONAL));
        assertEquals(1, collector.getIntentCount(SearchIntent.TRANSACTIONAL));
        assertEquals(0, collector.getIntentCount(SearchIntent.UNKNOWN));
        
        // 验证总搜索次数
        assertEquals(4, collector.getTotalSearchCount());
    }
    
    @Test
    @DisplayName("全部为有机结果时广告占比应为 0")
    void testAllOrganicResults() {
        List<SearchResult> results = createOrganicResults(10);
        
        collector.recordSearchResults("google", results);
        
        double adRatio = collector.getAdRatio("google");
        assertEquals(0.0, adRatio, 0.001);
    }
    
    @Test
    @DisplayName("全部为广告结果时广告占比应为 1")
    void testAllAdResults() {
        List<SearchResult> results = createAdResults(10);
        
        collector.recordSearchResults("google", results);
        
        double adRatio = collector.getAdRatio("google");
        assertEquals(1.0, adRatio, 0.001);
    }
    
    @Test
    @DisplayName("不同引擎的指标应独立记录")
    void testMultipleEngines() {
        List<SearchResult> googleResults = createMixedResults(10, 2);
        List<SearchResult> bingResults = createMixedResults(10, 3);
        
        collector.recordSearchResults("google", googleResults);
        collector.recordSearchResults("bing", bingResults);
        
        // 验证 Google 指标
        assertEquals(0.2, collector.getAdRatio("google"), 0.001);
        
        // 验证 Bing 指标
        assertEquals(0.3, collector.getAdRatio("bing"), 0.001);
    }
    
    @Test
    @DisplayName("高质量结果应获得高评分")
    void testHighQualityResults() {
        List<SearchResult> results = createHighQualityResults(10);
        
        collector.recordSearchResults("google", results);
        
        double qualityScore = collector.getQualityScore("google");
        assertTrue(qualityScore >= 0.9, "高质量结果应获得 >= 0.9 的评分");
    }
    
    @Test
    @DisplayName("低质量结果应获得低评分")
    void testLowQualityResults() {
        List<SearchResult> results = createLowQualityResults(3);
        
        collector.recordSearchResults("google", results);
        
        double qualityScore = collector.getQualityScore("google");
        assertTrue(qualityScore < 0.7, "低质量结果应获得 < 0.7 的评分");
    }
    
    // 辅助方法：创建混合结果（有机 + 广告）
    private List<SearchResult> createMixedResults(int totalCount, int adCount) {
        List<SearchResult> results = new ArrayList<>();
        
        // 添加广告结果
        for (int i = 0; i < adCount; i++) {
            results.add(createAdResult(i));
        }
        
        // 添加有机结果
        for (int i = adCount; i < totalCount; i++) {
            results.add(createOrganicResult(i));
        }
        
        return results;
    }
    
    // 辅助方法：创建有机结果列表
    private List<SearchResult> createOrganicResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(createOrganicResult(i));
        }
        return results;
    }
    
    // 辅助方法：创建广告结果列表
    private List<SearchResult> createAdResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(createAdResult(i));
        }
        return results;
    }
    
    // 辅助方法：创建高质量结果列表
    private List<SearchResult> createHighQualityResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Map<String, Object> richSnippet = new HashMap<>();
            richSnippet.put("rating", 4.5);
            richSnippet.put("price", "$99.99");
            
            results.add(new SearchResult(
                "id-" + i,
                "Complete Title " + i,
                "https://example.com/" + i,
                "Complete and detailed description for result " + i,
                "example.com",
                i,
                "google",
                false,
                richSnippet,
                Instant.now()
            ));
        }
        return results;
    }
    
    // 辅助方法：创建低质量结果列表
    private List<SearchResult> createLowQualityResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(new SearchResult(
                "id-" + i,
                null,  // 缺少标题
                "https://example.com/" + i,
                null,  // 缺少描述
                null,
                i,
                "google",
                false,
                null,
                Instant.now()
            ));
        }
        return results;
    }
    
    // 辅助方法：创建有机结果
    private SearchResult createOrganicResult(int index) {
        return new SearchResult(
            "id-" + index,
            "Title " + index,
            "https://example.com/" + index,
            "Description " + index,
            "example.com",
            index,
            "google",
            false,  // 非广告
            null,
            Instant.now()
        );
    }
    
    // 辅助方法：创建广告结果
    private SearchResult createAdResult(int index) {
        return new SearchResult(
            "ad-" + index,
            "Ad Title " + index,
            "https://ad.example.com/" + index,
            "Ad Description " + index,
            "ad.example.com",
            index,
            "google",
            true,  // 广告
            null,
            Instant.now()
        );
    }
}
