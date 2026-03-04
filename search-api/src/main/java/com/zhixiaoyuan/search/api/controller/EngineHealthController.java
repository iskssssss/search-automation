package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.api.dto.EngineHealthStatusDTO;
import com.zhixiaoyuan.search.monitoring.health.EngineHealthStatus;
import com.zhixiaoyuan.search.monitoring.health.LocatorHealthChecker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 搜索引擎健康状态 REST API 控制器
 * 
 * 设计特性 4：金丝雀监测（主动健康检查）
 * 
 * 提供的 API 端点：
 * - GET /api/health/engines - 获取所有引擎健康状态
 * - GET /api/health/engines/{name} - 获取单个引擎健康状态
 * - POST /api/health/check - 手动触发健康检查
 * 
 * 需求：8.4, 设计特性 4
 * 
 * @author zhixiaoyuan
 */
@RestController
@RequestMapping("/api/health")
public class EngineHealthController {
    
    private static final Logger logger = LoggerFactory.getLogger(EngineHealthController.class);
    
    /**
     * Locator 健康检查器
     */
    private final LocatorHealthChecker healthChecker;
    
    /**
     * 构造函数
     * 
     * @param healthChecker Locator 健康检查器
     */
    public EngineHealthController(LocatorHealthChecker healthChecker) {
        this.healthChecker = healthChecker;
    }
    
    /**
     * 获取所有引擎健康状态
     * 
     * GET /api/health/engines
     * 
     * 响应示例：
     * {
     *   "engines": [
     *     {
     *       "engine_name": "google",
     *       "healthy": true,
     *       "consecutive_failures": 0,
     *       "alert_count": 0,
     *       "last_check_time": "2024-01-15T10:30:00Z",
     *       "last_success_time": "2024-01-15T10:30:00Z",
     *       "last_failure_time": null
     *     },
     *     {
     *       "engine_name": "bing",
     *       "healthy": false,
     *       "consecutive_failures": 3,
     *       "alert_count": 1,
     *       "last_check_time": "2024-01-15T10:30:00Z",
     *       "last_success_time": "2024-01-15T09:00:00Z",
     *       "last_failure_time": "2024-01-15T10:30:00Z"
     *     }
     *   ],
     *   "total": 2,
     *   "healthy_count": 1,
     *   "unhealthy_count": 1
     * }
     * 
     * @return 所有引擎健康状态列表
     */
    @GetMapping("/engines")
    public ResponseEntity<Map<String, Object>> getAllEngineHealthStatus() {
        logger.info("收到获取所有引擎健康状态请求");
        
        try {
            // 获取所有引擎健康状态
            Map<String, EngineHealthStatus> allStatus = healthChecker.getAllHealthStatus();
            
            // 转换为 DTO 列表
            List<EngineHealthStatusDTO> dtoList = allStatus.values().stream()
                .map(EngineHealthStatusDTO::from)
                .toList();
            
            // 统计健康和失败的引擎数量
            long healthyCount = dtoList.stream()
                .filter(EngineHealthStatusDTO::healthy)
                .count();
            long unhealthyCount = dtoList.size() - healthyCount;
            
            // 构建响应
            Map<String, Object> response = Map.of(
                "engines", dtoList,
                "total", dtoList.size(),
                "healthy_count", healthyCount,
                "unhealthy_count", unhealthyCount
            );
            
            logger.info("返回所有引擎健康状态: total={}, healthy={}, unhealthy={}", 
                dtoList.size(), healthyCount, unhealthyCount);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("获取所有引擎健康状态失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                    "error", "获取健康状态失败",
                    "message", e.getMessage()
                ));
        }
    }
    
    /**
     * 获取单个引擎健康状态
     * 
     * GET /api/health/engines/{name}
     * 
     * 响应示例（成功）：
     * {
     *   "engine_name": "google",
     *   "healthy": true,
     *   "consecutive_failures": 0,
     *   "alert_count": 0,
     *   "last_check_time": "2024-01-15T10:30:00Z",
     *   "last_success_time": "2024-01-15T10:30:00Z",
     *   "last_failure_time": null
     * }
     * 
     * 响应示例（引擎不存在）：
     * {
     *   "error": "引擎不存在",
     *   "engine_name": "unknown"
     * }
     * 
     * @param name 搜索引擎名称
     * @return 引擎健康状态
     */
    @GetMapping("/engines/{name}")
    public ResponseEntity<?> getEngineHealthStatus(@PathVariable("name") String name) {
        logger.info("收到获取引擎健康状态请求: engine={}", name);
        
        try {
            // 获取指定引擎的健康状态
            EngineHealthStatus status = healthChecker.getHealthStatus(name);
            
            if (status == null) {
                logger.warn("引擎不存在: engine={}", name);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                        "error", "引擎不存在",
                        "engine_name", name
                    ));
            }
            
            // 转换为 DTO
            EngineHealthStatusDTO dto = EngineHealthStatusDTO.from(status);
            
            logger.info("返回引擎健康状态: engine={}, healthy={}, consecutiveFailures={}", 
                name, dto.healthy(), dto.consecutiveFailures());
            
            return ResponseEntity.ok(dto);
            
        } catch (Exception e) {
            logger.error("获取引擎健康状态失败: engine={}", name, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                    "error", "获取健康状态失败",
                    "engine_name", name,
                    "message", e.getMessage()
                ));
        }
    }
    
    /**
     * 手动触发健康检查
     * 
     * POST /api/health/check
     * 
     * 请求体（可选）：
     * {
     *   "engine_name": "google"  // 如果指定，则只检查该引擎；否则检查所有引擎
     * }
     * 
     * 响应示例：
     * {
     *   "message": "健康检查已触发",
     *   "triggered_at": "2024-01-15T10:30:00Z",
     *   "scope": "all"  // 或 "single"
     * }
     * 
     * @param requestBody 请求体（可选）
     * @return 触发结果
     */
    @PostMapping("/check")
    public ResponseEntity<Map<String, Object>> triggerHealthCheck(
        @RequestBody(required = false) Map<String, String> requestBody
    ) {
        logger.info("收到手动触发健康检查请求: requestBody={}", requestBody);
        
        try {
            String engineName = null;
            String scope = "all";
            
            // 检查是否指定了特定引擎
            if (requestBody != null && requestBody.containsKey("engine_name")) {
                engineName = requestBody.get("engine_name");
                scope = "single";
                
                // 验证引擎是否存在
                EngineHealthStatus status = healthChecker.getHealthStatus(engineName);
                if (status == null) {
                    logger.warn("引擎不存在: engine={}", engineName);
                    return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of(
                            "error", "引擎不存在",
                            "engine_name", engineName
                        ));
                }
            }
            
            // 触发健康检查
            if (engineName != null) {
                // 单个引擎检查（通过重置状态后触发全量检查实现）
                // 注意：当前 LocatorHealthChecker 不支持单引擎检查
                // 这里先重置该引擎状态，然后触发全量检查
                logger.info("触发单个引擎健康检查: engine={}", engineName);
                healthChecker.resetHealthStatus(engineName);
                healthChecker.triggerManualCheck();
            } else {
                // 全量检查
                logger.info("触发所有引擎健康检查");
                healthChecker.triggerManualCheck();
            }
            
            // 构建响应
            Map<String, Object> response = Map.of(
                "message", "健康检查已触发",
                "triggered_at", java.time.Instant.now().toString(),
                "scope", scope
            );
            
            if (engineName != null) {
                response = new java.util.HashMap<>(response);
                response.put("engine_name", engineName);
            }
            
            logger.info("健康检查触发成功: scope={}, engine={}", scope, engineName);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("触发健康检查失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                    "error", "触发健康检查失败",
                    "message", e.getMessage()
                ));
        }
    }
}
