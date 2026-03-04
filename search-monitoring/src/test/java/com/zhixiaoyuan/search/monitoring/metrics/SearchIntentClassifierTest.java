package com.zhixiaoyuan.search.monitoring.metrics;

import com.zhixiaoyuan.search.monitoring.metrics.SearchIntentClassifier.SearchIntent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SearchIntentClassifier 单元测试
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@DisplayName("搜索意图分类器测试")
class SearchIntentClassifierTest {
    
    private SearchIntentClassifier classifier;
    
    @BeforeEach
    void setUp() {
        classifier = new SearchIntentClassifier();
    }
    
    @Test
    @DisplayName("空关键词应返回 UNKNOWN 意图")
    void testEmptyKeyword() {
        assertEquals(SearchIntent.UNKNOWN, classifier.classifyIntent(""));
        assertEquals(SearchIntent.UNKNOWN, classifier.classifyIntent("   "));
        assertEquals(SearchIntent.UNKNOWN, classifier.classifyIntent(null));
    }
    
    @Test
    @DisplayName("信息型关键词应分类为 INFORMATIONAL")
    void testInformationalKeywords() {
        // 英文关键词
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("what is java"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("how to learn python"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("why is the sky blue"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("when was java created"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("where is silicon valley"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("who invented java"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("java tutorial"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("spring boot guide"));
        
        // 中文关键词
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("什么是 Java"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("如何学习 Python"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("为什么天空是蓝色的"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("Java 教程"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("Spring Boot 指南"));
    }
    
    @Test
    @DisplayName("导航型关键词应分类为 NAVIGATIONAL")
    void testNavigationalKeywords() {
        // 英文关键词
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("google login"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("facebook sign in"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("github homepage"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("amazon site"));
        
        // 中文关键词
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("淘宝登录"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("百度官网"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("京东首页"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("微信官方网站"));
    }
    
    @Test
    @DisplayName("交易型关键词应分类为 TRANSACTIONAL（优先级最高）")
    void testTransactionalKeywords() {
        // 英文关键词
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("buy iphone"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("purchase laptop"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("order pizza"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("download chrome"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("install docker"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("iphone price"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("best deal on laptops"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("discount coupon"));
        
        // 中文关键词
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("购买 iPhone"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("下单外卖"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("下载微信"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("iPhone 价格"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("iPhone 多少钱"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("优惠券"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("促销活动"));
    }
    
    @Test
    @DisplayName("交易型关键词优先级高于导航型")
    void testTransactionalOverNavigational() {
        // 包含交易型和导航型关键词，应分类为交易型
        assertEquals(SearchIntent.TRANSACTIONAL, 
            classifier.classifyIntent("amazon login to buy"));
        assertEquals(SearchIntent.TRANSACTIONAL, 
            classifier.classifyIntent("淘宝官网购买"));
    }
    
    @Test
    @DisplayName("交易型关键词优先级高于信息型")
    void testTransactionalOverInformational() {
        // 包含交易型和信息型关键词，应分类为交易型
        assertEquals(SearchIntent.TRANSACTIONAL, 
            classifier.classifyIntent("how to buy iphone"));
        assertEquals(SearchIntent.TRANSACTIONAL, 
            classifier.classifyIntent("如何购买 iPhone"));
    }
    
    @Test
    @DisplayName("导航型关键词优先级高于信息型")
    void testNavigationalOverInformational() {
        // 包含导航型和信息型关键词，应分类为导航型
        assertEquals(SearchIntent.NAVIGATIONAL, 
            classifier.classifyIntent("what is google login"));
        assertEquals(SearchIntent.NAVIGATIONAL, 
            classifier.classifyIntent("什么是淘宝官网"));
    }
    
    @Test
    @DisplayName("不包含特定关键词的查询应默认为 INFORMATIONAL")
    void testDefaultToInformational() {
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("java programming"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("spring framework"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("machine learning"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("Java 编程"));
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("机器学习"));
    }
    
    @Test
    @DisplayName("大小写不敏感")
    void testCaseInsensitive() {
        assertEquals(SearchIntent.INFORMATIONAL, classifier.classifyIntent("WHAT IS JAVA"));
        assertEquals(SearchIntent.NAVIGATIONAL, classifier.classifyIntent("GOOGLE LOGIN"));
        assertEquals(SearchIntent.TRANSACTIONAL, classifier.classifyIntent("BUY IPHONE"));
    }
}
