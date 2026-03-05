package com.zhixiaoyuan.search.adapter.bing;

import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.impl.bing.BingAdapter;
import com.zhixiaoyuan.search.adapter.parser.ResultParser;
import com.zhixiaoyuan.search.common.enums.TimeRange;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bing 适配器参数映射单元测试
 * 
 * 测试目标：
 * 1. 测试通用参数到 Bing 特定参数的映射
 * 2. 测试 URL 构建的正确性
 * 3. 验证 Bing 特有的参数格式
 * 
 * 需求：6.3
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Bing 适配器 - 参数映射测试")
class BingAdapterParameterMappingTest {

    @Mock
    private LocatorConfigLoader locatorConfigLoader;
    
    @Mock
    private ResultParser resultParser;
    
    private BingAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new BingAdapter(locatorConfigLoader, resultParser);
    }

    @Test
    @DisplayName("测试基础关键词映射 - keyword -> q")
    void testBasicKeywordMapping() {
        // Given: 只包含关键词的查询
        SearchQuery query = new SearchQuery("bing search");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 URL 包含正确的参数
        assertThat(url).startsWith("https://www.bing.com/search?q=");
        assertThat(url).contains("q=bing+search");
    }

    @Test
    @DisplayName("测试最大结果数映射 - maxResults -> count")
    void testMaxResultsMapping() {
        // Given: 包含 maxResults 的查询
        SearchQuery query = new SearchQuery(
            "test",
            25,  // maxResults
            null, null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 count 参数（Bing 使用 count 而不是 num）
        assertThat(url).contains("&count=25");
    }

    @Test
    @DisplayName("测试页码映射 - page -> first")
    void testPageMapping() {
        // Given: 第 2 页，每页 10 条结果
        SearchQuery query = new SearchQuery(
            "test",
            10,  // maxResults
            2,   // page
            null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 first 参数（Bing 使用 first，从 1 开始，第 2 页是 11）
        assertThat(url).contains("&first=11");
    }

    @Test
    @DisplayName("测试页码映射 - 第 3 页，每页 20 条")
    void testPageMappingWithCustomPageSize() {
        // Given: 第 3 页，每页 20 条结果
        SearchQuery query = new SearchQuery(
            "test",
            20,  // maxResults
            3,   // page
            null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 first 参数（第 3 页从第 41 条开始）
        assertThat(url).contains("&first=41");
    }

    @Test
    @DisplayName("测试语言映射 - language -> setlang")
    void testLanguageMapping() {
        // Given: 包含语言参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null,
            "en-US",  // language
            null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 setlang 参数（Bing 使用 setlang 而不是 hl）
        assertThat(url).contains("&setlang=en-US");
    }

    @Test
    @DisplayName("测试地区映射 - region -> cc")
    void testRegionMapping() {
        // Given: 包含地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "GB",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 cc 参数（Bing 使用 cc 表示 country code）
        assertThat(url).contains("&cc=GB");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_HOUR -> ex1:\"ez1\"")
    void testTimeRangeMappingPastHour() {
        // Given: 过去 1 小时的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_HOUR,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 filters 参数（Bing 使用 filters 而不是 tbs）
        assertThat(url).contains("&filters=ex1:\"ez1\"");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_24H -> ex1:\"ez2\"")
    void testTimeRangeMappingPast24H() {
        // Given: 过去 24 小时的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_24H,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 filters 参数
        assertThat(url).contains("&filters=ex1:\"ez2\"");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_WEEK -> ex1:\"ez3\"")
    void testTimeRangeMappingPastWeek() {
        // Given: 过去 1 周的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_WEEK,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 filters 参数
        assertThat(url).contains("&filters=ex1:\"ez3\"");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_MONTH -> ex1:\"ez4\"")
    void testTimeRangeMappingPastMonth() {
        // Given: 过去 1 月的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_MONTH,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 filters 参数
        assertThat(url).contains("&filters=ex1:\"ez4\"");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_YEAR -> ex1:\"ez5\"")
    void testTimeRangeMappingPastYear() {
        // Given: 过去 1 年的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_YEAR,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 filters 参数
        assertThat(url).contains("&filters=ex1:\"ez5\"");
    }

    @Test
    @DisplayName("测试时间范围映射 - ANY -> 不添加 filters 参数")
    void testTimeRangeMappingAny() {
        // Given: 任意时间的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.ANY,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证不包含 filters 参数
        assertThat(url).doesNotContain("&filters=");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=true -> adlt=strict")
    void testSafeSearchMappingEnabled() {
        // Given: 启用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            true  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 adlt 参数（Bing 使用 adlt 而不是 safe）
        assertThat(url).contains("&adlt=strict");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=false -> 不添加 adlt 参数")
    void testSafeSearchMappingDisabled() {
        // Given: 禁用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            false  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证不包含 adlt 参数
        assertThat(url).doesNotContain("&adlt=");
    }

    @Test
    @DisplayName("测试完整参数映射 - 所有参数组合")
    void testCompleteParameterMapping() {
        // Given: 包含所有参数的查询
        SearchQuery query = new SearchQuery(
            "microsoft azure",
            30,              // maxResults
            2,               // page
            Duration.ofSeconds(30),
            "en-GB",         // language
            "GB",            // region
            TimeRange.PAST_MONTH,
            null,
            true             // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证所有参数都正确映射
        assertThat(url).startsWith("https://www.bing.com/search?q=");
        assertThat(url).contains("q=microsoft+azure");
        assertThat(url).contains("&count=30");
        assertThat(url).contains("&first=31");  // 第 2 页，每页 30 条，从第 31 条开始
        assertThat(url).contains("&setlang=en-GB");
        assertThat(url).contains("&cc=GB");
        assertThat(url).contains("&filters=ex1:\"ez4\"");
        assertThat(url).contains("&adlt=strict");
    }

    @Test
    @DisplayName("测试适配器元数据")
    void testAdapterMetadata() {
        // Then: 验证适配器名称和版本
        assertThat(adapter.getName()).isEqualTo("bing");
        assertThat(adapter.getVersion()).isEqualTo("1.0");
    }
}
