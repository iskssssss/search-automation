package com.zhixiaoyuan.search.monitoring.logging;

import com.zhixiaoyuan.search.monitoring.trace.TraceContextHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 结构化日志工具类
 * 
 * 功能：
 * 1. 自动注入 Trace ID 到日志上下文
 * 2. 记录核心业务指标（引擎、关键词、耗时）
 * 3. 支持 JSON 格式输出（通过 Logback 配置）
 * 4. 提供便捷的日志记录方法
 * 
 * 需求：8.2, 8.3
 * 模块：search-monitoring
 */
public class StructuredLogger {

    private final Logger logger;

    // MDC 键常量
    private static final String MDC_TRACE_ID = "traceId";
    private static final String MDC_ENGINE = "engine";
    private static final String MDC_KEYWORD = "keyword";
    private static final String MDC_DURATION_MS = "durationMs";
    private static final String MDC_STATUS = "status";
    private static final String MDC_ERROR_CODE = "errorCode";
    private static final String MDC_PROXY_IP = "proxyIp";
    private static final String MDC_RESULT_COUNT = "resultCount";

    private StructuredLogger(Class<?> clazz) {
        this.logger = LoggerFactory.getLogger(clazz);
    }

    private StructuredLogger(String name) {
        this.logger = LoggerFactory.getLogger(name);
    }

    /**
     * 获取结构化日志实例
     */
    public static StructuredLogger getLogger(Class<?> clazz) {
        return new StructuredLogger(clazz);
    }

    /**
     * 获取结构化日志实例
     */
    public static StructuredLogger getLogger(String name) {
        return new StructuredLogger(name);
    }

    /**
     * 记录搜索开始事件
     *
     * @param engine  搜索引擎名称
     * @param keyword 搜索关键词
     */
    public void logSearchStart(String engine, String keyword) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_STATUS, "started"
        ), () -> {
            logger.info("搜索开始: engine={}, keyword={}", engine, keyword);
        });
    }

    /**
     * 记录搜索成功事件
     *
     * @param engine      搜索引擎名称
     * @param keyword     搜索关键词
     * @param duration    执行耗时
     * @param resultCount 结果数量
     */
    public void logSearchSuccess(String engine, String keyword, Duration duration, int resultCount) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_DURATION_MS, String.valueOf(duration.toMillis()),
                MDC_RESULT_COUNT, String.valueOf(resultCount),
                MDC_STATUS, "success"
        ), () -> {
            logger.info("搜索成功: engine={}, keyword={}, duration={}ms, resultCount={}",
                    engine, keyword, duration.toMillis(), resultCount);
        });
    }

    /**
     * 记录搜索失败事件
     *
     * @param engine       搜索引擎名称
     * @param keyword      搜索关键词
     * @param duration     执行耗时
     * @param errorCode    错误码
     * @param errorMessage 错误消息
     */
    public void logSearchFailure(String engine, String keyword, Duration duration,
                                 String errorCode, String errorMessage) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_DURATION_MS, String.valueOf(duration.toMillis()),
                MDC_ERROR_CODE, errorCode,
                MDC_STATUS, "failure"
        ), () -> {
            logger.error("搜索失败: engine={}, keyword={}, duration={}ms, errorCode={}, error={}",
                    engine, keyword, duration.toMillis(), errorCode, errorMessage);
        });
    }

    /**
     * 记录搜索失败事件（带异常）
     */
    public void logSearchFailure(String engine, String keyword, Duration duration,
                                 String errorCode, Throwable throwable) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_DURATION_MS, String.valueOf(duration.toMillis()),
                MDC_ERROR_CODE, errorCode,
                MDC_STATUS, "failure"
        ), () -> {
            logger.error("搜索失败: engine={}, keyword={}, duration={}ms, errorCode={}",
                    engine, keyword, duration.toMillis(), errorCode, throwable);
        });
    }

    /**
     * 记录代理使用信息
     *
     * @param engine  搜索引擎名称
     * @param proxyIp 代理 IP
     */
    public void logProxyUsage(String engine, String proxyIp) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_PROXY_IP, proxyIp
        ), () -> {
            logger.debug("使用代理: engine={}, proxyIp={}", engine, proxyIp);
        });
    }

    /**
     * 记录验证码检测事件
     *
     * @param engine  搜索引擎名称
     * @param keyword 搜索关键词
     */
    public void logCaptchaDetected(String engine, String keyword) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_STATUS, "captcha_detected"
        ), () -> {
            logger.warn("检测到验证码: engine={}, keyword={}", engine, keyword);
        });
    }

    /**
     * 记录重试事件
     *
     * @param engine        搜索引擎名称
     * @param keyword       搜索关键词
     * @param attemptNumber 重试次数
     * @param reason        重试原因
     */
    public void logRetry(String engine, String keyword, int attemptNumber, String reason) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_STATUS, "retry"
        ), () -> {
            logger.warn("搜索重试: engine={}, keyword={}, attempt={}, reason={}",
                    engine, keyword, attemptNumber, reason);
        });
    }

    /**
     * 记录断路器打开事件
     *
     * @param engine 搜索引擎名称
     */
    public void logCircuitBreakerOpen(String engine) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_STATUS, "circuit_breaker_open"
        ), () -> {
            logger.error("断路器打开: engine={}", engine);
        });
    }

    /**
     * 记录缓存命中事件
     *
     * @param engine  搜索引擎名称
     * @param keyword 搜索关键词
     */
    public void logCacheHit(String engine, String keyword) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_STATUS, "cache_hit"
        ), () -> {
            logger.debug("缓存命中: engine={}, keyword={}", engine, keyword);
        });
    }

    /**
     * 记录缓存未命中事件
     *
     * @param engine  搜索引擎名称
     * @param keyword 搜索关键词
     */
    public void logCacheMiss(String engine, String keyword) {
        withContext(Map.of(
                MDC_ENGINE, engine,
                MDC_KEYWORD, keyword,
                MDC_STATUS, "cache_miss"
        ), () -> {
            logger.debug("缓存未命中: engine={}, keyword={}", engine, keyword);
        });
    }

    // 标准日志方法（自动注入 Trace ID）

    public void debug(String message, Object... args) {
        withTraceId(() -> logger.debug(message, args));
    }

    public void info(String message, Object... args) {
        withTraceId(() -> logger.info(message, args));
    }

    public void warn(String message, Object... args) {
        withTraceId(() -> logger.warn(message, args));
    }

    public void error(String message, Object... args) {
        withTraceId(() -> logger.error(message, args));
    }

    public void error(String message, Throwable throwable) {
        withTraceId(() -> logger.error(message, throwable));
    }

    /**
     * 在日志上下文中执行操作（自动注入 Trace ID 和自定义上下文）
     *
     * @param context 自定义上下文
     * @param action  要执行的操作
     */
    private void withContext(Map<String, String> context, Runnable action) {
        // 保存原有 MDC 状态
        Map<String, String> originalContext = MDC.getCopyOfContextMap();

        try {
            // 注入 Trace ID
            String traceId = TraceContextHolder.getTraceId();
            if (traceId != null) {
                MDC.put(MDC_TRACE_ID, traceId);
            }

            // 注入自定义上下文
            context.forEach(MDC::put);

            // 执行操作
            action.run();

        } finally {
            // 恢复原有 MDC 状态
            MDC.clear();
            if (originalContext != null) {
                MDC.setContextMap(originalContext);
            }
        }
    }

    /**
     * 在日志上下文中执行操作（仅注入 Trace ID）
     */
    private void withTraceId(Runnable action) {
        withContext(Map.of(), action);
    }

    /**
     * 创建搜索指标构建器
     * <p>
     * 用于构建复杂的搜索日志记录
     */
    public SearchMetricsBuilder searchMetrics() {
        return new SearchMetricsBuilder(this);
    }

    /**
     * 搜索指标构建器
     * <p>
     * 支持链式调用，构建复杂的搜索日志记录
     */
    public static class SearchMetricsBuilder {
        private final StructuredLogger logger;
        private final Map<String, String> context = new HashMap<>();
        private final Instant startTime = Instant.now();

        private String engine;
        private String keyword;
        private String status;
        private Integer resultCount;
        private String errorCode;
        private String proxyIp;

        private SearchMetricsBuilder(StructuredLogger logger) {
            this.logger = logger;
        }

        public SearchMetricsBuilder engine(String engine) {
            this.engine = engine;
            return this;
        }

        public SearchMetricsBuilder keyword(String keyword) {
            this.keyword = keyword;
            return this;
        }

        public SearchMetricsBuilder status(String status) {
            this.status = status;
            return this;
        }

        public SearchMetricsBuilder resultCount(int resultCount) {
            this.resultCount = resultCount;
            return this;
        }

        public SearchMetricsBuilder errorCode(String errorCode) {
            this.errorCode = errorCode;
            return this;
        }

        public SearchMetricsBuilder proxyIp(String proxyIp) {
            this.proxyIp = proxyIp;
            return this;
        }

        public SearchMetricsBuilder addContext(String key, String value) {
            this.context.put(key, value);
            return this;
        }

        /**
         * 记录日志
         */
        public void log() {
            Duration duration = Duration.between(startTime, Instant.now());

            Map<String, String> fullContext = new HashMap<>(context);
            if (engine != null) fullContext.put(MDC_ENGINE, engine);
            if (keyword != null) fullContext.put(MDC_KEYWORD, keyword);
            if (status != null) fullContext.put(MDC_STATUS, status);
            if (resultCount != null) fullContext.put(MDC_RESULT_COUNT, String.valueOf(resultCount));
            if (errorCode != null) fullContext.put(MDC_ERROR_CODE, errorCode);
            if (proxyIp != null) fullContext.put(MDC_PROXY_IP, proxyIp);
            fullContext.put(MDC_DURATION_MS, String.valueOf(duration.toMillis()));

            logger.withContext(fullContext, () -> {
                String message = buildMessage(duration);

                if ("failure".equals(status) || errorCode != null) {
                    logger.logger.error(message);
                } else if ("retry".equals(status) || "captcha_detected".equals(status)) {
                    logger.logger.warn(message);
                } else {
                    logger.logger.info(message);
                }
            });
        }

        private String buildMessage(Duration duration) {
            StringBuilder sb = new StringBuilder();
            sb.append("搜索操作: ");
            if (engine != null) sb.append("engine=").append(engine).append(", ");
            if (keyword != null) sb.append("keyword=").append(keyword).append(", ");
            if (status != null) sb.append("status=").append(status).append(", ");
            sb.append("duration=").append(duration.toMillis()).append("ms");
            if (resultCount != null) sb.append(", resultCount=").append(resultCount);
            if (errorCode != null) sb.append(", errorCode=").append(errorCode);
            if (proxyIp != null) sb.append(", proxyIp=").append(proxyIp);

            return sb.toString();
        }
    }
}
