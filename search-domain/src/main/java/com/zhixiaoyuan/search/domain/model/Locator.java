package com.zhixiaoyuan.search.domain.model;

/**
 * 定位器抽象类（CSS/XPath 定位器）
 * 
 * 模块：search-domain
 * 需求：1.1, 2.1
 */
public class Locator {
    
    private final LocatorType type;
    private final String value;
    
    private Locator(LocatorType type, String value) {
        this.type = type;
        this.value = value;
    }
    
    /**
     * 创建 CSS 选择器定位器
     */
    public static Locator css(String selector) {
        return new Locator(LocatorType.CSS, selector);
    }
    
    /**
     * 创建 XPath 定位器
     */
    public static Locator xpath(String expression) {
        return new Locator(LocatorType.XPATH, expression);
    }
    
    /**
     * 创建 ID 定位器
     */
    public static Locator id(String id) {
        return new Locator(LocatorType.ID, id);
    }
    
    /**
     * 创建 Class Name 定位器
     */
    public static Locator className(String className) {
        return new Locator(LocatorType.CLASS_NAME, className);
    }
    
    public LocatorType getType() {
        return type;
    }
    
    public String getValue() {
        return value;
    }
    
    @Override
    public String toString() {
        return type + ": " + value;
    }
    
    /**
     * 定位器类型枚举
     */
    public enum LocatorType {
        CSS,
        XPATH,
        ID,
        CLASS_NAME
    }
}
