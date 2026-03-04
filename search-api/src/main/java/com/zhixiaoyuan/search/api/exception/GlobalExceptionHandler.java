package com.zhixiaoyuan.search.api.exception;

import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.common.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 
 * 统一处理系统中的各类异常，并返回标准化的错误响应。
 * 
 * 验收标准：
 * - 1.4: 搜索查询为空、过长、包含非法字符时返回校验错误
 * - 4.1: 页面加载超时时触发 TimeoutError
 * - 4.4: 检测到验证码时抛出 CaptchaDetectedError
 * 
 * @author Search Automation Team
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    /**
     * 处理参数校验异常（返回 400 Bad Request）
     * 
     * @param ex ValidationException 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            ValidationException ex, 
            WebRequest request) {
        
        logger.warn("参数校验失败: {}", ex.getMessage());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error(HttpStatus.BAD_REQUEST.getReasonPhrase())
                .message(ex.getMessage())
                .errorCode(ex.getErrorCode())
                .path(extractPath(request))
                .details(buildValidationDetails(ex))
                .build();
        
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(errorResponse);
    }
    
    /**
     * 处理验证码检测异常（返回 503 Service Unavailable）
     * 
     * @param ex CaptchaDetectedException 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(CaptchaDetectedException.class)
    public ResponseEntity<ErrorResponse> handleCaptchaDetectedException(
            CaptchaDetectedException ex, 
            WebRequest request) {
        
        logger.error("检测到验证码: 引擎={}, URL={}", ex.getEngineName(), ex.getCurrentUrl());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                .error(HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase())
                .message(ex.getMessage())
                .errorCode(ex.getErrorCode())
                .path(extractPath(request))
                .details(buildCaptchaDetails(ex))
                .build();
        
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(errorResponse);
    }
    
    /**
     * 处理搜索超时异常（返回 504 Gateway Timeout）
     * 
     * @param ex SearchTimeoutException 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(SearchTimeoutException.class)
    public ResponseEntity<ErrorResponse> handleSearchTimeoutException(
            SearchTimeoutException ex, 
            WebRequest request) {
        
        logger.error("搜索操作超时: 类型={}, 超时时长={}秒", 
                ex.getTimeoutType(), ex.getTimeoutSeconds());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.GATEWAY_TIMEOUT.value())
                .error(HttpStatus.GATEWAY_TIMEOUT.getReasonPhrase())
                .message(ex.getMessage())
                .errorCode(ex.getErrorCode())
                .path(extractPath(request))
                .details(buildTimeoutDetails(ex))
                .build();
        
        return ResponseEntity
                .status(HttpStatus.GATEWAY_TIMEOUT)
                .body(errorResponse);
    }
    
    /**
     * 处理适配器未找到异常（返回 404 Not Found）
     * 
     * @param ex AdapterNotFoundException 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(AdapterNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAdapterNotFoundException(
            AdapterNotFoundException ex, 
            WebRequest request) {
        
        logger.error("适配器未找到: 引擎={}, 版本={}", 
                ex.getEngineName(), ex.getRequestedVersion());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.NOT_FOUND.value())
                .error(HttpStatus.NOT_FOUND.getReasonPhrase())
                .message(ex.getMessage())
                .errorCode(ex.getErrorCode())
                .path(extractPath(request))
                .details(buildAdapterNotFoundDetails(ex))
                .build();
        
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(errorResponse);
    }
    
    /**
     * 处理 Spring Validation 异常（返回 400 Bad Request）
     * 
     * @param ex MethodArgumentNotValidException 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex, 
            WebRequest request) {
        
        logger.warn("方法参数校验失败: {} 个错误", ex.getBindingResult().getErrorCount());
        
        List<String> validationErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> String.format("%s: %s", error.getField(), error.getDefaultMessage()))
                .collect(Collectors.toList());
        
        Map<String, Object> details = new HashMap<>();
        details.put("validationErrors", validationErrors);
        details.put("errorCount", validationErrors.size());
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error(HttpStatus.BAD_REQUEST.getReasonPhrase())
                .message("参数校验失败")
                .errorCode("VALIDATION_FAILED")
                .path(extractPath(request))
                .details(details)
                .build();
        
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(errorResponse);
    }
    
    /**
     * 处理通用异常（返回 500 Internal Server Error）
     * 
     * @param ex Exception 异常
     * @param request Web 请求
     * @return 错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, 
            WebRequest request) {
        
        logger.error("未处理的异常", ex);
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase())
                .message("服务器内部错误")
                .errorCode("INTERNAL_ERROR")
                .path(extractPath(request))
                .details(Map.of("exceptionType", ex.getClass().getSimpleName()))
                .build();
        
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(errorResponse);
    }
    
    /**
     * 构建校验异常详情
     */
    private Map<String, Object> buildValidationDetails(ValidationException ex) {
        Map<String, Object> details = new HashMap<>();
        
        if (ex.getFieldName() != null) {
            details.put("fieldName", ex.getFieldName());
        }
        
        if (ex.getRejectedValue() != null) {
            details.put("rejectedValue", ex.getRejectedValue());
        }
        
        details.put("validationErrors", ex.getValidationErrors());
        details.put("errorCount", ex.getValidationErrors().size());
        
        return details;
    }
    
    /**
     * 构建验证码异常详情
     */
    private Map<String, Object> buildCaptchaDetails(CaptchaDetectedException ex) {
        Map<String, Object> details = new HashMap<>();
        details.put("engineName", ex.getEngineName());
        details.put("currentUrl", ex.getCurrentUrl());
        details.put("hasScreenshot", ex.hasScreenshot());
        details.put("retryable", false);
        details.put("suggestion", "请稍后重试或联系管理员");
        
        return details;
    }
    
    /**
     * 构建超时异常详情
     */
    private Map<String, Object> buildTimeoutDetails(SearchTimeoutException ex) {
        Map<String, Object> details = new HashMap<>();
        details.put("timeoutType", ex.getTimeoutType().name());
        details.put("timeoutSeconds", ex.getTimeoutSeconds());
        details.put("hasScreenshot", ex.hasScreenshot());
        details.put("hasDomSnapshot", ex.hasDomSnapshot());
        details.put("retryable", ex.isTransient());
        details.put("suggestion", "请稍后重试");
        
        return details;
    }
    
    /**
     * 构建适配器未找到异常详情
     */
    private Map<String, Object> buildAdapterNotFoundDetails(AdapterNotFoundException ex) {
        Map<String, Object> details = new HashMap<>();
        details.put("engineName", ex.getEngineName());
        
        if (ex.hasRequestedVersion()) {
            details.put("requestedVersion", ex.getRequestedVersion());
        }
        
        details.put("suggestion", "请检查搜索引擎名称是否正确");
        
        return details;
    }
    
    /**
     * 从 WebRequest 中提取请求路径
     */
    private String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}
