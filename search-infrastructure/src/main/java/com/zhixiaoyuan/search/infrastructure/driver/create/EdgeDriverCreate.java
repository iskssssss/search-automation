package com.zhixiaoyuan.search.infrastructure.driver.create;

import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig;
import com.zhixiaoyuan.search.infrastructure.driver.StealthScriptInjector;
import com.zhixiaoyuan.search.infrastructure.driver.impl.SeleniumBrowserDriver;
import org.openqa.selenium.Proxy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * 创建 Edge 驱动
 *
 * 需求 3.3: 支持 Edge 浏览器
 *
 * @Author 孔胜
 * @Date 2026/3/4 20:18
 * @PackageName com.zhixiaoyuan.search.infrastructure.driver.create
 * @ClassName EdgeDriverCreate
 * @Description
 * @Version 1.0
 */
public class EdgeDriverCreate extends SeleniumBrowserDriver {

    private static final Logger logger = LoggerFactory.getLogger(EdgeDriverCreate.class);

    /**
     * 构造函数
     *
     * @param config          浏览器驱动配置类
     * @param stealthInjector Stealth 脚本注入器
     * @param stealthEnabled  是否启用 Stealth 模式
     */
    public EdgeDriverCreate(
            BrowserDriverConfig config,
            StealthScriptInjector stealthInjector,
            boolean stealthEnabled
    ) {
        super(config, stealthInjector, stealthEnabled);
    }

    @Override
    public WebDriver apply(BrowserDriverConfig config) {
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
}
