package com.zhixiaoyuan.search.infrastructure.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * RedisCacheService 单元测试
 * 
 * 测试内容：
 * - 缓存存储和获取
 * - 缓存删除
 * - 缓存存在性检查
 * - 缓存清空
 * - TTL 管理
 * - 序列化/反序列化
 * 
 * 模块：search-infrastructure
 * 需求：11.4
 */
@ExtendWith(MockitoExtension.class)
class RedisCacheServiceTest {
    
    @Mock
    private RedisTemplate<String, String> redisTemplate;
    
    @Mock
    private ValueOperations<String, String> valueOperations;
    
    private RedisCacheService cacheService;
    private ObjectMapper objectMapper;
    
    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        
        cacheService = new RedisCacheService(redisTemplate, objectMapper);
    }
    
    @Test
    void testPut_shouldStoreValueWithTTL() {
        // Given
        String key = "test:key";
        String value = "test-value";
        Duration ttl = Duration.ofMinutes(10);
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        
        // When
        cacheService.put(key, value, ttl);
        
        // Then
        verify(valueOperations).set(
            eq("search:cache:test:key"),
            eq("test-value"),
            eq(ttl)
        );
    }
    
    @Test
    void testPut_shouldSerializeComplexObject() {
        // Given
        String key = "test:object";
        TestObject obj = new TestObject("name", 123);
        Duration ttl = Duration.ofHours(1);
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        
        // When
        cacheService.put(key, obj, ttl);
        
        // Then
        verify(valueOperations).set(
            eq("search:cache:test:object"),
            eq(obj.toString()),
            eq(ttl)
        );
    }
    
    @Test
    void testGet_shouldReturnValueWhenExists() {
        // Given
        String key = "test:key";
        String jsonValue = "\"test-value\"";
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("search:cache:test:key")).thenReturn(jsonValue);
        
        // When
        Optional<String> result = cacheService.get(key, String.class);
        
        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo("\"test-value\"");
    }
    
    @Test
    void testGet_shouldReturnEmptyWhenNotExists() {
        // Given
        String key = "test:key";
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("search:cache:test:key")).thenReturn(null);
        
        // When
        Optional<String> result = cacheService.get(key, String.class);
        
        // Then
        assertThat(result).isEmpty();
    }
    
    @Test
    void testGet_shouldDeserializeComplexObject() {
        // Given
        String key = "test:object";
        String jsonValue = "{\"name\":\"test\",\"value\":456}";
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("search:cache:test:object")).thenReturn(jsonValue);
        
        // When
        Optional<TestObject> result = cacheService.get(key, TestObject.class);
        
        // Then
        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("test");
        assertThat(result.get().value()).isEqualTo(456);
    }
    
    @Test
    void testGet_shouldReturnEmptyWhenDeserializationFails() {
        // Given
        String key = "test:key";
        String invalidJson = "invalid-json"; // 不是有效的 JSON 对象
        
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("search:cache:test:key")).thenReturn(invalidJson);
        
        // When - 尝试反序列化为 TestObject（会失败）
        Optional<TestObject> result = cacheService.get(key, TestObject.class);
        
        // Then
        assertThat(result).isEmpty();
    }
    
    @Test
    void testDelete_shouldDeleteKey() {
        // Given
        String key = "test:key";
        when(redisTemplate.delete("search:cache:test:key")).thenReturn(true);
        
        // When
        cacheService.delete(key);
        
        // Then
        verify(redisTemplate).delete("search:cache:test:key");
    }
    
    @Test
    void testExists_shouldReturnTrueWhenKeyExists() {
        // Given
        String key = "test:key";
        when(redisTemplate.hasKey("search:cache:test:key")).thenReturn(true);
        
        // When
        boolean exists = cacheService.exists(key);
        
        // Then
        assertThat(exists).isTrue();
    }
    
    @Test
    void testExists_shouldReturnFalseWhenKeyNotExists() {
        // Given
        String key = "test:key";
        when(redisTemplate.hasKey("search:cache:test:key")).thenReturn(false);
        
        // When
        boolean exists = cacheService.exists(key);
        
        // Then
        assertThat(exists).isFalse();
    }
    
    @Test
    void testClear_shouldDeleteAllCacheKeys() {
        // Given
        Set<String> keys = Set.of(
            "search:cache:key1",
            "search:cache:key2",
            "search:cache:key3"
        );
        when(redisTemplate.keys("search:cache:*")).thenReturn(keys);
        when(redisTemplate.delete(keys)).thenReturn(3L);
        
        // When
        cacheService.clear();
        
        // Then
        verify(redisTemplate).keys("search:cache:*");
        verify(redisTemplate).delete(keys);
    }
    
    @Test
    void testClear_shouldHandleEmptyCache() {
        // Given
        when(redisTemplate.keys("search:cache:*")).thenReturn(Set.of());
        
        // When
        cacheService.clear();
        
        // Then
        verify(redisTemplate).keys("search:cache:*");
        verify(redisTemplate, never()).delete(anySet());
    }
    
    @Test
    void testGenerateKey_shouldCombinePartsWithColon() {
        // When
        String key = cacheService.generateKey("prefix", "part1", "part2", "part3");
        
        // Then
        assertThat(key).isEqualTo("prefix:part1:part2:part3");
    }
    
    /**
     * 测试用对象
     */
    record TestObject(String name, int value) {}
}
