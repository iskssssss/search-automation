package com.zhixiaoyuan.search.adapter.baidu;

import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.impl.baidu.BaiduAdapter;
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
 * 百度适配器参数映射单元测试
 * 
 * 测试目标：
 * 1. 测试通用参数到百度特定参数的映射
 * 2. 测试 URL 构建的正确性
 * 3. 验证百度特有的参数格式
 * 
 * 需求：6.3
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("百度适配器 - 参数映射测试")
class BaiduAdapterParameterMappingTest {

    @Mock
    private LocatorConfigLoader locatorConfigLoader;
    
    @Mock
    private ResultParser resultParser;
    
    private BaiduAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new BaiduAdapter(locatorConfigLoader, resultParser);
    }

    @Test
    @DisplayName("测试基础关键词映射 - keyword -> wd")
    void testBasicKeywordMapping() {
        // Given: 只包含关键词的查询
        SearchQuery query = new SearchQuery("百度搜索");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 URL 包含正确的参数（百度使用 wd 而不是 q）
        assertThat(url).startsWith("https://www.baidu.com/s?wd=");
        assertThat(url).contains("wd=%E7%99%BE%E5%BA%A6%E6%90%9C%E7%B4%A2");
    }

    @Test
    @DisplayName("测试最大结果数映射 - maxResults -> rn")
    void testMaxResultsMapping() {
        // Given: 包含 maxResults 的查询
        SearchQuery query = new SearchQuery(
            "test",
            50,  // maxResults
            null, null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 rn 参数（百度使用 rn 而不是 num）
        assertThat(url).contains("&rn=50");
    }

    @Test
    @DisplayName("测试页码映射 - page -> pn")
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
        
        // Then: 验证 pn 参数（百度使用 pn，从 0 开始，第 2 页是 10）
        assertThat(url).contains("&pn=10");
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
        
        // Then: 验证 pn 参数（第 3 页从第 40 条开始）
        assertThat(url).contains("&pn=40");
    }

    @Test
    @DisplayName("测试语言编码 - 默认 UTF-8")
    void testLanguageEncoding() {
        // Given: 任意查询
        SearchQuery query = new SearchQuery("test");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 ie 参数（百度默认使用 utf-8 编码）
        assertThat(url).contains("&ie=utf-8");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_HOUR -> stf=1")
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
        
        // Then: 验证 gpc 参数（百度使用 gpc 参数）
        assertThat(url).contains("&gpc=stf=1");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_24H -> stf=2")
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
        
        // Then: 验证 gpc 参数
        assertThat(url).contains("&gpc=stf=2");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_WEEK -> stf=4")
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
        
        // Then: 验证 gpc 参数
        assertThat(url).contains("&gpc=stf=4");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_MONTH -> stf=8")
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
        
        // Then: 验证 gpc 参数
        assertThat(url).contains("&gpc=stf=8");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_YEAR -> stf=16")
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
        
        // Then: 验证 gpc 参数
        assertThat(url).contains("&gpc=stf=16");
    }

    @Test
    @DisplayName("测试时间范围映射 - ANY -> 不添加 gpc 参数")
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
        
        // Then: 验证不包含 gpc 参数
        assertThat(url).doesNotContain("&gpc=");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=true -> safe=1")
    void testSafeSearchMappingEnabled() {
        // Given: 启用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            true  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 safe 参数（百度使用 safe=1）
        assertThat(url).contains("&safe=1");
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
            "人工智能",
            30,              // maxResults
            2,               // page
            Duration.ofSeconds(30),
            null,            // language (百度不使用此参数)
            null,            // region (百度不使用此参数)
            TimeRange.PAST_WEEK,
            null,
            true             // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证所有参数都正确映射
        assertThat(url).startsWith("https://www.baidu.com/s?wd=");
        assertThat(url).contains("wd=%E4%BA%BA%E5%B7%A5%E6%99%BA%E8%83%BD");
        assertThat(url).contains("&rn=30");
        assertThat(url).contains("&pn=30");  // 第 2 页，每页 30 条，从第 30 条开始
        assertThat(url).contains("&ie=utf-8");
        assertThat(url).contains("&gpc=stf=4");
        assertThat(url).contains("&safe=1");
    }

    @Test
    @DisplayName("测试 URL 编码 - 中文字符")
    void testUrlEncodingChineseCharacters() {
        // Given: 包含中文字符的关键词
        SearchQuery query = new SearchQuery("机器学习");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证中文字符被正确编码
        assertThat(url).contains("wd=%E6%9C%BA%E5%99%A8%E5%AD%A6%E4%B9%A0");
    }

    @Test
    @DisplayName("测试适配器元数据")
    void testAdapterMetadata() {
        // Then: 验证适配器名称和版本
        assertThat(adapter.getName()).isEqualTo("baidu");
        assertThat(adapter.getVersion()).isEqualTo("1.0");
    }
}
