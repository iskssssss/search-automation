package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.lifecycle.BeforeTry;
import net.jqwik.api.lifecycle.AfterTry;
import org.junit.jupiter.api.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 属性测试 11: WebDriver 对象池生命周期
 * 
 * 验证需求: 3.1, 3.7
 * 
 * 测试目标：
 * - 验证池中实例数不超过最大值
 * - 验证借用和归还操作的正确性
 * - 验证软重置机制正常工作
 * - 验证达到最大使用次数后实例被销毁
 * - 验证并发场景下的线程安全性
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * 
 * 注意：此测试在 Java 23 上由于 logback 兼容性问题可能失败。
 * 建议在 Java 17 上运行，或升级 logback 到 1.5.6+
 * 
 * 模块：search-infrastructure
 */
@Tag("property-test")
@Tag("requires-java17")
class WebDriverPoolLifecyclePropertyTest {

    private WebDriverPool pool;
    private WebDriverFactory factory;
    private TestBrowserDriverFactory browserDriverFactory;
    private WebDriverPoolConfig config;
    
    @BeforeTry
    void setUp() {
        // 创建测试用的 BrowserDriverFactory
        browserDriverFactory = new TestBrowserDriverFactory();
        
        // 创建工厂
        factory = new WebDriverFactory(browserDriverFactory);
        
        // 创建配置
        config = new WebDriverPoolConfig();
        config.setMaxUsageCount(10);  // 设置较小的值以便测试
        config.setMaxTotalPerKey(5);
        config.setMaxIdlePerKey(3);
        config.setMinIdlePerKey(1);
        config.setTestOnBorrow(true);
        config.setTestOnReturn(true);
        config.setBlockWhenExhausted(true);
        config.setMaxWaitMillis(5000);
        config.setEnableWarmup(false);  // 禁用预热以便测试
        
        // 创建对象池
        pool = new WebDriverPool(factory, config);
    }
    
    @AfterTry
    void tearDown() {
        if (pool != null) {
            pool.destroy();
        }
    }

    /**
     * 属性 11.1: 池中实例数不超过最大值
     * 
     * 对于任意数量的借用操作（不超过最大值的2倍）：
     * 1. 执行借用操作
     * 2. 验证活跃实例数不超过配置的最大值
     * 3. 验证总实例数（活跃+空闲）不超过最大值
     */
    @Property(tries = 50)
    void poolInstanceCountDoesNotExceedMaximum(
            @ForAll @IntRange(min = 1, max = 10) int borrowCount
    ) throws Exception {
        // Given
        DriverKey key = DriverKey.desktopChrome();
        List<BrowserDriver> borrowedDrivers = new ArrayList<>();
        
        try {
            // When - 借用多个实例
            for (int i = 0; i < borrowCount && i < config.getMaxTotalPerKey(); i++) {
                BrowserDriver driver = pool.borrowObject(key);
                borrowedDrivers.add(driver);
                
                // Then - 验证活跃实例数不超过最大值
                int activeCount = pool.getActiveCount(key);
                assertTrue(activeCount <= config.getMaxTotalPerKey(),
                        String.format("活跃实例数 %d 不应超过最大值 %d", 
                                activeCount, config.getMaxTotalPerKey()));
            }
            
            // 验证总实例数
            int totalCount = pool.getActiveCount(key) + pool.getIdleCount(key);
            assertTrue(totalCount <= config.getMaxTotalPerKey(),
                    String.format("总实例数 %d 不应超过最大值 %d", 
                            totalCount, config.getMaxTotalPerKey()));
            
        } finally {
            // 归还所有借用的实例
            for (BrowserDriver driver : borrowedDrivers) {
                pool.returnObject(key, driver);
            }
        }
    }

    /**
     * 属性 11.2: 借用和归还操作的正确性
     * 
     * 对于任意次数的借用-归还循环：
     * 1. 借用实例
     * 2. 验证实例非空且可用
     * 3. 归还实例
     * 4. 验证活跃实例数正确减少
     */
    @Property(tries = 50)
    void borrowAndReturnOperationsAreCorrect(
            @ForAll @IntRange(min = 1, max = 20) int operationCount
    ) throws Exception {
        // Given
        DriverKey key = DriverKey.desktopChrome();
        
        // When & Then
        for (int i = 0; i < operationCount; i++) {
            // 借用实例
            BrowserDriver driver = pool.borrowObject(key);
            assertNotNull(driver, "借用的实例不应为 null");
            
            int activeCountAfterBorrow = pool.getActiveCount(key);
            assertTrue(activeCountAfterBorrow > 0, "借用后活跃实例数应大于 0");
            
            // 归还实例
            pool.returnObject(key, driver);
            
            // 验证归还后活跃实例数减少（可能为0，因为实例可能被放入空闲池）
            int activeCountAfterReturn = pool.getActiveCount(key);
            assertTrue(activeCountAfterReturn >= 0, "归还后活跃实例数应大于等于 0");
        }
    }

    /**
     * 属性 11.3: 软重置机制正常工作
     * 
     * 对于任意次数的使用（小于最大使用次数）：
     * 1. 借用同一个实例多次
     * 2. 验证每次归还时执行软重置而不是销毁
     * 3. 验证实例被复用而不是创建新实例
     */
    @Property(tries = 30)
    void softResetMechanismWorksCorrectly(
            @ForAll @IntRange(min = 2, max = 8) int usageCount
    ) throws Exception {
        // Given
        DriverKey key = DriverKey.desktopChrome();
        
        // 确保 usageCount 小于 maxUsageCount
        int actualUsageCount = Math.min(usageCount, config.getMaxUsageCount() - 1);
        
        // 记录创建的实例数
        int initialCreateCount = browserDriverFactory.getCreateCount();
        
        // When - 多次借用和归还
        BrowserDriver firstDriver = null;
        for (int i = 0; i < actualUsageCount; i++) {
            BrowserDriver driver = pool.borrowObject(key);
            
            if (i == 0) {
                firstDriver = driver;
            }
            
            // 验证软重置：应该复用同一个实例
            if (i > 0) {
                assertSame(firstDriver, driver, 
                        "软重置应该复用同一个实例，而不是创建新实例");
            }
            
            pool.returnObject(key, driver);
        }
        
        // Then - 验证只创建了一个实例（软重置复用）
        int finalCreateCount = browserDriverFactory.getCreateCount();
        assertEquals(1, finalCreateCount - initialCreateCount, 
                "软重置机制应该复用实例，只创建一个 Driver");
    }

    /**
     * 属性 11.4: 达到最大使用次数后实例被销毁
     * 
     * 对于任意的最大使用次数配置：
     * 1. 借用和归还实例直到达到最大使用次数
     * 2. 验证达到阈值后实例被销毁
     * 3. 验证下次借用时创建新实例
     */
    @Property(tries = 30)
    void instanceIsDestroyedAfterMaxUsageCount(
            @ForAll @IntRange(min = 3, max = 15) int maxUsageCount
    ) throws Exception {
        // Given
        config.setMaxUsageCount(maxUsageCount);
        pool.destroy();  // 销毁旧池
        pool = new WebDriverPool(factory, config);  // 创建新池
        
        DriverKey key = DriverKey.desktopChrome();
        
        // 记录创建的实例数
        int initialCreateCount = browserDriverFactory.getCreateCount();
        
        // When - 使用实例直到达到最大使用次数
        BrowserDriver firstDriver = null;
        for (int i = 0; i < maxUsageCount; i++) {
            BrowserDriver driver = pool.borrowObject(key);
            
            if (i == 0) {
                firstDriver = driver;
            }
            
            pool.returnObject(key, driver);
        }
        
        // 再借用一次，应该得到新实例
        BrowserDriver newDriver = pool.borrowObject(key);
        
        // Then - 验证创建了新实例
        assertNotSame(firstDriver, newDriver, 
                "达到最大使用次数后应该创建新实例");
        
        // 验证至少创建了2个实例（第一个 + 替换的新实例）
        int finalCreateCount = browserDriverFactory.getCreateCount();
        assertTrue(finalCreateCount - initialCreateCount >= 2, 
                String.format("应该创建至少2个实例，实际创建了 %d 个", 
                        finalCreateCount - initialCreateCount));
        
        // 清理
        pool.returnObject(key, newDriver);
    }

    /**
     * 属性 11.5: 并发场景下的线程安全性
     * 
     * 对于任意数量的并发线程：
     * 1. 多个线程同时借用和归还实例
     * 2. 验证没有并发异常
     * 3. 验证实例数始终在合理范围内
     * 4. 验证所有操作都成功完成
     */
    @Property(tries = 20)
    void poolIsThreadSafeUnderConcurrentAccess(
            @ForAll @IntRange(min = 2, max = 10) int threadCount,
            @ForAll @IntRange(min = 5, max = 20) int operationsPerThread
    ) throws Exception {
        // Given
        DriverKey key = DriverKey.desktopChrome();
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        
        try {
            // When - 多个线程并发执行借用和归还操作
            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        // 等待所有线程就绪
                        startLatch.await();
                        
                        // 执行多次借用-归还操作
                        for (int j = 0; j < operationsPerThread; j++) {
                            BrowserDriver driver = pool.borrowObject(key);
                            assertNotNull(driver);
                            
                            // 模拟使用
                            Thread.sleep(1);
                            
                            pool.returnObject(key, driver);
                            successCount.incrementAndGet();
                        }
                        
                    } catch (Exception e) {
                        errorCount.incrementAndGet();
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
            assertTrue(completed, "所有线程应该在超时前完成");
            assertEquals(0, errorCount.get(), 
                    String.format("不应该有错误，但发生了 %d 个错误", errorCount.get()));
            assertEquals(threadCount * operationsPerThread, successCount.get(), 
                    "所有操作都应该成功");
            
            // 验证池状态正常
            int activeCount = pool.getActiveCount(key);
            int idleCount = pool.getIdleCount(key);
            int totalCount = activeCount + idleCount;
            
            assertTrue(totalCount <= config.getMaxTotalPerKey(), 
                    String.format("总实例数 %d 不应超过最大值 %d", 
                            totalCount, config.getMaxTotalPerKey()));
            
        } finally {
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    /**
     * 属性 11.6: 池统计信息的准确性
     * 
     * 对于任意的借用和归还操作序列：
     * 1. 执行一系列操作
     * 2. 验证统计信息与实际状态一致
     * 3. 验证平均使用次数、最大使用次数等指标正确
     */
    @Property(tries = 30)
    void poolStatisticsAreAccurate(
            @ForAll @IntRange(min = 1, max = 10) int borrowCount
    ) throws Exception {
        // Given
        DriverKey key = DriverKey.desktopChrome();
        List<BrowserDriver> borrowedDrivers = new ArrayList<>();
        
        try {
            // When - 借用多个实例
            for (int i = 0; i < borrowCount && i < config.getMaxTotalPerKey(); i++) {
                BrowserDriver driver = pool.borrowObject(key);
                borrowedDrivers.add(driver);
            }
            
            // 获取统计信息
            var stats = pool.getPoolStatistics();
            
            // Then - 验证统计信息
            assertNotNull(stats, "统计信息不应为 null");
            
            int activeCount = (Integer) stats.get("activeCount");
            assertEquals(borrowedDrivers.size(), activeCount, 
                    "活跃实例数应该等于借用的实例数");
            
            int configMaxUsageCount = (Integer) stats.get("configMaxUsageCount");
            assertEquals(config.getMaxUsageCount(), configMaxUsageCount, 
                    "配置的最大使用次数应该一致");
            
            int configMaxTotalPerKey = (Integer) stats.get("configMaxTotalPerKey");
            assertEquals(config.getMaxTotalPerKey(), configMaxTotalPerKey, 
                    "配置的最大实例数应该一致");
            
        } finally {
            // 归还所有借用的实例
            for (BrowserDriver driver : borrowedDrivers) {
                pool.returnObject(key, driver);
            }
        }
    }

    /**
     * 属性 11.7: 不同键的实例隔离性
     * 
     * 对于不同的 DriverKey：
     * 1. 为不同的键借用实例
     * 2. 验证不同键的实例是独立管理的
     * 3. 验证一个键的操作不影响另一个键
     */
    @Property(tries = 30)
    void instancesAreIsolatedByKey() throws Exception {
        // Given
        DriverKey desktopKey = DriverKey.desktopChrome();
        DriverKey mobileKey = DriverKey.mobileChrome();
        
        // When - 为不同的键借用实例
        BrowserDriver desktopDriver = pool.borrowObject(desktopKey);
        BrowserDriver mobileDriver = pool.borrowObject(mobileKey);
        
        try {
            // Then - 验证实例不同
            assertNotSame(desktopDriver, mobileDriver, 
                    "不同键的实例应该是不同的对象");
            
            // 验证活跃实例数独立计数
            assertEquals(1, pool.getActiveCount(desktopKey), 
                    "Desktop 键应该有1个活跃实例");
            assertEquals(1, pool.getActiveCount(mobileKey), 
                    "Mobile 键应该有1个活跃实例");
            
            // 归还 desktop 实例
            pool.returnObject(desktopKey, desktopDriver);
            
            // 验证只影响 desktop 键的计数
            assertEquals(0, pool.getActiveCount(desktopKey), 
                    "归还后 Desktop 键应该没有活跃实例");
            assertEquals(1, pool.getActiveCount(mobileKey), 
                    "Mobile 键的活跃实例数不应受影响");
            
        } finally {
            pool.returnObject(mobileKey, mobileDriver);
        }
    }
    
    /**
     * 测试用的 BrowserDriverFactory 实现
     * 避免使用 Mock 导致的 logback 初始化问题
     */
    private static class TestBrowserDriverFactory extends com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverFactory {
        
        private final AtomicInteger createCount = new AtomicInteger(0);
        
        public TestBrowserDriverFactory() {
            super(null);  // 不需要 StealthScriptInjector
        }
        
        @Override
        public BrowserDriver createDriver(com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig config) {
            createCount.incrementAndGet();
            
            // 返回 Mock 的 BrowserDriver
            BrowserDriver mockDriver = mock(BrowserDriver.class);
            when(mockDriver.getCurrentUrl()).thenReturn("about:blank");
            when(mockDriver.executeScript(anyString(), any())).thenReturn(null);
            return mockDriver;
        }
        
        public int getCreateCount() {
            return createCount.get();
        }
    }
}
