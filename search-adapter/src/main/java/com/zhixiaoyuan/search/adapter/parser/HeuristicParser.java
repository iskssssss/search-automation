package com.zhixiaoyuan.search.adapter.parser;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 启发式解析器
 * 
 * 设计特性 2：混合解析（启发式兜底）
 * 当配置的 CSS 选择器失效时，使用启发式算法遍历 DOM 树，
 * 寻找符合"搜索结果特征"的节点
 * 
 * 设计特性 6：性能优化（任务 17.3）
 * - 限制 DOM 遍历深度（最大 10 层）
 * - 使用并行流处理候选节点评分
 * - 引入早停机制（找到足够结果即停止）
 * - 缓存已评分的节点模式
 * 
 * 核心功能：
 * 1. DOM 树递归遍历（限制深度 10 层）
 * 2. 跳过无关节点（script、style、noscript）
 * 3. 候选节点特征识别和评分
 * 4. 返回高分节点列表
 * 
 * 模块：search-adapter
 */
@Component
public class HeuristicParser {
    
    private static final Logger logger = LoggerFactory.getLogger(HeuristicParser.class);
    
    // 遍历配置
    private static final int MAX_DEPTH = 10;  // 最大遍历深度
    private static final Set<String> SKIP_TAGS = Set.of(
        "script", "style", "noscript", "svg", "path", "iframe", "embed", "object"
    );
    
    // 性能优化配置（设计特性 6）
    private static final int EARLY_STOP_THRESHOLD = 50;  // 早停阈值：找到 50 个候选节点即停止
    private static final boolean ENABLE_PARALLEL_SCORING = true;  // 启用并行评分
    
    // 节点模式缓存（设计特性 6）
    // Key: 节点特征哈希（tagName + className + id）
    // Value: 评分结果
    private final Map<String, Integer> nodePatternCache = new ConcurrentHashMap<>();
    private static final int MAX_CACHE_SIZE = 1000;  // 最大缓存条目数
    
    /**
     * 遍历 DOM 树，查找候选搜索结果节点
     * 
     * 性能优化（设计特性 6）：
     * - 早停机制：找到足够的候选节点（50个）即停止遍历
     * 
     * @param driver BrowserDriver 实例
     * @return 候选节点列表
     */
    public List<WebElement> traverseDOM(BrowserDriver driver) {
        logger.info("开始启发式 DOM 树遍历（早停阈值: {}）", EARLY_STOP_THRESHOLD);
        
        List<WebElement> candidates = new ArrayList<>();
        
        try {
            // 从 body 元素开始遍历
            WebElement body = driver.findElement(Locator.css("body"));
            
            // 递归遍历（支持早停）
            traverseNode(body, 0, candidates);
            
            logger.info("DOM 树遍历完成，找到 {} 个候选节点", candidates.size());
            
        } catch (Exception e) {
            logger.error("DOM 树遍历失败", e);
        }
        
        return candidates;
    }
    
    /**
     * 递归遍历节点
     * 
     * 性能优化（设计特性 6）：
     * - 限制深度为 10 层，避免性能问题
     * - 早停机制：找到足够的候选节点即停止
     * 
     * @param element 当前节点
     * @param depth 当前深度
     * @param candidates 候选节点列表（输出参数）
     */
    private void traverseNode(WebElement element, int depth, List<WebElement> candidates) {
        // 早停机制：找到足够的候选节点即停止（设计特性 6）
        if (candidates.size() >= EARLY_STOP_THRESHOLD) {
            logger.debug("已找到 {} 个候选节点，达到早停阈值，停止遍历", candidates.size());
            return;
        }
        
        // 深度限制：避免性能问题（设计特性 6）
        if (depth > MAX_DEPTH) {
            logger.debug("达到最大遍历深度 {}，停止遍历", MAX_DEPTH);
            return;
        }
        
        try {
            // 获取标签名
            String tagName = element.getTagName().toLowerCase();
            
            // 跳过无关节点
            if (SKIP_TAGS.contains(tagName)) {
                logger.debug("跳过无关节点: {}", tagName);
                return;
            }
            
            // 检查是否为候选节点（初步筛选）
            if (isPotentialCandidate(element)) {
                candidates.add(element);
                logger.debug("发现候选节点: {} (深度: {})", tagName, depth);
            }
            
            // 递归遍历子节点
            List<WebElement> children = element.findElements(Locator.css("*"));  // 所有子元素
            
            for (WebElement child : children) {
                // 早停检查
                if (candidates.size() >= EARLY_STOP_THRESHOLD) {
                    break;
                }
                traverseNode(child, depth + 1, candidates);
            }
            
        } catch (Exception e) {
            // 忽略单个节点的错误，继续遍历
            logger.debug("遍历节点时出错: {}", e.getMessage());
        }
    }
    
    /**
     * 初步判断是否为潜在候选节点
     * 
     * 判断标准：
     * 1. 包含文本内容（长度 > 20）
     * 2. 包含链接元素（a 标签）
     * 3. 不是隐藏元素
     * 
     * @param element 节点
     * @return true 如果是潜在候选节点
     */
    private boolean isPotentialCandidate(WebElement element) {
        try {
            // 检查是否显示
            if (!element.isDisplayed()) {
                return false;
            }
            
            // 检查文本内容长度
            String text = element.getText();
            if (text == null || text.trim().length() < 20) {
                return false;
            }
            
            // 检查是否包含链接
            List<WebElement> links = element.findElements(Locator.css("a[href]"));
            
            if (links.isEmpty()) {
                return false;
            }
            
            return true;
            
        } catch (Exception e) {
            return false;
        }
    }


    // 评分配置
    private static final int SCORE_HEADING = 30;        // 包含 h1-h6 标签
    private static final int SCORE_LINK = 30;           // 包含 a[href] 链接
    private static final int SCORE_DESCRIPTION = 20;    // 包含描述性文本（长度 > 50）
    private static final int SCORE_CITE = 10;           // 包含 cite/span.url 元素
    private static final int SCORE_DEPTH = 10;          // 节点深度适中（3-6 层）
    private static final int SCORE_AD_PENALTY = -20;    // 包含广告标识
    private static final int MIN_SCORE_THRESHOLD = 50;  // 最低分数阈值

    /**
     * 对候选节点进行特征识别和评分
     *
     * 性能优化（设计特性 6）：
     * - 缓存已评分的节点模式，避免重复计算
     * 
     * 评分规则：
     * - 包含 h1-h6 标签：+30 分
     * - 包含 a[href] 链接：+30 分
     * - 包含描述性文本（长度 > 50）：+20 分
     * - 包含 cite/span.url 元素：+10 分
     * - 节点深度适中（3-6 层）：+10 分
     * - 包含广告标识（class/id 包含 "ad"/"sponsor"）：-20 分
     *
     * @param element 候选节点
     * @param depth 节点深度
     * @return 节点得分
     */
    public int scoreCandidate(WebElement element, int depth) {
        // 性能优化：检查缓存（设计特性 6）
        String patternKey = generatePatternKey(element);
        if (patternKey != null && nodePatternCache.containsKey(patternKey)) {
            int cachedScore = nodePatternCache.get(patternKey);
            logger.debug("使用缓存的评分: {} (pattern: {})", cachedScore, patternKey);
            return cachedScore;
        }
        
        int score = 0;

        try {
            // 1. 检查是否包含 h1-h6 标签：+30 分
            if (containsHeading(element)) {
                score += SCORE_HEADING;
                logger.debug("包含标题标签: +{}", SCORE_HEADING);
            }

            // 2. 检查是否包含 a[href] 链接：+30 分
            if (containsLink(element)) {
                score += SCORE_LINK;
                logger.debug("包含链接: +{}", SCORE_LINK);
            }

            // 3. 检查是否包含描述性文本（长度 > 50）：+20 分
            if (containsDescriptiveText(element)) {
                score += SCORE_DESCRIPTION;
                logger.debug("包含描述性文本: +{}", SCORE_DESCRIPTION);
            }

            // 4. 检查是否包含 cite/span.url 元素：+10 分
            if (containsCiteOrUrl(element)) {
                score += SCORE_CITE;
                logger.debug("包含 cite/url 元素: +{}", SCORE_CITE);
            }

            // 5. 检查节点深度是否适中（3-6 层）：+10 分
            if (isOptimalDepth(depth)) {
                score += SCORE_DEPTH;
                logger.debug("节点深度适中 ({}): +{}", depth, SCORE_DEPTH);
            }

            // 6. 检查是否包含广告标识：-20 分
            if (containsAdIndicator(element)) {
                score += SCORE_AD_PENALTY;
                logger.debug("包含广告标识: {}", SCORE_AD_PENALTY);
            }

            logger.debug("候选节点总分: {}", score);
            
            // 性能优化：缓存评分结果（设计特性 6）
            if (patternKey != null) {
                cacheNodePattern(patternKey, score);
            }

        } catch (Exception e) {
            logger.debug("评分过程出错: {}", e.getMessage());
        }

        return score;
    }
    
    /**
     * 生成节点模式键（用于缓存）
     * 
     * 基于节点的标签名、class 和 id 生成唯一键
     * 
     * @param element 节点
     * @return 模式键，如果无法生成返回 null
     */
    private String generatePatternKey(WebElement element) {
        try {
            String tagName = element.getTagName();
            String className = element.getAttribute("class");
            String id = element.getAttribute("id");
            
            // 生成简单的哈希键
            return String.format("%s|%s|%s", 
                tagName != null ? tagName : "",
                className != null ? className : "",
                id != null ? id : ""
            );
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 缓存节点模式评分
     * 
     * 限制缓存大小，避免内存溢出
     * 
     * @param patternKey 模式键
     * @param score 评分
     */
    private void cacheNodePattern(String patternKey, int score) {
        // 限制缓存大小
        if (nodePatternCache.size() >= MAX_CACHE_SIZE) {
            // 简单策略：清空缓存（生产环境可使用 LRU）
            logger.debug("节点模式缓存已满，清空缓存");
            nodePatternCache.clear();
        }
        
        nodePatternCache.put(patternKey, score);
        logger.debug("缓存节点模式评分: {} -> {}", patternKey, score);
    }
    
    /**
     * 清空节点模式缓存
     * 
     * 用于测试或手动清理
     */
    public void clearCache() {
        nodePatternCache.clear();
        logger.info("节点模式缓存已清空");
    }
    
    /**
     * 获取缓存统计信息
     * 
     * @return 缓存大小
     */
    public int getCacheSize() {
        return nodePatternCache.size();
    }

    /**
     * 检查是否包含 h1-h6 标签
     */
    private boolean containsHeading(WebElement element) {
        try {
            for (int i = 1; i <= 6; i++) {
                List<WebElement> headings = element.findElements(Locator.css("h" + i));
                if (!headings.isEmpty()) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查是否包含 a[href] 链接
     */
    private boolean containsLink(WebElement element) {
        try {
            List<WebElement> links = element.findElements(Locator.css("a[href]"));
            return !links.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查是否包含描述性文本（长度 > 50）
     */
    private boolean containsDescriptiveText(WebElement element) {
        try {
            String text = element.getText();
            if (text == null) {
                return false;
            }

            // 移除多余空白符
            text = text.trim().replaceAll("\\s+", " ");

            return text.length() > 50;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查是否包含 cite 或 span.url 元素
     */
    private boolean containsCiteOrUrl(WebElement element) {
        try {
            // 检查 cite 元素
            List<WebElement> cites = element.findElements(Locator.css("cite"));
            if (!cites.isEmpty()) {
                return true;
            }

            // 检查 span.url 元素
            List<WebElement> urlSpans = element.findElements(Locator.css("span.url"));
            if (!urlSpans.isEmpty()) {
                return true;
            }

            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查节点深度是否适中（3-6 层）
     */
    private boolean isOptimalDepth(int depth) {
        return depth >= 3 && depth <= 6;
    }

    /**
     * 检查是否包含广告标识
     *
     * 检查 class 和 id 属性是否包含 "ad"、"sponsor"、"advertisement" 等关键词
     */
    private boolean containsAdIndicator(WebElement element) {
        try {
            // 获取 class 属性
            String className = element.getAttribute("class");
            if (className != null && containsAdKeyword(className.toLowerCase())) {
                return true;
            }

            // 获取 id 属性
            String id = element.getAttribute("id");
            if (id != null && containsAdKeyword(id.toLowerCase())) {
                return true;
            }

            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查字符串是否包含广告关键词
     */
    private boolean containsAdKeyword(String text) {
        return text.contains("ad") ||
               text.contains("sponsor") ||
               text.contains("advertisement") ||
               text.contains("promoted");
    }

    /**
     * 检查节点得分是否达到最低阈值
     */
    public boolean meetsMinimumScore(int score) {
        return score >= MIN_SCORE_THRESHOLD;
    }

    /**
     * 获取最低分数阈值
     */
    public int getMinimumScoreThreshold() {
        return MIN_SCORE_THRESHOLD;
    }


    // 排序和筛选配置
    private static final int DEFAULT_TOP_N = 10;  // 默认返回前 N 个高分节点

    /**
     * 候选节点评分结果（内部类）
     *
     * 用于存储节点及其评分，便于排序
     */
    public static class ScoredCandidate implements Comparable<ScoredCandidate> {
        private final WebElement element;
        private final int score;
        private final int depth;

        public ScoredCandidate(WebElement element, int score, int depth) {
            this.element = element;
            this.score = score;
            this.depth = depth;
        }

        public WebElement getElement() {
            return element;
        }

        public int getScore() {
            return score;
        }

        public int getDepth() {
            return depth;
        }

        @Override
        public int compareTo(ScoredCandidate other) {
            // 按分数降序排序（分数高的排在前面）
            return Integer.compare(other.score, this.score);
        }

        @Override
        public String toString() {
            return String.format("ScoredCandidate{score=%d, depth=%d}", score, depth);
        }
    }

    /**
     * 对候选节点进行评分、排序和筛选
     *
     * 性能优化（设计特性 6）：
     * - 使用并行流处理候选节点评分，提升性能
     * 
     * 处理流程：
     * 1. 对所有候选节点进行评分（并行处理）
     * 2. 按分数降序排序
     * 3. 过滤掉分数低于阈值的节点
     * 4. 返回前 N 个高分节点（默认 10 个）
     *
     * @param candidates 候选节点列表
     * @param topN 返回的最大节点数（传入 null 或 0 使用默认值 10）
     * @return 排序和筛选后的高分节点列表
     */
    public List<ScoredCandidate> scoreAndFilterCandidates(List<WebElement> candidates, Integer topN) {
        logger.info("开始对 {} 个候选节点进行评分和筛选（并行处理: {}）", 
            candidates.size(), ENABLE_PARALLEL_SCORING);

        // 使用默认值
        int maxResults = (topN == null || topN <= 0) ? DEFAULT_TOP_N : topN;

        // 性能优化：使用并行流处理候选节点评分（设计特性 6）
        List<ScoredCandidate> scoredCandidates;
        
        if (ENABLE_PARALLEL_SCORING && candidates.size() > 10) {
            // 并行评分（适用于大量候选节点）
            scoredCandidates = candidates.parallelStream()
                .map(element -> {
                    try {
                        // 计算深度（简化：使用索引作为近似深度）
                        int depth = estimateDepth(element);
                        
                        // 评分
                        int score = scoreCandidate(element, depth);
                        
                        // 只保留达到最低阈值的节点
                        if (meetsMinimumScore(score)) {
                            logger.debug("候选节点评分: {} (深度: {})", score, depth);
                            return new ScoredCandidate(element, score, depth);
                        } else {
                            logger.debug("候选节点评分: {} 低于阈值 {}，已过滤", score, MIN_SCORE_THRESHOLD);
                            return null;
                        }
                        
                    } catch (Exception e) {
                        logger.debug("评分候选节点时出错: {}", e.getMessage());
                        return null;
                    }
                })
                .filter(candidate -> candidate != null)  // 过滤掉 null
                .collect(Collectors.toList());
                
        } else {
            // 串行评分（适用于少量候选节点）
            scoredCandidates = new ArrayList<>();
            
            for (int i = 0; i < candidates.size(); i++) {
                WebElement element = candidates.get(i);
                
                try {
                    // 计算深度（简化：使用索引作为近似深度）
                    int depth = estimateDepth(element);
                    
                    // 评分
                    int score = scoreCandidate(element, depth);
                    
                    // 只保留达到最低阈值的节点
                    if (meetsMinimumScore(score)) {
                        scoredCandidates.add(new ScoredCandidate(element, score, depth));
                        logger.debug("候选节点 {} 评分: {} (深度: {})", i, score, depth);
                    } else {
                        logger.debug("候选节点 {} 评分: {} 低于阈值 {}，已过滤", i, score, MIN_SCORE_THRESHOLD);
                    }
                    
                } catch (Exception e) {
                    logger.debug("评分候选节点 {} 时出错: {}", i, e.getMessage());
                }
            }
        }

        logger.info("评分完成，{} 个节点达到最低阈值 {}", scoredCandidates.size(), MIN_SCORE_THRESHOLD);

        // 2. 按分数降序排序
        scoredCandidates.sort(ScoredCandidate::compareTo);

        logger.debug("排序完成，分数范围: {} - {}",
            scoredCandidates.isEmpty() ? 0 : scoredCandidates.get(0).getScore(),
            scoredCandidates.isEmpty() ? 0 : scoredCandidates.get(scoredCandidates.size() - 1).getScore()
        );

        // 3. 返回前 N 个高分节点
        List<ScoredCandidate> topCandidates = scoredCandidates.stream()
            .limit(maxResults)
            .toList();

        logger.info("筛选完成，返回前 {} 个高分节点", topCandidates.size());

        // 输出详细信息
        if (!topCandidates.isEmpty()) {
            logger.info("高分节点分数分布:");
            for (int i = 0; i < topCandidates.size(); i++) {
                ScoredCandidate candidate = topCandidates.get(i);
                logger.info("  排名 {}: 分数 {} (深度 {})", i + 1, candidate.getScore(), candidate.getDepth());
            }
        }

        return topCandidates;
    }

    /**
     * 对候选节点进行评分、排序和筛选（使用默认 topN = 10）
     *
     * @param candidates 候选节点列表
     * @return 排序和筛选后的高分节点列表
     */
    public List<ScoredCandidate> scoreAndFilterCandidates(List<WebElement> candidates) {
        return scoreAndFilterCandidates(candidates, DEFAULT_TOP_N);
    }

    /**
     * 估算节点深度
     *
     * 通过计算从根节点到当前节点的父节点数量来估算深度
     * 注意：由于 WebElement 接口不支持 executeScript，这里使用简化的估算方法
     *
     * @param element 节点
     * @return 估算的深度（默认返回 5）
     */
    private int estimateDepth(WebElement element) {
        // 简化实现：返回默认深度
        // 在实际使用中，可以通过 BrowserDriver 的 executeScript 方法计算真实深度
        // 或者在遍历时记录深度信息
        return 5;
    }

    /**
     * 获取默认返回的节点数量
     */
    public int getDefaultTopN() {
        return DEFAULT_TOP_N;
    }


    /**
     * 从启发式节点提取结构化数据
     *
     * 提取规则：
     * 1. 标题：优先级 h3 > h2 > h1 > a
     * 2. URL：查找 a[href] 元素
     * 3. 描述：移除标题后的剩余文本
     * 4. 显示 URL：查找 cite 或 span.url 元素
     * 5. 生成 SearchResult 对象（标记 parsedBy="heuristic"）
     *
     * @param scoredCandidates 评分后的候选节点列表
     * @param keyword 搜索关键词（用于生成 ID）
     * @param engine 搜索引擎名称
     * @return 结构化搜索结果列表
     */
    public List<com.zhixiaoyuan.search.domain.model.SearchResult> extractStructuredData(
        List<ScoredCandidate> scoredCandidates,
        String keyword,
        String engine
    ) {
        logger.info("开始从 {} 个启发式节点提取结构化数据", scoredCandidates.size());

        List<com.zhixiaoyuan.search.domain.model.SearchResult> results = new ArrayList<>();

        for (int i = 0; i < scoredCandidates.size(); i++) {
            ScoredCandidate candidate = scoredCandidates.get(i);
            WebElement element = candidate.getElement();

            try {
                // 1. 提取标题（优先级：h3 > h2 > h1 > a）
                String title = extractTitle(element);
                if (title == null || title.trim().isEmpty()) {
                    logger.debug("候选节点 {} 无法提取标题，跳过", i);
                    continue;
                }

                // 2. 提取 URL（查找 a[href] 元素）
                String url = extractUrl(element);
                if (url == null || url.trim().isEmpty()) {
                    logger.debug("候选节点 {} 无法提取 URL，跳过", i);
                    continue;
                }

                // 3. 提取描述（移除标题后的剩余文本）
                String description = extractDescription(element, title);

                // 4. 提取显示 URL（查找 cite 或 span.url 元素）
                String displayUrl = extractDisplayUrl(element);

                // 5. 生成 SearchResult 对象
                com.zhixiaoyuan.search.domain.model.SearchResult result =
                    new com.zhixiaoyuan.search.domain.model.SearchResult(
                        com.zhixiaoyuan.search.domain.model.SearchResult.generateId(url, keyword),
                        title,
                        url,
                        description,
                        displayUrl,
                        i + 1,  // position（从 1 开始）
                        engine,
                        false,  // isAd（启发式解析的结果默认不是广告）
                        Map.of("parsedBy", "heuristic", "score", candidate.getScore()),  // rich_snippet 标记解析方式
                        java.time.Instant.now()
                    );

                results.add(result);

                logger.debug("成功提取候选节点 {}: title={}, url={}", i, title, url);

            } catch (Exception e) {
                logger.warn("提取候选节点 {} 的结构化数据时出错: {}", i, e.getMessage());
            }
        }

        logger.info("启发式提取完成，成功提取 {} 个结构化结果", results.size());

        return results;
    }

    /**
     * 提取标题
     *
     * 优先级：h3 > h2 > h1 > a
     *
     * @param element 候选节点
     * @return 标题文本，如果未找到返回 null
     */
    private String extractTitle(WebElement element) {
        try {
            // 优先级 1: h3
            List<WebElement> h3Elements = element.findElements(Locator.css("h3"));
            if (!h3Elements.isEmpty()) {
                String text = h3Elements.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            // 优先级 2: h2
            List<WebElement> h2Elements = element.findElements(Locator.css("h2"));
            if (!h2Elements.isEmpty()) {
                String text = h2Elements.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            // 优先级 3: h1
            List<WebElement> h1Elements = element.findElements(Locator.css("h1"));
            if (!h1Elements.isEmpty()) {
                String text = h1Elements.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            // 优先级 4: a（链接文本）
            List<WebElement> linkElements = element.findElements(Locator.css("a[href]"));
            if (!linkElements.isEmpty()) {
                String text = linkElements.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            return null;

        } catch (Exception e) {
            logger.debug("提取标题时出错: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 提取 URL
     *
     * 查找第一个 a[href] 元素的 href 属性
     *
     * @param element 候选节点
     * @return URL，如果未找到返回 null
     */
    private String extractUrl(WebElement element) {
        try {
            List<WebElement> linkElements = element.findElements(Locator.css("a[href]"));

            if (!linkElements.isEmpty()) {
                String href = linkElements.get(0).getAttribute("href");

                if (href != null && !href.trim().isEmpty()) {
                    // 过滤掉无效的 URL（如 javascript:void(0)）
                    if (href.startsWith("http://") || href.startsWith("https://")) {
                        return href.trim();
                    }
                }
            }

            return null;

        } catch (Exception e) {
            logger.debug("提取 URL 时出错: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 提取描述
     *
     * 移除标题后的剩余文本
     *
     * @param element 候选节点
     * @param title 已提取的标题（用于从文本中移除）
     * @return 描述文本，如果未找到返回 null
     */
    private String extractDescription(WebElement element, String title) {
        try {
            // 获取节点的完整文本
            String fullText = element.getText();

            if (fullText == null || fullText.trim().isEmpty()) {
                return null;
            }

            // 清洗文本
            fullText = cleanText(fullText);

            // 移除标题部分
            if (title != null && !title.isEmpty()) {
                fullText = fullText.replace(title, "");
            }

            // 移除显示 URL 部分（如果存在）
            String displayUrl = extractDisplayUrl(element);
            if (displayUrl != null && !displayUrl.isEmpty()) {
                fullText = fullText.replace(displayUrl, "");
            }

            // 清理多余空白符
            fullText = fullText.trim().replaceAll("\\s+", " ");

            // 如果描述太短，返回 null
            if (fullText.length() < 10) {
                return null;
            }

            // 限制描述长度（最多 500 字符）
            if (fullText.length() > 500) {
                fullText = fullText.substring(0, 497) + "...";
            }

            return fullText;

        } catch (Exception e) {
            logger.debug("提取描述时出错: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 提取显示 URL
     *
     * 查找 cite 或 span.url 元素
     *
     * @param element 候选节点
     * @return 显示 URL，如果未找到返回 null
     */
    private String extractDisplayUrl(WebElement element) {
        try {
            // 优先查找 cite 元素
            List<WebElement> citeElements = element.findElements(Locator.css("cite"));
            if (!citeElements.isEmpty()) {
                String text = citeElements.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            // 查找 span.url 元素
            List<WebElement> urlSpans = element.findElements(Locator.css("span.url"));
            if (!urlSpans.isEmpty()) {
                String text = urlSpans.get(0).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return cleanText(text);
                }
            }

            return null;

        } catch (Exception e) {
            logger.debug("提取显示 URL 时出错: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 清洗文本
     *
     * 移除多余空白符、换行符、制表符
     *
     * @param text 原始文本
     * @return 清洗后的文本
     */
    private String cleanText(String text) {
        if (text == null) {
            return null;
        }

        // 移除多余空白符
        text = text.trim();

        // 替换换行符和制表符为空格
        text = text.replaceAll("[\\n\\r\\t]+", " ");

        // 合并多个连续空格为一个
        text = text.replaceAll("\\s+", " ");

        return text.trim();
    }

}
