package com.zhixiaoyuan.search.application.orchestrator;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.application.circuitbreaker.CircuitBreakerManager;
import com.zhixiaoyuan.search.application.fallback.FallbackEngineSelector;
import com.zhixiaoyuan.search.application.ratelimiter.RateLimiterManager;
import com.zhixiaoyuan.search.application.retry.RetryManager;
import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import net.jqwik.api.*;
import net.jqwik.api.lifecycle.BeforeTry;
import org.junit.jupiter.api.Assertions;
import org.mockito.ArgumentCaptor;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 属性测试：WebDriver 资源释放
 * 
 * 属性 12: WebDriver 资源释放
 * 验证需求: 3.2
 * 
 * 验证内容：
 * 1. 无论成功或异常，WebDriver 都被释放
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
class WebDriverResourceReleasePropertyTest {
    
    private SearchOrchestrator searchOrchestrator;
    private WebDriverPool webDriverPool;
    private AdapterRegistry adapterRegistry;
    private CacheService cacheService;
    private RetryManager retryManager;
    private CircuitBreakerManager circuitBreakerManager;
    private RateLimiterManager rateLimiterManager;
    private SearchOrchestratorConfig config;
    
    @BeforeTry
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
        
        // 配置 AdaptiveTimeoutManager 返回默认超时
        when(adaptiveTimeoutManager.getAdaptiveTimeout(anyString()))
            .thenReturn(java.time.Duration.ofSeconds(30));
        
        // 创建配置
        config = new SearchOrchestratorConfig();
        config.setEnableCache(false);  // 禁用缓存以简化测试
        
        // Mock FallbackEngineSelector
        FallbackEngineSelector fallbackEngineSelector = mock(FallbackEngineSelector.class);
        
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
     * 属性 12.1: 成功场景下 WebDriver 被释放
     * 
     * 验证：当搜索成功完成时，WebDriver 被正确归还到对象池
     */
    @Property(tries = 100)
    void webDriverShouldBeReleasedOnSuccess(
            @ForAll String keyword
    ) throws Exception {
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(
                List.of(new SearchResult(
                        "id1",
                        "Title",
                        "https://example.com",
                        "Description",
                        "example.com",
                        1,
                        engineName,
                        false,
                        Collections.emptyMap(),
                        java.time.Instant.now()
                ))
        );
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(adapterRegistry.getAdapter(engineName)).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(cacheService.get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(rateLimiterManager.executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(circuitBreakerManager.executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(retryManager.executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = searchOrchestrator.search(engineName, query);
        
        // 验证：搜索成功
        Assertions.assertFalse(results.isEmpty());
        
        // 验证：WebDriver 被借用
        verify(webDriverPool, times(1)).borrowObject(any(DriverKey.class));
        
        // 验证：WebDriver 被归还
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    /**
     * 属性 12.2: 异常场景下 WebDriver 被释放
     * 
     * 验证：当搜索过程中抛出异常时，WebDriver 仍然被正确归还
     */
    @Property(tries = 100)
    void webDriverShouldBeReleasedOnException(
            @ForAll String keyword
    ) throws Exception {
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter（抛出异常）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenThrow(
                new SearchAutomationException("模拟搜索异常", "SEARCH_ERROR", false)
        );
        
        // Mock 依赖
        when(adapterRegistry.getAdapter(engineName)).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(cacheService.get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(rateLimiterManager.executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(circuitBreakerManager.executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(retryManager.executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索（预期抛出异常）
        try {
            searchOrchestrator.search(engineName, query);
            Assertions.fail("应该抛出异常");
        } catch (SearchAutomationException e) {
            // 预期异常
        }
        
        // 验证：WebDriver 被借用
        verify(webDriverPool, times(1)).borrowObject(any(DriverKey.class));
        
        // 验证：WebDriver 被归还（即使发生异常）
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    /**
     * 属性 12.3: 运行时异常场景下 WebDriver 被释放
     * 
     * 验证：当搜索过程中抛出运行时异常时，WebDriver 仍然被正确归还
     */
    @Property(tries = 100)
    void webDriverShouldBeReleasedOnRuntimeException(
            @ForAll String keyword
    ) throws Exception {
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter（抛出运行时异常）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenThrow(
                new RuntimeException("模拟运行时异常")
        );
        
        // Mock 依赖
        when(adapterRegistry.getAdapter(engineName)).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(cacheService.get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 弹性机制（直接执行操作）
        when(rateLimiterManager.executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(circuitBreakerManager.executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(retryManager.executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索（预期抛出异常）
        try {
            searchOrchestrator.search(engineName, query);
            Assertions.fail("应该抛出异常");
        } catch (SearchAutomationException e) {
            // 预期异常（运行时异常被包装为 SearchAutomationException）
        }
        
        // 验证：WebDriver 被借用
        verify(webDriverPool, times(1)).borrowObject(any(DriverKey.class));
        
        // 验证：WebDriver 被归还（即使发生运行时异常）
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    /**
     * 属性 12.4: 归还失败不影响搜索结果
     * 
     * 验证：即使归还 WebDriver 失败，搜索结果仍然正常返回
     */
    @Property(tries = 50)
    void searchShouldSucceedEvenIfReturnFails(
            @ForAll String keyword
    ) throws Exception {
        // 准备测试数据
        SearchQuery query = new SearchQuery(keyword);
        String engineName = "google";
        
        // Mock BrowserDriver
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        when(mockDriver.getCurrentUrl()).thenReturn("https://www.google.com");
        when(mockDriver.takeScreenshot()).thenReturn(new byte[0]);
        when(mockDriver.getPageSource()).thenReturn("<html></html>");
        
        // Mock SearchEngineAdapter
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        when(mockAdapter.getName()).thenReturn(engineName);
        when(mockAdapter.getVersion()).thenReturn("1.0");
        when(mockAdapter.executeSearch(any(), any())).thenReturn(
                List.of(new SearchResult(
                        "id1",
                        "Title",
                        "https://example.com",
                        "Description",
                        "example.com",
                        1,
                        engineName,
                        false,
                        Collections.emptyMap(),
                        java.time.Instant.now()
                ))
        );
        when(mockAdapter.detectCaptcha(any())).thenReturn(false);
        
        // Mock 依赖
        when(adapterRegistry.getAdapter(engineName)).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(cacheService.get(any(), any())).thenReturn(Optional.empty());
        
        // Mock 归还失败
        doThrow(new RuntimeException("归还失败"))
                .when(webDriverPool).returnObject(any(DriverKey.class), any(BrowserDriver.class));
        
        // Mock 弹性机制（直接执行操作）
        when(rateLimiterManager.executeWithRateLimit(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(circuitBreakerManager.executeWithCircuitBreaker(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        when(retryManager.executeWithRetry(any(String.class), any(java.util.function.Supplier.class)))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(1)).get());
        
        // 执行搜索
        List<SearchResult> results = searchOrchestrator.search(engineName, query);
        
        // 验证：搜索成功（即使归还失败）
        Assertions.assertFalse(results.isEmpty());
        
        // 验证：尝试归还 WebDriver
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
}
