package com.zhixiaoyuan.search.adapter.registry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 灰度发布管理器
 * 
 * 职责：
 * 1. 管理灰度发布配置
 * 2. 根据流量百分比选择适配器版本
 * 3. 支持动态调整灰度比例
 * 
 * 使用场景：
 * - 新版本适配器灰度发布
 * - A/B 测试
 * - 金丝雀发布
 * 
 * 模块：search-adapter
 * 需求：5.5
 */
@Component
public class GrayscaleManager {
    
    private static final Logger logger = LoggerFactory.getLogger(GrayscaleManager.class);
    
    /**
     * 灰度配置存储：引擎名称 -> 灰度配置
     */
    private final Map<String, GrayscaleConfig> grayscaleConfigs = new ConcurrentHashMap<>();
    
    /**
     * 设置灰度配置
     * 
     * @param config 灰度配置
     */
    public void setGrayscaleConfig(GrayscaleConfig config) {
        grayscaleConfigs.put(config.getEngineName(), config);
        logger.info("设置灰度配置: {}", config);
    }
    
    /**
     * 移除灰度配置
     * 
     * @param engineName 搜索引擎名称
     */
    public void removeGrayscaleConfig(String engineName) {
        GrayscaleConfig removed = grayscaleConfigs.remove(engineName);
        if (removed != null) {
            logger.info("移除灰度配置: engineName={}", engineName);
        }
    }
    
    /**
     * 选择版本（基于灰度策略）
     * 
     * 选择逻辑：
     * 1. 检查是否存在灰度配置
     * 2. 如果不存在或未启用，返回 null（使用默认活跃版本）
     * 3. 生成随机数（0.0 - 1.0）
     * 4. 如果随机数 < 新版本流量百分比，返回新版本
     * 5. 否则返回旧版本
     * 
     * 示例：
     * - 配置新版本流量 10%
     * - 生成随机数 0.05 < 0.1，返回新版本
     * - 生成随机数 0.15 >= 0.1，返回旧版本
     * 
     * @param engineName 搜索引擎名称
     * @return 选中的版本号，如果无灰度配置则返回 null
     */
    public String selectVersion(String engineName) {
        GrayscaleConfig config = grayscaleConfigs.get(engineName);
        
        // 无灰度配置或未启用，返回 null（使用默认活跃版本）
        if (config == null || !config.isEnabled()) {
            return null;
        }
        
        // 生成随机数（0.0 - 1.0）
        double random = ThreadLocalRandom.current().nextDouble();
        
        // 根据流量百分比选择版本
        String selectedVersion;
        if (random < config.getNewVersionTrafficPercentage()) {
            selectedVersion = config.getNewVersion();
        } else {
            selectedVersion = config.getOldVersion();
        }
        
        logger.debug("灰度选择版本: engineName={}, random={}, selected={}", 
            engineName, random, selectedVersion);
        
        return selectedVersion;
    }
    
    /**
     * 获取灰度配置
     * 
     * @param engineName 搜索引擎名称
     * @return 灰度配置，如果不存在则返回 null
     */
    public GrayscaleConfig getGrayscaleConfig(String engineName) {
        return grayscaleConfigs.get(engineName);
    }
    
    /**
     * 检查是否存在灰度配置
     * 
     * @param engineName 搜索引擎名称
     * @return true 如果存在灰度配置
     */
    public boolean hasGrayscaleConfig(String engineName) {
        return grayscaleConfigs.containsKey(engineName);
    }
    
    /**
     * 启用灰度
     * 
     * @param engineName 搜索引擎名称
     */
    public void enableGrayscale(String engineName) {
        GrayscaleConfig config = grayscaleConfigs.get(engineName);
        if (config != null) {
            GrayscaleConfig newConfig = new GrayscaleConfig(
                config.getEngineName(),
                config.getNewVersion(),
                config.getOldVersion(),
                config.getNewVersionTrafficPercentage(),
                true
            );
            grayscaleConfigs.put(engineName, newConfig);
            logger.info("启用灰度: engineName={}", engineName);
        }
    }
    
    /**
     * 禁用灰度
     * 
     * @param engineName 搜索引擎名称
     */
    public void disableGrayscale(String engineName) {
        GrayscaleConfig config = grayscaleConfigs.get(engineName);
        if (config != null) {
            GrayscaleConfig newConfig = new GrayscaleConfig(
                config.getEngineName(),
                config.getNewVersion(),
                config.getOldVersion(),
                config.getNewVersionTrafficPercentage(),
                false
            );
            grayscaleConfigs.put(engineName, newConfig);
            logger.info("禁用灰度: engineName={}", engineName);
        }
    }
    
    /**
     * 调整灰度流量百分比
     * 
     * @param engineName 搜索引擎名称
     * @param newPercentage 新的流量百分比（0.0 - 1.0）
     */
    public void adjustTrafficPercentage(String engineName, double newPercentage) {
        GrayscaleConfig config = grayscaleConfigs.get(engineName);
        if (config != null) {
            GrayscaleConfig newConfig = new GrayscaleConfig(
                config.getEngineName(),
                config.getNewVersion(),
                config.getOldVersion(),
                newPercentage,
                config.isEnabled()
            );
            grayscaleConfigs.put(engineName, newConfig);
            logger.info("调整灰度流量: engineName={}, oldPercentage={}, newPercentage={}", 
                engineName, config.getNewVersionTrafficPercentage(), newPercentage);
        }
    }
}
