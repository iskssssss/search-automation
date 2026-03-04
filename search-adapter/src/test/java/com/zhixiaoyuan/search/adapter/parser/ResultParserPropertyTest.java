package com.zhixiaoyuan.search.adapter.parser;

import com.zhixiaoyuan.search.adapter.config.EngineLocators;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import net.jqwik.api.*;
import org.junit.jupiter.api.BeforeEach;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 属性测试：结果解析和清洗
 * 
 * 属性 5: 结果解析和清洗
 * 验证需求: 2.1
 * 
 * 测试目标：
 * 1. 验证 HTML 标签被正确清除
 * 2. 验证脚本和样式被正确清除
 * 3. 验证空白符被正确规范化
 * 4. 验证清洗后的文本不包含 HTML 特殊字符
 * 
 * 测试策略：
 * 使用 Mock 对象模拟 WebDriver 和 WebElement，测试 ResultParser 的解析和清洗逻辑
 * 
 * 模块：search-adapter
 */
class ResultParserPropertyTest {

    // 注意：jqwik 的 @Property 测试不会自动调用 @BeforeEach
    // 所以我们在每个测试方法中手动创建实例

    /**
     * 属性 5.1: HTML 标签被正确清除
     * 
     * 验证需求: 2.1
     * 
     * 属性描述：
     * 对于任意包含 HTML 标签的文本，清洗后的结果不应包含任何 HTML 标签
     * 
     * 测试策略：
     * 1. 生成包含各种 HTML 标签的随机文本
     * 2. 模拟 WebElement 返回这些文本
     * 3. 调用 parseResults 方法
     * 4. 验证返回的 SearchResult 中的字段不包含 HTML 标签
     */
    @Property(tries = 100)
    @Label("属性 5.1: HTML 标签被正确清除")
    void htmlTagsShouldBeRemovedFromParsedResults(
        @ForAll("plainTextForTitle") String plainTitle,
        @ForAll("plainTextForDescription") String plainDescription
    ) {
        // 初始化 ResultParser
        HeuristicParser heuristicParser = mock(HeuristicParser.class);
        ResultParser resultParser = new ResultParser(heuristicParser);
        
        // Given: 创建测试上下文并配置 Mock 对象
        // 注意：我们模拟 getText() 返回包含 HTML 标签的文本
        // 但 Jsoup.clean() 会清除这些标签，所以我们需要确保有足够的纯文本内容
        TestContext ctx = createTestContext();
        EngineLocators locators = createMockLocators();
        
        // 构造包含 HTML 标签的文本
        String titleWithTags = "<b>" + plainTitle + "</b>";
        String descriptionWithTags = "<p>" + plainDescription + "</p>";
        
        // 配置 Mock 对象返回值
        when(ctx.mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(ctx.mockContainer));
        
        // 配置标题元素
        when(ctx.mockContainer.findElements(Locator.css("h3")))
            .thenReturn(List.of(ctx.mockTitleElement));
        when(ctx.mockTitleElement.getText()).thenReturn(titleWithTags);
        
        // 配置 URL 元素
        when(ctx.mockContainer.findElements(Locator.css("a[href]")))
            .thenReturn(List.of(ctx.mockUrlElement));
        when(ctx.mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(ctx.mockUrlElement.getText()).thenReturn("https://example.com");
        
        // 配置描述元素
        when(ctx.mockContainer.findElements(Locator.css("div.desc")))
            .thenReturn(List.of(ctx.mockDescriptionElement));
        when(ctx.mockDescriptionElement.getText()).thenReturn(descriptionWithTags);
        
        // 配置容器属性
        when(ctx.mockContainer.getAttribute("class")).thenReturn("result");
        when(ctx.mockContainer.getAttribute("id")).thenReturn("result-1");
        
        // 配置其他可选字段返回空列表
        when(ctx.mockContainer.findElements(Locator.css("cite"))).thenReturn(List.of());
        when(ctx.mockContainer.findElements(Locator.css("span:contains('广告')"))).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            ctx.mockDriver,
            locators,
            "test",
            "google"
        );

        // Then: 验证 HTML 标签被清除
        assertThat(results).isNotEmpty();
        
        SearchResult result = results.get(0);
        
        // 验证标题不包含 HTML 标签
        assertThat(result.title())
            .doesNotContain("<")
            .doesNotContain(">")
            .doesNotContain("</")
            .isEqualTo(plainTitle);  // 应该等于原始纯文本
        
        // 验证描述不包含 HTML 标签（如果存在）
        if (result.description() != null) {
            assertThat(result.description())
                .doesNotContain("<")
                .doesNotContain(">")
                .doesNotContain("</")
                .isEqualTo(plainDescription);  // 应该等于原始纯文本
        }
    }

    /**
     * 属性 5.2: 脚本和样式被正确清除
     * 
     * 验证需求: 2.1
     * 
     * 属性描述：
     * 对于任意包含 <script> 或 <style> 标签的文本，清洗后的结果不应包含这些标签及其内容
     * 
     * 测试策略：
     * 1. 生成包含 <script> 和 <style> 标签的随机文本
     * 2. 模拟 WebElement 返回这些文本
     * 3. 调用 parseResults 方法
     * 4. 验证返回的 SearchResult 中的字段不包含脚本和样式内容
     */
    @Property(tries = 100)
    @Label("属性 5.2: 脚本和样式被正确清除")
    void scriptsAndStylesShouldBeRemovedFromParsedResults(
        @ForAll("plainTextForTitle") String plainTitle,
        @ForAll("plainTextForDescription") String plainDescription
    ) {
        // 初始化 ResultParser
        HeuristicParser heuristicParser = mock(HeuristicParser.class);
        ResultParser resultParser = new ResultParser(heuristicParser);
        
        // Given: 创建测试上下文并配置 Mock 对象
        TestContext ctx = createTestContext();
        EngineLocators locators = createMockLocators();
        
        // 构造包含脚本和样式标签的文本
        String titleWithScripts = "<script>alert('xss')</script>" + plainTitle + "<style>body{display:none}</style>";
        String descriptionWithScripts = plainDescription + "<script src='evil.js'></script>";
        
        // 配置 Mock 对象返回值
        when(ctx.mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(ctx.mockContainer));
        
        when(ctx.mockContainer.findElements(Locator.css("h3")))
            .thenReturn(List.of(ctx.mockTitleElement));
        when(ctx.mockTitleElement.getText()).thenReturn(titleWithScripts);
        
        when(ctx.mockContainer.findElements(Locator.css("a[href]")))
            .thenReturn(List.of(ctx.mockUrlElement));
        when(ctx.mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(ctx.mockUrlElement.getText()).thenReturn("https://example.com");
        
        when(ctx.mockContainer.findElements(Locator.css("div.desc")))
            .thenReturn(List.of(ctx.mockDescriptionElement));
        when(ctx.mockDescriptionElement.getText()).thenReturn(descriptionWithScripts);
        
        when(ctx.mockContainer.getAttribute("class")).thenReturn("result");
        when(ctx.mockContainer.getAttribute("id")).thenReturn("result-1");
        
        // 配置其他可选字段返回空列表
        when(ctx.mockContainer.findElements(Locator.css("cite"))).thenReturn(List.of());
        when(ctx.mockContainer.findElements(Locator.css("span:contains('广告')"))).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            ctx.mockDriver,
            locators,
            "test",
            "google"
        );

        // Then: 验证脚本和样式被清除
        assertThat(results).isNotEmpty();
        
        SearchResult result = results.get(0);
        
        // 验证标题不包含脚本和样式标签
        assertThat(result.title())
            .doesNotContainIgnoringCase("<script")
            .doesNotContainIgnoringCase("</script>")
            .doesNotContainIgnoringCase("<style")
            .doesNotContainIgnoringCase("</style>")
            .doesNotContainIgnoringCase("alert")
            .doesNotContainIgnoringCase("evil.js")
            .isEqualTo(plainTitle);
        
        // 验证描述不包含脚本和样式标签（如果存在）
        if (result.description() != null) {
            assertThat(result.description())
                .doesNotContainIgnoringCase("<script")
                .doesNotContainIgnoringCase("</script>")
                .doesNotContainIgnoringCase("<style")
                .doesNotContainIgnoringCase("</style>")
                .doesNotContainIgnoringCase("evil.js")
                .isEqualTo(plainDescription);
        }
    }

    /**
     * 属性 5.3: 空白符被正确规范化
     * 
     * 验证需求: 2.1
     * 
     * 属性描述：
     * 对于任意包含多余空白符（空格、制表符、换行符）的文本，清洗后的结果应该：
     * 1. 去除前后空白符
     * 2. 将连续的空白符替换为单个空格
     * 
     * 测试策略：
     * 1. 生成包含多余空白符的随机文本
     * 2. 模拟 WebElement 返回这些文本
     * 3. 调用 parseResults 方法
     * 4. 验证返回的 SearchResult 中的字段空白符被规范化
     */
    @Property(tries = 100)
    @Label("属性 5.3: 空白符被正确规范化")
    void whitespaceShouldBeNormalizedInParsedResults(
        @ForAll("plainTextForTitle") String plainTitle,
        @ForAll("plainTextForDescription") String plainDescription
    ) {
        // 初始化 ResultParser
        HeuristicParser heuristicParser = mock(HeuristicParser.class);
        ResultParser resultParser = new ResultParser(heuristicParser);
        
        // Given: 创建测试上下文并配置 Mock 对象
        TestContext ctx = createTestContext();
        EngineLocators locators = createMockLocators();
        
        // 构造包含多余空白符的文本
        String titleWithWhitespace = "  \t" + plainTitle + "  \n  ";
        String descriptionWithWhitespace = "\n\n  " + plainDescription + "\t\t  ";
        
        // 配置 Mock 对象返回值
        when(ctx.mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(ctx.mockContainer));
        
        when(ctx.mockContainer.findElements(Locator.css("h3")))
            .thenReturn(List.of(ctx.mockTitleElement));
        when(ctx.mockTitleElement.getText()).thenReturn(titleWithWhitespace);
        
        when(ctx.mockContainer.findElements(Locator.css("a[href]")))
            .thenReturn(List.of(ctx.mockUrlElement));
        when(ctx.mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(ctx.mockUrlElement.getText()).thenReturn("https://example.com");
        
        when(ctx.mockContainer.findElements(Locator.css("div.desc")))
            .thenReturn(List.of(ctx.mockDescriptionElement));
        when(ctx.mockDescriptionElement.getText()).thenReturn(descriptionWithWhitespace);
        
        when(ctx.mockContainer.getAttribute("class")).thenReturn("result");
        when(ctx.mockContainer.getAttribute("id")).thenReturn("result-1");
        
        // 配置其他可选字段返回空列表
        when(ctx.mockContainer.findElements(Locator.css("cite"))).thenReturn(List.of());
        when(ctx.mockContainer.findElements(Locator.css("span:contains('广告')"))).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            ctx.mockDriver,
            locators,
            "test",
            "google"
        );

        // Then: 验证空白符被规范化
        assertThat(results).isNotEmpty();
        
        SearchResult result = results.get(0);
        
        // 验证标题没有前后空白符
        assertThat(result.title())
            .isEqualTo(result.title().trim())
            .isEqualTo(plainTitle);
        
        // 验证标题没有连续的空白符
        assertThat(result.title())
            .doesNotContainPattern("\\s{2,}");  // 不包含 2 个或更多连续空白符
        
        // 验证描述没有前后空白符和连续空白符（如果存在）
        if (result.description() != null) {
            assertThat(result.description())
                .isEqualTo(result.description().trim())
                .doesNotContainPattern("\\s{2,}")
                .isEqualTo(plainDescription);
        }
    }

    /**
     * 属性 6: 可选字段缺失时返回 null
     * 
     * 验证需求: 2.4
     * 
     * 属性描述：
     * 当可选字段（如 displayUrl, richSnippet）在 DOM 中缺失时，解析器应该：
     * 1. 不抛出异常
     * 2. 将缺失的字段设置为 null
     * 3. 仍然返回包含必需字段的有效 SearchResult
     * 
     * 测试策略：
     * 1. 模拟 DOM 中缺少可选字段的情况
     * 2. 调用 parseResults 方法
     * 3. 验证不抛出异常
     * 4. 验证可选字段为 null
     * 5. 验证必需字段（title, url）仍然存在
     */
    @Property(tries = 100)
    @Label("属性 6: 可选字段缺失时返回 null")
    void optionalFieldsShouldReturnNullWhenMissing(
        @ForAll("plainTextForTitle") String plainTitle
    ) {
        // 初始化 ResultParser
        HeuristicParser heuristicParser = mock(HeuristicParser.class);
        ResultParser resultParser = new ResultParser(heuristicParser);
        
        // Given: 创建测试上下文，只配置必需字段，可选字段返回空列表
        TestContext ctx = createTestContext();
        EngineLocators locators = createMockLocators();
        
        // 配置 Mock 对象返回值
        when(ctx.mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(ctx.mockContainer));
        
        // 配置必需字段：标题
        when(ctx.mockContainer.findElements(Locator.css("h3")))
            .thenReturn(List.of(ctx.mockTitleElement));
        when(ctx.mockTitleElement.getText()).thenReturn(plainTitle);
        
        // 配置必需字段：URL
        when(ctx.mockContainer.findElements(Locator.css("a[href]")))
            .thenReturn(List.of(ctx.mockUrlElement));
        when(ctx.mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(ctx.mockUrlElement.getText()).thenReturn("https://example.com");
        
        // 配置可选字段：描述 - 返回空列表（缺失）
        when(ctx.mockContainer.findElements(Locator.css("div.desc")))
            .thenReturn(List.of());
        
        // 配置可选字段：displayUrl - 返回空列表（缺失）
        when(ctx.mockContainer.findElements(Locator.css("cite")))
            .thenReturn(List.of());
        
        // 配置可选字段：广告标识 - 返回空列表（缺失）
        when(ctx.mockContainer.findElements(Locator.css("span:contains('广告')")))
            .thenReturn(List.of());
        
        // 配置容器属性
        when(ctx.mockContainer.getAttribute("class")).thenReturn("result");
        when(ctx.mockContainer.getAttribute("id")).thenReturn("result-1");

        // When: 解析结果（不应抛出异常）
        List<SearchResult> results = resultParser.parseResults(
            ctx.mockDriver,
            locators,
            "test",
            "google"
        );

        // Then: 验证可选字段为 null，必需字段存在
        assertThat(results).isNotEmpty();
        
        SearchResult result = results.get(0);
        
        // 验证必需字段存在
        assertThat(result.title())
            .isNotNull()
            .isEqualTo(plainTitle);
        
        assertThat(result.url())
            .isNotNull()
            .isEqualTo("https://example.com");
        
        assertThat(result.engine())
            .isNotNull()
            .isEqualTo("google");
        
        // 验证可选字段为 null
        assertThat(result.description())
            .as("描述字段应该为 null（可选字段缺失）")
            .isNull();
        
        assertThat(result.displayUrl())
            .as("displayUrl 字段应该为 null（可选字段缺失）")
            .isNull();
        
        // 验证 isAd 字段有默认值（false）
        assertThat(result.isAd())
            .as("isAd 字段应该有默认值 false")
            .isFalse();
        
        // 验证 richSnippet 字段为 null 或空 Map
        if (result.richSnippet() != null) {
            assertThat(result.richSnippet())
                .as("richSnippet 字段应该为空 Map（可选字段缺失）")
                .isEmpty();
        }
    }

    /**
     * 属性 5.4: 清洗后的文本不包含 HTML 实体
     * 
     * 验证需求: 2.1
     * 
     * 属性描述：
     * 对于任意包含 HTML 实体（如 &lt;, &gt;, &amp;）的文本，清洗后的结果应该：
     * 1. 将 HTML 实体转换为对应的字符
     * 2. 或者完全移除这些实体
     * 
     * 测试策略：
     * 1. 生成包含 HTML 实体的随机文本
     * 2. 模拟 WebElement 返回这些文本
     * 3. 调用 parseResults 方法
     * 4. 验证返回的 SearchResult 中的字段不包含未转换的 HTML 实体
     */
    @Property(tries = 100)
    @Label("属性 5.4: 清洗后的文本不包含未转换的 HTML 实体")
    void htmlEntitiesShouldBeHandledInParsedResults(
        @ForAll("plainTextForTitle") String plainTitle,
        @ForAll("plainTextForDescription") String plainDescription
    ) {
        // 初始化 ResultParser
        HeuristicParser heuristicParser = mock(HeuristicParser.class);
        ResultParser resultParser = new ResultParser(heuristicParser);
        
        // Given: 创建测试上下文并配置 Mock 对象
        TestContext ctx = createTestContext();
        EngineLocators locators = createMockLocators();
        
        // 构造包含 HTML 实体的文本
        String titleWithEntities = "&lt;" + plainTitle + "&gt;&amp;";
        String descriptionWithEntities = plainDescription + "&quot;&#39;";
        
        // 配置 Mock 对象返回值
        when(ctx.mockDriver.findElements(any(Locator.class)))
            .thenReturn(List.of(ctx.mockContainer));
        
        when(ctx.mockContainer.findElements(Locator.css("h3")))
            .thenReturn(List.of(ctx.mockTitleElement));
        when(ctx.mockTitleElement.getText()).thenReturn(titleWithEntities);
        
        when(ctx.mockContainer.findElements(Locator.css("a[href]")))
            .thenReturn(List.of(ctx.mockUrlElement));
        when(ctx.mockUrlElement.getAttribute("href")).thenReturn("https://example.com");
        when(ctx.mockUrlElement.getText()).thenReturn("https://example.com");
        
        when(ctx.mockContainer.findElements(Locator.css("div.desc")))
            .thenReturn(List.of(ctx.mockDescriptionElement));
        when(ctx.mockDescriptionElement.getText()).thenReturn(descriptionWithEntities);
        
        when(ctx.mockContainer.getAttribute("class")).thenReturn("result");
        when(ctx.mockContainer.getAttribute("id")).thenReturn("result-1");
        
        // 配置其他可选字段返回空列表
        when(ctx.mockContainer.findElements(Locator.css("cite"))).thenReturn(List.of());
        when(ctx.mockContainer.findElements(Locator.css("span:contains('广告')"))).thenReturn(List.of());

        // When: 解析结果
        List<SearchResult> results = resultParser.parseResults(
            ctx.mockDriver,
            locators,
            "test",
            "google"
        );

        // Then: 验证 HTML 实体被处理
        assertThat(results).isNotEmpty();
        
        SearchResult result = results.get(0);
        
        // 验证标题不包含常见的未转换 HTML 实体
        // 注意：Jsoup 会自动转换 HTML 实体，所以我们验证不包含原始实体形式
        assertThat(result.title())
            .doesNotContain("&lt;")
            .doesNotContain("&gt;")
            .doesNotContain("&amp;")
            .doesNotContain("&quot;")
            .doesNotContain("&#");
        
        // 验证描述不包含未转换的 HTML 实体（如果存在）
        if (result.description() != null) {
            assertThat(result.description())
                .doesNotContain("&lt;")
                .doesNotContain("&gt;")
                .doesNotContain("&amp;")
                .doesNotContain("&quot;")
                .doesNotContain("&#");
        }
    }

    // ==================== Arbitraries（数据生成器）====================

    /**
     * 生成纯文本（用于标题）
     */
    @Provide
    Arbitrary<String> plainTextForTitle() {
        return Arbitraries.strings()
            .alpha()
            .numeric()
            .withChars(' ')
            .ofMinLength(5)
            .ofMaxLength(50);
    }

    /**
     * 生成纯文本（用于描述）
     */
    @Provide
    Arbitrary<String> plainTextForDescription() {
        return Arbitraries.strings()
            .alpha()
            .numeric()
            .withChars(' ', '.', ',')
            .ofMinLength(10)
            .ofMaxLength(100);
    }

    // ==================== Helper Methods ====================

    /**
     * 创建测试上下文
     */
    private TestContext createTestContext() {
        TestContext ctx = new TestContext();
        ctx.mockDriver = mock(BrowserDriver.class);
        ctx.mockContainer = mock(WebElement.class);
        ctx.mockTitleElement = mock(WebElement.class);
        ctx.mockUrlElement = mock(WebElement.class);
        ctx.mockDescriptionElement = mock(WebElement.class);
        return ctx;
    }

    /**
     * 创建 Mock 的 EngineLocators 配置
     */
    private EngineLocators createMockLocators() {
        Map<String, String> selectors = Map.of(
            "result_container", "div.result",
            "title", "h3",
            "url", "a[href]",
            "description", "div.desc",
            "display_url", "cite",
            "ad_indicator", "span:contains('广告')"
        );
        
        return new EngineLocators(
            "1.0",
            "google",
            selectors
        );
    }

    /**
     * 测试上下文类
     */
    private static class TestContext {
        BrowserDriver mockDriver;
        WebElement mockContainer;
        WebElement mockTitleElement;
        WebElement mockUrlElement;
        WebElement mockDescriptionElement;
    }
}
