package com.zhixiaoyuan.search.common.enums;

/**
 * 设备类型枚举
 * 
 * 定义系统支持的设备模拟类型，用于设备模拟（Device Emulation）。
 * 
 * 验收标准 1.6: 系统 SHALL 支持设备模拟（Device Emulation），
 *              包括切换 User-Agent、屏幕分辨率以及特定的 Mobile/Desktop 视口配置
 * 
 * @author Search Automation Team
 */
public enum DeviceType {
    
    /**
     * 桌面设备
     */
    DESKTOP(
        "desktop",
        "桌面设备",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
        1920,
        1080
    ),
    
    /**
     * 移动设备（手机）
     */
    MOBILE(
        "mobile",
        "移动设备",
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
        375,
        812
    ),
    
    /**
     * 平板设备
     */
    TABLET(
        "tablet",
        "平板设备",
        "Mozilla/5.0 (iPad; CPU OS 16_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.0 Mobile/15E148 Safari/604.1",
        768,
        1024
    );
    
    /**
     * 设备标识符（小写）
     */
    private final String identifier;
    
    /**
     * 设备显示名称
     */
    private final String displayName;
    
    /**
     * 默认 User-Agent
     */
    private final String defaultUserAgent;
    
    /**
     * 默认屏幕宽度（像素）
     */
    private final int defaultWidth;
    
    /**
     * 默认屏幕高度（像素）
     */
    private final int defaultHeight;
    
    /**
     * 构造函数
     * 
     * @param identifier 设备标识符
     * @param displayName 设备显示名称
     * @param defaultUserAgent 默认 User-Agent
     * @param defaultWidth 默认屏幕宽度
     * @param defaultHeight 默认屏幕高度
     */
    DeviceType(String identifier, String displayName, String defaultUserAgent, 
               int defaultWidth, int defaultHeight) {
        this.identifier = identifier;
        this.displayName = displayName;
        this.defaultUserAgent = defaultUserAgent;
        this.defaultWidth = defaultWidth;
        this.defaultHeight = defaultHeight;
    }
    
    /**
     * 获取设备标识符
     * 
     * @return 设备标识符
     */
    public String getIdentifier() {
        return identifier;
    }
    
    /**
     * 获取设备显示名称
     * 
     * @return 设备显示名称
     */
    public String getDisplayName() {
        return displayName;
    }
    
    /**
     * 获取默认 User-Agent
     * 
     * @return 默认 User-Agent
     */
    public String getDefaultUserAgent() {
        return defaultUserAgent;
    }
    
    /**
     * 获取默认屏幕宽度
     * 
     * @return 默认屏幕宽度（像素）
     */
    public int getDefaultWidth() {
        return defaultWidth;
    }
    
    /**
     * 获取默认屏幕高度
     * 
     * @return 默认屏幕高度（像素）
     */
    public int getDefaultHeight() {
        return defaultHeight;
    }
    
    /**
     * 根据标识符查找设备类型
     * 
     * @param identifier 设备标识符（不区分大小写）
     * @return 设备类型
     * @throws IllegalArgumentException 如果标识符无效
     */
    public static DeviceType fromIdentifier(String identifier) {
        if (identifier == null || identifier.isEmpty()) {
            throw new IllegalArgumentException("设备标识符不能为空");
        }
        
        String normalizedIdentifier = identifier.toLowerCase().trim();
        for (DeviceType type : values()) {
            if (type.identifier.equals(normalizedIdentifier)) {
                return type;
            }
        }
        
        throw new IllegalArgumentException(
            String.format("不支持的设备类型: %s (支持的类型: desktop, mobile, tablet)", identifier)
        );
    }
    
    /**
     * 判断是否为桌面设备
     * 
     * @return true 如果是桌面设备
     */
    public boolean isDesktop() {
        return this == DESKTOP;
    }
    
    /**
     * 判断是否为移动设备
     * 
     * @return true 如果是移动设备
     */
    public boolean isMobile() {
        return this == MOBILE;
    }
    
    /**
     * 判断是否为平板设备
     * 
     * @return true 如果是平板设备
     */
    public boolean isTablet() {
        return this == TABLET;
    }
    
    @Override
    public String toString() {
        return displayName;
    }
}
