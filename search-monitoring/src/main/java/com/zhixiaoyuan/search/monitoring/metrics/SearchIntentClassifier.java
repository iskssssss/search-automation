package com.zhixiaoyuan.search.monitoring.metrics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 搜索意图分类器
 * 
 * 将搜索查询分类为以下三种意图：
 * 1. Informational（信息型）：寻找信息、知识、答案
 * 2. Navigational（导航型）：寻找特定网站或页面
 * 3. Transactional（交易型）：购买、下载、注册等行为
 * 
 * 设计特性 8：可观测性增强 - 业务指标监控
 * 需求: 8.4
 * 
 * @author zhixiaoyuan
 * @since 1.0
 */
@Component
public class SearchIntentClassifier {
    
    private static final Logger logger = LoggerFactory.getLogger(SearchIntentClassifier.class);
    
    // 信息型关键词
    private static final List<String> INFORMATIONAL_KEYWORDS = Arrays.asList(
        "what", "how", "why", "when", "where", "who", "which",
        "什么", "如何", "怎么", "为什么", "哪里", "谁", "哪个",
        "是什么", "怎样", "怎么样", "教程", "指南", "介绍",
        "tutorial", "guide", "learn", "explain", "definition"
    );
    
    // 导航型关键词
    private static final List<String> NAVIGATIONAL_KEYWORDS = Arrays.asList(
        "login", "sign in", "官网", "网站", "homepage", "site",
        "登录", "注册", "官方", "首页", "主页"
    );
    
    // 交易型关键词
    private static final List<String> TRANSACTIONAL_KEYWORDS = Arrays.asList(
        "buy", "purchase", "order", "download", "install", "price",
        "购买", "下单", "订购", "下载", "安装", "价格", "多少钱",
        "优惠", "折扣", "促销", "deal", "discount", "coupon"
    );
    
    /**
     * 搜索意图枚举
     */
    public enum SearchIntent {
        /**
         * 信息型：寻找信息、知识、答案
         */
        INFORMATIONAL,
        
        /**
         * 导航型：寻找特定网站或页面
         */
        NAVIGATIONAL,
        
        /**
         * 交易型：购买、下载、注册等行为
         */
        TRANSACTIONAL,
        
        /**
         * 未知：无法明确分类
         */
        UNKNOWN
    }
    
    /**
     * 分类搜索意图
     * 
     * 分类规则：
     * 1. 检查是否包含交易型关键词（优先级最高）
     * 2. 检查是否包含导航型关键词
     * 3. 检查是否包含信息型关键词
     * 4. 默认为信息型（大多数搜索都是信息型）
     * 
     * @param keyword 搜索关键词
     * @return 搜索意图
     */
    public SearchIntent classifyIntent(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            logger.debug("关键词为空，返回 UNKNOWN 意图");
            return SearchIntent.UNKNOWN;
        }
        
        String normalizedKeyword = keyword.toLowerCase(Locale.ROOT);
        
        // 1. 检查交易型关键词（优先级最高）
        if (containsAnyKeyword(normalizedKeyword, TRANSACTIONAL_KEYWORDS)) {
            logger.debug("分类为 TRANSACTIONAL 意图: keyword={}", keyword);
            return SearchIntent.TRANSACTIONAL;
        }
        
        // 2. 检查导航型关键词
        if (containsAnyKeyword(normalizedKeyword, NAVIGATIONAL_KEYWORDS)) {
            logger.debug("分类为 NAVIGATIONAL 意图: keyword={}", keyword);
            return SearchIntent.NAVIGATIONAL;
        }
        
        // 3. 检查信息型关键词
        if (containsAnyKeyword(normalizedKeyword, INFORMATIONAL_KEYWORDS)) {
            logger.debug("分类为 INFORMATIONAL 意图: keyword={}", keyword);
            return SearchIntent.INFORMATIONAL;
        }
        
        // 4. 默认为信息型（大多数搜索都是信息型）
        logger.debug("默认分类为 INFORMATIONAL 意图: keyword={}", keyword);
        return SearchIntent.INFORMATIONAL;
    }
    
    /**
     * 检查关键词是否包含任何目标关键词
     * 
     * @param keyword 搜索关键词（已转小写）
     * @param targetKeywords 目标关键词列表
     * @return true 如果包含任何目标关键词
     */
    private boolean containsAnyKeyword(String keyword, List<String> targetKeywords) {
        return targetKeywords.stream()
            .anyMatch(keyword::contains);
    }
}
