package com.zhixiaoyuan.search.application.cache;

import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.infrastructure.cache.PredictiveCacheService;
import com.zhixiaoyuan.search.infrastructure.cache.QueryStatistics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 预测性缓存管理服务
 * 
 * 封装预测性缓存的使用逻辑，提供简化的接口：
 * - 记录查询访问
 * - 获取热门查询
 * - 预加载建议
 * - 手动预热
 * 
 * 简化调用方的使用，将复杂的缓存预测逻辑封装在服务层。
 * 
 * 模块：search-application
 */
@Service
public class PredictiveCacheManager {
    
    private static final Logger logger = LoggerFactory.getLogger(PredictiveCacheManager.class);

    private final PredictiveCacheService predictiveCacheService;

    public PredictiveCacheManager(
            PredictiveCacheService predictiveCacheService
    ) {
        this.predictiveCacheService = predictiveCacheService;
    }
    
    /**
     * 记录查询访问（用于收集查询模式）
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     */
    public void recordQueryAccess(String engineName, SearchQuery query) {
        if (engineName == null || query == null) {
            return;
        }
        
        predictiveCacheService.recordQueryAccess(engineName, query);
        logger.debug("记录查询访问: engine={}, query={}", engineName, query);
    }
    
    /**
     * 获取热门查询列表
     * 
     * @param topN 返回前 N 个热门查询
     * @return 热门查询统计列表
     */
    public List<QueryStatistics> getHotQueries(int topN) {
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(topN);
        logger.debug("获取热门查询: count={}", hotQueries.size());
        return hotQueries;
    }
    
    /**
     * 获取预加载建议列表
     * 
     * @return 需要预加载的查询列表
     */
    public List<QueryStatistics> getPreloadSuggestions() {
        List<QueryStatistics> suggestions = predictiveCacheService.getPreloadSuggestions();
        logger.debug("获取预加载建议: count={}", suggestions.size());
        return suggestions;
    }
    
    /**
     * 手动触发预热
     * 
     * @param engineName 搜索引擎名称
     * @param keyword 关键词
     * @param preloadFunction 预加载函数（执行实际搜索）
     */
    public void preloadQuery(
            String engineName, 
            String keyword,
            Function<SearchQuery, List<SearchResult>> preloadFunction
    ) {
        logger.info("手动预热查询: engine={}, keyword={}", engineName, keyword);
        predictiveCacheService.preloadQuery(engineName, keyword, preloadFunction);
    }
    
    /**
     * 获取统计信息摘要
     * 
     * @return 统计信息
     */
    public Map<String, Object> getStatisticsSummary() {
        return predictiveCacheService.getStatisticsSummary();
    }
    
    /**
     * 清空统计信息
     */
    public void clearStatistics() {
        predictiveCacheService.clearStatistics();
        logger.info("预测性缓存统计信息已清空");
    }

    public int getPreloadTopN() {
        return predictiveCacheService.getPreloadTopN();
    }

    public boolean cacheExists(String cacheKey) {
        return predictiveCacheService.cacheExists(cacheKey);
    }

    public boolean isEnabled() {
        return predictiveCacheService.isEnabled();
    }
}
