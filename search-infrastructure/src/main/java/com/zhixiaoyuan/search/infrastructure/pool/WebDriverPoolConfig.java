package com.zhixiaoyuan.search.infrastructure.pool;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * WebDriver 对象池配置类
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Setter
@Getter
@Configuration
@ConfigurationProperties(prefix = "search.automation.webdriver.pool")
public class WebDriverPoolConfig {

    /**
     * 最大使用次数（达到后销毁并创建新实例）
     * 默认值：100
     */
    private int maxUsageCount = 100;

    /**
     * 每个键的最大实例数
     * 默认值：10
     */
    private int maxTotalPerKey = 10;

    /**
     * 每个键的最大空闲实例数
     * 默认值：5
     */
    private int maxIdlePerKey = 5;

    /**
     * 每个键的最小空闲实例数
     * 默认值：2
     */
    private int minIdlePerKey = 2;

    /**
     * 借用时是否测试对象
     * 默认值：true
     */
    private boolean testOnBorrow = true;

    /**
     * 归还时是否测试对象
     * 默认值：true
     */
    private boolean testOnReturn = true;

    /**
     * 空闲时是否测试对象
     * 默认值：false
     */
    private boolean testWhileIdle = false;

    /**
     * 池满时是否阻塞等待
     * 默认值：true
     */
    private boolean blockWhenExhausted = true;

    /**
     * 最大等待时间（毫秒）
     * 默认值：10000（10秒）
     */
    private long maxWaitMillis = 10000;

    /**
     * 空闲对象驱逐线程运行间隔（毫秒）
     * 默认值：60000（1分钟）
     */
    private long timeBetweenEvictionRunsMillis = 60000;

    /**
     * 对象在池中空闲的最小时间（毫秒）
     * 超过此时间的空闲对象将被驱逐
     * 默认值：300000（5分钟）
     */
    private long minEvictableIdleTimeMillis = 300000;

    /**
     * 是否启用预热
     * 默认值：true
     */
    private boolean enableWarmup = true;

    /**
     * 预热实例数量
     * 默认值：2
     */
    private int warmupCount = 2;

    /**
     * 是否启用定期健康检查
     * 默认值：true
     */
    private boolean enableHealthCheck = true;

    /**
     * 健康检查间隔（毫秒）
     * 默认值：300000（5分钟）
     */
    private long healthCheckIntervalMillis = 300000;

    /**
     * 预热配置映射（键：配置优先级）
     * 格式：配置键 -> 预热数量
     * 例如：desktop-chrome -> 3, mobile-chrome -> 2
     */
    private java.util.Map<String, Integer> warmupConfigs = new java.util.HashMap<>();

}
