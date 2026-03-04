package com.zhixiaoyuan.search.domain.driver;

import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.WaitCondition;
import com.zhixiaoyuan.search.common.enums.DriverType;
import java.util.List;

/**
 * 浏览器驱动抽象接口
 * 支持 Selenium、Playwright 等多种实现
 * 
 * 模块：search-domain
 * 需求：3.1, 7.1, 7.2
 */
public interface BrowserDriver extends AutoCloseable {
    
    /**
     * 导航到指定 URL
     * 
     * @param url 目标 URL
     */
    void navigate(String url);
    
    /**
     * 获取当前页面 URL
     * 
     * @return 当前 URL
     */
    String getCurrentUrl();
    
    /**
     * 获取页面源代码
     * 
     * @return HTML 源代码
     */
    String getPageSource();
    
    /**
     * 截图
     * 
     * @return 截图字节数组
     */
    byte[] takeScreenshot();
    
    /**
     * 查找单个元素
     * 
     * @param locator 定位器
     * @return WebElement 实例
     */
    WebElement findElement(Locator locator);
    
    /**
     * 查找多个元素
     * 
     * @param locator 定位器
     * @return WebElement 列表
     */
    List<WebElement> findElements(Locator locator);
    
    /**
     * 执行 JavaScript
     * 
     * @param script JavaScript 代码
     * @param args 参数
     * @return 执行结果
     */
    Object executeScript(String script, Object... args);
    
    /**
     * 等待条件满足
     * 
     * @param condition 等待条件
     * @param timeoutSeconds 超时时间（秒）
     */
    void waitFor(WaitCondition condition, long timeoutSeconds);
    
    /**
     * 获取驱动类型
     * 
     * @return 驱动类型枚举
     */
    DriverType getDriverType();
}
