package com.zhixiaoyuan.search.adapter.impl.google;

import com.zhixiaoyuan.search.adapter.config.EngineLocators;
import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.parser.ResultParser;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.domain.adapter.CaptchaDetector;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.model.WaitCondition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Google 搜索适配器 V2
 * 
 * V2 版本改进：
 * 1. 更新的 CSS 选择器（适配 Google 最新 DOM 结构）
 * 2. 增强的验证码检测逻辑
 * 3. 改进的弹窗处理策略
 * 4. 支持更多富文本片段字段
 * 
 * 实现功能：
 * 1. 构建搜索请求 URL（参数映射）
 * 2. 执行搜索操作（导航、等待、解析）
 * 3. 检测验证码
 * 4. 处理弹窗（Cookie 同意框）
 * 
 * 模块：search-adapter
 * 需求：1.1, 1.2, 4.4, 6.3, 7.3
 */
@Component("googleAdapterV2")
public class GoogleAdapterV2 implements SearchEngineAdapter, CaptchaDetector {

    private static final Logger logger = LoggerFactory.getLogger(GoogleAdapterV2.class);
    
    private static final String ENGINE_NAME = "google";
    private static final String VERSION = "2.0";
    private static final String BASE_URL = "https://www.google.com/search";
    
    // 验证码检测选择器（V2 增强版）
    private static final String CAPTCHA_SELECTOR = "form#captcha-form, div#recaptcha, iframe[src*='recaptcha']";
    
    // Cookie 同意框选择器（V2 增强版）
    private static final String COOKIE_CONSENT_SELECTOR = "button#L2AGLb, button[aria-label*='Accept'], button[aria-label*='同意'], div[role='dialog'] button:contains('Accept all'), div[role='dialog'] button:contains('全部接受')";
    
    // 搜索结果容器选择器（V2 更新）
    private static final String RESULT_CONTAINER_SELECTOR = "div[data-sokoban-container], div.g";
    
    private final LocatorConfigLoader locatorConfigLoader;
    private final ResultParser resultParser;

    /**
     * 构造函数：注入依赖
     */
    public GoogleAdapterV2(LocatorConfigLoader locatorConfigLoader, ResultParser resultParser) {
        this.locatorConfigLoader = locatorConfigLoader;
        this.resultParser = resultParser;
    }

    @Override
    public String getName() {
        return ENGINE_NAME;
    }

    @Override
    public String getVersion() {
        return VERSION;
    }

    /**
     * 构建搜索请求 URL
     * 
     * 参数映射（与 V1 相同）：
     * - keyword -> q
     * - maxResults -> num
     * - language -> hl
     * - region -> gl
     * - timeRange -> tbs
     * - safeSearch -> safe
     * 
     * @param query 搜索查询对象
     * @return 完整的搜索 URL
     */
    @Override
    public String buildRequestUrl(SearchQuery query) {
        logger.debug("构建 Google 搜索 URL (V2)，关键词: {}", query.keyword());
        
        StringBuilder url = new StringBuilder(BASE_URL);
        url.append("?q=").append(encodeUrl(query.keyword()));
        
        // 映射 maxResults -> num
        if (query.maxResults() != null) {
            url.append("&num=").append(query.maxResults());
        }
        
        // 映射 page -> start（Google 使用 start 参数表示起始位置）
        if (query.page() != null && query.page() > 1) {
            int start = (query.page() - 1) * (query.maxResults() != null ? query.maxResults() : 10);
            url.append("&start=").append(start);
        }
        
        // 映射 language -> hl
        if (query.language() != null && !query.language().isEmpty()) {
            url.append("&hl=").append(query.language());
        }
        
        // 映射 region -> gl
        if (query.region() != null && !query.region().isEmpty()) {
            url.append("&gl=").append(query.region());
        }
        
        // 映射 timeRange -> tbs
        if (query.timeRange() != null) {
            String tbsValue = mapTimeRangeToTbs(query.timeRange());
            if (tbsValue != null) {
                url.append("&tbs=").append(tbsValue);
            }
        }
        
        // 映射 safeSearch -> safe
        if (query.safeSearch() != null && query.safeSearch()) {
            url.append("&safe=active");
        }
        
        String finalUrl = url.toString();
        logger.info("Google 搜索 URL 构建完成 (V2): {}", finalUrl);
        return finalUrl;
    }

    /**
     * 执行搜索操作
     * 
     * 流程（V2 增强版）：
     * 1. 导航到搜索 URL
     * 2. 处理 Cookie 同意框（增强版）
     * 3. 检测验证码（增强版）
     * 4. 等待搜索结果加载（增强版）
     * 5. 解析搜索结果
     * 
     * @param driver BrowserDriver 实例
     * @param query 搜索查询
     * @return 结构化搜索结果列表
     */
    @Override
    public List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query) {
        logger.info("开始执行 Google 搜索 (V2)，关键词: {}, 版本: {}", query.keyword(), VERSION);
        
        try {
            // 阶段 1：导航到搜索 URL
            String searchUrl = buildRequestUrl(query);
            logger.debug("导航到 URL: {}", searchUrl);
            driver.navigate(searchUrl);
            
            // 阶段 2：处理 Cookie 同意框（增强版）
            handlePopups(driver);
            
            // 阶段 3：检测验证码（增强版）
            if (detectCaptcha(driver)) {
                logger.error("检测到验证码，抛出 CaptchaDetectedException");
                throw new CaptchaDetectedException(ENGINE_NAME, driver.getCurrentUrl());
            }
            
            // 阶段 4：等待搜索结果加载（增强版）
            waitForResults(driver, query.timeout());
            
            // 阶段 5：加载 Locators 配置
            EngineLocators locators = locatorConfigLoader.getLocators(ENGINE_NAME, VERSION);
            if (locators == null) {
                logger.error("无法加载 Locators 配置: {}-{}", ENGINE_NAME, VERSION);
                throw new IllegalStateException("Locators 配置未找到");
            }
            
            // 阶段 6：解析搜索结果
            List<SearchResult> results = resultParser.parseResults(
                driver, locators, query.keyword(), ENGINE_NAME
            );
            
            logger.info("Google 搜索完成 (V2)，提取到 {} 个结果", results.size());
            return results;
            
        } catch (CaptchaDetectedException e) {
            // 验证码异常直接抛出
            throw e;
        } catch (Exception e) {
            logger.error("执行 Google 搜索时出错 (V2): {}", e.getMessage(), e);
            throw new SearchTimeoutException(
                SearchTimeoutException.TimeoutType.SEARCH_EXECUTION,
                query.timeout().getSeconds()
            );
        }
    }

    /**
     * 检测是否出现验证码（V2 增强版）
     * 
     * 检测策略（增强版）：
     * 1. 查找验证码表单元素（form#captcha-form）
     * 2. 查找 reCAPTCHA 元素（div#recaptcha）
     * 3. 查找 reCAPTCHA iframe（iframe[src*='recaptcha']）
     * 4. 检查 URL 是否包含验证码关键词
     * 5. 检查页面内容是否包含验证码提示文本
     * 
     * @param driver BrowserDriver 实例
     * @return true 如果检测到验证码
     */
    @Override
    public boolean detectCaptcha(BrowserDriver driver) {
        try {
            logger.debug("检测验证码 (V2)...");
            
            // 策略 1：查找验证码元素
            List<WebElement> captchaElements = driver.findElements(Locator.css(CAPTCHA_SELECTOR));
            if (!captchaElements.isEmpty()) {
                logger.warn("检测到验证码元素 (V2)");
                return true;
            }
            
            // 策略 2：检查 URL 是否包含验证码关键词
            String currentUrl = driver.getCurrentUrl();
            if (currentUrl.contains("sorry/index") || 
                currentUrl.contains("captcha") ||
                currentUrl.contains("unusual_traffic")) {
                logger.warn("URL 包含验证码关键词 (V2): {}", currentUrl);
                return true;
            }
            
            // 策略 3：检查页面内容是否包含验证码提示文本
            String pageSource = driver.getPageSource();
            if (pageSource.contains("unusual traffic") ||
                pageSource.contains("not a robot") ||
                pageSource.contains("验证码") ||
                pageSource.contains("异常流量")) {
                logger.warn("页面内容包含验证码提示文本 (V2)");
                return true;
            }
            
            logger.debug("未检测到验证码 (V2)");
            return false;
            
        } catch (Exception e) {
            logger.debug("验证码检测时出错 (V2): {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * 检测验证码类型（实现 CaptchaDetector 接口）
     * 
     * V2 版本提供更精确的验证码类型检测
     * 
     * @param driver BrowserDriver 实例
     * @return 验证码类型代码（如 "recaptcha_v2", "recaptcha_v3"）
     */
    @Override
    public String detectCaptchaType(BrowserDriver driver) {
        try {
            String pageSource = driver.getPageSource();
            String currentUrl = driver.getCurrentUrl();
            
            // 检测 reCAPTCHA v3（无感验证）
            // V3 通常在后台运行，不显示验证界面
            if (pageSource.contains("recaptcha/api.js") || 
                pageSource.contains("recaptcha/enterprise.js") ||
                pageSource.contains("grecaptcha.execute") ||
                pageSource.contains("recaptcha__") && !pageSource.contains("recaptcha/anchor")) {
                logger.debug("Google 使用 reCAPTCHA v3 (V2 检测)");
                return "recaptcha_v3";
            }
            
            // 检测 reCAPTCHA v2（图片选择）
            // V2 会显示"我不是机器人"复选框或图片选择界面
            if (pageSource.contains("g-recaptcha") || 
                pageSource.contains("recaptcha/api2") ||
                pageSource.contains("recaptcha/anchor") ||
                pageSource.contains("recaptcha-checkbox") ||
                currentUrl.contains("sorry/index") ||
                currentUrl.contains("unusual_traffic")) {
                logger.debug("Google 使用 reCAPTCHA v2 (V2 检测)");
                return "recaptcha_v2";
            }
            
            // 检查是否有 reCAPTCHA iframe
            if (pageSource.contains("iframe") && pageSource.contains("recaptcha")) {
                logger.debug("检测到 reCAPTCHA iframe，判定为 v2");
                return "recaptcha_v2";
            }
            
            // 默认返回 reCAPTCHA v2（Google 最常用）
            logger.debug("无法确定 Google 验证码类型，默认为 reCAPTCHA v2 (V2 检测)");
            return "recaptcha_v2";
            
        } catch (Exception e) {
            logger.warn("检测 Google 验证码类型时出错 (V2): {}", e.getMessage());
            return "recaptcha_v2";
        }
    }

    /**
     * 处理弹窗（Cookie 同意框）（V2 增强版）
     * 
     * 处理策略（增强版）：
     * 1. 等待弹窗出现（最多 2 秒）
     * 2. 查找 Cookie 同意按钮（支持多种选择器）
     * 3. 如果找到，点击按钮
     * 4. 等待弹窗消失
     * 5. 验证弹窗是否已关闭
     * 
     * @param driver BrowserDriver 实例
     */
    public void handlePopups(BrowserDriver driver) {
        try {
            logger.debug("处理 Cookie 同意框 (V2)...");
            
            // 等待弹窗出现（最多 2 秒）
            Thread.sleep(2000);
            
            // 查找 Cookie 同意按钮
            List<WebElement> consentButtons = driver.findElements(Locator.css(COOKIE_CONSENT_SELECTOR));
            
            if (!consentButtons.isEmpty()) {
                logger.info("找到 Cookie 同意按钮 (V2)，点击...");
                
                // 尝试点击第一个可见的按钮
                for (WebElement button : consentButtons) {
                    try {
                        if (button.isDisplayed()) {
                            button.click();
                            logger.info("成功点击 Cookie 同意按钮 (V2)");
                            break;
                        }
                    } catch (Exception e) {
                        logger.debug("点击按钮失败，尝试下一个: {}", e.getMessage());
                    }
                }
                
                // 等待弹窗消失
                Thread.sleep(1000);
                
                // 验证弹窗是否已关闭
                List<WebElement> remainingButtons = driver.findElements(Locator.css(COOKIE_CONSENT_SELECTOR));
                if (remainingButtons.isEmpty() || !remainingButtons.get(0).isDisplayed()) {
                    logger.info("Cookie 同意框已成功关闭 (V2)");
                } else {
                    logger.warn("Cookie 同意框可能未完全关闭 (V2)");
                }
                
            } else {
                logger.debug("未找到 Cookie 同意框 (V2)");
            }
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("处理弹窗时被中断 (V2): {}", e.getMessage());
        } catch (Exception e) {
            logger.debug("处理弹窗时出错 (V2): {}", e.getMessage());
            // 弹窗处理失败不影响主流程
        }
    }

    /**
     * 等待搜索结果加载（V2 增强版）
     * 
     * 等待策略（增强版）：
     * 1. 等待结果容器出现（支持多种选择器）
     * 2. 等待页面加载完成（document.readyState == 'complete'）
     * 3. 额外等待 JavaScript 渲染完成
     * 
     * @param driver BrowserDriver 实例
     * @param timeout 超时时间
     */
    private void waitForResults(BrowserDriver driver, Duration timeout) {
        try {
            logger.debug("等待搜索结果加载 (V2)...");
            
            // 等待结果容器出现（支持多种选择器）
            driver.waitFor(
                WaitCondition.elementPresent(Locator.css(RESULT_CONTAINER_SELECTOR)),
                timeout.getSeconds()
            );
            
            // 等待页面加载完成
            driver.waitFor(
                WaitCondition.pageLoadComplete(),
                timeout.getSeconds()
            );
            
            // 额外等待 JavaScript 渲染完成（500ms）
            Thread.sleep(500);
            
            logger.debug("搜索结果加载完成 (V2)");
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("等待搜索结果时被中断 (V2): {}", e.getMessage());
            throw new SearchTimeoutException(
                SearchTimeoutException.TimeoutType.ELEMENT_WAIT,
                timeout.getSeconds()
            );
        } catch (Exception e) {
            logger.warn("等待搜索结果时出错 (V2): {}", e.getMessage());
            throw new SearchTimeoutException(
                SearchTimeoutException.TimeoutType.ELEMENT_WAIT,
                timeout.getSeconds()
            );
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * URL 编码
     */
    private String encodeUrl(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.toString());
        } catch (UnsupportedEncodingException e) {
            logger.error("URL 编码失败 (V2): {}", e.getMessage());
            return value;
        }
    }

    /**
     * 映射时间范围到 Google tbs 参数
     * 
     * 映射规则：
     * - PAST_HOUR -> qdr:h
     * - PAST_24H -> qdr:d
     * - PAST_WEEK -> qdr:w
     * - PAST_MONTH -> qdr:m
     * - PAST_YEAR -> qdr:y
     * - ANY -> null（不添加 tbs 参数）
     */
    private String mapTimeRangeToTbs(com.zhixiaoyuan.search.common.enums.TimeRange timeRange) {
        return switch (timeRange) {
            case PAST_HOUR -> "qdr:h";
            case PAST_24H -> "qdr:d";
            case PAST_WEEK -> "qdr:w";
            case PAST_MONTH -> "qdr:m";
            case PAST_YEAR -> "qdr:y";
            case ANY -> null;
        };
    }
}
