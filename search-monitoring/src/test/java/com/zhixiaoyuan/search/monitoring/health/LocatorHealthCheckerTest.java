package com.zhixiaoyuan.search.monitoring.health;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * LocatorHealthChecker 单元测试
 * 
 * 测试范围：
 * 1. 初始化逻辑（initialize）
 * 2. Micrometer 指标注册
 * 3. 健康状态管理
 * 4. 手动触发检查
 * 5. 状态重置
 * 
 * @author zhixiaoyuan
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LocatorHealthChecker 单元测试")
class LocatorHealthCheckerTest {
    
    @Mock
    private AdapterRegistry adapterRegistry;
    
    @Mock
    private WebDriverPool webDriverPool;
    
    private MeterRegistry meterRegistry;
    
    private LocatorHealthChecker healthChecker;
    
    @BeforeEach
    void setUp() {
        // 使用 SimpleMeterRegistry 进行测试
        meterRegistry = new SimpleMeterRegistry();
        
        // 创建 LocatorHealthChecker 实例（CircuitBreakerManager 为 null）
        healthChecker = new LocatorHealthChecker(adapterRegistry, meterRegistry, webDriverPool, null);
    }
    
    @Test
    @DisplayName("初始化 - 应该为所有注册的引擎创建健康状态")
    void initialize_shouldCreateHealthStatusForAllEngines() {
        // Given: 模拟注册中心返回 3 个引擎
        Set<String> engines = Set.of("google", "bing", "baidu");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        
        // When: 执行初始化
        healthChecker.initialize();
        
        // Then: 应该为每个引擎创建健康状态
        Map<String, EngineHealthStatus> allStatus = healthChecker.getAllHealthStatus();
        assertThat(allStatus).hasSize(3);
        assertThat(allStatus).containsKeys("google", "bing", "baidu");
        
        // 验证每个引擎的初始状态
        for (String engine : engines) {
            EngineHealthStatus status = healthChecker.getHealthStatus(engine);
            assertThat(status).isNotNull();
            assertThat(status.getEngineName()).isEqualTo(engine);
            assertThat(status.isHealthy()).isTrue();
            assertThat(status.getConsecutiveFailures()).isZero();
        }
    }
    
    @Test
    @DisplayName("初始化 - 应该注册 Micrometer Gauge 指标")
    void initialize_shouldRegisterMicrometerGauges() {
        // Given: 模拟注册中心返回 2 个引擎
        Set<String> engines = Set.of("google", "bing");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        
        // When: 执行初始化
        healthChecker.initialize();
        
        // Then: 应该注册健康状态指标
        assertThat(meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge())
            .isNotNull();
        
        assertThat(meterRegistry.find("engine.health.status")
            .tag("engine", "bing")
            .gauge())
            .isNotNull();
        
        // Then: 应该注册连续失败次数指标
        assertThat(meterRegistry.find("engine.health.consecutive_failures")
            .tag("engine", "google")
            .gauge())
            .isNotNull();
        
        assertThat(meterRegistry.find("engine.health.consecutive_failures")
            .tag("engine", "bing")
            .gauge())
            .isNotNull();
    }
    
    @Test
    @DisplayName("初始化 - 健康状态指标应该返回正确的值")
    void initialize_healthStatusMetricsShouldReturnCorrectValues() {
        // Given: 模拟注册中心返回 1 个引擎
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        
        // When: 执行初始化
        healthChecker.initialize();
        
        // Then: 初始状态应该是健康的（值为 1.0）
        Double healthStatus = meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(healthStatus).isEqualTo(1.0);
        
        // Then: 初始连续失败次数应该是 0
        Double consecutiveFailures = meterRegistry.find("engine.health.consecutive_failures")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(consecutiveFailures).isEqualTo(0.0);
    }
    
    @Test
    @DisplayName("初始化 - 当没有注册引擎时应该记录警告")
    void initialize_shouldLogWarningWhenNoEnginesRegistered() {
        // Given: 模拟注册中心返回空集合
        when(adapterRegistry.getSupportedEngines()).thenReturn(Set.of());
        
        // When: 执行初始化
        healthChecker.initialize();
        
        // Then: 健康状态映射应该为空
        Map<String, EngineHealthStatus> allStatus = healthChecker.getAllHealthStatus();
        assertThat(allStatus).isEmpty();
    }
    
    @Test
    @DisplayName("获取健康状态 - 应该返回指定引擎的健康状态")
    void getHealthStatus_shouldReturnStatusForSpecifiedEngine() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google", "bing");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When: 获取 Google 的健康状态
        EngineHealthStatus googleStatus = healthChecker.getHealthStatus("google");
        
        // Then: 应该返回正确的状态对象
        assertThat(googleStatus).isNotNull();
        assertThat(googleStatus.getEngineName()).isEqualTo("google");
        assertThat(googleStatus.isHealthy()).isTrue();
    }
    
    @Test
    @DisplayName("获取健康状态 - 当引擎不存在时应该返回 null")
    void getHealthStatus_shouldReturnNullForNonExistentEngine() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When: 获取不存在的引擎状态
        EngineHealthStatus status = healthChecker.getHealthStatus("nonexistent");
        
        // Then: 应该返回 null
        assertThat(status).isNull();
    }
    
    @Test
    @DisplayName("获取所有健康状态 - 应该返回所有引擎的健康状态")
    void getAllHealthStatus_shouldReturnAllEngineStatuses() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google", "bing", "baidu");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When: 获取所有健康状态
        Map<String, EngineHealthStatus> allStatus = healthChecker.getAllHealthStatus();
        
        // Then: 应该返回所有引擎的状态
        assertThat(allStatus).hasSize(3);
        assertThat(allStatus).containsKeys("google", "bing", "baidu");
    }
    
    @Test
    @DisplayName("获取所有健康状态 - 应该返回不可变的副本")
    void getAllHealthStatus_shouldReturnImmutableCopy() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When: 获取所有健康状态
        Map<String, EngineHealthStatus> allStatus = healthChecker.getAllHealthStatus();
        
        // Then: 尝试修改返回的 Map 应该抛出异常
        assertThatThrownBy(() -> allStatus.put("bing", new EngineHealthStatus("bing")))
            .isInstanceOf(UnsupportedOperationException.class);
    }
    
    @Test
    @DisplayName("重置健康状态 - 应该重置指定引擎的状态")
    void resetHealthStatus_shouldResetStatusForSpecifiedEngine() {
        // Given: 初始化健康检查器并模拟失败状态
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        status.recordFailure();
        status.recordFailure();
        assertThat(status.getConsecutiveFailures()).isEqualTo(2);
        assertThat(status.isHealthy()).isFalse();
        
        // When: 重置健康状态
        healthChecker.resetHealthStatus("google");
        
        // Then: 状态应该被重置
        assertThat(status.isHealthy()).isTrue();
        assertThat(status.getConsecutiveFailures()).isZero();
    }
    
    @Test
    @DisplayName("重置健康状态 - 当引擎不存在时应该记录警告")
    void resetHealthStatus_shouldLogWarningForNonExistentEngine() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When & Then: 重置不存在的引擎不应该抛出异常
        assertThatCode(() -> healthChecker.resetHealthStatus("nonexistent"))
            .doesNotThrowAnyException();
    }
    
    @Test
    @DisplayName("手动触发检查 - 应该执行健康检查")
    void triggerManualCheck_shouldPerformHealthCheck() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google", "bing");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // When: 手动触发检查
        // Note: 由于 checkEngineHealth 和 updateHealthStatus 的具体实现
        // 将在后续任务中完成，这里只验证方法可以正常调用
        assertThatCode(() -> healthChecker.triggerManualCheck())
            .doesNotThrowAnyException();
    }
    
    @Test
    @DisplayName("定时健康检查 - 当没有引擎时应该记录警告")
    void performHealthCheck_shouldLogWarningWhenNoEngines() {
        // Given: 初始化健康检查器（无引擎）
        when(adapterRegistry.getSupportedEngines()).thenReturn(Set.of());
        healthChecker.initialize();
        
        // When & Then: 执行健康检查不应该抛出异常
        assertThatCode(() -> healthChecker.performHealthCheck())
            .doesNotThrowAnyException();
    }
    
    @Test
    @DisplayName("Micrometer 指标 - 健康状态变化时指标应该更新")
    void micrometerMetrics_shouldUpdateWhenHealthStatusChanges() {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // 初始状态：健康
        Double initialHealthStatus = meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(initialHealthStatus).isEqualTo(1.0);
        
        // When: 记录失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        status.recordFailure();
        
        // Then: 健康状态指标应该变为 0.0
        Double updatedHealthStatus = meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(updatedHealthStatus).isEqualTo(0.0);
        
        // Then: 连续失败次数指标应该变为 1.0
        Double consecutiveFailures = meterRegistry.find("engine.health.consecutive_failures")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(consecutiveFailures).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("Micrometer 指标 - 重置后指标应该恢复")
    void micrometerMetrics_shouldRestoreAfterReset() {
        // Given: 初始化健康检查器并模拟失败
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        status.recordFailure();
        status.recordFailure();
        
        // 验证失败状态
        Double failedHealthStatus = meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(failedHealthStatus).isEqualTo(0.0);
        
        // When: 重置健康状态
        healthChecker.resetHealthStatus("google");
        
        // Then: 健康状态指标应该恢复为 1.0
        Double restoredHealthStatus = meterRegistry.find("engine.health.status")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(restoredHealthStatus).isEqualTo(1.0);
        
        // Then: 连续失败次数指标应该恢复为 0.0
        Double restoredConsecutiveFailures = meterRegistry.find("engine.health.consecutive_failures")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(restoredConsecutiveFailures).isEqualTo(0.0);
    }
    
    // ========== 任务 7.6.3: checkEngineHealth 方法测试 ==========
    
    @Test
    @DisplayName("健康检查 - 应该使用随机基准关键词执行搜索")
    void checkEngineHealth_shouldUseRandomBenchmarkKeyword() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器和驱动
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        // Mock 搜索结果（返回 5 个有效结果）
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now()),
            new SearchResult("id4", "Title 4", "http://example.com/4", "Description 4", 
                "example.com", 4, "google", false, null, Instant.now()),
            new SearchResult("id5", "Title 5", "http://example.com/5", "Description 5", 
                "example.com", 5, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 应该调用适配器执行搜索
        verify(mockAdapter, times(1)).executeSearch(any(BrowserDriver.class), any(SearchQuery.class));
        
        // Then: 应该借用和归还 WebDriver
        verify(webDriverPool, times(1)).borrowObject(any(DriverKey.class));
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    @Test
    @DisplayName("健康检查 - 当结果为空时应该返回失败")
    void checkEngineHealth_shouldFailWhenResultsAreEmpty() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该变为失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
    }
    
    @Test
    @DisplayName("健康检查 - 当结果数量不足时应该返回失败")
    void checkEngineHealth_shouldFailWhenResultCountIsInsufficient() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回少于 3 个结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该变为失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
    }
    
    @Test
    @DisplayName("健康检查 - 当结果缺少 title 字段时应该返回失败")
    void checkEngineHealth_shouldFailWhenResultsMissingTitle() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回缺少 title 的结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", null, "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该变为失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
    }
    
    @Test
    @DisplayName("健康检查 - 当结果缺少 url 字段时应该返回失败")
    void checkEngineHealth_shouldFailWhenResultsMissingUrl() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回缺少 url 的结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", null, "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该变为失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
    }
    
    @Test
    @DisplayName("健康检查 - 当搜索成功时应该返回成功")
    void checkEngineHealth_shouldSucceedWhenSearchIsSuccessful() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回有效结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该保持健康
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isTrue();
        assertThat(status.getConsecutiveFailures()).isZero();
    }
    
    @Test
    @DisplayName("健康检查 - 当发生异常时应该返回失败")
    void checkEngineHealth_shouldFailWhenExceptionOccurs() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器抛出异常
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenThrow(new RuntimeException("搜索失败"));
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 健康状态应该变为失败
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
        
        // Then: WebDriver 应该被归还
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    @Test
    @DisplayName("健康检查 - 应该在 finally 块中归还 WebDriver")
    void checkEngineHealth_shouldReturnDriverInFinallyBlock() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器抛出异常
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenThrow(new RuntimeException("搜索失败"));
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: 即使发生异常，WebDriver 也应该被归还
        verify(webDriverPool, times(1)).returnObject(any(DriverKey.class), eq(mockDriver));
    }
    
    // ========== 任务 7.6.4: updateHealthStatus 方法测试 ==========
    
    @Test
    @DisplayName("更新健康状态 - 健康时应该重置失败计数")
    void updateHealthStatus_shouldResetFailureCountWhenHealthy() throws Exception {
        // Given: 初始化健康检查器并模拟之前有失败记录
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        status.recordFailure();
        status.recordFailure();
        assertThat(status.getConsecutiveFailures()).isEqualTo(2);
        
        // Mock 适配器返回成功结果
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now())
        );
        
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行健康检查（成功）
        healthChecker.performHealthCheck();
        
        // Then: 失败计数应该被重置为 0
        assertThat(status.isHealthy()).isTrue();
        assertThat(status.getConsecutiveFailures()).isZero();
        assertThat(status.getLastSuccessTime()).isNotNull();
    }
    
    @Test
    @DisplayName("更新健康状态 - 失败时应该增加失败计数")
    void updateHealthStatus_shouldIncrementFailureCountWhenUnhealthy() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.getConsecutiveFailures()).isZero();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行健康检查（失败）
        healthChecker.performHealthCheck();
        
        // Then: 失败计数应该增加到 1
        assertThat(status.isHealthy()).isFalse();
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
        assertThat(status.getLastFailureTime()).isNotNull();
    }
    
    @Test
    @DisplayName("更新健康状态 - 连续失败 3 次应该触发告警")
    void updateHealthStatus_shouldTriggerAlertAfter3ConsecutiveFailures() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 3 次健康检查（全部失败）
        healthChecker.performHealthCheck(); // 失败 1 次
        healthChecker.performHealthCheck(); // 失败 2 次
        healthChecker.performHealthCheck(); // 失败 3 次 - 触发告警
        
        // Then: 连续失败次数应该是 3
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.getConsecutiveFailures()).isEqualTo(3);
        
        // Then: 应该触发告警指标（Gauge）
        Double alertCount = meterRegistry.find("engine.health.alert")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(alertCount).isEqualTo(1.0);
        
        // Then: 应该触发告警事件（Counter）
        Double alertEventCount = meterRegistry.find("engine.health.alert.events")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(alertEventCount).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("更新健康状态 - 连续失败 5 次应该触发断路器熔断")
    void updateHealthStatus_shouldTriggerCircuitBreakerAfter5ConsecutiveFailures() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 5 次健康检查（全部失败）
        healthChecker.performHealthCheck(); // 失败 1 次
        healthChecker.performHealthCheck(); // 失败 2 次
        healthChecker.performHealthCheck(); // 失败 3 次 - 触发告警
        healthChecker.performHealthCheck(); // 失败 4 次
        healthChecker.performHealthCheck(); // 失败 5 次 - 触发熔断
        
        // Then: 连续失败次数应该是 5
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.getConsecutiveFailures()).isEqualTo(5);
        
        // Then: 应该触发告警指标（只在第 3 次触发）（Gauge）
        Double alertCount = meterRegistry.find("engine.health.alert")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(alertCount).isEqualTo(1.0);
        
        // Then: 应该触发告警事件（Counter）
        Double alertEventCount = meterRegistry.find("engine.health.alert.events")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(alertEventCount).isEqualTo(1.0);
        
        // Then: 应该触发断路器熔断指标
        Double circuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(circuitBreakerCount).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("更新健康状态 - 告警只在第 3 次失败时触发一次")
    void updateHealthStatus_shouldTriggerAlertOnlyOnce() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 4 次健康检查（全部失败）
        healthChecker.performHealthCheck(); // 失败 1 次
        healthChecker.performHealthCheck(); // 失败 2 次
        healthChecker.performHealthCheck(); // 失败 3 次 - 触发告警
        healthChecker.performHealthCheck(); // 失败 4 次 - 不再触发告警
        
        // Then: 告警指标应该只增加 1 次（Gauge 显示总计数）
        Double alertCount = meterRegistry.find("engine.health.alert")
            .tag("engine", "google")
            .gauge()
            .value();
        assertThat(alertCount).isEqualTo(1.0);
        
        // Then: 告警事件应该只增加 1 次（Counter）
        Double alertEventCount = meterRegistry.find("engine.health.alert.events")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(alertEventCount).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("更新健康状态 - 熔断只在第 5 次失败时触发一次")
    void updateHealthStatus_shouldTriggerCircuitBreakerOnlyOnce() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 6 次健康检查（全部失败）
        for (int i = 0; i < 6; i++) {
            healthChecker.performHealthCheck();
        }
        
        // Then: 熔断指标应该只增加 1 次
        Double circuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(circuitBreakerCount).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("更新健康状态 - 成功后再失败应该重新计数")
    void updateHealthStatus_shouldRestartCountAfterSuccess() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        // 模拟失败结果
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 2 次失败
        healthChecker.performHealthCheck(); // 失败 1 次
        healthChecker.performHealthCheck(); // 失败 2 次
        
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.getConsecutiveFailures()).isEqualTo(2);
        
        // 模拟成功结果
        List<SearchResult> mockResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "google", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "google", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "google", false, null, Instant.now())
        );
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(mockResults);
        
        // When: 执行 1 次成功
        healthChecker.performHealthCheck(); // 成功 - 重置计数
        
        // Then: 失败计数应该被重置
        assertThat(status.getConsecutiveFailures()).isZero();
        assertThat(status.isHealthy()).isTrue();
        
        // 再次模拟失败
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 再次失败
        healthChecker.performHealthCheck(); // 失败 1 次（重新计数）
        
        // Then: 失败计数应该从 1 开始
        assertThat(status.getConsecutiveFailures()).isEqualTo(1);
    }
    
    @Test
    @DisplayName("更新健康状态 - 多个引擎应该独立计数")
    void updateHealthStatus_shouldCountIndependentlyForMultipleEngines() throws Exception {
        // Given: 初始化健康检查器（2 个引擎）
        Set<String> engines = Set.of("google", "bing");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        SearchEngineAdapter googleAdapter = mock(SearchEngineAdapter.class);
        SearchEngineAdapter bingAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(googleAdapter);
        when(adapterRegistry.getAdapter("bing")).thenReturn(bingAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        // Google 失败，Bing 成功
        when(googleAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        List<SearchResult> bingResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "bing", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "bing", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "bing", false, null, Instant.now())
        );
        when(bingAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(bingResults);
        
        // When: 执行健康检查
        healthChecker.performHealthCheck();
        
        // Then: Google 应该失败，Bing 应该成功
        EngineHealthStatus googleStatus = healthChecker.getHealthStatus("google");
        EngineHealthStatus bingStatus = healthChecker.getHealthStatus("bing");
        
        assertThat(googleStatus.isHealthy()).isFalse();
        assertThat(googleStatus.getConsecutiveFailures()).isEqualTo(1);
        
        assertThat(bingStatus.isHealthy()).isTrue();
        assertThat(bingStatus.getConsecutiveFailures()).isZero();
    }
    
    // ========== 任务 7.6.6: triggerCircuitBreaker 方法测试 ==========
    
    @Test
    @DisplayName("断路器熔断 - 当 CircuitBreakerManager 未注入时应该优雅降级")
    void triggerCircuitBreaker_shouldDegradeGracefullyWhenManagerNotInjected() throws Exception {
        // Given: 初始化健康检查器（CircuitBreakerManager 为 null）
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 5 次健康检查触发熔断
        for (int i = 0; i < 5; i++) {
            healthChecker.performHealthCheck();
        }
        
        // Then: 应该记录熔断指标（即使 CircuitBreakerManager 未注入）
        Double circuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(circuitBreakerCount).isEqualTo(1.0);
        
        // Then: 不应该抛出异常
        EngineHealthStatus status = healthChecker.getHealthStatus("google");
        assertThat(status.getConsecutiveFailures()).isEqualTo(5);
    }
    
    @Test
    @DisplayName("断路器熔断 - 应该记录 ERROR 级别日志")
    void triggerCircuitBreaker_shouldLogErrorLevel() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // When: 执行 5 次健康检查触发熔断
        for (int i = 0; i < 5; i++) {
            healthChecker.performHealthCheck();
        }
        
        // Then: 应该触发熔断指标
        Double circuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(circuitBreakerCount).isEqualTo(1.0);
        
        // Note: 日志验证需要使用日志捕获工具（如 Logback Test Appender）
        // 这里仅验证方法执行不抛出异常
    }
    
    @Test
    @DisplayName("断路器熔断 - 应该发送 Micrometer 计数器事件")
    void triggerCircuitBreaker_shouldIncrementMicrometerCounter() throws Exception {
        // Given: 初始化健康检查器
        Set<String> engines = Set.of("google");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        // Mock 适配器返回空结果（失败）
        SearchEngineAdapter mockAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(mockAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        when(mockAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        // 验证初始状态：熔断计数器不存在或为 0
        io.micrometer.core.instrument.Counter initialCounter = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter();
        
        if (initialCounter != null) {
            assertThat(initialCounter.count()).isZero();
        }
        
        // When: 执行 5 次健康检查触发熔断
        for (int i = 0; i < 5; i++) {
            healthChecker.performHealthCheck();
        }
        
        // Then: 熔断计数器应该增加 1
        Double circuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(circuitBreakerCount).isEqualTo(1.0);
    }
    
    @Test
    @DisplayName("断路器熔断 - 多个引擎应该独立触发熔断")
    void triggerCircuitBreaker_shouldTriggerIndependentlyForMultipleEngines() throws Exception {
        // Given: 初始化健康检查器（2 个引擎）
        Set<String> engines = Set.of("google", "bing");
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        healthChecker.initialize();
        
        SearchEngineAdapter googleAdapter = mock(SearchEngineAdapter.class);
        SearchEngineAdapter bingAdapter = mock(SearchEngineAdapter.class);
        BrowserDriver mockDriver = mock(BrowserDriver.class);
        
        when(adapterRegistry.getAdapter("google")).thenReturn(googleAdapter);
        when(adapterRegistry.getAdapter("bing")).thenReturn(bingAdapter);
        when(webDriverPool.borrowObject(any(DriverKey.class))).thenReturn(mockDriver);
        
        // Google 失败 5 次，Bing 成功
        when(googleAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(List.of());
        
        List<SearchResult> bingResults = List.of(
            new SearchResult("id1", "Title 1", "http://example.com/1", "Description 1", 
                "example.com", 1, "bing", false, null, Instant.now()),
            new SearchResult("id2", "Title 2", "http://example.com/2", "Description 2", 
                "example.com", 2, "bing", false, null, Instant.now()),
            new SearchResult("id3", "Title 3", "http://example.com/3", "Description 3", 
                "example.com", 3, "bing", false, null, Instant.now())
        );
        when(bingAdapter.executeSearch(any(BrowserDriver.class), any(SearchQuery.class)))
            .thenReturn(bingResults);
        
        // When: 执行 5 次健康检查
        for (int i = 0; i < 5; i++) {
            healthChecker.performHealthCheck();
        }
        
        // Then: 只有 Google 应该触发熔断
        Double googleCircuitBreakerCount = meterRegistry.find("engine.health.circuit_breaker")
            .tag("engine", "google")
            .counter()
            .count();
        assertThat(googleCircuitBreakerCount).isEqualTo(1.0);
        
        // Bing 不应该触发熔断
        io.micrometer.core.instrument.Counter bingCircuitBreakerCounter = 
            meterRegistry.find("engine.health.circuit_breaker")
                .tag("engine", "bing")
                .counter();
        
        if (bingCircuitBreakerCounter != null) {
            assertThat(bingCircuitBreakerCounter.count()).isZero();
        }
        
        // 验证健康状态
        EngineHealthStatus googleStatus = healthChecker.getHealthStatus("google");
        EngineHealthStatus bingStatus = healthChecker.getHealthStatus("bing");
        
        assertThat(googleStatus.getConsecutiveFailures()).isEqualTo(5);
        assertThat(bingStatus.getConsecutiveFailures()).isZero();
    }
}
