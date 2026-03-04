package com.zhixiaoyuan.search.adapter.parser;

import com.zhixiaoyuan.search.adapter.config.EngineLocators;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ResultParser 单元测试
 * 
 * 测试 CSS 选择器解析策略的核心功能：
 * 1. 使用配置的 CSS 选择器提取结果容器
 * 2. 从每个容器中提取 title、url、description 等字段
 * 3. HTML 清洗逻辑（去除标签、脚本、空白符）
 * 4. 字段提取逻辑（支持可选字段返回 null）
 * 5. 广告识别逻辑
 * 6. 容错机制
 * 
 * 模块：search-adapter
 * 需求：2.1, 2.2, 2.4, 2.5
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ResultParser 单元测试")
class ResultParserTest {
    
    @Mock
    private BrowserDriver mockDriver;
    
    @Mock
    private WebElement mockContainer;
    
    @Mock
    private WebElement mockTitleElement;
    
    @Mock
    private WebElement mockUrlElement;
    
    @Mock
    private WebElement mockDescElement;
    
    private ResultParser resultParser;
    private EngineLocators testLocators;
    
    @Mock
    private HeuristicParser mockHeuristicParser;
    
    @BeforeEach
    void setUp() {
        resultParser = new ResultParser(mockHeuristicParser);
        
        // 创建测试用的 Locators 配置
        Map<String, String> selectors = Map.of(
            "result_container", "div.result",
            "title", "h3",
            "url", "a[href]",
            "description", "div.desc",
            "display_url", "cite",
            "ad_indicator", "span.ad"
        );
        
        testLocators = new EngineLocators("1.0", "test-engine", selectors);
    }
    
    @Test
    @DisplayName("测试成功提取完整的搜索结果")
    void testParseResults_Success() {
        // Given: 配置 mock 对象返回完整的搜索结果数据
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                } else if (selector.equals("div.desc")) {
                    return List.of(mockDescElement);
                } else if (selector.equals("cite")) {
                    return List.of(mockDescElement);
                } else if (selector.equals("span.ad")) {
                    return List.of();  // 不是广告
                }
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("测试标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(mockDescElement.getText()).thenReturn("这是一段测试描述");
        when(mockContainer.getAttribute("class")).thenReturn("result");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 验证结果
        assertNotNull(results);
        assertEquals(1, results.size());
        
        SearchResult result = results.get(0);
        assertEquals("测试标题", result.title());
        assertEquals("https://example.com", result.url());
        assertEquals("这是一段测试描述", result.description());
        assertEquals("test-engine", result.engine());
        assertEquals(1, result.position());
        assertFalse(result.isAd());
    }
    
    @Test
    @DisplayName("测试未找到结果容器时返回空列表")
    void testParseResults_NoContainers() {
        // Given: 未找到任何结果容器
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of());
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 返回空列表
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }
    
    @Test
    @DisplayName("测试必需字段缺失时跳过该结果")
    void testParseResults_MissingRequiredFields() {
        // Given: 标题字段缺失
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenReturn(List.of());  // 所有字段都找不到
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 返回空列表（因为必需字段缺失）
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }
    
    @Test
    @DisplayName("测试可选字段缺失时返回 null")
    void testParseResults_MissingOptionalFields() {
        // Given: 只有必需字段（title 和 url），可选字段缺失
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                }
                // 其他字段都找不到
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("测试标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(mockContainer.getAttribute("class")).thenReturn("result");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 验证结果（可选字段为 null）
        assertNotNull(results);
        assertEquals(1, results.size());
        
        SearchResult result = results.get(0);
        assertEquals("测试标题", result.title());
        assertEquals("https://example.com", result.url());
        assertNull(result.description());  // 可选字段为 null
        assertNull(result.displayUrl());   // 可选字段为 null
    }
    
    @Test
    @DisplayName("测试 HTML 清洗逻辑")
    void testHtmlCleaning() {
        // Given: 包含 HTML 标签和多余空白符的文本
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                } else if (selector.equals("div.desc")) {
                    return List.of(mockDescElement);
                }
                return List.of();
            });
        
        // 包含 HTML 标签、换行符、多余空格的文本
        when(mockTitleElement.getText()).thenReturn("<b>测试</b>  标题\n\n");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(mockDescElement.getText()).thenReturn("  这是\t一段\n\n测试  描述  ");
        when(mockContainer.getAttribute("class")).thenReturn("result");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 验证 HTML 已被清洗
        assertNotNull(results);
        assertEquals(1, results.size());
        
        SearchResult result = results.get(0);
        // 标签被移除，空白符被规范化
        assertEquals("测试 标题", result.title());
        assertEquals("这是 一段 测试 描述", result.description());
    }
    
    @Test
    @DisplayName("测试广告识别 - 通过 class 属性")
    void testAdDetection_ByClass() {
        // Given: 容器的 class 属性包含广告关键词
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                } else if (selector.equals("span.ad")) {
                    return List.of();  // 没有广告指示器元素
                }
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("广告标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(mockContainer.getAttribute("class")).thenReturn("result ad-container");  // 包含 "ad"
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 验证被识别为广告
        assertNotNull(results);
        assertEquals(1, results.size());
        assertTrue(results.get(0).isAd());
    }
    
    @Test
    @DisplayName("测试广告识别 - 通过广告指示器选择器")
    void testAdDetection_ByIndicator() {
        // Given: 存在广告指示器元素
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        WebElement mockAdIndicator = mock(WebElement.class);
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                } else if (selector.equals("span.ad")) {
                    return List.of(mockAdIndicator);  // 找到广告指示器
                }
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("广告标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 验证被识别为广告
        assertNotNull(results);
        assertEquals(1, results.size());
        assertTrue(results.get(0).isAd());
    }
    
    @Test
    @DisplayName("测试容错机制 - 部分容器解析失败")
    void testErrorTolerance_PartialFailure() {
        // Given: 两个容器，第一个解析失败，第二个成功
        WebElement mockContainer2 = mock(WebElement.class);
        
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer, mockContainer2));
        
        // 第一个容器：抛出异常
        when(mockContainer.findElements(any(Locator.class)))
            .thenThrow(new RuntimeException("模拟异常"));
        
        // 第二个容器：正常返回
        when(mockContainer2.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                }
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("测试标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(mockContainer2.getAttribute("class")).thenReturn("result");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 第一个容器失败，第二个成功，返回 1 个结果
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("测试标题", results.get(0).title());
    }
    
    @Test
    @DisplayName("测试无效 URL 被过滤")
    void testInvalidUrlFiltering() {
        // Given: URL 不是 http/https 协议
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer));
        
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                String selector = locator.getValue();
                
                if (selector.equals("h3")) {
                    return List.of(mockTitleElement);
                } else if (selector.equals("a[href]")) {
                    return List.of(mockUrlElement);
                }
                return List.of();
            });
        
        when(mockTitleElement.getText()).thenReturn("测试标题");
        when(mockUrlElement.getAttribute("href")).thenReturn("javascript:void(0)");  // 无效 URL
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 无效 URL 被过滤，返回空列表
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }
    
    @Test
    @DisplayName("测试多个结果容器的解析")
    void testParseResults_MultipleContainers() {
        // Given: 3 个结果容器
        WebElement mockContainer2 = mock(WebElement.class);
        WebElement mockContainer3 = mock(WebElement.class);
        
        WebElement mockTitle2 = mock(WebElement.class);
        WebElement mockUrl2 = mock(WebElement.class);
        WebElement mockTitle3 = mock(WebElement.class);
        WebElement mockUrl3 = mock(WebElement.class);
        
        when(mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(mockContainer, mockContainer2, mockContainer3));
        
        // 配置第一个容器
        when(mockContainer.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                if (locator.getValue().equals("h3")) return List.of(mockTitleElement);
                if (locator.getValue().equals("a[href]")) return List.of(mockUrlElement);
                return List.of();
            });
        when(mockTitleElement.getText()).thenReturn("标题1");
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example1.com");
        when(mockContainer.getAttribute("class")).thenReturn("result");
        
        // 配置第二个容器
        when(mockContainer2.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                if (locator.getValue().equals("h3")) return List.of(mockTitle2);
                if (locator.getValue().equals("a[href]")) return List.of(mockUrl2);
                return List.of();
            });
        when(mockTitle2.getText()).thenReturn("标题2");
        when(mockUrl2.getAttribute("href")).thenReturn("https://example2.com");
        when(mockContainer2.getAttribute("class")).thenReturn("result");
        
        // 配置第三个容器
        when(mockContainer3.findElements(any(Locator.class)))
            .thenAnswer(invocation -> {
                Locator locator = invocation.getArgument(0);
                if (locator.getValue().equals("h3")) return List.of(mockTitle3);
                if (locator.getValue().equals("a[href]")) return List.of(mockUrl3);
                return List.of();
            });
        when(mockTitle3.getText()).thenReturn("标题3");
        when(mockUrl3.getAttribute("href")).thenReturn("https://example3.com");
        when(mockContainer3.getAttribute("class")).thenReturn("result");
        
        // When: 执行解析
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, 
            testLocators, 
            "test keyword", 
            "test-engine"
        );
        
        // Then: 返回 3 个结果，位置正确
        assertNotNull(results);
        assertEquals(3, results.size());
        
        assertEquals("标题1", results.get(0).title());
        assertEquals(1, results.get(0).position());
        
        assertEquals("标题2", results.get(1).title());
        assertEquals(2, results.get(1).position());
        
        assertEquals("标题3", results.get(2).title());
        assertEquals(3, results.get(2).position());
    }
}
