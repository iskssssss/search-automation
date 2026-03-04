package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverConfig;
import com.zhixiaoyuan.search.infrastructure.driver.BrowserDriverFactory;
import org.apache.commons.pool2.BaseKeyedPooledObjectFactory;
import org.apache.commons.pool2.PooledObject;
import org.apache.commons.pool2.impl.DefaultPooledObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * WebDriver 工厂类
 * 
 * 实现 Apache Commons Pool2 的 KeyedPooledObjectFactory 接口
 * 负责创建、包装、验证和销毁 WebDriver 实例
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
@Component
public class WebDriverFactory extends BaseKeyedPooledObjectFactory<DriverKey, BrowserDriver> {
    
    private static final Logger logger = LoggerFactory.getLogger(WebDriverFactory.class);
    
    private final BrowserDriverFactory browserDriverFactory;
    
    /**
     * 构造函数
     * 
     * @param browserDriverFactory 浏览器驱动工厂
     */
    public WebDriverFactory(BrowserDriverFactory browserDriverFactory) {
        this.browserDriverFactory = browserDriverFactory;
    }
    
    /**
     * 创建新的 WebDriver 实例
     * 
     * @param key Driver 键（包含浏览器类型和设备类型）
     * @return BrowserDriver 实例
     * @throws Exception 如果创建失败
     */
    @Override
    public BrowserDriver create(DriverKey key) throws Exception {
        logger.info("创建新的 WebDriver 实例: key={}", key);
        
        try {
            // 构建配置对象
            BrowserDriverConfig config = BrowserDriverConfig.builder()
                .browserType(key.browserType())
                .deviceType(key.deviceType())
                .build();
            
            // 根据配置创建 Driver
            BrowserDriver driver = browserDriverFactory.createDriver(config);
            
            logger.info("WebDriver 实例创建成功: key={}", key);
            return driver;
            
        } catch (Exception e) {
            logger.error("创建 WebDriver 实例失败: key={}", key, e);
            throw e;
        }
    }
    
    /**
     * 包装 WebDriver 实例为 PooledObject
     * 
     * @param driver BrowserDriver 实例
     * @return PooledObject 包装对象
     */
    @Override
    public PooledObject<BrowserDriver> wrap(BrowserDriver driver) {
        logger.trace("包装 WebDriver 实例为 PooledObject");
        return new DefaultPooledObject<>(driver);
    }
    
    /**
     * 验证 WebDriver 实例是否可用
     * 
     * 验证策略：
     * 1. 尝试获取当前 URL
     * 2. 如果成功，说明 Driver 仍然可用
     * 3. 如果抛出异常，说明 Driver 已失效
     * 
     * @param key Driver 键
     * @param pooledObject PooledObject 包装对象
     * @return true 如果 Driver 可用，false 否则
     */
    @Override
    public boolean validateObject(DriverKey key, PooledObject<BrowserDriver> pooledObject) {
        BrowserDriver driver = pooledObject.getObject();
        
        try {
            // 尝试获取当前 URL 来验证 Driver 是否可用
            String currentUrl = driver.getCurrentUrl();
            logger.trace("WebDriver 验证成功: key={}, currentUrl={}", key, currentUrl);
            return true;
            
        } catch (Exception e) {
            logger.warn("WebDriver 验证失败: key={}", key, e);
            return false;
        }
    }
    
    /**
     * 销毁 WebDriver 实例
     * 
     * @param key Driver 键
     * @param pooledObject PooledObject 包装对象
     * @throws Exception 如果销毁失败
     */
    @Override
    public void destroyObject(DriverKey key, PooledObject<BrowserDriver> pooledObject) throws Exception {
        BrowserDriver driver = pooledObject.getObject();
        
        logger.info("销毁 WebDriver 实例: key={}", key);
        
        try {
            driver.close();
            logger.info("WebDriver 实例销毁成功: key={}", key);
            
        } catch (Exception e) {
            logger.error("销毁 WebDriver 实例失败: key={}", key, e);
            // 即使销毁失败也不抛出异常，避免影响对象池
        }
    }
    
    /**
     * 激活对象（从池中借出时调用）
     * 
     * 可选方法，用于在借出对象前执行额外的初始化操作
     * 
     * @param key Driver 键
     * @param pooledObject PooledObject 包装对象
     * @throws Exception 如果激活失败
     */
    @Override
    public void activateObject(DriverKey key, PooledObject<BrowserDriver> pooledObject) throws Exception {
        logger.trace("激活 WebDriver 实例: key={}", key);
        // 默认不执行额外操作
    }
    
    /**
     * 钝化对象（归还到池中时调用）
     * 
     * 可选方法，用于在归还对象前执行清理操作
     * 注意：软重置逻辑在 WebDriverPool 中执行，这里不需要重复
     * 
     * @param key Driver 键
     * @param pooledObject PooledObject 包装对象
     * @throws Exception 如果钝化失败
     */
    @Override
    public void passivateObject(DriverKey key, PooledObject<BrowserDriver> pooledObject) throws Exception {
        logger.trace("钝化 WebDriver 实例: key={}", key);
        // 软重置逻辑在 WebDriverPool.returnObject 中执行
        // 这里不需要重复执行
    }
}
