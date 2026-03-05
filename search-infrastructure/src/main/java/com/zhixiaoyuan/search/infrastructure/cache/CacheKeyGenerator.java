package com.zhixiaoyuan.search.infrastructure.cache;

import com.zhixiaoyuan.search.domain.model.SearchQuery;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 缓存键生成器
 * 
 * 功能：
 * - 为搜索查询生成唯一的缓存键
 * - 使用 MD5 哈希确保键长度可控
 * - 支持多种键生成策略
 * 
 * 模块：search-infrastructure
 * 需求：11.4
 */
public class CacheKeyGenerator {
    
    private static final String SEARCH_RESULT_PREFIX = "search:result";
    private static final String SEARCH_QUERY_PREFIX = "search:query";
    private static final String STATS_KEY_PREFIX = "search:stats";

    /**
     * 为搜索结果生成缓存键
     * 
     * 格式：search:result:{engine}:{keyword_hash}
     * 
     * @param engine 搜索引擎名称
     * @param keyword 关键词
     * @return 缓存键
     */
    public static String forSearchResult(String engine, String keyword) {
        String keywordHash = hashString(keyword);

        return String.join(":",
            SEARCH_RESULT_PREFIX,
            engine,
            keywordHash
        );
    }
    
    /**
     * 为搜索查询生成缓存键
     * <p>
     * 格式：search:query:{engine}:{keyword_hash}
     *
     * @param engine 搜索引擎名称
     * @param keyword 关键词
     * @return 缓存键
     */
    public static String forSearchQuery(String engine, String keyword) {
        String keywordHash = hashString(keyword);

        return String.join(":",
                SEARCH_QUERY_PREFIX,
                engine,
                keywordHash
        );
    }

    /**
     * 生成统计信息缓存键
     *
     * @param engine 引擎
     * @param keyword 关键词
     * @return 缓存键
     */
    public static String buildStatsKey(String engine, String keyword) {
        String keywordHash = hashString(keyword);

        return String.join(":",
                STATS_KEY_PREFIX,
                engine,
                keywordHash
        );
    }
    
    /**
     * 生成通用缓存键
     * 
     * @param prefix 前缀
     * @param parts 键组成部分
     * @return 缓存键
     */
    public static String generate(String prefix, String... parts) {
        return prefix + ":" + String.join(":", parts);
    }
    
    /**
     * 对字符串进行 MD5 哈希
     * 
     * @param input 输入字符串
     * @return MD5 哈希值（十六进制）
     */
    private static String hashString(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hashBytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            // MD5 应该总是可用的
            throw new RuntimeException("MD5 算法不可用", e);
        }
    }
    
    /**
     * 对搜索参数进行哈希
     * 
     * 包含：maxResults, page, language, region, timeRange, deviceType, safeSearch
     * 
     * @param query 搜索查询
     * @return 参数哈希值
     */
    private static String hashSearchParams(SearchQuery query) {
        StringBuilder params = new StringBuilder();
        
        params.append("max:").append(query.maxResults());
        params.append("|page:").append(query.page());
        
        if (query.language() != null) {
            params.append("|lang:").append(query.language());
        }
        
        if (query.region() != null) {
            params.append("|region:").append(query.region());
        }
        
        if (query.timeRange() != null) {
            params.append("|time:").append(query.timeRange().getIdentifier());
        }
        
        if (query.deviceType() != null) {
            params.append("|device:").append(query.deviceType().name());
        }
        
        params.append("|safe:").append(query.safeSearch());
        
        return hashString(params.toString());
    }
}
