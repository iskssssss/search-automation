package com.zhixiaoyuan.search.infrastructure.captcha;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 验证码解决服务
 * 
 * 集成第三方验证码识别服务（2Captcha, Anti-Captcha）
 * 
 * @author Search Automation Team
 */
@Service
public class CaptchaSolverService {
    
    private static final Logger logger = LoggerFactory.getLogger(CaptchaSolverService.class);
    
    private final CaptchaResolverConfig config;
    private final RestTemplate restTemplate;
    
    // 2Captcha API 端点
    private static final String TWO_CAPTCHA_IN_URL = "https://2captcha.com/in.php";
    private static final String TWO_CAPTCHA_RES_URL = "https://2captcha.com/res.php";
    
    // Anti-Captcha API 端点
    private static final String ANTI_CAPTCHA_CREATE_TASK_URL = "https://api.anti-captcha.com/createTask";
    private static final String ANTI_CAPTCHA_GET_RESULT_URL = "https://api.anti-captcha.com/getTaskResult";
    
    public CaptchaSolverService(CaptchaResolverConfig config, RestTemplate restTemplate) {
        this.config = config;
        this.restTemplate = restTemplate;
    }
    
    /**
     * 解决验证码
     * 
     * @param solverName 解决器名称（2captcha 或 anti-captcha）
     * @param params 验证码参数
     * @return 验证码解决方案
     * @throws Exception 如果解决失败
     */
    public String solve(String solverName, CaptchaParameters params) throws Exception {
        logger.info("开始解决验证码 [解决器={}, 类型={}]", solverName, params.getType());
        
        return switch (solverName.toLowerCase()) {
            case "2captcha" -> solveTwoCaptcha(params);
            case "anti-captcha" -> solveAntiCaptcha(params);
            default -> throw new IllegalArgumentException("不支持的解决器: " + solverName);
        };
    }
    
    /**
     * 使用 2Captcha 解决验证码
     */
    private String solveTwoCaptcha(CaptchaParameters params) throws Exception {
        String apiKey = config.getTwoCaptchaApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("2Captcha API Key 未配置");
        }
        
        // 第一步：提交验证码任务
        String taskId = submitTwoCaptchaTask(apiKey, params);
        logger.info("2Captcha 任务已提交 [taskId={}]", taskId);
        
        // 第二步：轮询获取结果
        String solution = pollTwoCaptchaResult(apiKey, taskId);
        logger.info("2Captcha 验证码已解决 [taskId={}]", taskId);
        
        return solution;
    }
    
    /**
     * 提交 2Captcha 任务
     */
    private String submitTwoCaptchaTask(String apiKey, CaptchaParameters params) throws Exception {
        Map<String, String> requestParams = new HashMap<>();
        requestParams.put("key", apiKey);
        requestParams.put("json", "1");
        
        switch (params.getType()) {
            case RECAPTCHA_V2:
                requestParams.put("method", "userrecaptcha");
                requestParams.put("googlekey", params.getSiteKey());
                requestParams.put("pageurl", params.getPageUrl());
                break;
                
            case RECAPTCHA_V3:
                requestParams.put("method", "userrecaptcha");
                requestParams.put("version", "v3");
                requestParams.put("googlekey", params.getSiteKey());
                requestParams.put("pageurl", params.getPageUrl());
                requestParams.put("action", params.getAction());
                break;
                
            case HCAPTCHA:
                requestParams.put("method", "hcaptcha");
                requestParams.put("sitekey", params.getSiteKey());
                requestParams.put("pageurl", params.getPageUrl());
                break;
                
            case IMAGE_CAPTCHA:
                requestParams.put("method", "base64");
                requestParams.put("body", new String(params.getImageData()));
                break;
                
            default:
                throw new IllegalArgumentException("不支持的验证码类型: " + params.getType());
        }
        
        // 构建 URL
        StringBuilder url = new StringBuilder(TWO_CAPTCHA_IN_URL + "?");
        requestParams.forEach((key, value) -> 
            url.append(key).append("=").append(value).append("&")
        );
        
        // 发送请求
        ResponseEntity<Map> response = restTemplate.getForEntity(
            url.toString(),
            Map.class
        );
        
        Map<String, Object> body = response.getBody();
        if (body == null || (Integer) body.get("status") != 1) {
            throw new Exception("2Captcha 任务提交失败: " + body);
        }
        
        return (String) body.get("request");
    }
    
    /**
     * 轮询 2Captcha 结果
     */
    private String pollTwoCaptchaResult(String apiKey, String taskId) throws Exception {
        int maxAttempts = config.getSolvingTimeoutSeconds() / 5;
        
        for (int i = 0; i < maxAttempts; i++) {
            // 等待 5 秒
            TimeUnit.SECONDS.sleep(5);
            
            // 查询结果
            String url = String.format(
                "%s?key=%s&action=get&id=%s&json=1",
                TWO_CAPTCHA_RES_URL,
                apiKey,
                taskId
            );
            
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            Map<String, Object> body = response.getBody();
            
            if (body == null) {
                continue;
            }
            
            Integer status = (Integer) body.get("status");
            if (status == 1) {
                // 成功
                return (String) body.get("request");
            } else if ("CAPCHA_NOT_READY".equals(body.get("request"))) {
                // 还未完成，继续等待
                continue;
            } else {
                // 失败
                throw new Exception("2Captcha 解决失败: " + body);
            }
        }
        
        throw new Exception("2Captcha 解决超时");
    }
    
    /**
     * 使用 Anti-Captcha 解决验证码
     */
    private String solveAntiCaptcha(CaptchaParameters params) throws Exception {
        String apiKey = config.getAntiCaptchaApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("Anti-Captcha API Key 未配置");
        }
        
        // 第一步：创建任务
        Integer taskId = createAntiCaptchaTask(apiKey, params);
        logger.info("Anti-Captcha 任务已创建 [taskId={}]", taskId);
        
        // 第二步：轮询获取结果
        String solution = pollAntiCaptchaResult(apiKey, taskId);
        logger.info("Anti-Captcha 验证码已解决 [taskId={}]", taskId);
        
        return solution;
    }
    
    /**
     * 创建 Anti-Captcha 任务
     */
    private Integer createAntiCaptchaTask(String apiKey, CaptchaParameters params) throws Exception {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("clientKey", apiKey);
        
        Map<String, Object> task = new HashMap<>();
        
        switch (params.getType()) {
            case RECAPTCHA_V2:
                task.put("type", "NoCaptchaTaskProxyless");
                task.put("websiteURL", params.getPageUrl());
                task.put("websiteKey", params.getSiteKey());
                break;
                
            case RECAPTCHA_V3:
                task.put("type", "RecaptchaV3TaskProxyless");
                task.put("websiteURL", params.getPageUrl());
                task.put("websiteKey", params.getSiteKey());
                task.put("pageAction", params.getAction());
                break;
                
            case HCAPTCHA:
                task.put("type", "HCaptchaTaskProxyless");
                task.put("websiteURL", params.getPageUrl());
                task.put("websiteKey", params.getSiteKey());
                break;
                
            case IMAGE_CAPTCHA:
                task.put("type", "ImageToTextTask");
                task.put("body", new String(params.getImageData()));
                break;
                
            default:
                throw new IllegalArgumentException("不支持的验证码类型: " + params.getType());
        }
        
        requestBody.put("task", task);
        
        // 发送请求
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
        
        ResponseEntity<Map> response = restTemplate.postForEntity(
            ANTI_CAPTCHA_CREATE_TASK_URL,
            request,
            Map.class
        );
        
        Map<String, Object> body = response.getBody();
        if (body == null || (Integer) body.get("errorId") != 0) {
            throw new Exception("Anti-Captcha 任务创建失败: " + body);
        }
        
        return (Integer) body.get("taskId");
    }
    
    /**
     * 轮询 Anti-Captcha 结果
     */
    private String pollAntiCaptchaResult(String apiKey, Integer taskId) throws Exception {
        int maxAttempts = config.getSolvingTimeoutSeconds() / 5;
        
        for (int i = 0; i < maxAttempts; i++) {
            // 等待 5 秒
            TimeUnit.SECONDS.sleep(5);
            
            // 查询结果
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("clientKey", apiKey);
            requestBody.put("taskId", taskId);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
            
            ResponseEntity<Map> response = restTemplate.postForEntity(
                ANTI_CAPTCHA_GET_RESULT_URL,
                request,
                Map.class
            );
            
            Map<String, Object> body = response.getBody();
            if (body == null) {
                continue;
            }
            
            Integer errorId = (Integer) body.get("errorId");
            if (errorId != 0) {
                throw new Exception("Anti-Captcha 解决失败: " + body);
            }
            
            String status = (String) body.get("status");
            if ("ready".equals(status)) {
                // 成功
                Map<String, Object> solution = (Map<String, Object>) body.get("solution");
                return (String) solution.get("gRecaptchaResponse");
            } else if ("processing".equals(status)) {
                // 还未完成，继续等待
                continue;
            } else {
                throw new Exception("Anti-Captcha 未知状态: " + status);
            }
        }
        
        throw new Exception("Anti-Captcha 解决超时");
    }
}
