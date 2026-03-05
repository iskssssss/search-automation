package com.zhixiaoyuan.search.infrastructure.driver.create;

import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig;
import com.zhixiaoyuan.search.infrastructure.driver.StealthScriptInjector;
import com.zhixiaoyuan.search.infrastructure.driver.impl.SeleniumBrowserDriver;
import org.openqa.selenium.Proxy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.firefox.FirefoxProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 创建 Firefox 驱动
 *
 * 需求 3.3: 支持 Firefox 浏览器
 * @Author 孔胜
 * @Date 2026/3/4 20:17
 * @PackageName com.zhixiaoyuan.search.infrastructure.driver.create
 * @ClassName FirefoxDriverCreate
 * @Description
 * @Version 1.0
 */
public class FirefoxDriverCreate extends SeleniumBrowserDriver {

    private static final Logger logger = LoggerFactory.getLogger(FirefoxDriverCreate.class);

    /**
     * 构造函数
     *
     * @param config          浏览器驱动配置类
     * @param stealthInjector Stealth 脚本注入器
     * @param stealthEnabled  是否启用 Stealth 模式
     */
    public FirefoxDriverCreate(
            BrowserDriverConfig config,
            StealthScriptInjector stealthInjector,
            boolean stealthEnabled
    ) {
        super(config, stealthInjector, stealthEnabled);
    }

    @Override
    public WebDriver apply(BrowserDriverConfig config) {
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

}
