package com.zhixiaoyuan.search.infrastructure.cache;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 配置类
 * 
 * 功能：
 * - 配置 RedisTemplate
 * - 配置序列化器（String 序列化器）
 * - 配置 ObjectMapper（用于 JSON 序列化）
 * 
 * 模块：search-infrastructure
 * 需求：11.4
 */
@Configuration
@ConditionalOnProperty(
    prefix = "search.automation.cache",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class RedisConfig {

    /**
     * 配置 RedisTemplate
     * <p>
     * 使用 GenericJackson2JsonRedisSerializer 进行值的序列化
     * 这样可以保留类型信息，正确反序列化复杂对象
     */
    @Bean
    public RedisTemplate<String, String> redisTemplate(
            RedisConnectionFactory connectionFactory
    ) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        StringRedisSerializer stringSerializer = new StringRedisSerializer();

        // Key 使用 String
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // Value 也使用 String（纯 JSON）
        template.setValueSerializer(stringSerializer);
        template.setHashValueSerializer(stringSerializer);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * 配置 ObjectMapper（用于 JSON 序列化）
     * <p>
     * 注意：如果应用中已经有 ObjectMapper Bean，此 Bean 不会被创建
     */
    @Bean
    @ConditionalOnProperty(
            prefix = "search.automation.cache",
            name = "create-object-mapper",
            havingValue = "true",
            matchIfMissing = false
    )
    public ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();

        // Java 8 时间支持
        mapper.registerModule(new JavaTimeModule());

        // 使用 ISO 时间格式
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // 忽略未知字段（增强版本兼容性）
        mapper.configure(
                DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                false
        );

        return mapper;
    }
}
