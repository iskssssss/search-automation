package com.zhixiaoyuan.search.common.enums;

/**
 * 驱动类型枚举
 * 
 * 定义系统支持的浏览器自动化驱动类型。
 * 支持平滑迁移到不同的自动化框架。
 * 
 * 未来演进方向：架构设计保留扩展性，支持无缝将 Selenium 替换或并行支持 Playwright/Puppeteer
 * 
 * @author Search Automation Team
 */
public enum DriverType {
    
    /**
     * Selenium WebDriver
     * 当前主要使用的驱动类型
     */
    SELENIUM("selenium", "Selenium WebDriver", true),
    
    /**
     * Playwright
     * 未来扩展支持，基于 CDP 协议的更高性能驱动
     */
    PLAYWRIGHT("playwright", "Playwright", false);
    
    /**
     * 驱动标识符（小写）
     */
    private final String identifier;
    
    /**
     * 驱动显示名称
     */
    private final String displayName;
    
    /**
     * 是否当前支持
     */
    private final boolean supported;
    
    /**
     * 构造函数
     * 
     * @param identifier 驱动标识符
     * @param displayName 驱动显示名称
     * @param supported 是否当前支持
     */
    DriverType(String identifier, String displayName, boolean supported) {
        this.identifier = identifier;
        this.displayName = displayName;
        this.supported = supported;
    }
    
    /**
     * 获取驱动标识符
     * 
     * @return 驱动标识符
     */
    public String getIdentifier() {
        return identifier;
    }
    
    /**
     * 获取驱动显示名称
     * 
     * @return 驱动显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
    
    /**
     * 判断是否当前支持
     * 
     * @return true 如果当前支持
     */
    public boolean isSupported() {
        return supported;
    }
    
    /**
     * 根据标识符查找驱动类型
     * 
     * @param identifier 驱动标识符（不区分大小写）
     * @return 驱动类型
     * @throws IllegalArgumentException 如果标识符无效
     */
    public static DriverType fromIdentifier(String identifier) {
        if (identifier == null || identifier.isEmpty()) {
            throw new IllegalArgumentException("驱动标识符不能为空");
        }
        
        String normalizedIdentifier = identifier.toLowerCase().trim();
        for (DriverType type : values()) {
            if (type.identifier.equals(normalizedIdentifier)) {
                return type;
            }
        }
        
        throw new IllegalArgumentException(
            String.format("不支持的驱动类型: %s (支持的类型: selenium, playwright)", identifier)
        );
    }
    
    /**
     * 判断是否为 Selenium 驱动
     * 
     * @return true 如果是 Selenium
     */
    public boolean isSelenium() {
        return this == SELENIUM;
    }
    
    /**
     * 判断是否为 Playwright 驱动
     * 
     * @return true 如果是 Playwright
     */
    public boolean isPlaywright() {
        return this == PLAYWRIGHT;
    }
    
    /**
     * 验证驱动类型是否支持
     * 
     * @throws UnsupportedOperationException 如果驱动类型不支持
     */
    public void validateSupported() {
        if (!supported) {
            throw new UnsupportedOperationException(
                String.format("驱动类型 %s 当前不支持，请使用 %s", displayName, SELENIUM.displayName)
            );
        }
    }
    
    @Override
    public String toString() {
        return displayName + (supported ? "" : " (未支持)");
    }
}
