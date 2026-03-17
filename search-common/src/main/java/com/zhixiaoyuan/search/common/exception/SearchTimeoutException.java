package com.zhixiaoyuan.search.common.exception;

/**
 * 搜索超时异常（瞬态错误，可重试）
 * 
 * 当页面加载超时或元素等待超时时抛出此异常。
 * 此异常为瞬态错误，可以通过重试机制恢复。
 * 
 * 验收标准 4.1: 页面加载超时时触发 TimeoutError 并捕获截图及 DOM 快照
 * 验收标准 4.6: 严格区分瞬态错误（可重试）与致命错误（不可重试）
 * 
 * @author Search Automation Team
 */
public class SearchTimeoutException extends SearchAutomationException {

    /**
     * 错误码常量
     */
    public static final String ERROR_CODE = "SEARCH_TIMEOUT";

    /**
     * 超时类型
     */
    private final TimeoutType timeoutType;

    /**
     * 超时时长（秒）
     */
    private final long timeoutSeconds;

    /**
     * 页面截图（Base64 编码）
     */
    private final byte[] screenshot;

    /**
     * DOM 快照
     */
    private final String domSnapshot;

    /**
     * 超时类型枚举
     */
    public enum TimeoutType {
        /**
         * 页面加载超时
         */
        PAGE_LOAD,
        /**
         * 元素等待超时
         */
        ELEMENT_WAIT,
        /**
         * 脚本执行超时
         */
        SCRIPT_EXECUTION,
        /**
         * 整体搜索超时
         */
        SEARCH_EXECUTION
    }

    /**
     * 构造函数
     *
     * @param timeoutType    超时类型
     * @param timeoutSeconds 超时时长（秒）
     */
    public SearchTimeoutException(TimeoutType timeoutType, long timeoutSeconds) {
        this(timeoutType, timeoutSeconds, null, null);
    }

    /**
     * 构造函数（包含截图和 DOM 快照）
     *
     * @param timeoutType    超时类型
     * @param timeoutSeconds 超时时长（秒）
     * @param screenshot     页面截图
     * @param domSnapshot    DOM 快照
     */
    public SearchTimeoutException(TimeoutType timeoutType, long timeoutSeconds,
                                  byte[] screenshot, String domSnapshot) {
        super(
                String.format("搜索操作超时 [类型=%s, 超时时长=%d秒]", timeoutType, timeoutSeconds),
                ERROR_CODE,
                true  // 瞬态错误，可重试
        );
        this.timeoutType = timeoutType;
        this.timeoutSeconds = timeoutSeconds;
        this.screenshot = screenshot;
        this.domSnapshot = domSnapshot;
    }

    /**
     * 获取超时类型
     *
     * @return 超时类型
     */
    public TimeoutType getTimeoutType() {
        return timeoutType;
    }

    /**
     * 获取超时时长（秒）
     *
     * @return 超时时长
     */
    public long getTimeoutSeconds() {
        return timeoutSeconds;
    }

    /**
     * 获取页面截图
     *
     * @return 页面截图（可能为 null）
     */
    public byte[] getScreenshot() {
        return screenshot;
    }

    /**
     * 获取 DOM 快照
     *
     * @return DOM 快照（可能为 null）
     */
    public String getDomSnapshot() {
        return domSnapshot;
    }

    /**
     * 判断是否包含截图
     *
     * @return true 如果包含截图
     */
    public boolean hasScreenshot() {
        return screenshot != null && screenshot.length > 0;
    }

    /**
     * 判断是否包含 DOM 快照
     *
     * @return true 如果包含 DOM 快照
     */
    public boolean hasDomSnapshot() {
        return domSnapshot != null && !domSnapshot.isEmpty();
    }
}
