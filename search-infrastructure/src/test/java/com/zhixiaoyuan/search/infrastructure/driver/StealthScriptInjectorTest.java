package com.zhixiaoyuan.search.infrastructure.driver;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StealthScriptInjector 单元测试
 * 
 * 测试 Stealth 脚本生成功能
 */
class StealthScriptInjectorTest {
    
    private StealthScriptInjector injector;
    
    @BeforeEach
    void setUp() {
        injector = new StealthScriptInjector();
    }
    
    @Test
    void testGenerateStealthScript_shouldReturnNonEmptyScript() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertNotNull(script, "生成的脚本不应为 null");
        assertFalse(script.isEmpty(), "生成的脚本不应为空");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainWebDriverHiding() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("navigator.webdriver"), 
            "脚本应包含 navigator.webdriver 掩盖逻辑");
        assertTrue(script.contains("Object.defineProperty"), 
            "脚本应使用 Object.defineProperty");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainCanvasRandomization() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("Canvas"), 
            "脚本应包含 Canvas 指纹随机化逻辑");
        assertTrue(script.contains("toDataURL") || script.contains("getImageData"), 
            "脚本应重写 Canvas 相关方法");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainWebGLRandomization() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("WebGL"), 
            "脚本应包含 WebGL 指纹随机化逻辑");
        assertTrue(script.contains("getParameter"), 
            "脚本应重写 getParameter 方法");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainChromeObjectSpoofing() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("window.chrome"), 
            "脚本应包含 Chrome 对象伪造逻辑");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainPermissionsAPISpoofing() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("navigator.permissions"), 
            "脚本应包含 Permissions API 伪造逻辑");
    }
    
    @Test
    void testGenerateStealthScript_shouldContainPluginsSpoofing() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        assertTrue(script.contains("plugins") || script.contains("mimeTypes"), 
            "脚本应包含 Plugins 伪造逻辑");
        assertTrue(script.contains("Chrome PDF"), 
            "脚本应伪造 Chrome PDF Plugin");
    }
    
    @Test
    void testGenerateStealthScript_shouldBeValidJavaScript() {
        // When
        String script = injector.generateStealthScript();
        
        // Then
        // 基本的 JavaScript 语法检查
        assertFalse(script.contains("undefined undefined"), 
            "脚本不应包含明显的语法错误");
        
        // 检查括号匹配
        long openBraces = script.chars().filter(ch -> ch == '{').count();
        long closeBraces = script.chars().filter(ch -> ch == '}').count();
        assertEquals(openBraces, closeBraces, 
            "脚本中的大括号应该匹配");
        
        long openParens = script.chars().filter(ch -> ch == '(').count();
        long closeParens = script.chars().filter(ch -> ch == ')').count();
        assertEquals(openParens, closeParens, 
            "脚本中的小括号应该匹配");
    }
    
    @Test
    void testGenerateStealthScript_shouldGenerateDifferentScriptsForRandomization() {
        // When
        String script1 = injector.generateStealthScript();
        String script2 = injector.generateStealthScript();
        
        // Then
        // 由于包含随机化逻辑，两次生成的脚本应该不完全相同
        // 但核心结构应该相似
        assertNotEquals(script1, script2, 
            "由于随机化，两次生成的脚本应该不同");
        
        // 但都应该包含核心功能
        assertTrue(script1.contains("navigator.webdriver"));
        assertTrue(script2.contains("navigator.webdriver"));
    }
}
