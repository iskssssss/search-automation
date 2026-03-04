package com.zhixiaoyuan.search.monitoring.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis 连接健康检查指标
 * 
 * 功能：
 * - 检查 Redis 连接状态
 * - 执行 PING 命令验证连接可用性
 * - 获取 Redis 服务器信息（版本、内存使用等）
 * - 集成到 Spring Boot Actuator 的 /actuator/health 端点
 * 
 * 模块：search-monitoring
 * 需求：8.4
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class RedisHealthIndicator implements HealthIndicator {
    
    private static final Logger logger = LoggerFactory.getLogger(RedisHealthIndicator.class);
    
    private final RedisTemplate<String, String> redisTemplate;
    
    public RedisHealthIndicator(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }
    
    /**
     * 执行健康检查
     * 
     * @return Health 对象，包含状态和详细信息
     */
    @Override
    public Health health() {
        try {
            // 执行 PING 命令并获取服务器信息
            Health.Builder builder = redisTemplate.execute((RedisConnection connection) -> {
                // 执行 PING
                String pong = connection.ping();
                
                if (pong == null || !"PONG".equals(pong)) {
                    logger.warn("Redis PING 命令返回异常: {}", pong);
                    return Health.down()
                            .withDetail("reason", "PING 命令返回异常")
                            .withDetail("response", pong != null ? pong : "null");
                }
                
                // PING 成功，尝试获取服务器信息
                Health.Builder healthBuilder = Health.up();
                
                try {
                    var properties = connection.serverCommands().info();
                    
                    if (properties != null) {
                        // 提取关键信息
                        String version = properties.getProperty("redis_version");
                        String usedMemory = properties.getProperty("used_memory_human");
                        String connectedClients = properties.getProperty("connected_clients");
                        String uptimeInDays = properties.getProperty("uptime_in_days");
                        
                        if (version != null) {
                            healthBuilder.withDetail("version", version);
                        }
                        if (usedMemory != null) {
                            healthBuilder.withDetail("usedMemory", usedMemory);
                        }
                        if (connectedClients != null) {
                            healthBuilder.withDetail("connectedClients", connectedClients);
                        }
                        if (uptimeInDays != null) {
                            healthBuilder.withDetail("uptimeInDays", uptimeInDays);
                        }
                    }
                } catch (Exception e) {
                    // 获取服务器信息失败不影响健康状态
                    logger.debug("获取 Redis 服务器信息失败", e);
                }
                
                return healthBuilder;
            });
            
            return builder.build();
            
        } catch (Exception e) {
            logger.error("Redis 健康检查失败", e);
            
            return Health.down()
                    .withDetail("reason", "连接失败或执行命令异常")
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
