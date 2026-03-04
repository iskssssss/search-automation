package com.zhixiaoyuan.search.adapter.parser;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * HeuristicParser 单元测试
 * 
 * 测试 DOM 树遍历算法的核心功能：
 * 1. 递归遍历所有 DOM 节点
 * 2. 限制遍历深度（最大 10 层）
 * 3. 跳过 script、style、noscript 等无关节点
 * 
 * 模块：search-adapter
 */
class HeuristicParserTest {
    
    private HeuristicParser parser;
    
    @Mock
    private BrowserDriver mockDriver;
    
    @Mock
    private WebElement mockBody;
    
    @Mock
    private WebElement mockDiv;
    
    @Mock
    private WebElement mockScript;
    
    @Mock
    private WebElement mockLink;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        parser = new HeuristicParser();
    }
    
    @Test
    @DisplayName("应该成功遍历简单的 DOM 树")
    void shouldTraverseSimpleDOMTree() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("This is a test content with enough text to be considered");
        when(mockBody.findElements(any(Locator.class)))
            .thenReturn(Arrays.asList(mockDiv))  // 第一次调用返回子元素
            .thenReturn(Collections.emptyList()); // 第二次调用（查找链接）返回空
        
        when(mockDiv.getTagName()).thenReturn("div");
        when(mockDiv.isDisplayed()).thenReturn(true);
        when(mockDiv.getText()).thenReturn("Some content");
        when(mockDiv.findElements(any(Locator.class))).thenReturn(Collections.emptyList());
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证结果
        assertNotNull(candidates);
        verify(mockDriver).findElement(any(Locator.class));
    }
    
    @Test
    @DisplayName("应该跳过 script 标签")
    void shouldSkipScriptTags() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("Body content with enough text");
        
        // 区分不同的 Locator 调用
        when(mockBody.findElements(argThat(locator -> 
            locator != null && locator.getValue().equals("*")
        ))).thenReturn(Arrays.asList(mockScript));  // 查找所有子元素时返回 script
        
        when(mockBody.findElements(argThat(locator -> 
            locator != null && locator.getValue().equals("a[href]")
        ))).thenReturn(Collections.emptyList());  // 查找链接时返回空
        
        when(mockScript.getTagName()).thenReturn("script");
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：script 标签应该被识别并跳过
        verify(mockScript, times(1)).getTagName();
        verify(mockScript, never()).findElements(any(Locator.class));
    }
    
    @Test
    @DisplayName("应该跳过 style 标签")
    void shouldSkipStyleTags() {
        // 准备测试数据
        WebElement mockStyle = mock(WebElement.class);
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("Body content");
        when(mockBody.findElements(any(Locator.class)))
            .thenReturn(Arrays.asList(mockStyle))
            .thenReturn(Collections.emptyList());
        
        when(mockStyle.getTagName()).thenReturn("style");
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：style 标签不应该被进一步遍历
        verify(mockStyle, times(1)).getTagName();
        verify(mockStyle, never()).findElements(any(Locator.class));
    }
    
    @Test
    @DisplayName("应该跳过 noscript 标签")
    void shouldSkipNoscriptTags() {
        // 准备测试数据
        WebElement mockNoscript = mock(WebElement.class);
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("Body content");
        when(mockBody.findElements(any(Locator.class)))
            .thenReturn(Arrays.asList(mockNoscript))
            .thenReturn(Collections.emptyList());
        
        when(mockNoscript.getTagName()).thenReturn("noscript");
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：noscript 标签不应该被进一步遍历
        verify(mockNoscript, times(1)).getTagName();
        verify(mockNoscript, never()).findElements(any(Locator.class));
    }
    
    @Test
    @DisplayName("应该识别包含链接和足够文本的候选节点")
    void shouldIdentifyCandidateNodesWithLinksAndText() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("This is a long enough text content to be considered as a candidate");
        
        // 区分不同的 Locator 调用
        when(mockBody.findElements(argThat(locator -> 
            locator != null && locator.getValue().equals("*")
        ))).thenReturn(Collections.emptyList());  // 查找所有子元素时返回空
        
        when(mockBody.findElements(argThat(locator -> 
            locator != null && locator.getValue().equals("a[href]")
        ))).thenReturn(Arrays.asList(mockLink));  // 查找链接时返回链接
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证结果
        assertNotNull(candidates);
        assertEquals(1, candidates.size());
        assertEquals(mockBody, candidates.get(0));
    }
    
    @Test
    @DisplayName("应该过滤掉文本过短的节点")
    void shouldFilterOutNodesWithShortText() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("Short");  // 文本太短
        when(mockBody.findElements(any(Locator.class))).thenReturn(Collections.emptyList());
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：不应该包含文本过短的节点
        assertNotNull(candidates);
        assertEquals(0, candidates.size());
    }
    
    @Test
    @DisplayName("应该过滤掉没有链接的节点")
    void shouldFilterOutNodesWithoutLinks() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(true);
        when(mockBody.getText()).thenReturn("This is a long enough text content but no links");
        when(mockBody.findElements(any(Locator.class)))
            .thenReturn(Collections.emptyList())  // 第一次：没有子元素
            .thenReturn(Collections.emptyList()); // 第二次：没有链接
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：不应该包含没有链接的节点
        assertNotNull(candidates);
        assertEquals(0, candidates.size());
    }
    
    @Test
    @DisplayName("应该过滤掉隐藏的节点")
    void shouldFilterOutHiddenNodes() {
        // 准备测试数据
        when(mockDriver.findElement(any(Locator.class))).thenReturn(mockBody);
        when(mockBody.getTagName()).thenReturn("body");
        when(mockBody.isDisplayed()).thenReturn(false);  // 隐藏节点
        when(mockBody.findElements(any(Locator.class))).thenReturn(Collections.emptyList());
        
        // 执行测试
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：不应该包含隐藏节点
        assertNotNull(candidates);
        assertEquals(0, candidates.size());
    }
    
    @Test
    @DisplayName("应该处理遍历过程中的异常")
    void shouldHandleExceptionsDuringTraversal() {
        // 准备测试数据：模拟异常
        when(mockDriver.findElement(any(Locator.class)))
            .thenThrow(new RuntimeException("Element not found"));
        
        // 执行测试：不应该抛出异常
        assertDoesNotThrow(() -> {
            List<WebElement> candidates = parser.traverseDOM(mockDriver);
            assertNotNull(candidates);
            assertEquals(0, candidates.size());
        });
    }


    @Test
    @DisplayName("应该按分数降序排序候选节点")
    void shouldSortCandidatesByScoreDescending() {
        // 清空缓存以确保测试独立性
        parser.clearCache();
        
        // 准备测试数据：创建 3 个不同分数的节点
        WebElement lowScoreElement = mock(WebElement.class);
        WebElement mediumScoreElement = mock(WebElement.class);
        WebElement highScoreElement = mock(WebElement.class);

        // 低分节点（只有链接，分数 40 = 30+10，低于阈值 50）
        when(lowScoreElement.getTagName()).thenReturn("div");
        when(lowScoreElement.getAttribute("class")).thenReturn("low-score");
        when(lowScoreElement.getAttribute("id")).thenReturn("low-1");
        when(lowScoreElement.getText()).thenReturn("Short");  // 短文本，不满足 >50
        when(lowScoreElement.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator loc = invocation.getArgument(0);
                String value = loc.getValue();
                if (value.startsWith("h")) return Collections.emptyList();  // 没有标题
                if (value.equals("a[href]")) return Arrays.asList(mockLink);  // 有链接
                return Collections.emptyList();
            });

        // 中分节点（链接 + 描述，分数 60 = 30+20+10）
        when(mediumScoreElement.getTagName()).thenReturn("div");
        when(mediumScoreElement.getAttribute("class")).thenReturn("medium-score");
        when(mediumScoreElement.getAttribute("id")).thenReturn("medium-1");
        when(mediumScoreElement.getText()).thenReturn("This is a long descriptive text with more than fifty characters in total");  // 长文本 +20
        when(mediumScoreElement.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator loc = invocation.getArgument(0);
                String value = loc.getValue();
                if (value.startsWith("h")) return Collections.emptyList();  // 没有标题
                if (value.equals("a[href]")) return Arrays.asList(mockLink);  // 有链接
                return Collections.emptyList();
            });

        // 高分节点（标题 + 链接 + 描述，分数 90 = 30+30+20+10）
        WebElement mockHeading = mock(WebElement.class);
        when(highScoreElement.getTagName()).thenReturn("div");
        when(highScoreElement.getAttribute("class")).thenReturn("high-score");
        when(highScoreElement.getAttribute("id")).thenReturn("high-1");
        when(highScoreElement.getText()).thenReturn("This is a long descriptive text with more than fifty characters in total");  // 长文本 +20
        when(highScoreElement.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator loc = invocation.getArgument(0);
                String value = loc.getValue();
                if (value.equals("h3")) return Arrays.asList(mockHeading);  // 有 h3 标题
                if (value.startsWith("h")) return Collections.emptyList();  // 其他标题为空
                if (value.equals("a[href]")) return Arrays.asList(mockLink);  // 有链接
                return Collections.emptyList();
            });

        List<WebElement> candidates = Arrays.asList(lowScoreElement, mediumScoreElement, highScoreElement);

        // 执行测试
        List<HeuristicParser.ScoredCandidate> result = parser.scoreAndFilterCandidates(candidates);

        // 验证结果：应该按分数降序排序
        assertNotNull(result);
        assertEquals(2, result.size());  // 低分节点（40分）被过滤掉

        // 第一个应该是高分节点（90分）
        assertTrue(result.get(0).getScore() >= result.get(1).getScore());
        assertEquals(90, result.get(0).getScore());
        assertEquals(highScoreElement, result.get(0).getElement());

        // 第二个应该是中分节点（60分）
        assertEquals(60, result.get(1).getScore());
        assertEquals(mediumScoreElement, result.get(1).getElement());
    }

    @Test
    @DisplayName("应该过滤掉分数低于阈值的节点")
    void shouldFilterOutLowScoreNodes() {
        // 准备测试数据：创建一个低分节点（分数 30，低于阈值 50）
        WebElement lowScoreElement = mock(WebElement.class);

        when(lowScoreElement.getTagName()).thenReturn("div");
        when(lowScoreElement.findElements(any(Locator.class)))
            .thenReturn(Collections.emptyList())  // h1
            .thenReturn(Collections.emptyList())  // h2
            .thenReturn(Collections.emptyList())  // h3
            .thenReturn(Collections.emptyList())  // h4
            .thenReturn(Collections.emptyList())  // h5
            .thenReturn(Collections.emptyList())  // h6
            .thenReturn(Arrays.asList(mockLink))  // 只有链接，分数 30
            .thenReturn(Collections.emptyList())
            .thenReturn(Collections.emptyList());
        when(lowScoreElement.getText()).thenReturn("Short");
        when(lowScoreElement.getAttribute("class")).thenReturn("low");
        when(lowScoreElement.getAttribute("id")).thenReturn("low-1");

        List<WebElement> candidates = Arrays.asList(lowScoreElement);

        // 执行测试
        List<HeuristicParser.ScoredCandidate> result = parser.scoreAndFilterCandidates(candidates);

        // 验证结果：低分节点应该被过滤掉
        assertNotNull(result);
        assertEquals(0, result.size());
    }

    @Test
    @DisplayName("应该返回前 N 个高分节点")
    void shouldReturnTopNNodes() {
        // 准备测试数据：创建 15 个节点，但只返回前 10 个
        List<WebElement> candidates = new ArrayList<>();

        for (int i = 0; i < 15; i++) {
            WebElement element = mock(WebElement.class);
            WebElement heading = mock(WebElement.class);

            // 所有节点都有高分（链接 + 标题 + 描述 = 80 分）
            when(element.getTagName()).thenReturn("div");
            when(element.findElements(any(Locator.class)))
                .thenReturn(Collections.emptyList())      // h1
                .thenReturn(Collections.emptyList())      // h2
                .thenReturn(Arrays.asList(heading))       // h3
                .thenReturn(Collections.emptyList())      // h4
                .thenReturn(Collections.emptyList())      // h5
                .thenReturn(Collections.emptyList())      // h6
                .thenReturn(Arrays.asList(mockLink))
                .thenReturn(Collections.emptyList())
                .thenReturn(Collections.emptyList());
            when(element.getText()).thenReturn("This is a long descriptive text with more than fifty characters");
            when(element.getAttribute("class")).thenReturn("result-" + i);
            when(element.getAttribute("id")).thenReturn("id-" + i);

            candidates.add(element);
        }

        // 执行测试：使用默认 topN = 10
        List<HeuristicParser.ScoredCandidate> result = parser.scoreAndFilterCandidates(candidates);

        // 验证结果：应该只返回前 10 个
        assertNotNull(result);
        assertEquals(10, result.size());
    }

    @Test
    @DisplayName("应该支持自定义 topN 参数")
    void shouldSupportCustomTopN() {
        // 准备测试数据：创建 10 个节点
        List<WebElement> candidates = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            WebElement element = mock(WebElement.class);
            WebElement heading = mock(WebElement.class);

            when(element.getTagName()).thenReturn("div");
            when(element.findElements(any(Locator.class)))
                .thenReturn(Collections.emptyList())      // h1
                .thenReturn(Collections.emptyList())      // h2
                .thenReturn(Arrays.asList(heading))       // h3
                .thenReturn(Collections.emptyList())      // h4
                .thenReturn(Collections.emptyList())      // h5
                .thenReturn(Collections.emptyList())      // h6
                .thenReturn(Arrays.asList(mockLink))
                .thenReturn(Collections.emptyList())
                .thenReturn(Collections.emptyList());
            when(element.getText()).thenReturn("This is a long descriptive text with more than fifty characters");
            when(element.getAttribute("class")).thenReturn("custom-" + i);
            when(element.getAttribute("id")).thenReturn("custom-id-" + i);

            candidates.add(element);
        }

        // 执行测试：自定义 topN = 5
        List<HeuristicParser.ScoredCandidate> result = parser.scoreAndFilterCandidates(candidates, 5);

        // 验证结果：应该只返回前 5 个
        assertNotNull(result);
        assertEquals(5, result.size());
    }

    @Test
    @DisplayName("应该处理空候选列表")
    void shouldHandleEmptyCandidateList() {
        // 准备测试数据：空列表
        List<WebElement> candidates = Collections.emptyList();

        // 执行测试
        List<HeuristicParser.ScoredCandidate> result = parser.scoreAndFilterCandidates(candidates);

        // 验证结果：应该返回空列表
        assertNotNull(result);
        assertEquals(0, result.size());
    }

    @Test
    @DisplayName("ScoredCandidate 应该正确实现 Comparable 接口")
    void scoredCandidateShouldImplementComparable() {
        // 准备测试数据
        WebElement element1 = mock(WebElement.class);
        WebElement element2 = mock(WebElement.class);
        WebElement element3 = mock(WebElement.class);

        HeuristicParser.ScoredCandidate low = new HeuristicParser.ScoredCandidate(element1, 30, 5);
        HeuristicParser.ScoredCandidate medium = new HeuristicParser.ScoredCandidate(element2, 50, 5);
        HeuristicParser.ScoredCandidate high = new HeuristicParser.ScoredCandidate(element3, 80, 5);

        // 验证排序逻辑（降序）
        assertTrue(high.compareTo(medium) < 0);  // high 排在 medium 前面
        assertTrue(medium.compareTo(low) < 0);   // medium 排在 low 前面
        assertTrue(high.compareTo(low) < 0);     // high 排在 low 前面

        // 验证相等情况
        HeuristicParser.ScoredCandidate equal = new HeuristicParser.ScoredCandidate(element1, 50, 5);
        assertEquals(0, medium.compareTo(equal));
    }

    @Test
    @DisplayName("应该正确获取 ScoredCandidate 的属性")
    void shouldGetScoredCandidateProperties() {
        // 准备测试数据
        WebElement element = mock(WebElement.class);
        HeuristicParser.ScoredCandidate candidate = new HeuristicParser.ScoredCandidate(element, 75, 4);

        // 验证属性
        assertEquals(element, candidate.getElement());
        assertEquals(75, candidate.getScore());
        assertEquals(4, candidate.getDepth());
    }

    @Test
    @DisplayName("应该正确获取默认 topN 值")
    void shouldGetDefaultTopN() {
        // 验证默认值
        assertEquals(10, parser.getDefaultTopN());
    }


    @Test
    @DisplayName("应该从启发式节点提取结构化数据")
    void shouldExtractStructuredDataFromHeuristicNodes() {
        // 准备测试数据：创建一个完整的候选节点
        WebElement candidateElement = mock(WebElement.class);

        // Mock 标题元素（h3）
        WebElement h3Element = mock(WebElement.class);
        when(h3Element.getText()).thenReturn("Test Search Result Title");

        // Mock 链接元素
        WebElement linkElement = mock(WebElement.class);
        when(linkElement.getAttribute("href")).thenReturn("https://example.com/test");
        when(linkElement.getText()).thenReturn("Test Link");

        // Mock cite 元素（显示 URL）
        WebElement citeElement = mock(WebElement.class);
        when(citeElement.getText()).thenReturn("example.com › test");

        // 配置候选节点的查找行为
        when(candidateElement.findElements(argThat(locator ->
            locator != null && locator.getValue().equals("h3")
        ))).thenReturn(Arrays.asList(h3Element));

        when(candidateElement.findElements(argThat(locator ->
            locator != null && locator.getValue().equals("a[href]")
        ))).thenReturn(Arrays.asList(linkElement));

        when(candidateElement.findElements(argThat(locator ->
            locator != null && locator.getValue().equals("cite")
        ))).thenReturn(Arrays.asList(citeElement));

        when(candidateElement.findElements(argThat(locator ->
            locator != null && locator.getValue().equals("span.url")
        ))).thenReturn(Collections.emptyList());

        when(candidateElement.getText()).thenReturn(
            "Test Search Result Title\nThis is a detailed description of the search result.\nexample.com › test"
        );

        // 创建 ScoredCandidate
        HeuristicParser.ScoredCandidate scoredCandidate =
            new HeuristicParser.ScoredCandidate(candidateElement, 80, 5);
        List<HeuristicParser.ScoredCandidate> scoredCandidates = Arrays.asList(scoredCandidate);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(scoredCandidates, "test keyword", "google");

        // 验证结果
        assertNotNull(results);
        assertEquals(1, results.size());

        com.zhixiaoyuan.search.domain.model.SearchResult result = results.get(0);
        assertEquals("Test Search Result Title", result.title());
        assertEquals("https://example.com/test", result.url());
        assertEquals("example.com › test", result.displayUrl());
        assertEquals(1, result.position());
        assertEquals("google", result.engine());
        assertEquals(false, result.isAd());
        assertNotNull(result.richSnippet());
        assertEquals("heuristic", result.richSnippet().get("parsedBy"));
        assertEquals(80, result.richSnippet().get("score"));
    }

    @Test
    @DisplayName("应该按优先级提取标题：h3 > h2 > h1 > a")
    void shouldExtractTitleByPriority() {
        // 测试场景 1：优先使用 h3
        WebElement element1 = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);
        WebElement h2 = mock(WebElement.class);
        WebElement link = mock(WebElement.class);

        when(h3.getText()).thenReturn("H3 Title");
        when(h2.getText()).thenReturn("H2 Title");
        when(link.getText()).thenReturn("Link Title");
        when(link.getAttribute("href")).thenReturn("https://example.com");

        when(element1.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element1.findElements(argThat(l -> l != null && l.getValue().equals("h2"))))
            .thenReturn(Arrays.asList(h2));
        when(element1.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Arrays.asList(link));
        when(element1.findElements(argThat(l -> l != null && l.getValue().equals("cite"))))
            .thenReturn(Collections.emptyList());
        when(element1.findElements(argThat(l -> l != null && l.getValue().equals("span.url"))))
            .thenReturn(Collections.emptyList());
        when(element1.getText()).thenReturn("H3 Title H2 Title Link Title");

        HeuristicParser.ScoredCandidate candidate1 =
            new HeuristicParser.ScoredCandidate(element1, 80, 5);

        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate1), "test", "google");

        assertEquals(1, results.size());
        assertEquals("H3 Title", results.get(0).title());
    }

    @Test
    @DisplayName("应该跳过无法提取标题的节点")
    void shouldSkipNodesWithoutTitle() {
        // 准备测试数据：没有标题的节点
        WebElement element = mock(WebElement.class);

        when(element.findElements(any(Locator.class))).thenReturn(Collections.emptyList());
        when(element.getText()).thenReturn("Some text without title");

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：应该跳过该节点
        assertEquals(0, results.size());
    }

    @Test
    @DisplayName("应该跳过无法提取 URL 的节点")
    void shouldSkipNodesWithoutUrl() {
        // 准备测试数据：有标题但没有 URL 的节点
        WebElement element = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);

        when(h3.getText()).thenReturn("Title");
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Collections.emptyList());  // 没有链接

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：应该跳过该节点
        assertEquals(0, results.size());
    }

    @Test
    @DisplayName("应该正确提取描述（移除标题和显示 URL）")
    void shouldExtractDescriptionCorrectly() {
        // 准备测试数据
        WebElement element = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);
        WebElement link = mock(WebElement.class);
        WebElement cite = mock(WebElement.class);

        when(h3.getText()).thenReturn("Title");
        when(link.getAttribute("href")).thenReturn("https://example.com");
        when(cite.getText()).thenReturn("example.com");

        when(element.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Arrays.asList(link));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("cite"))))
            .thenReturn(Arrays.asList(cite));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("span.url"))))
            .thenReturn(Collections.emptyList());

        // 完整文本包含标题、描述和显示 URL
        when(element.getText()).thenReturn("Title\nThis is the description text.\nexample.com");

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：描述应该移除标题和显示 URL
        assertEquals(1, results.size());
        String description = results.get(0).description();
        assertNotNull(description);
        assertFalse(description.contains("Title"));
        assertFalse(description.contains("example.com"));
        assertTrue(description.contains("description text"));
    }

    @Test
    @DisplayName("应该优先使用 cite 元素作为显示 URL")
    void shouldPreferCiteForDisplayUrl() {
        // 准备测试数据
        WebElement element = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);
        WebElement link = mock(WebElement.class);
        WebElement cite = mock(WebElement.class);
        WebElement urlSpan = mock(WebElement.class);

        when(h3.getText()).thenReturn("Title");
        when(link.getAttribute("href")).thenReturn("https://example.com");
        when(cite.getText()).thenReturn("example.com › from-cite");
        when(urlSpan.getText()).thenReturn("example.com › from-span");

        when(element.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Arrays.asList(link));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("cite"))))
            .thenReturn(Arrays.asList(cite));  // 有 cite 元素
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("span.url"))))
            .thenReturn(Arrays.asList(urlSpan));  // 也有 span.url 元素

        when(element.getText()).thenReturn("Title Description");

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：应该优先使用 cite 元素
        assertEquals(1, results.size());
        assertEquals("example.com › from-cite", results.get(0).displayUrl());
    }

    @Test
    @DisplayName("应该在 richSnippet 中标记 parsedBy=heuristic")
    void shouldMarkParsedByHeuristic() {
        // 准备测试数据
        WebElement element = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);
        WebElement link = mock(WebElement.class);

        when(h3.getText()).thenReturn("Title");
        when(link.getAttribute("href")).thenReturn("https://example.com");

        when(element.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Arrays.asList(link));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("cite"))))
            .thenReturn(Collections.emptyList());
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("span.url"))))
            .thenReturn(Collections.emptyList());
        when(element.getText()).thenReturn("Title Description");

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 75, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：richSnippet 应该包含 parsedBy 和 score
        assertEquals(1, results.size());
        assertNotNull(results.get(0).richSnippet());
        assertEquals("heuristic", results.get(0).richSnippet().get("parsedBy"));
        assertEquals(75, results.get(0).richSnippet().get("score"));
    }

    @Test
    @DisplayName("应该处理提取过程中的异常")
    void shouldHandleExceptionsDuringExtraction() {
        // 准备测试数据：模拟异常
        WebElement element = mock(WebElement.class);
        when(element.findElements(any(Locator.class)))
            .thenThrow(new RuntimeException("Element not found"));

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试：不应该抛出异常
        assertDoesNotThrow(() -> {
            List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
                parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

            // 验证：应该跳过异常节点
            assertEquals(0, results.size());
        });
    }

    @Test
    @DisplayName("应该过滤掉无效的 URL（非 http/https）")
    void shouldFilterInvalidUrls() {
        // 准备测试数据：javascript: URL
        WebElement element = mock(WebElement.class);
        WebElement h3 = mock(WebElement.class);
        WebElement link = mock(WebElement.class);

        when(h3.getText()).thenReturn("Title");
        when(link.getAttribute("href")).thenReturn("javascript:void(0)");  // 无效 URL

        when(element.findElements(argThat(l -> l != null && l.getValue().equals("h3"))))
            .thenReturn(Arrays.asList(h3));
        when(element.findElements(argThat(l -> l != null && l.getValue().equals("a[href]"))))
            .thenReturn(Arrays.asList(link));

        HeuristicParser.ScoredCandidate candidate =
            new HeuristicParser.ScoredCandidate(element, 80, 5);

        // 执行测试
        List<com.zhixiaoyuan.search.domain.model.SearchResult> results =
            parser.extractStructuredData(Arrays.asList(candidate), "test", "google");

        // 验证：应该跳过无效 URL 的节点
        assertEquals(0, results.size());
    }


}
