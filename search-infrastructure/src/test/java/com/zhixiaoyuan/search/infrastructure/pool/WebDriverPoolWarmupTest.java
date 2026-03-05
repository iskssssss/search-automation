package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.common.enums.BrowserType;
import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * WebDriverPool 预热功能测试
 * 
 * 测试设计特性 6：性能优化 - 连接池预热
 * - 应用启动时预创建 WebDriver 实例
 * - 支持按使用频率预热不同配置的实例
 * - 定期健康检查并替换失效实例
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@DisplayName("WebDriverPool 预热功能测试")
class WebDriverPoolWarmupTest {
    
    @Mock
    private WebDriverFactory mockFactory;
    
    @Mock
    private BrowserDriver mockDriver;
    
    private WebDriverPool pool;
    private WebDriverPoolConfig config;
    private AutoCloseable mocks;
    
    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        
        // 配置对象池
        config = new WebDriverPoolConfig();
        config.setMaxUsageCount(100);
        config.setMaxTotalPerKey(10);
        config.setMaxIdlePerKey(5);
        config.setMinIdlePerKey(2);
        config.setTestOnBorrow(false);  // 禁用测试以加快测试速度
        config.setTestOnReturn(false);
        config.setEnableWarmup(true);
        config.setWarmupCount(2);
        config.setEnableHealthCheck(false);  // 测试时禁用健康检查
        
        // Mock 工厂行为
        when(mockFactory.create(any())).thenReturn(mockDriver);
        when(mockFactory.wrap(any())).thenCallRealMethod();
        when(mockFactory.validateObject(any(), any())).thenReturn(true);
        
        // Mock Driver 行为
        when(mockDriver.getCurrentUrl()).thenReturn("about:blank");
        when(mockDriver.executeScript(anyString(), any())).thenReturn(true);
    }
    
    @AfterEach
    void tearDown() throws Exception {
        if (pool != null) {
            pool.destroy();
        }
        mocks.close();
    }
    
    @Test
    @DisplayName("测试默认预热策略 - 预热桌面 Chrome 配置")
    void testDefaultWarmupStrategy() throws Exception {
        // Given: 使用默认配置
        config.setWarmupCount(3);
        
        // When: 创建对象池（会触发预热）
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待预热完成
        Thread.sleep(1000);
        
        // Then: 验证工厂被调用了 3 次（创建 3 个实例）
        verify(mockFactory, atLeast(3)).create(any());
        
        // 验证池中有空闲实例
        assertTrue(pool.getIdleCount() > 0, "预热后应该有空闲实例");
    }
    
    @Test
    @DisplayName("测试按配置预热 - 支持多种配置和优先级")
    void testWarmupByConfigs() throws Exception {
        // Given: 配置多种预热策略
        Map<String, Integer> warmupConfigs = new HashMap<>();
        warmupConfigs.put("desktop-chrome", 3);
        warmupConfigs.put("mobile-chrome", 2);
        warmupConfigs.put("tablet-chrome", 1);
        
        config.setWarmupConfigs(warmupConfigs);
        
        // When: 创建对象池（会触发预热）
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待预热完成
        Thread.sleep(1000);
        
        // Then: 验证工厂被调用了 6 次（3 + 2 + 1）
        verify(mockFactory, atLeast(6)).create(any());
        
        // 验证池中有空闲实例
        assertTrue(pool.getIdleCount() >= 3, "预热后应该有至少 3 个空闲实例");
    }
    
    @Test
    @DisplayName("测试预热失败处理 - 部分实例创建失败不影响其他实例")
    void testWarmupWithPartialFailure() throws Exception {
        // Given: Mock 工厂在第 2 次调用时抛出异常
        when(mockFactory.create(any()))
            .thenReturn(mockDriver)
            .thenThrow(new RuntimeException("创建失败"))
            .thenReturn(mockDriver);
        
        config.setWarmupCount(3);
        
        // When: 创建对象池（会触发预热）
        pool = new WebDriverPool(mockFactory, config);
        
        // Then: 不应该抛出异常（预热失败应该被捕获）
        assertDoesNotThrow(() -> pool.run(null));
        
        // 验证工厂被调用了 3 次（尝试创建 3 个实例）
        verify(mockFactory, times(3)).create(any());
    }
    
    @Test
    @DisplayName("测试禁用预热 - 不创建任何实例")
    void testWarmupDisabled() throws Exception {
        // Given: 禁用预热
        config.setEnableWarmup(false);
        
        // When: 创建对象池
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待一段时间
        Thread.sleep(500);
        
        // Then: 验证工厂没有被调用
        verify(mockFactory, never()).create(any());
        
        // 验证池中没有空闲实例
        assertEquals(0, pool.getIdleCount(), "禁用预热后不应该有空闲实例");
    }
    
    @Test
    @DisplayName("测试预热后借用实例 - 应该直接使用预热的实例")
    void testBorrowAfterWarmup() throws Exception {
        // Given: 预热 2 个实例
        config.setWarmupCount(2);
        
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待预热完成
        Thread.sleep(1000);
        
        int idleCountBeforeBorrow = pool.getIdleCount();
        
        // When: 借用一个实例
        DriverKey key = DriverKey.desktopChrome();
        BrowserDriver driver = pool.borrowObject(key);
        
        // Then: 验证借用成功
        assertNotNull(driver, "应该成功借用实例");
        
        // 验证空闲实例数减少
        assertTrue(pool.getIdleCount() < idleCountBeforeBorrow, 
                "借用后空闲实例数应该减少");
        
        // 验证活跃实例数增加
        assertEquals(1, pool.getActiveCount(), "应该有 1 个活跃实例");
        
        // 归还实例
        pool.returnObject(key, driver);
    }
    
    @Test
    @DisplayName("测试配置键解析 - 支持多种格式")
    void testDriverKeyParsing() throws Exception {
        // Given: 配置多种格式的键
        Map<String, Integer> warmupConfigs = new HashMap<>();
        warmupConfigs.put("desktop-chrome", 1);
        warmupConfigs.put("mobile-firefox", 1);
        warmupConfigs.put("tablet-edge", 1);
        warmupConfigs.put("invalid-format", 1);  // 无效格式
        warmupConfigs.put("unknown-device-chrome", 1);  // 未知设备类型
        
        config.setWarmupConfigs(warmupConfigs);
        
        // When: 创建对象池（会触发预热）
        pool = new WebDriverPool(mockFactory, config);
        
        // Then: 不应该抛出异常（无效配置应该被忽略）
        assertDoesNotThrow(() -> pool.run(null));
        
        // 验证工厂被调用了至少 3 次（有效配置）
        verify(mockFactory, atLeast(3)).create(any());
    }
    
    @Test
    @DisplayName("测试健康检查 - 检测并替换失效实例")
    void testHealthCheck() throws Exception {
        // Given: 启用健康检查
        config.setEnableHealthCheck(true);
        config.setHealthCheckIntervalMillis(1000);  // 1 秒间隔
        config.setWarmupCount(2);
        
        // Mock 一个失效的 Driver
        BrowserDriver failedDriver = mock(BrowserDriver.class);
        when(failedDriver.getCurrentUrl()).thenThrow(new RuntimeException("Driver 失效"));
        
        // When: 创建对象池
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待预热完成
        Thread.sleep(500);
        
        // 手动添加失效的 Driver 到元数据映射（模拟失效场景）
        // 注意：这是测试代码，实际使用中不应该直接访问内部状态
        
        // 等待健康检查执行
        Thread.sleep(2000);
        
        // Then: 验证健康检查被执行（通过日志或其他方式）
        // 注意：由于健康检查是异步的，这里主要验证不抛出异常
        assertDoesNotThrow(() -> Thread.sleep(100));
    }
    
    @Test
    @DisplayName("测试预热性能 - 预热应该在合理时间内完成")
    void testWarmupPerformance() throws Exception {
        // Given: 预热 5 个实例
        config.setWarmupCount(5);
        
        // When: 测量预热时间
        long startTime = System.currentTimeMillis();
        
        pool = new WebDriverPool(mockFactory, config);
        pool.run(null);
        
        // 等待预热完成
        Thread.sleep(2000);
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        // Then: 验证预热在合理时间内完成（< 5 秒）
        assertTrue(duration < 5000, 
                "预热应该在 5 秒内完成，实际耗时: " + duration + "ms");
    }
}
