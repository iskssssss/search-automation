package com.zhixiaoyuan.search.adapter.impl.bing;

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
 * Bing 搜索适配器
 * 
 * 实现 Bing 搜索引擎的自动化操作，包括：
 * 1. 构建搜索请求 URL（参数映射）
 * 2. 执行搜索操作（导航、等待、解析）
 * 3. 检测验证码
 * 4. 处理弹窗（Cookie 同意框）
 * 
 * 模块：search-adapter
 * 需求：1.2
 */
@Component("bingAdapter")
public class BingAdapter implements SearchEngineAdapter {

    private static final Logger logger = LoggerFactory.getLogger(BingAdapter.class);
    
    private static final String ENGINE_NAME = "bing";
    private static final String VERSION = "1.0";
    private static final String BASE_URL = "https://www.bing.com/search";
    
    // 验证码检测选择器
    private static final String CAPTCHA_SELECTOR = "form#captchaForm, div#enforcementFrame, iframe[src*='funcaptcha']";
    
    // Cookie 同意框选择器
    private static final String COOKIE_CONSENT_SELECTOR = "button#bnp_btn_accept, button[id*='accept'], div#bnp_container button";
    
    // 搜索结果容器选择器
    private static final String RESULT_CONTAINER_SELECTOR = "li.b_algo, ol#b_results li";
    
    private final LocatorConfigLoader locatorConfigLoader;
    private final ResultParser resultParser;

    /**
     * 构造函数：注入依赖
     */
    public BingAdapter(LocatorConfigLoader locatorConfigLoader, ResultParser resultParser) {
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
     * - maxResults -> count
     * - page -> first（Bing 使用 first 参数表示起始位置）
     * - language -> setlang
     * - region -> cc（country code）
     * - timeRange -> filters
     * - safeSearch -> adlt
     * 
     * @param query 搜索查询对象
     * @return 完整的搜索 URL
     */
    @Override
    public String buildRequestUrl(SearchQuery query) {
        logger.debug("构建 Bing 搜索 URL，关键词: {}", query.keyword());
        
        StringBuilder url = new StringBuilder(BASE_URL);
        url.append("?q=").append(encodeUrl(query.keyword()));
        
        // 映射 maxResults -> count
        if (query.maxResults() != null) {
            url.append("&count=").append(query.maxResults());
        }
        
        // 映射 page -> first（Bing 使用 first 参数表示起始位置）
        if (query.page() != null && query.page() > 1) {
            int first = (query.page() - 1) * (query.maxResults() != null ? query.maxResults() : 10) + 1;
            url.append("&first=").append(first);
        }
        
        // 映射 language -> setlang
        if (query.language() != null && !query.language().isEmpty()) {
            url.append("&setlang=").append(query.language());
        }
        
        // 映射 region -> cc
        if (query.region() != null && !query.region().isEmpty()) {
            url.append("&cc=").append(query.region());
        }
        
        // 映射 timeRange -> filters
        if (query.timeRange() != null) {
            String filterValue = mapTimeRangeToFilter(query.timeRange());
            if (filterValue != null) {
                url.append("&filters=").append(filterValue);
            }
        }
        
        // 映射 safeSearch -> adlt
        if (query.safeSearch() != null && query.safeSearch()) {
            url.append("&adlt=strict");
        }
        
        String finalUrl = url.toString();
        logger.info("Bing 搜索 URL 构建完成: {}", finalUrl);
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
        logger.info("开始执行 Bing 搜索，关键词: {}, 版本: {}", query.keyword(), VERSION);
        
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
            
            logger.info("Bing 搜索完成，提取到 {} 个结果", results.size());
            return results;
            
        } catch (CaptchaDetectedException e) {
            // 验证码异常直接抛出
            throw e;
        } catch (Exception e) {
            logger.error("执行 Bing 搜索时出错: {}", e.getMessage(), e);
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
     * 1. 查找验证码表单元素（form#captchaForm）
     * 2. 查找 FunCaptcha iframe（iframe[src*='funcaptcha']）
     * 3. 检查 URL 是否包含验证码关键词
     * 4. 检查页面内容是否包含验证码提示文本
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
                currentUrl.contains("challenge") ||
                currentUrl.contains("verify")) {
                logger.warn("URL 包含验证码关键词: {}", currentUrl);
                return true;
            }
            
            // 策略 3：检查页面内容是否包含验证码提示文本
            String pageSource = driver.getPageSource();
            if (pageSource.contains("To continue, please type the characters") ||
                pageSource.contains("Security Check") ||
                pageSource.contains("验证码") ||
                pageSource.contains("安全检查")) {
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
     * 2. 查找 Cookie 同意按钮
     * 3. 如果找到，点击按钮
     * 4. 等待弹窗消失
     * 
     * @param driver BrowserDriver 实例
     */
    public void handlePopups(BrowserDriver driver) {
        try {
            logger.debug("处理 Cookie 同意框...");
            
            // 等待弹窗出现
            Thread.sleep(1500);
            
            // 查找 Cookie 同意按钮
            List<WebElement> consentButtons = driver.findElements(Locator.css(COOKIE_CONSENT_SELECTOR));
            
            if (!consentButtons.isEmpty()) {
                logger.info("找到 Cookie 同意按钮，点击...");
                
                // 尝试点击第一个可见的按钮
                for (WebElement button : consentButtons) {
                    try {
                        if (button.isDisplayed()) {
                            button.click();
                            logger.info("成功点击 Cookie 同意按钮");
                            break;
                        }
                    } catch (Exception e) {
                        logger.debug("点击按钮失败，尝试下一个: {}", e.getMessage());
                    }
                }
                
                // 等待弹窗消失
                Thread.sleep(800);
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
     * 映射时间范围到 Bing filters 参数
     * 
     * 映射规则：
     * - PAST_HOUR -> ex1:"ez1"
     * - PAST_24H -> ex1:"ez2"
     * - PAST_WEEK -> ex1:"ez3"
     * - PAST_MONTH -> ex1:"ez4"
     * - PAST_YEAR -> ex1:"ez5"
     * - ANY -> null（不添加 filters 参数）
     */
    private String mapTimeRangeToFilter(com.zhixiaoyuan.search.common.enums.TimeRange timeRange) {
        return switch (timeRange) {
            case PAST_HOUR -> "ex1:\"ez1\"";
            case PAST_24H -> "ex1:\"ez2\"";
            case PAST_WEEK -> "ex1:\"ez3\"";
            case PAST_MONTH -> "ex1:\"ez4\"";
            case PAST_YEAR -> "ex1:\"ez5\"";
            case ANY -> null;
        };
    }
}
