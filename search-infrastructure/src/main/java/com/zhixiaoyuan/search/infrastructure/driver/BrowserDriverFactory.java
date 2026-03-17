package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.common.exception.WebDriverAcquisitionException;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.infrastructure.driver.create.ChromeDriverCreate;
import com.zhixiaoyuan.search.infrastructure.driver.create.EdgeDriverCreate;
import com.zhixiaoyuan.search.infrastructure.driver.create.FirefoxDriverCreate;
import com.zhixiaoyuan.search.infrastructure.proxy.ProxyPoolManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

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
    private final ProxyPoolManager proxyPoolManager;

    public BrowserDriverFactory(
            StealthScriptInjector stealthInjector,
            ProxyPoolManager proxyPoolManager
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
            BrowserDriver browserDriver = switch (config.getBrowserType()) {
                case CHROME -> new ChromeDriverCreate(config, stealthInjector, config.isStealthEnabled());
                case FIREFOX -> new FirefoxDriverCreate(config, stealthInjector, config.isStealthEnabled());
                case EDGE -> new EdgeDriverCreate(config, stealthInjector, config.isStealthEnabled());
            };

            // 包装为 BrowserDriver
            return browserDriver;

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
}
