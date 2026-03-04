package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.monitoring.metrics.UserBehaviorTracker;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户行为统计 REST API 控制器
 * 
 * 提供用户行为统计数据的查询接口：
 * - 热门关键词
 * - 搜索引擎使用统计
 * - 时段分布统计
 * 
 * 设计特性 8：可观测性增强
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@RestController
@RequestMapping("/api/behavior")
public class UserBehaviorController {
    
    private final UserBehaviorTracker userBehaviorTracker;
    
    public UserBehaviorController(UserBehaviorTracker userBehaviorTracker) {
        this.userBehaviorTracker = userBehaviorTracker;
    }
    
    /**
     * 获取热门关键词
     * 
     * GET /api/behavior/keywords/top?limit=10
     * 
     * @param limit 返回前 N 个热门关键词（默认 10）
     * @return 热门关键词列表
     */
    @GetMapping("/keywords/top")
    public ResponseEntity<Map<String, Object>> getTopKeywords(
            @RequestParam(defaultValue = "10") int limit
    ) {
        Map<String, Long> topKeywords = userBehaviorTracker.getTopKeywords(limit);
        
        Map<String, Object> response = new HashMap<>();
        response.put("limit", limit);
        response.put("keywords", topKeywords);
        response.put("total", topKeywords.size());
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取关键词使用频率
     * 
     * GET /api/behavior/keywords/{keyword}/frequency
     * 
     * @param keyword 关键词
     * @return 使用频率
     */
    @GetMapping("/keywords/{keyword}/frequency")
    public ResponseEntity<Map<String, Object>> getKeywordFrequency(
            @PathVariable String keyword
    ) {
        long frequency = userBehaviorTracker.getKeywordFrequency(keyword);
        
        Map<String, Object> response = new HashMap<>();
        response.put("keyword", keyword);
        response.put("frequency", frequency);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取搜索引擎使用统计
     * 
     * GET /api/behavior/engines/usage
     * 
     * @return 搜索引擎使用统计
     */
    @GetMapping("/engines/usage")
    public ResponseEntity<Map<String, Object>> getEngineUsageStats() {
        Map<String, Double> usageStats = userBehaviorTracker.getEngineUsageStats();
        
        // 计算总使用次数
        double totalUsage = usageStats.values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
        
        // 计算使用占比
        Map<String, Double> usagePercentage = new HashMap<>();
        usageStats.forEach((engine, count) -> {
            double percentage = totalUsage > 0 ? (count / totalUsage) * 100 : 0;
            usagePercentage.put(engine, Math.round(percentage * 100.0) / 100.0);
        });
        
        Map<String, Object> response = new HashMap<>();
        response.put("usage_count", usageStats);
        response.put("usage_percentage", usagePercentage);
        response.put("total_usage", totalUsage);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取时段分布统计
     * 
     * GET /api/behavior/time/distribution
     * 
     * @return 时段分布统计（按小时）
     */
    @GetMapping("/time/distribution")
    public ResponseEntity<Map<String, Object>> getHourlyDistribution() {
        Map<Integer, Double> distribution = userBehaviorTracker.getHourlyDistribution();
        
        // 计算总搜索次数
        double totalSearches = distribution.values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
        
        // 找出最繁忙的时段
        Integer peakHour = distribution.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
        
        Map<String, Object> response = new HashMap<>();
        response.put("hourly_distribution", distribution);
        response.put("total_searches", totalSearches);
        response.put("peak_hour", peakHour);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取综合统计信息
     * 
     * GET /api/behavior/summary
     * 
     * @return 综合统计信息
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Map<String, Object> summary = new HashMap<>();
        
        // 热门关键词（前 5）
        summary.put("top_keywords", userBehaviorTracker.getTopKeywords(5));
        
        // 搜索引擎使用统计
        summary.put("engine_usage", userBehaviorTracker.getEngineUsageStats());
        
        // 时段分布
        Map<Integer, Double> distribution = userBehaviorTracker.getHourlyDistribution();
        summary.put("hourly_distribution", distribution);
        
        // 总搜索次数
        double totalSearches = distribution.values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
        summary.put("total_searches", totalSearches);
        
        return ResponseEntity.ok(summary);
    }
    
    /**
     * 清除统计数据（仅用于测试）
     * 
     * DELETE /api/behavior/stats
     * 
     * @return 操作结果
     */
    @DeleteMapping("/stats")
    public ResponseEntity<Map<String, String>> clearStats() {
        userBehaviorTracker.clearStats();
        
        Map<String, String> response = new HashMap<>();
        response.put("message", "统计数据已清除");
        
        return ResponseEntity.ok(response);
    }
}
