package com.zhixiaoyuan.search.domain.driver;

import com.zhixiaoyuan.search.domain.model.Locator;
import java.util.List;

/**
 * Web 元素抽象接口
 * 
 * 模块：search-domain
 * 需求：3.1
 */
public interface WebElement {
    
    /**
     * 点击元素
     */
    void click();
    
    /**
     * 输入文本
     * 
     * @param text 要输入的文本
     */
    void sendKeys(String text);
    
    /**
     * 清除文本
     */
    void clear();
    
    /**
     * 获取元素文本
     * 
     * @return 元素文本内容
     */
    String getText();
    
    /**
     * 获取标签名
     * 
     * @return 标签名（如 "div", "a", "span"）
     */
    String getTagName();
    
    /**
     * 获取属性值
     * 
     * @param attributeName 属性名
     * @return 属性值
     */
    String getAttribute(String attributeName);
    
    /**
     * 获取 CSS 属性值
     * 
     * @param propertyName CSS 属性名
     * @return CSS 属性值
     */
    String getCssValue(String propertyName);
    
    /**
     * 检查元素是否显示
     * 
     * @return true 如果元素可见
     */
    boolean isDisplayed();
    
    /**
     * 检查元素是否启用
     * 
     * @return true 如果元素启用
     */
    boolean isEnabled();
    
    /**
     * 检查元素是否选中
     * 
     * @return true 如果元素选中
     */
    boolean isSelected();
    
    /**
     * 查找子元素
     * 
     * @param locator 定位器
     * @return 子元素
     */
    WebElement findElement(Locator locator);
    
    /**
     * 查找多个子元素
     * 
     * @param locator 定位器
     * @return 子元素列表
     */
    List<WebElement> findElements(Locator locator);
}
