package com.zhixiaoyuan.search.infrastructure.driver.impl;

import com.zhixiaoyuan.search.common.enums.DriverType;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.WaitCondition;
import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig;
import com.zhixiaoyuan.search.infrastructure.driver.StealthScriptInjector;
import org.openqa.selenium.*;
import org.openqa.selenium.devtools.DevTools;
import org.openqa.selenium.devtools.v120.page.Page;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Selenium WebDriver 实现（增强版）
 * 
 * 设计特性 3：反爬对抗 - CDP + Stealth
 * - 集成 Chrome DevTools Protocol (CDP)
 * - 在初始化时注入 Stealth JS 脚本
 * - 掩盖 navigator.webdriver 属性
 * - 随机化 Canvas/WebGL 指纹
 * - 伪造 User-Agent 和 Geolocation
 * 
 * 模块：search-infrastructure
 * 需求：3.1, 3.4, 7.1, 7.2, 设计特性 3
 */
public abstract class SeleniumBrowserDriver implements BrowserDriver, Function<BrowserDriverConfig, WebDriver> {

    private static final Logger logger = LoggerFactory.getLogger(SeleniumBrowserDriver.class);

    private final WebDriver driver;
    private final DevTools devTools;
    private final StealthScriptInjector stealthInjector;
    private final boolean stealthEnabled;

    /**
     * 构造函数
     *
     * @param config          浏览器驱动配置类
     * @param stealthInjector Stealth 脚本注入器
     * @param stealthEnabled  是否启用 Stealth 模式
     */
    public SeleniumBrowserDriver(
            BrowserDriverConfig config,
            StealthScriptInjector stealthInjector,
            boolean stealthEnabled
    ) {
        this.stealthInjector = stealthInjector;
        this.stealthEnabled = stealthEnabled;

        driver = this.apply(config);

        // 配置超时时间
        configureTimeouts(driver, config);

        // 配置窗口大小
        configureWindowSize(driver, config);

        // 初始化 CDP（仅支持 Chrome）
//        if (driver instanceof HasDevTools && stealthEnabled) {
//            this.devTools = ((HasDevTools) driver).getDevTools();
//            try {
//                this.devTools.createSession();
//                logger.info("CDP 会话创建成功");
//
//                // 注入 Stealth 脚本
//                injectStealthScripts();
//            } catch (Exception e) {
//                logger.error("CDP 会话创建失败", e);
//                //throw new RuntimeException("CDP 初始化失败", e);
//            }
//        } else {
        this.devTools = null;
        if (stealthEnabled) {
            logger.warn("当前驱动不支持 CDP，Stealth 模式已禁用");
        }
//        }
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

    /**
     * 注入 Stealth 脚本（通过 CDP）
     * <p>
     * 注入时机：在每个新文档加载前自动执行
     * 注入内容：
     * 1. 掩盖 navigator.webdriver
     * 2. 随机化 Canvas 指纹
     * 3. 随机化 WebGL 指纹
     * 4. 伪造 Chrome 对象
     * 5. 伪造 Permissions API
     * 6. 伪造 Plugins
     * <p>
     * 需求：3.4, 设计特性 3
     */
    private void injectStealthScripts() {
        if (devTools == null) {
            logger.warn("DevTools 未初始化，无法注入 Stealth 脚本");
            return;
        }

        try {
            // 生成 Stealth JS 脚本
            String stealthScript = stealthInjector.generateStealthScript();

            // 使用 CDP 的 Page.addScriptToEvaluateOnNewDocument
            // 确保脚本在每个新页面加载前执行
            devTools.send(Page.addScriptToEvaluateOnNewDocument(
                    stealthScript,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty()
            ));

            logger.info("Stealth 脚本注入成功");

        } catch (Exception e) {
            logger.error("Stealth 脚本注入失败", e);
            // 不抛出异常，允许继续执行（降级为非 Stealth 模式）
        }
    }

    @Override
    public void navigate(String url) {
        logger.debug("导航到 URL: {}", url);
        driver.get(url);
    }

    @Override
    public String getCurrentUrl() {
        return driver.getCurrentUrl();
    }

    @Override
    public String getPageSource() {
        return driver.getPageSource();
    }

    @Override
    public byte[] takeScreenshot() {
        if (driver instanceof TakesScreenshot) {
            logger.debug("截取页面截图");
            return ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        }
        logger.warn("当前驱动不支持截图功能");
        return new byte[0];
    }

    @Override
    public WebElement findElement(Locator locator) {
        logger.debug("查找元素: {}", locator);
        org.openqa.selenium.WebElement element = driver.findElement(toSeleniumBy(locator));
        return new SeleniumWebElement(element);
    }

    @Override
    public List<WebElement> findElements(Locator locator) {
        logger.debug("查找多个元素: {}", locator);
        return driver.findElements(toSeleniumBy(locator)).stream()
                .map(SeleniumWebElement::new)
                .collect(Collectors.toList());
    }

    @Override
    public Object executeScript(String script, Object... args) {
        if (driver instanceof JavascriptExecutor) {
            logger.debug("执行 JavaScript: {}", script.substring(0, Math.min(50, script.length())));
            return ((JavascriptExecutor) driver).executeScript(script, args);
        }
        throw new UnsupportedOperationException("当前驱动不支持 JavaScript 执行");
    }

    @Override
    public void waitFor(WaitCondition condition, long timeoutSeconds) {
        logger.debug("等待条件满足，超时时间: {} 秒", timeoutSeconds);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutSeconds));
        wait.until(toSeleniumCondition(condition));
    }

    @Override
    public DriverType getDriverType() {
        return DriverType.SELENIUM;
    }

    @Override
    public void close() throws Exception {
        logger.info("关闭浏览器驱动");
        try {
            if (devTools != null) {
                devTools.close();
                logger.debug("CDP 会话已关闭");
            }
        } catch (Exception e) {
            logger.warn("关闭 CDP 会话时发生错误", e);
        } finally {
            driver.quit();
            logger.debug("WebDriver 已退出");
        }
    }

    /**
     * 将领域层 Locator 转换为 Selenium By
     *
     * @param locator 领域层定位器
     * @return Selenium By 对象
     */
    private By toSeleniumBy(Locator locator) {
        return switch (locator.getType()) {
            case CSS -> By.cssSelector(locator.getValue());
            case XPATH -> By.xpath(locator.getValue());
            case ID -> By.id(locator.getValue());
            case CLASS_NAME -> By.className(locator.getValue());
        };
    }

    /**
     * 将领域层 WaitCondition 转换为 Selenium ExpectedCondition
     *
     * @param condition 领域层等待条件
     * @return Selenium ExpectedCondition
     */
    private ExpectedCondition<?> toSeleniumCondition(WaitCondition condition) {
        // 这里实现一个通用的转换逻辑
        // 将 Selenium WebDriver 包装为 BrowserDriver 传递给条件
        return driver -> condition.isSatisfied(this);
    }

    /**
     * 获取底层 Selenium WebDriver（用于内部操作）
     */
    WebDriver getSeleniumDriver() {
        return driver;
    }

    /**
     * 获取 DevTools 实例（用于高级 CDP 操作）
     */
    public DevTools getDevTools() {
        return devTools;
    }
}
