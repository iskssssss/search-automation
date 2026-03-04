package com.zhixiaoyuan.search.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Bean 配置类
 * 
 * <p>功能说明：
 * <ul>
 *   <li>配置 ObjectMapper Bean（JSON 序列化/反序列化）</li>
 *   <li>配置 RedisTemplate Bean（Redis 缓存操作）</li>
 *   <li>配置 RestTemplate Bean（HTTP 客户端，用于 robots.txt 验证）</li>
 * </ul>
 * 
 * <p>需求映射：
 * <ul>
 *   <li>需求 9.1 - 数据序列化为 JSON 格式</li>
 *   <li>需求 11.4 - Redis 缓存服务</li>
 *   <li>需求 12.4 - robots.txt 验证器</li>
 * </ul>
 * 
 * @author zhixiaoyuan
 * @version 1.0
 * @since 2024-01-01
 */
@Configuration
public class BeanConfiguration {
    
    /**
     * 配置 ObjectMapper Bean
     * 
     * <p>需求 9.1：数据序列化与数据交换
     * <ul>
     *   <li>支持 JSON 序列化/反序列化</li>
     *   <li>遵循严格的 JSON 编码规则及 UTF-8 字符集</li>
     *   <li>支持 Java 8 时间类型（Instant, Duration 等）</li>
     *   <li>忽略未知属性，提高兼容性</li>
     *   <li>格式化输出（开发环境）</li>
     * </ul>
     * 
     * <p>配置特性：
     * <ul>
     *   <li>注册 JavaTimeModule 支持 Java 8 时间类型</li>
     *   <li>禁用将日期写为时间戳（使用 ISO-8601 格式）</li>
     *   <li>忽略未知属性（反序列化时）</li>
     *   <li>启用缩进输出（便于调试）</li>
     * </ul>
     * 
     * @return 配置好的 ObjectMapper 实例
     */
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        
        // 注册 Java 8 时间模块（支持 Instant, Duration, LocalDateTime 等）
        mapper.registerModule(new JavaTimeModule());
        
        // 禁用将日期写为时间戳（使用 ISO-8601 格式）
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        
        // 忽略未知属性（提高兼容性，避免反序列化失败）
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        
        // 启用缩进输出（便于调试和日志查看）
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        
        // 忽略 null 值字段（可选，减少 JSON 体积）
        // mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        
        return mapper;
    }
    
    /**
     * 配置 RestTemplate Bean
     * 
     * <p>需求 12.4：robots.txt 验证器
     * <ul>
     *   <li>用于 HTTP 请求（获取 robots.txt 文件）</li>
     *   <li>配置连接超时和读取超时</li>
     *   <li>配置 User-Agent 头</li>
     *   <li>支持重定向跟随</li>
     * </ul>
     * 
     * <p>配置特性：
     * <ul>
     *   <li>连接超时：5 秒</li>
     *   <li>读取超时：10 秒</li>
     *   <li>User-Agent：SearchAutomation/1.0 (合规标识)</li>
     * </ul>
     * 
     * @param builder RestTemplate 构建器
     * @return 配置好的 RestTemplate 实例
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
            // 配置连接超时（5 秒）
            .setConnectTimeout(Duration.ofSeconds(5))
            // 配置读取超时（10 秒）
            .setReadTimeout(Duration.ofSeconds(10))
            // 配置默认 User-Agent（合规标识）
            .defaultHeader("User-Agent", "SearchAutomation/1.0 (+https://github.com/zhixiaoyuan/search-automation)")
            // 构建 RestTemplate
            .build();
    }
}
