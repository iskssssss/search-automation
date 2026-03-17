package com.zhixiaoyuan.search.adapter.registry;

/**
 * 灰度发布配置
 * <p>
 * 用于配置适配器版本的灰度切换策略
 * <p>
 * 模块：search-adapter
 * 需求：5.5
 *
 * @param engineName                  搜索引擎名称
 * @param newVersion                  新版本号
 * @param oldVersion                  旧版本号
 * @param newVersionTrafficPercentage 新版本流量百分比（0.0 - 1.0）
 *                                    <p>
 *                                    示例：
 *                                    - 0.0：全部流量使用旧版本
 *                                    - 0.1：10% 流量使用新版本，90% 使用旧版本
 *                                    - 0.5：50% 流量使用新版本，50% 使用旧版本
 *                                    - 1.0：全部流量使用新版本
 * @param enabled                     是否启用灰度
 */
public record GrayscaleConfig(String engineName, String newVersion, String oldVersion,
                              double newVersionTrafficPercentage, boolean enabled) {

    public GrayscaleConfig(String engineName, String newVersion, String oldVersion,
                           double newVersionTrafficPercentage, boolean enabled) {
        this.engineName = engineName;
        this.newVersion = newVersion;
        this.oldVersion = oldVersion;
        this.newVersionTrafficPercentage = Math.max(0.0, Math.min(1.0, newVersionTrafficPercentage));
        this.enabled = enabled;
    }

    @Override
    public String toString() {
        return String.format("GrayscaleConfig{engine=%s, old=%s, new=%s, traffic=%.1f%%, enabled=%s}",
                engineName, oldVersion, newVersion, newVersionTrafficPercentage * 100, enabled);
    }
}
