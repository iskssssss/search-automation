package com.zhixiaoyuan.search.infrastructure.cache;

import com.zhixiaoyuan.search.domain.service.CacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 预测性缓存服务单元测试
 * 
 * 测试内容：
 * - 查询访问记录
 * - 热门查询识别
 * - LRU 淘汰策略
 * - 预加载建议生成
 * 
 * 模块：search-infrastructure
 * 设计特性 6：性能优化 - 预测性缓存
 */
@ExtendWith(MockitoExtension.class)
class PredictiveCacheServiceTest {
    
    @Mock
    private CacheService cacheService;
    
    private PredictiveCacheService predictiveCacheService;
    
    @BeforeEach
    void setUp() throws Exception {
        predictiveCacheService = new PredictiveCacheService(cacheService);
        
        // 使用反射设置配置参数
        setField(predictiveCacheService, "enabled", true);
        setField(predictiveCacheService, "maxStatisticsSize", 100);
        setField(predictiveCacheService, "hotQueryThreshold", 3);
        setField(predictiveCacheService, "preloadTopN", 10);
    }
    
    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
    
    @Test
    void testRecordQueryAccess_ShouldCreateStatistics() throws Exception {
        // Given
        String engine = "google";
        String keyword = "java";
        
        // When - 记录3次访问以达到热门查询阈值
        predictiveCacheService.recordQueryAccess(engine, keyword);
        predictiveCacheService.recordQueryAccess(engine, keyword);
        predictiveCacheService.recordQueryAccess(engine, keyword);
        
        // Then
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(10);
        assertThat(hotQueries).hasSize(1);
        assertThat(hotQueries.get(0).getEngine()).isEqualTo(engine);
        assertThat(hotQueries.get(0).getKeyword()).isEqualTo(keyword);
        assertThat(hotQueries.get(0).getAccessCount()).isEqualTo(3);
    }
    
    @Test
    void testRecordQueryAccess_BelowThreshold_ShouldNotBeHot() throws Exception {
        // Given
        String engine = "google";
        String keyword = "java";
        
        // When - 只记录2次访问（低于阈值3）
        predictiveCacheService.recordQueryAccess(engine, keyword);
        predictiveCacheService.recordQueryAccess(engine, keyword);
        
        // Then - 不应该被识别为热门查询
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(10);
        assertThat(hotQueries).isEmpty();
    }
    
    @Test
    void testRecordQueryAccess_ShouldIncrementCount() {
        // Given
        String engine = "google";
        String keyword = "java";
        
        // When
        predictiveCacheService.recordQueryAccess(engine, keyword);
        predictiveCacheService.recordQueryAccess(engine, keyword);
        predictiveCacheService.recordQueryAccess(engine, keyword);
        
        // Then
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(10);
        assertThat(hotQueries).hasSize(1);
        assertThat(hotQueries.get(0).getAccessCount()).isEqualTo(3);
    }
    
    @Test
    void testGetHotQueries_ShouldFilterByThreshold() throws Exception {
        // Given
        // 查询1：访问2次（低于阈值）
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "java");
        
        // 查询2：访问4次（达到阈值）
        predictiveCacheService.recordQueryAccess("google", "python");
        predictiveCacheService.recordQueryAccess("google", "python");
        predictiveCacheService.recordQueryAccess("google", "python");
        predictiveCacheService.recordQueryAccess("google", "python");
        
        // 查询3：访问1次（低于阈值）
        predictiveCacheService.recordQueryAccess("bing", "javascript");
        
        // When
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(10);
        
        // Then - 只有访问次数 >= 3 的查询
        assertThat(hotQueries).hasSize(1);
        assertThat(hotQueries.get(0).getKeyword()).isEqualTo("python");
        assertThat(hotQueries.get(0).getAccessCount()).isEqualTo(4);
    }
    
    @Test
    void testGetHotQueries_ShouldSortByHotScore() throws Exception {
        // Given
        // 查询1：访问5次
        for (int i = 0; i < 5; i++) {
            predictiveCacheService.recordQueryAccess("google", "java");
        }
        
        // 查询2：访问3次
        for (int i = 0; i < 3; i++) {
            predictiveCacheService.recordQueryAccess("google", "python");
        }
        
        // 查询3：访问4次
        for (int i = 0; i < 4; i++) {
            predictiveCacheService.recordQueryAccess("google", "javascript");
        }
        
        // When
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(10);
        
        // Then - 按热度分数降序排列
        assertThat(hotQueries).hasSize(3);
        assertThat(hotQueries.get(0).getKeyword()).isEqualTo("java");
        assertThat(hotQueries.get(0).getAccessCount()).isEqualTo(5);
        assertThat(hotQueries.get(1).getKeyword()).isEqualTo("javascript");
        assertThat(hotQueries.get(2).getKeyword()).isEqualTo("python");
    }
    
    @Test
    void testGetHotQueries_ShouldLimitResults() throws Exception {
        // Given
        for (int i = 0; i < 20; i++) {
            String keyword = "keyword" + i;
            for (int j = 0; j < 5; j++) {
                predictiveCacheService.recordQueryAccess("google", keyword);
            }
        }
        
        // When
        List<QueryStatistics> hotQueries = predictiveCacheService.getHotQueries(5);
        
        // Then
        assertThat(hotQueries).hasSize(5);
    }
    
    @Test
    void testGetPreloadSuggestions_ShouldFilterCachedQueries() throws Exception {
        // Given
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "java");
        
        predictiveCacheService.recordQueryAccess("google", "python");
        predictiveCacheService.recordQueryAccess("google", "python");
        predictiveCacheService.recordQueryAccess("google", "python");
        
        // Mock: java 已缓存，python 未缓存
        // 缓存键格式：search:query:google:{keyword_hash}
        when(cacheService.exists(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            // 生成 java 的缓存键来匹配
            String javaKey = CacheKeyGenerator.forSearchQuery("google", "java");
            return key.equals(javaKey);
        });
        
        // When
        List<QueryStatistics> suggestions = predictiveCacheService.getPreloadSuggestions();
        
        // Then - 只返回未缓存的查询
        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.get(0).getKeyword()).isEqualTo("python");
    }
    
    @Test
    void testLRUEviction_ShouldRemoveOldestEntries() throws Exception {
        // Given - 设置最大容量为 5
        setField(predictiveCacheService, "maxStatisticsSize", 5);
        
        // When - 添加 10 个查询
        for (int i = 0; i < 10; i++) {
            predictiveCacheService.recordQueryAccess("google", "keyword" + i);
        }
        
        // Then - 只保留最近的 5 个
        Map<String, Object> summary = predictiveCacheService.getStatisticsSummary();
        assertThat(summary.get("totalQueries")).isEqualTo(5);
    }
    
    @Test
    void testGetStatisticsSummary_ShouldReturnCorrectData() throws Exception {
        // Given
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "java");
        
        // When
        Map<String, Object> summary = predictiveCacheService.getStatisticsSummary();
        
        // Then
        assertThat(summary).containsKeys(
                "enabled", "totalQueries", "maxStatisticsSize", 
                "hotQueryThreshold", "preloadTopN", "top10HotQueries"
        );
        assertThat(summary.get("enabled")).isEqualTo(true);
        assertThat(summary.get("totalQueries")).isEqualTo(1);
    }
    
    @Test
    void testClearStatistics_ShouldRemoveAllData() throws Exception {
        // Given
        predictiveCacheService.recordQueryAccess("google", "java");
        predictiveCacheService.recordQueryAccess("google", "python");
        
        // When
        predictiveCacheService.clearStatistics();
        
        // Then
        Map<String, Object> summary = predictiveCacheService.getStatisticsSummary();
        assertThat(summary.get("totalQueries")).isEqualTo(0);
    }
    
    @Test
    void testDisabledService_ShouldNotRecordAccess() throws Exception {
        // Given
        setField(predictiveCacheService, "enabled", false);
        
        // When
        predictiveCacheService.recordQueryAccess("google", "java");
        
        // Then
        Map<String, Object> summary = predictiveCacheService.getStatisticsSummary();
        assertThat(summary.get("totalQueries")).isEqualTo(0);
    }
}
