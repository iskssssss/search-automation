package com.zhixiaoyuan.search.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 批量搜索响应 DTO
 * 
 * 用于返回批量搜索结果给客户端
 * 包含所有成功和失败的搜索任务信息
 * 
 * 模块：search-api
 * 需求：1.1, 6.2, 10.1
 */
public record BatchSearchResponse(
    @JsonProperty("trace_id")
    String traceId,
    
    @JsonProperty("total_requests")
    Integer totalRequests,
    
    @JsonProperty("successful_requests")
    Integer successfulRequests,
    
    @JsonProperty("failed_requests")
    Integer failedRequests,
    
    @JsonProperty("results")
    List<SearchResponse> results,
    
    @JsonProperty("errors")
    Map<Integer, String> errors,
    
    @JsonProperty("execution_time_ms")
    Long executionTimeMs,
    
    @JsonProperty("timestamp")
    Instant timestamp
) {
    /**
     * 创建批量搜索响应
     */
    public static BatchSearchResponse create(
            String traceId,
            List<SearchResponse> results,
            Map<Integer, String> errors,
            Long executionTimeMs
    ) {
        int totalRequests = results.size() + errors.size();
        int successfulRequests = results.size();
        int failedRequests = errors.size();

        return new BatchSearchResponse(
                traceId,
                totalRequests,
                successfulRequests,
                failedRequests,
                results,
                errors,
                executionTimeMs,
                Instant.now()
        );
    }
}
