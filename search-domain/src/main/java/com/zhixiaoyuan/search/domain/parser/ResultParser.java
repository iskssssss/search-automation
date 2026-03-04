package com.zhixiaoyuan.search.domain.parser;

import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import java.util.List;

/**
 * 结果解析器接口
 * 
 * 模块：search-domain
 * 需求：2.1, 2.2, 2.4, 2.5
 */
public interface ResultParser {
    
    /**
     * 从页面中解析搜索结果
     * 
     * @param driver BrowserDriver 实例
     * @param engineName 搜索引擎名称
     * @param keyword 搜索关键词
     * @return 解析后的搜索结果列表
     */
    List<SearchResult> parseResults(BrowserDriver driver, String engineName, String keyword);
    
    /**
     * 清洗 HTML 内容
     * 
     * @param html HTML 字符串
     * @return 清洗后的纯文本
     */
    String cleanHtml(String html);
    
    /**
     * 检查元素是否为广告
     * 
     * @param elementHtml 元素 HTML
     * @return true 如果是广告
     */
    boolean isAdvertisement(String elementHtml);
}
