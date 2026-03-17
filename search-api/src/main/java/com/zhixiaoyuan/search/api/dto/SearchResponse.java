package com.zhixiaoyuan.search.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import java.time.Instant;
import java.util.List;

/**
 * 搜索响应 DTO
 * 
 * 用于返回搜索结果给客户端
 * 
 * 模块：search-api
 * 需求：1.1, 6.2
 */
public record SearchResponse(
    @JsonProperty("trace_id")
    String traceId,
    
    @JsonProperty("keyword")
    String keyword,
    
    @JsonProperty("engine")
    String engine,
    
    @JsonProperty("total_results")
    Integer totalResults,
    
    @JsonProperty("page")
    Integer page,
    
    @JsonProperty("results")
    List<SearchResult> results,
    
    @JsonProperty("execution_time_ms")
    Long executionTimeMs,
    
    @JsonProperty("timestamp")
    Instant timestamp,
    
    @JsonProperty("cached")
    Boolean cached
) {
    /**
     * 创建成功响应
     */
    public static SearchResponse success(
            String traceId,
            String keyword,
            String engine,
            List<SearchResult> results,
            Integer page,
            Long executionTimeMs,
            Boolean cached
    ) {
        return new SearchResponse(
                traceId,
                keyword,
                engine,
                results.size(),
                page,
                results,
                executionTimeMs,
                Instant.now(),
                cached
        );
    }
}
