package com.zhixiaoyuan.search.adapter.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LocatorConfigLoader 单元测试
 * 
 * 测试内容：
 * 1. YAML 配置文件解析
 * 2. 配置缓存机制
 * 3. 配置热加载
 * 4. 错误处理
 * 
 * 模块：search-adapter
 */
class LocatorConfigLoaderTest {
    
    private LocatorConfigLoader loader;
    
    @TempDir
    Path tempDir;
    
    @BeforeEach
    void setUp() {
        loader = new LocatorConfigLoader();
        ReflectionTestUtils.setField(loader, "configPath", tempDir.toString());
        ReflectionTestUtils.setField(loader, "reloadEnabled", true);
    }
    
    @Test
    void testLoadValidYamlConfig() throws IOException {
        // 创建测试配置文件
        String yamlContent = """
            version: "1.0"
            engine: "google"
            selectors:
              result_container: "div.g"
              title: "h3"
              url: "a[href]"
              description: "div.VwiC3b"
            """;
        
        Path configFile = tempDir.resolve("google-1.0.yaml");
        Files.writeString(configFile, yamlContent);
        
        // 加载配置
        loader.initialize();
        
        // 验证配置已加载
        EngineLocators locators = loader.getLocators("google", "1.0");
        assertNotNull(locators, "配置应该被成功加载");
        assertEquals("1.0", locators.version());
        assertEquals("google", locators.engine());
        assertEquals("div.g", locators.getSelector("result_container"));
        assertEquals("h3", locators.getSelector("title"));
    }
    
    @Test
    void testGetLocatorsWithDefaultVersion() throws IOException {
        // 创建测试配置文件
        String yamlContent = """
            version: "1.0"
            engine: "bing"
            selectors:
              result_container: "li.b_algo"
              title: "h2 a"
            """;
        
        Path configFile = tempDir.resolve("bing-1.0.yaml");
        Files.writeString(configFile, yamlContent);
        
        loader.initialize();
        
        // 测试默认版本获取
        EngineLocators locators = loader.getLocators("bing");
        assertNotNull(locators);
        assertEquals("1.0", locators.version());
        assertEquals("bing", locators.engine());
    }
    
    @Test
    void testGetNonExistentConfig() {
        loader.initialize();
        
        // 获取不存在的配置
        EngineLocators locators = loader.getLocators("nonexistent", "1.0");
        assertNull(locators, "不存在的配置应该返回 null");
    }
    
    @Test
    void testHasLocators() throws IOException {
        // 创建测试配置文件
        String yamlContent = """
            version: "2.0"
            engine: "google"
            selectors:
              result_container: "div[data-sokoban-container]"
            """;
        
        Path configFile = tempDir.resolve("google-2.0.yaml");
        Files.writeString(configFile, yamlContent);
        
        loader.initialize();
        
        // 验证配置存在性检查
        assertTrue(loader.hasLocators("google", "2.0"));
        assertFalse(loader.hasLocators("google", "3.0"));
        assertFalse(loader.hasLocators("yahoo", "1.0"));
    }
    
    @Test
    void testGetAllLocators() throws IOException {
        // 创建多个测试配置文件
        String googleConfig = """
            version: "1.0"
            engine: "google"
            selectors:
              title: "h3"
            """;
        
        String bingConfig = """
            version: "1.0"
            engine: "bing"
            selectors:
              title: "h2 a"
            """;
        
        Files.writeString(tempDir.resolve("google-1.0.yaml"), googleConfig);
        Files.writeString(tempDir.resolve("bing-1.0.yaml"), bingConfig);
        
        loader.initialize();
        
        // 获取所有配置
        Map<String, EngineLocators> allLocators = loader.getAllLocators();
        assertEquals(2, allLocators.size());
        assertTrue(allLocators.containsKey("google-1.0"));
        assertTrue(allLocators.containsKey("bing-1.0"));
    }
    
    @Test
    void testConfigHotReload() throws IOException, InterruptedException {
        // 创建初始配置文件
        String initialConfig = """
            version: "1.0"
            engine: "test"
            selectors:
              title: "h3"
            """;
        
        Path configFile = tempDir.resolve("test-1.0.yaml");
        Files.writeString(configFile, initialConfig);
        
        loader.initialize();
        
        // 验证初始配置
        EngineLocators locators = loader.getLocators("test", "1.0");
        assertEquals("h3", locators.getSelector("title"));
        
        // 等待一小段时间确保文件时间戳不同
        Thread.sleep(1000);
        
        // 修改配置文件
        String updatedConfig = """
            version: "1.0"
            engine: "test"
            selectors:
              title: "h2"
            """;
        
        Files.writeString(configFile, updatedConfig);
        
        // 触发热加载
        loader.reloadConfigs();
        
        // 验证配置已更新
        locators = loader.getLocators("test", "1.0");
        assertEquals("h2", locators.getSelector("title"));
    }
    
    @Test
    void testInvalidYamlFormat() throws IOException {
        // 创建格式错误的配置文件
        String invalidYaml = """
            version: "1.0"
            engine: "invalid"
            # 缺少 selectors 字段
            """;
        
        Path configFile = tempDir.resolve("invalid-1.0.yaml");
        Files.writeString(configFile, invalidYaml);
        
        // 加载配置（应该记录错误但不抛出异常）
        assertDoesNotThrow(() -> loader.initialize());
        
        // 验证配置未被加载
        assertFalse(loader.hasLocators("invalid", "1.0"));
    }
    
    @Test
    void testClearCache() throws IOException {
        // 创建测试配置文件
        String yamlContent = """
            version: "1.0"
            engine: "google"
            selectors:
              title: "h3"
            """;
        
        Path configFile = tempDir.resolve("google-1.0.yaml");
        Files.writeString(configFile, yamlContent);
        
        loader.initialize();
        
        // 验证配置已加载
        assertTrue(loader.hasLocators("google", "1.0"));
        
        // 清空缓存
        loader.clearCache();
        
        // 验证缓存已清空
        assertFalse(loader.hasLocators("google", "1.0"));
        assertEquals(0, loader.getAllLocators().size());
    }
    
    @Test
    void testEngineLocatorsRecord() {
        // 测试 EngineLocators Record 的功能
        Map<String, String> selectors = Map.of(
            "title", "h3",
            "url", "a[href]",
            "description", "div.desc"
        );
        
        EngineLocators locators = new EngineLocators("1.0", "google", selectors);
        
        // 测试基本字段
        assertEquals("1.0", locators.version());
        assertEquals("google", locators.engine());
        
        // 测试 getSelector
        assertEquals("h3", locators.getSelector("title"));
        assertEquals("a[href]", locators.getSelector("url"));
        assertNull(locators.getSelector("nonexistent"));
        
        // 测试 hasSelector
        assertTrue(locators.hasSelector("title"));
        assertTrue(locators.hasSelector("url"));
        assertFalse(locators.hasSelector("nonexistent"));
        
        // 测试 getConfigId
        assertEquals("google-1.0", locators.getConfigId());
    }
    
    @Test
    void testMultipleVersionsOfSameEngine() throws IOException {
        // 创建同一引擎的多个版本配置
        String v1Config = """
            version: "1.0"
            engine: "google"
            selectors:
              title: "h3"
            """;
        
        String v2Config = """
            version: "2.0"
            engine: "google"
            selectors:
              title: "h3.LC20lb"
            """;
        
        Files.writeString(tempDir.resolve("google-1.0.yaml"), v1Config);
        Files.writeString(tempDir.resolve("google-2.0.yaml"), v2Config);
        
        loader.initialize();
        
        // 验证两个版本都被加载
        EngineLocators v1 = loader.getLocators("google", "1.0");
        EngineLocators v2 = loader.getLocators("google", "2.0");
        
        assertNotNull(v1);
        assertNotNull(v2);
        assertEquals("h3", v1.getSelector("title"));
        assertEquals("h3.LC20lb", v2.getSelector("title"));
    }
}
