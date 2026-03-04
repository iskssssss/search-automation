package com.zhixiaoyuan.search.monitoring.metrics;

import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 搜索结果质量计算器
 * 
 * 根据以下因素计算搜索结果质量评分（0.0 - 1.0）：
 * 1. 结果数量（权重 30%）
 * 2. 字段完整性（权重 50%）
 * 3. 富文本片段存在性（权重 20%）
 * 
 * 设计特性 8：可观测性增强 - 业务指标监控
 * 需求: 8.4
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@Component
public class SearchResultQualityCalculator {
    
    private static final Logger logger = LoggerFactory.getLogger(SearchResultQualityCalculator.class);
    
    // 评分权重
    private static final double RESULT_COUNT_WEIGHT = 0.30;
    private static final double COMPLETENESS_WEIGHT = 0.50;
    private static final double RICH_SNIPPET_WEIGHT = 0.20;
    
    // 期望的最小结果数量
    private static final int EXPECTED_MIN_RESULTS = 10;
    
    /**
     * 计算搜索结果质量评分
     * 
     * @param results 搜索结果列表
     * @return 质量评分（0.0 - 1.0），1.0 表示最高质量
     */
    public double calculateQualityScore(List<SearchResult> results) {
        if (results == null || results.isEmpty()) {
            logger.debug("搜索结果为空，质量评分为 0.0");
            return 0.0;
        }
        
        // 1. 计算结果数量得分（0.0 - 1.0）
        double countScore = calculateCountScore(results.size());
        
        // 2. 计算字段完整性得分（0.0 - 1.0）
        double completenessScore = calculateCompletenessScore(results);
        
        // 3. 计算富文本片段得分（0.0 - 1.0）
        double richSnippetScore = calculateRichSnippetScore(results);
        
        // 4. 加权平均
        double totalScore = 
            countScore * RESULT_COUNT_WEIGHT +
            completenessScore * COMPLETENESS_WEIGHT +
            richSnippetScore * RICH_SNIPPET_WEIGHT;
        
        logger.debug("质量评分计算完成: count={}, completeness={}, richSnippet={}, total={}", 
            countScore, completenessScore, richSnippetScore, totalScore);
        
        return totalScore;
    }
    
    /**
     * 计算结果数量得分
     * 
     * 评分规则：
     * - 结果数 >= 10: 1.0
     * - 结果数 < 10: 线性递减（结果数 / 10）
     * 
     * @param resultCount 结果数量
     * @return 数量得分（0.0 - 1.0）
     */
    private double calculateCountScore(int resultCount) {
        if (resultCount >= EXPECTED_MIN_RESULTS) {
            return 1.0;
        }
        return (double) resultCount / EXPECTED_MIN_RESULTS;
    }
    
    /**
     * 计算字段完整性得分
     * 
     * 评分规则：
     * - title 存在且非空：+0.4
     * - url 存在且非空：+0.4（必需字段）
     * - description 存在且非空：+0.2
     * 
     * @param results 搜索结果列表
     * @return 完整性得分（0.0 - 1.0）
     */
    private double calculateCompletenessScore(List<SearchResult> results) {
        if (results.isEmpty()) {
            return 0.0;
        }
        
        double totalScore = 0.0;
        
        for (SearchResult result : results) {
            double resultScore = 0.0;
            
            // 检查 title
            if (isFieldComplete(result.title())) {
                resultScore += 0.4;
            }
            
            // 检查 url（必需字段）
            if (isFieldComplete(result.url())) {
                resultScore += 0.4;
            }
            
            // 检查 description
            if (isFieldComplete(result.description())) {
                resultScore += 0.2;
            }
            
            totalScore += resultScore;
        }
        
        // 返回平均完整性得分
        return totalScore / results.size();
    }
    
    /**
     * 计算富文本片段得分
     * 
     * 评分规则：
     * - 包含富文本片段的结果占比
     * 
     * @param results 搜索结果列表
     * @return 富文本片段得分（0.0 - 1.0）
     */
    private double calculateRichSnippetScore(List<SearchResult> results) {
        if (results.isEmpty()) {
            return 0.0;
        }
        
        long richSnippetCount = results.stream()
            .filter(result -> result.richSnippet() != null && !result.richSnippet().isEmpty())
            .count();
        
        return (double) richSnippetCount / results.size();
    }
    
    /**
     * 检查字段是否完整（非空且有实际内容）
     * 
     * @param field 字段值
     * @return true 如果字段完整
     */
    private boolean isFieldComplete(String field) {
        return field != null && !field.trim().isEmpty();
    }
}
