package com.zhixiaoyuan.search.adapter.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Locators 配置加载器
 * 
 * 功能：
 * 1. 从 YAML 文件加载搜索引擎定位器配置
 * 2. 支持配置热加载（定时检查文件变更）
 * 3. 缓存已加载的配置以提高性能
 * 
 * 配置文件格式：
 * <pre>
 * version: "1.0"
 * engine: "google"
 * selectors:
 *   result_container: "div.g"
 *   title: "h3"
 *   url: "a[href]"
 *   description: "div.VwiC3b"
 * </pre>
 * 
 * 模块：search-adapter
 * 需求：5.3
 */
@Component
public class LocatorConfigLoader implements ApplicationRunner, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(LocatorConfigLoader.class);

    @Value("${search.automation.locators.config.path:classpath:locators}")
    private String configPath;

    @Value("${search.automation.locators.reload.enabled:true}")
    private boolean reloadEnabled;

    // 配置缓存：key = "engine-version", value = EngineLocators
    private final Map<String, EngineLocators> locatorsCache = new ConcurrentHashMap<>();

    // 文件最后修改时间缓存：用于检测文件变更
    private final Map<String, Long> fileModificationTimes = new ConcurrentHashMap<>();

    private final Yaml yaml = new Yaml();

    /**
     * 定时热加载配置（每 60 秒检查一次）
     * <p>
     * 只有当 reloadEnabled=true 时才执行
     */
    @Scheduled(fixedDelay = 60000)
    public void reloadConfigs() {
        if (!reloadEnabled) {
            return;
        }

        logger.debug("开始检查 Locators 配置文件变更");
        loadAllConfigs();
    }

    /**
     * 加载所有 YAML 配置文件
     */
    private void loadAllConfigs() {
        try {
            Path configDir = resolveConfigPath();

            if (!Files.exists(configDir)) {
                logger.warn("配置目录不存在: {}", configDir);
                return;
            }

            Files.list(configDir)
                    .filter(path -> path.toString().endsWith(".yaml") || path.toString().endsWith(".yml"))
                    .forEach(this::loadConfigFile);

        } catch (IOException e) {
            logger.error("加载配置文件失败", e);
        }
    }

    /**
     * 加载单个 YAML 配置文件
     *
     * @param filePath 配置文件路径
     */
    private void loadConfigFile(Path filePath) {
        try {
            // 检查文件是否被修改
            long lastModified = Files.getLastModifiedTime(filePath).toMillis();
            String fileName = filePath.getFileName().toString();

            Long cachedModTime = fileModificationTimes.get(fileName);
            if (cachedModTime != null && cachedModTime == lastModified) {
                // 文件未修改，跳过
                return;
            }

            // 解析 YAML 文件
            try (InputStream inputStream = Files.newInputStream(filePath)) {
                Map<String, Object> configData = yaml.load(inputStream);

                String version = (String) configData.get("version");
                String engine = (String) configData.get("engine");
                @SuppressWarnings("unchecked")
                Map<String, String> selectors = (Map<String, String>) configData.get("selectors");

                if (version == null || engine == null || selectors == null) {
                    logger.error("配置文件格式错误: {}, 缺少必需字段 (version, engine, selectors)", fileName);
                    return;
                }

                EngineLocators locators = new EngineLocators(version, engine, selectors);
                String configId = locators.getConfigId();

                locatorsCache.put(configId, locators);
                fileModificationTimes.put(fileName, lastModified);

                logger.info("成功加载配置: {} (引擎: {}, 版本: {})", fileName, engine, version);
            }

        } catch (IOException e) {
            logger.error("读取配置文件失败: {}", filePath, e);
        } catch (Exception e) {
            logger.error("解析配置文件失败: {}", filePath, e);
        }
    }

    /**
     * 获取指定引擎和版本的配置
     *
     * @param engine  搜索引擎名称
     * @param version 版本号
     * @return EngineLocators 配置对象，如果不存在返回 null
     */
    public EngineLocators getLocators(String engine, String version) {
        String configId = engine + "-" + version;
        EngineLocators locators = locatorsCache.get(configId);

        if (locators == null) {
            logger.warn("未找到配置: engine={}, version={}", engine, version);
        }

        return locators;
    }

    /**
     * 获取指定引擎的默认配置（版本号为 "1.0"）
     *
     * @param engine 搜索引擎名称
     * @return EngineLocators 配置对象，如果不存在返回 null
     */
    public EngineLocators getLocators(String engine) {
        return getLocators(engine, "1.0");
    }

    /**
     * 检查指定配置是否存在
     *
     * @param engine  搜索引擎名称
     * @param version 版本号
     * @return true 如果配置存在
     */
    public boolean hasLocators(String engine, String version) {
        String configId = engine + "-" + version;
        return locatorsCache.containsKey(configId);
    }

    /**
     * 获取所有已加载的配置
     *
     * @return 配置映射表（不可修改）
     */
    public Map<String, EngineLocators> getAllLocators() {
        return Map.copyOf(locatorsCache);
    }

    /**
     * 清空配置缓存（用于测试）
     */
    public void clearCache() {
        locatorsCache.clear();
        fileModificationTimes.clear();
        logger.info("配置缓存已清空");
    }

    /**
     * 解析配置路径
     * <p>
     * 支持两种格式：
     * 1. classpath:locators - 从 classpath 加载
     * 2. /absolute/path - 从文件系统加载
     *
     * @return 配置目录路径
     */
    private Path resolveConfigPath() throws IOException {
        if (configPath.startsWith("classpath:")) {
            // 从 classpath 加载
            String resourcePath = configPath.substring("classpath:".length());

            // 尝试从文件系统加载（开发环境）
            Path devPath = Paths.get("search-adapter/src/main/resources", resourcePath);
            if (Files.exists(devPath)) {
                return devPath;
            }

            // 尝试从打包后的 resources 目录加载（生产环境）
            Path prodPath = Paths.get("resources", resourcePath);
            if (Files.exists(prodPath)) {
                return prodPath;
            }

            // 如果都不存在，返回默认路径
            logger.warn("classpath 路径不存在，使用默认路径: {}", devPath);
            return devPath;

        } else {
            // 从文件系统加载
            return Paths.get(configPath);
        }
    }

    /**
     * 应用启动时加载所有配置文件
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        logger.info("初始化 Locators 配置加载器，配置路径: {}", configPath);
        loadAllConfigs();
    }

    @Override
    public void destroy() throws Exception {
        logger.info("销毁 Locators 配置加载器");
    }
}
