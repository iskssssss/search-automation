package com.zhixiaoyuan.search.adapter.parser;

import com.zhixiaoyuan.search.adapter.config.EngineLocators;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 结果解析器
 * 
 * 设计特性 2：混合解析策略（主策略 + 兜底策略）
 * 
 * 主策略：使用配置的 CSS 选择器提取结果
 * 兜底策略：CSS 选择器提取结果为空时触发启发式解析
 * 
 * 核心功能：
 * 1. 使用配置的 CSS 选择器提取结果容器
 * 2. 从每个容器中提取 title、url、description 等字段
 * 3. 实现 HTML 清洗逻辑（去除标签、脚本、空白符）
 * 4. 实现字段提取逻辑（支持可选字段返回 null）
 * 5. 实现广告识别逻辑
 * 6. 实现容错机制（部分字段缺失返回 null 而不是抛出异常）
 * 
 * 模块：search-adapter
 * 需求：2.1, 2.2, 2.4, 2.5, 2.7
 */
@Component
public class ResultParser {

    private static final Logger logger = LoggerFactory.getLogger(ResultParser.class);

    // 失败率告警阈值
    private static final double FAILURE_RATE_ALERT_THRESHOLD = 0.5;

    private final HeuristicParser heuristicParser;

    /**
     * 构造函数：注入启发式解析器
     */
    public ResultParser(HeuristicParser heuristicParser) {
        this.heuristicParser = heuristicParser;
    }

    /**
     * 使用混合解析策略解析搜索结果
     * <p>
     * 设计特性 2：混合解析策略
     * - 主策略：使用配置的 CSS 选择器提取结果
     * - 兜底策略：CSS 选择器提取结果为空时触发启发式解析
     * - 记录 WARN 日志提示 Locator 配置可能已过期
     * - 返回启发式解析的结果
     *
     * @param driver   BrowserDriver 实例
     * @param locators 定位器配置
     * @param keyword  搜索关键词（用于生成 ID）
     * @param engine   搜索引擎名称
     * @return 结构化搜索结果列表
     */
    public List<SearchResult> parseResults(
            BrowserDriver driver,
            EngineLocators locators,
            String keyword,
            String engine
    ) {
        logger.info("开始使用混合解析策略解析搜索结果 (引擎: {}, 版本: {})",
                locators.engine(), locators.version());

        // 主策略：使用 CSS 选择器解析
        ParseResult primaryResult = parseByCssSelectors(driver, locators, keyword, engine);

        // 如果主策略成功，直接返回
        if (!primaryResult.results.isEmpty()) {
            return primaryResult.results;
        }

        // 主策略失败，触发兜底策略
        return handlePrimaryStrategyFailure(driver, keyword, engine, locators, primaryResult);
    }

    /**
     * 处理主策略失败的情况
     * <p>
     * 优化点：
     * - 区分"未找到容器"和"容器解析失败"两种情况
     * - 只有在真正需要时才触发启发式解析
     * - 降低兜底成功时的告警等级
     */
    private List<SearchResult> handlePrimaryStrategyFailure(
            BrowserDriver driver,
            String keyword,
            String engine,
            EngineLocators locators,
            ParseResult primaryResult
    ) {
        // 如果是因为未找到容器导致的失败，记录原因并尝试兜底
        if (primaryResult.noContainersFound) {
            logger.warn("CSS 选择器未找到任何结果容器，触发启发式解析兜底策略");
            logger.warn("Locator 配置可能已过期，请检查配置文件: {}-{}.yaml",
                    locators.engine(), locators.version());
        } else {
            // 找到了容器但全部解析失败
            logger.warn("CSS 选择器找到容器但全部解析失败，触发启发式解析兜底策略");
        }

        // 尝试启发式解析
        List<SearchResult> heuristicResults = parseByHeuristic(driver, keyword, engine);

        if (!heuristicResults.isEmpty()) {
            logger.info("【兜底成功】启发式解析成功，提取到 {} 个结果", heuristicResults.size());
            return heuristicResults;
        }

        // 兜底也失败
        logger.error("【完全失败】启发式解析也未能提取到结果，请检查页面结构");
        return List.of();
    }

    /**
     * 使用 CSS 选择器解析搜索结果（主策略）
     * <p>
     * 优化点：
     * - 清晰的阶段划分
     * - 早返回减少嵌套
     * - 失败率计算优化
     * - 日志参数顺序修复
     *
     * @return ParseResult 包含解析结果和元数据
     */
    private ParseResult parseByCssSelectors(
            BrowserDriver driver,
            EngineLocators locators,
            String keyword,
            String engine
    ) {
        logger.info("主策略：使用 CSS 选择器解析");

        // 阶段1：DOM 定位 - 获取容器选择器
        String containerSelector = locators.getSelector("result_container");
        if (isInvalidSelector(containerSelector)) {
            logger.error("结果容器选择器未配置");
            return ParseResult.noContainers();
        }

        logger.debug("结果容器选择器: {}", containerSelector);

        // 阶段1：DOM 定位 - 查找所有结果容器
        List<WebElement> containers = findContainers(driver, containerSelector);
        if (containers.isEmpty()) {
            logger.warn("未找到任何结果容器，CSS 选择器可能已失效: {}", containerSelector);
            return ParseResult.noContainers();
        }

        logger.info("找到 {} 个结果容器", containers.size());

        // 阶段2-4：字段抽取、结果过滤、文本清洗
        ParseResult result = extractAndCleanResults(containers, locators, keyword, engine);

        // 阶段5-6：失败率统计和告警决策
        evaluateAndLogParseQuality(result, locators);

        return result;
    }

    /**
     * 从容器列表中提取并清洗结果
     * <p>
     * 优化点：
     * - 将提取和清洗逻辑分离
     * - 容器存在即尝试构造结果，允许字段为 null
     */
    private ParseResult extractAndCleanResults(
            List<WebElement> containers,
            EngineLocators locators,
            String keyword,
            String engine
    ) {
        List<SearchResult> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (int i = 0; i < containers.size(); i++) {
            WebElement container = containers.get(i);
            int position = i + 1;

            try {
                SearchResult result = extractResultFromContainer(
                        container, locators, keyword, engine, position
                );

                if (result != null) {
                    results.add(result);
                    successCount++;
                    logger.debug("成功提取结果 {}: title={}", position, result.title());
                } else {
                    failureCount++;
                    logger.debug("结果容器 {} 提取失败（必需字段缺失），跳过", position);
                }

            } catch (Exception e) {
                failureCount++;
                logger.warn("提取结果容器 {} 时出错: {}, 继续处理下一个容器", position, e.getMessage());
            }
        }

        return new ParseResult(results, containers.size(), successCount, failureCount, false);
    }

    /**
     * 评估解析质量并记录日志/触发告警
     * <p>
     * 优化点：
     * - 修复失败率计算逻辑（避免除零）
     * - 修复日志参数顺序
     * - 优化告警触发条件
     */
    private void evaluateAndLogParseQuality(ParseResult result, EngineLocators locators) {
        int total = result.totalContainers;
        int success = result.successCount;
        int failure = result.failureCount;

        // 优化：避免除零错误
        if (total == 0) {
            logger.info("CSS 选择器解析完成，未找到任何容器");
            return;
        }

        double failureRate = (double) failure / total;

        // 修复：日志参数顺序严格匹配占位符
        logger.info("CSS 选择器解析完成，成功提取 {} 个结果，失败 {} 个，失败率: {}%",
                success, failure, failureRate * 100);

        // 优化：只有在成功数为 0 且总数 > 0 时才认为是 100% 失败
        boolean isCompleteFailure = (success == 0 && total > 0);

        // 优化：失败率超过阈值且不是完全失败时触发告警
        if (failureRate > FAILURE_RATE_ALERT_THRESHOLD && total > 0) {
            // 修复：日志参数顺序严格匹配占位符
            logger.error("【告警】解析失败率超过 50% (失败率: {}%)，DOM 结构可能已变更！" +
                            "引擎: {}, 版本: {}, 总容器数: {}, 失败数: {}",
                    failureRate * 100, locators.engine(), locators.version(), total, failure);
            logger.error("建议检查 Locator 配置文件: {}-{}.yaml",
                    locators.engine(), locators.version());
        }

        // 降级策略日志
        if (success > 0 && failure > 0) {
            logger.info("【降级策略】虽然部分容器解析失败，但返回已成功解析的 {} 个结果", success);
        }
    }

    /**
     * 使用启发式算法解析搜索结果（兜底策略）
     * <p>
     * 优化点：
     * - 早返回减少嵌套
     * - 明确区分不同失败阶段
     */
    private List<SearchResult> parseByHeuristic(
            BrowserDriver driver,
            String keyword,
            String engine
    ) {
        logger.info("兜底策略：使用启发式算法解析");

        try {
            // 阶段1：遍历 DOM 树，查找候选节点
            List<WebElement> candidates = heuristicParser.traverseDOM(driver);
            if (candidates.isEmpty()) {
                logger.warn("启发式遍历未找到任何候选节点");
                return List.of();
            }

            // 阶段2：对候选节点进行评分、排序和筛选
            List<HeuristicParser.ScoredCandidate> scoredCandidates =
                    heuristicParser.scoreAndFilterCandidates(candidates);
            if (scoredCandidates.isEmpty()) {
                logger.warn("启发式评分后无节点达到最低阈值");
                return List.of();
            }

            // 阶段3：从高分节点提取结构化数据
            List<SearchResult> results = heuristicParser.extractStructuredData(
                    scoredCandidates, keyword, engine
            );

            return results;

        } catch (Exception e) {
            logger.error("启发式解析失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * 从结果容器中提取结构化数据
     * <p>
     * 优化点：
     * - 清晰的阶段划分：提取 -> 清洗 -> 构造
     * - 允许可选字段为 null
     * - 早返回减少嵌套
     */
    private SearchResult extractResultFromContainer(
            WebElement container,
            EngineLocators locators,
            String keyword,
            String engine,
            int position
    ) {
        try {
            // 阶段1：提取原始字段
            RawFields raw = extractRawFields(container, locators);

            // 阶段2：验证必需字段
            if (!hasRequiredFields(raw)) {
                logger.debug("【容错】必需字段缺失，跳过该结果（需求 2.4）");
                return null;
            }

            // 阶段3：清洗文本字段
            CleanedFields cleaned = cleanFields(raw);

            // 阶段4：提取元数据
            Boolean isAd = detectAd(container, locators);
            Map<String, Object> richSnippet = extractRichSnippet(container, locators);

            // 阶段5：构造结果对象
            String id = SearchResult.generateId(cleaned.url, keyword);

            return new SearchResult(
                    id,
                    cleaned.title,
                    cleaned.url,
                    cleaned.description,
                    cleaned.displayUrl,
                    position,
                    engine,
                    isAd,
                    richSnippet,
                    Instant.now()
            );

        } catch (Exception e) {
            logger.warn("【容错】从容器提取结果时出错: {}，返回 null（需求 4.2）", e.getMessage());
            return null;
        }
    }

    /**
     * 提取原始字段（未清洗）
     */
    private RawFields extractRawFields(WebElement container, EngineLocators locators) {
        String title = extractField(container, locators, "title");
        String url = extractField(container, locators, "url");
        String description = extractField(container, locators, "description");
        String displayUrl = extractField(container, locators, "display_url");

        return new RawFields(title, url, description, displayUrl);
    }

    /**
     * 验证必需字段是否存在
     */
    private boolean hasRequiredFields(RawFields raw) {
        return raw.title != null && !raw.title.trim().isEmpty()
                && raw.url != null && !raw.url.trim().isEmpty();
    }

    /**
     * 清洗所有文本字段
     * <p>
     * 优化点：
     * - 统一的清洗流程
     * - 清洗顺序固定且可预测
     */
    private CleanedFields cleanFields(RawFields raw) {
        String title = cleanTextField(raw.title);
        String url = raw.url.trim();  // URL 只需 trim
        String description = cleanTextField(raw.description);
        String displayUrl = cleanTextField(raw.displayUrl);

        return new CleanedFields(title, url, description, displayUrl);
    }

    /**
     * 清洗单个文本字段
     * <p>
     * 优化点：
     * - 固定的清洗顺序
     * - 纯函数，无副作用
     * - 即使输入为空也不返回 null（返回空字符串或 null）
     */
    private String cleanTextField(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }

        // 阶段1：移除脚本和样式（Jsoup.clean 会处理）
        String cleaned = removeScriptsAndStyles(text);

        // 阶段2：移除 HTML 标签
        cleaned = removeHtmlTags(cleaned);

        // 阶段3：解码 HTML 实体（Jsoup 自动处理）
        cleaned = decodeHtmlEntities(cleaned);

        // 阶段4：规范化空白符
        cleaned = normalizeWhitespace(cleaned);

        return cleaned.isEmpty() ? null : cleaned;
    }

    /**
     * 移除脚本和样式标签
     * <p>
     * 优化点：使用 Jsoup.clean 统一处理
     */
    private String removeScriptsAndStyles(String html) {
        if (html == null) {
            return "";
        }
        // Jsoup.clean 会自动移除 script 和 style 标签
        return html;
    }

    /**
     * 移除 HTML 标签
     * <p>
     * 优化点：使用 Jsoup.clean 统一处理
     */
    private String removeHtmlTags(String html) {
        if (html == null) {
            return "";
        }

        try {
            // 使用 Jsoup 清洗 HTML，移除所有标签
            return Jsoup.clean(html, Safelist.none());
        } catch (Exception e) {
            logger.debug("移除 HTML 标签时出错: {}", e.getMessage());
            return html;
        }
    }

    /**
     * 解码 HTML 实体
     * <p>
     * 优化点：Jsoup.clean 已自动处理实体解码
     */
    private String decodeHtmlEntities(String text) {
        // Jsoup.clean 已经自动解码了 HTML 实体
        return text != null ? text : "";
    }

    /**
     * 规范化空白符
     * <p>
     * 优化点：
     * - 固定的处理顺序
     * - 纯函数
     */
    private String normalizeWhitespace(String text) {
        if (text == null) {
            return "";
        }

        // 去除前后空白符
        text = text.trim();

        // 将连续的空白符替换为单个空格
        text = text.replaceAll("\\s+", " ");

        return text;
    }

    /**
     * 从容器中提取指定字段
     * <p>
     * 优化点：
     * - 早返回减少嵌套
     * - 统一的错误处理
     */
    private String extractField(WebElement container, EngineLocators locators, String fieldName) {
        try {
            String selector = locators.getSelector(fieldName);
            if (isInvalidSelector(selector)) {
                logger.debug("【容错】字段 {} 的选择器未配置，返回 null（需求 2.4）", fieldName);
                return null;
            }

            List<WebElement> elements = container.findElements(Locator.css(selector));
            if (elements.isEmpty()) {
                logger.debug("【容错】字段 {} 未找到匹配元素，返回 null（需求 2.4）", fieldName);
                return null;
            }

            // 对于 URL 字段，提取 href 属性
            if ("url".equals(fieldName)) {
                String href = elements.get(0).getAttribute("href");
                return href != null ? href : elements.get(0).getText();
            }

            // 其他字段提取文本内容
            return elements.get(0).getText();

        } catch (Exception e) {
            logger.debug("【容错】提取字段 {} 时出错: {}，返回 null（需求 2.4）", fieldName, e.getMessage());
            return null;
        }
    }

    /**
     * 检测是否为广告结果
     * <p>
     * 优化点：
     * - 早返回减少嵌套
     * - 统一的检测逻辑
     */
    private Boolean detectAd(WebElement container, EngineLocators locators) {
        try {
            // 策略 1：检查配置的广告标识选择器
            if (hasAdIndicator(container, locators)) {
                logger.debug("通过广告标识选择器检测到广告");
                return true;
            }

            // 策略 2：检查 class 属性是否包含广告关键词
            String classAttr = container.getAttribute("class");
            if (containsAdKeyword(classAttr)) {
                logger.debug("通过 class 属性检测到广告: {}", classAttr);
                return true;
            }

            // 策略 3：检查 id 属性是否包含广告关键词
            String idAttr = container.getAttribute("id");
            if (containsAdKeyword(idAttr)) {
                logger.debug("通过 id 属性检测到广告: {}", idAttr);
                return true;
            }

            return false;

        } catch (Exception e) {
            logger.debug("广告检测时出错: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 检查是否存在广告标识选择器
     */
    private boolean hasAdIndicator(WebElement container, EngineLocators locators) {
        String adIndicatorSelector = locators.getSelector("ad_indicator");
        if (isInvalidSelector(adIndicatorSelector)) {
            return false;
        }

        List<WebElement> adElements = container.findElements(Locator.css(adIndicatorSelector));
        return !adElements.isEmpty();
    }

    /**
     * 检查字符串是否包含广告关键词
     * <p>
     * 优化点：
     * - 早返回减少嵌套
     * - 清晰的关键词列表
     */
    private boolean containsAdKeyword(String text) {
        if (text == null || text.trim().isEmpty()) {
            return false;
        }

        String lowerText = text.toLowerCase();

        // 英文广告关键词
        if (lowerText.contains("ad") ||
                lowerText.contains("ads") ||
                lowerText.contains("sponsor") ||
                lowerText.contains("sponsored") ||
                lowerText.contains("promotion") ||
                lowerText.contains("promo")) {
            return true;
        }

        // 中文广告关键词
        return text.contains("广告") || text.contains("赞助");
    }

    /**
     * 提取富文本片段（可选字段）
     * <p>
     * 优化点：
     * - 早返回减少嵌套
     * - 统一的提取逻辑
     */
    private Map<String, Object> extractRichSnippet(WebElement container, EngineLocators locators) {
        try {
            Map<String, Object> richSnippet = new HashMap<>();

            // 提取评分（可选）
            String rating = extractField(container, locators, "rich_snippet_rating");
            if (rating != null) {
                richSnippet.put("rating", rating);
            }

            // 提取价格（可选）
            String price = extractField(container, locators, "rich_snippet_price");
            if (price != null) {
                richSnippet.put("price", price);
            }

            // 如果没有任何富文本片段，返回 null
            if (richSnippet.isEmpty()) {
                logger.debug("【容错】未提取到任何富文本片段，返回 null（需求 2.4）");
                return null;
            }

            logger.debug("【容错】成功提取富文本片段: {}", richSnippet.keySet());
            return richSnippet;

        } catch (Exception e) {
            logger.debug("【容错】提取富文本片段时出错: {}，返回 null（需求 2.4）", e.getMessage());
            return null;
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 检查选择器是否无效
     */
    private boolean isInvalidSelector(String selector) {
        return selector == null || selector.trim().isEmpty();
    }

    /**
     * 查找容器元素
     */
    private List<WebElement> findContainers(BrowserDriver driver, String selector) {
        try {
            return driver.findElements(Locator.css(selector));
        } catch (Exception e) {
            logger.error("查找容器时出错: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * 清洗 HTML 内容（保留用于向后兼容）
     * <p>
     * 优化点：
     * - 委托给新的清洗方法
     * - 保持接口不变
     */
    private String cleanHtml(String html) {
        return cleanTextField(html);
    }

    // ==================== 内部数据类 ====================

    /**
     * 原始字段（未清洗）
     */
    private static class RawFields {
        final String title;
        final String url;
        final String description;
        final String displayUrl;

        RawFields(String title, String url, String description, String displayUrl) {
            this.title = title;
            this.url = url;
            this.description = description;
            this.displayUrl = displayUrl;
        }
    }

    /**
     * 清洗后的字段
     */
    private static class CleanedFields {
        final String title;
        final String url;
        final String description;
        final String displayUrl;

        CleanedFields(String title, String url, String description, String displayUrl) {
            this.title = title;
            this.url = url;
            this.description = description;
            this.displayUrl = displayUrl;
        }
    }

    /**
     * 解析结果（包含元数据）
     */
    private static class ParseResult {
        final List<SearchResult> results;
        final int totalContainers;
        final int successCount;
        final int failureCount;
        final boolean noContainersFound;

        ParseResult(List<SearchResult> results, int totalContainers,
                    int successCount, int failureCount, boolean noContainersFound) {
            this.results = results;
            this.totalContainers = totalContainers;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.noContainersFound = noContainersFound;
        }

        static ParseResult noContainers() {
            return new ParseResult(List.of(), 0, 0, 0, true);
        }
    }
}
