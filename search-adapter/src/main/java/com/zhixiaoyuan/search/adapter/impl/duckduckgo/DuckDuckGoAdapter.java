package com.zhixiaoyuan.search.adapter.impl.duckduckgo;

import com.zhixiaoyuan.search.adapter.config.EngineLocators;
import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.parser.ResultParser;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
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
 * DuckDuckGo 搜索适配器
 * 
 * 实现 DuckDuckGo 搜索引擎的自动化操作，包括：
 * 1. 构建搜索请求 URL（参数映射）
 * 2. 执行搜索操作（导航、等待、解析）
 * 3. 检测验证码
 * 4. 处理弹窗（Cookie 同意框）
 * 
 * DuckDuckGo 特点：
 * - 注重隐私保护，不追踪用户
 * - 简洁的搜索结果页面
 * - 较少的广告和弹窗
 * - 支持 !bang 语法（本实现暂不支持）
 * 
 * 模块：search-adapter
 * 需求：1.2
 */
@Component("duckduckgoAdapter")
public class DuckDuckGoAdapter implements SearchEngineAdapter {

    private static final Logger logger = LoggerFactory.getLogger(DuckDuckGoAdapter.class);
    
    private static final String ENGINE_NAME = "duckduckgo";
    private static final String VERSION = "1.0";
    private static final String BASE_URL = "https://duckduckgo.com/";
    
    // 验证码检测选择器
    private static final String CAPTCHA_SELECTOR = "form#captcha-form, div.captcha-container";
    
    // Cookie 同意框选择器
    private static final String COOKIE_CONSENT_SELECTOR = "button.js-cookie-consent-accept, button[data-testid='cookie-consent-accept']";
    
    // 搜索结果容器选择器
    private static final String RESULT_CONTAINER_SELECTOR = "article[data-testid='result'], div.result";
    
    private final LocatorConfigLoader locatorConfigLoader;
    private final ResultParser resultParser;

    /**
     * 构造函数：注入依赖
     */
    public DuckDuckGoAdapter(LocatorConfigLoader locatorConfigLoader, ResultParser resultParser) {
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
     * - region -> kl（地区代码，如 us-en, cn-zh）
     * - safeSearch -> kp（-2=off, -1=moderate, 1=strict）
     * - timeRange -> df（时间过滤，如 d=day, w=week, m=month, y=year）
     * 
     * 注意：DuckDuckGo 不支持 maxResults 和 page 参数，
     * 需要通过滚动加载更多结果（本实现暂不支持）
     * 
     * @param query 搜索查询对象
     * @return 完整的搜索 URL
     */
    @Override
    public String buildRequestUrl(SearchQuery query) {
        logger.debug("构建 DuckDuckGo 搜索 URL，关键词: {}", query.keyword());
        
        StringBuilder url = new StringBuilder(BASE_URL);
        url.append("?q=").append(encodeUrl(query.keyword()));
        
        // 映射 region -> kl（地区代码）
        if (query.region() != null && !query.region().isEmpty()) {
            String klValue = mapRegionToKl(query.region());
            if (klValue != null) {
                url.append("&kl=").append(klValue);
            }
        }
        
        // 映射 safeSearch -> kp
        if (query.safeSearch() != null) {
            String kpValue = query.safeSearch() ? "1" : "-2";
            url.append("&kp=").append(kpValue);
        }
        
        // 映射 timeRange -> df
        if (query.timeRange() != null) {
            String dfValue = mapTimeRangeToDf(query.timeRange());
            if (dfValue != null) {
                url.append("&df=").append(dfValue);
            }
        }
        
        // 添加其他默认参数
        url.append("&ia=web"); // 指定搜索类型为网页
        
        String finalUrl = url.toString();
        logger.info("DuckDuckGo 搜索 URL 构建完成: {}", finalUrl);
        return finalUrl;
    }

    /**
     * 执行搜索操作
     * 
     * 流程：
     * 1. 导航到搜索 URL
     * 2. 处理弹窗（Cookie 同意框）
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
        logger.info("开始执行 DuckDuckGo 搜索，关键词: {}, 版本: {}", query.keyword(), VERSION);
        
        try {
            // 阶段 1：导航到搜索 URL
            String searchUrl = buildRequestUrl(query);
            logger.debug("导航到 URL: {}", searchUrl);
            driver.navigate(searchUrl);
            
            // 阶段 2：处理弹窗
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
            
            logger.info("DuckDuckGo 搜索完成，提取到 {} 个结果", results.size());
            return results;
            
        } catch (CaptchaDetectedException e) {
            // 验证码异常直接抛出
            throw e;
        } catch (Exception e) {
            logger.error("执行 DuckDuckGo 搜索时出错: {}", e.getMessage(), e);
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
     * 1. 查找验证码表单元素
     * 2. 检查 URL 是否包含验证码关键词
     * 3. 检查页面内容是否包含验证码提示文本
     * 
     * 注意：DuckDuckGo 较少出现验证码，但在异常流量时可能触发
     * 
     * @param driver BrowserDriver 实例
     * @return true 如果检测到验证码
     */
    @Override
    public boolean detectCaptcha(BrowserDriver driver) {
        try {
            logger.debug("检测验证码...");
            
            // 策略 1：查找验证码元素
            List<WebElement> captchaElements = driver.findElements(Locator.css(CAPTCHA_SELECTOR));
            if (!captchaElements.isEmpty()) {
                logger.warn("检测到验证码元素");
                return true;
            }
            
            // 策略 2：检查 URL 是否包含验证码关键词
            String currentUrl = driver.getCurrentUrl();
            if (currentUrl.contains("captcha") || 
                currentUrl.contains("verify") ||
                currentUrl.contains("challenge")) {
                logger.warn("URL 包含验证码关键词: {}", currentUrl);
                return true;
            }
            
            // 策略 3：检查页面内容是否包含验证码提示文本
            String pageSource = driver.getPageSource();
            if (pageSource.contains("Please verify") ||
                pageSource.contains("captcha") ||
                pageSource.contains("security check")) {
                logger.warn("页面内容包含验证码提示文本");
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
     * 处理弹窗（Cookie 同意框）
     * 
     * 处理策略：
     * 1. 等待弹窗出现
     * 2. 查找并点击 Cookie 同意按钮
     * 3. 等待弹窗消失
     * 
     * 注意：DuckDuckGo 的弹窗较少，主要是 Cookie 同意框
     * 
     * @param driver BrowserDriver 实例
     */
    public void handlePopups(BrowserDriver driver) {
        try {
            logger.debug("处理弹窗...");
            
            // 等待弹窗出现
            Thread.sleep(1000);
            
            // 处理 Cookie 同意框
            handleCookieConsent(driver);
            
            logger.debug("弹窗处理完成");
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("处理弹窗时被中断: {}", e.getMessage());
        } catch (Exception e) {
            logger.debug("处理弹窗时出错: {}", e.getMessage());
            // 弹窗处理失败不影响主流程
        }
    }

    /**
     * 处理 Cookie 同意框
     */
    private void handleCookieConsent(BrowserDriver driver) {
        try {
            List<WebElement> consentButtons = driver.findElements(Locator.css(COOKIE_CONSENT_SELECTOR));
            
            if (!consentButtons.isEmpty()) {
                logger.info("找到 Cookie 同意按钮，点击...");
                
                for (WebElement button : consentButtons) {
                    try {
                        if (button.isDisplayed()) {
                            button.click();
                            logger.info("成功点击 Cookie 同意按钮");
                            Thread.sleep(500);
                            break;
                        }
                    } catch (Exception e) {
                        logger.debug("点击按钮失败，尝试下一个: {}", e.getMessage());
                    }
                }
            } else {
                logger.debug("未找到 Cookie 同意框");
            }
        } catch (Exception e) {
            logger.debug("处理 Cookie 同意框时出错: {}", e.getMessage());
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
                WaitCondition.elementPresent(Locator.css(RESULT_CONTAINER_SELECTOR)),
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
     * 映射地区到 DuckDuckGo kl 参数
     * 
     * 映射规则：
     * - us -> us-en（美国英语）
     * - cn -> cn-zh（中国中文）
     * - uk -> uk-en（英国英语）
     * - de -> de-de（德国德语）
     * - fr -> fr-fr（法国法语）
     * - jp -> jp-jp（日本日语）
     * - 其他 -> null（使用默认地区）
     */
    private String mapRegionToKl(String region) {
        return switch (region.toLowerCase()) {
            case "us" -> "us-en";
            case "cn" -> "cn-zh";
            case "uk" -> "uk-en";
            case "de" -> "de-de";
            case "fr" -> "fr-fr";
            case "jp" -> "jp-jp";
            default -> null;
        };
    }

    /**
     * 映射时间范围到 DuckDuckGo df 参数
     * 
     * 映射规则：
     * - PAST_24H -> d（过去一天）
     * - PAST_WEEK -> w（过去一周）
     * - PAST_MONTH -> m（过去一月）
     * - PAST_YEAR -> y（过去一年）
     * - ANY -> null（不添加 df 参数）
     * 
     * 注意：DuckDuckGo 不支持 PAST_HOUR，将其映射为 PAST_24H
     */
    private String mapTimeRangeToDf(com.zhixiaoyuan.search.common.enums.TimeRange timeRange) {
        return switch (timeRange) {
            case PAST_HOUR -> "d"; // DuckDuckGo 不支持小时级别，使用天级别
            case PAST_24H -> "d";
            case PAST_WEEK -> "w";
            case PAST_MONTH -> "m";
            case PAST_YEAR -> "y";
            case ANY -> null;
        };
    }
}
