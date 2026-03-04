package com.zhixiaoyuan.search.infrastructure.validator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * RobotsTxtValidator 单元测试
 * 
 * 测试场景：
 * 1. 解析标准 robots.txt
 * 2. 验证 Disallow 规则
 * 3. 验证 Allow 规则优先级
 * 4. 验证通配符匹配
 * 5. 验证 User-Agent 特定规则
 * 6. 处理无效或缺失的 robots.txt
 */
@ExtendWith(MockitoExtension.class)
class RobotsTxtValidatorTest {
    
    @Mock
    private RestTemplate restTemplate;
    
    private RobotsTxtValidator validator;
    
    @BeforeEach
    void setUp() {
        validator = new RobotsTxtValidator(restTemplate);
    }
    
    @Test
    void testParseStandardRobotsTxt() {
        // 准备标准 robots.txt 内容
        String robotsTxt = """
            User-agent: *
            Disallow: /admin/
            Disallow: /private/
            Allow: /public/
            
            User-agent: Googlebot
            Disallow: /temp/
            Crawl-delay: 10
            """;
        
        when(restTemplate.getForObject(eq("https://example.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 测试通配符 User-Agent 规则
        assertFalse(validator.isAllowed("https://example.com/admin/page", "MyBot"));
        assertFalse(validator.isAllowed("https://example.com/private/data", "MyBot"));
        assertTrue(validator.isAllowed("https://example.com/public/page", "MyBot"));
        assertTrue(validator.isAllowed("https://example.com/", "MyBot"));
        
        // 测试 Googlebot 特定规则
        assertFalse(validator.isAllowed("https://example.com/temp/file", "Googlebot"));
        assertTrue(validator.isAllowed("https://example.com/admin/page", "Googlebot"));
    }
    
    @Test
    void testDisallowRules() {
        String robotsTxt = """
            User-agent: *
            Disallow: /admin/
            Disallow: /api/
            """;
        
        when(restTemplate.getForObject(eq("https://test1.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 应该被禁止
        assertFalse(validator.isAllowed("https://test1.com/admin/", "TestBot"));
        assertFalse(validator.isAllowed("https://test1.com/admin/users", "TestBot"));
        assertFalse(validator.isAllowed("https://test1.com/api/v1/data", "TestBot"));
        
        // 应该被允许
        assertTrue(validator.isAllowed("https://test1.com/", "TestBot"));
        assertTrue(validator.isAllowed("https://test1.com/public", "TestBot"));
    }
    
    @Test
    void testAllowRulesPriority() {
        // Allow 规则优先级高于 Disallow
        String robotsTxt = """
            User-agent: *
            Disallow: /admin/
            Allow: /admin/public/
            """;
        
        when(restTemplate.getForObject(eq("https://test2.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // /admin/ 被禁止
        assertFalse(validator.isAllowed("https://test2.com/admin/", "TestBot"));
        assertFalse(validator.isAllowed("https://test2.com/admin/private", "TestBot"));
        
        // /admin/public/ 被明确允许（优先级更高）
        assertTrue(validator.isAllowed("https://test2.com/admin/public/", "TestBot"));
        assertTrue(validator.isAllowed("https://test2.com/admin/public/page", "TestBot"));
    }
    
    @Test
    void testWildcardMatching() {
        String robotsTxt = """
            User-agent: *
            Disallow: /*.json$
            Disallow: /temp*
            Allow: /temp/public/
            """;
        
        when(restTemplate.getForObject(eq("https://test3.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 测试结尾通配符 $
        assertFalse(validator.isAllowed("https://test3.com/data.json", "TestBot"));
        assertFalse(validator.isAllowed("https://test3.com/api/config.json", "TestBot"));
        assertTrue(validator.isAllowed("https://test3.com/data.json.html", "TestBot"));
        
        // 测试前缀通配符 *
        assertFalse(validator.isAllowed("https://test3.com/temp", "TestBot"));
        assertFalse(validator.isAllowed("https://test3.com/temporary", "TestBot"));
        
        // Allow 规则优先
        assertTrue(validator.isAllowed("https://test3.com/temp/public/", "TestBot"));
    }
    
    @Test
    void testUserAgentSpecificRules() {
        String robotsTxt = """
            User-agent: *
            Disallow: /admin/
            
            User-agent: Googlebot
            Disallow: /private/
            Allow: /admin/
            
            User-agent: Bingbot
            Disallow: /
            """;
        
        when(restTemplate.getForObject(eq("https://test4.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 通配符规则
        assertFalse(validator.isAllowed("https://test4.com/admin/", "OtherBot"));
        assertTrue(validator.isAllowed("https://test4.com/private/", "OtherBot"));
        
        // Googlebot 特定规则
        assertTrue(validator.isAllowed("https://test4.com/admin/", "Googlebot"));
        assertFalse(validator.isAllowed("https://test4.com/private/", "Googlebot"));
        
        // Bingbot 禁止所有
        assertFalse(validator.isAllowed("https://test4.com/", "Bingbot"));
        assertFalse(validator.isAllowed("https://test4.com/public", "Bingbot"));
    }
    
    @Test
    void testMissingRobotsTxt() {
        // 模拟 robots.txt 不存在
        when(restTemplate.getForObject(eq("https://test5.com/robots.txt"), eq(String.class)))
            .thenThrow(new RuntimeException("404 Not Found"));
        
        // 默认允许所有访问
        assertTrue(validator.isAllowed("https://test5.com/admin/", "TestBot"));
        assertTrue(validator.isAllowed("https://test5.com/private/", "TestBot"));
    }
    
    @Test
    void testEmptyRobotsTxt() {
        when(restTemplate.getForObject(eq("https://test6.com/robots.txt"), eq(String.class)))
            .thenReturn("");
        
        // 空 robots.txt 默认允许所有
        assertTrue(validator.isAllowed("https://test6.com/admin/", "TestBot"));
    }
    
    @Test
    void testRobotsTxtWithComments() {
        String robotsTxt = """
            # 这是注释
            User-agent: *
            Disallow: /admin/  # 禁止访问管理页面
            # Disallow: /public/  # 这行被注释掉了
            Allow: /admin/public/
            """;
        
        when(restTemplate.getForObject(eq("https://test7.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        assertFalse(validator.isAllowed("https://test7.com/admin/", "TestBot"));
        assertTrue(validator.isAllowed("https://test7.com/admin/public/", "TestBot"));
        assertTrue(validator.isAllowed("https://test7.com/public/", "TestBot"));
    }
    
    @Test
    void testCacheClearing() {
        String robotsTxt = """
            User-agent: *
            Disallow: /admin/
            """;
        
        when(restTemplate.getForObject(eq("https://test8.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 第一次调用会获取 robots.txt
        assertFalse(validator.isAllowed("https://test8.com/admin/", "TestBot"));
        
        // 清除缓存
        validator.clearCache();
        
        // 再次调用应该重新获取
        assertFalse(validator.isAllowed("https://test8.com/admin/", "TestBot"));
    }
    
    @Test
    void testInvalidUrl() {
        // 无效 URL 应该默认允许
        assertTrue(validator.isAllowed("not-a-valid-url", "TestBot"));
    }
    
    @Test
    void testRootPathAccess() {
        String robotsTxt = """
            User-agent: *
            Disallow: /
            """;
        
        when(restTemplate.getForObject(eq("https://test9.com/robots.txt"), eq(String.class)))
            .thenReturn(robotsTxt);
        
        // 禁止所有路径
        assertFalse(validator.isAllowed("https://test9.com/", "TestBot"));
        assertFalse(validator.isAllowed("https://test9.com/page", "TestBot"));
    }
    
    @Test
    void testPathPatternMatching() {
        // 测试内部 PathPattern 类的匹配逻辑
        RobotsTxtValidator.PathPattern pattern1 = 
            new RobotsTxtValidator.PathPattern("/admin/");
        assertTrue(pattern1.matches("/admin/"));
        assertTrue(pattern1.matches("/admin/users"));
        assertFalse(pattern1.matches("/public/"));
        
        RobotsTxtValidator.PathPattern pattern2 = 
            new RobotsTxtValidator.PathPattern("/*.json$");
        assertTrue(pattern2.matches("/data.json"));
        assertFalse(pattern2.matches("/data.json.bak"));
        
        RobotsTxtValidator.PathPattern pattern3 = 
            new RobotsTxtValidator.PathPattern("/temp*");
        assertTrue(pattern3.matches("/temp"));
        assertTrue(pattern3.matches("/temporary"));
        assertTrue(pattern3.matches("/temp/file"));
        assertFalse(pattern3.matches("/other"));
    }
}
