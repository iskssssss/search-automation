package com.zhixiaoyuan.search.infrastructure.proxy;

/**
 * 代理池统计信息
 * 
 * 包含代理池的整体统计数据：
 * - 总代理数
 * - 可用代理数
 * - 总成功次数
 * - 总失败次数
 * - 整体成功率
 * 
 * 模块：search-infrastructure
 */
public record ProxyPoolStatistics(
    int totalProxies,
    int availableProxies,
    int totalSuccess,
    int totalFailure,
    double overallSuccessRate
) {
    
    /**
     * 获取不可用代理数
     */
    public int unavailableProxies() {
        return totalProxies - availableProxies;
    }
    
    /**
     * 获取总请求数
     */
    public int totalRequests() {
        return totalSuccess + totalFailure;
    }
    
    /**
     * 获取整体失败率
     */
    public double overallFailureRate() {
        return 1.0 - overallSuccessRate;
    }
    
    @Override
    public String toString() {
        return String.format(
            "ProxyPoolStatistics{total=%d, available=%d, success=%d, failure=%d, successRate=%.2f%%}",
            totalProxies, availableProxies, totalSuccess, totalFailure, overallSuccessRate * 100
        );
    }
}
