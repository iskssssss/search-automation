package com.zhixiaoyuan.search.infrastructure.proxy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ProxyPoolManager 单元测试
 * 
 * 测试代理池管理器的核心功能：
 * - 添加和移除代理
 * - 轮换策略
 * - 失败计数和自动淘汰
 * - 统计信息
 */
@DisplayName("代理池管理器测试")
class ProxyPoolManagerTest {
    
    private ProxyPoolManager manager;
    
    @BeforeEach
    void setUp() {
        // 使用默认配置：最大失败次数 10，失败率阈值 0.5，轮询策略
        manager = new ProxyPoolManager(null);
    }
    
    @Test
    @DisplayName("应该能够添加单个代理")
    void shouldAddSingleProxy() {
        manager.addProxy("192.168.1.1:8080");
        
        assertEquals(1, manager.size());
        assertEquals(1, manager.availableCount());
    }
    
    @Test
    @DisplayName("应该能够批量添加代理")
    void shouldAddMultipleProxies() {
        List<String> proxies = Arrays.asList(
            "192.168.1.1:8080",
            "192.168.1.2:8080",
            "192.168.1.3:8080"
        );
        
        manager.addProxies(proxies);
        
        assertEquals(3, manager.size());
        assertEquals(3, manager.availableCount());
    }
    
    @Test
    @DisplayName("应该忽略空代理地址")
    void shouldIgnoreNullOrEmptyProxy() {
        manager.addProxy(null);
        manager.addProxy("");
        manager.addProxy("   ");
        
        assertEquals(0, manager.size());
    }
    
    @Test
    @DisplayName("轮询策略应该依次返回代理")
    void shouldRotateProxiesInRoundRobinOrder() {
        ProxyPoolManager roundRobinManager = new ProxyPoolManager(
                null,
            10, 0.5, RotationStrategy.ROUND_ROBIN
        );
        
        List<String> proxies = Arrays.asList(
            "proxy1:8080",
            "proxy2:8080",
            "proxy3:8080"
        );
        roundRobinManager.addProxies(proxies);
        
        // 第一轮
        assertEquals("proxy1:8080", roundRobinManager.getNextProxy());
        assertEquals("proxy2:8080", roundRobinManager.getNextProxy());
        assertEquals("proxy3:8080", roundRobinManager.getNextProxy());
        
        // 第二轮（循环）
        assertEquals("proxy1:8080", roundRobinManager.getNextProxy());
        assertEquals("proxy2:8080", roundRobinManager.getNextProxy());
    }
    
    @Test
    @DisplayName("随机策略应该返回不同的代理")
    void shouldReturnRandomProxies() {
        ProxyPoolManager randomManager = new ProxyPoolManager(
            null,
            10, 0.5, RotationStrategy.RANDOM
        );
        
        List<String> proxies = Arrays.asList(
            "proxy1:8080",
            "proxy2:8080",
            "proxy3:8080",
            "proxy4:8080",
            "proxy5:8080"
        );
        randomManager.addProxies(proxies);
        
        Set<String> selectedProxies = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            selectedProxies.add(randomManager.getNextProxy());
        }
        
        // 20 次随机选择应该至少选中 2 个不同的代理
        assertTrue(selectedProxies.size() >= 2);
    }
    
    @Test
    @DisplayName("应该记录代理成功")
    void shouldRecordProxySuccess() {
        String proxy = "192.168.1.1:8080";
        manager.addProxy(proxy);
        
        manager.recordSuccess(proxy);
        manager.recordSuccess(proxy);
        
        ProxyMetadata metadata = manager.getProxyMetadata(proxy);
        assertNotNull(metadata);
        assertEquals(2, metadata.getSuccessCount());
        assertEquals(0, metadata.getFailureCount());
        assertEquals(1.0, metadata.getSuccessRate(), 0.01);
    }
    
    @Test
    @DisplayName("应该记录代理失败")
    void shouldRecordProxyFailure() {
        String proxy = "192.168.1.1:8080";
        manager.addProxy(proxy);
        
        manager.recordFailure(proxy);
        manager.recordFailure(proxy);
        
        ProxyMetadata metadata = manager.getProxyMetadata(proxy);
        assertNotNull(metadata);
        assertEquals(0, metadata.getSuccessCount());
        assertEquals(2, metadata.getFailureCount());
        assertEquals(2, metadata.getConsecutiveFailures());
        assertEquals(1.0, metadata.getFailureRate(), 0.01);
    }
    
    @Test
    @DisplayName("成功应该重置连续失败计数")
    void shouldResetConsecutiveFailuresOnSuccess() {
        String proxy = "192.168.1.1:8080";
        manager.addProxy(proxy);
        
        manager.recordFailure(proxy);
        manager.recordFailure(proxy);
        manager.recordSuccess(proxy);
        
        ProxyMetadata metadata = manager.getProxyMetadata(proxy);
        assertEquals(0, metadata.getConsecutiveFailures());
    }
    
    @Test
    @DisplayName("应该在连续失败超过阈值时淘汰代理")
    void shouldRemoveProxyAfterMaxConsecutiveFailures() {
        ProxyPoolManager strictManager = new ProxyPoolManager(
            null,
            3, 0.5, RotationStrategy.ROUND_ROBIN
        );
        
        String proxy = "192.168.1.1:8080";
        strictManager.addProxy(proxy);
        
        assertEquals(1, strictManager.availableCount());
        
        // 连续失败 3 次
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        
        // 代理应该被淘汰
        assertEquals(0, strictManager.availableCount());
    }
    
    @Test
    @DisplayName("应该在失败率超过阈值时淘汰代理")
    void shouldRemoveProxyWhenFailureRateExceedsThreshold() {
        ProxyPoolManager strictManager = new ProxyPoolManager(
            null,
            100, 0.3, RotationStrategy.ROUND_ROBIN
        );
        
        String proxy = "192.168.1.1:8080";
        strictManager.addProxy(proxy);
        
        // 10 次请求：3 次成功，7 次失败（失败率 70%）
        strictManager.recordSuccess(proxy);
        strictManager.recordSuccess(proxy);
        strictManager.recordSuccess(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        strictManager.recordFailure(proxy);
        
        // 失败率 70% > 阈值 30%，应该被淘汰
        assertEquals(0, strictManager.availableCount());
    }
    
    @Test
    @DisplayName("应该能够手动移除代理")
    void shouldRemoveProxyManually() {
        String proxy = "192.168.1.1:8080";
        manager.addProxy(proxy);
        
        assertEquals(1, manager.size());
        
        manager.removeProxy(proxy);
        
        assertEquals(0, manager.size());
    }
    
    @Test
    @DisplayName("应该返回正确的统计信息")
    void shouldReturnCorrectStatistics() {
        List<String> proxies = Arrays.asList(
            "proxy1:8080",
            "proxy2:8080",
            "proxy3:8080"
        );
        manager.addProxies(proxies);
        
        manager.recordSuccess("proxy1:8080");
        manager.recordSuccess("proxy1:8080");
        manager.recordFailure("proxy2:8080");
        
        ProxyPoolStatistics stats = manager.getStatistics();
        
        assertEquals(3, stats.totalProxies());
        assertEquals(3, stats.availableProxies());
        assertEquals(2, stats.totalSuccess());
        assertEquals(1, stats.totalFailure());
        assertEquals(2.0 / 3.0, stats.overallSuccessRate(), 0.01);
    }
    
    @Test
    @DisplayName("应该能够清空代理池")
    void shouldClearProxyPool() {
        manager.addProxies(Arrays.asList("proxy1:8080", "proxy2:8080"));
        
        assertEquals(2, manager.size());
        
        manager.clear();
        
        assertEquals(0, manager.size());
        assertNull(manager.getNextProxy());
    }
    
    @Test
    @DisplayName("空代理池应该返回 null")
    void shouldReturnNullWhenPoolIsEmpty() {
        assertNull(manager.getNextProxy());
    }
    
    @Test
    @DisplayName("加权策略应该优先选择成功率高的代理")
    void shouldPreferHighSuccessRateProxiesInWeightedStrategy() {
        ProxyPoolManager weightedManager = new ProxyPoolManager(
            null,
            10, 0.5, RotationStrategy.WEIGHTED
        );
        
        // 添加两个代理
        weightedManager.addProxy("good-proxy:8080");
        weightedManager.addProxy("bad-proxy:8080");
        
        // good-proxy: 10 次成功，0 次失败（成功率 100%）
        for (int i = 0; i < 10; i++) {
            weightedManager.recordSuccess("good-proxy:8080");
        }
        
        // bad-proxy: 2 次成功，8 次失败（成功率 20%）
        weightedManager.recordSuccess("bad-proxy:8080");
        weightedManager.recordSuccess("bad-proxy:8080");
        for (int i = 0; i < 8; i++) {
            weightedManager.recordFailure("bad-proxy:8080");
        }
        
        // 多次选择，统计选中次数
        int goodProxyCount = 0;
        int badProxyCount = 0;
        
        for (int i = 0; i < 100; i++) {
            String selected = weightedManager.getNextProxy();
            if ("good-proxy:8080".equals(selected)) {
                goodProxyCount++;
            } else if ("bad-proxy:8080".equals(selected)) {
                badProxyCount++;
            }
        }
        
        // good-proxy 应该被选中更多次
        assertTrue(goodProxyCount > badProxyCount);
    }
}
