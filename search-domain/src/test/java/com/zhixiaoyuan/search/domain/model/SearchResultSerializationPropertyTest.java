package com.zhixiaoyuan.search.domain.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.jqwik.api.*;
import net.jqwik.api.constraints.NotBlank;
import net.jqwik.api.constraints.Positive;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 属性测试 33: 序列化往返一致性
 * 
 * 验证需求: 9.1
 * 
 * 测试目标：
 * - 验证 SearchResult 对象经过 JSON 序列化后再反序列化，结果与原对象一致
 * - 使用 jqwik 生成随机 SearchResult 对象
 * - 确保所有字段（包括可选字段）都能正确序列化和反序列化
 * 
 * 模块：search-domain
 */
class SearchResultSerializationPropertyTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    /**
     * 属性 33: JSON 序列化往返一致性
     * 
     * 对于任意生成的 SearchResult 对象：
     * 1. 序列化为 JSON 字符串
     * 2. 反序列化回 SearchResult 对象
     * 3. 验证反序列化后的对象与原对象相等
     */
    @Property(tries = 100)
    void searchResultJsonSerializationRoundTripConsistency(
            @ForAll("searchResults") SearchResult original
    ) throws Exception {
        // 序列化为 JSON
        String json = objectMapper.writeValueAsString(original);
        
        // 反序列化回对象
        SearchResult deserialized = objectMapper.readValue(json, SearchResult.class);
        
        // 验证一致性
        assertEquals(original, deserialized, 
                "反序列化后的对象应该与原对象相等");
        
        // 验证所有字段
        assertEquals(original.id(), deserialized.id(), "ID 应该一致");
        assertEquals(original.title(), deserialized.title(), "标题应该一致");
        assertEquals(original.url(), deserialized.url(), "URL 应该一致");
        assertEquals(original.description(), deserialized.description(), "描述应该一致");
        assertEquals(original.displayUrl(), deserialized.displayUrl(), "显示 URL 应该一致");
        assertEquals(original.position(), deserialized.position(), "位置应该一致");
        assertEquals(original.engine(), deserialized.engine(), "引擎应该一致");
        assertEquals(original.isAd(), deserialized.isAd(), "广告标识应该一致");
        assertEquals(original.richSnippet(), deserialized.richSnippet(), "富文本片段应该一致");
        assertEquals(original.timestamp(), deserialized.timestamp(), "时间戳应该一致");
    }

    /**
     * 属性 33.1: 包含 null 字段的序列化一致性
     * 
     * 验证可选字段为 null 时也能正确序列化和反序列化
     */
    @Property(tries = 50)
    void searchResultWithNullFieldsSerializationConsistency(
            @ForAll("searchResultsWithNulls") SearchResult original
    ) throws Exception {
        // 序列化为 JSON
        String json = objectMapper.writeValueAsString(original);
        
        // 反序列化回对象
        SearchResult deserialized = objectMapper.readValue(json, SearchResult.class);
        
        // 验证一致性
        assertEquals(original, deserialized, 
                "包含 null 字段的对象反序列化后应该与原对象相等");
    }

    /**
     * 属性 33.2: 复杂 richSnippet 的序列化一致性
     * 
     * 验证包含嵌套结构的 richSnippet 能正确序列化和反序列化
     */
    @Property(tries = 50)
    void searchResultWithComplexRichSnippetSerializationConsistency(
            @ForAll("searchResultsWithComplexRichSnippet") SearchResult original
    ) throws Exception {
        // 序列化为 JSON
        String json = objectMapper.writeValueAsString(original);
        
        // 反序列化回对象
        SearchResult deserialized = objectMapper.readValue(json, SearchResult.class);
        
        // 验证一致性
        assertEquals(original, deserialized, 
                "包含复杂 richSnippet 的对象反序列化后应该与原对象相等");
        
        // 验证 richSnippet 的深度相等
        assertEquals(original.richSnippet(), deserialized.richSnippet(), 
                "richSnippet 应该完全一致");
    }

    /**
     * 属性 33.3: JSON 字符串格式验证
     * 
     * 验证序列化后的 JSON 字符串包含所有必需字段
     */
    @Property(tries = 50)
    void serializedJsonContainsAllFields(
            @ForAll("searchResults") SearchResult result
    ) throws Exception {
        // 序列化为 JSON
        String json = objectMapper.writeValueAsString(result);
        
        // 验证 JSON 包含所有字段名
        assertTrue(json.contains("\"id\""), "JSON 应包含 id 字段");
        assertTrue(json.contains("\"title\""), "JSON 应包含 title 字段");
        assertTrue(json.contains("\"url\""), "JSON 应包含 url 字段");
        assertTrue(json.contains("\"engine\""), "JSON 应包含 engine 字段");
        assertTrue(json.contains("\"timestamp\""), "JSON 应包含 timestamp 字段");
        
        // 验证 JSON 是有效的
        assertNotNull(objectMapper.readTree(json), "JSON 应该是有效的");
    }

    // ==================== Arbitraries（数据生成器） ====================

    /**
     * 生成完整的 SearchResult 对象（所有字段都有值）
     */
    @Provide
    Arbitrary<SearchResult> searchResults() {
        // jqwik 的 Combinators.combine 最多支持 8 个参数
        // SearchResult 有 10 个字段，所以需要分步构建
        return Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(50)
                .flatMap(id -> Arbitraries.strings().alpha().ofMinLength(5).ofMaxLength(100)
                .flatMap(title -> urls()
                .flatMap(url -> Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(200)
                .flatMap(description -> urls()
                .flatMap(displayUrl -> Arbitraries.integers().between(1, 100)
                .flatMap(position -> engines()
                .flatMap(engine -> Arbitraries.of(true, false)
                .flatMap(isAd -> richSnippets()
                .flatMap(richSnippet -> timestamps()
                .map(timestamp -> new SearchResult(
                        id, title, url, description, displayUrl,
                        position, engine, isAd, richSnippet, timestamp
                )))))))))));
    }

    /**
     * 生成包含 null 字段的 SearchResult 对象
     */
    @Provide
    Arbitrary<SearchResult> searchResultsWithNulls() {
        return Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(50)
                .flatMap(id -> Arbitraries.strings().alpha().ofMinLength(5).ofMaxLength(100)
                .flatMap(title -> urls()
                .flatMap(url -> Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(200).injectNull(0.3)
                .flatMap(description -> urls().injectNull(0.3)
                .flatMap(displayUrl -> Arbitraries.integers().between(1, 100).injectNull(0.2)
                .flatMap(position -> engines()
                .flatMap(engine -> Arbitraries.of(true, false).injectNull(0.2)
                .flatMap(isAd -> richSnippets().injectNull(0.3)
                .flatMap(richSnippet -> timestamps()
                .map(timestamp -> new SearchResult(
                        id, title, url, description, displayUrl,
                        position, engine, isAd, richSnippet, timestamp
                )))))))))));
    }

    /**
     * 生成包含复杂 richSnippet 的 SearchResult 对象
     */
    @Provide
    Arbitrary<SearchResult> searchResultsWithComplexRichSnippet() {
        return Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(50)
                .flatMap(id -> Arbitraries.strings().alpha().ofMinLength(5).ofMaxLength(100)
                .flatMap(title -> urls()
                .flatMap(url -> Arbitraries.strings().alpha().ofMinLength(10).ofMaxLength(200)
                .flatMap(description -> urls()
                .flatMap(displayUrl -> Arbitraries.integers().between(1, 100)
                .flatMap(position -> engines()
                .flatMap(engine -> Arbitraries.of(true, false)
                .flatMap(isAd -> complexRichSnippets()
                .flatMap(richSnippet -> timestamps()
                .map(timestamp -> new SearchResult(
                        id, title, url, description, displayUrl,
                        position, engine, isAd, richSnippet, timestamp
                )))))))))));
    }

    /**
     * 生成 URL
     */
    private Arbitrary<String> urls() {
        return Combinators.combine(
                Arbitraries.of("http", "https"),
                Arbitraries.strings().alpha().ofMinLength(5).ofMaxLength(20),
                Arbitraries.of("com", "org", "net", "cn")
        ).as((protocol, domain, tld) -> 
                String.format("%s://www.%s.%s/path", protocol, domain, tld));
    }

    /**
     * 生成搜索引擎名称
     */
    private Arbitrary<String> engines() {
        return Arbitraries.of("google", "bing", "baidu", "duckduckgo");
    }

    /**
     * 生成时间戳
     */
    private Arbitrary<Instant> timestamps() {
        return Arbitraries.longs()
                .between(1609459200L, 1893456000L)  // 2021-01-01 到 2030-01-01
                .map(Instant::ofEpochSecond);
    }

    /**
     * 生成简单的 richSnippet
     */
    private Arbitrary<Map<String, Object>> richSnippets() {
        return Arbitraries.maps(
                Arbitraries.of("rating", "price", "author", "date", "category"),
                Arbitraries.oneOf(
                        Arbitraries.strings().alpha().ofMaxLength(50),
                        Arbitraries.integers().between(1, 100).map(Object.class::cast),
                        Arbitraries.doubles().between(0.0, 5.0).map(Object.class::cast)
                )
        ).ofMinSize(0).ofMaxSize(5);
    }

    /**
     * 生成复杂的 richSnippet（包含嵌套结构）
     */
    private Arbitrary<Map<String, Object>> complexRichSnippets() {
        return Arbitraries.lazy(() -> {
            Map<String, Object> snippet = new HashMap<>();
            
            // 添加简单字段
            snippet.put("rating", 4.5);
            snippet.put("price", "$99.99");
            snippet.put("author", "John Doe");
            
            // 添加嵌套 Map
            Map<String, Object> nested = new HashMap<>();
            nested.put("views", 1000);
            nested.put("likes", 50);
            snippet.put("stats", nested);
            
            // 添加数组
            snippet.put("tags", java.util.List.of("java", "testing", "automation"));
            
            return Arbitraries.just(snippet);
        });
    }
}
