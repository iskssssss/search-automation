package com.zhixiaoyuan.search.infrastructure.cache;

import com.zhixiaoyuan.search.domain.model.CacheTypedTuple;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 预测性缓存服务
 * 
 * 功能：
 * - 基于历史查询模式预加载热门关键词结果
 * - 使用 Redis ZSet 管理热度排序
 * - 支持缓存预热任务调度
 * - 自动识别热门查询并预加载
 * - 支持分布式环境下的统计信息共享
 * 
 * 设计特性 6：性能优化 - 预测性缓存
 * 
 * 模块：search-infrastructure
 */
@Data
@Service
public class PredictiveCacheService {

    private static final Logger logger = LoggerFactory.getLogger(PredictiveCacheService.class);
    private static final String STATS_KEY_PREFIX = "search:stats";
    private static final String HOT_QUERIES_ZSET = "search:hot_queries";

    private final CacheService cacheService;

    // 配置参数
    @Value("${search.automation.cache.predictive.enabled:true}")
    private boolean enabled;

    @Value("${search.automation.cache.predictive.maxStatisticsSize:1000}")
    private int maxStatisticsSize;

    @Value("${search.automation.cache.predictive.hotQueryThreshold:5}")
    private int hotQueryThreshold;

    @Value("${search.automation.cache.predictive.preloadTopN:20}")
    private int preloadTopN;

    @Value("${search.automation.cache.predictive.warmupIntervalMinutes:30}")
    private int warmupIntervalMinutes;

    @Value("${search.automation.cache.predictive.statisticsTtlDays:7}")
    private int statisticsTtlDays;

    public PredictiveCacheService(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * 记录查询访问
     * <p>
     * 每次执行搜索时调用，用于收集查询模式
     * 使用 Redis 存储统计信息，支持分布式环境
     *
     * @param engine 搜索引擎名称
     * @param query      搜索查询
     */
    public void recordQueryAccess(String engine, SearchQuery query) {
        if (!enabled) {
            return;
        }

        try {
            String statsKey = CacheKeyGenerator.buildStatsKey(engine, query.keyword());
            String queryKey = buildQueryKey(engine, query.keyword());

            // 从 Redis 获取或创建统计信息
            QueryStatistics stats = getOrCreateStatistics(statsKey, engine, query.keyword());

            // 记录访问
            stats.recordAccess();

            // 保存到 Redis
            cacheService.put(statsKey, stats, Duration.ofDays(statisticsTtlDays));

            // 更新热度排序（使用 ZSet）
            double hotScore = stats.getHotScore();
            cacheService.zAdd(HOT_QUERIES_ZSET, queryKey, hotScore);

            // 限制 ZSet 大小（保留前 maxStatisticsSize 个）
            Long size = cacheService.zSize(HOT_QUERIES_ZSET);
            if (size != null && size > maxStatisticsSize) {
                // 移除分数最低的元素
                long toRemove = size - maxStatisticsSize;
                cacheService.zRemoveRange(HOT_QUERIES_ZSET, 0L, toRemove - 1L);
            }

            logger.debug("记录查询访问: engine={}, keyword={}, hotScore={}", engine, query.keyword(), hotScore);

        } catch (Exception e) {
            logger.error("记录查询访问失败: engine={}, keyword={}", engine, query.keyword(), e);
        }
    }

    /**
     * 从 Redis 获取或创建统计信息
     */
    private QueryStatistics getOrCreateStatistics(String statsKey, String engine, String keyword) {
        Optional<QueryStatistics> cached = cacheService.get(statsKey, QueryStatistics.class);

        if (cached.isPresent()) {
            return cached.get();
        }

        logger.debug("创建新的查询统计: engine={}, keyword={}", engine, keyword);
        return new QueryStatistics(engine, keyword);
    }

    /**
     * 获取热门查询列表
     * <p>
     * 从 Redis ZSet 中获取热度最高的查询
     *
     * @param topN 返回前 N 个热门查询
     * @return 热门查询统计列表（按热度分数降序）
     */
    public List<QueryStatistics> getHotQueries(int topN) {
        try {
            // 从 ZSet 获取热度最高的查询（降序）
            Set<CacheTypedTuple<String>> topQueries =
                    cacheService.zReverseRangeWithScores(HOT_QUERIES_ZSET, 0L, (long) topN - 1, String.class);

            if (topQueries == null || topQueries.isEmpty()) {
                return Collections.emptyList();
            }

            List<QueryStatistics> result = new ArrayList<>();

            for (CacheTypedTuple<String> tuple : topQueries) {
                String queryKey = tuple.getValue();
                if (queryKey == null) continue;

                // 解析 engine 和 keyword
                String[] parts = queryKey.split(":", 2);
                if (parts.length != 2) continue;

                String engine = parts[0];
                String keyword = parts[1];
                String statsKey = CacheKeyGenerator.buildStatsKey(engine, keyword);

                // 从 Redis 获取统计信息
                Optional<QueryStatistics> statsOpt = cacheService.get(statsKey, QueryStatistics.class);
                if (statsOpt.isPresent()) {
                    QueryStatistics stats = statsOpt.get();
                    // 过滤访问次数低于阈值的查询
                    if (stats.getAccessCount() >= hotQueryThreshold) {
                        result.add(stats);
                    }
                }
            }

            return result;

        } catch (Exception e) {
            logger.error("获取热门查询失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 获取预加载建议列表
     * <p>
     * 返回需要预加载的查询列表（缓存不存在且热度高）
     *
     * @return 需要预加载的查询统计列表
     */
    public List<QueryStatistics> getPreloadSuggestions() {
        if (!enabled) {
            return Collections.emptyList();
        }

        return getHotQueries(preloadTopN).stream()
                .filter(stats -> {
                    String cacheKey = CacheKeyGenerator.forSearchResult(stats.getEngine(), stats.getKeyword());
                    return !cacheService.exists(cacheKey);
                })
                .collect(Collectors.toList());
    }

    /**
     * 手动触发预热
     *
     * @param engine          搜索引擎
     * @param keyword         关键词
     * @param preloadFunction 预加载函数（执行实际搜索）
     */
    public void preloadQuery(
            String engine,
            String keyword,
            Function<SearchQuery, List<SearchResult>> preloadFunction
    ) {
        if (!enabled) {
            logger.debug("预测性缓存已禁用，跳过预加载");
            return;
        }

        try {
            logger.info("开始预加载查询: engine={}, keyword={}", engine, keyword);

            // 创建搜索查询
            SearchQuery query = new SearchQuery(keyword);

            // 执行搜索
            List<SearchResult> results = preloadFunction.apply(query);

            // 存储到缓存
            String cacheKey = CacheKeyGenerator.forSearchResult(engine, keyword);
            cacheService.put(cacheKey, results, Duration.ofHours(24));

            logger.info("预加载完成: engine={}, keyword={}, results={}",
                    engine, keyword, results.size());

        } catch (Exception e) {
            logger.error("预加载失败: engine={}, keyword={}", engine, keyword, e);
        }
    }

    /**
     * 获取统计信息摘要
     */
    public Map<String, Object> getStatisticsSummary() {
        try {
            Long totalQueries = cacheService.zSize(HOT_QUERIES_ZSET);

            Map<String, Object> summary = new HashMap<>();
            summary.put("enabled", enabled);
            summary.put("totalQueries", totalQueries != null ? totalQueries : 0);
            summary.put("maxStatisticsSize", maxStatisticsSize);
            summary.put("hotQueryThreshold", hotQueryThreshold);
            summary.put("preloadTopN", preloadTopN);

            List<QueryStatistics> hotQueries = getHotQueries(10);
            summary.put("top10HotQueries", hotQueries.stream()
                    .map(stats -> Map.of(
                            "engine", stats.getEngine(),
                            "keyword", stats.getKeyword(),
                            "accessCount", stats.getAccessCount(),
                            "hotScore", stats.getHotScore()
                    ))
                    .collect(Collectors.toList()));

            return summary;

        } catch (Exception e) {
            logger.error("获取统计信息摘要失败", e);
            return Map.of("enabled", enabled, "error", e.getMessage());
        }
    }

    /**
     * 清空统计信息
     */
    public void clearStatistics() {
        try {
            // 清空热门查询 ZSet
            cacheService.delete(HOT_QUERIES_ZSET);

            // 清空所有统计信息
            cacheService.deleteByPattern(STATS_KEY_PREFIX + ":*");

            logger.info("已清空所有查询统计信息");

        } catch (Exception e) {
            logger.error("清空统计信息失败", e);
        }
    }

    /**
     * 构建查询键（用于 ZSet）
     */
    private String buildQueryKey(String engine, String keyword) {
        return engine + ":" + keyword;
    }

    /**
     * 检查缓存是否存在
     */
    public boolean cacheExists(String cacheKey) {
        return cacheService.exists(cacheKey);
    }
}
