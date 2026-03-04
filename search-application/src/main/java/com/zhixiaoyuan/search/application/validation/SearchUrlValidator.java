package com.zhixiaoyuan.search.application.validation;

import com.zhixiaoyuan.search.infrastructure.validator.RobotsTxtValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 搜索 URL 验证服务
 * 
 * 封装 URL 合规性验证逻辑，包括：
 * - Robots.txt 规则验证
 * - URL 格式验证
 * - 访问权限检查
 * 
 * 简化调用方的使用，提供统一的验证接口。
 * 
 * 模块：search-application
 */
@Component
public class SearchUrlValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(SearchUrlValidator.class);
    
    private final RobotsTxtValidator robotsTxtValidator;
    
    // 默认 User-Agent（用于 robots.txt 验证）
    private static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (compatible; SearchBot/1.0)";
    
    public SearchUrlValidator(RobotsTxtValidator robotsTxtValidator) {
        this.robotsTxtValidator = robotsTxtValidator;
    }
    
    /**
     * 验证搜索 URL 是否允许访问
     * 
     * @param url 要验证的 URL
     * @return true 如果允许访问，false 如果被 robots.txt 禁止
     */
    public boolean isAllowed(String url) {
        return isAllowed(url, DEFAULT_USER_AGENT);
    }
    
    /**
     * 验证搜索 URL 是否允许访问（指定 User-Agent）
     * 
     * @param url 要验证的 URL
     * @param userAgent User-Agent 字符串
     * @return true 如果允许访问，false 如果被 robots.txt 禁止
     */
    public boolean isAllowed(String url, String userAgent) {
        if (url == null || url.isEmpty()) {
            logger.warn("URL 为空，验证失败");
            return false;
        }
        
        try {
            boolean allowed = robotsTxtValidator.isAllowed(url, userAgent);
            
            if (!allowed) {
                logger.warn("URL 被 robots.txt 禁止访问: url={}, userAgent={}", url, userAgent);
            } else {
                logger.debug("URL 允许访问: url={}", url);
            }
            
            return allowed;
            
        } catch (Exception e) {
            // 验证失败时默认允许访问（避免因验证服务故障导致搜索中断）
            logger.error("Robots.txt 验证失败，默认允许访问: url={}", url, e);
            return true;
        }
    }
    
    /**
     * 验证搜索引擎 URL 是否允许访问
     * 
     * 针对搜索引擎的特殊处理：
     * - 搜索引擎通常允许访问其搜索页面
     * - 只验证基础 URL，不验证查询参数
     * 
     * @param searchEngineBaseUrl 搜索引擎基础 URL（如 https://www.google.com）
     * @param searchPath 搜索路径（如 /search）
     * @return true 如果允许访问
     */
    public boolean isSearchEngineAllowed(String searchEngineBaseUrl, String searchPath) {
        if (searchEngineBaseUrl == null || searchPath == null) {
            logger.warn("搜索引擎 URL 或路径为空");
            return false;
        }
        
        String fullUrl = searchEngineBaseUrl + searchPath;
        return isAllowed(fullUrl);
    }
    
    /**
     * 批量验证 URL 列表
     * 
     * @param urls URL 列表
     * @return 允许访问的 URL 列表
     */
    public java.util.List<String> filterAllowedUrls(java.util.List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        
        return urls.stream()
                .filter(this::isAllowed)
                .collect(java.util.stream.Collectors.toList());
    }
    
    /**
     * 清除 robots.txt 缓存
     * 
     * 用于强制重新获取 robots.txt 规则
     */
    public void clearCache() {
        robotsTxtValidator.clearCache();
        logger.info("Robots.txt 缓存已清除");
    }
    
    /**
     * 清除指定域名的 robots.txt 缓存
     * 
     * @param baseUrl 基础 URL（如 https://www.google.com）
     */
    public void clearCache(String baseUrl) {
        robotsTxtValidator.clearCache(baseUrl);
        logger.info("Robots.txt 缓存已清除: baseUrl={}", baseUrl);
    }
}
