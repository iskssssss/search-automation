package com.zhixiaoyuan.search.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.common.enums.TimeRange;
import jakarta.validation.constraints.*;

/**
 * 搜索请求 DTO
 * 
 * 用于接收客户端的搜索请求参数
 * 
 * 模块：search-api
 * 需求：1.1, 6.2
 */
public record SearchRequest(
    @NotBlank(message = "关键词不能为空")
    @Size(max = 500, message = "关键词长度不能超过 500 字符")
    @Pattern(regexp = "^[^<>\"'%;()&+]*$", message = "关键词包含非法字符")
    @JsonProperty("keyword")
    String keyword,
    
    @NotBlank(message = "搜索引擎名称不能为空")
    @JsonProperty("engine")
    String engine,
    
    @Min(value = 1, message = "最大结果数至少为 1")
    @Max(value = 100, message = "最大结果数不能超过 100")
    @JsonProperty("max_results")
    Integer maxResults,
    
    @Min(value = 1, message = "页码至少为 1")
    @Max(value = 10, message = "页码不能超过 10")
    @JsonProperty("page")
    Integer page,
    
    @Min(value = 5, message = "超时时间至少为 5 秒")
    @Max(value = 120, message = "超时时间不能超过 120 秒")
    @JsonProperty("timeout_seconds")
    Integer timeoutSeconds,
    
    @JsonProperty("language")
    String language,
    
    @JsonProperty("region")
    String region,
    
    @JsonProperty("time_range")
    TimeRange timeRange,
    
    @JsonProperty("device_type")
    DeviceType deviceType,
    
    @JsonProperty("safe_search")
    Boolean safeSearch
) {
    /**
     * 默认构造器 - 设置默认值
     */
    public SearchRequest {
        if (maxResults == null) maxResults = 10;
        if (page == null) page = 1;
        if (timeoutSeconds == null) timeoutSeconds = 30;
        if (deviceType == null) deviceType = DeviceType.DESKTOP;
        if (safeSearch == null) safeSearch = false;
    }
    
    /**
     * 简化构造器 - 仅需关键词和引擎
     */
    public SearchRequest(String keyword, String engine) {
        this(keyword, engine, null, null, null, null, null, null, null, null);
    }
}
