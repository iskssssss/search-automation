package com.zhixiaoyuan.search.adapter.registry;

import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * AdapterRegistry 单元测试
 * 
 * 测试场景：
 * 1. 适配器注册和查找
 * 2. 多版本适配器管理
 * 3. 活跃版本切换
 * 4. 异常处理
 * 
 * 模块：search-adapter
 * 需求：5.4, 5.5
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("适配器注册中心测试")
class AdapterRegistryTest {
    
    @Mock
    private SearchEngineAdapter googleAdapterV1;
    
    @Mock
    private SearchEngineAdapter googleAdapterV2;
    
    @Mock
    private SearchEngineAdapter bingAdapter;
    
    private GrayscaleManager grayscaleManager;
    
    private AdapterRegistry registry;
    
    @BeforeEach
    void setUp() {
        grayscaleManager = new GrayscaleManager();
        registry = new AdapterRegistry(grayscaleManager);
        
        // 配置 Mock 适配器（使用 lenient 避免 UnnecessaryStubbingException）
        lenient().when(googleAdapterV1.getName()).thenReturn("google");
        lenient().when(googleAdapterV1.getVersion()).thenReturn("1.0");
        
        lenient().when(googleAdapterV2.getName()).thenReturn("google");
        lenient().when(googleAdapterV2.getVersion()).thenReturn("2.0");
        
        lenient().when(bingAdapter.getName()).thenReturn("bing");
        lenient().when(bingAdapter.getVersion()).thenReturn("1.0");
    }
    
    @Test
    @DisplayName("应该成功注册适配器")
    void shouldRegisterAdapter() {
        // When
        registry.register(googleAdapterV1);
        
        // Then
        assertTrue(registry.isEngineRegistered("google"));
        assertEquals("1.0", registry.getActiveVersion("google"));
    }
    
    @Test
    @DisplayName("应该成功注册多个版本的适配器")
    void shouldRegisterMultipleVersions() {
        // When
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // Then
        assertTrue(registry.isEngineRegistered("google"));
        assertTrue(registry.isVersionAvailable("google", "1.0"));
        assertTrue(registry.isVersionAvailable("google", "2.0"));
        
        Set<String> versions = registry.getAvailableVersions("google");
        assertEquals(2, versions.size());
        assertTrue(versions.contains("1.0"));
        assertTrue(versions.contains("2.0"));
    }
    
    @Test
    @DisplayName("第一个注册的版本应该成为活跃版本")
    void shouldSetFirstVersionAsActive() {
        // When
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // Then
        assertEquals("1.0", registry.getActiveVersion("google"));
    }
    
    @Test
    @DisplayName("应该成功获取活跃版本的适配器")
    void shouldGetActiveAdapter() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // When
        SearchEngineAdapter adapter = registry.getAdapter("google");
        
        // Then
        assertNotNull(adapter);
        assertEquals("google", adapter.getName());
        assertEquals("1.0", adapter.getVersion());
    }
    
    @Test
    @DisplayName("应该成功获取指定版本的适配器")
    void shouldGetSpecificVersionAdapter() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // When
        SearchEngineAdapter adapter = registry.getAdapter("google", "2.0");
        
        // Then
        assertNotNull(adapter);
        assertEquals("google", adapter.getName());
        assertEquals("2.0", adapter.getVersion());
    }
    
    @Test
    @DisplayName("应该成功切换活跃版本")
    void shouldSwitchActiveVersion() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        assertEquals("1.0", registry.getActiveVersion("google"));
        
        // When
        registry.switchVersion("google", "2.0");
        
        // Then
        assertEquals("2.0", registry.getActiveVersion("google"));
    }
    
    @Test
    @DisplayName("获取不存在的引擎应该抛出异常")
    void shouldThrowExceptionForNonExistentEngine() {
        // When & Then
        assertThrows(AdapterNotFoundException.class, () -> {
            registry.getAdapter("nonexistent");
        });
    }
    
    @Test
    @DisplayName("获取不存在的版本应该抛出异常")
    void shouldThrowExceptionForNonExistentVersion() {
        // Given
        registry.register(googleAdapterV1);
        
        // When & Then
        assertThrows(AdapterNotFoundException.class, () -> {
            registry.getAdapter("google", "3.0");
        });
    }
    
    @Test
    @DisplayName("切换到不存在的版本应该抛出异常")
    void shouldThrowExceptionWhenSwitchingToNonExistentVersion() {
        // Given
        registry.register(googleAdapterV1);
        
        // When & Then
        assertThrows(AdapterNotFoundException.class, () -> {
            registry.switchVersion("google", "3.0");
        });
    }
    
    @Test
    @DisplayName("应该返回所有支持的搜索引擎")
    void shouldGetSupportedEngines() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(bingAdapter);
        
        // When
        Set<String> engines = registry.getSupportedEngines();
        
        // Then
        assertEquals(2, engines.size());
        assertTrue(engines.contains("google"));
        assertTrue(engines.contains("bing"));
    }
    
    @Test
    @DisplayName("应该返回指定引擎的所有可用版本")
    void shouldGetAvailableVersions() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // When
        Set<String> versions = registry.getAvailableVersions("google");
        
        // Then
        assertEquals(2, versions.size());
        assertTrue(versions.contains("1.0"));
        assertTrue(versions.contains("2.0"));
    }
    
    @Test
    @DisplayName("应该正确检查引擎是否已注册")
    void shouldCheckEngineRegistration() {
        // Given
        registry.register(googleAdapterV1);
        
        // When & Then
        assertTrue(registry.isEngineRegistered("google"));
        assertFalse(registry.isEngineRegistered("bing"));
    }
    
    @Test
    @DisplayName("应该正确检查版本是否可用")
    void shouldCheckVersionAvailability() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // When & Then
        assertTrue(registry.isVersionAvailable("google", "1.0"));
        assertTrue(registry.isVersionAvailable("google", "2.0"));
        assertFalse(registry.isVersionAvailable("google", "3.0"));
        assertFalse(registry.isVersionAvailable("bing", "1.0"));
    }
    
    @Test
    @DisplayName("应该返回正确的适配器总数")
    void shouldGetTotalAdapterCount() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        registry.register(bingAdapter);
        
        // When
        int count = registry.getTotalAdapterCount();
        
        // Then
        assertEquals(3, count);
    }
    
    @Test
    @DisplayName("应该支持灰度选择版本")
    void shouldSupportGrayscaleVersionSelection() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        
        // 设置灰度配置：100% 流量使用新版本
        GrayscaleConfig config = new GrayscaleConfig("google", "2.0", "1.0", 1.0, true);
        grayscaleManager.setGrayscaleConfig(config);
        
        // When
        SearchEngineAdapter adapter = registry.getAdapter("google");
        
        // Then
        assertNotNull(adapter);
        assertEquals("2.0", adapter.getVersion());
    }
    
    @Test
    @DisplayName("灰度返回null时应该使用活跃版本")
    void shouldFallbackToActiveVersionWhenGrayscaleReturnsNull() {
        // Given
        registry.register(googleAdapterV1);
        registry.register(googleAdapterV2);
        // 不设置灰度配置，grayscaleManager.selectVersion 会返回 null
        
        // When
        SearchEngineAdapter adapter = registry.getAdapter("google");
        
        // Then
        assertNotNull(adapter);
        assertEquals("1.0", adapter.getVersion()); // 第一个注册的版本
    }
}
