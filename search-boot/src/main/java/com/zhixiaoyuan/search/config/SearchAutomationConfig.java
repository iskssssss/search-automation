package com.zhixiaoyuan.search.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/**
 * Selenium 搜索自动化系统 - 主配置类
 * 
 * <p>功能说明：
 * <ul>
 *   <li>使用 @ConfigurationProperties 绑定 application.yml 中的配置</li>
 *   <li>提供类型安全的配置访问</li>
 *   <li>支持配置验证和默认值</li>
 *   <li>包含所有子系统的配置（WebDriver、缓存、重试、断路器、速率限制、并发）</li>
 * </ul>
 * 
 * <p>配置前缀：search.automation
 * 
 * <p>配置示例：
 * <pre>
 * search:
 *   automation:
 *     webDriver:
 *       poolSize: 10
 *       maxUsageCount: 100
 *     cache:
 *       enabled: true
 *       ttl: 24h
 *     retry:
 *       maxAttempts: 3
 *       backoffMultiplier: 2.0
 * </pre>
 * 
 * @author zhixiaoyuan
 * @version 1.0
 * @since 2024-01-01
 */
@ConfigurationProperties(prefix = "search.automation")
public record SearchAutomationConfig(
    @DefaultValue WebDriverConfig webDriver,
    @DefaultValue CacheConfig cache,
    @DefaultValue RetryConfig retry,
    @DefaultValue CircuitBreakerConfig circuitBreaker,
    @DefaultValue RateLimitConfig rateLimit,
    @DefaultValue ConcurrencyConfig concurrency
) {
    
    /**
     * WebDriver 配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 3.7 - WebDriver 对象池配置</li>
     *   <li>设计特性 1 - 资源复用（软重置机制）</li>
     *   <li>设计特性 3 - 反爬对抗（CDP + Stealth + 僵尸进程清理）</li>
     * </ul>
     */
    public record WebDriverConfig(
        /**
         * 对象池大小（最大实例数）
         * 默认值：10
         */
        @DefaultValue("10") int poolSize,
        
        /**
         * 对象池最小空闲实例数
         * 默认值：2
         */
        @DefaultValue("2") int minIdle,
        
        /**
         * 单个 WebDriver 实例的最大使用次数（软重置阈值）
         * 达到此次数后将销毁实例并创建新实例
         * 默认值：100
         * 
         * 设计特性 1：资源复用 - 软重置机制
         */
        @DefaultValue("100") int maxUsageCount,
        
        /**
         * 默认浏览器类型
         * 可选值：CHROME, FIREFOX, EDGE
         * 默认值：CHROME
         */
        @DefaultValue("CHROME") String browserType,
        
        /**
         * 是否启用无头模式
         * 默认值：true
         */
        @DefaultValue("true") boolean headless,
        
        /**
         * 是否启用 Stealth 模式（反检测）
         * 默认值：true
         * 
         * 设计特性 3：反爬对抗 - CDP + Stealth
         */
        @DefaultValue("true") boolean enableStealth,
        
        /**
         * 是否启用僵尸进程清理
         * 默认值：true
         * 
         * 设计特性 3：反爬对抗 - 僵尸进程清理
         */
        @DefaultValue("true") boolean enableZombieProcessCleaner,
        
        /**
         * 僵尸进程清理间隔（分钟）
         * 默认值：5
         */
        @DefaultValue("5") int zombieCleanupIntervalMinutes,
        
        /**
         * 僵尸进程判定阈值（小时）
         * 运行时间超过此阈值的进程将被清理
         * 默认值：1
         */
        @DefaultValue("1") int zombieThresholdHours,
        
        /**
         * 页面加载超时时间
         * 默认值：30s
         */
        @DefaultValue("30s") Duration pageLoadTimeout,
        
        /**
         * 脚本执行超时时间
         * 默认值：30s
         */
        @DefaultValue("30s") Duration scriptTimeout,
        
        /**
         * 隐式等待超时时间
         * 默认值：10s
         */
        @DefaultValue("10s") Duration implicitWaitTimeout,
        
        /**
         * 代理服务器地址（可选）
         * 格式：host:port
         */
        String proxyServer,
        
        /**
         * 用户数据目录（可选）
         * 用于保留 Cookie 和会话缓存
         */
        String userDataDir
    ) {
        public WebDriverConfig {
            if (poolSize <= 0) {
                throw new IllegalArgumentException("poolSize 必须大于 0");
            }
            if (minIdle < 0 || minIdle > poolSize) {
                throw new IllegalArgumentException("minIdle 必须在 0 到 poolSize 之间");
            }
            if (maxUsageCount <= 0) {
                throw new IllegalArgumentException("maxUsageCount 必须大于 0");
            }
        }
    }
    
    /**
     * 缓存配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 11.4 - Redis 缓存配置</li>
     * </ul>
     */
    public record CacheConfig(
        /**
         * 是否启用缓存
         * 默认值：true
         */
        @DefaultValue("true") boolean enabled,
        
        /**
         * 缓存 TTL（生存时间）
         * 默认值：24h
         */
        @DefaultValue("24h") Duration ttl,
        
        /**
         * Redis 主机地址
         * 默认值：localhost
         */
        @DefaultValue("localhost") String redisHost,
        
        /**
         * Redis 端口
         * 默认值：6379
         */
        @DefaultValue("6379") int redisPort,
        
        /**
         * Redis 密码（可选）
         */
        String redisPassword,
        
        /**
         * Redis 数据库索引
         * 默认值：0
         */
        @DefaultValue("0") int redisDatabase,
        
        /**
         * 缓存键前缀
         * 默认值：search:
         */
        @DefaultValue("search:") String keyPrefix
    ) {
        public CacheConfig {
            if (redisPort <= 0 || redisPort > 65535) {
                throw new IllegalArgumentException("redisPort 必须在 1 到 65535 之间");
            }
            if (redisDatabase < 0) {
                throw new IllegalArgumentException("redisDatabase 必须大于等于 0");
            }
        }
    }
    
    /**
     * 重试配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 4.3 - 指数退避重试策略</li>
     * </ul>
     */
    public record RetryConfig(
        /**
         * 最大重试次数
         * 默认值：3
         */
        @DefaultValue("3") int maxAttempts,
        
        /**
         * 初始退避延迟
         * 默认值：1s
         */
        @DefaultValue("1s") Duration initialBackoff,
        
        /**
         * 退避倍数（指数退避）
         * 默认值：2.0
         */
        @DefaultValue("2.0") double backoffMultiplier,
        
        /**
         * 最大退避延迟
         * 默认值：30s
         */
        @DefaultValue("30s") Duration maxBackoff,
        
        /**
         * 抖动因子（0.0 到 1.0）
         * 用于随机化退避时间，避免雷鸣羊群效应
         * 默认值：0.5
         */
        @DefaultValue("0.5") double jitterFactor,
        
        /**
         * 可重试的异常类型列表
         * 默认值：SearchTimeoutException, WebDriverAcquisitionException
         */
        @DefaultValue({
            "com.zhixiaoyuan.search.common.exception.SearchTimeoutException",
            "com.zhixiaoyuan.search.common.exception.WebDriverAcquisitionException"
        }) List<String> retryableExceptions
    ) {
        public RetryConfig {
            if (maxAttempts <= 0) {
                throw new IllegalArgumentException("maxAttempts 必须大于 0");
            }
            if (backoffMultiplier < 1.0) {
                throw new IllegalArgumentException("backoffMultiplier 必须大于等于 1.0");
            }
            if (jitterFactor < 0.0 || jitterFactor > 1.0) {
                throw new IllegalArgumentException("jitterFactor 必须在 0.0 到 1.0 之间");
            }
        }
    }
    
    /**
     * 断路器配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 4.5 - 断路器模式</li>
     * </ul>
     */
    public record CircuitBreakerConfig(
        /**
         * 失败率阈值（百分比）
         * 超过此阈值将打开断路器
         * 默认值：50
         */
        @DefaultValue("50") int failureRateThreshold,
        
        /**
         * 慢调用率阈值（百分比）
         * 超过此阈值将打开断路器
         * 默认值：50
         */
        @DefaultValue("50") int slowCallRateThreshold,
        
        /**
         * 慢调用时长阈值
         * 超过此时长的调用被视为慢调用
         * 默认值：10s
         */
        @DefaultValue("10s") Duration slowCallDurationThreshold,
        
        /**
         * 滑动窗口大小（请求数）
         * 默认值：100
         */
        @DefaultValue("100") int slidingWindowSize,
        
        /**
         * 最小调用数
         * 只有达到此调用数后才会计算失败率
         * 默认值：10
         */
        @DefaultValue("10") int minimumNumberOfCalls,
        
        /**
         * 半开状态允许的调用数
         * 默认值：5
         */
        @DefaultValue("5") int permittedNumberOfCallsInHalfOpenState,
        
        /**
         * 等待时长（从打开到半开）
         * 默认值：60s
         */
        @DefaultValue("60s") Duration waitDurationInOpenState,
        
        /**
         * 是否自动从打开状态转换到半开状态
         * 默认值：true
         */
        @DefaultValue("true") boolean automaticTransitionFromOpenToHalfOpenEnabled
    ) {
        public CircuitBreakerConfig {
            if (failureRateThreshold <= 0 || failureRateThreshold > 100) {
                throw new IllegalArgumentException("failureRateThreshold 必须在 1 到 100 之间");
            }
            if (slowCallRateThreshold <= 0 || slowCallRateThreshold > 100) {
                throw new IllegalArgumentException("slowCallRateThreshold 必须在 1 到 100 之间");
            }
            if (slidingWindowSize <= 0) {
                throw new IllegalArgumentException("slidingWindowSize 必须大于 0");
            }
            if (minimumNumberOfCalls <= 0) {
                throw new IllegalArgumentException("minimumNumberOfCalls 必须大于 0");
            }
        }
    }
    
    /**
     * 速率限制配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 12.1 - 智能速率限制</li>
     * </ul>
     */
    public record RateLimitConfig(
        /**
         * 是否启用速率限制
         * 默认值：true
         */
        @DefaultValue("true") boolean enabled,
        
        /**
         * 默认每秒请求数限制
         * 默认值：1
         */
        @DefaultValue("1") int defaultRequestsPerSecond,
        
        /**
         * 限制刷新周期
         * 默认值：1s
         */
        @DefaultValue("1s") Duration limitRefreshPeriod,
        
        /**
         * 超时等待时长
         * 超过此时长将抛出异常
         * 默认值：5s
         */
        @DefaultValue("5s") Duration timeoutDuration,
        
        /**
         * 按搜索引擎的独立速率限制配置
         * 格式：引擎名称 -> 每秒请求数
         * 示例：
         *   google: 2
         *   bing: 3
         *   baidu: 1
         */
        @DefaultValue({}) java.util.Map<String, Integer> engineLimits
    ) {
        public RateLimitConfig {
            if (defaultRequestsPerSecond <= 0) {
                throw new IllegalArgumentException("defaultRequestsPerSecond 必须大于 0");
            }
        }
    }
    
    /**
     * 并发配置
     * 
     * <p>需求映射：
     * <ul>
     *   <li>需求 10.4 - 并发执行支持</li>
     * </ul>
     */
    public record ConcurrencyConfig(
        /**
         * 核心线程数
         * 默认值：5
         */
        @DefaultValue("5") int corePoolSize,
        
        /**
         * 最大线程数
         * 默认值：20
         */
        @DefaultValue("20") int maxPoolSize,
        
        /**
         * 队列容量
         * 默认值：100
         */
        @DefaultValue("100") int queueCapacity,
        
        /**
         * 线程空闲时间
         * 默认值：60s
         */
        @DefaultValue("60s") Duration keepAliveTime,
        
        /**
         * 线程名称前缀
         * 默认值：search-executor-
         */
        @DefaultValue("search-executor-") String threadNamePrefix,
        
        /**
         * 最大并发搜索数
         * 默认值：10
         */
        @DefaultValue("10") int maxConcurrentSearches,
        
        /**
         * 任务执行超时时间
         * 默认值：60s
         */
        @DefaultValue("60s") Duration taskTimeout
    ) {
        public ConcurrencyConfig {
            if (corePoolSize <= 0) {
                throw new IllegalArgumentException("corePoolSize 必须大于 0");
            }
            if (maxPoolSize < corePoolSize) {
                throw new IllegalArgumentException("maxPoolSize 必须大于等于 corePoolSize");
            }
            if (queueCapacity < 0) {
                throw new IllegalArgumentException("queueCapacity 必须大于等于 0");
            }
            if (maxConcurrentSearches <= 0) {
                throw new IllegalArgumentException("maxConcurrentSearches 必须大于 0");
            }
        }
    }
}
