package com.zhixiaoyuan.search.monitoring.health;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import com.zhixiaoyuan.search.infrastructure.pool.DriverKey;
import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Locator 健康检查器
 * 
 * 设计特性 4：金丝雀监测（主动健康检查）
 * 
 * 职责：
 * - 使用 @Scheduled 定时任务（每 15 分钟执行）
 * - 初始化所有注册引擎的健康状态
 * - 注册 Micrometer Gauge 指标（engine.health.status, consecutive_failures）
 * - 对每个引擎执行真实搜索验证 Locator 配置是否有效
 * - 连续失败 3 次触发告警，5 次触发断路器熔断
 * 
 * 监控指标：
 * - engine.health.status{engine="google"} = 1/0 (1=健康, 0=失败)
 * - engine.health.consecutive_failures{engine="google"} = 连续失败次数
 * - engine.health.alert{engine="google"} = 告警计数
 * 
 * 需求：8.4, 设计特性 4
 * 
 * @author zhixiaoyuan
 */
@Component
public class LocatorHealthChecker implements ApplicationRunner, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(LocatorHealthChecker.class);

    /**
     * 告警阈值：连续失败 3 次触发告警
     */
    private static final int ALERT_THRESHOLD = 3;

    /**
     * 熔断阈值：连续失败 5 次触发断路器熔断
     */
    private static final int CIRCUIT_BREAKER_THRESHOLD = 5;

    /**
     * 适配器注册中心
     */
    private final AdapterRegistry adapterRegistry;

    /**
     * Micrometer 指标注册表
     */
    private final MeterRegistry meterRegistry;

    /**
     * WebDriver 对象池
     */
    private final WebDriverPool webDriverPool;

    /**
     * 断路器管理器（可选依赖）
     * <p>
     * 注意：CircuitBreakerManager 由任务 8.3 实现
     * 使用 @Autowired(required = false) 实现优雅降级
     * 如果未注入，则跳过断路器熔断操作
     */
    private final Object circuitBreakerManager; // 使用 Object 类型避免编译依赖

    /**
     * 引擎健康状态存储：引擎名称 -> 健康状态
     */
    private final Map<String, EngineHealthStatus> healthStatusMap = new ConcurrentHashMap<>();

    /**
     * 构造函数
     *
     * @param adapterRegistry       适配器注册中心
     * @param meterRegistry         Micrometer 指标注册表
     * @param webDriverPool         WebDriver 对象池
     * @param circuitBreakerManager 断路器管理器（可选，任务 8.3 实现）
     */
    public LocatorHealthChecker(
            AdapterRegistry adapterRegistry,
            MeterRegistry meterRegistry,
            WebDriverPool webDriverPool,
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            @org.springframework.beans.factory.annotation.Qualifier("circuitBreakerManager")
            Object circuitBreakerManager
    ) {
        this.adapterRegistry = adapterRegistry;
        this.meterRegistry = meterRegistry;
        this.webDriverPool = webDriverPool;
        this.circuitBreakerManager = circuitBreakerManager;

        if (circuitBreakerManager == null) {
            logger.warn("CircuitBreakerManager 未注入，断路器熔断功能将不可用（任务 8.3 待实现）");
        }
    }

    /**
     * 注册 Micrometer Gauge 指标
     * <p>
     * 注册的指标：
     * 1. engine.health.status{engine="xxx"} = 1/0 (1=健康, 0=失败)
     * 2. engine.health.consecutive_failures{engine="xxx"} = 连续失败次数
     * 3. engine.health.alert{engine="xxx"} = 告警触发次数
     *
     * @param engineName 搜索引擎名称
     * @param status     健康状态对象
     */
    private void registerMetrics(String engineName, EngineHealthStatus status) {
        // 注册健康状态指标（1=健康, 0=失败）
        Gauge.builder("engine.health.status", status, s -> s.isHealthy() ? 1.0 : 0.0)
                .tag("engine", engineName)
                .description("搜索引擎健康状态 (1=健康, 0=失败)")
                .register(meterRegistry);

        // 注册连续失败次数指标
        Gauge.builder("engine.health.consecutive_failures", status,
                        s -> (double) s.getConsecutiveFailures())
                .tag("engine", engineName)
                .description("搜索引擎连续失败次数")
                .register(meterRegistry);

        // 注册告警触发次数指标
        Gauge.builder("engine.health.alert", status,
                        s -> (double) s.getAlertCount())
                .tag("engine", engineName)
                .description("搜索引擎告警触发次数")
                .register(meterRegistry);

        logger.debug("注册健康检查指标: engine={}", engineName);
    }

    /**
     * 定时健康检查任务
     * <p>
     * 执行频率：每 15 分钟执行一次
     * <p>
     * 执行逻辑：
     * 1. 遍历所有注册的搜索引擎
     * 2. 对每个引擎执行健康检查（checkEngineHealth）
     * 3. 根据检查结果更新健康状态
     * 4. 如果连续失败达到阈值，触发告警或熔断
     */
    @Scheduled(fixedRate = 900000) // 15 分钟 = 900000 毫秒
    public void performHealthCheck() {
        logger.info("开始执行 Locator 健康检查");

        Set<String> engines = healthStatusMap.keySet();

        if (engines.isEmpty()) {
            logger.warn("没有需要检查的搜索引擎");
            return;
        }

        int healthyCount = 0;
        int unhealthyCount = 0;

        for (String engineName : engines) {
            try {
                // 执行健康检查（由子任务 7.6.3 实现）
                boolean isHealthy = checkEngineHealth(engineName);

                // 更新健康状态（由子任务 7.6.4 实现）
                updateHealthStatus(engineName, isHealthy);

                if (isHealthy) {
                    healthyCount++;
                } else {
                    unhealthyCount++;
                }

            } catch (Exception e) {
                logger.error("健康检查执行失败: engine={}", engineName, e);
                updateHealthStatus(engineName, false);
                unhealthyCount++;
            }
        }

        logger.info("Locator 健康检查完成: 健康={}, 失败={}, 总计={}",
                healthyCount, unhealthyCount, engines.size());
    }

    /**
     * 检查单个引擎的健康状态
     * <p>
     * 健康检查逻辑：
     * 1. 随机选择基准关键词（test, example, hello world）
     * 2. 对该引擎执行真实搜索
     * 3. 验证返回结果非空且关键字段完整（title, url）
     * 4. 验证结果数量合理（>= 3）
     *
     * @param engineName 搜索引擎名称
     * @return true 如果健康检查通过
     */
    private boolean checkEngineHealth(String engineName) {
        logger.debug("执行引擎健康检查: engine={}", engineName);

        // 基准关键词列表
        String[] benchmarkKeywords = {"test", "example", "hello world"};

        // 随机选择一个基准关键词
        String keyword = benchmarkKeywords[
                (int) (Math.random() * benchmarkKeywords.length)
                ];

        logger.debug("使用基准关键词进行健康检查: engine={}, keyword={}", engineName, keyword);

        BrowserDriver driver = null;
        DriverKey driverKey = null;

        try {
            // 1. 获取搜索引擎适配器
            SearchEngineAdapter adapter = adapterRegistry.getAdapter(engineName);

            // 2. 创建搜索查询（使用简化构造器）
            SearchQuery query = new SearchQuery(keyword);

            // 3. 从对象池借用 WebDriver
            driverKey = DriverKey.desktopChrome();
            driver = webDriverPool.borrowObject(driverKey);

            // 4. 执行搜索
            List<SearchResult> results = adapter.executeSearch(driver, query);

            // 5. 验证结果非空
            if (results == null || results.isEmpty()) {
                logger.warn("健康检查失败: 返回结果为空, engine={}, keyword={}",
                        engineName, keyword);
                return false;
            }

            // 6. 验证结果数量合理（>= 3）
            if (results.size() < 3) {
                logger.warn("健康检查失败: 结果数量不足, engine={}, keyword={}, resultCount={}",
                        engineName, keyword, results.size());
                return false;
            }

            // 7. 验证关键字段完整（title, url）
            for (SearchResult result : results) {
                if (result.title() == null || result.title().isBlank()) {
                    logger.warn("健康检查失败: 结果缺少 title 字段, engine={}, keyword={}, result={}",
                            engineName, keyword, result);
                    return false;
                }

                if (result.url() == null || result.url().isBlank()) {
                    logger.warn("健康检查失败: 结果缺少 url 字段, engine={}, keyword={}, result={}",
                            engineName, keyword, result);
                    return false;
                }
            }

            // 8. 所有验证通过
            logger.info("健康检查通过: engine={}, keyword={}, resultCount={}",
                    engineName, keyword, results.size());
            return true;

        } catch (Exception e) {
            logger.error("健康检查执行异常: engine={}, keyword={}", engineName, keyword, e);
            return false;

        } finally {
            // 9. 归还 WebDriver 到对象池
            if (driver != null && driverKey != null) {
                try {
                    webDriverPool.returnObject(driverKey, driver);
                    logger.debug("WebDriver 已归还到对象池: engine={}", engineName);
                } catch (Exception e) {
                    logger.error("归还 WebDriver 失败: engine={}", engineName, e);
                }
            }
        }
    }

    /**
     * 更新健康状态
     * <p>
     * 更新逻辑：
     * 1. 如果健康，调用 recordSuccess() 重置失败计数
     * 2. 如果失败，调用 recordFailure() 增加失败计数
     * 3. 检查连续失败次数：
     * - 连续失败 3 次：触发告警（triggerAlert）
     * - 连续失败 5 次：触发断路器熔断（triggerCircuitBreaker）
     *
     * @param engineName 搜索引擎名称
     * @param isHealthy  健康检查结果
     */
    private void updateHealthStatus(String engineName, boolean isHealthy) {
        EngineHealthStatus status = healthStatusMap.get(engineName);

        if (status == null) {
            logger.warn("未找到引擎健康状态: engine={}", engineName);
            return;
        }

        if (isHealthy) {
            // 健康时重置失败计数
            status.recordSuccess();
            logger.info("引擎健康检查通过: engine={}", engineName);
        } else {
            // 失败时增加失败计数
            int failures = status.recordFailure();
            logger.warn("引擎健康检查失败: engine={}, consecutiveFailures={}",
                    engineName, failures);

            // 连续失败 3 次触发告警
            if (failures == ALERT_THRESHOLD) {
                triggerAlert(engineName, failures);
            }

            // 连续失败 5 次触发断路器熔断
            if (failures == CIRCUIT_BREAKER_THRESHOLD) {
                triggerCircuitBreaker(engineName, failures);
            }
        }
    }

    /**
     * 触发告警
     * <p>
     * 告警机制：
     * 1. 增加告警计数（更新 Gauge 指标）
     * 2. 记录 ERROR 级别日志
     * 3. 发送 Micrometer Counter 事件（用于告警事件计数）
     * 4. 可选：集成外部告警系统（PagerDuty, Slack, 钉钉）
     *
     * @param engineName          搜索引擎名称
     * @param consecutiveFailures 连续失败次数
     */
    private void triggerAlert(String engineName, int consecutiveFailures) {
        logger.error("【告警】引擎连续失败达到告警阈值: engine={}, consecutiveFailures={}, threshold={}",
                engineName, consecutiveFailures, ALERT_THRESHOLD);

        // 1. 增加告警计数（更新 Gauge 指标）
        EngineHealthStatus status = healthStatusMap.get(engineName);
        if (status != null) {
            int alertCount = status.incrementAlertCount();
            logger.info("告警计数已更新: engine={}, alertCount={}", engineName, alertCount);
        }

        // 2. 发送 Micrometer Counter 事件（用于告警事件计数）
        meterRegistry.counter("engine.health.alert.events", "engine", engineName).increment();

        // 3. TODO: 集成外部告警系统
        // 示例：
        // - alertService.sendAlert(engineName, consecutiveFailures);
        // - slackNotifier.notify(engineName, consecutiveFailures);
        // - dingTalkNotifier.notify(engineName, consecutiveFailures);

        logger.info("告警已触发: engine={}, consecutiveFailures={}", engineName, consecutiveFailures);
    }

    /**
     * 触发断路器熔断
     * <p>
     * 熔断机制：
     * 1. 获取 CircuitBreaker 实例（如果 CircuitBreakerManager 可用）
     * 2. 强制打开断路器（transitionToOpenState）
     * 3. 记录 ERROR 级别日志
     * 4. 发送 Micrometer 事件（engine.health.circuit_breaker 计数器）
     * 5. 发送紧急告警
     * <p>
     * 注意：CircuitBreakerManager 由任务 8.3 实现
     * 当前实现通过 Optional 依赖注入和反射调用，支持优雅降级
     *
     * @param engineName          搜索引擎名称
     * @param consecutiveFailures 连续失败次数
     */
    private void triggerCircuitBreaker(String engineName, int consecutiveFailures) {
        logger.error("【熔断】引擎连续失败达到熔断阈值: engine={}, consecutiveFailures={}, threshold={}",
                engineName, consecutiveFailures, CIRCUIT_BREAKER_THRESHOLD);

        // 1. 尝试获取 CircuitBreaker 实例并强制打开
        // 注意：CircuitBreakerManager 是可选依赖，如果未实现则优雅降级
        if (circuitBreakerManager != null) {
            try {
                // 使用反射调用 CircuitBreakerManager.getCircuitBreaker(engineName)
                java.lang.reflect.Method getCircuitBreakerMethod =
                        circuitBreakerManager.getClass().getMethod("getCircuitBreaker", String.class);
                Object circuitBreaker = getCircuitBreakerMethod.invoke(circuitBreakerManager, engineName);

                if (circuitBreaker != null) {
                    // 使用反射调用 CircuitBreaker.transitionToOpenState()
                    java.lang.reflect.Method transitionMethod =
                            circuitBreaker.getClass().getMethod("transitionToOpenState");
                    transitionMethod.invoke(circuitBreaker);

                    // 获取断路器状态
                    java.lang.reflect.Method getStateMethod =
                            circuitBreaker.getClass().getMethod("getState");
                    Object state = getStateMethod.invoke(circuitBreaker);

                    logger.error("断路器已强制打开: engine={}, state={}", engineName, state);
                } else {
                    logger.warn("未找到断路器实例: engine={}", engineName);
                }
            } catch (Exception e) {
                logger.error("强制打开断路器失败: engine={}", engineName, e);
            }
        } else {
            logger.warn("CircuitBreakerManager 未注入，跳过断路器熔断操作（任务 8.3 待实现）");
        }

        // 2. 发送 Micrometer 计数器事件
        meterRegistry.counter("engine.health.circuit_breaker", "engine", engineName).increment();

        // 3. 发送紧急告警
        // TODO: 集成外部告警系统（PagerDuty, Slack, 钉钉）
        // 示例：
        // if (alertService != null) {
        //     alertService.sendCriticalAlert(engineName, consecutiveFailures);
        // }

        logger.error("断路器熔断已触发: engine={}, consecutiveFailures={}, action=CIRCUIT_OPENED",
                engineName, consecutiveFailures);
    }

    /**
     * 获取指定引擎的健康状态
     *
     * @param engineName 搜索引擎名称
     * @return 健康状态对象，如果引擎不存在返回 null
     */
    public EngineHealthStatus getHealthStatus(String engineName) {
        return healthStatusMap.get(engineName);
    }

    /**
     * 获取所有引擎的健康状态
     *
     * @return 健康状态映射（只读视图）
     */
    public Map<String, EngineHealthStatus> getAllHealthStatus() {
        return Map.copyOf(healthStatusMap);
    }

    /**
     * 手动触发健康检查
     * <p>
     * 用于：
     * - 管理员手动触发检查
     * - 测试和调试
     * - 配置变更后立即验证
     */
    public void triggerManualCheck() {
        logger.info("手动触发 Locator 健康检查");
        performHealthCheck();
    }

    /**
     * 重置指定引擎的健康状态
     * <p>
     * 用于：
     * - 手动恢复熔断的引擎
     * - 配置修复后重置状态
     *
     * @param engineName 搜索引擎名称
     */
    public void resetHealthStatus(String engineName) {
        EngineHealthStatus status = healthStatusMap.get(engineName);
        if (status != null) {
            status.reset();
            logger.info("重置引擎健康状态: engine={}", engineName);
        } else {
            logger.warn("未找到引擎健康状态: engine={}", engineName);
        }
    }

    /**
     * 初始化方法
     * <p>
     * 在 Bean 创建后执行：
     * 1. 获取所有注册的搜索引擎
     * 2. 为每个引擎创建 EngineHealthStatus 实例
     * 3. 注册 Micrometer Gauge 指标
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        logger.info("初始化 Locator 健康检查器");

        // 获取所有注册的搜索引擎
        Set<String> engines = adapterRegistry.getSupportedEngines();

        if (engines.isEmpty()) {
            logger.warn("未找到任何注册的搜索引擎适配器");
            return;
        }

        // 为每个引擎初始化健康状态
        for (String engineName : engines) {
            EngineHealthStatus status = new EngineHealthStatus(engineName);
            healthStatusMap.put(engineName, status);

            // 注册 Micrometer Gauge 指标
            registerMetrics(engineName, status);

            logger.info("初始化引擎健康状态: engine={}", engineName);
        }

        logger.info("Locator 健康检查器初始化完成，监控引擎数量: {}", engines.size());
    }

    @Override
    public void destroy() throws Exception {
        logger.info("销毁 Locator 健康检查器");

    }
}
