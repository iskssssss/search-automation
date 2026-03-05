package com.zhixiaoyuan.search.infrastructure.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.StringLength;
import net.jqwik.api.lifecycle.AfterTry;
import net.jqwik.api.lifecycle.BeforeTry;
import org.junit.jupiter.api.Tag;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 属性测试 35: 缓存命中和一致性
 * 
 * 验证需求: 11.4
 * 
 * 测试目标：
 * - 验证相同查询在 TTL 内返回缓存结果
 * - 验证缓存结果与首次执行结果一致
 * - 验证 TTL 过期后缓存失效
 * - 验证并发访问时缓存一致性
 * - 验证缓存键生成的唯一性
 * 
 * 注意：此测试需要 Docker 环境。如果 Docker 不可用，测试将被跳过。
 * 
 * 运行要求：
 * - Docker Desktop 或 Docker Engine 必须正在运行
 * - 或者，可以配置环境变量指向远程 Redis 实例
 * 
 * 模块：search-infrastructure
 */
@Tag("property-test")
@Tag("integration-test")
@Tag("requires-docker")
class CacheHitAndConsistencyPropertyTest {

    private static GenericContainer<?> redisContainer;
    private RedisCacheService cacheService;
    private RedisTemplate<String, String> redisTemplate;
    private LettuceConnectionFactory connectionFactory;

    @BeforeTry
    void setUp() {
        // 检查 Docker 是否可用
        boolean dockerAvailable = isDockerAvailable();
        assumeTrue(dockerAvailable,
                """
                        Docker 不可用。请启动 Docker Desktop 或 Docker Engine 后再运行此测试。\
                        
                        提示：macOS 用户请确保 Docker Desktop 正在运行。\
                        
                        或者，设置环境变量 REDIS_HOST 和 REDIS_PORT 指向外部 Redis 实例。""");

        // 配置 Testcontainers 以避免 Ryuk 容器问题
        System.setProperty("testcontainers.ryuk.disabled", "true");

        // 启动 Redis 容器（如果尚未启动）
        if (redisContainer == null || !redisContainer.isRunning()) {
            redisContainer = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
                    .withExposedPorts(6379)
                    .withReuse(false);  // 禁用重用以避免 Ryuk 问题
            redisContainer.start();
        }

        // 配置 Redis 连接
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(redisContainer.getHost());
        config.setPort(redisContainer.getMappedPort(6379));

        connectionFactory = new LettuceConnectionFactory(config);
        connectionFactory.afterPropertiesSet();

        // 配置 RedisTemplate
        redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(connectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new StringRedisSerializer());
        redisTemplate.setHashKeySerializer(new StringRedisSerializer());
        redisTemplate.setHashValueSerializer(new StringRedisSerializer());
        redisTemplate.afterPropertiesSet();

        // 创建 ObjectMapper
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        // 创建缓存服务
        cacheService = new RedisCacheService(redisTemplate, objectMapper);
    }

    @AfterTry
    void tearDown() {
        // 清空缓存
        if (cacheService != null) {
            try {
                cacheService.clear();
            } catch (Exception e) {
                // 忽略清理错误
            }
        }

        // 关闭连接
        if (connectionFactory != null) {
            try {
                connectionFactory.destroy();
            } catch (Exception e) {
                // 忽略关闭错误
            }
        }
    }

    /**
     * 检查 Docker 是否可用
     */
    private boolean isDockerAvailable() {
        try {
            DockerClientFactory.instance().client();
            return true;
        } catch (Exception e) {
            System.err.println("Docker 不可用: " + e.getMessage());
            System.err.println("跳过需要 Docker 的测试。");
            System.err.println("提示：请启动 Docker Desktop (macOS) 或 Docker Engine (Linux)");
            return false;
        }
    }

    /**
     * 属性 35.1: 相同查询在 TTL 内返回缓存结果
     * 
     * 对于任意的键和值：
     * 1. 首次存储值到缓存
     * 2. 在 TTL 内多次获取
     * 3. 验证每次都能命中缓存
     * 4. 验证返回的值与首次存储的值一致
     */
    @Property(tries = 100)
    void sameQueryReturnsCachedResultWithinTTL(
            @ForAll @StringLength(min = 5, max = 50) String key,
            @ForAll @StringLength(min = 10, max = 100) String value,
            @ForAll @IntRange(min = 2, max = 10) int retrievalCount
    ) {
        // Given
        Duration ttl = Duration.ofMinutes(5);
        String cacheKey = "test:" + key;

        // When - 首次存储
        cacheService.put(cacheKey, value, ttl);

        // Then - 多次获取，验证缓存命中
        for (int i = 0; i < retrievalCount; i++) {
            Optional<String> cachedValue = cacheService.get(cacheKey, String.class);

            assertThat(cachedValue)
                    .as("第 %d 次获取应该命中缓存", i + 1)
                    .isPresent();

            assertThat(cachedValue.get())
                    .as("第 %d 次获取的值应该与首次存储的值一致", i + 1)
                    .isEqualTo(value);
        }

        // 验证缓存键存在
        assertThat(cacheService.exists(cacheKey))
                .as("缓存键应该存在")
                .isTrue();
    }

    /**
     * 属性 35.2: 缓存结果与首次执行结果一致（复杂对象）
     * 
     * 对于任意的复杂对象：
     * 1. 存储对象到缓存
     * 2. 获取缓存的对象
     * 3. 验证对象的所有字段都一致
     */
    @Property(tries = 100)
    void cachedComplexObjectIsConsistentWithOriginal(
            @ForAll("searchResults") SearchResultData originalResult
    ) {
        // Given
        String cacheKey = "result:" + originalResult.id();
        Duration ttl = Duration.ofHours(1);

        // When - 存储对象
        cacheService.put(cacheKey, originalResult, ttl);

        // Then - 获取并验证
        Optional<SearchResultData> cachedResult = cacheService.get(cacheKey, SearchResultData.class);

        assertThat(cachedResult)
                .as("缓存应该命中")
                .isPresent();

        SearchResultData retrieved = cachedResult.get();

        // 验证所有字段一致
        assertThat(retrieved.id())
                .as("ID 应该一致")
                .isEqualTo(originalResult.id());

        assertThat(retrieved.title())
                .as("标题应该一致")
                .isEqualTo(originalResult.title());

        assertThat(retrieved.url())
                .as("URL 应该一致")
                .isEqualTo(originalResult.url());

        assertThat(retrieved.description())
                .as("描述应该一致")
                .isEqualTo(originalResult.description());

        assertThat(retrieved.position())
                .as("位置应该一致")
                .isEqualTo(originalResult.position());

        assertThat(retrieved.timestamp())
                .as("时间戳应该一致")
                .isEqualTo(originalResult.timestamp());
    }

    /**
     * 属性 35.3: TTL 过期后缓存失效
     * 
     * 对于任意的短 TTL：
     * 1. 存储值到缓存
     * 2. 等待 TTL 过期
     * 3. 验证缓存已失效
     */
    @Property(tries = 30)
    void cacheExpiresAfterTTL(
            @ForAll @StringLength(min = 5, max = 20) String key,
            @ForAll @StringLength(min = 10, max = 50) String value,
            @ForAll @IntRange(min = 1, max = 3) int ttlSeconds
    ) throws InterruptedException {
        // Given
        String cacheKey = "expiry:" + key;
        Duration ttl = Duration.ofSeconds(ttlSeconds);

        // When - 存储值
        cacheService.put(cacheKey, value, ttl);

        // 验证立即可以获取
        assertThat(cacheService.get(cacheKey, String.class))
                .as("存储后应该立即可以获取")
                .isPresent();

        // 等待 TTL 过期（加一点缓冲时间）
        Thread.sleep((ttlSeconds + 1) * 1000L);

        // Then - 验证缓存已失效
        Optional<String> expiredValue = cacheService.get(cacheKey, String.class);

        assertThat(expiredValue)
                .as("TTL 过期后缓存应该失效")
                .isEmpty();

        assertThat(cacheService.exists(cacheKey))
                .as("TTL 过期后缓存键应该不存在")
                .isFalse();
    }

    /**
     * 属性 35.4: 并发访问时缓存一致性
     * 
     * 对于任意数量的并发线程：
     * 1. 首次存储值到缓存
     * 2. 多个线程同时读取缓存
     * 3. 验证所有线程都读取到相同的值
     * 4. 验证没有并发异常
     */
    @Property(tries = 30)
    void cacheIsConsistentUnderConcurrentAccess(
            @ForAll @StringLength(min = 5, max = 20) String key,
            @ForAll @StringLength(min = 10, max = 50) String value,
            @ForAll @IntRange(min = 2, max = 10) int threadCount,
            @ForAll @IntRange(min = 5, max = 20) int readsPerThread
    ) throws InterruptedException {
        // Given
        String cacheKey = "concurrent:" + key;
        Duration ttl = Duration.ofMinutes(10);

        // 首次存储
        cacheService.put(cacheKey, value, ttl);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger mismatchCount = new AtomicInteger(0);
        List<String> retrievedValues = new ArrayList<>();

        try {
            // When - 多个线程并发读取
            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        startLatch.await();

                        for (int j = 0; j < readsPerThread; j++) {
                            Optional<String> cachedValue = cacheService.get(cacheKey, String.class);

                            if (cachedValue.isPresent()) {
                                synchronized (retrievedValues) {
                                    retrievedValues.add(cachedValue.get());
                                }

                                if (cachedValue.get().equals(value)) {
                                    successCount.incrementAndGet();
                                } else {
                                    mismatchCount.incrementAndGet();
                                }
                            }
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            // 启动所有线程
            startLatch.countDown();

            // 等待所有线程完成
            boolean completed = doneLatch.await(30, TimeUnit.SECONDS);

            // Then - 验证结果
            assertThat(completed)
                    .as("所有线程应该在超时前完成")
                    .isTrue();

            assertThat(mismatchCount.get())
                    .as("不应该有值不匹配的情况")
                    .isEqualTo(0);

            assertThat(successCount.get())
                    .as("所有读取都应该成功且值一致")
                    .isEqualTo(threadCount * readsPerThread);

            // 验证所有读取的值都相同
            assertThat(retrievedValues)
                    .as("所有线程读取的值应该一致")
                    .allMatch(v -> v.equals(value));

        } finally {
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    /**
     * 属性 35.5: 缓存键生成的唯一性
     * 
     * 对于不同的键组成部分：
     * 1. 生成缓存键
     * 2. 验证不同的输入生成不同的键
     * 3. 验证相同的输入生成相同的键
     */
    @Property(tries = 100)
    void cacheKeyGenerationIsUnique(
            @ForAll @StringLength(min = 3, max = 20) String prefix,
            @ForAll @StringLength(min = 3, max = 20) String part1,
            @ForAll @StringLength(min = 3, max = 20) String part2
    ) {
        // When - 生成缓存键
        String key1 = cacheService.generateKey(prefix, part1, part2);
        String key2 = cacheService.generateKey(prefix, part1, part2);
        String key3 = cacheService.generateKey(prefix, part2, part1);  // 顺序不同

        // Then - 验证相同输入生成相同键
        assertThat(key1)
                .as("相同输入应该生成相同的键")
                .isEqualTo(key2);

        // 验证不同输入生成不同键（如果 part1 != part2）
        if (!part1.equals(part2)) {
            assertThat(key1)
                    .as("不同顺序的输入应该生成不同的键")
                    .isNotEqualTo(key3);
        }

        // 验证键的格式正确
        assertThat(key1)
                .as("键应该包含前缀")
                .startsWith(prefix + ":");

        assertThat(key1)
                .as("键应该包含所有部分")
                .contains(part1)
                .contains(part2);
    }

    /**
     * 属性 35.6: 更新缓存值的一致性
     * 
     * 对于任意的键和多个值：
     * 1. 存储初始值
     * 2. 更新为新值
     * 3. 验证获取到的是最新值
     */
    @Property(tries = 50)
    void cacheUpdateIsConsistent(
            @ForAll @StringLength(min = 5, max = 20) String key,
            @ForAll @StringLength(min = 10, max = 50) String initialValue,
            @ForAll @StringLength(min = 10, max = 50) String updatedValue
    ) {
        // Given
        String cacheKey = "update:" + key;
        Duration ttl = Duration.ofMinutes(5);

        // When - 存储初始值
        cacheService.put(cacheKey, initialValue, ttl);

        Optional<String> firstRead = cacheService.get(cacheKey, String.class);
        assertThat(firstRead)
                .isPresent()
                .hasValue(initialValue);

        // 更新为新值
        cacheService.put(cacheKey, updatedValue, ttl);

        // Then - 验证获取到最新值
        Optional<String> secondRead = cacheService.get(cacheKey, String.class);

        assertThat(secondRead)
                .as("更新后应该能获取到新值")
                .isPresent()
                .hasValue(updatedValue);

        // 只有当两个值不同时才验证它们不相等
        if (!initialValue.equals(updatedValue)) {
            assertThat(secondRead.get())
                    .as("新值不应该等于旧值")
                    .isNotEqualTo(initialValue);
        }
    }

    /**
     * 属性 35.7: 删除缓存后无法获取
     * 
     * 对于任意的键和值：
     * 1. 存储值到缓存
     * 2. 删除缓存
     * 3. 验证无法再获取到值
     */
    @Property(tries = 50)
    void deletedCacheCannotBeRetrieved(
            @ForAll @StringLength(min = 5, max = 20) String key,
            @ForAll @StringLength(min = 10, max = 50) String value
    ) {
        // Given
        String cacheKey = "delete:" + key;
        Duration ttl = Duration.ofMinutes(5);

        // When - 存储并验证存在
        cacheService.put(cacheKey, value, ttl);
        assertThat(cacheService.exists(cacheKey)).isTrue();

        // 删除缓存
        cacheService.delete(cacheKey);

        // Then - 验证无法获取
        Optional<String> deletedValue = cacheService.get(cacheKey, String.class);

        assertThat(deletedValue)
                .as("删除后应该无法获取到值")
                .isEmpty();

        assertThat(cacheService.exists(cacheKey))
                .as("删除后缓存键应该不存在")
                .isFalse();
    }

    /**
     * 生成随机的 SearchResultData 对象
     */
    @Provide
    Arbitrary<SearchResultData> searchResults() {
        Arbitrary<String> ids = Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(10)
                .ofMaxLength(20);

        Arbitrary<String> titles = Arbitraries.strings()
                .withCharRange('A', 'z')
                .ofMinLength(10)
                .ofMaxLength(100);

        Arbitrary<String> urls = Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(20)
                .ofMaxLength(100)
                .map(s -> "https://example.com/" + s);

        Arbitrary<String> descriptions = Arbitraries.strings()
                .withCharRange('A', 'z')
                .ofMinLength(50)
                .ofMaxLength(200);

        Arbitrary<Integer> positions = Arbitraries.integers().between(1, 100);

        Arbitrary<Instant> timestamps = Arbitraries.longs()
                .between(1600000000L, 1700000000L)
                .map(Instant::ofEpochSecond);

        return Combinators.combine(ids, titles, urls, descriptions, positions, timestamps)
                .as(SearchResultData::new);
    }

    /**
     * 测试用的搜索结果数据对象
     */
    record SearchResultData(
            String id,
            String title,
            String url,
            String description,
            Integer position,
            Instant timestamp
    ) {
    }
}
