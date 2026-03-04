package com.zhixiaoyuan.search.infrastructure.pool;

import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import com.zhixiaoyuan.search.domain.model.WaitCondition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 软重置辅助类
 * 
 * 提供 WebDriver 软重置功能，避免频繁创建和销毁浏览器实例
 * 
 * 设计特性 1：资源复用 - 软重置机制
 * 
 * 软重置步骤：
 * 1. 清除所有 Cookies（通过 JavaScript）
 * 2. 清除 LocalStorage 和 SessionStorage
 * 3. 导航到 about:blank 释放页面资源
 * 4. 等待页面加载完成（ReadyState = complete）
 * 
 * @author Selenium Search Automation System
 * @since 1.0.0
 */
public class SoftResetHelper {
    
    private static final Logger logger = LoggerFactory.getLogger(SoftResetHelper.class);
    
    /**
     * 清除 Cookies 的 JavaScript 脚本
     */
    private static final String CLEAR_COOKIES_SCRIPT = 
        "document.cookie.split(';').forEach(function(c) { " +
        "  document.cookie = c.trim().split('=')[0] + '=;expires=Thu, 01 Jan 1970 00:00:00 UTC;path=/'; " +
        "});";
    
    /**
     * 清除 Storage 的 JavaScript 脚本
     */
    private static final String CLEAR_STORAGE_SCRIPT = 
        "try { localStorage.clear(); } catch(e) {} " +
        "try { sessionStorage.clear(); } catch(e) {}";
    
    /**
     * 检查页面加载状态的 JavaScript 脚本
     */
    private static final String CHECK_READY_STATE_SCRIPT = 
        "return document.readyState === 'complete';";
    
    /**
     * 软重置超时时间（秒）
     */
    private static final long SOFT_RESET_TIMEOUT_SECONDS = 10;
    
    /**
     * 执行软重置
     * 
     * @param driver BrowserDriver 实例
     * @throws SoftResetException 如果软重置失败
     */
    public static void performSoftReset(BrowserDriver driver) {
        if (driver == null) {
            throw new IllegalArgumentException("Driver 不能为空");
        }
        
        try {
            logger.debug("开始执行软重置");
            
            // 步骤 1: 清除所有 Cookies
            clearCookies(driver);
            
            // 步骤 2: 清除 LocalStorage 和 SessionStorage
            clearStorage(driver);
            
            // 步骤 3: 导航到 about:blank（释放页面资源）
            navigateToBlankPage(driver);
            
            // 步骤 4: 等待页面加载完成
            waitForPageReady(driver);
            
            logger.debug("软重置完成");
            
        } catch (SoftResetException e) {
            // 重新抛出 SoftResetException
            throw e;
        } catch (Exception e) {
            logger.error("软重置执行失败", e);
            throw new SoftResetException("软重置失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 清除所有 Cookies
     * 
     * @param driver BrowserDriver 实例
     */
    private static void clearCookies(BrowserDriver driver) {
        try {
            driver.executeScript(CLEAR_COOKIES_SCRIPT);
            logger.trace("Cookies 清除成功");
        } catch (Exception e) {
            logger.warn("清除 Cookies 失败，继续执行", e);
            // 不抛出异常，继续执行后续步骤
        }
    }
    
    /**
     * 清除 LocalStorage 和 SessionStorage
     * 
     * @param driver BrowserDriver 实例
     */
    private static void clearStorage(BrowserDriver driver) {
        try {
            driver.executeScript(CLEAR_STORAGE_SCRIPT);
            logger.trace("Storage 清除成功");
        } catch (Exception e) {
            logger.warn("清除 Storage 失败，继续执行", e);
            // 不抛出异常，继续执行后续步骤
        }
    }
    
    /**
     * 导航到空白页
     * 
     * @param driver BrowserDriver 实例
     */
    private static void navigateToBlankPage(BrowserDriver driver) {
        try {
            driver.navigate("about:blank");
            logger.trace("导航到 about:blank 成功");
        } catch (Exception e) {
            logger.error("导航到 about:blank 失败", e);
            throw new SoftResetException("导航到空白页失败", e);
        }
    }
    
    /**
     * 等待页面加载完成
     * 
     * @param driver BrowserDriver 实例
     */
    private static void waitForPageReady(BrowserDriver driver) {
        try {
            // 对于 about:blank，添加短暂延迟以确保页面完全加载
            Thread.sleep(100);
            
            // 创建等待条件：document.readyState === 'complete'
            WaitCondition readyStateCondition = context -> {
                try {
                    Object result = driver.executeScript(CHECK_READY_STATE_SCRIPT);
                    boolean isReady = Boolean.TRUE.equals(result);
                    if (!isReady) {
                        logger.trace("页面尚未就绪，继续等待...");
                    }
                    return isReady;
                } catch (Exception e) {
                    logger.trace("检查页面状态时发生异常: {}", e.getMessage());
                    // 对于 about:blank，某些异常可能是正常的
                    // 尝试再次检查 URL 是否为 about:blank
                    try {
                        String url = driver.getCurrentUrl();
                        if ("about:blank".equals(url) || "data:,".equals(url)) {
                            // 如果已经在 about:blank，认为页面已就绪
                            return true;
                        }
                    } catch (Exception ex) {
                        // 忽略
                    }
                    return false;
                }
            };
            
            driver.waitFor(readyStateCondition, SOFT_RESET_TIMEOUT_SECONDS);
            logger.trace("页面加载完成");
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("等待页面加载时被中断", e);
            throw new SoftResetException("等待页面加载被中断", e);
        } catch (Exception e) {
            logger.error("等待页面加载完成失败", e);
            throw new SoftResetException("等待页面加载完成超时", e);
        }
    }
    
    /**
     * 验证软重置是否成功
     * 
     * @param driver BrowserDriver 实例
     * @return true 如果验证成功
     */
    public static boolean validateSoftReset(BrowserDriver driver) {
        try {
            // 验证当前 URL 是否为 about:blank
            String currentUrl = driver.getCurrentUrl();
            if (!"about:blank".equals(currentUrl) && !"data:,".equals(currentUrl)) {
                logger.warn("软重置验证失败: 当前 URL = {}", currentUrl);
                return false;
            }
            
            // 验证页面是否可访问
            driver.getPageSource();
            
            return true;
            
        } catch (Exception e) {
            logger.warn("软重置验证失败", e);
            return false;
        }
    }
}
