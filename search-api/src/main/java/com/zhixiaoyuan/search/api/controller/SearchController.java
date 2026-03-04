package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.api.dto.*;
import com.zhixiaoyuan.search.application.orchestrator.SearchOrchestrator;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.monitoring.trace.TraceContext;
import com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 搜索 REST API 控制器
 * 
 * 提供以下端点：
 * 1. POST /api/v1/search - 单次搜索
 * 2. POST /api/v1/search/batch - 批量搜索
 * 3. GET /api/v1/search/engines - 获取支持的搜索引擎列表
 * 4. POST /api/v1/search/engines/{engineName}/version - 切换引擎版本
 * 
 * 模块：search-api
 * 需求：1.1, 5.5
 */
@RestController
@RequestMapping("/api/v1/search")
@Validated
public class SearchController {

    private static final Logger logger = LoggerFactory.getLogger(SearchController.class);

    private final SearchOrchestrator searchOrchestrator;
    private final AdapterRegistry adapterRegistry;

    /**
     * 构造函数
     *
     * @param searchOrchestrator 搜索编排器
     * @param adapterRegistry    适配器注册中心
     */
    public SearchController(
            SearchOrchestrator searchOrchestrator,
            AdapterRegistry adapterRegistry
    ) {
        this.searchOrchestrator = searchOrchestrator;
        this.adapterRegistry = adapterRegistry;
    }

    /**
     * 单次搜索端点
     * <p>
     * POST /api/v1/search
     * <p>
     * 请求示例：
     * {
     * "keyword": "Java 编程",
     * "engine": "google",
     * "max_results": 10,
     * "page": 1,
     * "timeout_seconds": 30,
     * "device_type": "DESKTOP"
     * }
     * <p>
     * 响应示例：
     * {
     * "trace_id": "550e8400-e29b-41d4-a716-446655440000",
     * "keyword": "Java 编程",
     * "engine": "google",
     * "total_results": 10,
     * "page": 1,
     * "results": [...],
     * "execution_time_ms": 2345,
     * "timestamp": "2024-01-15T10:30:00Z",
     * "cached": false
     * }
     *
     * @param request 搜索请求
     * @return 搜索响应
     */
    @PostMapping
    public ResponseEntity<SearchResponse> search(@Valid @RequestBody SearchRequest request) {
        String traceId = TraceContextHolder.getTraceId();

        logger.info("收到搜索请求: traceId={}, keyword={}, engine={}",
                traceId, request.keyword(), request.engine());

        long startTime = System.currentTimeMillis();

        // 转换 DTO 为领域对象
        SearchQuery query = convertToSearchQuery(request);

        // 执行搜索
        List<SearchResult> results = searchOrchestrator.search(
                request.engine(),
                query
        );

        long executionTime = System.currentTimeMillis() - startTime;

        // 构建响应
        SearchResponse response = SearchResponse.success(
                traceId,
                request.keyword(),
                request.engine(),
                results,
                request.page(),
                executionTime,
                false // TODO: 从缓存服务获取是否命中缓存
        );

        logger.info("搜索完成: traceId={}, resultCount={}, executionTimeMs={}",
                traceId, results.size(), executionTime);

        return ResponseEntity.ok(response);
    }

    /**
     * 批量搜索端点
     * <p>
     * POST /api/v1/search/batch
     * <p>
     * 请求示例：
     * {
     * "requests": [
     * {"keyword": "Java", "engine": "google"},
     * {"keyword": "Python", "engine": "bing"}
     * ],
     * "parallel": true,
     * "fail_fast": false
     * }
     * <p>
     * 响应示例：
     * {
     * "trace_id": "550e8400-e29b-41d4-a716-446655440000",
     * "total_requests": 2,
     * "successful_requests": 2,
     * "failed_requests": 0,
     * "results": [...],
     * "errors": {},
     * "execution_time_ms": 3456,
     * "timestamp": "2024-01-15T10:30:00Z"
     * }
     *
     * @param batchRequest 批量搜索请求
     * @return 批量搜索响应
     */
    @PostMapping("/batch")
    public ResponseEntity<BatchSearchResponse> batchSearch(
            @Valid @RequestBody BatchSearchRequest batchRequest
    ) {
        String traceId = TraceContextHolder.getTraceId();

        logger.info("收到批量搜索请求: traceId={}, requestCount={}, parallel={}",
                traceId, batchRequest.requests().size(), batchRequest.parallel());

        long startTime = System.currentTimeMillis();

        List<SearchResponse> results = new ArrayList<>();
        Map<Integer, String> errors = new ConcurrentHashMap<>();

        if (batchRequest.parallel()) {
            // 并行执行
            executeBatchParallel(batchRequest, traceId, results, errors);
        } else {
            // 串行执行
            executeBatchSequential(batchRequest, traceId, results, errors);
        }

        long executionTime = System.currentTimeMillis() - startTime;

        // 构建响应
        BatchSearchResponse response = BatchSearchResponse.create(
                traceId,
                results,
                errors,
                executionTime
        );

        logger.info("批量搜索完成: traceId={}, successCount={}, failCount={}, executionTimeMs={}",
                traceId, results.size(), errors.size(), executionTime);

        return ResponseEntity.ok(response);
    }

    /**
     * 获取支持的搜索引擎列表
     * <p>
     * GET /api/v1/search/engines
     * <p>
     * 响应示例：
     * {
     * "engines": [
     * {
     * "name": "google",
     * "active_version": "2.0",
     * "available_versions": ["1.0", "2.0"]
     * },
     * {
     * "name": "bing",
     * "active_version": "1.0",
     * "available_versions": ["1.0"]
     * }
     * ]
     * }
     *
     * @return 搜索引擎列表
     */
    @GetMapping("/engines")
    public ResponseEntity<Map<String, Object>> getEngines() {
        logger.info("获取支持的搜索引擎列表");

        Set<String> engineNames = adapterRegistry.getSupportedEngines();

        List<Map<String, Object>> engines = engineNames.stream()
                .map(engineName -> {
                    Map<String, Object> engineInfo = new HashMap<>();
                    engineInfo.put("name", engineName);
                    engineInfo.put("active_version", adapterRegistry.getActiveVersion(engineName));
                    engineInfo.put("available_versions", adapterRegistry.getAvailableVersions(engineName));
                    return engineInfo;
                })
                .collect(Collectors.toList());

        Map<String, Object> response = new HashMap<>();
        response.put("engines", engines);
        response.put("total_count", engines.size());

        logger.info("返回搜索引擎列表: count={}", engines.size());

        return ResponseEntity.ok(response);
    }

    /**
     * 切换搜索引擎版本
     * <p>
     * POST /api/v1/search/engines/{engineName}/version
     * <p>
     * 请求示例：
     * {
     * "version": "2.0"
     * }
     * <p>
     * 响应示例：
     * {
     * "engine": "google",
     * "old_version": "1.0",
     * "new_version": "2.0",
     * "message": "版本切换成功"
     * }
     *
     * @param engineName     搜索引擎名称
     * @param versionRequest 版本切换请求
     * @return 切换结果
     */
    @PostMapping("/engines/{engineName}/version")
    public ResponseEntity<Map<String, Object>> switchEngineVersion(
            @PathVariable String engineName,
            @RequestBody Map<String, String> versionRequest
    ) {
        String newVersion = versionRequest.get("version");

        logger.info("切换搜索引擎版本: engine={}, newVersion={}", engineName, newVersion);

        // 获取旧版本
        String oldVersion = adapterRegistry.getActiveVersion(engineName);

        // 切换版本
        adapterRegistry.switchVersion(engineName, newVersion);

        // 构建响应
        Map<String, Object> response = new HashMap<>();
        response.put("engine", engineName);
        response.put("old_version", oldVersion);
        response.put("new_version", newVersion);
        response.put("message", "版本切换成功");

        logger.info("版本切换成功: engine={}, oldVersion={}, newVersion={}",
                engineName, oldVersion, newVersion);

        return ResponseEntity.ok(response);
    }

    /**
     * 并行执行批量搜索
     */
    private void executeBatchParallel(
            BatchSearchRequest batchRequest,
            String traceId,
            List<SearchResponse> results,
            Map<Integer, String> errors
    ) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (int i = 0; i < batchRequest.requests().size(); i++) {
            final int index = i;
            final SearchRequest request = batchRequest.requests().get(i);

            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    // 设置 Trace ID（每个线程需要独立设置）
                    TraceContext.setTraceId(traceId + "-" + index);

                    // 执行搜索
                    SearchQuery query = convertToSearchQuery(request);
                    List<SearchResult> searchResults = searchOrchestrator.search(
                            request.engine(),
                            query
                    );

                    // 构建响应
                    SearchResponse response = SearchResponse.success(
                            traceId + "-" + index,
                            request.keyword(),
                            request.engine(),
                            searchResults,
                            request.page(),
                            0L, // 单个任务的执行时间在批量场景下不单独计算
                            false
                    );

                    synchronized (results) {
                        results.add(response);
                    }

                } catch (Exception e) {
                    logger.error("批量搜索任务失败: index={}, keyword={}, engine={}",
                            index, request.keyword(), request.engine(), e);
                    errors.put(index, e.getMessage());

                    // 如果启用 fail_fast，抛出异常中断其他任务
                    if (batchRequest.failFast()) {
                        throw new RuntimeException(e);
                    }
                } finally {
                    TraceContext.clear();
                }
            });

            futures.add(future);
        }

        // 等待所有任务完成
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
    }

    /**
     * 串行执行批量搜索
     */
    private void executeBatchSequential(
            BatchSearchRequest batchRequest,
            String traceId,
            List<SearchResponse> results,
            Map<Integer, String> errors
    ) {
        for (int i = 0; i < batchRequest.requests().size(); i++) {
            SearchRequest request = batchRequest.requests().get(i);

            try {
                // 设置 Trace ID
                TraceContext.setTraceId(traceId + "-" + i);

                // 执行搜索
                SearchQuery query = convertToSearchQuery(request);
                List<SearchResult> searchResults = searchOrchestrator.search(
                        request.engine(),
                        query
                );

                // 构建响应
                SearchResponse response = SearchResponse.success(
                        traceId + "-" + i,
                        request.keyword(),
                        request.engine(),
                        searchResults,
                        request.page(),
                        0L,
                        false
                );

                results.add(response);

            } catch (Exception e) {
                logger.error("批量搜索任务失败: index={}, keyword={}, engine={}",
                        i, request.keyword(), request.engine(), e);
                errors.put(i, e.getMessage());

                // 如果启用 fail_fast，立即返回
                if (batchRequest.failFast()) {
                    break;
                }
            } finally {
                TraceContext.clear();
            }
        }
    }

    /**
     * 转换 SearchRequest DTO 为 SearchQuery 领域对象
     */
    private SearchQuery convertToSearchQuery(SearchRequest request) {
        return new SearchQuery(
                request.keyword(),
                request.maxResults(),
                request.page(),
                Duration.ofSeconds(request.timeoutSeconds()),
                request.language(),
                request.region(),
                request.timeRange(),
                request.deviceType(),
                request.safeSearch()
        );
    }
}
