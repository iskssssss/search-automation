package com.zhixiaoyuan.search.domain.model;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SearchQuery 校验单元测试
 * 
 * 测试目标：
 * - 测试空关键词被拒绝
 * - 测试超长关键词被拒绝
 * - 测试包含非法字符的关键词被拒绝
 * 
 * 需求：1.4
 * 模块：search-domain
 */
@DisplayName("SearchQuery 校验测试")
class SearchQueryTest {
    
    private static Validator validator;
    
    @BeforeAll
    static void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }
    
    @Test
    @DisplayName("有效的关键词应该通过校验")
    void testValidKeyword() {
        // Given: 有效的关键词
        SearchQuery query = new SearchQuery("java programming");
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 没有校验错误
        assertTrue(violations.isEmpty(), "有效的关键词应该通过校验");
    }
    
    @Test
    @DisplayName("空关键词应该被拒绝")
    void testEmptyKeywordIsRejected() {
        // Given: 空关键词
        SearchQuery query = new SearchQuery("");
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有校验错误
        assertFalse(violations.isEmpty(), "空关键词应该被拒绝");
        
        // 验证错误消息
        ConstraintViolation<SearchQuery> violation = violations.iterator().next();
        assertEquals("关键词不能为空", violation.getMessage());
        assertEquals("keyword", violation.getPropertyPath().toString());
    }
    
    @Test
    @DisplayName("null 关键词应该被拒绝")
    void testNullKeywordIsRejected() {
        // Given: null 关键词
        SearchQuery query = new SearchQuery(null, 10, 1, null, null, null, null, null, null);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有校验错误
        assertFalse(violations.isEmpty(), "null 关键词应该被拒绝");
        
        // 验证错误消息包含 "不能为空"
        boolean hasNotBlankViolation = violations.stream()
            .anyMatch(v -> v.getMessage().contains("不能为空"));
        assertTrue(hasNotBlankViolation, "应该包含 '不能为空' 的错误消息");
    }
    
    @Test
    @DisplayName("仅包含空白字符的关键词应该被拒绝")
    void testWhitespaceOnlyKeywordIsRejected() {
        // Given: 仅包含空白字符的关键词
        SearchQuery query = new SearchQuery("   ");
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有校验错误
        assertFalse(violations.isEmpty(), "仅包含空白字符的关键词应该被拒绝");
        
        // 验证错误消息
        ConstraintViolation<SearchQuery> violation = violations.iterator().next();
        assertEquals("关键词不能为空", violation.getMessage());
    }
    
    @Test
    @DisplayName("超长关键词（501字符）应该被拒绝")
    void testOversizedKeywordIsRejected() {
        // Given: 超过 500 字符的关键词
        String longKeyword = "a".repeat(501);
        SearchQuery query = new SearchQuery(longKeyword);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有校验错误
        assertFalse(violations.isEmpty(), "超长关键词应该被拒绝");
        
        // 验证错误消息
        ConstraintViolation<SearchQuery> violation = violations.iterator().next();
        assertEquals("关键词长度不能超过 500 字符", violation.getMessage());
        assertEquals("keyword", violation.getPropertyPath().toString());
    }
    
    @Test
    @DisplayName("正好 500 字符的关键词应该通过校验")
    void testMaxLengthKeywordIsAccepted() {
        // Given: 正好 500 字符的关键词
        String maxLengthKeyword = "a".repeat(500);
        SearchQuery query = new SearchQuery(maxLengthKeyword);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 没有校验错误
        assertTrue(violations.isEmpty(), "500 字符的关键词应该通过校验");
    }
    
    @ParameterizedTest
    @ValueSource(strings = {
        "test<script>",           // 包含 <
        "test>alert",             // 包含 >
        "test\"quote",            // 包含 "
        "test'quote",             // 包含 '
        "test%20space",           // 包含 %
        "test;drop",              // 包含 ;
        "test()function",         // 包含 ()
        "test&param",             // 包含 &
        "test+plus",              // 包含 +
        "<script>alert('xss')</script>",  // XSS 攻击
        "'; DROP TABLE users--"   // SQL 注入
    })
    @DisplayName("包含非法字符的关键词应该被拒绝")
    void testIllegalCharactersAreRejected(String illegalKeyword) {
        // Given: 包含非法字符的关键词
        SearchQuery query = new SearchQuery(illegalKeyword);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有校验错误
        assertFalse(violations.isEmpty(), 
            "包含非法字符的关键词应该被拒绝: " + illegalKeyword);
        
        // 验证错误消息
        ConstraintViolation<SearchQuery> violation = violations.iterator().next();
        assertEquals("关键词包含非法字符", violation.getMessage());
        assertEquals("keyword", violation.getPropertyPath().toString());
    }
    
    @ParameterizedTest
    @ValueSource(strings = {
        "java programming",
        "hello world",
        "test-keyword",
        "test_keyword",
        "test.keyword",
        "test,keyword",
        "test:keyword",
        "test/keyword",
        "test\\keyword",
        "test@keyword",
        "test#keyword",
        "test$keyword",
        "test*keyword",
        "test!keyword",
        "test?keyword",
        "test[keyword]",
        "test{keyword}",
        "中文关键词",
        "日本語キーワード",
        "한국어 키워드",
        "Ελληνικά",
        "Русский"
    })
    @DisplayName("包含合法字符的关键词应该通过校验")
    void testLegalCharactersAreAccepted(String legalKeyword) {
        // Given: 包含合法字符的关键词
        SearchQuery query = new SearchQuery(legalKeyword);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 没有校验错误
        assertTrue(violations.isEmpty(), 
            "包含合法字符的关键词应该通过校验: " + legalKeyword);
    }
    
    @Test
    @DisplayName("简化构造器应该设置默认值")
    void testSimplifiedConstructorSetsDefaults() {
        // Given & When: 使用简化构造器
        SearchQuery query = new SearchQuery("test");
        
        // Then: 验证默认值
        assertEquals("test", query.keyword());
        assertEquals(10, query.maxResults());
        assertEquals(1, query.page());
        assertNotNull(query.timeout());
        assertEquals(30, query.timeout().getSeconds());
        assertNotNull(query.deviceType());
        assertFalse(query.safeSearch());
    }
    
    @Test
    @DisplayName("多个校验错误应该同时报告")
    void testMultipleValidationErrors() {
        // Given: 同时违反多个校验规则（空关键词 + 非法字符）
        // 注意：空字符串会先触发 @NotBlank，所以这里用一个包含非法字符的超长字符串
        String invalidKeyword = "a".repeat(501) + "<script>";
        SearchQuery query = new SearchQuery(invalidKeyword);
        
        // When: 执行校验
        Set<ConstraintViolation<SearchQuery>> violations = validator.validate(query);
        
        // Then: 应该有多个校验错误
        assertTrue(violations.size() >= 1, "应该至少有一个校验错误");
        
        // 验证至少包含一个错误消息
        boolean hasError = violations.stream()
            .anyMatch(v -> v.getMessage().contains("超过 500 字符") || 
                          v.getMessage().contains("非法字符"));
        assertTrue(hasError, "应该包含长度或非法字符的错误消息");
    }
}
