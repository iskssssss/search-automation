package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.common.exception.WebDriverAcquisitionException;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BrowserDriverFactory 单元测试
 * 
 * 测试浏览器驱动工厂的各种配置场景
 * 
 * 注意：这些测试需要系统安装对应的浏览器驱动
 * 可以通过系统属性 test.webdriver.enabled=true 启用
 */
class BrowserDriverFactoryTest {
    
    private BrowserDriverFactory factory;
    private StealthScriptInjector stealthInjector;
    
    @BeforeEach
    void setUp() {
        // 只在需要 WebDriver 的测试中初始化 factory
        // 避免 logback 初始化问题影响配置测试
    }
    
    /**
     * 测试创建默认 Chrome 驱动
     */
    @Test
    @EnabledIfSystemProperty(named = "test.webdriver.enabled", matches = "true")
    void testCreateDefaultChromeDriver() {
        // Given
        stealthInjector = new StealthScriptInjector();
        factory = new BrowserDriverFactory(stealthInjector, null);
        
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .browserType(BrowserType.CHROME)
            .headless(true)
            .build();
        
        // When
        BrowserDriver driver = null;
        try {
            driver = factory.createDriver(config);
            
            // Then
            assertNotNull(driver);
            assertEquals(com.zhixiaoyuan.search.common.enums.DriverType.SELENIUM, driver.getDriverType());
        } finally {
            if (driver != null) {
                try {
                    driver.close();
                } catch (Exception e) {
                    // 忽略关闭异常
                }
            }
        }
    }
    
    /**
     * 测试创建带 Stealth 模式的 Chrome 驱动
     */
    @Test
    @EnabledIfSystemProperty(named = "test.webdriver.enabled", matches = "true")
    void testCreateChromeDriverWithStealth() {
        // Given
        stealthInjector = new StealthScriptInjector();
        factory = new BrowserDriverFactory(stealthInjector);
        
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .browserType(BrowserType.CHROME)
            .headless(true)
            .stealthEnabled(true)
            .build();
        
        // When
        BrowserDriver driver = null;
        try {
            driver = factory.createDriver(config);
            
            // Then
            assertNotNull(driver);
            
            // 验证 Stealth 脚本是否生效（通过检查 navigator.webdriver）
            driver.navigate("about:blank");
            Object result = driver.executeScript("return navigator.webdriver;");
            
            // 如果 Stealth 生效，navigator.webdriver 应该是 undefined 或 false
            assertTrue(result == null || Boolean.FALSE.equals(result),
                "Stealth 模式应该隐藏 navigator.webdriver");
            
        } finally {
            if (driver != null) {
                try {
                    driver.close();
                } catch (Exception e) {
                    // 忽略关闭异常
                }
            }
        }
    }
    
    /**
     * 测试创建移动设备模拟的 Chrome 驱动
     */
    @Test
    @EnabledIfSystemProperty(named = "test.webdriver.enabled", matches = "true")
    void testCreateChromeDriverWithMobileEmulation() {
        // Given
        stealthInjector = new StealthScriptInjector();
        factory = new BrowserDriverFactory(stealthInjector);
        
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .browserType(BrowserType.CHROME)
            .headless(true)
            .deviceType(DeviceType.MOBILE)
            .build();
        
        // When
        BrowserDriver driver = null;
        try {
            driver = factory.createDriver(config);
            
            // Then
            assertNotNull(driver);
            
            // 验证 User-Agent 是否为移动设备
            driver.navigate("about:blank");
            String userAgent = (String) driver.executeScript("return navigator.userAgent;");
            
            assertTrue(userAgent.contains("Mobile"),
                "User-Agent 应该包含 'Mobile' 标识");
            
        } finally {
            if (driver != null) {
                try {
                    driver.close();
                } catch (Exception e) {
                    // 忽略关闭异常
                }
            }
        }
    }
    
    /**
     * 测试创建带自定义 User-Agent 的驱动
     */
    @Test
    @EnabledIfSystemProperty(named = "test.webdriver.enabled", matches = "true")
    void testCreateDriverWithCustomUserAgent() {
        // Given
        stealthInjector = new StealthScriptInjector();
        factory = new BrowserDriverFactory(stealthInjector);
        
        String customUserAgent = "CustomBot/1.0";
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .browserType(BrowserType.CHROME)
            .headless(true)
            .userAgent(customUserAgent)
            .build();
        
        // When
        BrowserDriver driver = null;
        try {
            driver = factory.createDriver(config);
            
            // Then
            assertNotNull(driver);
            
            driver.navigate("about:blank");
            String actualUserAgent = (String) driver.executeScript("return navigator.userAgent;");
            
            assertEquals(customUserAgent, actualUserAgent,
                "User-Agent 应该与配置的自定义值一致");
            
        } finally {
            if (driver != null) {
                try {
                    driver.close();
                } catch (Exception e) {
                    // 忽略关闭异常
                }
            }
        }
    }
    
    /**
     * 测试配置对象的构建器模式
     */
    @Test
    void testBrowserDriverConfigBuilder() {
        // When
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .browserType(BrowserType.FIREFOX)
            .headless(true)
            .stealthEnabled(false)
            .deviceType(DeviceType.TABLET)
            .userAgent("TestAgent/1.0")
            .windowSize(1024, 768)
            .proxy("proxy.example.com", 8080)
            .proxyAuth("user", "pass")
            .userDataDir("/tmp/user-data")
            .pageLoadTimeout(60)
            .scriptTimeout(30)
            .implicitWaitTimeout(15)
            .build();
        
        // Then
        assertEquals(BrowserType.FIREFOX, config.getBrowserType());
        assertTrue(config.isHeadless());
        assertFalse(config.isStealthEnabled());
        assertEquals(DeviceType.TABLET, config.getDeviceType());
        assertEquals("TestAgent/1.0", config.getUserAgent());
        assertEquals(1024, config.getWindowWidth());
        assertEquals(768, config.getWindowHeight());
        assertEquals("proxy.example.com", config.getProxyHost());
        assertEquals(8080, config.getProxyPort());
        assertEquals("user", config.getProxyUsername());
        assertEquals("pass", config.getProxyPassword());
        assertEquals("/tmp/user-data", config.getUserDataDir());
        assertEquals(60, config.getPageLoadTimeout());
        assertEquals(30, config.getScriptTimeout());
        assertEquals(15, config.getImplicitWaitTimeout());
    }
    
    /**
     * 测试代理配置检查方法
     */
    @Test
    void testProxyConfigurationChecks() {
        // 无代理配置
        BrowserDriverConfig config1 = BrowserDriverConfig.builder().build();
        assertFalse(config1.hasProxy());
        assertFalse(config1.hasProxyAuth());
        assertNull(config1.getFullProxyAddress());
        
        // 有代理但无认证
        BrowserDriverConfig config2 = BrowserDriverConfig.builder()
            .proxy("proxy.example.com", 8080)
            .build();
        assertTrue(config2.hasProxy());
        assertFalse(config2.hasProxyAuth());
        assertEquals("proxy.example.com:8080", config2.getFullProxyAddress());
        
        // 有代理和认证
        BrowserDriverConfig config3 = BrowserDriverConfig.builder()
            .proxy("proxy.example.com", 8080)
            .proxyAuth("user", "pass")
            .build();
        assertTrue(config3.hasProxy());
        assertTrue(config3.hasProxyAuth());
        assertEquals("proxy.example.com:8080", config3.getFullProxyAddress());
    }
    
    /**
     * 测试设备类型的默认值
     */
    @Test
    void testDeviceTypeDefaults() {
        // Desktop 默认值
        BrowserDriverConfig desktopConfig = BrowserDriverConfig.builder()
            .deviceType(DeviceType.DESKTOP)
            .build();
        assertEquals(1920, desktopConfig.getWindowWidth());
        assertEquals(1080, desktopConfig.getWindowHeight());
        assertTrue(desktopConfig.getUserAgent().contains("Windows"));
        
        // Mobile 默认值
        BrowserDriverConfig mobileConfig = BrowserDriverConfig.builder()
            .deviceType(DeviceType.MOBILE)
            .build();
        assertEquals(375, mobileConfig.getWindowWidth());
        assertEquals(812, mobileConfig.getWindowHeight());
        assertTrue(mobileConfig.getUserAgent().contains("Mobile"));
        
        // Tablet 默认值
        BrowserDriverConfig tabletConfig = BrowserDriverConfig.builder()
            .deviceType(DeviceType.TABLET)
            .build();
        assertEquals(768, tabletConfig.getWindowWidth());
        assertEquals(1024, tabletConfig.getWindowHeight());
        assertTrue(tabletConfig.getUserAgent().contains("iPad"));
    }
    
    /**
     * 测试自定义窗口大小覆盖设备默认值
     */
    @Test
    void testCustomWindowSizeOverridesDeviceDefaults() {
        // Given
        BrowserDriverConfig config = BrowserDriverConfig.builder()
            .deviceType(DeviceType.DESKTOP) // 默认 1920x1080
            .windowSize(1280, 720) // 自定义大小
            .build();
        
        // Then
        assertEquals(1280, config.getWindowWidth());
        assertEquals(720, config.getWindowHeight());
    }
    
    /**
     * 测试额外参数和实验性选项
     */
    @Test
    void testAdditionalArgumentsAndExperimentalOptions() {
        // Given
        BrowserDriverConfig config = BrowserDriverConfig.builder().build();
        
        // When
        config.addArgument("--custom-arg", "value");
        config.addExperimentalOption("customOption", true);
        
        // Then
        assertEquals("value", config.getAdditionalArguments().get("--custom-arg"));
        assertEquals(true, config.getExperimentalOptions().get("customOption"));
    }
}
