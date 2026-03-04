package com.zhixiaoyuan.search.infrastructure.captcha;

import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.domain.driver.BrowserDriver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CaptchaResolver 单元测试
 * 
 * 测试验证码解析器的各种策略
 * 
 * @author Search Automation Team
 */
@ExtendWith(MockitoExtension.class)
class CaptchaResolverTest {
    
    @Mock
    private CaptchaResolverConfig config;
    
    @Mock
    private CaptchaSolverService solverService;
    
    @Mock
    private ManualInterventionQueue manualQueue;
    
    @Mock
    private BrowserDriver driver;
    
    private CaptchaResolver resolver;
    
    @BeforeEach
    void setUp() {
        resolver = new CaptchaResolver(config, solverService, manualQueue);
    }
    
    /**
     * 测试：人工介入策略 - 成功场景
     */
    @Test
    void testManualInterventionStrategy_Success() {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.MANUAL);
        when(config.getManualInterventionTimeoutSeconds()).thenReturn(300);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.takeScreenshot()).thenReturn(new byte[]{1, 2, 3});
        when(manualQueue.waitForResolution(anyString(), anyInt())).thenReturn(true);
        
        // When
        CaptchaResolutionResult result = resolver.resolve(
            driver,
            "google",
            CaptchaType.RECAPTCHA_V2
        );
        
        // Then
        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("manual", result.getSolver());
        
        verify(manualQueue).enqueue(any(ManualInterventionTask.class));
        verify(manualQueue).waitForResolution(anyString(), eq(300));
    }
    
    /**
     * 测试：人工介入策略 - 超时场景
     */
    @Test
    void testManualInterventionStrategy_Timeout() {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.MANUAL);
        when(config.getManualInterventionTimeoutSeconds()).thenReturn(300);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.takeScreenshot()).thenReturn(new byte[]{1, 2, 3});
        when(manualQueue.waitForResolution(anyString(), anyInt())).thenReturn(false);
        
        // When & Then
        assertThrows(CaptchaDetectedException.class, () -> {
            resolver.resolve(driver, "google", CaptchaType.RECAPTCHA_V2);
        });
        
        verify(manualQueue).enqueue(any(ManualInterventionTask.class));
        verify(manualQueue).waitForResolution(anyString(), eq(300));
    }
    
    /**
     * 测试：自动切换策略
     */
    @Test
    void testAutoSwitchStrategy() {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.AUTO_SWITCH);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.takeScreenshot()).thenReturn(new byte[]{1, 2, 3});
        when(driver.executeScript("return navigator.userAgent;"))
            .thenReturn("Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        
        // When & Then
        CaptchaDetectedException exception = assertThrows(
            CaptchaDetectedException.class,
            () -> resolver.resolve(driver, "google", CaptchaType.RECAPTCHA_V2)
        );
        
        assertEquals("google", exception.getEngineName());
        assertEquals("https://www.google.com/search?q=test", exception.getCurrentUrl());
        assertTrue(exception.hasScreenshot());
    }
    
    /**
     * 测试：2Captcha 策略 - 成功场景
     */
    @Test
    void testTwoCaptchaStrategy_Success() throws Exception {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.TWO_CAPTCHA);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.executeScript(anyString(), any()))
            .thenReturn("6LdqmVMUAAAAAPlqC0-KqYvsSlD8V8Y7eY5qBqQX");
        when(solverService.solve(eq("2captcha"), any(CaptchaParameters.class)))
            .thenReturn("03AGdBq24PBCbwiDRaS_MJ7owfaF...");
        when(driver.executeScript(contains("g-recaptcha-response"), anyString()))
            .thenReturn(null);
        
        // When
        CaptchaResolutionResult result = resolver.resolve(
            driver,
            "google",
            CaptchaType.RECAPTCHA_V2
        );
        
        // Then
        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("2captcha", result.getSolver());
        
        verify(solverService).solve(eq("2captcha"), any(CaptchaParameters.class));
    }
    
    /**
     * 测试：Anti-Captcha 策略 - 成功场景
     */
    @Test
    void testAntiCaptchaStrategy_Success() throws Exception {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.ANTI_CAPTCHA);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.executeScript(anyString(), any()))
            .thenReturn("6LdqmVMUAAAAAPlqC0-KqYvsSlD8V8Y7eY5qBqQX");
        when(solverService.solve(eq("anti-captcha"), any(CaptchaParameters.class)))
            .thenReturn("03AGdBq24PBCbwiDRaS_MJ7owfaF...");
        when(driver.executeScript(contains("g-recaptcha-response"), anyString()))
            .thenReturn(null);
        
        // When
        CaptchaResolutionResult result = resolver.resolve(
            driver,
            "google",
            CaptchaType.RECAPTCHA_V2
        );
        
        // Then
        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("anti-captcha", result.getSolver());
        
        verify(solverService).solve(eq("anti-captcha"), any(CaptchaParameters.class));
    }
    
    /**
     * 测试：自动化解决器失败场景
     */
    @Test
    void testAutomatedSolver_Failure() throws Exception {
        // Given
        when(config.getStrategy()).thenReturn(CaptchaResolverStrategy.TWO_CAPTCHA);
        when(driver.getCurrentUrl()).thenReturn("https://www.google.com/search?q=test");
        when(driver.takeScreenshot()).thenReturn(new byte[]{1, 2, 3});
        when(driver.executeScript(anyString(), any()))
            .thenReturn("6LdqmVMUAAAAAPlqC0-KqYvsSlD8V8Y7eY5qBqQX");
        when(solverService.solve(eq("2captcha"), any(CaptchaParameters.class)))
            .thenThrow(new Exception("API 错误"));
        
        // When & Then
        assertThrows(CaptchaDetectedException.class, () -> {
            resolver.resolve(driver, "google", CaptchaType.RECAPTCHA_V2);
        });
        
        verify(solverService).solve(eq("2captcha"), any(CaptchaParameters.class));
    }
}
