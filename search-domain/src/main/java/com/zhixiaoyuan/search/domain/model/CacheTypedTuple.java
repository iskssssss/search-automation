package com.zhixiaoyuan.search.domain.model;

import lombok.Getter;

/**
 * @Author 孔胜
 * @Date 2026/3/4 10:08
 * @PackageName com.zhixiaoyuan.search.infrastructure.cache
 * @ClassName CacheTypedTuple
 * @Description
 * @Version 1.0
 */
@Getter
public class CacheTypedTuple<V> {

    public CacheTypedTuple(V value, Double score) {
        this.value = value;
        this.score = score;
    }

    V value;

    Double score;

}