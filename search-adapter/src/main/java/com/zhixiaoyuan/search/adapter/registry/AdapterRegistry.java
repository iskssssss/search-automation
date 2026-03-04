package com.zhixiaoyuan.search.adapter.registry;

import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 搜索引擎适配器注册中心
 * 
 * 职责：
 * 1. 管理所有搜索引擎适配器的注册和查找
 * 2. 支持多版本适配器共存
 * 3. 支持活跃版本切换（灰度发布）
 * 4. 提供线程安全的适配器访问
 * 
 * 模块：search-adapter
 * 需求：5.4, 5.5
 */
@Component
public class AdapterRegistry {
    
    private static final Logger logger = LoggerFactory.getLogger(AdapterRegistry.class);
    
    /**
     * 适配器存储结构：引擎名称 -> (版本号 -> 适配器实例)
     * 
     * 示例：
     * {
     *   "google": {
     *     "1.0": GoogleAdapterV1实例,
     *     "2.0": GoogleAdapterV2实例
     *   },
     *   "bing": {
     *     "1.0": BingAdapter实例
     *   }
     * }
     */
    private final Map<String, Map<String, SearchEngineAdapter>> adapters = new ConcurrentHashMap<>();
    
    /**
     * 活跃版本映射：引擎名称 -> 当前活跃版本号
     * 
     * 示例：
     * {
     *   "google": "2.0",
     *   "bing": "1.0"
     * }
     */
    private final Map<String, String> activeVersions = new ConcurrentHashMap<>();
    
    /**
     * 灰度发布管理器
     */
    private final GrayscaleManager grayscaleManager;
    
    /**
     * 构造函数
     * 
     * @param grayscaleManager 灰度发布管理器
     */
    public AdapterRegistry(GrayscaleManager grayscaleManager) {
        this.grayscaleManager = grayscaleManager;
    }
    
    /**
     * 注册适配器
     * 
     * 注册逻辑：
     * 1. 提取适配器的名称和版本
     * 2. 将适配器存储到二级 Map 中
     * 3. 如果是该引擎的第一个版本，自动设置为活跃版本
     * 
     * @param adapter 适配器实例
     */
    public void register(SearchEngineAdapter adapter) {
        String name = adapter.getName();
        String version = adapter.getVersion();
        
        // 存储适配器到二级 Map
        adapters.computeIfAbsent(name, k -> new ConcurrentHashMap<>())
                .put(version, adapter);
        
        // 如果是第一个版本，设置为活跃版本
        activeVersions.putIfAbsent(name, version);
        
        logger.info("注册搜索引擎适配器: name={}, version={}, isActive={}", 
            name, version, activeVersions.get(name).equals(version));
    }
    
    /**
     * 获取适配器（使用活跃版本或灰度版本）
     * 
     * 查找逻辑：
     * 1. 检查是否存在灰度配置
     * 2. 如果存在灰度配置，使用灰度管理器选择版本
     * 3. 如果无灰度配置，从 activeVersions 获取该引擎的活跃版本号
     * 4. 调用 getAdapter(engineName, version) 获取具体实例
     * 
     * @param engineName 搜索引擎名称（如 "google", "bing"）
     * @return 适配器实例
     * @throws AdapterNotFoundException 如果未找到适配器
     */
    public SearchEngineAdapter getAdapter(String engineName) {
        // 尝试使用灰度策略选择版本
        String version = grayscaleManager.selectVersion(engineName);
        
        // 如果无灰度配置，使用默认活跃版本
        if (version == null) {
            version = activeVersions.get(engineName);
            if (version == null) {
                logger.error("未找到搜索引擎适配器: engineName={}", engineName);
                throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
            }
        }
        
        return getAdapter(engineName, version);
    }
    
    /**
     * 获取指定版本的适配器
     * 
     * 查找逻辑：
     * 1. 从 adapters 获取该引擎的所有版本
     * 2. 从版本 Map 中获取指定版本的适配器实例
     * 
     * @param engineName 搜索引擎名称
     * @param version 版本号
     * @return 适配器实例
     * @throws AdapterNotFoundException 如果未找到适配器或版本
     */
    public SearchEngineAdapter getAdapter(String engineName, String version) {
        Map<String, SearchEngineAdapter> versions = adapters.get(engineName);
        if (versions == null) {
            logger.error("未找到搜索引擎适配器: engineName={}", engineName);
            throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
        }
        
        SearchEngineAdapter adapter = versions.get(version);
        if (adapter == null) {
            logger.error("未找到适配器版本: engineName={}, version={}", engineName, version);
            throw new AdapterNotFoundException(
                String.format("未找到适配器版本: %s@%s", engineName, version)
            );
        }
        
        logger.debug("获取适配器: engineName={}, version={}", engineName, version);
        return adapter;
    }
    
    /**
     * 切换活跃版本（灰度切换）
     * 
     * 切换逻辑：
     * 1. 验证目标版本是否存在
     * 2. 更新 activeVersions 映射
     * 3. 记录切换日志
     * 
     * 使用场景：
     * - 灰度发布新版本适配器
     * - 回滚到旧版本
     * - A/B 测试
     * 
     * @param engineName 搜索引擎名称
     * @param version 目标版本号
     * @throws AdapterNotFoundException 如果版本不存在
     */
    public void switchVersion(String engineName, String version) {
        if (!adapters.containsKey(engineName) || 
            !adapters.get(engineName).containsKey(version)) {
            logger.error("版本不存在: engineName={}, version={}", engineName, version);
            throw new AdapterNotFoundException(
                String.format("版本不存在: %s@%s", engineName, version)
            );
        }
        
        String oldVersion = activeVersions.get(engineName);
        activeVersions.put(engineName, version);
        
        logger.info("切换适配器版本: engineName={}, oldVersion={}, newVersion={}", 
            engineName, oldVersion, version);
    }
    
    /**
     * 获取所有支持的搜索引擎
     * 
     * @return 搜索引擎名称集合
     */
    public Set<String> getSupportedEngines() {
        return adapters.keySet();
    }
    
    /**
     * 获取指定引擎的所有可用版本
     * 
     * @param engineName 搜索引擎名称
     * @return 版本号集合
     * @throws AdapterNotFoundException 如果引擎不存在
     */
    public Set<String> getAvailableVersions(String engineName) {
        Map<String, SearchEngineAdapter> versions = adapters.get(engineName);
        if (versions == null) {
            logger.error("未找到搜索引擎适配器: engineName={}", engineName);
            throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
        }
        return versions.keySet();
    }
    
    /**
     * 获取指定引擎的活跃版本号
     * 
     * @param engineName 搜索引擎名称
     * @return 活跃版本号
     * @throws AdapterNotFoundException 如果引擎不存在
     */
    public String getActiveVersion(String engineName) {
        String version = activeVersions.get(engineName);
        if (version == null) {
            logger.error("未找到搜索引擎适配器: engineName={}", engineName);
            throw new AdapterNotFoundException("未找到搜索引擎适配器: " + engineName);
        }
        return version;
    }
    
    /**
     * 检查指定引擎是否已注册
     * 
     * @param engineName 搜索引擎名称
     * @return true 如果已注册
     */
    public boolean isEngineRegistered(String engineName) {
        return adapters.containsKey(engineName);
    }
    
    /**
     * 检查指定版本是否存在
     * 
     * @param engineName 搜索引擎名称
     * @param version 版本号
     * @return true 如果版本存在
     */
    public boolean isVersionAvailable(String engineName, String version) {
        Map<String, SearchEngineAdapter> versions = adapters.get(engineName);
        return versions != null && versions.containsKey(version);
    }
    
    /**
     * 获取注册的适配器总数
     * 
     * @return 适配器总数（所有引擎的所有版本）
     */
    public int getTotalAdapterCount() {
        return adapters.values().stream()
            .mapToInt(Map::size)
            .sum();
    }
}
