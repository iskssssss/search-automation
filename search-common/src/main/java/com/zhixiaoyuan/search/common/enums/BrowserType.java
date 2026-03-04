package com.zhixiaoyuan.search.common.enums;

/**
 * 浏览器类型枚举
 * 
 * 定义系统支持的浏览器类型。
 * 
 * 验收标准 3.3: SHALL 支持主流浏览器：Chrome, Firefox, Edge
 * 
 * @author Search Automation Team
 */
public enum BrowserType {
    
    /**
     * Google Chrome 浏览器
     */
    CHROME("chrome", "Google Chrome"),
    
    /**
     * Mozilla Firefox 浏览器
     */
    FIREFOX("firefox", "Mozilla Firefox"),
    
    /**
     * Microsoft Edge 浏览器
     */
    EDGE("edge", "Microsoft Edge");
    
    /**
     * 浏览器标识符（小写）
     */
    private final String identifier;
    
    /**
     * 浏览器显示名称
     */
    private final String displayName;
    
    /**
     * 构造函数
     * 
     * @param identifier 浏览器标识符
     * @param displayName 浏览器显示名称
     */
    BrowserType(String identifier, String displayName) {
        this.identifier = identifier;
        this.displayName = displayName;
    }
    
    /**
     * 获取浏览器标识符
     * 
     * @return 浏览器标识符
     */
    public String getIdentifier() {
        return identifier;
    }
    
    /**
     * 获取浏览器显示名称
     * 
     * @return 浏览器显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
    
    /**
     * 根据标识符查找浏览器类型
     * 
     * @param identifier 浏览器标识符（不区分大小写）
     * @return 浏览器类型
     * @throws IllegalArgumentException 如果标识符无效
     */
    public static BrowserType fromIdentifier(String identifier) {
        if (identifier == null || identifier.isEmpty()) {
            throw new IllegalArgumentException("浏览器标识符不能为空");
        }
        
        String normalizedIdentifier = identifier.toLowerCase().trim();
        for (BrowserType type : values()) {
            if (type.identifier.equals(normalizedIdentifier)) {
                return type;
            }
        }
        
        throw new IllegalArgumentException(
            String.format("不支持的浏览器类型: %s (支持的类型: chrome, firefox, edge)", identifier)
        );
    }
    
    /**
     * 判断是否为 Chrome 浏览器
     * 
     * @return true 如果是 Chrome
     */
    public boolean isChrome() {
        return this == CHROME;
    }
    
    /**
     * 判断是否为 Firefox 浏览器
     * 
     * @return true 如果是 Firefox
     */
    public boolean isFirefox() {
        return this == FIREFOX;
    }
    
    /**
     * 判断是否为 Edge 浏览器
     * 
     * @return true 如果是 Edge
     */
    public boolean isEdge() {
        return this == EDGE;
    }
    
    @Override
    public String toString() {
        return displayName;
    }
}
