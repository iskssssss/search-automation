package com.zhixiaoyuan.search.infrastructure.proxy;

import com.zhixiaoyuan.search.domain.service.CacheService;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 代理池配置类
 * 
 * 从配置文件加载代理池配置，并初始化 ProxyPoolManager。
 * 
 * 配置示例（application.yml）：
 * <pre>
 * search:
 *   automation:
 *     proxy:
 *       enabled: true
 *       maxFailureCount: 10
 *       failureRateThreshold: 0.5
 *       rotationStrategy: WEIGHTED
 *       addresses:
 *         - "proxy1.example.com:8080"
 *         - "proxy2.example.com:8080"
 * </pre>
 * 
 * 模块：search-infrastructure
 */
@Setter
@Getter
@Configuration
@ConfigurationProperties(prefix = "search.automation.proxy")
public class ProxyPoolConfig {

    /**
     * 是否启用代理池
     */
    private boolean enabled = false;

    /**
     * 最大失败次数阈值
     */
    private int maxFailureCount = 10;

    /**
     * 失败率阈值（0.0-1.0）
     */
    private double failureRateThreshold = 0.5;

    /**
     * 轮换策略
     */
    private RotationStrategy rotationStrategy = RotationStrategy.ROUND_ROBIN;

    /**
     * 代理地址列表
     */
    private List<String> addresses = new ArrayList<>();

    @Bean
    public ProxyPoolManager proxyPoolManager(CacheService cacheService) {
        ProxyPoolManager manager = new ProxyPoolManager(
                cacheService,
                maxFailureCount,
                failureRateThreshold,
                rotationStrategy
        );

        // 如果启用代理池且配置了代理地址，则添加到池中
        if (enabled && !addresses.isEmpty()) {
            manager.addProxies(addresses);
        }

        return manager;
    }

}
