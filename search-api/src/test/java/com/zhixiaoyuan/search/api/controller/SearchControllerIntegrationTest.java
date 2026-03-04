package com.zhixiaoyuan.search.api.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.api.dto.BatchSearchRequest;
import com.zhixiaoyuan.search.api.dto.SearchRequest;
import com.zhixiaoyuan.search.api.exception.GlobalExceptionHandler;
import com.zhixiaoyuan.search.application.orchestrator.SearchOrchestrator;
import com.zhixiaoyuan.search.common.enums.DeviceType;
import com.zhixiaoyuan.search.common.enums.TimeRange;
import com.zhixiaoyuan.search.common.exception.AdapterNotFoundException;
import com.zhixiaoyuan.search.common.exception.CaptchaDetectedException;
import com.zhixiaoyuan.search.common.exception.SearchTimeoutException;
import com.zhixiaoyuan.search.domain.model.SearchQuery;
import com.zhixiaoyuan.search.domain.model.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * SearchController 集成测试
 * 
 * 测试目标：
 * 1. 测试搜索端点返回正确的结果结构
 * 2. 测试无效请求返回 400 错误
 * 3. 测试批量搜索端点
 * 
 * 需求：1.1, 1.4
 * 任务：10.4
 * 
 * @author Search Automation Team
 */
@WebMvcTest(SearchController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("SearchController 集成测试")
class SearchControllerIntegrationTest {
    
    @Autowired
    private MockMvc mockMvc;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @MockBean
    private SearchOrchestrator searchOrchestrator;
    
    @MockBean
    private AdapterRegistry adapterRegistry;
    
    private List<SearchResult> mockSearchResults;
    
    @BeforeEach
    void setUp() {
        // 准备 Mock 搜索结果
        mockSearchResults = Arrays.asList(
            new SearchResult(
                "id-1",
                "Java 编程入门教程",
                "https://example.com/java-tutorial",
                "这是一个 Java 编程入门教程，适合初学者学习",
                "example.com",
                1,
                "google",
                false,
                null,
                Instant.now()
            ),
            new SearchResult(
                "id-2",
                "Java 高级特性详解",
                "https://example.com/java-advanced",
                "深入讲解 Java 高级特性，包括泛型、反射、注解等",
                "example.com",
                2,
                "google",
                false,
                null,
                Instant.now()
            )
        );
    }
    
    // ==================== 测试 1: 搜索端点返回正确的结果结构 ====================
    
    @Test
    @DisplayName("POST /api/v1/search - 成功返回搜索结果")
    void testSearchEndpoint_Success() throws Exception {
        // Given: 准备有效的搜索请求
        SearchRequest request = new SearchRequest(
            "Java 编程",
            "google",
            10,
            1,
            30,
            "zh-CN",
            "CN",
            TimeRange.ANY,
            DeviceType.DESKTOP,
            false
        );
        
        // Mock 搜索编排器返回结果
        when(searchOrchestrator.search(eq("google"), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            // 验证响应结构
            .andExpect(jsonPath("$.trace_id").exists())
            .andExpect(jsonPath("$.keyword").value("Java 编程"))
            .andExpect(jsonPath("$.engine").value("google"))
            .andExpect(jsonPath("$.total_results").value(2))
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.execution_time_ms").exists())
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.cached").exists())
            // 验证结果列表
            .andExpect(jsonPath("$.results").isArray())
            .andExpect(jsonPath("$.results", hasSize(2)))
            // 验证第一个结果的字段
            .andExpect(jsonPath("$.results[0].id").value("id-1"))
            .andExpect(jsonPath("$.results[0].title").value("Java 编程入门教程"))
            .andExpect(jsonPath("$.results[0].url").value("https://example.com/java-tutorial"))
            .andExpect(jsonPath("$.results[0].description").value("这是一个 Java 编程入门教程，适合初学者学习"))
            .andExpect(jsonPath("$.results[0].display_url").value("example.com"))
            .andExpect(jsonPath("$.results[0].position").value(1))
            .andExpect(jsonPath("$.results[0].engine").value("google"))
            .andExpect(jsonPath("$.results[0].is_ad").value(false))
            .andExpect(jsonPath("$.results[0].timestamp").exists());
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 使用默认参数")
    void testSearchEndpoint_WithDefaultParameters() throws Exception {
        // Given: 准备最简请求（仅关键词和引擎）
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "Python");
        request.put("engine", "bing");
        
        // Mock 搜索编排器返回结果
        when(searchOrchestrator.search(eq("bing"), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.keyword").value("Python"))
            .andExpect(jsonPath("$.engine").value("bing"))
            .andExpect(jsonPath("$.results").isArray());
    }
    
    // ==================== 测试 2: 无效请求返回 400 错误 ====================
    
    @Test
    @DisplayName("POST /api/v1/search - 关键词为空返回 400")
    void testSearchEndpoint_EmptyKeyword_Returns400() throws Exception {
        // Given: 准备空关键词的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "");
        request.put("engine", "google");
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Bad Request"))
            .andExpect(jsonPath("$.message").exists())
            .andExpect(jsonPath("$.timestamp").exists());
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 关键词过长返回 400")
    void testSearchEndpoint_KeywordTooLong_Returns400() throws Exception {
        // Given: 准备超长关键词的请求（超过 500 字符）
        String longKeyword = "a".repeat(501);
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", longKeyword);
        request.put("engine", "google");
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Bad Request"));
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 关键词包含非法字符返回 400")
    void testSearchEndpoint_InvalidCharacters_Returns400() throws Exception {
        // Given: 准备包含非法字符的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "<script>alert('xss')</script>");
        request.put("engine", "google");
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 引擎名称为空返回 400")
    void testSearchEndpoint_EmptyEngine_Returns400() throws Exception {
        // Given: 准备空引擎名称的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "Java");
        request.put("engine", "");
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    @Test
    @DisplayName("POST /api/v1/search - maxResults 超出范围返回 400")
    void testSearchEndpoint_MaxResultsOutOfRange_Returns400() throws Exception {
        // Given: 准备 maxResults 超出范围的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "Java");
        request.put("engine", "google");
        request.put("max_results", 101); // 超过最大值 100
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    @Test
    @DisplayName("POST /api/v1/search - page 超出范围返回 400")
    void testSearchEndpoint_PageOutOfRange_Returns400() throws Exception {
        // Given: 准备 page 超出范围的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "Java");
        request.put("engine", "google");
        request.put("page", 11); // 超过最大值 10
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    @Test
    @DisplayName("POST /api/v1/search - timeout 超出范围返回 400")
    void testSearchEndpoint_TimeoutOutOfRange_Returns400() throws Exception {
        // Given: 准备 timeout 超出范围的请求
        Map<String, Object> request = new HashMap<>();
        request.put("keyword", "Java");
        request.put("engine", "google");
        request.put("timeout_seconds", 121); // 超过最大值 120
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    // ==================== 测试 3: 批量搜索端点 ====================
    
    @Test
    @DisplayName("POST /api/v1/search/batch - 成功执行批量搜索")
    void testBatchSearchEndpoint_Success() throws Exception {
        // Given: 准备批量搜索请求
        List<SearchRequest> requests = Arrays.asList(
            new SearchRequest("Java", "google"),
            new SearchRequest("Python", "bing")
        );
        BatchSearchRequest batchRequest = new BatchSearchRequest(requests, true, false);
        
        // Mock 搜索编排器返回结果
        when(searchOrchestrator.search(eq("google"), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        when(searchOrchestrator.search(eq("bing"), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(batchRequest)))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            // 验证响应结构
            .andExpect(jsonPath("$.trace_id").exists())
            .andExpect(jsonPath("$.total_requests").value(2))
            .andExpect(jsonPath("$.successful_requests").value(2))
            .andExpect(jsonPath("$.failed_requests").value(0))
            .andExpect(jsonPath("$.execution_time_ms").exists())
            .andExpect(jsonPath("$.timestamp").exists())
            // 验证结果列表
            .andExpect(jsonPath("$.results").isArray())
            .andExpect(jsonPath("$.results", hasSize(2)))
            // 验证错误列表为空
            .andExpect(jsonPath("$.errors").isEmpty());
    }
    
    @Test
    @DisplayName("POST /api/v1/search/batch - 串行执行批量搜索")
    void testBatchSearchEndpoint_Sequential() throws Exception {
        // Given: 准备串行批量搜索请求
        List<SearchRequest> requests = Arrays.asList(
            new SearchRequest("Java", "google"),
            new SearchRequest("Python", "bing")
        );
        BatchSearchRequest batchRequest = new BatchSearchRequest(requests, false, false);
        
        // Mock 搜索编排器返回结果
        when(searchOrchestrator.search(any(String.class), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(batchRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_requests").value(2))
            .andExpect(jsonPath("$.successful_requests").value(2))
            .andExpect(jsonPath("$.failed_requests").value(0));
    }
    
    @Test
    @DisplayName("POST /api/v1/search/batch - 部分请求失败")
    void testBatchSearchEndpoint_PartialFailure() throws Exception {
        // Given: 准备批量搜索请求
        List<SearchRequest> requests = Arrays.asList(
            new SearchRequest("Java", "google"),
            new SearchRequest("Python", "invalid-engine")
        );
        BatchSearchRequest batchRequest = new BatchSearchRequest(requests, true, false);
        
        // Mock 搜索编排器：第一个成功，第二个失败
        when(searchOrchestrator.search(eq("google"), any(SearchQuery.class)))
            .thenReturn(mockSearchResults);
        when(searchOrchestrator.search(eq("invalid-engine"), any(SearchQuery.class)))
            .thenThrow(new AdapterNotFoundException("invalid-engine"));
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(batchRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_requests").value(2))
            .andExpect(jsonPath("$.successful_requests").value(1))
            .andExpect(jsonPath("$.failed_requests").value(1))
            // 验证错误信息
            .andExpect(jsonPath("$.errors").isNotEmpty())
            .andExpect(jsonPath("$.errors['1']").exists());
    }
    
    @Test
    @DisplayName("POST /api/v1/search/batch - 请求列表为空返回 400")
    void testBatchSearchEndpoint_EmptyRequests_Returns400() throws Exception {
        // Given: 准备空请求列表
        Map<String, Object> request = new HashMap<>();
        request.put("requests", Collections.emptyList());
        request.put("parallel", true);
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    @Test
    @DisplayName("POST /api/v1/search/batch - 请求数量超过限制返回 400")
    void testBatchSearchEndpoint_TooManyRequests_Returns400() throws Exception {
        // Given: 准备超过 50 个请求
        List<SearchRequest> requests = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            requests.add(new SearchRequest("keyword-" + i, "google"));
        }
        BatchSearchRequest batchRequest = new BatchSearchRequest(requests, true, false);
        
        // When & Then: 执行请求并验证返回 400
        mockMvc.perform(post("/api/v1/search/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(batchRequest)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }
    
    // ==================== 测试 4: 获取搜索引擎列表 ====================
    
    @Test
    @DisplayName("GET /api/v1/search/engines - 成功获取引擎列表")
    void testGetEnginesEndpoint_Success() throws Exception {
        // Given: Mock 适配器注册中心返回引擎列表
        Set<String> engines = new HashSet<>(Arrays.asList("google", "bing", "baidu"));
        when(adapterRegistry.getSupportedEngines()).thenReturn(engines);
        when(adapterRegistry.getActiveVersion("google")).thenReturn("2.0");
        when(adapterRegistry.getActiveVersion("bing")).thenReturn("1.0");
        when(adapterRegistry.getActiveVersion("baidu")).thenReturn("1.0");
        when(adapterRegistry.getAvailableVersions("google")).thenReturn(new HashSet<>(Arrays.asList("1.0", "2.0")));
        when(adapterRegistry.getAvailableVersions("bing")).thenReturn(new HashSet<>(Collections.singletonList("1.0")));
        when(adapterRegistry.getAvailableVersions("baidu")).thenReturn(new HashSet<>(Collections.singletonList("1.0")));
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(get("/api/v1/search/engines"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.engines").isArray())
            .andExpect(jsonPath("$.engines", hasSize(3)))
            .andExpect(jsonPath("$.total_count").value(3));
    }
    
    // ==================== 测试 5: 切换引擎版本 ====================
    
    @Test
    @DisplayName("POST /api/v1/search/engines/{engineName}/version - 成功切换版本")
    void testSwitchEngineVersionEndpoint_Success() throws Exception {
        // Given: Mock 适配器注册中心
        when(adapterRegistry.getActiveVersion("google")).thenReturn("1.0");
        
        Map<String, String> versionRequest = new HashMap<>();
        versionRequest.put("version", "2.0");
        
        // When & Then: 执行请求并验证响应
        mockMvc.perform(post("/api/v1/search/engines/google/version")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(versionRequest)))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.engine").value("google"))
            .andExpect(jsonPath("$.old_version").value("1.0"))
            .andExpect(jsonPath("$.new_version").value("2.0"))
            .andExpect(jsonPath("$.message").value("版本切换成功"));
    }
    
    // ==================== 测试 6: 异常处理 ====================
    
    @Test
    @DisplayName("POST /api/v1/search - 适配器未找到返回 404")
    void testSearchEndpoint_AdapterNotFound_Returns404() throws Exception {
        // Given: 准备有效的搜索请求
        SearchRequest request = new SearchRequest("Java", "unknown-engine");
        
        // Mock 搜索编排器抛出 AdapterNotFoundException
        when(searchOrchestrator.search(eq("unknown-engine"), any(SearchQuery.class)))
            .thenThrow(new AdapterNotFoundException("unknown-engine"));
        
        // When & Then: 执行请求并验证返回 404
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.error").value("Not Found"))
            .andExpect(jsonPath("$.error_code").exists());
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 检测到验证码返回 503")
    void testSearchEndpoint_CaptchaDetected_Returns503() throws Exception {
        // Given: 准备有效的搜索请求
        SearchRequest request = new SearchRequest("Java", "google");
        
        // Mock 搜索编排器抛出 CaptchaDetectedException
        when(searchOrchestrator.search(eq("google"), any(SearchQuery.class)))
            .thenThrow(new CaptchaDetectedException("google", "https://google.com"));
        
        // When & Then: 执行请求并验证返回 503
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value(503))
            .andExpect(jsonPath("$.error").value("Service Unavailable"))
            .andExpect(jsonPath("$.error_code").exists());
    }
    
    @Test
    @DisplayName("POST /api/v1/search - 搜索超时返回 504")
    void testSearchEndpoint_SearchTimeout_Returns504() throws Exception {
        // Given: 准备有效的搜索请求
        SearchRequest request = new SearchRequest("Java", "google");
        
        // Mock 搜索编排器抛出 SearchTimeoutException
        when(searchOrchestrator.search(eq("google"), any(SearchQuery.class)))
            .thenThrow(new SearchTimeoutException(SearchTimeoutException.TimeoutType.PAGE_LOAD, 30));
        
        // When & Then: 执行请求并验证返回 504
        mockMvc.perform(post("/api/v1/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isGatewayTimeout())
            .andExpect(jsonPath("$.status").value(504))
            .andExpect(jsonPath("$.error").value("Gateway Timeout"))
            .andExpect(jsonPath("$.error_code").exists());
    }
}
