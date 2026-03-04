package com.zhixiaoyuan.search.common.enums;

/**
 * 时间范围枚举
 * 
 * 定义搜索结果的时间范围过滤选项。
 * 
 * 验收标准 6.1: SHALL 支持时间范围（如 `past_24h`, `past_year`）
 * 
 * @author Search Automation Team
 */
public enum TimeRange {
    
    /**
     * 任意时间（不限制）
     */
    ANY("any", "任意时间", null),
    
    /**
     * 过去 1 小时
     */
    PAST_HOUR("past_hour", "过去 1 小时", "qdr:h"),
    
    /**
     * 过去 24 小时
     */
    PAST_24H("past_24h", "过去 24 小时", "qdr:d"),
    
    /**
     * 过去 1 周
     */
    PAST_WEEK("past_week", "过去 1 周", "qdr:w"),
    
    /**
     * 过去 1 个月
     */
    PAST_MONTH("past_month", "过去 1 个月", "qdr:m"),
    
    /**
     * 过去 1 年
     */
    PAST_YEAR("past_year", "过去 1 年", "qdr:y");
    
    /**
     * 时间范围标识符（小写）
     */
    private final String identifier;
    
    /**
     * 时间范围显示名称
     */
    private final String displayName;
    
    /**
     * Google 搜索的 tbs 参数值
     * 用于映射到 Google 搜索引擎的时间范围参数
     */
    private final String googleTbsValue;
    
    /**
     * 构造函数
     * 
     * @param identifier 时间范围标识符
     * @param displayName 时间范围显示名称
     * @param googleTbsValue Google 搜索的 tbs 参数值
     */
    TimeRange(String identifier, String displayName, String googleTbsValue) {
        this.identifier = identifier;
        this.displayName = displayName;
        this.googleTbsValue = googleTbsValue;
    }
    
    /**
     * 获取时间范围标识符
     * 
     * @return 时间范围标识符
     */
    public String getIdentifier() {
        return identifier;
    }
    
    /**
     * 获取时间范围显示名称
     * 
     * @return 时间范围显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
    
    /**
     * 获取 Google 搜索的 tbs 参数值
     * 
     * @return Google tbs 参数值（可能为 null）
     */
    public String getGoogleTbsValue() {
        return googleTbsValue;
    }
    
    /**
     * 判断是否有 Google tbs 参数值
     * 
     * @return true 如果有 tbs 参数值
     */
    public boolean hasGoogleTbsValue() {
        return googleTbsValue != null && !googleTbsValue.isEmpty();
    }
    
    /**
     * 根据标识符查找时间范围
     * 
     * @param identifier 时间范围标识符（不区分大小写）
     * @return 时间范围
     * @throws IllegalArgumentException 如果标识符无效
     */
    public static TimeRange fromIdentifier(String identifier) {
        if (identifier == null || identifier.isEmpty()) {
            return ANY;  // 默认返回任意时间
        }
        
        String normalizedIdentifier = identifier.toLowerCase().trim();
        for (TimeRange range : values()) {
            if (range.identifier.equals(normalizedIdentifier)) {
                return range;
            }
        }
        
        throw new IllegalArgumentException(
            String.format("不支持的时间范围: %s (支持的类型: any, past_hour, past_24h, past_week, past_month, past_year)", 
                identifier)
        );
    }
    
    /**
     * 判断是否为任意时间
     * 
     * @return true 如果是任意时间
     */
    public boolean isAny() {
        return this == ANY;
    }
    
    /**
     * 判断是否有时间限制
     * 
     * @return true 如果有时间限制
     */
    public boolean hasTimeRestriction() {
        return this != ANY;
    }
    
    @Override
    public String toString() {
        return displayName;
    }
}
