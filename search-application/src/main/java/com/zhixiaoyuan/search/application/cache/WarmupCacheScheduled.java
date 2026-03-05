package com.zhixiaoyuan.search.application.cache;

import com.zhixiaoyuan.search.application.orchestrator.SearchOrchestrator;
import com.zhixiaoyuan.search.infrastructure.cache.CacheKeyGenerator;
import com.zhixiaoyuan.search.infrastructure.cache.QueryStatistics;
import lombok.extern.log4j.Log4j2;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @Author 孔胜
 * @Date 2026/3/5 10:00
 * @PackageName com.zhixiaoyuan.search.application.cache
 * @ClassName WarmupCacheScheduled
 * @Description
 * @Version 1.0
 */
@Log4j2
@Component
public class WarmupCacheScheduled {

    private final SearchOrchestrator searchOrchestrator;
    private final PredictiveCacheManager predictiveCacheManager;

    public WarmupCacheScheduled(
            SearchOrchestrator searchOrchestrator,
            PredictiveCacheManager predictiveCacheManager
    ) {
        this.searchOrchestrator = searchOrchestrator;
        this.predictiveCacheManager = predictiveCacheManager;
    }

    /**
     * 预热缓存（定时任务）
     * <p>
     * 每隔 warmupIntervalMinutes 分钟执行一次
     * 识别热门查询并触发预加载
     */
    @Scheduled(
            fixedDelayString = "${search.automation.cache.predictive.warmupIntervalMinutes:30}000",
            initialDelay = 60000 // 启动后1分钟开始
    )
    public void warmupCache() {
        if (!predictiveCacheManager.isEnabled()) {
            log.debug("预测性缓存已禁用，跳过预热");
            return;
        }

        log.info("开始缓存预热任务...");

        try {
            List<QueryStatistics> hotQueries = predictiveCacheManager.getHotQueries(predictiveCacheManager.getPreloadTopN());

            if (hotQueries.isEmpty()) {
                log.info("没有热门查询需要预热");
                return;
            }

            log.info("识别到 {} 个热门查询，准备预热", hotQueries.size());

            int preloadedCount = 0;
            int skippedCount = 0;

            for (QueryStatistics stats : hotQueries) {
                String engine = stats.getEngine();
                String keyword = stats.getKeyword();

                String cacheKey = CacheKeyGenerator.forSearchResult(engine, keyword);
                // 检查缓存是否已存在
                if (predictiveCacheManager.cacheExists(cacheKey)) {
                    log.debug("缓存已存在，跳过预热: engine={}, keyword={}",
                            engine, keyword);
                    skippedCount++;
                    continue;
                }

                // 触发预加载
                predictiveCacheManager.preloadQuery(engine, keyword, searchQuery -> this.searchOrchestrator.search(engine, searchQuery));

                preloadedCount++;
            }

            log.info("缓存预热任务完成: 预热={}, 跳过={}, 总计={}",
                    preloadedCount, skippedCount, hotQueries.size());

        } catch (Exception e) {
            log.error("缓存预热任务失败", e);
        }
    }
}
