package com.zhixiaoyuan.search.adapter.google;

import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.impl.google.GoogleAdapterV1;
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
 * Google 适配器 V1 参数映射单元测试
 * 
 * 测试目标：
 * 1. 测试通用参数到 Google 特定参数的映射
 * 2. 测试 URL 构建的正确性
 * 3. 验证所有参数组合的正确性
 * 
 * 需求：6.3
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Google 适配器 V1 - 参数映射测试")
class GoogleAdapterV1ParameterMappingTest {

    @Mock
    private LocatorConfigLoader locatorConfigLoader;
    
    @Mock
    private ResultParser resultParser;
    
    private GoogleAdapterV1 adapter;

    @BeforeEach
    void setUp() {
        adapter = new GoogleAdapterV1(locatorConfigLoader, resultParser);
    }

    @Test
    @DisplayName("测试基础关键词映射 - keyword -> q")
    void testBasicKeywordMapping() {
        // Given: 只包含关键词的查询
        SearchQuery query = new SearchQuery("java programming");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 URL 包含正确的参数
        assertThat(url).startsWith("https://www.google.com/search?q=");
        assertThat(url).contains("q=java+programming");
    }

    @Test
    @DisplayName("测试最大结果数映射 - maxResults -> num")
    void testMaxResultsMapping() {
        // Given: 包含 maxResults 的查询
        SearchQuery query = new SearchQuery(
            "test",
            20,  // maxResults
            null, null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 num 参数
        assertThat(url).contains("&num=20");
    }

    @Test
    @DisplayName("测试页码映射 - page -> start")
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
        
        // Then: 验证 start 参数（第 2 页从第 10 条开始）
        assertThat(url).contains("&start=10");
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
        
        // Then: 验证 start 参数（第 3 页从第 40 条开始）
        assertThat(url).contains("&start=40");
    }

    @Test
    @DisplayName("测试语言映射 - language -> hl")
    void testLanguageMapping() {
        // Given: 包含语言参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null,
            "zh-CN",  // language
            null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 hl 参数
        assertThat(url).contains("&hl=zh-CN");
    }

    @Test
    @DisplayName("测试地区映射 - region -> gl")
    void testRegionMapping() {
        // Given: 包含地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "US",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 gl 参数
        assertThat(url).contains("&gl=US");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_HOUR -> qdr:h")
    void testTimeRangeMappingPastHour() {
        // Given: 过去 1 小时的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_HOUR,  // timeRange
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 tbs 参数
        assertThat(url).contains("&tbs=qdr:h");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_24H -> qdr:d")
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
        
        // Then: 验证 tbs 参数
        assertThat(url).contains("&tbs=qdr:d");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_WEEK -> qdr:w")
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
        
        // Then: 验证 tbs 参数
        assertThat(url).contains("&tbs=qdr:w");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_MONTH -> qdr:m")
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
        
        // Then: 验证 tbs 参数
        assertThat(url).contains("&tbs=qdr:m");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_YEAR -> qdr:y")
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
        
        // Then: 验证 tbs 参数
        assertThat(url).contains("&tbs=qdr:y");
    }

    @Test
    @DisplayName("测试时间范围映射 - ANY -> 不添加 tbs 参数")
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
        
        // Then: 验证不包含 tbs 参数
        assertThat(url).doesNotContain("&tbs=");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=true -> safe=active")
    void testSafeSearchMappingEnabled() {
        // Given: 启用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            true  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 safe 参数
        assertThat(url).contains("&safe=active");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=false -> 不添加 safe 参数")
    void testSafeSearchMappingDisabled() {
        // Given: 禁用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            false  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证不包含 safe 参数
        assertThat(url).doesNotContain("&safe=");
    }

    @Test
    @DisplayName("测试完整参数映射 - 所有参数组合")
    void testCompleteParameterMapping() {
        // Given: 包含所有参数的查询
        SearchQuery query = new SearchQuery(
            "java programming",
            20,              // maxResults
            2,               // page
            Duration.ofSeconds(30),
            "zh-CN",         // language
            "CN",            // region
            TimeRange.PAST_WEEK,
            null,
            true             // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证所有参数都正确映射
        assertThat(url).startsWith("https://www.google.com/search?q=");
        assertThat(url).contains("q=java+programming");
        assertThat(url).contains("&num=20");
        assertThat(url).contains("&start=20");  // 第 2 页，每页 20 条，从第 20 条开始
        assertThat(url).contains("&hl=zh-CN");
        assertThat(url).contains("&gl=CN");
        assertThat(url).contains("&tbs=qdr:w");
        assertThat(url).contains("&safe=active");
    }

    @Test
    @DisplayName("测试 URL 编码 - 特殊字符")
    void testUrlEncodingSpecialCharacters() {
        // Given: 包含特殊字符的关键词
        SearchQuery query = new SearchQuery("java & python");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证特殊字符被正确编码
        assertThat(url).contains("q=java+%26+python");
    }

    @Test
    @DisplayName("测试 URL 编码 - 中文字符")
    void testUrlEncodingChineseCharacters() {
        // Given: 包含中文字符的关键词
        SearchQuery query = new SearchQuery("搜索引擎");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证中文字符被正确编码
        assertThat(url).contains("q=%E6%90%9C%E7%B4%A2%E5%BC%95%E6%93%8E");
    }

    @Test
    @DisplayName("测试适配器元数据")
    void testAdapterMetadata() {
        // Then: 验证适配器名称和版本
        assertThat(adapter.getName()).isEqualTo("google");
        assertThat(adapter.getVersion()).isEqualTo("1.0");
    }
}
