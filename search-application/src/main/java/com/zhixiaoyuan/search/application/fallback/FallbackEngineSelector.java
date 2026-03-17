package com.zhixiaoyuan.search.application.fallback;

import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.monitoring.metrics.MetricsCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 备用引擎选择器
 * <p>
 * 设计特性 7：可靠性增强 - 优雅降级与备用引擎
 * <p>
 * 功能：
 * 1. 主引擎失败时自动切换到备用引擎
 * 2. 支持配置引擎优先级列表
 * 3. 记录降级事件并触发告警
 * 4. 封装完整的降级执行逻辑
 * <p>
 * 使用场景：
 * - 主引擎断路器打开时
 * - 主引擎连续失败时
 * - 主引擎响应超时时
 * <p>
 * 模块：search-application
 */
@Component
public class FallbackEngineSelector {

    private static final Logger logger = LoggerFactory.getLogger(FallbackEngineSelector.class);

    private final FallbackConfig fallbackConfig;
    private final MetricsCollector metricsCollector;

    // 降级事件计数器（用于统计和告警）
    private final Map<String, Long> degradationCounter = new ConcurrentHashMap<>();

    @Autowired
    public FallbackEngineSelector(
            FallbackConfig fallbackConfig,
            @Autowired(required = false) MetricsCollector metricsCollector
    ) {
        this.fallbackConfig = fallbackConfig;
        this.metricsCollector = metricsCollector;
    }

    /**
     * 执行带降级的搜索操作
     * <p>
     * 这是一个高级封装方法，将降级逻辑完全封装在内部，
     * 调用者只需提供主引擎名称和搜索执行函数即可。
     *
     * @param <T>            返回结果类型
     * @param primaryEngine  主引擎名称
     * @param searchFunction 搜索执行函数（接收引擎名称，返回搜索结果）
     * @return 搜索结果
     * @throws SearchAutomationException 如果所有引擎都失败
     */
    public <T> T executeWithFallback(String primaryEngine, Function<String, T> searchFunction) {
        return executeWithFallback(primaryEngine, searchFunction, null);
    }

    /**
     * 执行带降级的搜索操作（带异常分析）
     *
     * @param <T>               返回结果类型
     * @param primaryEngine     主引擎名称
     * @param searchFunction    搜索执行函数（接收引擎名称，返回搜索结果）
     * @param exceptionAnalyzer 异常分析函数（接收异常，返回降级原因，null 表示不降级）
     * @return 搜索结果
     * @throws SearchAutomationException 如果所有引擎都失败
     */
    public <T> T executeWithFallback(
            String primaryEngine,
            Function<String, T> searchFunction,
            Function<Exception, DegradationReason> exceptionAnalyzer
    ) {
        // 已尝试的引擎列表
        List<String> attemptedEngines = new ArrayList<>();
        attemptedEngines.add(primaryEngine);

        // 尝试主引擎
        try {
            return searchFunction.apply(primaryEngine);

        } catch (Exception e) {
            // 分析异常，决定是否降级
            DegradationReason reason = analyzeException(e, exceptionAnalyzer);

            if (reason == null) {
                // 不需要降级，直接抛出异常
                throw e;
            }

            logger.warn("主引擎 {} 失败，尝试降级: reason={}", primaryEngine, reason, e);

            // 执行降级
            return executeWithFallbackInternal(
                    primaryEngine,
                    searchFunction,
                    attemptedEngines,
                    reason,
                    exceptionAnalyzer
            );
        }
    }

    /**
     * 内部降级执行逻辑（递归）
     *
     * @param <T>               返回结果类型
     * @param primaryEngine     主引擎名称
     * @param searchFunction    搜索执行函数
     * @param attemptedEngines  已尝试的引擎列表
     * @param reason            降级原因
     * @param exceptionAnalyzer 异常分析函数
     * @return 搜索结果
     * @throws SearchAutomationException 如果所有引擎都失败
     */
    private <T> T executeWithFallbackInternal(
            String primaryEngine,
            Function<String, T> searchFunction,
            List<String> attemptedEngines,
            DegradationReason reason,
            Function<Exception, DegradationReason> exceptionAnalyzer
    ) {
        // 选择备用引擎（排除已尝试的引擎）
        Optional<String> fallbackEngine = selectFallbackEngine(
                primaryEngine,
                attemptedEngines,
                reason
        );

        if (fallbackEngine.isEmpty()) {
            logger.error("没有可用的备用引擎: primaryEngine={}, attemptedEngines={}",
                    primaryEngine, attemptedEngines);

            // 没有备用引擎，抛出异常
            throw new SearchAutomationException(
                    "主引擎失败且没有可用的备用引擎: " + primaryEngine + ", 已尝试: " + attemptedEngines,
                    "NO_FALLBACK_ENGINE",
                    false
            );
        }

        String selectedEngine = fallbackEngine.get();
        attemptedEngines.add(selectedEngine);

        logger.info("使用备用引擎: primaryEngine={}, fallbackEngine={}, reason={}",
                primaryEngine, selectedEngine, reason);

        // 尝试备用引擎
        try {
            return searchFunction.apply(selectedEngine);

        } catch (Exception e) {
            // 分析异常，决定是否继续降级
            DegradationReason nextReason = analyzeException(e, exceptionAnalyzer);

            if (nextReason == null) {
                // 不需要继续降级，直接抛出异常
                throw e;
            }

            logger.warn("备用引擎 {} 失败，尝试下一个备用引擎: attemptedEngines={}",
                    selectedEngine, attemptedEngines, e);

            // 递归尝试下一个备用引擎
            return executeWithFallbackInternal(
                    primaryEngine,
                    searchFunction,
                    attemptedEngines,
                    nextReason,
                    exceptionAnalyzer
            );
        }
    }

    /**
     * 分析异常，决定降级原因
     *
     * @param exception         异常对象
     * @param exceptionAnalyzer 自定义异常分析函数（可选）
     * @return 降级原因，null 表示不需要降级
     */
    private DegradationReason analyzeException(
            Exception exception,
            Function<Exception, DegradationReason> exceptionAnalyzer
    ) {
        // 优先使用自定义分析函数
        if (exceptionAnalyzer != null) {
            DegradationReason reason = exceptionAnalyzer.apply(exception);
            if (reason != null) {
                return reason;
            }
        }

        // 默认分析逻辑
        String exceptionName = exception.getClass().getSimpleName();

        // 断路器打开
        if (exceptionName.contains("CallNotPermitted")) {
            return DegradationReason.CIRCUIT_BREAKER_OPEN;
        }

        // 验证码检测
        if (exceptionName.contains("CaptchaDetected")) {
            return DegradationReason.CAPTCHA_DETECTED;
        }

        // 搜索超时
        if (exceptionName.contains("Timeout")) {
            return DegradationReason.TIMEOUT;
        }

        // 速率限制
        if (exceptionName.contains("RateLimit")) {
            return DegradationReason.RATE_LIMITED;
        }

        // SearchAutomationException：根据 isTransient 判断
        if (exception instanceof SearchAutomationException sae) {
            if (sae.isTransient()) {
                return DegradationReason.CONSECUTIVE_FAILURES;
            } else {
                // 致命错误，不降级
                return null;
            }
        }

        // 其他未知异常：尝试降级
        return DegradationReason.OTHER;
    }

    /**
     * 选择备用引擎
     *
     * @param primaryEngine 主引擎名称
     * @param reason        降级原因
     * @return 备用引擎名称（如果没有可用的备用引擎则返回 Optional.empty()）
     */
    public Optional<String> selectFallbackEngine(String primaryEngine, DegradationReason reason) {
        // 检查是否启用降级功能
        if (!fallbackConfig.isEnabled()) {
            logger.debug("降级功能未启用，跳过备用引擎选择");
            return Optional.empty();
        }

        // 获取备用引擎列表
        List<String> fallbackEngines = fallbackConfig.getFallbackEngines(primaryEngine);

        if (fallbackEngines == null || fallbackEngines.isEmpty()) {
            logger.warn("主引擎 {} 没有配置备用引擎", primaryEngine);
            return Optional.empty();
        }

        // 选择第一个可用的备用引擎
        String fallbackEngine = fallbackEngines.get(0);

        // 记录降级事件
        recordDegradation(primaryEngine, fallbackEngine, reason);

        // 触发告警
        triggerAlert(primaryEngine, fallbackEngine, reason);

        // 更新监控指标
        updateMetrics(primaryEngine, fallbackEngine, reason);

        logger.info("主引擎 {} 降级到备用引擎 {}，原因：{}",
                primaryEngine, fallbackEngine, reason);

        return Optional.of(fallbackEngine);
    }

    /**
     * 选择备用引擎（带排除列表）
     * <p>
     * 用于多次降级场景：如果第一个备用引擎也失败，则尝试下一个
     *
     * @param primaryEngine   主引擎名称
     * @param excludedEngines 已尝试过的引擎列表（需要排除）
     * @param reason          降级原因
     * @return 备用引擎名称
     */
    public Optional<String> selectFallbackEngine(
            String primaryEngine,
            List<String> excludedEngines,
            DegradationReason reason
    ) {
        if (!fallbackConfig.isEnabled()) {
            return Optional.empty();
        }

        List<String> fallbackEngines = fallbackConfig.getFallbackEngines(primaryEngine);

        if (fallbackEngines == null || fallbackEngines.isEmpty()) {
            return Optional.empty();
        }

        // 查找第一个未被排除的备用引擎
        Optional<String> fallbackEngine = fallbackEngines.stream()
                .filter(engine -> !excludedEngines.contains(engine))
                .findFirst();

        if (fallbackEngine.isEmpty()) {
            logger.error("主引擎 {} 的所有备用引擎都已失败，无法继续降级", primaryEngine);
            return Optional.empty();
        }

        String selectedEngine = fallbackEngine.get();

        // 记录降级事件
        recordDegradation(primaryEngine, selectedEngine, reason);

        // 触发告警
        triggerAlert(primaryEngine, selectedEngine, reason);

        // 更新监控指标
        updateMetrics(primaryEngine, selectedEngine, reason);

        logger.info("主引擎 {} 降级到备用引擎 {}（已排除：{}），原因：{}",
                primaryEngine, selectedEngine, excludedEngines, reason);

        return Optional.of(selectedEngine);
    }

    /**
     * 获取所有备用引擎列表
     *
     * @param primaryEngine 主引擎名称
     * @return 备用引擎列表
     */
    public List<String> getAllFallbackEngines(String primaryEngine) {
        return fallbackConfig.getFallbackEngines(primaryEngine);
    }

    /**
     * 检查是否有可用的备用引擎
     *
     * @param primaryEngine 主引擎名称
     * @return true 如果有可用的备用引擎
     */
    public boolean hasFallbackEngines(String primaryEngine) {
        List<String> fallbackEngines = fallbackConfig.getFallbackEngines(primaryEngine);
        return fallbackEngines != null && !fallbackEngines.isEmpty();
    }

    /**
     * 获取降级计数
     *
     * @param primaryEngine 主引擎名称
     * @return 降级次数
     */
    public long getDegradationCount(String primaryEngine) {
        return degradationCounter.getOrDefault(primaryEngine, 0L);
    }

    /**
     * 重置降级计数
     *
     * @param primaryEngine 主引擎名称
     */
    public void resetDegradationCount(String primaryEngine) {
        degradationCounter.remove(primaryEngine);
        logger.info("重置主引擎 {} 的降级计数", primaryEngine);
    }

    /**
     * 记录降级事件
     */
    private void recordDegradation(String primaryEngine, String fallbackEngine, DegradationReason reason) {
        // 增加降级计数
        degradationCounter.merge(primaryEngine, 1L, Long::sum);

        long count = degradationCounter.get(primaryEngine);

        logger.info("记录降级事件：主引擎={}, 备用引擎={}, 原因={}, 累计降级次数={}",
                primaryEngine, fallbackEngine, reason, count);
    }

    /**
     * 触发告警
     * <p>
     * 告警策略：
     * - 每次降级都记录 WARN 日志
     * - 累计降级次数超过阈值时记录 ERROR 日志
     */
    private void triggerAlert(String primaryEngine, String fallbackEngine, DegradationReason reason) {
        long count = degradationCounter.get(primaryEngine);
        int alertThreshold = fallbackConfig.getAlertThreshold();

        if (count >= alertThreshold) {
            logger.error("告警：主引擎 {} 累计降级次数达到 {}，已超过阈值 {}，请检查引擎健康状态！",
                    primaryEngine, count, alertThreshold);
        } else {
            logger.warn("主引擎 {} 降级到备用引擎 {}，原因：{}，累计降级次数：{}",
                    primaryEngine, fallbackEngine, reason, count);
        }
    }

    /**
     * 更新监控指标
     */
    private void updateMetrics(String primaryEngine, String fallbackEngine, DegradationReason reason) {
        if (metricsCollector != null) {
            // 记录降级事件计数器
            metricsCollector.recordEngineDegradation(primaryEngine, fallbackEngine, reason.name());
        }
    }
}
