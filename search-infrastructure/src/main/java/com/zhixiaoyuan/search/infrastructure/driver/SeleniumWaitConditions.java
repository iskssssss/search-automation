package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.domain.model.WaitCondition;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;

/**
 * Selenium 等待条件工具类
 * 
 * 提供常用的等待条件实现，将领域层 WaitCondition 转换为 Selenium ExpectedConditions
 * 
 * 模块：search-infrastructure
 * 需求：7.1, 7.2
 */
public class SeleniumWaitConditions {
    
    /**
     * 等待元素可见
     * 
     * @param locator 定位器
     * @return WaitCondition 实例
     */
    public static WaitCondition elementVisible(Locator locator) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    By by = toSeleniumBy(locator);
                    return ExpectedConditions.visibilityOfElementLocated(by).apply(driver) != null;
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待元素可点击
     * 
     * @param locator 定位器
     * @return WaitCondition 实例
     */
    public static WaitCondition elementClickable(Locator locator) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    By by = toSeleniumBy(locator);
                    return ExpectedConditions.elementToBeClickable(by).apply(driver) != null;
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待页面加载完成
     * 
     * @return WaitCondition 实例
     */
    public static WaitCondition pageLoadComplete() {
        return context -> {
            if (context instanceof WebDriver driver && driver instanceof JavascriptExecutor js) {
                try {
                    Object readyState = js.executeScript("return document.readyState");
                    return "complete".equals(readyState);
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待元素存在（不一定可见）
     * 
     * @param locator 定位器
     * @return WaitCondition 实例
     */
    public static WaitCondition elementPresent(Locator locator) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    By by = toSeleniumBy(locator);
                    return ExpectedConditions.presenceOfElementLocated(by).apply(driver) != null;
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待元素不可见
     * 
     * @param locator 定位器
     * @return WaitCondition 实例
     */
    public static WaitCondition elementInvisible(Locator locator) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    By by = toSeleniumBy(locator);
                    return ExpectedConditions.invisibilityOfElementLocated(by).apply(driver);
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待 URL 包含指定文本
     * 
     * @param urlFragment URL 片段
     * @return WaitCondition 实例
     */
    public static WaitCondition urlContains(String urlFragment) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    return ExpectedConditions.urlContains(urlFragment).apply(driver);
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 等待标题包含指定文本
     * 
     * @param title 标题文本
     * @return WaitCondition 实例
     */
    public static WaitCondition titleContains(String title) {
        return context -> {
            if (context instanceof WebDriver driver) {
                try {
                    return ExpectedConditions.titleContains(title).apply(driver);
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        };
    }
    
    /**
     * 将领域层 Locator 转换为 Selenium By
     */
    private static By toSeleniumBy(Locator locator) {
        return switch (locator.getType()) {
            case CSS -> By.cssSelector(locator.getValue());
            case XPATH -> By.xpath(locator.getValue());
            case ID -> By.id(locator.getValue());
            case CLASS_NAME -> By.className(locator.getValue());
        };
    }
}
