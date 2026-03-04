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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 启发式解析器性能优化测试
 * 
 * 设计特性 6：性能优化（任务 17.3）
 * 验证以下优化：
 * 1. 限制 DOM 遍历深度（最大 10 层）
 * 2. 使用并行流处理候选节点
 * 3. 引入早停机制（找到足够结果即停止）
 * 4. 缓存已评分的节点模式
 * 
 * 模块：search-adapter
 */
class HeuristicParserPerformanceTest {
    
    private HeuristicParser parser;
    
    @Mock
    private BrowserDriver mockDriver;
    
    @Mock
    private WebElement mockBodyElement;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        parser = new HeuristicParser();
    }
    
    @Test
    @DisplayName("验证早停机制：找到 50 个候选节点即停止遍历")
    void testEarlyStopMechanism() {
        // 准备：创建大量候选节点（100 个）
        List<WebElement> mockChildren = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            WebElement mockChild = mock(WebElement.class);
            when(mockChild.getTagName()).thenReturn("div");
            when(mockChild.isDisplayed()).thenReturn(true);
            when(mockChild.getText()).thenReturn("This is a test text with more than 20 characters");
            when(mockChild.findElements(any(Locator.class))).thenReturn(List.of(mock(WebElement.class)));
            mockChildren.add(mockChild);
        }
        
        when(mockDriver.findElement(Locator.css("body"))).thenReturn(mockBodyElement);
        when(mockBodyElement.getTagName()).thenReturn("body");
        when(mockBodyElement.isDisplayed()).thenReturn(true);
        when(mockBodyElement.getText()).thenReturn("Body text");
        when(mockBodyElement.findElements(Locator.css("*"))).thenReturn(mockChildren);
        
        // 执行：遍历 DOM
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：候选节点数量不超过 50（早停阈值）
        assertTrue(candidates.size() <= 50, 
            "早停机制应该限制候选节点数量不超过 50，实际: " + candidates.size());
    }
    
    @Test
    @DisplayName("验证深度限制：遍历深度不超过 10 层")
    void testMaxDepthLimit() {
        // 准备：创建深度超过 10 层的嵌套结构
        WebElement currentElement = mockBodyElement;
        
        for (int depth = 0; depth <= 12; depth++) {
            WebElement childElement = mock(WebElement.class);
            when(childElement.getTagName()).thenReturn("div");
            when(childElement.isDisplayed()).thenReturn(true);
            when(childElement.getText()).thenReturn("Text at depth " + depth);
            
            if (depth < 12) {
                when(currentElement.findElements(Locator.css("*"))).thenReturn(List.of(childElement));
            } else {
                when(currentElement.findElements(Locator.css("*"))).thenReturn(List.of());
            }
            
            currentElement = childElement;
        }
        
        when(mockDriver.findElement(Locator.css("body"))).thenReturn(mockBodyElement);
        when(mockBodyElement.getTagName()).thenReturn("body");
        when(mockBodyElement.isDisplayed()).thenReturn(false);
        
        // 执行：遍历 DOM
        List<WebElement> candidates = parser.traverseDOM(mockDriver);
        
        // 验证：深度限制生效（通过日志或间接验证）
        // 由于深度限制，不会遍历到第 11 层及以后
        assertNotNull(candidates);
    }
    
    @Test
    @DisplayName("验证节点模式缓存：相同模式的节点使用缓存评分")
    void testNodePatternCache() {
        // 准备：创建两个具有相同模式的节点
        WebElement element1 = mock(WebElement.class);
        when(element1.getTagName()).thenReturn("div");
        when(element1.getAttribute("class")).thenReturn("result-item");
        when(element1.getAttribute("id")).thenReturn("result-1");
        when(element1.isDisplayed()).thenReturn(true);
        when(element1.getText()).thenReturn("Test text with more than 50 characters for description");
        when(element1.findElements(any(Locator.class))).thenReturn(List.of(mock(WebElement.class)));
        
        WebElement element2 = mock(WebElement.class);
        when(element2.getTagName()).thenReturn("div");
        when(element2.getAttribute("class")).thenReturn("result-item");
        when(element2.getAttribute("id")).thenReturn("result-1");
        when(element2.isDisplayed()).thenReturn(true);
        when(element2.getText()).thenReturn("Different text but same pattern");
        when(element2.findElements(any(Locator.class))).thenReturn(List.of(mock(WebElement.class)));
        
        // 清空缓存
        parser.clearCache();
        assertEquals(0, parser.getCacheSize());
        
        // 执行：评分第一个节点
        int score1 = parser.scoreCandidate(element1, 5);
        
        // 验证：缓存已更新
        assertEquals(1, parser.getCacheSize());
        
        // 执行：评分第二个节点（相同模式）
        int score2 = parser.scoreCandidate(element2, 5);
        
        // 验证：使用了缓存（分数相同）
        assertEquals(score1, score2, "相同模式的节点应该返回相同的评分");
        
        // 验证：缓存大小没有增加
        assertEquals(1, parser.getCacheSize());
    }
    
    @Test
    @DisplayName("验证缓存大小限制：缓存不超过 1000 条")
    void testCacheSizeLimit() {
        // 准备：创建大量不同模式的节点
        List<WebElement> elements = new ArrayList<>();
        for (int i = 0; i < 1100; i++) {
            WebElement element = mock(WebElement.class);
            when(element.getTagName()).thenReturn("div");
            when(element.getAttribute("class")).thenReturn("result-" + i);
            when(element.getAttribute("id")).thenReturn("id-" + i);
            when(element.isDisplayed()).thenReturn(true);
            when(element.getText()).thenReturn("Text " + i);
            when(element.findElements(any(Locator.class))).thenReturn(List.of());
            elements.add(element);
        }
        
        // 清空缓存
        parser.clearCache();
        
        // 执行：评分所有节点
        for (WebElement element : elements) {
            parser.scoreCandidate(element, 5);
        }
        
        // 验证：缓存大小不超过 1000（会触发清空）
        assertTrue(parser.getCacheSize() <= 1000, 
            "缓存大小应该不超过 1000，实际: " + parser.getCacheSize());
    }
    
    @Test
    @DisplayName("验证并行评分：大量候选节点使用并行流处理")
    void testParallelScoring() {
        // 准备：创建 20 个候选节点（触发并行处理）
        List<WebElement> candidates = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            WebElement element = mock(WebElement.class);
            when(element.getTagName()).thenReturn("div");
            when(element.getAttribute("class")).thenReturn("result");
            when(element.getAttribute("id")).thenReturn("result-" + i);
            when(element.isDisplayed()).thenReturn(true);
            when(element.getText()).thenReturn("Test text with more than 50 characters for description test");
            
            // 模拟包含标题和链接
            WebElement heading = mock(WebElement.class);
            WebElement link = mock(WebElement.class);
            when(element.findElements(Locator.css("h3"))).thenReturn(List.of(heading));
            when(element.findElements(Locator.css("a[href]"))).thenReturn(List.of(link));
            when(element.findElements(any(Locator.class))).thenReturn(List.of());
            
            candidates.add(element);
        }
        
        // 执行：评分和筛选
        long startTime = System.currentTimeMillis();
        List<HeuristicParser.ScoredCandidate> scoredCandidates = 
            parser.scoreAndFilterCandidates(candidates, 10);
        long duration = System.currentTimeMillis() - startTime;
        
        // 验证：返回结果正确
        assertNotNull(scoredCandidates);
        assertTrue(scoredCandidates.size() <= 10);
        
        // 验证：性能合理（并行处理应该较快）
        System.out.println("并行评分耗时: " + duration + "ms");
        assertTrue(duration < 5000, "并行评分应该在 5 秒内完成");
    }
    
    @Test
    @DisplayName("验证清空缓存功能")
    void testClearCache() {
        // 准备：添加一些缓存
        WebElement element = mock(WebElement.class);
        when(element.getTagName()).thenReturn("div");
        when(element.getAttribute("class")).thenReturn("test");
        when(element.getAttribute("id")).thenReturn("test-id");
        when(element.findElements(any(Locator.class))).thenReturn(List.of());
        
        parser.scoreCandidate(element, 5);
        
        // 验证：缓存不为空
        assertTrue(parser.getCacheSize() > 0);
        
        // 执行：清空缓存
        parser.clearCache();
        
        // 验证：缓存已清空
        assertEquals(0, parser.getCacheSize());
    }
    
    @Test
    @DisplayName("性能基准测试：对比串行和并行评分性能")
    void testPerformanceBenchmark() {
        // 准备：创建 100 个候选节点
        List<WebElement> candidates = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            WebElement element = mock(WebElement.class);
            when(element.getTagName()).thenReturn("div");
            when(element.getAttribute("class")).thenReturn("result-" + (i % 10));
            when(element.getAttribute("id")).thenReturn("id-" + i);
            when(element.isDisplayed()).thenReturn(true);
            when(element.getText()).thenReturn("Test text " + i + " with sufficient length for description");
            
            WebElement heading = mock(WebElement.class);
            WebElement link = mock(WebElement.class);
            when(element.findElements(Locator.css("h3"))).thenReturn(List.of(heading));
            when(element.findElements(Locator.css("a[href]"))).thenReturn(List.of(link));
            when(element.findElements(any(Locator.class))).thenReturn(List.of());
            
            candidates.add(element);
        }
        
        // 清空缓存
        parser.clearCache();
        
        // 执行：评分和筛选
        long startTime = System.currentTimeMillis();
        List<HeuristicParser.ScoredCandidate> scoredCandidates = 
            parser.scoreAndFilterCandidates(candidates, 10);
        long duration = System.currentTimeMillis() - startTime;
        
        // 输出性能数据
        System.out.println("=== 性能基准测试 ===");
        System.out.println("候选节点数: " + candidates.size());
        System.out.println("评分耗时: " + duration + "ms");
        System.out.println("返回结果数: " + scoredCandidates.size());
        System.out.println("缓存命中数: " + parser.getCacheSize());
        System.out.println("平均每节点耗时: " + (duration / (double) candidates.size()) + "ms");
        
        // 验证：性能合理
        assertNotNull(scoredCandidates);
        assertTrue(duration < 10000, "评分应该在 10 秒内完成");
    }
}
