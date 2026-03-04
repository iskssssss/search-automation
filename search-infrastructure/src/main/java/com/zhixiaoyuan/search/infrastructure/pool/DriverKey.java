package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.enums.DeviceType;

/**
 * Driver 键值对象
 * 
 * 用于对象池中区分不同配置的 WebDriver 实例
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * - 支持按浏览器类型和设备类型分组管理 Driver
 * - 作为对象池的键，确保相同配置的 Driver 可以复用
 * 
 * @param browserType 浏览器类型
 * @param deviceType 设备类型
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
public record DriverKey(
    BrowserType browserType,
    DeviceType deviceType
) {
    
    /**
     * 紧凑构造器 - 参数校验
     */
    public DriverKey {
        if (browserType == null) {
            throw new IllegalArgumentException("浏览器类型不能为空");
        }
        if (deviceType == null) {
            throw new IllegalArgumentException("设备类型不能为空");
        }
    }
    
    /**
     * 创建桌面 Chrome 配置的键
     * 
     * @return DriverKey 实例
     */
    public static DriverKey desktopChrome() {
        return new DriverKey(BrowserType.CHROME, DeviceType.DESKTOP);
    }
    
    /**
     * 创建移动 Chrome 配置的键
     * 
     * @return DriverKey 实例
     */
    public static DriverKey mobileChrome() {
        return new DriverKey(BrowserType.CHROME, DeviceType.MOBILE);
    }
    
    /**
     * 创建平板 Chrome 配置的键
     * 
     * @return DriverKey 实例
     */
    public static DriverKey tabletChrome() {
        return new DriverKey(BrowserType.CHROME, DeviceType.TABLET);
    }
    
    /**
     * 根据设备类型创建 Chrome 配置的键
     * 
     * @param deviceType 设备类型
     * @return DriverKey 实例
     */
    public static DriverKey from(DeviceType deviceType) {
        return new DriverKey(BrowserType.CHROME, deviceType);
    }
    
    @Override
    public String toString() {
        return String.format("%s-%s", browserType.getIdentifier(), deviceType.getIdentifier());
    }
}
