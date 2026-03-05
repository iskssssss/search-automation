package com.zhixiaoyuan.search.infrastructure.validator;

import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.cache.CacheKeyGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.Serializable;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/**
 * robots.txt 验证器
 * 
 * 功能：
 * 1. 解析 robots.txt 文件
 * 2. 验证 URL 访问权限
 * 3. 使用 CacheService 缓存解析结果（支持分布式）
 * 
 * 需求：12.4 - 合规性与反爬策略
 * 
 * 模块：search-infrastructure
 */
@Component
public class RobotsTxtValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(RobotsTxtValidator.class);
    private static final String ROBOTS_CACHE_PREFIX = "robots";
    private static final String DEFAULT_USER_AGENT = "*";
    
    private final RestTemplate restTemplate;
    private final CacheService cacheService;
    
    public RobotsTxtValidator(
            RestTemplate restTemplate,
            CacheService cacheService) {
        this.restTemplate = restTemplate;
        this.cacheService = cacheService;
    }
    
    /**
     * 检查 URL 是否允许访问
     * 
     * @param url 目标 URL
     * @param userAgent User-Agent 字符串
     * @return true 如果允许访问
     */
    public boolean isAllowed(String url, String userAgent) {
        try {
            URI uri = new URI(url);
            String baseUrl = getBaseUrl(uri);
            
            // 获取或加载 robots.txt 规则
            RobotsRules rules = getRules(baseUrl);
            
            // 检查路径是否允许访问
            String path = uri.getPath();
            if (path == null || path.isEmpty()) {
                path = "/";
            }
            
            return rules.isAllowed(path, userAgent);
            
        } catch (URISyntaxException e) {
            logger.warn("无效的 URL: {}", url, e);
            return true; // 默认允许
        } catch (Exception e) {
            logger.error("检查 robots.txt 时发生错误: {}", url, e);
            return true; // 出错时默认允许
        }
    }
    
    /**
     * 获取指定域名的 robots.txt 规则
     */
    private RobotsRules getRules(String baseUrl) {
        try {
            String cacheKey = buildCacheKey(baseUrl);
            Optional<RobotsRules> cached = cacheService.get(cacheKey, RobotsRules.class);
            
            if (cached.isPresent()) {
                logger.debug("从缓存获取 robots.txt 规则: {}", baseUrl);
                return cached.get();
            }
            
            // 缓存未命中，获取并解析
            RobotsRules rules = fetchAndParseRobotsTxt(baseUrl);
            
            // 存储到缓存（缓存 24 小时）
            cacheService.put(cacheKey, rules, Duration.ofHours(24));
            
            return rules;
            
        } catch (Exception e) {
            logger.error("获取 robots.txt 规则失败: {}", baseUrl, e);
            return RobotsRules.allowAll();
        }
    }
    
    /**
     * 获取基础 URL（协议 + 域名）
     */
    private String getBaseUrl(URI uri) {
        return uri.getScheme() + "://" + uri.getHost() + 
               (uri.getPort() != -1 ? ":" + uri.getPort() : "");
    }
    
    /**
     * 获取并解析 robots.txt
     */
    private RobotsRules fetchAndParseRobotsTxt(String baseUrl) {
        String robotsTxtUrl = baseUrl + "/robots.txt";
        
        try {
            logger.info("正在获取 robots.txt: {}", robotsTxtUrl);
            
            String content = restTemplate.getForObject(robotsTxtUrl, String.class);
            
            if (content == null || content.isEmpty()) {
                logger.warn("robots.txt 为空: {}", robotsTxtUrl);
                return RobotsRules.allowAll();
            }
            
            return parseRobotsTxt(content);
            
        } catch (Exception e) {
            logger.warn("无法获取 robots.txt: {}, 默认允许所有访问", robotsTxtUrl, e);
            return RobotsRules.allowAll();
        }
    }
    
    /**
     * 解析 robots.txt 内容
     */
    private RobotsRules parseRobotsTxt(String content) {
        RobotsRules rules = new RobotsRules();
        
        String[] lines = content.split("\n");
        String currentUserAgent = null;
        
        for (String line : lines) {
            // 移除注释和空白
            int commentIndex = line.indexOf('#');
            if (commentIndex != -1) {
                line = line.substring(0, commentIndex);
            }
            line = line.trim();
            
            if (line.isEmpty()) {
                continue;
            }
            
            // 解析指令
            String[] parts = line.split(":", 2);
            if (parts.length != 2) {
                continue;
            }
            
            String directive = parts[0].trim().toLowerCase();
            String value = parts[1].trim();
            
            switch (directive) {
                case "user-agent":
                    currentUserAgent = value;
                    break;
                    
                case "disallow":
                    if (currentUserAgent != null && !value.isEmpty()) {
                        rules.addDisallowRule(currentUserAgent, value);
                    }
                    break;
                    
                case "allow":
                    if (currentUserAgent != null && !value.isEmpty()) {
                        rules.addAllowRule(currentUserAgent, value);
                    }
                    break;
                    
                case "crawl-delay":
                    if (currentUserAgent != null) {
                        try {
                            int delay = Integer.parseInt(value);
                            rules.setCrawlDelay(currentUserAgent, delay);
                        } catch (NumberFormatException e) {
                            logger.warn("无效的 Crawl-delay 值: {}", value);
                        }
                    }
                    break;
                    
                default:
                    // 忽略未知指令
                    break;
            }
        }
        
        return rules;
    }
    
    /**
     * 清除缓存
     */
    public void clearCache() {
        cacheService.clear();
        logger.info("robots.txt 缓存已清除");
    }
    
    /**
     * 清除指定域名的缓存
     */
    public void clearCache(String baseUrl) {
        String cacheKey = buildCacheKey(baseUrl);
        cacheService.delete(cacheKey);
        logger.info("已清除 {} 的 robots.txt 缓存", baseUrl);
    }
    
    /**
     * 构建缓存键
     */
    private String buildCacheKey(String baseUrl) {
        return CacheKeyGenerator.generate(ROBOTS_CACHE_PREFIX, baseUrl);
    }
    
    /**
     * robots.txt 规则集
     */
    static class RobotsRules implements Serializable {
        
        private static final long serialVersionUID = 1L;
        
        // User-Agent -> Disallow 规则列表
        private final Map<String, List<PathPattern>> disallowRules = new HashMap<>();
        
        // User-Agent -> Allow 规则列表
        private final Map<String, List<PathPattern>> allowRules = new HashMap<>();
        
        // User-Agent -> Crawl-Delay（秒）
        private final Map<String, Integer> crawlDelays = new HashMap<>();
        
        /**
         * 创建允许所有访问的规则
         */
        static RobotsRules allowAll() {
            return new RobotsRules();
        }
        
        /**
         * 添加 Disallow 规则
         */
        void addDisallowRule(String userAgent, String path) {
            disallowRules.computeIfAbsent(userAgent, k -> new ArrayList<>())
                         .add(new PathPattern(path));
        }
        
        /**
         * 添加 Allow 规则
         */
        void addAllowRule(String userAgent, String path) {
            allowRules.computeIfAbsent(userAgent, k -> new ArrayList<>())
                      .add(new PathPattern(path));
        }
        
        /**
         * 设置 Crawl-Delay
         */
        void setCrawlDelay(String userAgent, int delay) {
            crawlDelays.put(userAgent, delay);
        }
        
        /**
         * 检查路径是否允许访问
         */
        boolean isAllowed(String path, String userAgent) {
            // 优先检查特定 User-Agent 的规则
            if (hasRulesFor(userAgent)) {
                Boolean result = checkRules(path, userAgent);
                return result != null ? result : true;
            }
            
            // 如果没有特定规则，使用通配符规则
            Boolean result = checkRules(path, DEFAULT_USER_AGENT);
            if (result != null) {
                return result;
            }
            
            // 如果没有任何规则，默认允许
            return true;
        }
        
        /**
         * 检查是否有特定 User-Agent 的规则
         */
        private boolean hasRulesFor(String userAgent) {
            return (allowRules.containsKey(userAgent) && !allowRules.get(userAgent).isEmpty()) ||
                   (disallowRules.containsKey(userAgent) && !disallowRules.get(userAgent).isEmpty());
        }
        
        /**
         * 检查特定 User-Agent 的规则
         */
        private Boolean checkRules(String path, String userAgent) {
            String longestMatch = null;
            Boolean isAllow = null;
            
            // 检查 Allow 规则
            List<PathPattern> allows = allowRules.get(userAgent);
            if (allows != null) {
                for (PathPattern pattern : allows) {
                    if (pattern.matches(path)) {
                        String patternStr = pattern.toString();
                        if (longestMatch == null || patternStr.length() > longestMatch.length()) {
                            longestMatch = patternStr;
                            isAllow = true;
                        }
                    }
                }
            }
            
            // 检查 Disallow 规则
            List<PathPattern> disallows = disallowRules.get(userAgent);
            if (disallows != null) {
                for (PathPattern pattern : disallows) {
                    if (pattern.matches(path)) {
                        String patternStr = pattern.toString();
                        if (longestMatch == null || patternStr.length() > longestMatch.length()) {
                            longestMatch = patternStr;
                            isAllow = false;
                        }
                    }
                }
            }
            
            return isAllow;
        }
        
        /**
         * 获取 Crawl-Delay
         */
        Integer getCrawlDelay(String userAgent) {
            Integer delay = crawlDelays.get(userAgent);
            if (delay == null && !userAgent.equals(DEFAULT_USER_AGENT)) {
                delay = crawlDelays.get(DEFAULT_USER_AGENT);
            }
            return delay;
        }
    }
    
    /**
     * 路径匹配模式
     */
    static class PathPattern implements Serializable {
        
        private static final long serialVersionUID = 1L;
        
        private final String pattern;
        private transient Pattern regex;
        
        PathPattern(String pattern) {
            this.pattern = pattern;
            this.regex = compilePattern(pattern);
        }
        
        /**
         * 将 robots.txt 路径模式编译为正则表达式
         */
        private Pattern compilePattern(String pattern) {
            StringBuilder regex = new StringBuilder("^");
            
            boolean endsWithDollar = pattern.endsWith("$");
            String workPattern = endsWithDollar ? pattern.substring(0, pattern.length() - 1) : pattern;
            
            for (int i = 0; i < workPattern.length(); i++) {
                char c = workPattern.charAt(i);
                if (c == '*') {
                    regex.append(".*");
                } else if ("[]{}()+.^|\\?".indexOf(c) != -1) {
                    regex.append('\\').append(c);
                } else {
                    regex.append(c);
                }
            }
            
            if (endsWithDollar) {
                regex.append('$');
            } else {
                regex.append(".*");
            }
            
            return Pattern.compile(regex.toString());
        }
        
        /**
         * 检查路径是否匹配模式
         */
        boolean matches(String path) {
            if (regex == null) {
                regex = compilePattern(pattern);
            }
            return regex.matcher(path).matches();
        }
        
        @Override
        public String toString() {
            return pattern;
        }
    }
}
