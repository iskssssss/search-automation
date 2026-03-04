package com.zhixiaoyuan.search.domain.service;

import com.zhixiaoyuan.search.domain.model.CacheTypedTuple;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 缓存服务接口
 *
 * 设计原则：
 * - 类型安全（无 Object）
 * - 显式泛型
 * - 不暴露基础设施细节
 */
public interface CacheService {

    // ================== 基础 KV ==================

    <T> void put(String key, T value, Duration ttl);

    <T> Optional<T> get(String key, Class<T> valueType);

    <T> Optional<List<T>> getList(String key, Class<T> elementType);

    void delete(String key);

    boolean exists(String key);

    void clear();

    default String generateKey(String prefix, String... parts) {
        return prefix + ":" + String.join(":", parts);
    }

    // ================== 有序集合 ==================

    <T> void zAdd(String key, T value, double score);

    Long zSize(String key);

    Long zRemoveRange(String key, long start, long end);

    <V> Set<CacheTypedTuple<V>> zReverseRangeWithScores(
            String key,
            long start,
            long end,
            Class<V> valueType
    );

    // ================== 普通集合 ==================

    <T> Long sAdd(String key, T... values);

    <T> Set<T> sMembers(String key, Class<T> valueType);

    <T> Long sRemove(String key, T... values);

    Long sSize(String key);

    // ================== 计数器 ==================

    Long increment(String key);

    Long increment(String key, long delta);

    // ================== 批量操作 ==================

    Long deleteByPattern(String pattern);
}