package com.zhixiaoyuan.search.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zhixiaoyuan.search.monitoring.health.EngineHealthStatus;

import java.time.Instant;

/**
 * 搜索引擎健康状态 DTO
 * 
 * 设计特性 4：金丝雀监测（主动健康检查）
 * 
 * 职责：
 * - 包含引擎名称、健康状态、连续失败次数
 * - 包含最后检查时间、最后成功时间、最后失败时间
 * - 提供 from 静态方法转换 EngineHealthStatus
 * 
 * 需求：8.4, 设计特性 4
 * 
 * @author zhixiaoyuan
 */
public record EngineHealthStatusDTO(
    
    /**
     * 搜索引擎名称
     */
    @JsonProperty("engine_name")
    String engineName,
    
    /**
     * 当前健康状态
     * true = 健康, false = 失败
     */
    @JsonProperty("healthy")
    Boolean healthy,
    
    /**
     * 连续失败次数
     */
    @JsonProperty("consecutive_failures")
    Integer consecutiveFailures,
    
    /**
     * 告警触发次数
     */
    @JsonProperty("alert_count")
    Integer alertCount,
    
    /**
     * 最后检查时间（ISO 8601 格式）
     */
    @JsonProperty("last_check_time")
    Instant lastCheckTime,
    
    /**
     * 最后成功时间（ISO 8601 格式）
     */
    @JsonProperty("last_success_time")
    Instant lastSuccessTime,
    
    /**
     * 最后失败时间（ISO 8601 格式）
     */
    @JsonProperty("last_failure_time")
    Instant lastFailureTime
) {

    /**
     * 从 EngineHealthStatus 转换为 DTO
     *
     * @param status 引擎健康状态对象
     * @return DTO 对象
     */
    public static EngineHealthStatusDTO from(EngineHealthStatus status) {
        if (status == null) {
            return null;
        }

        return new EngineHealthStatusDTO(
                status.getEngineName(),
                status.isHealthy(),
                status.getConsecutiveFailures(),
                status.getAlertCount(),
                status.getLastCheckTime(),
                status.getLastSuccessTime(),
                status.getLastFailureTime()
        );
    }
}
