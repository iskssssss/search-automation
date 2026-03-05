package com.zhixiaoyuan.search.adapter.duckduckgo;

import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.impl.duckduckgo.DuckDuckGoAdapter;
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
 * DuckDuckGo 适配器参数映射单元测试
 * 
 * 测试目标：
 * 1. 测试通用参数到 DuckDuckGo 特定参数的映射
 * 2. 测试 URL 构建的正确性
 * 3. 验证 DuckDuckGo 特有的参数格式
 * 
 * 需求：6.3
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DuckDuckGo 适配器 - 参数映射测试")
class DuckDuckGoAdapterParameterMappingTest {

    @Mock
    private LocatorConfigLoader locatorConfigLoader;
    
    @Mock
    private ResultParser resultParser;
    
    private DuckDuckGoAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new DuckDuckGoAdapter(locatorConfigLoader, resultParser);
    }

    @Test
    @DisplayName("测试基础关键词映射 - keyword -> q")
    void testBasicKeywordMapping() {
        // Given: 只包含关键词的查询
        SearchQuery query = new SearchQuery("privacy search");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 URL 包含正确的参数
        assertThat(url).startsWith("https://duckduckgo.com/?q=");
        assertThat(url).contains("q=privacy+search");
    }

    @Test
    @DisplayName("测试地区映射 - region=us -> kl=us-en")
    void testRegionMappingUS() {
        // Given: 包含美国地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "us",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 kl 参数（DuckDuckGo 使用 kl 表示地区）
        assertThat(url).contains("&kl=us-en");
    }

    @Test
    @DisplayName("测试地区映射 - region=cn -> kl=cn-zh")
    void testRegionMappingCN() {
        // Given: 包含中国地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "cn",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 kl 参数
        assertThat(url).contains("&kl=cn-zh");
    }

    @Test
    @DisplayName("测试地区映射 - region=uk -> kl=uk-en")
    void testRegionMappingUK() {
        // Given: 包含英国地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "uk",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 kl 参数
        assertThat(url).contains("&kl=uk-en");
    }

    @Test
    @DisplayName("测试地区映射 - 未知地区 -> 不添加 kl 参数")
    void testRegionMappingUnknown() {
        // Given: 包含未知地区参数的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null,
            "unknown",  // region
            null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证不包含 kl 参数
        assertThat(url).doesNotContain("&kl=");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=true -> kp=1")
    void testSafeSearchMappingEnabled() {
        // Given: 启用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            true  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 kp 参数（DuckDuckGo 使用 kp=1 表示严格模式）
        assertThat(url).contains("&kp=1");
    }

    @Test
    @DisplayName("测试安全搜索映射 - safeSearch=false -> kp=-2")
    void testSafeSearchMappingDisabled() {
        // Given: 禁用安全搜索的查询
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null, null, null,
            false  // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 kp 参数（DuckDuckGo 使用 kp=-2 表示关闭）
        assertThat(url).contains("&kp=-2");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_HOUR -> df=d (降级为天)")
    void testTimeRangeMappingPastHour() {
        // Given: 过去 1 小时的查询（DuckDuckGo 不支持小时级别）
        SearchQuery query = new SearchQuery(
            "test",
            null, null, null, null, null,
            TimeRange.PAST_HOUR,
            null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 df 参数（降级为天级别）
        assertThat(url).contains("&df=d");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_24H -> df=d")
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
        
        // Then: 验证 df 参数
        assertThat(url).contains("&df=d");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_WEEK -> df=w")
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
        
        // Then: 验证 df 参数
        assertThat(url).contains("&df=w");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_MONTH -> df=m")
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
        
        // Then: 验证 df 参数
        assertThat(url).contains("&df=m");
    }

    @Test
    @DisplayName("测试时间范围映射 - PAST_YEAR -> df=y")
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
        
        // Then: 验证 df 参数
        assertThat(url).contains("&df=y");
    }

    @Test
    @DisplayName("测试时间范围映射 - ANY -> 不添加 df 参数")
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
        
        // Then: 验证不包含 df 参数
        assertThat(url).doesNotContain("&df=");
    }

    @Test
    @DisplayName("测试默认参数 - ia=web")
    void testDefaultParameter() {
        // Given: 任意查询
        SearchQuery query = new SearchQuery("test");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证包含默认的 ia=web 参数
        assertThat(url).contains("&ia=web");
    }

    @Test
    @DisplayName("测试完整参数映射 - 所有参数组合")
    void testCompleteParameterMapping() {
        // Given: 包含所有参数的查询
        SearchQuery query = new SearchQuery(
            "privacy search engine",
            null,            // maxResults (DuckDuckGo 不支持)
            null,            // page (DuckDuckGo 不支持)
            Duration.ofSeconds(30),
            null,            // language (DuckDuckGo 不使用单独的语言参数)
            "us",            // region
            TimeRange.PAST_MONTH,
            null,
            true             // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证所有参数都正确映射
        assertThat(url).startsWith("https://duckduckgo.com/?q=");
        assertThat(url).contains("q=privacy+search+engine");
        assertThat(url).contains("&kl=us-en");
        assertThat(url).contains("&kp=1");
        assertThat(url).contains("&df=m");
        assertThat(url).contains("&ia=web");
    }

    @Test
    @DisplayName("测试 maxResults 和 page 参数被忽略")
    void testMaxResultsAndPageIgnored() {
        // Given: 包含 maxResults 和 page 的查询（DuckDuckGo 不支持这些参数）
        SearchQuery query = new SearchQuery(
            "test",
            50,  // maxResults
            3,   // page
            null, null, null, null, null, null
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证不包含 num/count/rn 和 start/first/pn 参数
        assertThat(url).doesNotContain("num=");
        assertThat(url).doesNotContain("count=");
        assertThat(url).doesNotContain("rn=");
        assertThat(url).doesNotContain("start=");
        assertThat(url).doesNotContain("first=");
        assertThat(url).doesNotContain("pn=");
    }

    @Test
    @DisplayName("测试适配器元数据")
    void testAdapterMetadata() {
        // Then: 验证适配器名称和版本
        assertThat(adapter.getName()).isEqualTo("duckduckgo");
        assertThat(adapter.getVersion()).isEqualTo("1.0");
    }
}
