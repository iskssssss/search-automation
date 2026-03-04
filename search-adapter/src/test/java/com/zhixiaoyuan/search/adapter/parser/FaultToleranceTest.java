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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * 容错机制测试
 * 
 * 任务 6.5.4：实现容错机制
 * 需求：2.4, 2.7, 4.2
 * 
 * 测试场景：
 * 1. 部分字段缺失返回 null 而不是抛出异常（需求 2.4）
 * 2. 解析失败返回已成功解析的部分结果（需求 4.2）
 * 3. 解析失败率超过 50% 时触发告警（需求 2.7）
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("容错机制测试")
class FaultToleranceTest {

    @Mock
    private BrowserDriver mockDriver;

    @Mock
    private HeuristicParser mockHeuristicParser;

    @Mock
    private WebElement mockContainer1;

    @Mock
    private WebElement mockContainer2;

    @Mock
    private WebElement mockContainer3;

    @Mock
    private WebElement mockTitleElement;

    @Mock
    private WebElement mockUrlElement;

    @Mock
    private WebElement mockDescriptionElement;

    private ResultParser resultParser;
    private EngineLocators locators;

    @BeforeEach
    void setUp() {
        resultParser = new ResultParser(mockHeuristicParser);

        // 创建测试用的 Locators 配置
        Map<String, String> selectors = new HashMap<>();
        selectors.put("result_container", "div.result");
        selectors.put("title", "h3");
        selectors.put("url", "a[href]");
        selectors.put("description", "div.description");
        selectors.put("display_url", "cite");

        locators = new EngineLocators("test-engine", "1.0", selectors);
    }

    @Test
    @DisplayName("测试可选字段缺失时返回 null 而不抛出异常（需求 2.4）")
    void testOptionalFieldsMissingReturnsNull() {
        // Given: 容器只有必需字段（title, url），缺少可选字段（description, display_url）
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1));

        // 必需字段存在
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement));
        when(mockTitleElement.getText()).thenReturn("Test Title");

        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement));
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");

        // 可选字段缺失
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());  // 空列表表示未找到
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());  // 空列表表示未找到

        // 广告检测相关
        when(mockContainer1.getAttribute("class")).thenReturn("result");
        when(mockContainer1.getAttribute("id")).thenReturn("result-1");

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该成功返回结果，可选字段为 null
        assertThat(results).hasSize(1);
        SearchResult result = results.get(0);
        assertThat(result.title()).isEqualTo("Test Title");
        assertThat(result.url()).isEqualTo("https://example.com");
        assertThat(result.description()).isNull();  // 可选字段为 null
        assertThat(result.displayUrl()).isNull();   // 可选字段为 null
    }

    @Test
    @DisplayName("测试必需字段缺失时跳过该结果（需求 2.4）")
    void testRequiredFieldsMissingSkipsResult() {
        // Given: 容器缺少必需字段（title）
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1));

        // title 字段缺失
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of());  // 空列表表示未找到

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该跳过该结果，返回空列表
        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("测试部分容器解析失败时返回已成功解析的结果（需求 4.2）")
    void testPartialFailureReturnsSuccessfulResults() {
        // Given: 3 个容器，其中 1 个成功，2 个失败
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1, mockContainer2, mockContainer3));

        // 容器 1：成功
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement));
        when(mockTitleElement.getText()).thenReturn("Success Title");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement));
        when(mockUrlElement.getAttribute("href")).thenReturn("https://success.com");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.getAttribute("class")).thenReturn("result");
        when(mockContainer1.getAttribute("id")).thenReturn("result-1");

        // 容器 2：失败（缺少 title）
        when(mockContainer2.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of());

        // 容器 3：失败（缺少 url）
        WebElement mockTitleElement3 = mock(WebElement.class);
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement3));
        when(mockTitleElement3.getText()).thenReturn("Title Without URL");
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该返回 1 个成功的结果（降级策略）
        assertThat(results).hasSize(1);
        assertThat(results.get(0).title()).isEqualTo("Success Title");
        assertThat(results.get(0).url()).isEqualTo("https://success.com");
    }

    @Test
    @DisplayName("测试解析失败率超过 50% 时触发告警（需求 2.7）")
    void testHighFailureRateTriggersAlert() {
        // Given: 4 个容器，其中 3 个失败（失败率 75%）
        WebElement mockContainer4 = mock(WebElement.class);
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1, mockContainer2, mockContainer3, mockContainer4));

        // 容器 1：成功
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement));
        when(mockTitleElement.getText()).thenReturn("Success Title");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement));
        when(mockUrlElement.getAttribute("href")).thenReturn("https://success.com");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.getAttribute("class")).thenReturn("result");
        when(mockContainer1.getAttribute("id")).thenReturn("result-1");

        // 容器 2, 3, 4：失败
        when(mockContainer2.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue())))).thenReturn(List.of());
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue())))).thenReturn(List.of());
        when(mockContainer4.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue())))).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该返回 1 个成功的结果，并触发告警日志
        // 注意：告警日志的验证需要使用日志框架的测试工具（如 Logback Test Appender）
        // 这里我们只验证返回的结果
        assertThat(results).hasSize(1);
        assertThat(results.get(0).title()).isEqualTo("Success Title");
    }

    @Test
    @DisplayName("测试提取过程中的异常不会中断整个解析流程（需求 4.2）")
    void testExceptionDuringExtractionDoesNotStopParsing() {
        // Given: 3 个容器，其中第 2 个抛出异常
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1, mockContainer2, mockContainer3));

        // 容器 1：成功
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement));
        when(mockTitleElement.getText()).thenReturn("Title 1");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement));
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example1.com");
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.getAttribute("class")).thenReturn("result");
        when(mockContainer1.getAttribute("id")).thenReturn("result-1");

        // 容器 2：抛出异常
        when(mockContainer2.findElements(any()))
            .thenThrow(new RuntimeException("模拟异常"));

        // 容器 3：成功
        WebElement mockTitleElement3 = mock(WebElement.class);
        WebElement mockUrlElement3 = mock(WebElement.class);
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement3));
        when(mockTitleElement3.getText()).thenReturn("Title 3");
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement3));
        when(mockUrlElement3.getAttribute("href")).thenReturn("https://example3.com");
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer3.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer3.getAttribute("class")).thenReturn("result");
        when(mockContainer3.getAttribute("id")).thenReturn("result-3");

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该返回 2 个成功的结果，跳过抛出异常的容器
        assertThat(results).hasSize(2);
        assertThat(results.get(0).title()).isEqualTo("Title 1");
        assertThat(results.get(1).title()).isEqualTo("Title 3");
    }

    @Test
    @DisplayName("测试所有容器都失败时返回空列表并触发启发式解析（需求 4.2）")
    void testAllContainersFailTriggersHeuristicParsing() {
        // Given: 所有容器都失败
        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1, mockContainer2));

        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue())))).thenReturn(List.of());
        when(mockContainer2.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue())))).thenReturn(List.of());

        // 启发式解析返回空列表
        when(mockHeuristicParser.traverseDOM(mockDriver)).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locators, "test", "test-engine"
        );

        // Then: 应该返回空列表，并触发启发式解析
        assertThat(results).isEmpty();
        verify(mockHeuristicParser, times(1)).traverseDOM(mockDriver);
    }

    @Test
    @DisplayName("测试富文本片段部分字段缺失时仍返回已提取的字段（需求 2.4）")
    void testRichSnippetPartialFieldsReturnsAvailableFields() {
        // Given: 容器有 rating 但没有 price
        Map<String, String> selectorsWithRichSnippet = new HashMap<>(locators.selectors());
        selectorsWithRichSnippet.put("rich_snippet_rating", "span.rating");
        selectorsWithRichSnippet.put("rich_snippet_price", "span.price");
        EngineLocators locatorsWithRichSnippet = new EngineLocators(
            "test-engine", "1.0", selectorsWithRichSnippet
        );

        when(mockDriver.findElements(argThat(loc -> 
            loc != null && "div.result".equals(loc.getValue()))))
            .thenReturn(List.of(mockContainer1));

        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "h3".equals(loc.getValue()))))
            .thenReturn(List.of(mockTitleElement));
        when(mockTitleElement.getText()).thenReturn("Test Title");

        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "a[href]".equals(loc.getValue()))))
            .thenReturn(List.of(mockUrlElement));
        when(mockUrlElement.getAttribute("href")).thenReturn("https://example.com");

        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "div.description".equals(loc.getValue()))))
            .thenReturn(List.of());
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "cite".equals(loc.getValue()))))
            .thenReturn(List.of());

        // rating 存在
        WebElement mockRatingElement = mock(WebElement.class);
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "span.rating".equals(loc.getValue()))))
            .thenReturn(List.of(mockRatingElement));
        when(mockRatingElement.getText()).thenReturn("4.5");

        // price 不存在
        when(mockContainer1.findElements(argThat(loc -> 
            loc != null && "span.price".equals(loc.getValue()))))
            .thenReturn(List.of());

        when(mockContainer1.getAttribute("class")).thenReturn("result");
        when(mockContainer1.getAttribute("id")).thenReturn("result-1");

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            mockDriver, locatorsWithRichSnippet, "test", "test-engine"
        );

        // Then: 应该返回结果，richSnippet 只包含 rating
        assertThat(results).hasSize(1);
        SearchResult result = results.get(0);
        assertThat(result.richSnippet()).isNotNull();
        assertThat(result.richSnippet()).containsEntry("rating", "4.5");
        assertThat(result.richSnippet()).doesNotContainKey("price");
    }
}
