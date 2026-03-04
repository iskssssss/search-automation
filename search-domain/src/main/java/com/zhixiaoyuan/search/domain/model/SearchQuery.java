package com.zhixiaoyuan.search.domain.model;

import jakarta.validation.constraints.*;
import java.time.Duration;

/**
 * 搜索查询参数对象（使用 Java Record）
 * 
 * 模块：search-domain
 * 需求：1.1, 1.4, 6.2
 */
public record SearchQuery(
    @NotBlank(message = "关键词不能为空")
    @Size(max = 500, message = "关键词长度不能超过 500 字符")
    @Pattern(regexp = "^[^<>\"'%;()&+]*$", message = "关键词包含非法字符")
    String keyword,
    
    @Min(1) @Max(100)
    Integer maxResults,
    
    @Min(1) @Max(10)
    Integer page,
    
    @NotNull
    Duration timeout,
    
    String language,
    String region,
    com.zhixiaoyuan.search.common.enums.TimeRange timeRange,
    com.zhixiaoyuan.search.common.enums.DeviceType deviceType,
    Boolean safeSearch
) {
    /**
     * 默认构造器 - 设置默认值
     */
    public SearchQuery {
        if (maxResults == null) maxResults = 10;
        if (page == null) page = 1;
        if (timeout == null) timeout = Duration.ofSeconds(30);
        if (deviceType == null) deviceType = com.zhixiaoyuan.search.common.enums.DeviceType.DESKTOP;
        if (safeSearch == null) safeSearch = false;
    }
    
    /**
     * 简化构造器 - 仅需关键词
     */
    public SearchQuery(String keyword) {
        this(keyword, null, null, null, null, null, null, null, null);
    }
}
