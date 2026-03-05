package com.zhixiaoyuan.search.infrastructure.driver.create;

import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig;
import com.zhixiaoyuan.search.infrastructure.driver.StealthScriptInjector;
import com.zhixiaoyuan.search.infrastructure.driver.impl.SeleniumBrowserDriver;
import org.openqa.selenium.Proxy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * 创建 Chrome 驱动
 *
 * 需求 3.3: 支持 Chrome 浏览器
 * 需求 3.4: 支持无头模式及反反爬检测规避
 * 需求 3.5: 支持代理配置
 * 需求 3.6: 支持用户数据目录挂载
 * 需求 1.6: 支持设备模拟
 *
 * @Author 孔胜
 * @Date 2026/3/4 20:18
 * @PackageName com.zhixiaoyuan.search.infrastructure.driver.create
 * @ClassName ChromeDriverCreate
 * @Description
 * @Version 1.0
 */
public class ChromeDriverCreate extends SeleniumBrowserDriver {

    private static final Logger logger = LoggerFactory.getLogger(ChromeDriverCreate.class);

    /**
     * 构造函数
     *
     * @param config          浏览器驱动配置类
     * @param stealthInjector Stealth 脚本注入器
     * @param stealthEnabled  是否启用 Stealth 模式
     */
    public ChromeDriverCreate(
            BrowserDriverConfig config,
            StealthScriptInjector stealthInjector,
            boolean stealthEnabled
    ) {
        super(config, stealthInjector, stealthEnabled);
    }

    @Override
    public WebDriver apply(BrowserDriverConfig config) {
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
     * 配置代理
     * <p>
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

    /**
     * 配置 Stealth 选项（基础配置）
     * <p>
     * 需求 3.4: 支持无头模式下的反反爬检测规避
     * <p>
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
     * 配置移动设备模拟
     * <p>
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
}
