package com.zhixiaoyuan.search.infrastructure.cache;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 查询统计信息单元测试
 * 
 * 测试内容：
 * - 访问计数
 * - 访问频率计算
 * - 热度分数计算
 * 
 * 模块：search-infrastructure
 * 设计特性 6：性能优化 - 预测性缓存
 */
class QueryStatisticsTest {
    
    @Test
    void testRecordAccess_ShouldIncrementCount() {
        // Given
        QueryStatistics stats = new QueryStatistics("google", "java");
        
        // When
        stats.recordAccess();
        stats.recordAccess();
        stats.recordAccess();
        
        // Then
        assertThat(stats.getAccessCount()).isEqualTo(3);
    }
    
    @Test
    void testGetAccessFrequency_ShouldCalculateCorrectly() throws InterruptedException {
        // Given
        QueryStatistics stats = new QueryStatistics("google", "java");
        
        // When
        stats.recordAccess();
        Thread.sleep(100); // 等待一小段时间
        stats.recordAccess();
        
        // Then
        double frequency = stats.getAccessFrequency();
        assertThat(frequency).isGreaterThan(0);
    }
    
    @Test
    void testGetHotScore_ShouldDecreaseOverTime() throws InterruptedException {
        // Given
        QueryStatistics stats = new QueryStatistics("google", "java");
        stats.recordAccess();
        stats.recordAccess();
        stats.recordAccess();
        
        // When
        double initialScore = stats.getHotScore();
        Thread.sleep(100); // 等待一段时间
        double laterScore = stats.getHotScore();
        
        // Then - 热度分数应该随时间衰减
        assertThat(laterScore).isLessThan(initialScore);
    }
    
    @Test
    void testGetHotScore_ShouldIncreaseWithMoreAccess() {
        // Given
        QueryStatistics stats1 = new QueryStatistics("google", "java");
        QueryStatistics stats2 = new QueryStatistics("google", "python");
        
        // When
        stats1.recordAccess();
        stats1.recordAccess();
        
        stats2.recordAccess();
        stats2.recordAccess();
        stats2.recordAccess();
        stats2.recordAccess();
        
        // Then - 访问次数多的热度分数更高
        assertThat(stats2.getHotScore()).isGreaterThan(stats1.getHotScore());
    }
    
    @Test
    void testToString_ShouldContainKeyInformation() {
        // Given
        QueryStatistics stats = new QueryStatistics("google", "java");
        stats.recordAccess();
        
        // When
        String str = stats.toString();
        
        // Then
        assertThat(str).contains("google");
        assertThat(str).contains("java");
        assertThat(str).contains("count=1");
    }
}
