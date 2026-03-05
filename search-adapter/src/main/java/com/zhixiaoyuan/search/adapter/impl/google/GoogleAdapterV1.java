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
 * Google 搜索适配器 V1
 * 
 * 实现 Google 搜索引擎的自动化操作，包括：
 * 1. 构建搜索请求 URL（参数映射）
 * 2. 执行搜索操作（导航、等待、解析）
 * 3. 检测验证码
 * 4. 处理弹窗（Cookie 同意框）
 * 5. 提供精确的验证码类型检测（实现 CaptchaDetector 接口）
 * 
 * 模块：search-adapter
 * 需求：1.1, 1.2, 4.4, 6.3, 7.3
 */
@Component("googleAdapterV1")
public class GoogleAdapterV1 implements SearchEngineAdapter, CaptchaDetector {

    private static final Logger logger = LoggerFactory.getLogger(GoogleAdapterV1.class);
    
    private static final String ENGINE_NAME = "google";
    private static final String VERSION = "1.0";
    private static final String BASE_URL = "https://www.google.com/search";
    
    // 验证码检测选择器
    private static final String CAPTCHA_SELECTOR = "form#captcha-form, div#recaptcha";
    
    // Cookie 同意框选择器
    private static final String COOKIE_CONSENT_SELECTOR = "button#L2AGLb, button[aria-label*='Accept'], button:contains('Accept all')";
    
    private final LocatorConfigLoader locatorConfigLoader;
    private final ResultParser resultParser;

    /**
     * 构造函数：注入依赖
     */
    public GoogleAdapterV1(LocatorConfigLoader locatorConfigLoader, ResultParser resultParser) {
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
     * 参数映射：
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
        logger.debug("构建 Google 搜索 URL，关键词: {}", query.keyword());
        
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
        logger.info("Google 搜索 URL 构建完成: {}", finalUrl);
        return finalUrl;
    }

    /**
     * 执行搜索操作
     * 
     * 流程：
     * 1. 导航到搜索 URL
     * 2. 处理 Cookie 同意框
     * 3. 检测验证码
     * 4. 等待搜索结果加载
     * 5. 解析搜索结果
     * 
     * @param driver BrowserDriver 实例
     * @param query 搜索查询
     * @return 结构化搜索结果列表
     */
    @Override
    public List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query) {
        logger.info("开始执行 Google 搜索，关键词: {}, 版本: {}", query.keyword(), VERSION);
        
        try {
            // 阶段 1：导航到搜索 URL
            String searchUrl = buildRequestUrl(query);
            logger.debug("导航到 URL: {}", searchUrl);
            driver.navigate(searchUrl);
            
            // 阶段 2：处理 Cookie 同意框
            handlePopups(driver);
            
            // 阶段 3：检测验证码
            if (detectCaptcha(driver)) {
                logger.error("检测到验证码，抛出 CaptchaDetectedException");
                throw new CaptchaDetectedException(ENGINE_NAME, driver.getCurrentUrl());
            }
            
            // 阶段 4：等待搜索结果加载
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
            
            logger.info("Google 搜索完成，提取到 {} 个结果", results.size());
            return results;
            
        } catch (CaptchaDetectedException e) {
            // 验证码异常直接抛出
            throw e;
        } catch (Exception e) {
            logger.error("执行 Google 搜索时出错: {}", e.getMessage(), e);
            throw new SearchTimeoutException(
                SearchTimeoutException.TimeoutType.SEARCH_EXECUTION,
                query.timeout().getSeconds()
            );
        }
    }

    /**
     * 检测是否出现验证码
     * 
     * 检测策略：
     * 1. 查找验证码表单元素（form#captcha-form）
     * 2. 查找 reCAPTCHA 元素（div#recaptcha）
     * 
     * @param driver BrowserDriver 实例
     * @return true 如果检测到验证码
     */
    @Override
    public boolean detectCaptcha(BrowserDriver driver) {
        try {
            logger.debug("检测验证码...");
            
            // 查找验证码元素
            List<WebElement> captchaElements = driver.findElements(Locator.css(CAPTCHA_SELECTOR));
            
            if (!captchaElements.isEmpty()) {
                logger.warn("检测到验证码元素");
                return true;
            }
            
            // 检查页面标题是否包含验证码关键词
            String currentUrl = driver.getCurrentUrl();
            if (currentUrl.contains("sorry/index") || currentUrl.contains("captcha")) {
                logger.warn("URL 包含验证码关键词: {}", currentUrl);
                return true;
            }
            
            logger.debug("未检测到验证码");
            return false;
            
        } catch (Exception e) {
            logger.debug("验证码检测时出错: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * 检测验证码类型（实现 CaptchaDetector 接口）
     * 
     * Google 主要使用 reCAPTCHA v2 和 v3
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
            if (pageSource.contains("recaptcha/api.js") || 
                pageSource.contains("recaptcha/enterprise.js") ||
                pageSource.contains("grecaptcha.execute")) {
                logger.debug("Google 使用 reCAPTCHA v3");
                return "recaptcha_v3";
            }
            
            // 检测 reCAPTCHA v2（图片选择）
            if (pageSource.contains("g-recaptcha") || 
                pageSource.contains("recaptcha/api2") ||
                pageSource.contains("recaptcha/anchor") ||
                currentUrl.contains("sorry/index")) {
                logger.debug("Google 使用 reCAPTCHA v2");
                return "recaptcha_v2";
            }
            
            // 默认返回 reCAPTCHA v2（Google 最常用）
            logger.debug("无法确定 Google 验证码类型，默认为 reCAPTCHA v2");
            return "recaptcha_v2";
            
        } catch (Exception e) {
            logger.warn("检测 Google 验证码类型时出错: {}", e.getMessage());
            return "recaptcha_v2";
        }
    }

    /**
     * 处理弹窗（Cookie 同意框）
     * 
     * 处理策略：
     * 1. 查找 Cookie 同意按钮
     * 2. 如果找到，点击按钮
     * 3. 等待弹窗消失
     * 
     * @param driver BrowserDriver 实例
     */
    public void handlePopups(BrowserDriver driver) {
        try {
            logger.debug("处理 Cookie 同意框...");
            
            // 等待一小段时间让弹窗出现
            Thread.sleep(1000);
            
            // 查找 Cookie 同意按钮
            List<WebElement> consentButtons = driver.findElements(Locator.css(COOKIE_CONSENT_SELECTOR));
            
            if (!consentButtons.isEmpty()) {
                logger.info("找到 Cookie 同意按钮，点击...");
                consentButtons.get(0).click();
                
                // 等待弹窗消失
                Thread.sleep(500);
                logger.info("Cookie 同意框已处理");
            } else {
                logger.debug("未找到 Cookie 同意框");
            }
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("处理弹窗时被中断: {}", e.getMessage());
        } catch (Exception e) {
            logger.debug("处理弹窗时出错: {}", e.getMessage());
            // 弹窗处理失败不影响主流程
        }
    }

    /**
     * 等待搜索结果加载
     * 
     * 等待策略：
     * 1. 等待结果容器出现
     * 2. 等待页面加载完成（document.readyState == 'complete'）
     * 
     * @param driver BrowserDriver 实例
     * @param timeout 超时时间
     */
    private void waitForResults(BrowserDriver driver, Duration timeout) {
        try {
            logger.debug("等待搜索结果加载...");
            
            // 等待结果容器出现
            driver.waitFor(
                WaitCondition.elementPresent(Locator.css("div.g, div[data-sokoban-container]")),
                timeout.getSeconds()
            );
            
            // 等待页面加载完成
            driver.waitFor(
                WaitCondition.pageLoadComplete(),
                timeout.getSeconds()
            );
            
            logger.debug("搜索结果加载完成");
            
        } catch (Exception e) {
            logger.warn("等待搜索结果时出错: {}", e.getMessage());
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
            logger.error("URL 编码失败: {}", e.getMessage());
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
