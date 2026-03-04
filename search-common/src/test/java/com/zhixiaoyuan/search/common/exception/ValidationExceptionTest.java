package com.zhixiaoyuan.search.common.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ValidationException 单元测试
 * 
 * 测试参数校验异常的构造和字段访问
 * 验收标准 1.4: 搜索查询为空、过长、包含非法字符或触发 SQLi/XSS 风险规则时，
 *              系统 SHALL 拦截并返回校验错误（ValidationError）
 * 
 * @author Search Automation Team
 */
@DisplayName("ValidationException 单元测试")
class ValidationExceptionTest {
    
    @Test
    @DisplayName("测试简单构造函数 - 仅消息")
    void testSimpleConstructor() {
        // Given
        String message = "参数校验失败";
        
        // When
        ValidationException exception = new ValidationException(message);
        
        // Then
        assertEquals(message, exception.getMessage());
        assertNull(exception.getFieldName());
        assertNull(exception.getRejectedValue());
        assertEquals(1, exception.getValidationErrors().size());
        assertEquals(message, exception.getValidationErrors().get(0));
        assertEquals(ValidationException.ERROR_CODE, exception.getErrorCode());
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
    
    @Test
    @DisplayName("测试构造函数 - 字段名、拒绝值和消息")
    void testConstructorWithFieldAndValue() {
        // Given
        String fieldName = "keyword";
        String rejectedValue = "";
        String message = "关键词不能为空";
        
        // When
        ValidationException exception = new ValidationException(
            fieldName, rejectedValue, message
        );
        
        // Then
        assertEquals(fieldName, exception.getFieldName());
        assertEquals(rejectedValue, exception.getRejectedValue());
        assertEquals(1, exception.getValidationErrors().size());
        assertEquals(message, exception.getValidationErrors().get(0));
    }
    
    @Test
    @DisplayName("测试构造函数 - 多个校验错误")
    void testConstructorWithMultipleErrors() {
        // Given
        String fieldName = "keyword";
        String rejectedValue = "<script>alert('xss')</script>";
        List<String> errors = Arrays.asList(
            "关键词包含非法字符",
            "关键词可能包含 XSS 攻击代码"
        );
        
        // When
        ValidationException exception = new ValidationException(
            fieldName, rejectedValue, errors
        );
        
        // Then
        assertEquals(fieldName, exception.getFieldName());
        assertEquals(rejectedValue, exception.getRejectedValue());
        assertEquals(2, exception.getValidationErrors().size());
        assertTrue(exception.hasMultipleErrors());
        assertEquals(errors, exception.getValidationErrors());
    }
    
    @Test
    @DisplayName("测试错误消息格式 - 多个校验错误")
    void testErrorMessageFormatWithMultipleErrors() {
        // Given
        String fieldName = "keyword";
        String rejectedValue = "test";
        List<String> errors = Arrays.asList("错误1", "错误2");
        
        // When
        ValidationException exception = new ValidationException(
            fieldName, rejectedValue, errors
        );
        
        // Then
        String expectedMessage = String.format(
            "参数校验失败 [字段=%s, 错误数=%d]", fieldName, errors.size()
        );
        assertEquals(expectedMessage, exception.getMessage());
    }
    
    @Test
    @DisplayName("测试添加校验错误")
    void testAddValidationError() {
        // Given
        ValidationException exception = new ValidationException("初始错误");
        
        // When
        exception.addValidationError("额外错误1");
        exception.addValidationError("额外错误2");
        
        // Then
        assertEquals(3, exception.getValidationErrors().size());
        assertTrue(exception.hasMultipleErrors());
        assertTrue(exception.getValidationErrors().contains("初始错误"));
        assertTrue(exception.getValidationErrors().contains("额外错误1"));
        assertTrue(exception.getValidationErrors().contains("额外错误2"));
    }
    
    @Test
    @DisplayName("测试校验错误列表不可修改")
    void testValidationErrorsListIsUnmodifiable() {
        // Given
        ValidationException exception = new ValidationException("测试错误");
        
        // When & Then
        assertThrows(UnsupportedOperationException.class, () -> {
            exception.getValidationErrors().add("新错误");
        });
    }
    
    @Test
    @DisplayName("测试单个校验错误")
    void testSingleError() {
        // Given
        ValidationException exception = new ValidationException("单个错误");
        
        // Then
        assertFalse(exception.hasMultipleErrors());
    }
    
    @Test
    @DisplayName("测试异常为致命错误 - 不可重试")
    void testIsFatalError() {
        // Given
        ValidationException exception = new ValidationException("校验失败");
        
        // Then
        assertTrue(exception.isFatal());
        assertFalse(exception.isTransient());
    }
}
