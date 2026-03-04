package com.zhixiaoyuan.search.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 批量搜索请求 DTO
 * 
 * 用于接收客户端的批量搜索请求
 * 支持一次性提交多个搜索任务
 * 
 * 模块：search-api
 * 需求：1.1, 6.2, 10.1
 */
public record BatchSearchRequest(
    @NotEmpty(message = "搜索请求列表不能为空")
    @Size(min = 1, max = 50, message = "批量搜索请求数量必须在 1 到 50 之间")
    @Valid
    @JsonProperty("requests")
    List<SearchRequest> requests,
    
    @JsonProperty("parallel")
    Boolean parallel,
    
    @JsonProperty("fail_fast")
    Boolean failFast
) {
    /**
     * 默认构造器 - 设置默认值
     */
    public BatchSearchRequest {
        if (parallel == null) parallel = true;
        if (failFast == null) failFast = false;
    }
    
    /**
     * 简化构造器 - 仅需请求列表
     */
    public BatchSearchRequest(List<SearchRequest> requests) {
        this(requests, null, null);
    }
}
