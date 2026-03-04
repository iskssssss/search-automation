package com.zhixiaoyuan.search.application.orchestrator;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.application.cache.PredictiveCacheManager;
import com.zhixiaoyuan.search.application.circuitbreaker.CircuitBreakerManager;
import com.zhixiaoyuan.search.application.fallback.FallbackEngineSelector;
import com.zhixiaoyuan.search.application.proxy.ProxyManagementService;
import com.zhixiaoyuan.search.application.ratelimiter.RateLimiterManager;
import com.zhixiaoyuan.search.application.resilience.ResilienceChain;
import com.zhixiaoyuan.search.application.retry.RetryManager;
import com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager;
import com.zhixiaoyuan.search.application.validation.SearchUrlValidator;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver;
import com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolutionResult;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector;
import com.zhixiaoyuan.search.monitoring.metrics.UserBehaviorTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;

/**
 * 搜索编排器（核心编排逻辑）
 * 
 * 职责：
 * 1. 编排整个搜索流程（缓存检查 -> WebDriver 获取 -> 搜索执行 -> 结果处理）
 * 2. 集成重试、断路器、速率限制机制
 * 3. 管理 WebDriver 生命周期（获取和释放）
 * 4. 实现结果去重逻辑
 * 5. 捕获错误上下文（截图、DOM 快照）
 * 
 * 需求：1.1, 2.6, 3.2, 4.1
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class SearchOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(SearchOrchestrator.class);

    private final AdapterRegistry adapterRegistry;
    private final WebDriverPool webDriverPool;
    private final CacheService cacheService;
    private final AdaptiveTimeoutManager adaptiveTimeoutManager;
    private final BusinessMetricsCollector businessMetricsCollector;
    private final UserBehaviorTracker userBehaviorTracker;
    private final CaptchaResolver captchaResolver;
    private final FallbackEngineSelector fallbackEngineSelector;
    private final SearchOrchestratorConfig config;
    
    // 新增：预测性缓存管理服务（简化缓存预测逻辑）
    private final PredictiveCacheManager predictiveCacheManager;
    
    // 新增：URL 验证服务（简化 Robots.txt 验证）
    private final SearchUrlValidator urlValidator;
    
    // 新增：代理管理服务（简化代理池操作）
    private final ProxyManagementService proxyService;
    
    // 弹性机制链（简化复杂的嵌套调用）
    private final ResilienceChain resilienceChain;

    /**
     * 构造函数
     */
    public SearchOrchestrator(
            AdapterRegistry adapterRegistry,
            WebDriverPool webDriverPool,
            CacheService cacheService,
            RetryManager retryManager,
            CircuitBreakerManager circuitBreakerManager,
            RateLimiterManager rateLimiterManager,
            AdaptiveTimeoutManager adaptiveTimeoutManager,
            BusinessMetricsCollector businessMetricsCollector,
            UserBehaviorTracker userBehaviorTracker,
            CaptchaResolver captchaResolver,
            FallbackEngineSelector fallbackEngineSelector,
            SearchOrchestratorConfig config,
            PredictiveCacheManager predictiveCacheManager,
            SearchUrlValidator urlValidator,
            ProxyManagementService proxyService
    ) {
        this.adapterRegistry = adapterRegistry;
        this.webDriverPool = webDriverPool;
        this.cacheService = cacheService;
        this.adaptiveTimeoutManager = adaptiveTimeoutManager;
        this.businessMetricsCollector = businessMetricsCollector;
        this.userBehaviorTracker = userBehaviorTracker;
        this.captchaResolver = captchaResolver;
        this.fallbackEngineSelector = fallbackEngineSelector;
        this.config = config;
        this.predictiveCacheManager = predictiveCacheManager;
        this.urlValidator = urlValidator;
        this.proxyService = proxyService;
        
        // 构建弹性机制链
        this.resilienceChain = ResilienceChain.builder()
                .withRetry(retryManager)
                .withCircuitBreaker(circuitBreakerManager)
                .withRateLimit(rateLimiterManager)
                .build();
    }

    /**
     * 执行搜索（单引擎）
     * <p>
     * 设计特性 7：优雅降级与备用引擎
     * - 主引擎失败时自动切换到备用引擎
     * - 支持多次降级（如果第一个备用引擎也失败）
     * - 记录降级事件并触发告警
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 搜索结果列表
     */
    public List<SearchResult> search(String engineName, SearchQuery query) {

        logger.info("开始搜索: engineName={}, keyword={}",
                engineName, query.keyword());

        // 使用 FallbackEngineSelector 执行带降级的搜索
        return fallbackEngineSelector.executeWithFallback(
                engineName,
                engine -> searchWithEngine(engine, query)
        );
    }

    /**
     * 使用指定引擎执行搜索（内部方法）
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 搜索结果列表
     */
    private List<SearchResult> searchWithEngine(String engineName, SearchQuery query) {

        // 获取自适应超时时长
        java.time.Duration adaptiveTimeout = adaptiveTimeoutManager.getAdaptiveTimeout(engineName);

        // 如果查询中的超时与自适应超时不同，创建新的查询对象
        SearchQuery adjustedQuery = query;
        if (!query.timeout().equals(adaptiveTimeout)) {
            adjustedQuery = new SearchQuery(
                    query.keyword(),
                    query.maxResults(),
                    query.page(),
                    adaptiveTimeout,  // 使用自适应超时
                    query.language(),
                    query.region(),
                    query.timeRange(),
                    query.deviceType(),
                    query.safeSearch()
            );
            logger.info("使用自适应超时: engineName={}, originalTimeout={}, adaptiveTimeout={}",
                    engineName, query.timeout().getSeconds(), adaptiveTimeout.getSeconds());
        }

        logger.info("开始搜索: engineName={}, keyword={}, timeout={}s",
                engineName, adjustedQuery.keyword(), adjustedQuery.timeout().getSeconds());

        // 记录用户行为：关键词、引擎使用、时段
        userBehaviorTracker.recordKeyword(adjustedQuery.keyword());
        userBehaviorTracker.recordEngineUsage(engineName);
        userBehaviorTracker.recordSearchTimePeriod();

        // 记录查询访问（用于预测性缓存）
        predictiveCacheManager.recordQueryAccess(engineName, adjustedQuery.keyword());

        long startTime = System.currentTimeMillis();

        try {
            // 1. 检查缓存
            if (config.isEnableCache()) {
                Optional<List<SearchResult>> cachedResults = checkCache(engineName, adjustedQuery);
                if (cachedResults.isPresent()) {
                    logger.info("缓存命中: engineName={}, resultCount={}",
                            engineName, cachedResults.get().size());
                    return cachedResults.get();
                }
            }

            // 2. 执行搜索（带重试、断路器、速率限制）
            List<SearchResult> results = executeSearchWithResilience(engineName, adjustedQuery);

            // 3. 结果去重
            List<SearchResult> deduplicatedResults = deduplicateResults(results);

            // 4. 记录业务指标
            businessMetricsCollector.recordSearchResults(engineName, deduplicatedResults);
            businessMetricsCollector.recordSearchIntent(adjustedQuery.keyword());

            // 5. 缓存结果
            if (config.isEnableCache() && !deduplicatedResults.isEmpty()) {
                cacheResults(engineName, adjustedQuery, deduplicatedResults);
            }

            long elapsedTime = System.currentTimeMillis() - startTime;

            // 6. 记录响应时间（用于自适应超时计算）
            adaptiveTimeoutManager.recordResponseTime(engineName, elapsedTime);

            logger.info("搜索完成: engineName={}, resultCount={}, elapsedTimeMs={}",
                    engineName, deduplicatedResults.size(), elapsedTime);

            return deduplicatedResults;

        } catch (Exception e) {
            long elapsedTime = System.currentTimeMillis() - startTime;

            // 即使失败也记录响应时间（如果不是超时异常）
            if (!(e instanceof SearchTimeoutException)) {
                adaptiveTimeoutManager.recordResponseTime(engineName, elapsedTime);
            }

            logger.error("搜索失败: engineName={}, elapsedTimeMs={}",
                    engineName, elapsedTime, e);
            throw e;
        }
    }

    /**
     * 执行搜索（带弹性机制：重试、断路器、速率限制）
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 搜索结果列表
     */
    private List<SearchResult> executeSearchWithResilience(String engineName, SearchQuery query) {
        // 使用弹性机制链简化调用
        return resilienceChain.execute(engineName, () -> executeSearchInternal(engineName, query));
    }

    /**
     * 执行搜索（内部实现）
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 搜索结果列表
     */
    private List<SearchResult> executeSearchInternal(String engineName, SearchQuery query) {
        BrowserDriver driver = null;

        try {
            // 1. 获取适配器
            SearchEngineAdapter adapter = adapterRegistry.getAdapter(engineName);
            logger.debug("获取适配器: engineName={}, version={}", adapter.getName(), adapter.getVersion());

            // 2. 从对象池借用 WebDriver
            DriverKey driverKey = DriverKey.from(query.deviceType());
            driver = webDriverPool.borrowObject(driverKey);
            logger.debug("借用 WebDriver: driverKey={}", driverKey);

            // 3. 执行搜索
            List<SearchResult> results = adapter.executeSearch(driver, query);

            // 4. 检测并解决验证码（如果存在）
            CaptchaResolutionResult captchaResult = captchaResolver.detectAndResolve(
                    adapter, driver, engineName
            );

            if (captchaResult != null && captchaResult.isSuccess()) {
                logger.info("验证码已解决: solver={}", captchaResult.getSolver());

                // 验证码解决后，重新执行搜索
                results = adapter.executeSearch(driver, query);

                // 记录验证码解决成功
                userBehaviorTracker.recordFailurePattern(
                        engineName,
                        "captcha_resolved",
                        captchaResult.getSolver()
                );
            }

            logger.debug("[{}] 搜索执行成功: engineName={}, resultCount={}",
                    engineName, results.size());

            return results;

        } catch (CaptchaDetectedException e) {
            // 验证码异常：致命错误，不重试
            userBehaviorTracker.recordFailurePattern(engineName, "captcha", "fatal_error");

            // 记录代理失败（如果使用了代理）
            String currentProxy = getCurrentProxy(driver);
            if (currentProxy != null) {
                proxyService.recordFailure(currentProxy);
                logger.warn("代理因验证码被标记失败: {}", currentProxy);
            }

            throw e;

        } catch (SearchTimeoutException e) {
            // 超时异常：瞬态错误，可重试
            logger.warn("搜索超时: engineName={}, timeoutType={}",
                    engineName, e.getTimeoutType());
            userBehaviorTracker.recordFailurePattern(engineName, "timeout", "transient_error");
            throw e;

        } catch (SearchAutomationException e) {
            // 其他搜索异常
            logger.error("搜索异常: engineName={}, errorCode={}, isTransient={}",
                    engineName, e.getErrorCode(), e.isTransient());
            String context = e.isTransient() ? "transient_error" : "fatal_error";
            userBehaviorTracker.recordFailurePattern(engineName, e.getErrorCode(), context);
            throw e;

        } catch (Exception e) {
            // 未知异常：捕获错误上下文
            logger.error("未知异常: engineName={}", engineName, e);

            // 记录失败模式
            userBehaviorTracker.recordFailurePattern(engineName, "unknown_error", "unexpected");

            // 尝试捕获截图和 DOM 快照
            ErrorContext errorContext = captureErrorContext(driver, engineName, query);

            // 包装为 SearchAutomationException
            throw new SearchAutomationException(
                    "搜索执行失败: " + e.getMessage(),
                    e,
                    "SEARCH_EXECUTION_ERROR",
                    false  // 未知异常默认不重试
            );

        } finally {
            // 5. 归还 WebDriver（确保资源释放）
            if (driver != null) {
                try {
                    DriverKey driverKey = DriverKey.from(query.deviceType());
                    webDriverPool.returnObject(driverKey, driver);
                    logger.debug("归还 WebDriver: driverKey={}", driverKey);

                } catch (Exception e) {
                    logger.error("归还 WebDriver 失败", e);
                }
            }
        }
    }

    /**
     * 检查缓存
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 缓存的搜索结果（如果存在）
     */
    private Optional<List<SearchResult>> checkCache(String engineName, SearchQuery query) {
        String cacheKey = generateCacheKey(engineName, query);

        try {
            // 直接获取，Redis 会自动反序列化为正确的类型
            Optional<List<SearchResult>> cached = cacheService.getList(cacheKey, SearchResult.class);
            return cached;
        } catch (Exception e) {
            logger.warn("缓存读取失败: cacheKey={}", cacheKey, e);
            return Optional.empty();
        }
    }

    /**
     * 缓存结果
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @param results    搜索结果
     */
    private void cacheResults(String engineName, SearchQuery query, List<SearchResult> results) {
        String cacheKey = generateCacheKey(engineName, query);

        try {
            cacheService.put(cacheKey, results, Duration.ofHours(config.getCacheTtlHours()));
            logger.debug("缓存结果: cacheKey={}, resultCount={}", cacheKey, results.size());

        } catch (Exception e) {
            logger.warn("缓存写入失败: cacheKey={}", cacheKey, e);
        }
    }

    /**
     * 生成缓存键
     *
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 缓存键
     */
    private String generateCacheKey(String engineName, SearchQuery query) {
        return cacheService.generateKey(
                "search",
                engineName,
                query.keyword(),
                String.valueOf(query.page()),
                String.valueOf(query.maxResults())
        );
    }

    /**
     * 结果去重（基于 URL）
     * <p>
     * 需求：2.6
     *
     * @param results 原始搜索结果
     * @return 去重后的搜索结果
     */
    private List<SearchResult> deduplicateResults(List<SearchResult> results) {
        if (results == null || results.isEmpty()) {
            return Collections.emptyList();
        }

        // 使用 LinkedHashMap 保持顺序并去重
        Map<String, SearchResult> uniqueResults = new LinkedHashMap<>();

        for (SearchResult result : results) {
            String url = result.url();
            if (url != null && !uniqueResults.containsKey(url)) {
                uniqueResults.put(url, result);
            }
        }

        int duplicateCount = results.size() - uniqueResults.size();
        if (duplicateCount > 0) {
            logger.debug("去重完成: originalCount={}, uniqueCount={}, duplicateCount={}",
                    results.size(), uniqueResults.size(), duplicateCount);
        }

        return new ArrayList<>(uniqueResults.values());
    }

    /**
     * 捕获错误上下文（截图、DOM 快照）
     * <p>
     * 需求：4.1
     *
     * @param driver     BrowserDriver 实例
     * @param engineName 搜索引擎名称
     * @param query      搜索查询
     * @return 错误上下文
     */
    private ErrorContext captureErrorContext(BrowserDriver driver, String engineName, SearchQuery query) {
        ErrorContext context = new ErrorContext();
        context.setEngineName(engineName);
        context.setKeyword(query.keyword());
        context.setTimestamp(System.currentTimeMillis());

        if (driver != null) {
            try {
                // 捕获截图
                byte[] screenshot = driver.takeScreenshot();
                context.setScreenshot(screenshot);
                logger.debug("捕获截图: size={} bytes", screenshot.length);

            } catch (Exception e) {
                logger.warn("捕获截图失败", e);
            }

            try {
                // 捕获 DOM 快照
                String domSnapshot = driver.getPageSource();
                context.setDomSnapshot(domSnapshot);
                logger.debug("捕获 DOM 快照: size={} chars", domSnapshot.length());

            } catch (Exception e) {
                logger.warn("捕获 DOM 快照失败", e);
            }

            try {
                // 捕获当前 URL
                String currentUrl = driver.getCurrentUrl();
                context.setCurrentUrl(currentUrl);

            } catch (Exception e) {
                logger.warn("捕获当前 URL 失败", e);
            }
        }

        return context;
    }

    /**
     * 获取当前使用的代理地址
     *
     * @param driver BrowserDriver 实例
     * @return 代理地址，如果未使用代理则返回 null
     */
    private String getCurrentProxy(BrowserDriver driver) {
        // 这里需要从 driver 的配置中获取代理信息
        // 简化实现：返回 null，实际应该从 WebDriver 的配置中提取
        return null;
    }

    /**
     * 错误上下文（内部类）
     */
    private static class ErrorContext {
        private String engineName;
        private String keyword;
        private String currentUrl;
        private byte[] screenshot;
        private String domSnapshot;
        private long timestamp;

        // Getters and Setters

        public String getEngineName() {
            return engineName;
        }

        public void setEngineName(String engineName) {
            this.engineName = engineName;
        }

        public String getKeyword() {
            return keyword;
        }

        public void setKeyword(String keyword) {
            this.keyword = keyword;
        }

        public String getCurrentUrl() {
            return currentUrl;
        }

        public void setCurrentUrl(String currentUrl) {
            this.currentUrl = currentUrl;
        }

        public byte[] getScreenshot() {
            return screenshot;
        }

        public void setScreenshot(byte[] screenshot) {
            this.screenshot = screenshot;
        }

        public String getDomSnapshot() {
            return domSnapshot;
        }

        public void setDomSnapshot(String domSnapshot) {
            this.domSnapshot = domSnapshot;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }
    }
}
