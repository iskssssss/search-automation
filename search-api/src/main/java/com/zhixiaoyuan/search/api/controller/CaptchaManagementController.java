package com.zhixiaoyuan.search.api.controller;

import com.zhixiaoyuan.search.infrastructure.captcha.ManualInterventionQueue;
import com.zhixiaoyuan.search.infrastructure.captcha.ManualInterventionTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 验证码管理控制器
 * 
 * 提供人工介入队列的管理接口
 * 
 * @author Search Automation Team
 */
@RestController
@RequestMapping("/api/v1/captcha")
public class CaptchaManagementController {
    
    private static final Logger logger = LoggerFactory.getLogger(CaptchaManagementController.class);
    
    private final ManualInterventionQueue manualQueue;
    
    public CaptchaManagementController(ManualInterventionQueue manualQueue) {
        this.manualQueue = manualQueue;
    }
    
    /**
     * 获取所有待处理的验证码任务
     * 
     * GET /api/v1/captcha/pending
     */
    @GetMapping("/pending")
    public ResponseEntity<List<Map<String, Object>>> getPendingTasks() {
        logger.info("获取待处理验证码任务列表");
        
        List<ManualInterventionTask> tasks = manualQueue.getPendingTasks();
        
        List<Map<String, Object>> response = tasks.stream()
            .map(this::taskToMap)
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取单个验证码任务详情
     * 
     * GET /api/v1/captcha/{taskId}
     */
    @GetMapping("/{taskId}")
    public ResponseEntity<Map<String, Object>> getTask(@PathVariable String taskId) {
        logger.info("获取验证码任务详情 [taskId={}]", taskId);
        
        ManualInterventionTask task = manualQueue.getTask(taskId);
        
        if (task == null) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(taskToMap(task));
    }
    
    /**
     * 提交验证码解决方案
     * 
     * POST /api/v1/captcha/{taskId}/resolve
     * 
     * Request Body:
     * {
     *   "solution": "验证码解决方案"
     * }
     */
    @PostMapping("/{taskId}/resolve")
    public ResponseEntity<Map<String, Object>> resolveTask(
        @PathVariable String taskId,
        @RequestBody Map<String, String> request
    ) {
        logger.info("提交验证码解决方案 [taskId={}]", taskId);
        
        ManualInterventionTask task = manualQueue.getTask(taskId);
        
        if (task == null) {
            return ResponseEntity.notFound().build();
        }
        
        String solution = request.get("solution");
        if (solution == null || solution.isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "解决方案不能为空");
            return ResponseEntity.badRequest().body(error);
        }
        
        // 标记任务为已解决
        manualQueue.markResolved(taskId, solution);
        
        Map<String, Object> response = new HashMap<>();
        response.put("taskId", taskId);
        response.put("status", "resolved");
        response.put("message", "验证码已解决");
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 标记任务为失败
     * 
     * POST /api/v1/captcha/{taskId}/fail
     */
    @PostMapping("/{taskId}/fail")
    public ResponseEntity<Map<String, Object>> failTask(@PathVariable String taskId) {
        logger.info("标记验证码任务为失败 [taskId={}]", taskId);
        
        ManualInterventionTask task = manualQueue.getTask(taskId);
        
        if (task == null) {
            return ResponseEntity.notFound().build();
        }
        
        // 标记任务为失败
        manualQueue.markFailed(taskId);
        
        Map<String, Object> response = new HashMap<>();
        response.put("taskId", taskId);
        response.put("status", "failed");
        response.put("message", "任务已标记为失败");
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 获取队列统计信息
     * 
     * GET /api/v1/captcha/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        logger.info("获取验证码队列统计信息");
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("queueSize", manualQueue.size());
        stats.put("pendingTasks", manualQueue.getPendingTasks().size());
        
        return ResponseEntity.ok(stats);
    }
    
    /**
     * 将任务转换为 Map
     */
    private Map<String, Object> taskToMap(ManualInterventionTask task) {
        Map<String, Object> map = new HashMap<>();
        map.put("taskId", task.getTaskId());
        map.put("engineName", task.getEngineName());
        map.put("captchaType", task.getCaptchaType().getCode());
        map.put("currentUrl", task.getCurrentUrl());
        map.put("timestamp", task.getTimestamp().toString());
        map.put("status", task.getStatus().name());
        
        // 将截图转换为 Base64
        if (task.getScreenshot() != null && task.getScreenshot().length > 0) {
            String screenshotBase64 = Base64.getEncoder().encodeToString(task.getScreenshot());
            map.put("screenshot", "data:image/png;base64," + screenshotBase64);
        }
        
        return map;
    }
}
