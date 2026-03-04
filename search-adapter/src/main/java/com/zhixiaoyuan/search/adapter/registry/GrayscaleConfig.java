package com.zhixiaoyuan.search.adapter.registry;

/**
 * 灰度发布配置
 * 
 * 用于配置适配器版本的灰度切换策略
 * 
 * 模块：search-adapter
 * 需求：5.5
 */
public class GrayscaleConfig {
    
    /**
     * 搜索引擎名称
     */
    private final String engineName;
    
    /**
     * 新版本号
     */
    private final String newVersion;
    
    /**
     * 旧版本号
     */
    private final String oldVersion;
    
    /**
     * 新版本流量百分比（0.0 - 1.0）
     * 
     * 示例：
     * - 0.0：全部流量使用旧版本
     * - 0.1：10% 流量使用新版本，90% 使用旧版本
     * - 0.5：50% 流量使用新版本，50% 使用旧版本
     * - 1.0：全部流量使用新版本
     */
    private final double newVersionTrafficPercentage;
    
    /**
     * 是否启用灰度
     */
    private final boolean enabled;
    
    public GrayscaleConfig(String engineName, String newVersion, String oldVersion, 
                          double newVersionTrafficPercentage, boolean enabled) {
        this.engineName = engineName;
        this.newVersion = newVersion;
        this.oldVersion = oldVersion;
        this.newVersionTrafficPercentage = Math.max(0.0, Math.min(1.0, newVersionTrafficPercentage));
        this.enabled = enabled;
    }
    
    public String getEngineName() {
        return engineName;
    }
    
    public String getNewVersion() {
        return newVersion;
    }
    
    public String getOldVersion() {
        return oldVersion;
    }
    
    public double getNewVersionTrafficPercentage() {
        return newVersionTrafficPercentage;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    @Override
    public String toString() {
        return String.format("GrayscaleConfig{engine=%s, old=%s, new=%s, traffic=%.1f%%, enabled=%s}",
            engineName, oldVersion, newVersion, newVersionTrafficPercentage * 100, enabled);
    }
}
