package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.apache.commons.pool2.impl.GenericKeyedObjectPool;
import org.apache.commons.pool2.impl.GenericKeyedObjectPoolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.ArrayList;

/**
 * WebDriver 对象池（增强版）
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * - 归还时不关闭浏览器，而是清除 cookies/storage 并导航至 about:blank
 * - 只有当对象失效或达到 maxUsageCount 时才真正销毁
 * - 设计目标：显著降低 WebDriver 启动开销，提升性能
 * 
 * 基于 Apache Commons Pool2 的 GenericKeyedObjectPool 实现
 * 支持按不同配置（浏览器类型 + 设备类型）管理 Driver 实例
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class WebDriverPool implements ApplicationRunner, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(WebDriverPool.class);

    /**
     * Apache Commons Pool2 对象池
     */
    private final GenericKeyedObjectPool<DriverKey, BrowserDriver> pool;

    /**
     * Driver 元数据映射表（跟踪使用次数）
     */
    private final Map<BrowserDriver, DriverMetadata> driverMetadataMap = new ConcurrentHashMap<>();

    /**
     * 配置对象
     */
    private final WebDriverPoolConfig config;

    /**
     * 健康检查调度器
     */
    private ScheduledExecutorService healthCheckScheduler;

    /**
     * 构造函数
     *
     * @param factory WebDriver 工厂
     * @param config  配置对象
     */
    public WebDriverPool(WebDriverFactory factory, WebDriverPoolConfig config) {
        this.config = config;

        // 配置对象池
        GenericKeyedObjectPoolConfig<BrowserDriver> poolConfig = new GenericKeyedObjectPoolConfig<>();
        poolConfig.setMaxTotalPerKey(config.getMaxTotalPerKey());
        poolConfig.setMaxIdlePerKey(config.getMaxIdlePerKey());
        poolConfig.setMinIdlePerKey(config.getMinIdlePerKey());
        poolConfig.setTestOnBorrow(config.isTestOnBorrow());
        poolConfig.setTestOnReturn(config.isTestOnReturn());
        poolConfig.setTestWhileIdle(config.isTestWhileIdle());
        poolConfig.setBlockWhenExhausted(config.isBlockWhenExhausted());
        poolConfig.setMaxWaitMillis(config.getMaxWaitMillis());
        poolConfig.setTimeBetweenEvictionRunsMillis(config.getTimeBetweenEvictionRunsMillis());
        poolConfig.setMinEvictableIdleTimeMillis(config.getMinEvictableIdleTimeMillis());

        // 创建对象池
        this.pool = new GenericKeyedObjectPool<>(factory, poolConfig);

        logger.info("WebDriverPool 初始化完成: maxUsageCount={}, maxTotalPerKey={}, maxIdlePerKey={}, minIdlePerKey={}",
                config.getMaxUsageCount(), config.getMaxTotalPerKey(),
                config.getMaxIdlePerKey(), config.getMinIdlePerKey());
    }

    /**
     * 借用 WebDriver 实例
     *
     * @param key Driver 键（浏览器类型 + 设备类型）
     * @return BrowserDriver 实例
     * @throws Exception 如果借用失败
     */
    public BrowserDriver borrowObject(DriverKey key) throws Exception {
        logger.debug("借用 WebDriver: key={}", key);

        // 从对象池借用实例
        BrowserDriver driver = pool.borrowObject(key);

        // 记录使用次数
        DriverMetadata metadata = driverMetadataMap.computeIfAbsent(
                driver,
                k -> new DriverMetadata()
        );
        int usageCount = metadata.incrementUsageCount();

        logger.debug("WebDriver 借用成功: key={}, usageCount={}, ageInSeconds={}",
                key, usageCount, metadata.getAgeInSeconds());

        return driver;
    }

    /**
     * 归还 WebDriver 实例（软重置）
     * <p>
     * 软重置策略：
     * 1. 检查使用次数是否超过阈值
     * 2. 如果未超过，执行软重置（清除状态但不关闭浏览器）
     * 3. 如果超过阈值，标记为失效，由对象池销毁并创建新实例
     *
     * @param key    Driver 键
     * @param driver BrowserDriver 实例
     * @throws Exception 如果归还失败
     */
    public void returnObject(DriverKey key, BrowserDriver driver) throws Exception {
        if (driver == null) {
            logger.warn("尝试归还 null Driver，忽略");
            return;
        }

        DriverMetadata metadata = driverMetadataMap.get(driver);

        if (metadata == null) {
            logger.warn("未找到 Driver 元数据，直接归还: key={}", key);
            pool.returnObject(key, driver);
            return;
        }

        int usageCount = metadata.getUsageCount();

        // 判断是否达到最大使用次数
        if (usageCount >= config.getMaxUsageCount()) {
            // 达到最大使用次数，标记为失效并销毁
            logger.info("WebDriver 达到最大使用次数 {}, 将被销毁: key={}, ageInSeconds={}",
                    config.getMaxUsageCount(), key, metadata.getAgeInSeconds());
            driverMetadataMap.remove(driver);
            pool.invalidateObject(key, driver);

        } else {
            // 执行软重置
            try {
                SoftResetHelper.performSoftReset(driver);

                // 验证软重置是否成功
                if (SoftResetHelper.validateSoftReset(driver)) {
                    pool.returnObject(key, driver);
                    logger.debug("WebDriver 软重置成功并归还: key={}, usageCount={}", key, usageCount);
                } else {
                    // 验证失败，标记为失效
                    logger.warn("WebDriver 软重置验证失败，将被销毁: key={}", key);
                    driverMetadataMap.remove(driver);
                    pool.invalidateObject(key, driver);
                }

            } catch (SoftResetException e) {
                // 软重置失败，标记为失效
                logger.warn("WebDriver 软重置失败，将被销毁: key={}", key, e);
                driverMetadataMap.remove(driver);
                pool.invalidateObject(key, driver);
            }
        }
    }

    /**
     * 预热对象池（增强版）
     * <p>
     * 设计特性 6：性能优化 - 连接池预热
     * - 应用启动时预创建 WebDriver 实例
     * - 支持按使用频率预热不同配置的实例
     * - 减少首次借用的延迟
     * <p>
     * 预热策略：
     * 1. 如果配置了 warmupConfigs，按配置预热
     * 2. 否则使用默认策略：预热桌面 Chrome 配置
     */
    private void warmUp() {
        logger.info("开始预热对象池");

        // 策略 1: 使用配置的预热映射
        if (config.getWarmupConfigs() != null && !config.getWarmupConfigs().isEmpty()) {
            warmUpByConfigs();
        } else {
            // 策略 2: 使用默认预热策略
            warmUpDefault();
        }

        logger.info("对象池预热完成");
    }

    /**
     * 按配置预热（支持多种配置和优先级）
     * <p>
     * 配置格式示例：
     * warmupConfigs:
     * desktop-chrome: 3  # 预热 3 个桌面 Chrome 实例
     * mobile-chrome: 2   # 预热 2 个移动 Chrome 实例
     * tablet-chrome: 1   # 预热 1 个平板 Chrome 实例
     */
    private void warmUpByConfigs() {
        Map<String, Integer> warmupConfigs = config.getWarmupConfigs();

        for (Map.Entry<String, Integer> entry : warmupConfigs.entrySet()) {
            String configKey = entry.getKey();
            int count = entry.getValue();

            if (count <= 0) {
                logger.debug("跳过预热配置（数量为 0）: {}", configKey);
                continue;
            }

            DriverKey driverKey = parseDriverKey(configKey);
            if (driverKey == null) {
                logger.warn("无法解析预热配置键: {}", configKey);
                continue;
            }

            warmUpForKey(driverKey, count);
        }
    }

    /**
     * 默认预热策略
     * <p>
     * 预热桌面 Chrome 配置（最常用的配置）
     */
    private void warmUpDefault() {
        DriverKey desktopKey = DriverKey.desktopChrome();
        int count = config.getWarmupCount();

        logger.info("使用默认预热策略: key={}, count={}", desktopKey, count);
        warmUpForKey(desktopKey, count);
    }

    /**
     * 为指定配置预热实例
     *
     * @param key   Driver 键
     * @param count 预热数量
     */
    private void warmUpForKey(DriverKey key, int count) {
        logger.info("开始预热配置: key={}, count={}", key, count);

        List<BrowserDriver> borrowedDrivers = new ArrayList<>();
        int successCount = 0;

        try {
            // 借用指定数量的实例
            for (int i = 0; i < count; i++) {
                try {
                    BrowserDriver driver = pool.borrowObject(key);
                    borrowedDrivers.add(driver);
                    successCount++;
                    logger.debug("预热实例创建成功: key={}, index={}/{}", key, i + 1, count);
                } catch (Exception e) {
                    logger.warn("预热实例创建失败: key={}, index={}/{}", key, i + 1, count, e);
                    // 继续尝试创建其他实例
                }
            }

            // 归还所有借用的实例
            for (BrowserDriver driver : borrowedDrivers) {
                try {
                    pool.returnObject(key, driver);
                } catch (Exception e) {
                    logger.warn("预热实例归还失败: key={}", key, e);
                }
            }

            logger.info("配置预热完成: key={}, successCount={}/{}", key, successCount, count);

        } catch (Exception e) {
            logger.error("预热过程发生异常: key={}", key, e);
        }
    }

    /**
     * 解析配置键为 DriverKey
     * <p>
     * 支持格式：
     * - "desktop-chrome" -> DriverKey(CHROME, DESKTOP)
     * - "mobile-chrome" -> DriverKey(CHROME, MOBILE)
     * - "tablet-chrome" -> DriverKey(CHROME, TABLET)
     *
     * @param configKey 配置键字符串
     * @return DriverKey 实例，如果解析失败返回 null
     */
    private DriverKey parseDriverKey(String configKey) {
        if (configKey == null || configKey.isEmpty()) {
            return null;
        }

        String[] parts = configKey.toLowerCase().split("-");
        if (parts.length != 2) {
            return null;
        }

        String deviceTypeStr = parts[0];
        String browserTypeStr = parts[1];

        try {
            // 解析设备类型
            com.zhixiaoyuan.search.common.enums.DeviceType deviceType = switch (deviceTypeStr) {
                case "desktop" -> com.zhixiaoyuan.search.common.enums.DeviceType.DESKTOP;
                case "mobile" -> com.zhixiaoyuan.search.common.enums.DeviceType.MOBILE;
                case "tablet" -> com.zhixiaoyuan.search.common.enums.DeviceType.TABLET;
                default -> null;
            };

            // 解析浏览器类型
            com.zhixiaoyuan.search.common.enums.BrowserType browserType = switch (browserTypeStr) {
                case "chrome" -> com.zhixiaoyuan.search.common.enums.BrowserType.CHROME;
                case "firefox" -> com.zhixiaoyuan.search.common.enums.BrowserType.FIREFOX;
                case "edge" -> com.zhixiaoyuan.search.common.enums.BrowserType.EDGE;
                default -> null;
            };

            if (deviceType == null || browserType == null) {
                return null;
            }

            return new DriverKey(browserType, deviceType);

        } catch (Exception e) {
            logger.warn("解析配置键失败: {}", configKey, e);
            return null;
        }
    }

    /**
     * 启动健康检查
     * <p>
     * 设计特性 6：性能优化 - 定期健康检查
     * - 定期检查池中实例的健康状态
     * - 自动替换失效的实例
     */
    private void startHealthCheck() {
        if (healthCheckScheduler != null && !healthCheckScheduler.isShutdown()) {
            logger.warn("健康检查调度器已经启动");
            return;
        }

        healthCheckScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "WebDriverPool-HealthCheck");
            thread.setDaemon(true);
            return thread;
        });

        long intervalMillis = config.getHealthCheckIntervalMillis();

        healthCheckScheduler.scheduleWithFixedDelay(
                this::performHealthCheck,
                intervalMillis,  // 初始延迟
                intervalMillis,  // 执行间隔
                TimeUnit.MILLISECONDS
        );

        logger.info("健康检查调度器已启动: intervalMillis={}", intervalMillis);
    }

    /**
     * 停止健康检查
     */
    private void stopHealthCheck() {
        if (healthCheckScheduler != null && !healthCheckScheduler.isShutdown()) {
            logger.info("停止健康检查调度器");
            healthCheckScheduler.shutdown();

            try {
                if (!healthCheckScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    healthCheckScheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                healthCheckScheduler.shutdownNow();
            }
        }
    }

    /**
     * 执行健康检查
     * <p>
     * 检查策略：
     * 1. 遍历所有 Driver 元数据
     * 2. 检查每个 Driver 的健康状态
     * 3. 如果发现失效的 Driver，从池中移除并销毁
     */
    private void performHealthCheck() {
        try {
            logger.debug("开始执行健康检查");

            int totalChecked = 0;
            int failedCount = 0;

            // 创建元数据快照，避免并发修改
            Map<BrowserDriver, DriverMetadata> snapshot = new HashMap<>(driverMetadataMap);

            for (Map.Entry<BrowserDriver, DriverMetadata> entry : snapshot.entrySet()) {
                BrowserDriver driver = entry.getKey();
                DriverMetadata metadata = entry.getValue();

                totalChecked++;

                // 检查 Driver 是否健康
                if (!isDriverHealthy(driver)) {
                    logger.warn("检测到失效的 Driver: usageCount={}, ageInSeconds={}",
                            metadata.getUsageCount(), metadata.getAgeInSeconds());

                    // 从元数据映射中移除
                    driverMetadataMap.remove(driver);

                    // 尝试关闭失效的 Driver
                    try {
                        driver.close();
                    } catch (Exception e) {
                        logger.warn("关闭失效 Driver 时发生异常", e);
                    }

                    failedCount++;
                }
            }

            logger.debug("健康检查完成: totalChecked={}, failedCount={}", totalChecked, failedCount);

            // 如果发现失效实例，触发对象池的驱逐检查
            if (failedCount > 0) {
                pool.evict();
            }

        } catch (Exception e) {
            logger.error("健康检查执行失败", e);
        }
    }

    /**
     * 检查 Driver 是否健康
     * <p>
     * 健康检查标准：
     * 1. Driver 能够获取当前 URL
     * 2. Driver 能够执行简单的 JavaScript
     *
     * @param driver BrowserDriver 实例
     * @return true 如果健康
     */
    private boolean isDriverHealthy(BrowserDriver driver) {
        try {
            // 检查 1: 获取当前 URL
            String currentUrl = driver.getCurrentUrl();
            if (currentUrl == null) {
                logger.debug("Driver 健康检查失败: getCurrentUrl 返回 null");
                return false;
            }

            // 检查 2: 执行简单的 JavaScript
            Object result = driver.executeScript("return true;");
            if (!Boolean.TRUE.equals(result)) {
                logger.debug("Driver 健康检查失败: executeScript 返回非预期结果");
                return false;
            }

            return true;

        } catch (Exception e) {
            logger.debug("Driver 健康检查失败", e);
            return false;
        }
    }

    /**
     * 获取活跃实例数
     *
     * @return 活跃实例数
     */
    public int getActiveCount() {
        return pool.getNumActive();
    }

    /**
     * 获取空闲实例数
     *
     * @return 空闲实例数
     */
    public int getIdleCount() {
        return pool.getNumIdle();
    }

    /**
     * 获取指定键的活跃实例数
     *
     * @param key Driver 键
     * @return 活跃实例数
     */
    public int getActiveCount(DriverKey key) {
        return pool.getNumActive(key);
    }

    /**
     * 获取指定键的空闲实例数
     *
     * @param key Driver 键
     * @return 空闲实例数
     */
    public int getIdleCount(DriverKey key) {
        return pool.getNumIdle(key);
    }

    /**
     * 获取对象池统计信息
     *
     * @return 统计信息 Map
     */
    public Map<String, Object> getPoolStatistics() {
        Map<String, Object> stats = new HashMap<>();

        // 基础统计
        stats.put("activeCount", getActiveCount());
        stats.put("idleCount", getIdleCount());
        stats.put("totalDrivers", driverMetadataMap.size());

        // 使用次数统计
        double averageUsageCount = driverMetadataMap.values().stream()
                .mapToInt(DriverMetadata::getUsageCount)
                .average()
                .orElse(0.0);
        stats.put("averageUsageCount", averageUsageCount);

        int maxUsageCount = driverMetadataMap.values().stream()
                .mapToInt(DriverMetadata::getUsageCount)
                .max()
                .orElse(0);
        stats.put("maxUsageCount", maxUsageCount);

        // 存活时间统计
        double averageAgeInSeconds = driverMetadataMap.values().stream()
                .mapToLong(DriverMetadata::getAgeInSeconds)
                .average()
                .orElse(0.0);
        stats.put("averageAgeInSeconds", averageAgeInSeconds);

        // 配置信息
        stats.put("configMaxUsageCount", config.getMaxUsageCount());
        stats.put("configMaxTotalPerKey", config.getMaxTotalPerKey());
        stats.put("configMaxIdlePerKey", config.getMaxIdlePerKey());
        stats.put("configMinIdlePerKey", config.getMinIdlePerKey());

        return stats;
    }

    /**
     * 清空对象池
     */
    public void clear() {
        logger.info("清空对象池");
        pool.clear();
        driverMetadataMap.clear();
    }

    /**
     * 清空指定键的对象池
     *
     * @param key Driver 键
     */
    public void clear(DriverKey key) {
        logger.info("清空对象池: key={}", key);
        pool.clear(key);
        // 注意：这里不清理 driverMetadataMap，因为无法确定哪些 Driver 属于该 key
    }

    /**
     * 初始化后执行预热
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (config.isEnableWarmup()) {
            warmUp();
        }

        if (config.isEnableHealthCheck()) {
            startHealthCheck();
        }
    }

    /**
     * 销毁前关闭对象池
     */
    @Override
    public void destroy() {
        logger.info("关闭 WebDriverPool");
        stopHealthCheck();
        pool.close();
        driverMetadataMap.clear();
    }
}
