package com.zhixiaoyuan.search.monitoring.health;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisServerCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * RedisHealthIndicator 单元测试
 * 
 * 测试场景：
 * 1. Redis 连接正常（PING 返回 PONG）
 * 2. Redis 连接正常且返回服务器信息
 * 3. PING 命令返回异常响应
 * 4. Redis 连接失败
 * 5. 获取服务器信息失败（不影响健康状态）
 * 
 * 模块：search-monitoring
 * 需求：8.4
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Redis 健康检查指标测试")
class RedisHealthIndicatorTest {
    
    @Mock
    private RedisTemplate<String, String> redisTemplate;
    
    @Mock
    private RedisConnection redisConnection;
    
    @Mock
    private RedisServerCommands serverCommands;
    
    private RedisHealthIndicator healthIndicator;
    
    @BeforeEach
    void setUp() {
        healthIndicator = new RedisHealthIndicator(redisTemplate);
    }
    
    @Test
    @DisplayName("Redis 连接正常 - 应返回 UP")
    void testHealthy_WhenRedisConnectionSuccessful() {
        // Given: PING 返回 PONG
        when(redisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            when(redisConnection.ping()).thenReturn("PONG");
            return callback.doInRedis(redisConnection);
        });
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
    }
    
    @Test
    @DisplayName("Redis 连接正常且返回服务器信息 - 应返回 UP 并包含详细信息")
    void testHealthy_WithServerInfo() {
        // Given: PING 返回 PONG，且能获取服务器信息
        when(redisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            
            // 模拟 PING 返回 PONG
            when(redisConnection.ping()).thenReturn("PONG");
            
            // 模拟获取服务器信息
            when(redisConnection.serverCommands()).thenReturn(serverCommands);
            Properties properties = new Properties();
            properties.setProperty("redis_version", "7.0.0");
            properties.setProperty("used_memory_human", "1.5M");
            properties.setProperty("connected_clients", "5");
            properties.setProperty("uptime_in_days", "10");
            when(serverCommands.info()).thenReturn(properties);
            
            return callback.doInRedis(redisConnection);
        });
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("version", "7.0.0");
        assertThat(health.getDetails()).containsEntry("usedMemory", "1.5M");
        assertThat(health.getDetails()).containsEntry("connectedClients", "5");
        assertThat(health.getDetails()).containsEntry("uptimeInDays", "10");
    }
    
    @Test
    @DisplayName("PING 返回异常响应 - 应返回 DOWN")
    void testUnhealthy_WhenPingReturnsUnexpectedResponse() {
        // Given: PING 返回非 PONG 响应
        when(redisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            when(redisConnection.ping()).thenReturn("ERROR");
            return callback.doInRedis(redisConnection);
        });
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("reason", "PING 命令返回异常");
        assertThat(health.getDetails()).containsEntry("response", "ERROR");
    }
    
    @Test
    @DisplayName("Redis 连接失败 - 应返回 DOWN")
    void testUnhealthy_WhenRedisConnectionFails() {
        // Given: 执行命令抛出异常
        when(redisTemplate.execute(any(RedisCallback.class)))
                .thenThrow(new RuntimeException("连接超时"));
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("reason", "连接失败或执行命令异常");
        assertThat(health.getDetails()).containsKey("error");
    }
    
    @Test
    @DisplayName("获取服务器信息失败 - 不影响健康状态")
    void testHealthy_WhenServerInfoFails() {
        // Given: PING 成功，但获取服务器信息失败
        when(redisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            
            // PING 成功
            when(redisConnection.ping()).thenReturn("PONG");
            
            // 获取服务器信息失败
            when(redisConnection.serverCommands()).thenThrow(new RuntimeException("权限不足"));
            
            return callback.doInRedis(redisConnection);
        });
        
        // When
        Health health = healthIndicator.health();
        
        // Then: 仍然返回 UP（获取服务器信息失败不影响健康状态）
        assertThat(health.getStatus()).isEqualTo(Status.UP);
    }
    
    @Test
    @DisplayName("PING 返回 null - 应返回 DOWN")
    void testUnhealthy_WhenPingReturnsNull() {
        // Given: PING 返回 null
        when(redisTemplate.execute(any(RedisCallback.class))).thenAnswer(invocation -> {
            RedisCallback<?> callback = invocation.getArgument(0);
            when(redisConnection.ping()).thenReturn(null);
            return callback.doInRedis(redisConnection);
        });
        
        // When
        Health health = healthIndicator.health();
        
        // Then
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("reason", "PING 命令返回异常");
        assertThat(health.getDetails()).containsEntry("response", "null");
    }
}
