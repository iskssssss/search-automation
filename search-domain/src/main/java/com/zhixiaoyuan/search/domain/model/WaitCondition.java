package com.zhixiaoyuan.search.domain.model;

/**
 * 等待条件接口
 * 
 * 用于定义浏览器等待的各种条件
 * 
 * 模块：search-domain
 * 需求：1.1, 7.1, 7.2
 */
@FunctionalInterface
public interface WaitCondition {
    
    /**
     * 检查条件是否满足
     * 
     * @param context 等待上下文（可以是 WebDriver 或其他驱动实例）
     * @return true 如果条件满足
     */
    boolean isSatisfied(Object context);
    
    /**
     * 等待元素可见
     */
    static WaitCondition elementVisible(Locator locator) {
        return context -> {
            // 实现将在具体的 Driver 层完成
            return true;
        };
    }
    
    /**
     * 等待元素可点击
     */
    static WaitCondition elementClickable(Locator locator) {
        return context -> {
            // 实现将在具体的 Driver 层完成
            return true;
        };
    }
    
    /**
     * 等待页面加载完成
     */
    static WaitCondition pageLoadComplete() {
        return context -> {
            // 实现将在具体的 Driver 层完成
            return true;
        };
    }
    
    /**
     * 等待元素存在
     */
    static WaitCondition elementPresent(Locator locator) {
        return context -> {
            // 实现将在具体的 Driver 层完成
            return true;
        };
    }
}
