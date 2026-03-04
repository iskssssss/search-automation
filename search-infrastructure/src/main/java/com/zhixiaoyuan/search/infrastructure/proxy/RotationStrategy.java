package com.zhixiaoyuan.search.infrastructure.proxy;

/**
 * 代理轮换策略枚举
 * 
 * 支持的策略：
 * - ROUND_ROBIN：轮询（依次选择）
 * - RANDOM：随机选择
 * - WEIGHTED：加权选择（基于成功率）
 * 
 * 模块：search-infrastructure
 */
public enum RotationStrategy {
    
    /**
     * 轮询策略
     * 按顺序依次选择代理，循环使用
     */
    ROUND_ROBIN("round_robin", "轮询策略"),
    
    /**
     * 随机策略
     * 随机选择一个可用代理
     */
    RANDOM("random", "随机策略"),
    
    /**
     * 加权策略
     * 根据代理的成功率进行加权选择，成功率越高被选中概率越大
     */
    WEIGHTED("weighted", "加权策略");
    
    private final String value;
    private final String description;
    
    RotationStrategy(String value, String description) {
        this.value = value;
        this.description = description;
    }
    
    public String getValue() {
        return value;
    }
    
    public String getDescription() {
        return description;
    }
    
    /**
     * 从字符串值解析策略
     * 
     * @param value 策略值
     * @return 对应的枚举，如果不存在则返回 ROUND_ROBIN
     */
    public static RotationStrategy fromValue(String value) {
        if (value == null) {
            return ROUND_ROBIN;
        }
        
        for (RotationStrategy strategy : values()) {
            if (strategy.value.equalsIgnoreCase(value)) {
                return strategy;
            }
        }
        
        return ROUND_ROBIN;
    }
}
