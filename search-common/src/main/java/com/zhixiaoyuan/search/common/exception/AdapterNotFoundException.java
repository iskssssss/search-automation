package com.zhixiaoyuan.search.common.exception;

/**
 * 适配器未找到异常（致命错误，不可重试）
 * 
 * 当请求的搜索引擎适配器不存在或未注册时抛出此异常。
 * 此异常为致命错误，需要检查适配器配置或注册逻辑。
 * 
 * @author Search Automation Team
 */
public class AdapterNotFoundException extends SearchAutomationException {
    
    /**
     * 错误码常量
     */
    public static final String ERROR_CODE = "ADAPTER_NOT_FOUND";
    
    /**
     * 搜索引擎名称
     */
    private final String engineName;
    
    /**
     * 请求的版本号
     */
    private final String requestedVersion;
    
    /**
     * 构造函数
     * 
     * @param engineName 搜索引擎名称
     */
    public AdapterNotFoundException(String engineName) {
        this(engineName, null);
    }
    
    /**
     * 构造函数（包含版本号）
     * 
     * @param engineName 搜索引擎名称
     * @param requestedVersion 请求的版本号
     */
    public AdapterNotFoundException(String engineName, String requestedVersion) {
        super(
            requestedVersion == null 
                ? String.format("未找到搜索引擎适配器 [引擎=%s]", engineName)
                : String.format("未找到搜索引擎适配器 [引擎=%s, 版本=%s]", engineName, requestedVersion),
            ERROR_CODE,
            false  // 致命错误，不可重试
        );
        this.engineName = engineName;
        this.requestedVersion = requestedVersion;
    }
    
    /**
     * 获取搜索引擎名称
     * 
     * @return 搜索引擎名称
     */
    public String getEngineName() {
        return engineName;
    }
    
    /**
     * 获取请求的版本号
     * 
     * @return 请求的版本号（可能为 null）
     */
    public String getRequestedVersion() {
        return requestedVersion;
    }
    
    /**
     * 判断是否指定了版本号
     * 
     * @return true 如果指定了版本号
     */
    public boolean hasRequestedVersion() {
        return requestedVersion != null && !requestedVersion.isEmpty();
    }
}
