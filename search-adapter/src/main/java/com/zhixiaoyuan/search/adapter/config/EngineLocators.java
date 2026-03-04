package com.zhixiaoyuan.search.adapter.config;

import java.util.Map;

/**
 * 搜索引擎定位器配置记录
 * 
 * 用于存储从 YAML 配置文件加载的 CSS/XPath 选择器
 * 
 * @param version 配置版本号
 * @param engine 搜索引擎名称
 * @param selectors 选择器映射表（字段名 -> CSS/XPath 选择器）
 * 
 * 模块：search-adapter
 * 需求：5.3
 */
public record EngineLocators(
    String version,
    String engine,
    Map<String, String> selectors
) {
    /**
     * 获取指定字段的选择器
     * 
     * @param fieldName 字段名（如 "result_container", "title", "url"）
     * @return CSS/XPath 选择器，如果不存在返回 null
     */
    public String getSelector(String fieldName) {
        return selectors.get(fieldName);
    }
    
    /**
     * 检查是否包含指定字段的选择器
     * 
     * @param fieldName 字段名
     * @return true 如果存在该选择器
     */
    public boolean hasSelector(String fieldName) {
        return selectors.containsKey(fieldName);
    }
    
    /**
     * 获取配置的唯一标识
     * 
     * @return 格式为 "engine-version" 的标识符
     */
    public String getConfigId() {
        return engine + "-" + version;
    }
}
