package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.application.cache.PredictiveCacheManager;
import com.zhixiaoyuan.search.application.cache.WarmupCacheScheduled;
import com.zhixiaoyuan.search.infrastructure.cache.QueryStatistics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 缓存管理 REST API 控制器
 * 
 * 提供预测性缓存的统计信息和管理接口
 * 
 * 模块：search-api
 * 设计特性 6：性能优化 - 预测性缓存
 */
@RestController
@RequestMapping("/api/v1/cache")
public class CacheManagementController {
    
    private static final Logger logger = LoggerFactory.getLogger(CacheManagementController.class);
    
    private final PredictiveCacheManager predictiveCacheManager;
    private final WarmupCacheScheduled warmupCacheScheduled;

    public CacheManagementController(
            PredictiveCacheManager predictiveCacheManager,
            WarmupCacheScheduled warmupCacheScheduled
    ) {
        this.predictiveCacheManager = predictiveCacheManager;
        this.warmupCacheScheduled = warmupCacheScheduled;
    }
    
    /**
     * 获取缓存统计信息摘要
     * 
     * GET /api/v1/cache/statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        logger.info("获取缓存统计信息");
        Map<String, Object> summary = predictiveCacheManager.getStatisticsSummary();
        return ResponseEntity.ok(summary);
    }
    
    /**
     * 获取热门查询列表
     * 
     * GET /api/v1/cache/hot-queries?topN=20
     */
    @GetMapping("/hot-queries")
    public ResponseEntity<List<QueryStatistics>> getHotQueries(
            @RequestParam(defaultValue = "20") int topN
    ) {
        logger.info("获取热门查询列表: topN={}", topN);
        List<QueryStatistics> hotQueries = predictiveCacheManager.getHotQueries(topN);
        return ResponseEntity.ok(hotQueries);
    }
    
    /**
     * 获取预加载建议列表
     * 
     * GET /api/v1/cache/preload-suggestions
     */
    @GetMapping("/preload-suggestions")
    public ResponseEntity<List<QueryStatistics>> getPreloadSuggestions() {
        logger.info("获取预加载建议列表");
        List<QueryStatistics> suggestions = predictiveCacheManager.getPreloadSuggestions();
        return ResponseEntity.ok(suggestions);
    }
    
    /**
     * 手动触发缓存预热
     * 
     * POST /api/v1/cache/warmup
     */
    @PostMapping("/warmup")
    public ResponseEntity<Map<String, String>> triggerWarmup() {
        logger.info("手动触发缓存预热");
        
        try {
            this.warmupCacheScheduled.warmupCache();
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "缓存预热任务已触发"
            ));
        } catch (Exception e) {
            logger.error("缓存预热失败", e);
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "error",
                    "message", "缓存预热失败: " + e.getMessage()
            ));
        }
    }
    
    /**
     * 清空查询统计信息
     * 
     * DELETE /api/v1/cache/statistics
     */
    @DeleteMapping("/statistics")
    public ResponseEntity<Map<String, String>> clearStatistics() {
        logger.info("清空查询统计信息");
        
        try {
            predictiveCacheManager.clearStatistics();
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "查询统计信息已清空"
            ));
        } catch (Exception e) {
            logger.error("清空统计信息失败", e);
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "error",
                    "message", "清空统计信息失败: " + e.getMessage()
            ));
        }
    }
}
