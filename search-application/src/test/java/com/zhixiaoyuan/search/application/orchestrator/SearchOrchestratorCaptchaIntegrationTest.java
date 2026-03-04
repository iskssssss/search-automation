package com.zhixiaoyuan.search.application.orchestrator;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.application.circuitbreaker.CircuitBreakerManager;
import com.zhixiaoyuan.search.application.fallback.FallbackEngineSelector;
import com.zhixiaoyuan.search.application.ratelimiter.RateLimiterManager;
import com.zhixiaoyuan.search.application.retry.RetryManager;
import com.zhixiaoyuan.search.application.timeout.AdaptiveTimeoutManager;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolver;
import com.zhixiaoyuan.search.infrastructure.captcha.CaptchaResolutionResult;
import com.zhixiaoyuan.search.infrastructure.captcha.CaptchaType;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import com.zhixiaoyuan.search.monitoring.metrics.BusinessMetricsCollector;
import com.zhixiaoyuan.search.monitoring.metrics.UserBehaviorTracker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SearchOrchestrator 验证码集成测试
 * 
 * 测试验证码检测和解决功能的集成
 * 
 * @author Search Automation Team
 */
@ExtendWith(MockitoExtension.class)
class SearchOrchestratorCaptchaIntegrationTest {
    
    @Mock
    private AdapterRegistry adapterRegistry;
    
    @Mock
    private WebDriverPool webDriverPool;
    
    @Mock
    private CacheService cacheService;
    
    @Mock
    private RetryManager retryManager;
    
    @Mock
    private CircuitBreakerManager circuitBreakerManager;
    
    @Mock
    private RateLimiterManager rateLimiterManager;
    
    @Mock
    private AdaptiveTimeoutManager adaptiveTimeoutManager;
    
    @Mock
    private BusinessMetricsCollector businessMetricsCollector;
    
    @Mock
    private UserBehaviorTracker userBehaviorTracker;
    
    @Mock
    private CaptchaResolver captchaResolver;
    
    @Mock
    private FallbackEngineSelector fallbackEngineSelector;
    
    @Mock
    private SearchOrchestratorConfig config;
    
    @Mock
    private SearchEngineAdapter adapter;
    
    @Mock
    private BrowserDriver driver;
    
    private SearchOrchestrator orchestrator;
    
    @BeforeEach
    void setUp() {
        // 配置 config mock
        when(config.isEnableCache()).thenReturn(false);
        
        orchestrator = new SearchOrchestrator(
            adapterRegistry,
            webDriverPool,
            cacheService,
            retryManager,
            circuitBreakerManager,
            rateLimiterManager,
            adaptiveTimeoutManager,
            businessMetricsCollector,
            userBehaviorTracker,
            captchaResolver,
            fallbackEngineSelector,
            config
        );
    }
    
    /**
     * 测试：检测到验证码并成功解决
     */
    @Test
    void testCaptchaDetectedAndResolved() throws Exception {
        // Given
        SearchQuery query = new SearchQuery("test");
        String engineName = "google";
        
        // Mock 适配器
        when(adapterRegistry.getAdapter(engineName)).thenReturn(adapter);
        when(adapter.getName()).thenReturn(engineName);
        when(adapter.getVersion()).thenReturn("1.0");
        
        // Mock WebDriver 池
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(driver);
        doNothing().when(webDriverPool).returnObject(any(DriverKey.class), any(BrowserDriver.class));
        
        // Mock 缓存未命中
        when(cacheService.generateKey(anyString(), anyString(), anyString(), anyString(), anyString()))
            .thenReturn("cache-key");
        when(cacheService.get(anyString(), any())).thenReturn(null);
        
        // Mock 第一次搜索执行
        SearchResult mockResult = new SearchResult(
            "1",
            "Test Title",
            "https://example.com",
            "Test Description",
            "example.com",
            1,
            engineName,
            false,
            null,
            java.time.Instant.now()
        );
        when(adapter.executeSearch(driver, query))
            .thenReturn(Collections.emptyList())  // 第一次返回空（因为有验证码）
            .thenReturn(List.of(mockResult));     // 第二次返回结果（验证码解决后）
        
        // Mock 验证码检测
        when(adapter.detectCaptcha(driver))
            .thenReturn(true)   // 第一次检测到验证码
            .thenReturn(false); // 第二次没有验证码
        
        // Mock 页面源代码（用于检测验证码类型）
        when(driver.getPageSource()).thenReturn("<html><div class='g-recaptcha'></div></html>");
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        
        // Mock 验证码解决
        CaptchaResolutionResult resolutionResult = CaptchaResolutionResult.success("manual");
        when(captchaResolver.resolve(eq(driver), eq(engineName), eq(CaptchaType.RECAPTCHA_V2)))
            .thenReturn(resolutionResult);
        
        // Mock 重试和断路器
        when(retryManager.executeWithRetry(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        when(circuitBreakerManager.executeWithCircuitBreaker(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        
        // When
        List<SearchResult> results = orchestrator.search(engineName, query);
        
        // Then
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("Test Title", results.get(0).title());
        
        // 验证验证码解决器被调用
        verify(captchaResolver).resolve(eq(driver), eq(engineName), eq(CaptchaType.RECAPTCHA_V2));
        
        // 验证用户行为追踪器记录了验证码解决成功
        verify(userBehaviorTracker).recordFailurePattern(
            eq(engineName),
            eq("captcha_resolved"),
            eq("manual")
        );
        
        // 验证 WebDriver 被正确归还
        verify(webDriverPool).returnObject(any(DriverKey.class), eq(driver));
    }
    
    /**
     * 测试：检测到验证码但解决失败
     */
    @Test
    void testCaptchaDetectedButResolutionFailed() throws Exception {
        // Given
        SearchQuery query = new SearchQuery("test");
        String engineName = "google";
        
        // Mock 适配器
        when(adapterRegistry.getAdapter(engineName)).thenReturn(adapter);
        when(adapter.getName()).thenReturn(engineName);
        when(adapter.getVersion()).thenReturn("1.0");
        
        // Mock WebDriver 池
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(driver);
        doNothing().when(webDriverPool).returnObject(any(DriverKey.class), any(BrowserDriver.class));
        
        // Mock 缓存未命中
        when(cacheService.generateKey(anyString(), anyString(), anyString(), anyString(), anyString()))
            .thenReturn("cache-key");
        when(cacheService.get(anyString(), any())).thenReturn(null);
        
        // Mock 搜索执行
        when(adapter.executeSearch(driver, query)).thenReturn(Collections.emptyList());
        
        // Mock 验证码检测
        when(adapter.detectCaptcha(driver)).thenReturn(true);
        
        // Mock 页面源代码
        when(driver.getPageSource()).thenReturn("<html><div class='g-recaptcha'></div></html>");
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.takeScreenshot()).thenReturn(new byte[]{1, 2, 3});
        
        // Mock 验证码解决失败
        when(captchaResolver.resolve(eq(driver), eq(engineName), eq(CaptchaType.RECAPTCHA_V2)))
            .thenThrow(new CaptchaDetectedException(engineName, "https://www.google.com/search?q=test"));
        
        // Mock 重试和断路器
        when(retryManager.executeWithRetry(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        when(circuitBreakerManager.executeWithCircuitBreaker(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        
        // When & Then
        assertThrows(CaptchaDetectedException.class, () -> {
            orchestrator.search(engineName, query);
        });
        
        // 验证验证码解决器被调用
        verify(captchaResolver).resolve(eq(driver), eq(engineName), eq(CaptchaType.RECAPTCHA_V2));
        
        // 验证用户行为追踪器记录了验证码失败
        verify(userBehaviorTracker).recordFailurePattern(
            eq(engineName),
            eq("captcha"),
            eq("fatal_error")
        );
        
        // 验证 WebDriver 被正确归还
        verify(webDriverPool).returnObject(any(DriverKey.class), eq(driver));
    }
    
    /**
     * 测试：未检测到验证码，正常执行
     */
    @Test
    void testNoCaptchaDetected() throws Exception {
        // Given
        SearchQuery query = new SearchQuery("test");
        String engineName = "google";
        
        // Mock 适配器
        when(adapterRegistry.getAdapter(engineName)).thenReturn(adapter);
        when(adapter.getName()).thenReturn(engineName);
        when(adapter.getVersion()).thenReturn("1.0");
        
        // Mock WebDriver 池
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(driver);
        doNothing().when(webDriverPool).returnObject(any(DriverKey.class), any(BrowserDriver.class));
        
        // Mock 缓存未命中
        when(cacheService.generateKey(anyString(), anyString(), anyString(), anyString(), anyString()))
            .thenReturn("cache-key");
        when(cacheService.get(anyString(), any())).thenReturn(null);
        
        // Mock 搜索执行
        SearchResult mockResult = new SearchResult(
            "1",
            "Test Title",
            "https://example.com",
            "Test Description",
            "example.com",
            1,
            engineName,
            false,
            null,
            java.time.Instant.now()
        );
        when(adapter.executeSearch(driver, query)).thenReturn(List.of(mockResult));
        
        // Mock 验证码检测（未检测到）
        when(adapter.detectCaptcha(driver)).thenReturn(false);
        
        // Mock 重试和断路器
        when(retryManager.executeWithRetry(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        when(circuitBreakerManager.executeWithCircuitBreaker(anyString(), any(java.util.function.Supplier.class))).thenAnswer(invocation -> {
            return ((java.util.function.Supplier<?>) invocation.getArgument(1)).get();
        });
        
        // When
        List<SearchResult> results = orchestrator.search(engineName, query);
        
        // Then
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("Test Title", results.get(0).title());
        
        // 验证验证码解决器未被调用
        verify(captchaResolver, never()).resolve(any(), any(), any());
        
        // 验证 WebDriver 被正确归还
        verify(webDriverPool).returnObject(any(DriverKey.class), eq(driver));
    }
}
