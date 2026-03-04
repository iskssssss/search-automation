package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.exception.WebDriverAcquisitionException;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.openqa.selenium.Proxy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.firefox.FirefoxProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 浏览器驱动工厂
 * 
 * 负责根据配置创建和初始化 WebDriver 实例，支持：
 * - Chrome、Firefox、Edge 浏览器
 * - 无头模式和反检测配置
 * - 设备模拟（User-Agent、窗口大小）
 * - 代理配置（支持认证）
 * - 用户数据目录挂载
 * 
 * 模块：search-infrastructure
 * 需求：3.3, 3.4, 3.5, 3.6, 1.6
 */
@Component
public class BrowserDriverFactory {

    private static final Logger logger = LoggerFactory.getLogger(BrowserDriverFactory.class);

    private final StealthScriptInjector stealthInjector;
    private final com.zhixiaoyuan.search.infrastructure.proxy.ProxyPoolManager proxyPoolManager;

    public BrowserDriverFactory(
            StealthScriptInjector stealthInjector,
            com.zhixiaoyuan.search.infrastructure.proxy.ProxyPoolManager proxyPoolManager
    ) {
        this.stealthInjector = stealthInjector;
        this.proxyPoolManager = proxyPoolManager;
    }

    /**
     * 根据配置创建 BrowserDriver 实例
     *
     * @param config 浏览器驱动配置
     * @return BrowserDriver 实例
     * @throws WebDriverAcquisitionException 如果创建失败
     */
    public BrowserDriver createDriver(BrowserDriverConfig config) {
        logger.info("创建浏览器驱动: 类型={}, 无头模式={}, Stealth={}, 设备={}",
            config.getBrowserType(),
            config.isHeadless(),
            config.isStealthEnabled(),
            config.getDeviceType()
        );

        // 如果配置中没有指定代理，从代理池获取
        if (!config.hasProxy() && proxyPoolManager.availableCount() > 0) {
            String proxy = proxyPoolManager.getNextProxy();
            if (proxy != null) {
                logger.info("从代理池获取代理: {}", proxy);
                config = config.withProxy(proxy);
            }
        }

        try {
            WebDriver webDriver = switch (config.getBrowserType()) {
                case CHROME -> createChromeDriver(config);
                case FIREFOX -> createFirefoxDriver(config);
                case EDGE -> createEdgeDriver(config);
            };

            // 配置超时时间
            configureTimeouts(webDriver, config);

            // 配置窗口大小
            configureWindowSize(webDriver, config);

            // 包装为 BrowserDriver
            return new SeleniumBrowserDriver(webDriver, stealthInjector, config.isStealthEnabled());

        } catch (Exception e) {
            logger.error("创建浏览器驱动失败", e);

            // 如果使用了代理，记录代理失败
            if (config.hasProxy()) {
                String proxyAddress = config.getProxyHost() + ":" + config.getProxyPort();
                proxyPoolManager.recordFailure(proxyAddress);
                logger.warn("代理创建驱动失败，已标记: {}", proxyAddress);
            }

            throw new WebDriverAcquisitionException("创建浏览器驱动失败: " + e.getMessage(), e);
        }
    }

    /**
     * 创建 Chrome 驱动
     *
     * 需求 3.3: 支持 Chrome 浏览器
     * 需求 3.4: 支持无头模式及反反爬检测规避
     * 需求 3.5: 支持代理配置
     * 需求 3.6: 支持用户数据目录挂载
     * 需求 1.6: 支持设备模拟
     */
    private WebDriver createChromeDriver(BrowserDriverConfig config) {
        logger.debug("配置 Chrome 驱动选项");

        // 显式设置 ChromeDriver 路径，避免 Selenium Manager 超时问题
        String chromeDriverPath = System.getProperty("webdriver.chrome.driver");
        if (chromeDriverPath == null || chromeDriverPath.isEmpty()) {
            // 尝试使用 Selenium Manager 缓存的驱动
            String homeDir = System.getProperty("user.home");
            String cacheDir = homeDir + "/.cache/selenium/chromedriver/mac64";
            java.io.File cacheDirFile = new java.io.File(cacheDir);

            if (cacheDirFile.exists() && cacheDirFile.isDirectory()) {
                // 查找最新版本的 ChromeDriver
                java.io.File[] versionDirs = cacheDirFile.listFiles(java.io.File::isDirectory);
                if (versionDirs != null && versionDirs.length > 0) {
                    // 按版本号排序，取最新的
                    java.util.Arrays.sort(versionDirs, java.util.Comparator.comparing(java.io.File::getName).reversed());
                    java.io.File latestDriver = new java.io.File(versionDirs[0], "chromedriver");
                    if (latestDriver.exists()) {
                        System.setProperty("webdriver.chrome.driver", latestDriver.getAbsolutePath());
                        logger.info("使用缓存的 ChromeDriver: {}", latestDriver.getAbsolutePath());
                    }
                }
            }
        }

        ChromeOptions options = new ChromeOptions();

        // 基础参数
        options.addArguments("--disable-blink-features=AutomationControlled");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-gpu");
        options.addArguments("--disable-extensions");
        options.addArguments("--disable-popup-blocking");

        // 无头模式
        if (config.isHeadless()) {
            logger.debug("启用 Chrome 无头模式");
            options.addArguments("--headless=new");
            options.addArguments("--window-size=" + config.getWindowWidth() + "," + config.getWindowHeight());
        }

        // User-Agent 设置
        String userAgent = config.getUserAgent();
        if (userAgent != null && !userAgent.isEmpty()) {
            logger.debug("设置 User-Agent: {}", userAgent);
            options.addArguments("--user-agent=" + userAgent);
        }

        // 代理配置
        if (config.hasProxy()) {
            configureProxy(options, config);
        }

        // 用户数据目录
        if (config.getUserDataDir() != null && !config.getUserDataDir().isEmpty()) {
            logger.debug("挂载用户数据目录: {}", config.getUserDataDir());
            options.addArguments("--user-data-dir=" + config.getUserDataDir());
        }

        // 设备模拟（移动设备）
        if (config.getDeviceType().isMobile() || config.getDeviceType().isTablet()) {
            configureMobileEmulation(options, config);
        }

        // 反检测配置（Stealth 模式的基础配置）
        if (config.isStealthEnabled()) {
            configureStealthOptions(options);
        }

        // 额外的实验性选项
        for (Map.Entry<String, Object> entry : config.getExperimentalOptions().entrySet()) {
            options.setExperimentalOption(entry.getKey(), entry.getValue());
        }

        // 额外的命令行参数
        for (Map.Entry<String, String> entry : config.getAdditionalArguments().entrySet()) {
            options.addArguments(entry.getKey() + "=" + entry.getValue());
        }

        logger.info("Chrome 驱动配置完成，开始启动");
        return new ChromeDriver(options);
    }

    /**
     * 创建 Firefox 驱动
     *
     * 需求 3.3: 支持 Firefox 浏览器
     */
    private WebDriver createFirefoxDriver(BrowserDriverConfig config) {
        logger.debug("配置 Firefox 驱动选项");

        FirefoxOptions options = new FirefoxOptions();
        FirefoxProfile profile = new FirefoxProfile();

        // 无头模式
        if (config.isHeadless()) {
            logger.debug("启用 Firefox 无头模式");
            options.addArguments("--headless");
        }

        // User-Agent 设置
        String userAgent = config.getUserAgent();
        if (userAgent != null && !userAgent.isEmpty()) {
            logger.debug("设置 User-Agent: {}", userAgent);
            profile.setPreference("general.useragent.override", userAgent);
        }

        // 代理配置
        if (config.hasProxy()) {
            configureProxy(options, config);
        }

        // 用户数据目录（Firefox 使用 profile）
        if (config.getUserDataDir() != null && !config.getUserDataDir().isEmpty()) {
            logger.debug("挂载用户数据目录: {}", config.getUserDataDir());
            // Firefox 的用户数据目录通过 profile 设置
            // 这里简化处理，实际使用时可能需要更复杂的配置
        }

        // 反检测配置
        if (config.isStealthEnabled()) {
            profile.setPreference("dom.webdriver.enabled", false);
            profile.setPreference("useAutomationExtension", false);
        }

        // 禁用自动更新
        profile.setPreference("app.update.enabled", false);

        options.setProfile(profile);

        logger.info("Firefox 驱动配置完成，开始启动");
        return new FirefoxDriver(options);
    }

    /**
     * 创建 Edge 驱动
     *
     * 需求 3.3: 支持 Edge 浏览器
     */
    private WebDriver createEdgeDriver(BrowserDriverConfig config) {
        logger.debug("配置 Edge 驱动选项");

        EdgeOptions options = new EdgeOptions();

        // 基础参数（Edge 基于 Chromium，配置类似 Chrome）
        options.addArguments("--disable-blink-features=AutomationControlled");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-gpu");
        options.addArguments("--disable-extensions");

        // 无头模式
        if (config.isHeadless()) {
            logger.debug("启用 Edge 无头模式");
            options.addArguments("--headless=new");
            options.addArguments("--window-size=" + config.getWindowWidth() + "," + config.getWindowHeight());
        }

        // User-Agent 设置
        String userAgent = config.getUserAgent();
        if (userAgent != null && !userAgent.isEmpty()) {
            logger.debug("设置 User-Agent: {}", userAgent);
            options.addArguments("--user-agent=" + userAgent);
        }

        // 代理配置
        if (config.hasProxy()) {
            configureProxy(options, config);
        }

        // 用户数据目录
        if (config.getUserDataDir() != null && !config.getUserDataDir().isEmpty()) {
            logger.debug("挂载用户数据目录: {}", config.getUserDataDir());
            options.addArguments("--user-data-dir=" + config.getUserDataDir());
        }

        // 反检测配置
        if (config.isStealthEnabled()) {
            Map<String, Object> prefs = new HashMap<>();
            prefs.put("excludeSwitches", new String[]{"enable-automation"});
            prefs.put("useAutomationExtension", false);
            options.setExperimentalOption("prefs", prefs);
        }

        logger.info("Edge 驱动配置完成，开始启动");
        return new EdgeDriver(options);
    }

    /**
     * 配置代理
     *
     * 需求 3.5: 支持通过扩展/命令行参数加载代理（Proxy）与身份验证信息
     */
    private void configureProxy(ChromeOptions options, BrowserDriverConfig config) {
        logger.debug("配置代理: {}", config.getFullProxyAddress());

        Proxy proxy = new Proxy();
        proxy.setHttpProxy(config.getFullProxyAddress());
        proxy.setSslProxy(config.getFullProxyAddress());

        options.setProxy(proxy);

        // 如果有代理认证，需要通过扩展实现（Chrome 不支持命令行代理认证）
        if (config.hasProxyAuth()) {
            logger.warn("Chrome 不支持命令行代理认证，需要通过扩展实现（未实现）");
            // TODO: 实现代理认证扩展
        }
    }

    private void configureProxy(FirefoxOptions options, BrowserDriverConfig config) {
        logger.debug("配置代理: {}", config.getFullProxyAddress());

        Proxy proxy = new Proxy();
        proxy.setHttpProxy(config.getFullProxyAddress());
        proxy.setSslProxy(config.getFullProxyAddress());

        options.setProxy(proxy);

        // Firefox 支持代理认证
        if (config.hasProxyAuth()) {
            logger.debug("配置代理认证");
            // Firefox 的代理认证通过 preferences 设置
            // 注意：这种方式可能不安全，生产环境建议使用其他方式
        }
    }

    private void configureProxy(EdgeOptions options, BrowserDriverConfig config) {
        logger.debug("配置代理: {}", config.getFullProxyAddress());

        Proxy proxy = new Proxy();
        proxy.setHttpProxy(config.getFullProxyAddress());
        proxy.setSslProxy(config.getFullProxyAddress());

        options.setProxy(proxy);

        if (config.hasProxyAuth()) {
            logger.warn("Edge 不支持命令行代理认证，需要通过扩展实现（未实现）");
        }
    }

    /**
     * 配置移动设备模拟
     *
     * 需求 1.6: 支持设备模拟（Device Emulation）
     */
    private void configureMobileEmulation(ChromeOptions options, BrowserDriverConfig config) {
        logger.debug("配置移动设备模拟: {}", config.getDeviceType());

        Map<String, Object> mobileEmulation = new HashMap<>();

        // 设置设备指标
        Map<String, Object> deviceMetrics = new HashMap<>();
        deviceMetrics.put("width", config.getWindowWidth());
        deviceMetrics.put("height", config.getWindowHeight());
        deviceMetrics.put("pixelRatio", 3.0);

        mobileEmulation.put("deviceMetrics", deviceMetrics);
        mobileEmulation.put("userAgent", config.getUserAgent());

        options.setExperimentalOption("mobileEmulation", mobileEmulation);
    }

    /**
     * 配置 Stealth 选项（基础配置）
     *
     * 需求 3.4: 支持无头模式下的反反爬检测规避
     *
     * 注意：这里只是基础配置，完整的 Stealth 功能通过 CDP 注入 JS 实现
     */
    private void configureStealthOptions(ChromeOptions options) {
        logger.debug("配置 Stealth 基础选项");

        // 排除自动化开关
        options.setExperimentalOption("excludeSwitches", new String[]{"enable-automation"});

        // 禁用 "Chrome 正在受到自动测试软件的控制" 提示
        options.setExperimentalOption("useAutomationExtension", false);

        // 添加额外的反检测参数
        options.addArguments("--disable-blink-features=AutomationControlled");
    }

    /**
     * 配置超时时间
     */
    private void configureTimeouts(WebDriver driver, BrowserDriverConfig config) {
        logger.debug("配置超时时间: pageLoad={}, script={}, implicitWait={}",
            config.getPageLoadTimeout(),
            config.getScriptTimeout(),
            config.getImplicitWaitTimeout()
        );

        driver.manage().timeouts()
            .pageLoadTimeout(Duration.ofSeconds(config.getPageLoadTimeout()))
            .scriptTimeout(Duration.ofSeconds(config.getScriptTimeout()))
            .implicitlyWait(Duration.ofSeconds(config.getImplicitWaitTimeout()));
    }

    /**
     * 配置窗口大小
     */
    private void configureWindowSize(WebDriver driver, BrowserDriverConfig config) {
        if (!config.isHeadless()) {
            logger.debug("设置窗口大小: {}x{}", config.getWindowWidth(), config.getWindowHeight());
            driver.manage().window().setSize(
                new org.openqa.selenium.Dimension(config.getWindowWidth(), config.getWindowHeight())
            );
        }
    }
}
