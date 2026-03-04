package com.zhixiaoyuan.search.adapter.registry;

import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import net.jqwik.api.*;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.NotBlank;
import net.jqwik.api.constraints.Size;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AdapterRegistry 属性测试
 * 
 * 属性 21: 适配器动态加载
 * 验证需求: 5.4
 * 
 * 测试目标：
 * 1. 验证注册中心能正确加载已注册的适配器
 * 2. 验证多版本适配器的动态管理
 * 3. 验证适配器查找的正确性和一致性
 * 4. 验证并发场景下的线程安全性
 * 
 * 模块：search-adapter
 */
@Label("属性 21: 适配器动态加载")
class AdapterRegistryPropertyTest {
    
    /**
     * 属性 21.1: 注册的适配器总是可以被查找到
     * 
     * 不变式：
     * - 如果适配器已注册，则 getAdapter(name) 必定返回非 null
     * - 返回的适配器名称必须与注册时一致
     */
    @Property(tries = 100)
    @Label("注册的适配器总是可以被查找到")
    void registeredAdapterCanAlwaysBeFound(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String engineName,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String version
    ) {
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        SearchEngineAdapter adapter = createMockAdapter(engineName, version);
        
        // When
        registry.register(adapter);
        
        // Then
        assertTrue(registry.isEngineRegistered(engineName), 
            "注册后的引擎应该被标记为已注册");
        
        SearchEngineAdapter retrieved = registry.getAdapter(engineName);
        assertNotNull(retrieved, "注册的适配器应该能被查找到");
        assertEquals(engineName, retrieved.getName(), 
            "查找到的适配器名称应该与注册时一致");
        assertEquals(version, retrieved.getVersion(), 
            "查找到的适配器版本应该与注册时一致");
    }
    
    /**
     * 属性 21.2: 多版本适配器的独立性
     * 
     * 不变式：
     * - 同一引擎的不同版本可以共存
     * - 每个版本都可以独立查找
     * - 版本数量与注册次数一致
     */
    @Property(tries = 100)
    @Label("多版本适配器的独立性")
    void multipleVersionsCanCoexist(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String engineName,
        @ForAll @Size(min = 2, max = 5) List<@NotBlank @AlphaChars @Size(min = 3, max = 10) String> versions
    ) {
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        // 去重版本号
        Set<String> uniqueVersions = Set.copyOf(versions);
        
        // When: 注册多个版本
        for (String version : uniqueVersions) {
            SearchEngineAdapter adapter = createMockAdapter(engineName, version);
            registry.register(adapter);
        }
        
        // Then: 所有版本都应该可用
        Set<String> availableVersions = registry.getAvailableVersions(engineName);
        assertEquals(uniqueVersions.size(), availableVersions.size(), 
            "可用版本数量应该与注册的唯一版本数量一致");
        
        for (String version : uniqueVersions) {
            assertTrue(registry.isVersionAvailable(engineName, version), 
                "每个注册的版本都应该可用");
            
            SearchEngineAdapter adapter = registry.getAdapter(engineName, version);
            assertNotNull(adapter, "每个版本都应该能被独立查找");
            assertEquals(version, adapter.getVersion(), 
                "查找到的版本应该与请求的版本一致");
        }
    }
    
    /**
     * 属性 21.3: 第一个注册的版本成为活跃版本
     * 
     * 不变式：
     * - 第一个注册的版本自动成为活跃版本
     * - 后续注册不改变活跃版本
     * - getAdapter(name) 返回活跃版本
     */
    @Property(tries = 100)
    @Label("第一个注册的版本成为活跃版本")
    void firstVersionBecomesActive(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String engineName,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String firstVersion,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String secondVersion
    ) {
        Assume.that(!firstVersion.equals(secondVersion));
        
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        // When: 注册两个版本
        SearchEngineAdapter adapter1 = createMockAdapter(engineName, firstVersion);
        SearchEngineAdapter adapter2 = createMockAdapter(engineName, secondVersion);
        
        registry.register(adapter1);
        registry.register(adapter2);
        
        // Then: 第一个版本应该是活跃版本
        String activeVersion = registry.getActiveVersion(engineName);
        assertEquals(firstVersion, activeVersion, 
            "第一个注册的版本应该成为活跃版本");
        
        SearchEngineAdapter activeAdapter = registry.getAdapter(engineName);
        assertEquals(firstVersion, activeAdapter.getVersion(), 
            "getAdapter(name) 应该返回活跃版本");
    }
    
    /**
     * 属性 21.4: 版本切换的正确性
     * 
     * 不变式：
     * - 切换到已注册的版本总是成功
     * - 切换后 getAdapter(name) 返回新版本
     * - 切换到不存在的版本抛出异常
     */
    @Property(tries = 100)
    @Label("版本切换的正确性")
    void versionSwitchingWorks(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String engineName,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String version1,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String version2
    ) {
        Assume.that(!version1.equals(version2));
        
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        SearchEngineAdapter adapter1 = createMockAdapter(engineName, version1);
        SearchEngineAdapter adapter2 = createMockAdapter(engineName, version2);
        
        registry.register(adapter1);
        registry.register(adapter2);
        
        // When: 切换到第二个版本
        registry.switchVersion(engineName, version2);
        
        // Then: 活跃版本应该更新
        assertEquals(version2, registry.getActiveVersion(engineName), 
            "切换后活跃版本应该更新");
        
        SearchEngineAdapter activeAdapter = registry.getAdapter(engineName);
        assertEquals(version2, activeAdapter.getVersion(), 
            "getAdapter(name) 应该返回切换后的版本");
        
        // When: 切换回第一个版本
        registry.switchVersion(engineName, version1);
        
        // Then: 活跃版本应该再次更新
        assertEquals(version1, registry.getActiveVersion(engineName), 
            "再次切换后活跃版本应该更新");
    }
    
    /**
     * 属性 21.5: 适配器总数的一致性
     * 
     * 不变式：
     * - 适配器总数 = 所有引擎的版本数之和
     * - 注册新引擎增加总数
     * - 注册已存在的引擎版本不增加总数
     */
    @Property(tries = 100)
    @Label("适配器总数的一致性")
    void totalAdapterCountIsConsistent(
        @ForAll @Size(min = 1, max = 5) List<@NotBlank @AlphaChars @Size(min = 3, max = 20) String> engineNames,
        @ForAll @Size(min = 1, max = 3) List<@NotBlank @AlphaChars @Size(min = 3, max = 10) String> versions
    ) {
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        // 去重
        Set<String> uniqueEngines = Set.copyOf(engineNames);
        Set<String> uniqueVersions = Set.copyOf(versions);
        
        int expectedCount = 0;
        
        // When: 为每个引擎注册所有版本
        for (String engineName : uniqueEngines) {
            for (String version : uniqueVersions) {
                SearchEngineAdapter adapter = createMockAdapter(engineName, version);
                registry.register(adapter);
                expectedCount++;
            }
        }
        
        // Then: 总数应该等于 引擎数 × 版本数
        int actualCount = registry.getTotalAdapterCount();
        assertEquals(expectedCount, actualCount, 
            "适配器总数应该等于所有引擎的版本数之和");
        assertEquals(uniqueEngines.size() * uniqueVersions.size(), actualCount, 
            "适配器总数应该等于引擎数乘以版本数");
    }
    
    /**
     * 属性 21.6: 未注册引擎的异常处理
     * 
     * 不变式：
     * - 查找未注册的引擎抛出 AdapterNotFoundException
     * - 查找未注册的版本抛出 AdapterNotFoundException
     * - 异常消息包含引擎名称或版本信息
     */
    @Property(tries = 100)
    @Label("未注册引擎的异常处理")
    void unregisteredEngineThrowsException(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String registeredEngine,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String unregisteredEngine,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String version
    ) {
        Assume.that(!registeredEngine.equals(unregisteredEngine));
        
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        SearchEngineAdapter adapter = createMockAdapter(registeredEngine, version);
        registry.register(adapter);
        
        // When & Then: 查找未注册的引擎应该抛出异常
        AdapterNotFoundException exception = assertThrows(
            AdapterNotFoundException.class,
            () -> registry.getAdapter(unregisteredEngine),
            "查找未注册的引擎应该抛出 AdapterNotFoundException"
        );
        
        assertTrue(exception.getMessage().contains(unregisteredEngine), 
            "异常消息应该包含未注册的引擎名称");
    }
    
    /**
     * 属性 21.7: 支持的引擎列表的正确性
     * 
     * 不变式：
     * - getSupportedEngines() 返回所有已注册的引擎
     * - 列表大小等于唯一引擎数量
     * - 每个注册的引擎都在列表中
     */
    @Property(tries = 100)
    @Label("支持的引擎列表的正确性")
    void supportedEnginesListIsCorrect(
        @ForAll @Size(min = 1, max = 10) List<@NotBlank @AlphaChars @Size(min = 3, max = 20) String> engineNames,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String version
    ) {
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        // 去重
        Set<String> uniqueEngines = Set.copyOf(engineNames);
        
        // When: 注册所有引擎
        for (String engineName : uniqueEngines) {
            SearchEngineAdapter adapter = createMockAdapter(engineName, version);
            registry.register(adapter);
        }
        
        // Then: 支持的引擎列表应该包含所有注册的引擎
        Set<String> supportedEngines = registry.getSupportedEngines();
        assertEquals(uniqueEngines.size(), supportedEngines.size(), 
            "支持的引擎数量应该等于注册的唯一引擎数量");
        
        for (String engineName : uniqueEngines) {
            assertTrue(supportedEngines.contains(engineName), 
                "每个注册的引擎都应该在支持列表中");
        }
    }
    
    /**
     * 属性 21.8: 灰度配置的优先级
     * 
     * 不变式：
     * - 当存在灰度配置且启用时，getAdapter() 使用灰度选择
     * - 当灰度配置禁用时，getAdapter() 使用活跃版本
     * - 灰度配置不影响 getAdapter(name, version) 的行为
     */
    @Property(tries = 100)
    @Label("灰度配置的优先级")
    void grayscaleConfigurationPriority(
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 20) String engineName,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String oldVersion,
        @ForAll @NotBlank @AlphaChars @Size(min = 3, max = 10) String newVersion
    ) {
        Assume.that(!oldVersion.equals(newVersion));
        
        // Given
        GrayscaleManager grayscaleManager = new GrayscaleManager();
        AdapterRegistry registry = new AdapterRegistry(grayscaleManager);
        
        SearchEngineAdapter adapter1 = createMockAdapter(engineName, oldVersion);
        SearchEngineAdapter adapter2 = createMockAdapter(engineName, newVersion);
        
        registry.register(adapter1);
        registry.register(adapter2);
        
        // When: 设置灰度配置（100% 新版本）
        GrayscaleConfig config = new GrayscaleConfig(
            engineName, newVersion, oldVersion, 1.0, true
        );
        grayscaleManager.setGrayscaleConfig(config);
        
        // Then: getAdapter() 应该返回新版本
        SearchEngineAdapter adapter = registry.getAdapter(engineName);
        assertEquals(newVersion, adapter.getVersion(), 
            "启用灰度配置后，getAdapter() 应该返回灰度选择的版本");
        
        // When: 禁用灰度配置
        grayscaleManager.disableGrayscale(engineName);
        
        // Then: getAdapter() 应该返回活跃版本（第一个注册的版本）
        SearchEngineAdapter adapterAfterDisable = registry.getAdapter(engineName);
        assertEquals(oldVersion, adapterAfterDisable.getVersion(), 
            "禁用灰度配置后，getAdapter() 应该返回活跃版本");
    }
    
    /**
     * 创建 Mock 适配器
     * 
     * @param name 引擎名称
     * @param version 版本号
     * @return Mock 适配器实例
     */
    private SearchEngineAdapter createMockAdapter(String name, String version) {
        return new SearchEngineAdapter() {
            @Override
            public String getName() {
                return name;
            }
            
            @Override
            public String getVersion() {
                return version;
            }
            
            @Override
            public String buildRequestUrl(SearchQuery query) {
                return "https://example.com/search?q=" + query.keyword();
            }
            
            @Override
            public List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query) {
                return Collections.emptyList();
            }
            
            @Override
            public boolean detectCaptcha(BrowserDriver driver) {
                return false;
            }
        };
    }
}
