package com.zhixiaoyuan.search.domain.adapter;

import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import java.util.List;

/**
 * 搜索引擎适配器抽象接口
 * 所有搜索引擎实现必须遵循此接口
 * 
 * 模块：search-domain
 * 需求：1.1, 5.1, 5.2
 */
public interface SearchEngineAdapter {
    
    /**
     * 获取适配器名称（如 "google", "bing"）
     * 
     * @return 适配器名称
     */
    String getName();
    
    /**
     * 获取适配器版本
     * 
     * @return 版本号（如 "1.0", "2.0"）
     */
    String getVersion();
    
    /**
     * 构建搜索请求 URL
     * 
     * @param query 搜索查询对象
     * @return 完整的搜索 URL
     */
    String buildRequestUrl(SearchQuery query);
    
    /**
     * 执行搜索操作
     * 
     * @param driver BrowserDriver 实例（抽象接口）
     * @param query 搜索查询
     * @return 结构化搜索结果列表
     */
    List<SearchResult> executeSearch(BrowserDriver driver, SearchQuery query);
    
    /**
     * 检测是否出现验证码
     * 
     * @param driver BrowserDriver 实例
     * @return true 如果检测到验证码
     */
    boolean detectCaptcha(BrowserDriver driver);
}
