package com.zhixiaoyuan.search.infrastructure.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhixiaoyuan.search.common.exception.SearchAutomationException;
import com.zhixiaoyuan.search.domain.model.CacheTypedTuple;
import com.zhixiaoyuan.search.domain.service.CacheService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class RedisCacheService implements CacheService {

    private static final Logger logger =
            LoggerFactory.getLogger(RedisCacheService.class);

    private static final String CACHE_KEY_PREFIX = "search:cache";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisCacheService(
            RedisTemplate<String, String> redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ================== 基础 KV ==================

    @Override
    public <T> void put(String key, T value, Duration ttl) {
        try {
            String fullKey = buildFullKey(key);
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(fullKey, json, ttl);

            logger.debug("缓存已存储: key={}, ttl={}秒",
                    fullKey, ttl.getSeconds());

        } catch (JsonProcessingException e) {
            throw new SearchAutomationException("缓存序列化失败", e);
        }
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> valueType) {
        try {
            String fullKey = buildFullKey(key);
            String json = redisTemplate.opsForValue().get(fullKey);

            if (json == null) {
                return Optional.empty();
            }

            T value = objectMapper.readValue(json, valueType);
            return Optional.of(value);

        } catch (Exception e) {
            logger.error("缓存反序列化失败: key={}", key, e);
            return Optional.empty();
        }
    }

    @Override
    public <T> Optional<List<T>> getList(String key, Class<T> elementType) {
        try {
            String fullKey = buildFullKey(key);
            String json = redisTemplate.opsForValue().get(fullKey);

            if (json == null) {
                return Optional.empty();
            }

            JavaType type = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, elementType);

            List<T> list = objectMapper.readValue(json, type);
            return Optional.of(list);

        } catch (Exception e) {
            logger.error("缓存列表反序列化失败: key={}", key, e);
            return Optional.empty();
        }
    }

    @Override
    public void delete(String key) {
        redisTemplate.delete(buildFullKey(key));
    }

    @Override
    public boolean exists(String key) {
        Boolean exists = redisTemplate.hasKey(buildFullKey(key));
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public void clear() {
        String pattern = CACHE_KEY_PREFIX + ":*";
        Set<String> keys = redisTemplate.keys(pattern);

        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    // ================== ZSet ==================

    @Override
    public <T> void zAdd(String key, T value, double score) {
        try {
            String fullKey = buildFullKey(key);
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForZSet().add(fullKey, json, score);
        } catch (JsonProcessingException e) {
            throw new SearchAutomationException("ZSet 序列化失败", e);
        }
    }

    @Override
    public Long zSize(String key) {
        return redisTemplate.opsForZSet().size(buildFullKey(key));
    }

    @Override
    public Long zRemoveRange(String key, long start, long end) {
        return redisTemplate.opsForZSet()
                .removeRange(buildFullKey(key), start, end);
    }

    @Override
    public <T> Set<CacheTypedTuple<T>> zReverseRangeWithScores(
            String key,
            long start,
            long end,
            Class<T> valueType
    ) {
        try {
            Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet()
                    .reverseRangeWithScores(buildFullKey(key), start, end);

            if (tuples == null) {
                return Set.of();
            }

            return tuples.stream()
                    .map(tuple -> {
                        try {
                            T t = objectMapper.readValue(
                                    tuple.getValue(),
                                    valueType
                            );
                            return new CacheTypedTuple<>(t, tuple.getScore());
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .collect(java.util.stream.Collectors.toSet());

        } catch (Exception e) {
            logger.error("ZSet 读取失败: key={}", key, e);
            return Set.of();
        }
    }

    // ================== Set ==================

    @Override
    public <T> Long sAdd(String key, T... values) {
        try {
            String fullKey = buildFullKey(key);

            String[] jsonValues = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                jsonValues[i] = objectMapper.writeValueAsString(values[i]);
            }

            return redisTemplate.opsForSet().add(fullKey, jsonValues);

        } catch (Exception e) {
            logger.error("Set 添加失败: key={}", key, e);
            return 0L;
        }
    }

    @Override
    public <T> Set<T> sMembers(String key, Class<T> valueType) {
        try {
            Set<String> members =
                    redisTemplate.opsForSet().members(buildFullKey(key));

            if (members == null) {
                return Set.of();
            }

            return members.stream()
                    .map(json -> {
                        try {
                            return objectMapper.readValue(json, valueType);
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .collect(java.util.stream.Collectors.toSet());

        } catch (Exception e) {
            logger.error("Set 读取失败: key={}", key, e);
            return Set.of();
        }
    }

    @Override
    public Long sRemove(String key, Object... values) {
        return redisTemplate.opsForSet()
                .remove(buildFullKey(key), values);
    }

    @Override
    public Long sSize(String key) {
        return redisTemplate.opsForSet()
                .size(buildFullKey(key));
    }

    @Override
    public Long increment(String key) {
        return increment(key, 1);
    }

    @Override
    public Long increment(String key, long delta) {
        return redisTemplate.opsForValue()
                .increment(buildFullKey(key), delta);
    }

    @Override
    public Long deleteByPattern(String pattern) {
        Set<String> keys = redisTemplate.keys(buildFullKey(pattern));
        if (keys != null && !keys.isEmpty()) {
            return redisTemplate.delete(keys);
        }
        return 0L;
    }

    private String buildFullKey(String key) {
        if (key.startsWith(CACHE_KEY_PREFIX + ":")) {
            return key;
        }
        return CACHE_KEY_PREFIX + ":" + key;
    }
}