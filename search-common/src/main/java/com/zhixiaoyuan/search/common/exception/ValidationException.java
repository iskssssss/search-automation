package com.zhixiaoyuan.search.common.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 参数校验异常（致命错误，不可重试）
 * 
 * 当搜索查询参数不符合校验规则时抛出此异常。
 * 此异常为致命错误，需要修正输入参数。
 * 
 * 验收标准 1.4: 搜索查询为空、过长、包含非法字符或触发 SQLi/XSS 风险规则时，
 *              系统 SHALL 拦截并返回校验错误（ValidationError）
 * 
 * @author Search Automation Team
 */
public class ValidationException extends SearchAutomationException {
    
    /**
     * 错误码常量
     */
    public static final String ERROR_CODE = "VALIDATION_FAILED";
    
    /**
     * 校验失败的字段名
     */
    private final String fieldName;
    
    /**
     * 校验失败的值
     */
    private final Object rejectedValue;
    
    /**
     * 校验错误列表
     */
    private final List<String> validationErrors;
    
    /**
     * 构造函数
     * 
     * @param message 错误消息
     */
    public ValidationException(String message) {
        this(null, null, message);
    }
    
    /**
     * 构造函数
     * 
     * @param fieldName 校验失败的字段名
     * @param rejectedValue 校验失败的值
     * @param message 错误消息
     */
    public ValidationException(String fieldName, Object rejectedValue, String message) {
        super(
            message,
            ERROR_CODE,
            false  // 致命错误，不可重试
        );
        this.fieldName = fieldName;
        this.rejectedValue = rejectedValue;
        this.validationErrors = new ArrayList<>();
        this.validationErrors.add(message);
    }
    
    /**
     * 构造函数（多个校验错误）
     * 
     * @param fieldName 校验失败的字段名
     * @param rejectedValue 校验失败的值
     * @param validationErrors 校验错误列表
     */
    public ValidationException(String fieldName, Object rejectedValue, List<String> validationErrors) {
        super(
            String.format("参数校验失败 [字段=%s, 错误数=%d]", fieldName, validationErrors.size()),
            ERROR_CODE,
            false  // 致命错误，不可重试
        );
        this.fieldName = fieldName;
        this.rejectedValue = rejectedValue;
        this.validationErrors = new ArrayList<>(validationErrors);
    }
    
    /**
     * 获取校验失败的字段名
     * 
     * @return 字段名（可能为 null）
     */
    public String getFieldName() {
        return fieldName;
    }
    
    /**
     * 获取校验失败的值
     * 
     * @return 校验失败的值（可能为 null）
     */
    public Object getRejectedValue() {
        return rejectedValue;
    }
    
    /**
     * 获取校验错误列表
     * 
     * @return 校验错误列表（不可修改）
     */
    public List<String> getValidationErrors() {
        return Collections.unmodifiableList(validationErrors);
    }
    
    /**
     * 添加校验错误
     * 
     * @param error 校验错误消息
     */
    public void addValidationError(String error) {
        this.validationErrors.add(error);
    }
    
    /**
     * 判断是否有多个校验错误
     * 
     * @return true 如果有多个校验错误
     */
    public boolean hasMultipleErrors() {
        return validationErrors.size() > 1;
    }
}
