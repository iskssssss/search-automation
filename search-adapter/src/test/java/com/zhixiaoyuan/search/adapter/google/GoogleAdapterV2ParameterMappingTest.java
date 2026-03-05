package com.zhixiaoyuan.search.adapter.google;

import com.zhixiaoyuan.search.adapter.config.LocatorConfigLoader;
import com.zhixiaoyuan.search.adapter.impl.google.GoogleAdapterV2;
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
 * Google 适配器 V2 参数映射单元测试
 * 
 * 测试目标：
 * 1. 验证 V2 与 V1 的参数映射一致性
 * 2. 测试 URL 构建的正确性
 * 3. 确保版本升级不影响参数映射逻辑
 * 
 * 需求：6.3
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Google 适配器 V2 - 参数映射测试")
class GoogleAdapterV2ParameterMappingTest {

    @Mock
    private LocatorConfigLoader locatorConfigLoader;
    
    @Mock
    private ResultParser resultParser;
    
    private GoogleAdapterV2 adapter;

    @BeforeEach
    void setUp() {
        adapter = new GoogleAdapterV2(locatorConfigLoader, resultParser);
    }

    @Test
    @DisplayName("测试基础关键词映射 - keyword -> q")
    void testBasicKeywordMapping() {
        // Given: 只包含关键词的查询
        SearchQuery query = new SearchQuery("python tutorial");
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证 URL 包含正确的参数
        assertThat(url).startsWith("https://www.google.com/search?q=");
        assertThat(url).contains("q=python+tutorial");
    }

    @Test
    @DisplayName("测试完整参数映射 - 所有参数组合")
    void testCompleteParameterMapping() {
        // Given: 包含所有参数的查询
        SearchQuery query = new SearchQuery(
            "machine learning",
            30,              // maxResults
            3,               // page
            Duration.ofSeconds(30),
            "en-US",         // language
            "US",            // region
            TimeRange.PAST_MONTH,
            null,
            true             // safeSearch
        );
        
        // When: 构建 URL
        String url = adapter.buildRequestUrl(query);
        
        // Then: 验证所有参数都正确映射
        assertThat(url).startsWith("https://www.google.com/search?q=");
        assertThat(url).contains("q=machine+learning");
        assertThat(url).contains("&num=30");
        assertThat(url).contains("&start=60");  // 第 3 页，每页 30 条，从第 60 条开始
        assertThat(url).contains("&hl=en-US");
        assertThat(url).contains("&gl=US");
        assertThat(url).contains("&tbs=qdr:m");
        assertThat(url).contains("&safe=active");
    }

    @Test
    @DisplayName("测试时间范围映射 - 所有时间范围选项")
    void testAllTimeRangeMappings() {
        // Test PAST_HOUR
        SearchQuery query1 = new SearchQuery("test", null, null, null, null, null, TimeRange.PAST_HOUR, null, null);
        assertThat(adapter.buildRequestUrl(query1)).contains("&tbs=qdr:h");
        
        // Test PAST_24H
        SearchQuery query2 = new SearchQuery("test", null, null, null, null, null, TimeRange.PAST_24H, null, null);
        assertThat(adapter.buildRequestUrl(query2)).contains("&tbs=qdr:d");
        
        // Test PAST_WEEK
        SearchQuery query3 = new SearchQuery("test", null, null, null, null, null, TimeRange.PAST_WEEK, null, null);
        assertThat(adapter.buildRequestUrl(query3)).contains("&tbs=qdr:w");
        
        // Test PAST_MONTH
        SearchQuery query4 = new SearchQuery("test", null, null, null, null, null, TimeRange.PAST_MONTH, null, null);
        assertThat(adapter.buildRequestUrl(query4)).contains("&tbs=qdr:m");
        
        // Test PAST_YEAR
        SearchQuery query5 = new SearchQuery("test", null, null, null, null, null, TimeRange.PAST_YEAR, null, null);
        assertThat(adapter.buildRequestUrl(query5)).contains("&tbs=qdr:y");
        
        // Test ANY
        SearchQuery query6 = new SearchQuery("test", null, null, null, null, null, TimeRange.ANY, null, null);
        assertThat(adapter.buildRequestUrl(query6)).doesNotContain("&tbs=");
    }

    @Test
    @DisplayName("测试适配器元数据")
    void testAdapterMetadata() {
        // Then: 验证适配器名称和版本
        assertThat(adapter.getName()).isEqualTo("google");
        assertThat(adapter.getVersion()).isEqualTo("2.0");
    }

    @Test
    @DisplayName("测试 V2 与 V1 参数映射一致性")
    void testV2ConsistencyWithV1() {
        // Given: 相同的查询参数
        SearchQuery query = new SearchQuery(
            "test query",
            15,
            2,
            Duration.ofSeconds(30),
            "zh-CN",
            "CN",
            TimeRange.PAST_WEEK,
            null,
            true
        );
        
        // When: V2 构建 URL
        String urlV2 = adapter.buildRequestUrl(query);
        
        // Then: 验证 V2 的参数映射与 V1 一致
        assertThat(urlV2).contains("q=test+query");
        assertThat(urlV2).contains("&num=15");
        assertThat(urlV2).contains("&start=15");
        assertThat(urlV2).contains("&hl=zh-CN");
        assertThat(urlV2).contains("&gl=CN");
        assertThat(urlV2).contains("&tbs=qdr:w");
        assertThat(urlV2).contains("&safe=active");
    }
}
