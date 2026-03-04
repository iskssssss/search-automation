package com.zhixiaoyuan.search.monitoring.metrics;

import com.zhixiaoyuan.search.domain.model.SearchResult;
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
 * SearchResultQualityCalculator 单元测试
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@DisplayName("搜索结果质量计算器测试")
class SearchResultQualityCalculatorTest {
    
    private SearchResultQualityCalculator calculator;
    
    @BeforeEach
    void setUp() {
        calculator = new SearchResultQualityCalculator();
    }
    
    @Test
    @DisplayName("空结果列表应返回 0.0 评分")
    void testEmptyResults() {
        List<SearchResult> results = new ArrayList<>();
        double score = calculator.calculateQualityScore(results);
        assertEquals(0.0, score, 0.001);
    }
    
    @Test
    @DisplayName("null 结果列表应返回 0.0 评分")
    void testNullResults() {
        double score = calculator.calculateQualityScore(null);
        assertEquals(0.0, score, 0.001);
    }
    
    @Test
    @DisplayName("完整的 10 个结果应获得高评分")
    void testCompleteResults() {
        List<SearchResult> results = createCompleteResults(10);
        double score = calculator.calculateQualityScore(results);
        
        // 期望评分：
        // - 数量得分：1.0（10个结果）
        // - 完整性得分：1.0（所有字段完整）
        // - 富文本得分：0.0（没有富文本）
        // 总分 = 1.0 * 0.3 + 1.0 * 0.5 + 0.0 * 0.2 = 0.8
        assertEquals(0.8, score, 0.001);
    }
    
    @Test
    @DisplayName("包含富文本片段的结果应获得更高评分")
    void testResultsWithRichSnippets() {
        List<SearchResult> results = createResultsWithRichSnippets(10);
        double score = calculator.calculateQualityScore(results);
        
        // 期望评分：
        // - 数量得分：1.0（10个结果）
        // - 完整性得分：1.0（所有字段完整）
        // - 富文本得分：1.0（所有结果都有富文本）
        // 总分 = 1.0 * 0.3 + 1.0 * 0.5 + 1.0 * 0.2 = 1.0
        assertEquals(1.0, score, 0.001);
    }
    
    @Test
    @DisplayName("结果数量少于 10 应降低评分")
    void testFewerResults() {
        List<SearchResult> results = createCompleteResults(5);
        double score = calculator.calculateQualityScore(results);
        
        // 期望评分：
        // - 数量得分：0.5（5个结果 / 10）
        // - 完整性得分：1.0（所有字段完整）
        // - 富文本得分：0.0（没有富文本）
        // 总分 = 0.5 * 0.3 + 1.0 * 0.5 + 0.0 * 0.2 = 0.65
        assertEquals(0.65, score, 0.001);
    }
    
    @Test
    @DisplayName("字段不完整应降低评分")
    void testIncompleteFields() {
        List<SearchResult> results = createIncompleteResults(10);
        double score = calculator.calculateQualityScore(results);
        
        // 期望评分：
        // - 数量得分：1.0（10个结果）
        // - 完整性得分：0.4（只有 url 字段完整）
        // - 富文本得分：0.0（没有富文本）
        // 总分 = 1.0 * 0.3 + 0.4 * 0.5 + 0.0 * 0.2 = 0.5
        assertEquals(0.5, score, 0.001);
    }
    
    @Test
    @DisplayName("部分结果有富文本应获得中等富文本评分")
    void testPartialRichSnippets() {
        List<SearchResult> results = new ArrayList<>();
        
        // 添加 5 个有富文本的结果
        for (int i = 0; i < 5; i++) {
            results.add(createResultWithRichSnippet(i));
        }
        
        // 添加 5 个没有富文本的结果
        for (int i = 5; i < 10; i++) {
            results.add(createCompleteResult(i));
        }
        
        double score = calculator.calculateQualityScore(results);
        
        // 期望评分：
        // - 数量得分：1.0（10个结果）
        // - 完整性得分：1.0（所有字段完整）
        // - 富文本得分：0.5（50% 有富文本）
        // 总分 = 1.0 * 0.3 + 1.0 * 0.5 + 0.5 * 0.2 = 0.9
        assertEquals(0.9, score, 0.001);
    }
    
    // 辅助方法：创建完整的结果列表
    private List<SearchResult> createCompleteResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(createCompleteResult(i));
        }
        return results;
    }
    
    // 辅助方法：创建包含富文本片段的结果列表
    private List<SearchResult> createResultsWithRichSnippets(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(createResultWithRichSnippet(i));
        }
        return results;
    }
    
    // 辅助方法：创建字段不完整的结果列表
    private List<SearchResult> createIncompleteResults(int count) {
        List<SearchResult> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(new SearchResult(
                "id-" + i,
                null,  // title 缺失
                "https://example.com/" + i,
                null,  // description 缺失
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
    
    // 辅助方法：创建完整的单个结果
    private SearchResult createCompleteResult(int index) {
        return new SearchResult(
            "id-" + index,
            "Title " + index,
            "https://example.com/" + index,
            "Description " + index,
            "example.com",
            index,
            "google",
            false,
            null,
            Instant.now()
        );
    }
    
    // 辅助方法：创建包含富文本片段的单个结果
    private SearchResult createResultWithRichSnippet(int index) {
        Map<String, Object> richSnippet = new HashMap<>();
        richSnippet.put("rating", 4.5);
        richSnippet.put("price", "$99.99");
        
        return new SearchResult(
            "id-" + index,
            "Title " + index,
            "https://example.com/" + index,
            "Description " + index,
            "example.com",
            index,
            "google",
            false,
            richSnippet,
            Instant.now()
        );
    }
}
