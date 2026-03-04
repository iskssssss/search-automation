package com.zhixiaoyuan.search.api.exception;

import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.common.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * GlobalExceptionHandler 单元测试
 * 
 * 测试全局异常处理器对各类异常的处理逻辑和返回的 HTTP 状态码。
 * 
 * @author Search Automation Team
 */
@DisplayName("全局异常处理器测试")
class GlobalExceptionHandlerTest {
    
    private GlobalExceptionHandler exceptionHandler;
    private WebRequest mockRequest;
    
    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        mockRequest = mock(WebRequest.class);
        when(mockRequest.getDescription(false)).thenReturn("uri=/api/v1/search");
    }
    
    @Test
    @DisplayName("处理 ValidationException 应返回 400 Bad Request")
    void handleValidationException_ShouldReturn400() {
        // Given
        ValidationException exception = new ValidationException(
            "keyword", 
            "", 
            "关键词不能为空"
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(400, errorResponse.getStatus());
        assertEquals("VALIDATION_FAILED", errorResponse.getErrorCode());
        assertEquals("/api/v1/search", errorResponse.getPath());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals("keyword", details.get("fieldName"));
        assertEquals("", details.get("rejectedValue"));
        assertTrue(details.containsKey("validationErrors"));
    }
    
    @Test
    @DisplayName("处理 CaptchaDetectedException 应返回 503 Service Unavailable")
    void handleCaptchaDetectedException_ShouldReturn503() {
        // Given
        CaptchaDetectedException exception = new CaptchaDetectedException(
            "google", 
            "https://www.google.com/sorry"
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleCaptchaDetectedException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(503, errorResponse.getStatus());
        assertEquals("CAPTCHA_DETECTED", errorResponse.getErrorCode());
        assertEquals("/api/v1/search", errorResponse.getPath());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals("google", details.get("engineName"));
        assertEquals("https://www.google.com/sorry", details.get("currentUrl"));
        assertEquals(false, details.get("hasScreenshot"));
        assertEquals(false, details.get("retryable"));
    }
    
    @Test
    @DisplayName("处理 SearchTimeoutException 应返回 504 Gateway Timeout")
    void handleSearchTimeoutException_ShouldReturn504() {
        // Given
        SearchTimeoutException exception = new SearchTimeoutException(
            SearchTimeoutException.TimeoutType.PAGE_LOAD, 
            30
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleSearchTimeoutException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(504, errorResponse.getStatus());
        assertEquals("SEARCH_TIMEOUT", errorResponse.getErrorCode());
        assertEquals("/api/v1/search", errorResponse.getPath());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals("PAGE_LOAD", details.get("timeoutType"));
        assertEquals(30L, details.get("timeoutSeconds"));
        assertEquals(false, details.get("hasScreenshot"));
        assertEquals(false, details.get("hasDomSnapshot"));
        assertEquals(true, details.get("retryable"));
    }
    
    @Test
    @DisplayName("处理 AdapterNotFoundException 应返回 404 Not Found")
    void handleAdapterNotFoundException_ShouldReturn404() {
        // Given
        AdapterNotFoundException exception = new AdapterNotFoundException(
            "yahoo", 
            "1.0"
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAdapterNotFoundException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(404, errorResponse.getStatus());
        assertEquals("ADAPTER_NOT_FOUND", errorResponse.getErrorCode());
        assertEquals("/api/v1/search", errorResponse.getPath());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals("yahoo", details.get("engineName"));
        assertEquals("1.0", details.get("requestedVersion"));
    }
    
    @Test
    @DisplayName("处理 MethodArgumentNotValidException 应返回 400 Bad Request")
    void handleMethodArgumentNotValidException_ShouldReturn400() {
        // Given
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fieldError1 = new FieldError("searchRequest", "keyword", "关键词不能为空");
        FieldError fieldError2 = new FieldError("searchRequest", "maxResults", "最大结果数必须大于0");
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError1, fieldError2));
        
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(
            null, 
            bindingResult
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleMethodArgumentNotValidException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(400, errorResponse.getStatus());
        assertEquals("VALIDATION_FAILED", errorResponse.getErrorCode());
        assertEquals("参数校验失败", errorResponse.getMessage());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals(2, details.get("errorCount"));
        
        @SuppressWarnings("unchecked")
        List<String> validationErrors = (List<String>) details.get("validationErrors");
        assertEquals(2, validationErrors.size());
        assertTrue(validationErrors.stream().anyMatch(e -> e.contains("keyword")));
        assertTrue(validationErrors.stream().anyMatch(e -> e.contains("maxResults")));
    }
    
    @Test
    @DisplayName("处理通用 Exception 应返回 500 Internal Server Error")
    void handleGenericException_ShouldReturn500() {
        // Given
        Exception exception = new RuntimeException("未预期的错误");
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleGenericException(
            exception, 
            mockRequest
        );
        
        // Then
        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        assertEquals(500, errorResponse.getStatus());
        assertEquals("INTERNAL_ERROR", errorResponse.getErrorCode());
        assertEquals("服务器内部错误", errorResponse.getMessage());
        
        Map<String, Object> details = errorResponse.getDetails();
        assertNotNull(details);
        assertEquals("RuntimeException", details.get("exceptionType"));
    }
    
    @Test
    @DisplayName("ValidationException 包含多个校验错误时应正确处理")
    void handleValidationException_WithMultipleErrors_ShouldIncludeAllErrors() {
        // Given
        ValidationException exception = new ValidationException(
            "keyword", 
            "test<script>", 
            List.of(
                "关键词包含非法字符",
                "关键词可能包含 XSS 攻击代码"
            )
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationException(
            exception, 
            mockRequest
        );
        
        // Then
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        
        Map<String, Object> details = errorResponse.getDetails();
        assertEquals(2, details.get("errorCount"));
        
        @SuppressWarnings("unchecked")
        List<String> validationErrors = (List<String>) details.get("validationErrors");
        assertEquals(2, validationErrors.size());
        assertTrue(validationErrors.contains("关键词包含非法字符"));
        assertTrue(validationErrors.contains("关键词可能包含 XSS 攻击代码"));
    }
    
    @Test
    @DisplayName("CaptchaDetectedException 包含截图时应标记 hasScreenshot 为 true")
    void handleCaptchaDetectedException_WithScreenshot_ShouldMarkHasScreenshot() {
        // Given
        byte[] screenshot = new byte[]{1, 2, 3, 4, 5};
        CaptchaDetectedException exception = new CaptchaDetectedException(
            "google", 
            "https://www.google.com/sorry",
            screenshot
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleCaptchaDetectedException(
            exception, 
            mockRequest
        );
        
        // Then
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        
        Map<String, Object> details = errorResponse.getDetails();
        assertEquals(true, details.get("hasScreenshot"));
    }
    
    @Test
    @DisplayName("SearchTimeoutException 包含截图和 DOM 快照时应正确标记")
    void handleSearchTimeoutException_WithScreenshotAndDom_ShouldMarkBothFlags() {
        // Given
        byte[] screenshot = new byte[]{1, 2, 3};
        String domSnapshot = "<html><body>Test</body></html>";
        SearchTimeoutException exception = new SearchTimeoutException(
            SearchTimeoutException.TimeoutType.ELEMENT_WAIT, 
            10,
            screenshot,
            domSnapshot
        );
        
        // When
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleSearchTimeoutException(
            exception, 
            mockRequest
        );
        
        // Then
        ErrorResponse errorResponse = response.getBody();
        assertNotNull(errorResponse);
        
        Map<String, Object> details = errorResponse.getDetails();
        assertEquals(true, details.get("hasScreenshot"));
        assertEquals(true, details.get("hasDomSnapshot"));
    }
}
