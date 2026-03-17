package com.zhixiaoyuan.search.domain.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/**
 * 结构化搜索结果（使用 Java Record）
 * 
 * 模块：search-domain
 * 需求：1.1, 2.1
 */
public record SearchResult(
    @JsonProperty("id")
    String id,
    
    @JsonProperty("title")
    String title,
    
    @JsonProperty("url")
    String url,
    
    @JsonProperty("description")
    String description,
    
    @JsonProperty("display_url")
    String displayUrl,
    
    @JsonProperty("position")
    Integer position,
    
    @JsonProperty("engine")
    String engine,
    
    @JsonProperty("is_ad")
    Boolean isAd,
    
    @JsonProperty("rich_snippet")
    Map<String, Object> richSnippet,
    
    @JsonProperty("timestamp")
    Instant timestamp
) {
    /**
     * 生成唯一 ID（基于 URL 和关键词的哈希）
     *
     * @param url     搜索结果 URL
     * @param keyword 搜索关键词
     * @return 唯一标识符
     */
    public static String generateId(String url, String keyword) {
        return UUID.nameUUIDFromBytes(
                (url + keyword).getBytes(StandardCharsets.UTF_8)
        ).toString();
    }
}
