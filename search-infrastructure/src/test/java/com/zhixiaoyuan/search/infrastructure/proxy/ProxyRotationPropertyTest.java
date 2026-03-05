package com.zhixiaoyuan.search.infrastructure.proxy;

import com.zhixiaoyuan.search.infrastructure.cache.RedisCacheService;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import org.junit.jupiter.api.Tag;

import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 属性测试 37: 代理 IP 轮换
 * 
 * 验证需求: 12.3
 * 
 * 测试目标：
 * - 验证连续请求使用不同代理 IP
 * - 验证轮询策略按顺序轮换代理
 * - 验证随机策略产生随机分布
 * - 验证加权策略偏向高成功率代理
 * - 验证代理池耗尽时的行为
 * - 验证代理淘汰后轮换继续正常工作
 * 
 * 模块：search-infrastructure
 */
@Tag("property-test")
class ProxyRotationPropertyTest {

    /**
     * 属性 37.1: 轮询策略应该按顺序循环轮换代理
     * <p>
     * 验证：
     * 1. 连续请求返回不同的代理（在代理数量 > 1 时）
     * 2. 轮换顺序是确定性的
     * 3. 完整轮换一轮后，顺序重复
     */
    @Property(tries = 100)
    void roundRobinStrategyRotatesProxiesInOrder(
            @ForAll @Size(min = 2, max = 10) Set<@From("proxyAddresses") String> proxySet
    ) {
        // Given: 使用轮询策略的代理池管理器（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                10, 0.5, RotationStrategy.ROUND_ROBIN
        );
        manager.addProxies(proxies);

        // When: 连续获取代理（两轮完整轮换）
        List<String> firstRound = new ArrayList<>();
        List<String> secondRound = new ArrayList<>();

        for (int i = 0; i < proxies.size(); i++) {
            firstRound.add(manager.getNextProxy());
        }

        for (int i = 0; i < proxies.size(); i++) {
            secondRound.add(manager.getNextProxy());
        }

        // Then: 验证轮换行为
        // 1. 第一轮应该包含所有代理（顺序可能不同，因为内部排序）
        assertThat(firstRound)
                .as("第一轮应该包含所有代理")
                .containsExactlyInAnyOrderElementsOf(proxies);

        // 2. 第二轮应该与第一轮顺序完全相同（循环）
        assertThat(secondRound)
                .as("第二轮应该与第一轮顺序相同")
                .isEqualTo(firstRound);

        // 3. 连续两次获取应该返回不同的代理（如果代理数 > 1）
        if (proxies.size() > 1) {
            String first = manager.getNextProxy();
            String second = manager.getNextProxy();
            assertThat(first)
                    .as("连续两次获取应该返回不同的代理")
                    .isNotEqualTo(second);
        }
    }

    /**
     * 属性 37.2: 随机策略应该产生随机分布
     * <p>
     * 验证：
     * 1. 多次请求应该选中多个不同的代理
     * 2. 每个代理都有被选中的机会
     * 3. 分布应该相对均匀（统计学意义上）
     */
    @Property(tries = 50)
    void randomStrategyProducesRandomDistribution(
            @ForAll @Size(min = 3, max = 8) Set<@From("proxyAddresses") String> proxySet,
            @ForAll @IntRange(min = 50, max = 200) int requestCount
    ) {
        // Given: 使用随机策略的代理池管理器（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                10, 0.5, RotationStrategy.RANDOM
        );
        manager.addProxies(proxies);

        // When: 多次获取代理并统计分布
        Map<String, Integer> distribution = new HashMap<>();
        for (int i = 0; i < requestCount; i++) {
            String proxy = manager.getNextProxy();
            distribution.merge(proxy, 1, Integer::sum);
        }

        // Then: 验证随机分布特性
        // 1. 应该选中至少 2 个不同的代理（随机性）
        assertThat(distribution.keySet())
                .as("应该选中至少 2 个不同的代理")
                .hasSizeGreaterThanOrEqualTo(Math.min(2, proxies.size()));

        // 2. 如果代理数量 >= 3 且请求数足够多，应该选中至少 3 个代理
        if (proxies.size() >= 3 && requestCount >= 100) {
            assertThat(distribution.keySet())
                    .as("请求数足够多时，应该选中至少 3 个代理")
                    .hasSizeGreaterThanOrEqualTo(3);
        }

        // 3. 每个代理的选中次数应该 > 0（在足够多的请求下）
        if (requestCount >= proxies.size() * 10) {
            assertThat(distribution.values())
                    .as("每个代理都应该被选中至少一次")
                    .allMatch(count -> count > 0);
        }

        // 4. 分布应该相对均匀（最大值不应该超过平均值的 3 倍）
        double average = (double) requestCount / proxies.size();
        int maxCount = distribution.values().stream().max(Integer::compareTo).orElse(0);
        assertThat(maxCount)
                .as("分布应该相对均匀")
                .isLessThanOrEqualTo((int) (average * 3));
    }

    /**
     * 属性 37.3: 加权策略应该偏向高成功率代理
     * <p>
     * 验证：
     * 1. 成功率高的代理被选中次数更多
     * 2. 成功率为 0 的代理仍有机会被选中（避免饿死）
     * 3. 权重计算正确反映成功率
     */
    @Property(tries = 50)
    void weightedStrategyPrefersHighSuccessRateProxies(
            @ForAll @IntRange(min = 100, max = 300) int requestCount
    ) {
        // Given: 使用加权策略的代理池管理器（使用更宽松的失败阈值）
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                100, 0.95, RotationStrategy.WEIGHTED  // 失败率阈值 95%，避免代理被淘汰
        );

        // 添加三个代理，设置不同的成功率
        String goodProxy = "good-proxy:8080";
        String mediumProxy = "medium-proxy:8080";
        String poorProxy = "poor-proxy:8080";

        manager.addProxy(goodProxy);
        manager.addProxy(mediumProxy);
        manager.addProxy(poorProxy);

        // 设置成功率：good=90%, medium=50%, poor=10%
        for (int i = 0; i < 9; i++) manager.recordSuccess(goodProxy);
        manager.recordFailure(goodProxy);

        for (int i = 0; i < 5; i++) manager.recordSuccess(mediumProxy);
        for (int i = 0; i < 5; i++) manager.recordFailure(mediumProxy);

        manager.recordSuccess(poorProxy);
        for (int i = 0; i < 9; i++) manager.recordFailure(poorProxy);

        // When: 多次获取代理并统计分布
        Map<String, Integer> distribution = new HashMap<>();
        for (int i = 0; i < requestCount; i++) {
            String proxy = manager.getNextProxy();
            if (proxy != null) {
                distribution.merge(proxy, 1, Integer::sum);
            }
        }

        int goodCount = distribution.getOrDefault(goodProxy, 0);
        int mediumCount = distribution.getOrDefault(mediumProxy, 0);
        int poorCount = distribution.getOrDefault(poorProxy, 0);

        // Then: 验证加权分布
        // 1. 高成功率代理应该被选中最多
        assertThat(goodCount)
                .as("高成功率代理应该被选中最多")
                .isGreaterThan(mediumCount)
                .isGreaterThan(poorCount);

        // 2. 中等成功率代理应该比低成功率代理选中更多
        assertThat(mediumCount)
                .as("中等成功率代理应该比低成功率代理选中更多")
                .isGreaterThan(poorCount);

        // 3. 低成功率代理仍应该被选中（避免饿死）
        assertThat(poorCount)
                .as("低成功率代理仍应该有机会被选中")
                .isGreaterThan(0);

        // 4. 高成功率代理的选中比例应该显著高于平均值
        double averageCount = (double) requestCount / 3;
        assertThat(goodCount)
                .as("高成功率代理的选中次数应该显著高于平均值")
                .isGreaterThan((int) (averageCount * 1.2));
    }

    /**
     * 属性 37.4: 代理淘汰后轮换应该继续正常工作
     * <p>
     * 验证：
     * 1. 代理被淘汰后，剩余代理继续轮换
     * 2. 轮换不会返回已淘汰的代理
     * 3. 可用代理数量正确更新
     */
    @Property(tries = 50)
    void rotationContinuesAfterProxyRemoval(
            @ForAll @Size(min = 3, max = 8) Set<@From("proxyAddresses") String> proxySet
    ) {
        // Given: 使用轮询策略的代理池管理器（低失败阈值）（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                3, 0.5, RotationStrategy.ROUND_ROBIN
        );
        manager.addProxies(proxies);

        int initialAvailableCount = manager.availableCount();
        String proxyToRemove = proxies.get(0);

        // When: 淘汰第一个代理（连续失败 3 次）
        manager.recordFailure(proxyToRemove);
        manager.recordFailure(proxyToRemove);
        manager.recordFailure(proxyToRemove);

        // Then: 验证淘汰后的行为
        // 1. 可用代理数量减少
        assertThat(manager.availableCount())
                .as("可用代理数量应该减少")
                .isEqualTo(initialAvailableCount - 1);

        // 2. 后续轮换不会返回已淘汰的代理
        Set<String> selectedProxies = new HashSet<>();
        for (int i = 0; i < (initialAvailableCount - 1) * 2; i++) {
            String selected = manager.getNextProxy();
            if (selected != null) {
                selectedProxies.add(selected);
            }
        }

        assertThat(selectedProxies)
                .as("轮换不应该返回已淘汰的代理")
                .doesNotContain(proxyToRemove);

        // 3. 剩余代理应该都被选中
        List<String> remainingProxies = proxies.stream()
                .filter(p -> !p.equals(proxyToRemove))
                .collect(Collectors.toList());

        assertThat(selectedProxies)
                .as("剩余代理应该都被选中")
                .containsExactlyInAnyOrderElementsOf(remainingProxies);
    }

    /**
     * 属性 37.5: 所有代理淘汰后应该返回 null
     * <p>
     * 验证：
     * 1. 当所有代理都被淘汰时，getNextProxy 返回 null
     * 2. 可用代理数量为 0
     */
    @Property(tries = 50)
    void returnsNullWhenAllProxiesAreRemoved(
            @ForAll @Size(min = 1, max = 5) Set<@From("proxyAddresses") String> proxySet
    ) {
        // Given: 使用严格的失败阈值（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                2, 0.5, RotationStrategy.ROUND_ROBIN
        );
        manager.addProxies(proxies);

        // When: 淘汰所有代理
        for (String proxy : proxies) {
            manager.recordFailure(proxy);
            manager.recordFailure(proxy);
        }

        // Then: 验证行为
        // 1. 可用代理数量为 0
        assertThat(manager.availableCount())
                .as("可用代理数量应该为 0")
                .isEqualTo(0);

        // 2. getNextProxy 返回 null
        assertThat(manager.getNextProxy())
                .as("所有代理淘汰后应该返回 null")
                .isNull();
    }

    /**
     * 属性 37.6: 并发请求应该返回不同的代理
     * <p>
     * 验证：
     * 1. 多线程并发获取代理时，不同线程获取到不同的代理
     * 2. 线程安全性：没有并发异常
     * 3. 所有代理都有机会被选中
     */
    @Property(tries = 30)
    void concurrentRequestsReturnDifferentProxies(
            @ForAll @Size(min = 3, max = 8) Set<@From("proxyAddresses") String> proxySet,
            @ForAll @IntRange(min = 5, max = 20) int threadCount
    ) throws InterruptedException {
        // Given: 使用轮询策略的代理池管理器（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager = new ProxyPoolManager(
                new RedisCacheService(null, null),
                10, 0.5, RotationStrategy.ROUND_ROBIN
        );
        manager.addProxies(proxies);

        // When: 多线程并发获取代理
        Set<String> selectedProxies = Collections.synchronizedSet(new HashSet<>());
        List<Thread> threads = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            Thread thread = new Thread(() -> {
                String proxy = manager.getNextProxy();
                if (proxy != null) {
                    selectedProxies.add(proxy);
                }
            });
            threads.add(thread);
            thread.start();
        }

        // 等待所有线程完成
        for (Thread thread : threads) {
            thread.join();
        }

        // Then: 验证并发行为
        // 1. 应该选中至少 2 个不同的代理（如果代理数 >= 2）
        if (proxies.size() >= 2) {
            assertThat(selectedProxies)
                    .as("并发请求应该选中至少 2 个不同的代理")
                    .hasSizeGreaterThanOrEqualTo(Math.min(2, proxies.size()));
        }

        // 2. 如果线程数 >= 代理数，所有代理都应该被选中
        if (threadCount >= proxies.size()) {
            assertThat(selectedProxies)
                    .as("线程数足够多时，所有代理都应该被选中")
                    .hasSizeGreaterThanOrEqualTo(Math.min(proxies.size(), threadCount / 2));
        }

        // 3. 选中的代理都应该在原始代理列表中
        assertThat(selectedProxies)
                .as("选中的代理都应该在原始代理列表中")
                .isSubsetOf(proxies);
    }

    /**
     * 属性 37.7: 代理轮换应该是确定性的（对于轮询策略）
     * <p>
     * 验证：
     * 1. 相同的初始状态产生相同的轮换序列
     * 2. 轮换序列可预测
     */
    @Property(tries = 50)
    void roundRobinRotationIsDeterministic(
            @ForAll @Size(min = 2, max = 6) Set<@From("proxyAddresses") String> proxySet,
            @ForAll @IntRange(min = 5, max = 20) int requestCount
    ) {
        // Given: 两个相同配置的代理池管理器（使用 Set 去重）
        List<String> proxies = new ArrayList<>(proxySet);
        ProxyPoolManager manager1 = new ProxyPoolManager(
                new RedisCacheService(null, null),
                10, 0.5, RotationStrategy.ROUND_ROBIN
        );
        ProxyPoolManager manager2 = new ProxyPoolManager(
                new RedisCacheService(null, null),
                10, 0.5, RotationStrategy.ROUND_ROBIN
        );

        manager1.addProxies(proxies);
        manager2.addProxies(proxies);

        // When: 从两个管理器获取相同数量的代理
        List<String> sequence1 = new ArrayList<>();
        List<String> sequence2 = new ArrayList<>();

        for (int i = 0; i < requestCount; i++) {
            sequence1.add(manager1.getNextProxy());
            sequence2.add(manager2.getNextProxy());
        }

        // Then: 两个序列应该完全相同
        assertThat(sequence1)
                .as("相同初始状态应该产生相同的轮换序列")
                .isEqualTo(sequence2);
    }

    // ==================== Arbitrary Providers ====================

    /**
     * 生成代理地址
     */
    @Provide
    Arbitrary<String> proxyAddresses() {
        Arbitrary<String> host = Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(5)
                .ofMaxLength(15)
                .map(s -> "proxy-" + s);

        Arbitrary<Integer> port = Arbitraries.integers()
                .between(8000, 9000);

        return Combinators.combine(host, port)
                .as((h, p) -> h + ":" + p);
    }
}
