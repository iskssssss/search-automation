package com.zhixiaoyuan.search.application.orchestrator;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.application.circuitbreaker.CircuitBreakerManager;
import com.zhixiaoyuan.search.application.fallback.FallbackEngineSelector;
import com.zhixiaoyuan.search.application.ratelimiter.RateLimiterManager;
import com.zhixiaoyuan.search.application.retry.RetryManager;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 属性测试：URL 去重
 * 
 * 属性 9: URL 去重
 * 验证需求: 2.6
 * 
 * 验证内容：
 * 1. 重复 URL 被正确去重
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class UrlDeduplicationPropertyTest {
    
    /**
     * 创建测试所需的 SearchOrchestrator 及其依赖
     * 
     * 注意：jqwik 属性测试中 @BeforeEach 只在整个属性测试开始前执行一次，
     * 在收缩(shrinking)阶段不会重新执行，因此需要在每个测试方法内部初始化
     */
    private SearchOrchestratorTestContext createTestContext() {
        WebDriverPool webDriverPool = mock(WebDriverPool.class);
        AdapterRegistry adapterRegistry = mock(AdapterRegistry.class);
        CacheService cacheService = mock(CacheService.class);
        RetryManager retryManager = mock(RetryManager.class);
        CircuitBreakerManager circuitBreakerManager = mock(CircuitBreakerManager.class);
        RateLimiterManager rateLimiterManager = mock(RateLimiterManager.class);
        com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager adaptiveTimeoutManager = 
            mock(com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager.class);
        com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector businessMetricsCollector =
            mock(com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector.class);
        com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver captchaResolver =
            mock(com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver.class);
        FallbackEngineSelector fallbackEngineSelector = mock(FallbackEngineSelector.class);
        
        // 配置 AdaptiveTimeoutManager 返回默认超时
        when(adaptiveTimeoutManager.getAdaptiveTimeout(anyString()))
            .thenReturn(java.time.Duration.ofSeconds(30));
        
        SearchOrchestratorConfig config = new SearchOrchestratorConfig();
        config.setEnableCache(false);
        
        SearchOrchestrator searchOrchestrator = new SearchOrchestrator(
                adapterRegistry,
                webDriverPool,
                cacheService,
                retryManager,
                circuitBreakerManager,
                rateLimiterManager,
                adaptiveTimeoutManager,
                businessMetricsCollector,
                null,  // UserBehaviorTracker 为 null（测试环境）
                captchaResolver,
                fallbackEngineSelector,
                config
        );
        
        return new SearchOrchestratorTestContext(
                searchOrchestrator,
                webDriverPool,
                adapterRegistry,
                cacheService,
                retryManager,
                circuitBreakerManager,
                rateLimiterManager
        );
    }
    
    /**
     * 测试上下文，包含 SearchOrchestrator 及其所有依赖
     */
    private record SearchOrchestratorTestContext(
            SearchOrchestrator searchOrchestrator,
            WebDriverPool webDriverPool,
            AdapterRegistry adapterRegistry,
            CacheService cacheService,
            RetryManager retryManager,
            CircuitBreakerManager circuitBreakerManager,
            RateLimiterManager rateLimiterManager
    ) {}
    
    // 保留这些字段用于非属性测试（如果有的话）
    private SearchOrchestrator searchOrchestrator;
    private WebDriverPool webDriverPool;
    private AdapterRegistry adapterRegistry;
    private CacheService cacheService;
    private RetryManager retryManager;
    private CircuitBreakerManager circuitBreakerManager;
    private RateLimiterManager rateLimiterManager;
    private SearchOrchestratorConfig config;
    
    @BeforeEach
    void setUp() {
        // 创建 Mock 对象
        webDriverPool = mock(WebDriverPool.class);
        adapterRegistry = mock(AdapterRegistry.class);
        cacheService = mock(CacheService.class);
        retryManager = mock(RetryManager.class);
        circuitBreakerManager = mock(CircuitBreakerManager.class);
        rateLimiterManager = mock(RateLimiterManager.class);
        com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager adaptiveTimeoutManager = 
            mock(com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager.class);
        com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector businessMetricsCollector =
            mock(com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector.class);
        com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver captchaResolver =
            mock(com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver.class);
        FallbackEngineSelector fallbackEngineSelector = mock(FallbackEngineSelector.class);
        
        // 配置 AdaptiveTimeoutManager 返回默认超时
        when(adaptiveTimeoutManager.getAdaptiveTimeout(anyString()))
            .thenReturn(java.time.Duration.ofSeconds(30));
        
        // 创建配置
        config = new SearchOrchestratorConfig();
        config.setEnableCache(false);  // 禁用缓存以简化测试
        
        // 创建 SearchOrchestrator
        searchOrchestrator = new SearchOrchestrator(
                adapterRegistry,
                webDriverPool,
                cacheService,
                retryManager,
                circuitBreakerManager,
                rateLimiterManager,
                adaptiveTimeoutManager,
                businessMetricsCollector,
                null,  // UserBehaviorTracker 为 null（测试环境）
                captchaResolver,
                fallbackEngineSelector,
                config
        );
    }
    
    /**
     * 属性 9.1: 重复 URL 被正确去重
     * 
     * 验证：当搜索结果包含重复 URL 时，只保留第一个出现的结果
     */
    @Property(tries = 100)
    void duplicateUrlsShouldBeRemoved(
            @ForAll String keyword,
            @ForAll @IntRange(min = 2, max = 5) int duplicateCount
    ) throws Exception {
        // 创建测试上下文
        SearchOrchestratorTestContext ctx = createTestContext();
        
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        String duplicateUrl = "https://example.com/duplicate";
        
        // 创建包含重复 URL 的搜索结果
        List<SearchResult> resultsWithDuplicates = new ArrayList<>();
        
        // 添加重复的结果
        for (int i = 0; i < duplicateCount; i++) {
            resultsWithDuplicates.add(new SearchResult(
                    "id-" + i,
                    "Title " + i,
                    duplicateUrl,  // 相同的 URL
                    "Description " + i,
                    "example.com",
                    i + 1,
                    engineName,
                    false,
                    Collections.emptyMap(),
                    Instant.now()
            ));
        }
        
        // 添加一些唯一的结果
        resultsWithDuplicates.add(new SearchResult(
                "id-unique-1",
                "Unique Title 1",
                "https://example.com/unique1",
                "Unique Description 1",
                "example.com",
                duplicateCount + 1,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        resultsWithDuplicates.add(new SearchResult(
                "id-unique-2",
                "Unique Title 2",
                "https://example.com/unique2",
                "Unique Description 2",
                "example.com",
                duplicateCount + 2,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(resultsWithDuplicates);
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(ctx.adapterRegistry().getAdapter(engineName)).thenReturn(mockAdapter);
        when(ctx.webDriverPool().borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(ctx.cacheService().get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(ctx.rateLimiterManager().executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.circuitBreakerManager().executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.retryManager().executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = ctx.searchOrchestrator().search(engineName, query);
        
        // 验证：结果数量 = 3（1 个重复 URL + 2 个唯一 URL）
        Assertions.assertEquals(3, results.size());
        
        // 验证：所有 URL 都是唯一的
        Set<String> uniqueUrls = results.stream()
                .map(SearchResult::url)
                .collect(Collectors.toSet());
        Assertions.assertEquals(3, uniqueUrls.size());
        
        // 验证：包含重复 URL（只保留第一个）
        boolean hasDuplicateUrl = results.stream()
                .anyMatch(r -> r.url().equals(duplicateUrl));
        Assertions.assertTrue(hasDuplicateUrl);
        
        // 验证：包含唯一 URL
        boolean hasUnique1 = results.stream()
                .anyMatch(r -> r.url().equals("https://example.com/unique1"));
        boolean hasUnique2 = results.stream()
                .anyMatch(r -> r.url().equals("https://example.com/unique2"));
        Assertions.assertTrue(hasUnique1);
        Assertions.assertTrue(hasUnique2);
    }
    
    /**
     * 属性 9.2: 保持第一个出现的结果
     * 
     * 验证：去重时保留第一个出现的结果，丢弃后续重复的结果
     */
    @Property(tries = 100)
    void firstOccurrenceShouldBeKept(
            @ForAll String keyword
    ) throws Exception {
        // 创建测试上下文
        SearchOrchestratorTestContext ctx = createTestContext();
        
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        String duplicateUrl = "https://example.com/duplicate";
        
        // 创建包含重复 URL 的搜索结果
        List<SearchResult> resultsWithDuplicates = new ArrayList<>();
        
        // 第一个出现的结果（应该被保留）
        SearchResult firstOccurrence = new SearchResult(
                "id-first",
                "First Title",
                duplicateUrl,
                "First Description",
                "example.com",
                1,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        );
        resultsWithDuplicates.add(firstOccurrence);
        
        // 第二个出现的结果（应该被丢弃）
        resultsWithDuplicates.add(new SearchResult(
                "id-second",
                "Second Title",
                duplicateUrl,
                "Second Description",
                "example.com",
                2,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(resultsWithDuplicates);
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(ctx.adapterRegistry().getAdapter(engineName)).thenReturn(mockAdapter);
        when(ctx.webDriverPool().borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(ctx.cacheService().get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(ctx.rateLimiterManager().executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.circuitBreakerManager().executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.retryManager().executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = ctx.searchOrchestrator().search(engineName, query);
        
        // 验证：只有 1 个结果
        Assertions.assertEquals(1, results.size());
        
        // 验证：保留的是第一个出现的结果
        SearchResult keptResult = results.get(0);
        Assertions.assertEquals("id-first", keptResult.id());
        Assertions.assertEquals("First Title", keptResult.title());
        Assertions.assertEquals("First Description", keptResult.description());
    }
    
    /**
     * 属性 9.3: 空结果列表不抛出异常
     * 
     * 验证：当搜索结果为空时，去重逻辑不抛出异常
     */
    @Property(tries = 100)
    void emptyResultsShouldNotThrowException(
            @ForAll String keyword
    ) throws Exception {
        // 创建测试上下文
        SearchOrchestratorTestContext ctx = createTestContext();
        
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter（返回空结果）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(Collections.emptyList());
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(ctx.adapterRegistry().getAdapter(engineName)).thenReturn(mockAdapter);
        when(ctx.webDriverPool().borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(ctx.cacheService().get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(ctx.rateLimiterManager().executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.circuitBreakerManager().executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.retryManager().executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = ctx.searchOrchestrator().search(engineName, query);
        
        // 验证：返回空列表
        Assertions.assertTrue(results.isEmpty());
    }
    
    /**
     * 属性 9.4: null URL 不导致去重失败
     * 
     * 验证：当搜索结果包含 null URL 时，去重逻辑正常工作
     */
    @Property(tries = 100)
    void nullUrlsShouldNotCauseDeduplicationFailure(
            @ForAll String keyword
    ) throws Exception {
        // 创建测试上下文
        SearchOrchestratorTestContext ctx = createTestContext();
        
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // 创建包含 null URL 的搜索结果
        List<SearchResult> resultsWithNullUrls = new ArrayList<>();
        
        // 添加 null URL 的结果
        resultsWithNullUrls.add(new SearchResult(
                "id-null-1",
                "Title with null URL 1",
                null,  // null URL
                "Description 1",
                "example.com",
                1,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        resultsWithNullUrls.add(new SearchResult(
                "id-null-2",
                "Title with null URL 2",
                null,  // null URL
                "Description 2",
                "example.com",
                2,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        // 添加正常的结果
        resultsWithNullUrls.add(new SearchResult(
                "id-valid",
                "Valid Title",
                "https://example.com/valid",
                "Valid Description",
                "example.com",
                3,
                engineName,
                false,
                Collections.emptyMap(),
                Instant.now()
        ));
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(resultsWithNullUrls);
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(ctx.adapterRegistry().getAdapter(engineName)).thenReturn(mockAdapter);
        when(ctx.webDriverPool().borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(ctx.cacheService().get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(ctx.rateLimiterManager().executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.circuitBreakerManager().executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(ctx.retryManager().executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = ctx.searchOrchestrator().search(engineName, query);
        
        // 验证：至少包含有效的结果
        Assertions.assertTrue(results.size() >= 1);
        
        // 验证：包含有效 URL 的结果
        boolean hasValidUrl = results.stream()
                .anyMatch(r -> "https://example.com/valid".equals(r.url()));
        Assertions.assertTrue(hasValidUrl);
    }
}
