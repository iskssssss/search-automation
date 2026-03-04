package com.zhixiaoyuan.search.monitoring.health;

import com.zhixiaoyuan.search.infrastructure.pool.WebDriverPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * WebDriver 池健康检查指标
 * 
 * 功能：
 * - 检查 WebDriver 对象池的状态
 * - 监控活跃实例数、空闲实例数
 * - 当池接近饱和时（活跃数 >= 最大数 * 0.9）报告 DOWN 状态
 * - 集成到 Spring Boot Actuator 的 /actuator/health 端点
 * 
 * 模块：search-monitoring
 * 需求：8.4
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class WebDriverPoolHealthIndicator implements HealthIndicator {
    
    private static final Logger logger = LoggerFactory.getLogger(WebDriverPoolHealthIndicator.class);
    
    /**
     * 池饱和阈值（90%）
     */
    private static final double SATURATION_THRESHOLD = 0.9;
    
    private final WebDriverPool driverPool;
    
    public WebDriverPoolHealthIndicator(WebDriverPool driverPool) {
        this.driverPool = driverPool;
    }
    
    /**
     * 执行健康检查
     * 
     * @return Health 对象，包含状态和详细信息
     */
    @Override
    public Health health() {
        try {
            // 获取池统计信息
            Map<String, Object> stats = driverPool.getPoolStatistics();
            
            int active = (int) stats.get("activeCount");
            int idle = (int) stats.get("idleCount");
            int maxTotalPerKey = (int) stats.get("configMaxTotalPerKey");
            
            // 计算饱和度
            double saturation = maxTotalPerKey > 0 ? (double) active / maxTotalPerKey : 0.0;
            
            // 判断健康状态
            if (saturation >= SATURATION_THRESHOLD) {
                logger.warn("WebDriver 池接近饱和: active={}, max={}, saturation={}", 
                        active, maxTotalPerKey, saturation);
                
                return Health.down()
                        .withDetail("active", active)
                        .withDetail("idle", idle)
                        .withDetail("maxTotalPerKey", maxTotalPerKey)
                        .withDetail("saturation", String.format("%.2f%%", saturation * 100))
                        .withDetail("reason", "WebDriver 池接近饱和")
                        .build();
            }
            
            // 健康状态
            return Health.up()
                    .withDetail("active", active)
                    .withDetail("idle", idle)
                    .withDetail("maxTotalPerKey", maxTotalPerKey)
                    .withDetail("saturation", String.format("%.2f%%", saturation * 100))
                    .withDetail("averageUsageCount", stats.get("averageUsageCount"))
                    .withDetail("averageAgeInSeconds", stats.get("averageAgeInSeconds"))
                    .build();
            
        } catch (Exception e) {
            logger.error("WebDriver 池健康检查失败", e);
            
            return Health.down()
                    .withDetail("reason", "健康检查执行失败")
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
