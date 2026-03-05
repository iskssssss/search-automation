package com.zhixiaoyuan.search.infrastructure.driver.impl;

import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import org.openqa.selenium.By;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Selenium WebElement 实现
 * 
 * 封装 Selenium 的 WebElement 操作，实现领域层的 WebElement 接口
 * 
 * 模块：search-infrastructure
 * 需求：3.1
 */
public class SeleniumWebElement implements WebElement {
    
    private final org.openqa.selenium.WebElement seleniumElement;
    
    public SeleniumWebElement(org.openqa.selenium.WebElement seleniumElement) {
        this.seleniumElement = seleniumElement;
    }
    
    @Override
    public void click() {
        seleniumElement.click();
    }
    
    @Override
    public void sendKeys(String text) {
        seleniumElement.sendKeys(text);
    }
    
    @Override
    public void clear() {
        seleniumElement.clear();
    }
    
    @Override
    public String getText() {
        return seleniumElement.getText();
    }
    
    @Override
    public String getTagName() {
        return seleniumElement.getTagName();
    }
    
    @Override
    public String getAttribute(String attributeName) {
        return seleniumElement.getAttribute(attributeName);
    }
    
    @Override
    public String getCssValue(String propertyName) {
        return seleniumElement.getCssValue(propertyName);
    }
    
    @Override
    public boolean isDisplayed() {
        return seleniumElement.isDisplayed();
    }
    
    @Override
    public boolean isEnabled() {
        return seleniumElement.isEnabled();
    }
    
    @Override
    public boolean isSelected() {
        return seleniumElement.isSelected();
    }
    
    @Override
    public WebElement findElement(Locator locator) {
        org.openqa.selenium.WebElement element = seleniumElement.findElement(toSeleniumBy(locator));
        return new SeleniumWebElement(element);
    }
    
    @Override
    public List<WebElement> findElements(Locator locator) {
        return seleniumElement.findElements(toSeleniumBy(locator)).stream()
            .map(SeleniumWebElement::new)
            .collect(Collectors.toList());
    }
    
    /**
     * 将领域层 Locator 转换为 Selenium By
     * 
     * @param locator 领域层定位器
     * @return Selenium By 对象
     */
    private By toSeleniumBy(Locator locator) {
        return switch (locator.getType()) {
            case CSS -> By.cssSelector(locator.getValue());
            case XPATH -> By.xpath(locator.getValue());
            case ID -> By.id(locator.getValue());
            case CLASS_NAME -> By.className(locator.getValue());
        };
    }
    
    /**
     * 获取底层 Selenium WebElement（用于内部操作）
     */
    org.openqa.selenium.WebElement getSeleniumElement() {
        return seleniumElement;
    }
}
