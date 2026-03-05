package com.zhixiaoyuan.search.infrastructure.driver;

import com.zhixiaoyuan.search.domain.driver.WebElement;
import com.zhixiaoyuan.search.domain.model.Locator;
import com.zhixiaoyuan.search.infrastructure.driver.impl.SeleniumWebElement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.openqa.selenium.By;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * SeleniumWebElement 单元测试
 * 
 * 测试 WebElement 接口的 Selenium 实现
 */
class SeleniumWebElementTest {
    
    @Mock
    private org.openqa.selenium.WebElement mockSeleniumElement;
    
    private SeleniumWebElement webElement;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        webElement = new SeleniumWebElement(mockSeleniumElement);
    }
    
    @Test
    void testClick() {
        // When
        webElement.click();
        
        // Then
        verify(mockSeleniumElement, times(1)).click();
    }
    
    @Test
    void testSendKeys() {
        // Given
        String text = "测试文本";
        
        // When
        webElement.sendKeys(text);
        
        // Then
        verify(mockSeleniumElement, times(1)).sendKeys(text);
    }
    
    @Test
    void testClear() {
        // When
        webElement.clear();
        
        // Then
        verify(mockSeleniumElement, times(1)).clear();
    }
    
    @Test
    void testGetText() {
        // Given
        String expectedText = "元素文本";
        when(mockSeleniumElement.getText()).thenReturn(expectedText);
        
        // When
        String actualText = webElement.getText();
        
        // Then
        assertEquals(expectedText, actualText);
        verify(mockSeleniumElement, times(1)).getText();
    }
    
    @Test
    void testGetAttribute() {
        // Given
        String attributeName = "href";
        String expectedValue = "https://example.com";
        when(mockSeleniumElement.getAttribute(attributeName)).thenReturn(expectedValue);
        
        // When
        String actualValue = webElement.getAttribute(attributeName);
        
        // Then
        assertEquals(expectedValue, actualValue);
        verify(mockSeleniumElement, times(1)).getAttribute(attributeName);
    }
    
    @Test
    void testGetCssValue() {
        // Given
        String propertyName = "color";
        String expectedValue = "rgb(255, 0, 0)";
        when(mockSeleniumElement.getCssValue(propertyName)).thenReturn(expectedValue);
        
        // When
        String actualValue = webElement.getCssValue(propertyName);
        
        // Then
        assertEquals(expectedValue, actualValue);
        verify(mockSeleniumElement, times(1)).getCssValue(propertyName);
    }
    
    @Test
    void testIsDisplayed() {
        // Given
        when(mockSeleniumElement.isDisplayed()).thenReturn(true);
        
        // When
        boolean displayed = webElement.isDisplayed();
        
        // Then
        assertTrue(displayed);
        verify(mockSeleniumElement, times(1)).isDisplayed();
    }
    
    @Test
    void testIsEnabled() {
        // Given
        when(mockSeleniumElement.isEnabled()).thenReturn(true);
        
        // When
        boolean enabled = webElement.isEnabled();
        
        // Then
        assertTrue(enabled);
        verify(mockSeleniumElement, times(1)).isEnabled();
    }
    
    @Test
    void testIsSelected() {
        // Given
        when(mockSeleniumElement.isSelected()).thenReturn(false);
        
        // When
        boolean selected = webElement.isSelected();
        
        // Then
        assertFalse(selected);
        verify(mockSeleniumElement, times(1)).isSelected();
    }
    
    @Test
    void testFindElement() {
        // Given
        Locator locator = Locator.css("div.child");
        org.openqa.selenium.WebElement mockChildElement = mock(org.openqa.selenium.WebElement.class);
        when(mockSeleniumElement.findElement(any(By.class))).thenReturn(mockChildElement);
        
        // When
        WebElement childElement = webElement.findElement(locator);
        
        // Then
        assertNotNull(childElement);
        verify(mockSeleniumElement, times(1)).findElement(any(By.class));
    }
    
    @Test
    void testFindElements() {
        // Given
        Locator locator = Locator.css("div.item");
        org.openqa.selenium.WebElement mockElement1 = mock(org.openqa.selenium.WebElement.class);
        org.openqa.selenium.WebElement mockElement2 = mock(org.openqa.selenium.WebElement.class);
        when(mockSeleniumElement.findElements(any(By.class)))
            .thenReturn(Arrays.asList(mockElement1, mockElement2));
        
        // When
        List<WebElement> elements = webElement.findElements(locator);
        
        // Then
        assertEquals(2, elements.size());
        verify(mockSeleniumElement, times(1)).findElements(any(By.class));
    }
}
