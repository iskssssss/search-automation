package com.zhixiaoyuan.search.infrastructure.cache;

import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.common.enums.TimeRange;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CacheKeyGenerator 单元测试
 * 
 * 测试内容：
 * - 搜索结果缓存键生成
 * - 搜索查询缓存键生成
 * - 通用缓存键生成
 * - 参数哈希一致性
 * 
 * 模块：search-infrastructure
 * 需求：11.4
 */
class CacheKeyGeneratorTest {
    
    @Test
    void testForSearchResult_shouldGenerateConsistentKey() {
        // Given
        SearchQuery query = new SearchQuery(
            "java programming",
            10,
            1,
            Duration.ofSeconds(30),
            "en-US",
            "US",
            TimeRange.ANY,
            DeviceType.DESKTOP,
            false
        );
        
        // When
        String key1 = CacheKeyGenerator.forSearchResult("google", query);
        String key2 = CacheKeyGenerator.forSearchResult("google", query);
        
        // Then
        assertThat(key1).isEqualTo(key2);
        assertThat(key1).startsWith("search:result:google:");
    }
    
    @Test
    void testForSearchResult_shouldGenerateDifferentKeysForDifferentKeywords() {
        // Given
        SearchQuery query1 = new SearchQuery("java");
        SearchQuery query2 = new SearchQuery("python");
        
        // When
        String key1 = CacheKeyGenerator.forSearchResult("google", query1);
        String key2 = CacheKeyGenerator.forSearchResult("google", query2);
        
        // Then
        assertThat(key1).isNotEqualTo(key2);
    }
    
    @Test
    void testForSearchResult_shouldGenerateDifferentKeysForDifferentEngines() {
        // Given
        SearchQuery query = new SearchQuery("java");
        
        // When
        String key1 = CacheKeyGenerator.forSearchResult("google", query);
        String key2 = CacheKeyGenerator.forSearchResult("bing", query);
        
        // Then
        assertThat(key1).isNotEqualTo(key2);
        assertThat(key1).contains(":google:");
        assertThat(key2).contains(":bing:");
    }
    
    @Test
    void testForSearchResult_shouldGenerateDifferentKeysForDifferentParams() {
        // Given
        SearchQuery query1 = new SearchQuery(
            "java",
            10,
            1,
            Duration.ofSeconds(30),
            "en-US",
            null,
            null,
            DeviceType.DESKTOP,
            false
        );
        
        SearchQuery query2 = new SearchQuery(
            "java",
            20,  // 不同的 maxResults
            1,
            Duration.ofSeconds(30),
            "en-US",
            null,
            null,
            DeviceType.DESKTOP,
            false
        );
        
        // When
        String key1 = CacheKeyGenerator.forSearchResult("google", query1);
        String key2 = CacheKeyGenerator.forSearchResult("google", query2);
        
        // Then
        assertThat(key1).isNotEqualTo(key2);
    }
    
    @Test
    void testForSearchResult_shouldHandleNullOptionalParams() {
        // Given
        SearchQuery query = new SearchQuery(
            "java",
            10,
            1,
            Duration.ofSeconds(30),
            null,  // language 为 null
            null,  // region 为 null
            null,  // timeRange 为 null
            DeviceType.DESKTOP,
            false
        );
        
        // When
        String key = CacheKeyGenerator.forSearchResult("google", query);
        
        // Then
        assertThat(key).isNotNull();
        assertThat(key).startsWith("search:result:google:");
    }
    
    @Test
    void testForSearchQuery_shouldGenerateConsistentKey() {
        // Given
        String engine = "google";
        String keyword = "java programming";
        
        // When
        String key1 = CacheKeyGenerator.forSearchQuery(engine, keyword);
        String key2 = CacheKeyGenerator.forSearchQuery(engine, keyword);
        
        // Then
        assertThat(key1).isEqualTo(key2);
        assertThat(key1).startsWith("search:query:google:");
    }
    
    @Test
    void testForSearchQuery_shouldGenerateDifferentKeysForDifferentKeywords() {
        // Given
        String engine = "google";
        
        // When
        String key1 = CacheKeyGenerator.forSearchQuery(engine, "java");
        String key2 = CacheKeyGenerator.forSearchQuery(engine, "python");
        
        // Then
        assertThat(key1).isNotEqualTo(key2);
    }
    
    @Test
    void testGenerate_shouldCombinePartsWithColon() {
        // When
        String key = CacheKeyGenerator.generate("prefix", "part1", "part2", "part3");
        
        // Then
        assertThat(key).isEqualTo("prefix:part1:part2:part3");
    }
    
    @Test
    void testGenerate_shouldHandleEmptyParts() {
        // When
        String key = CacheKeyGenerator.generate("prefix");
        
        // Then
        assertThat(key).isEqualTo("prefix:");
    }
    
    @Test
    void testGenerate_shouldHandleSinglePart() {
        // When
        String key = CacheKeyGenerator.generate("prefix", "part1");
        
        // Then
        assertThat(key).isEqualTo("prefix:part1");
    }
}
