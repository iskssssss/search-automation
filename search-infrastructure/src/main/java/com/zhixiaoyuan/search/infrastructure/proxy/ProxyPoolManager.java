package com.zhixiaoyuan.search.infrastructure.proxy;

import com.zhixiaoyuan.search.domain.service.CacheService;
import com.zhixiaoyuan.search.infrastructure.cache.CacheKeyGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 代理池管理器
 * 
 * 功能：
 * 1. 管理代理 IP 池（使用 CacheService 存储，支持分布式）
 * 2. 实现轮换策略（轮询、随机、加权）
 * 3. 跟踪代理失败次数
 * 4. 自动淘汰失败率高的代理
 * 
 * 需求：12.3 - 代理池管理和轮换
 * 
 * 模块：search-infrastructure
 */
public class ProxyPoolManager {
    
    private static final Logger logger = LoggerFactory.getLogger(ProxyPoolManager.class);
    private static final String PROXY_KEY_PREFIX = "proxy";
    private static final String PROXY_SET_KEY = "proxy:set";
    private static final String ROUND_ROBIN_INDEX_KEY = "proxy:round_robin_index";
    
    private final CacheService cacheService;
    
    // 配置参数
    private final int maxFailureCount;
    private final double failureRateThreshold;
    private final RotationStrategy rotationStrategy;
    
    /**
     * 构造函数
     */
    public ProxyPoolManager(
        CacheService cacheService,
        int maxFailureCount,
        double failureRateThreshold,
        RotationStrategy rotationStrategy
    ) {
        this.cacheService = cacheService;
        this.maxFailureCount = maxFailureCount;
        this.failureRateThreshold = failureRateThreshold;
        this.rotationStrategy = rotationStrategy;
        
        logger.info("代理池管理器初始化完成 - 最大失败次数: {}, 失败率阈值: {}, 轮换策略: {}", 
            maxFailureCount, failureRateThreshold, rotationStrategy);
    }
    
    /**
     * 默认构造函数
     */
    public ProxyPoolManager(CacheService cacheService) {
        this(cacheService, 10, 0.5, RotationStrategy.ROUND_ROBIN);
    }
    
    public void addProxy(String proxyAddress) {
        if (proxyAddress == null || proxyAddress.isBlank()) {
            logger.warn("尝试添加空代理地址，已忽略");
            return;
        }
        
        try {
            String proxyKey = buildProxyKey(proxyAddress);
            ProxyMetadata metadata = new ProxyMetadata(proxyAddress);
            
            cacheService.put(proxyKey, metadata, Duration.ofDays(30));
            cacheService.sAdd(PROXY_SET_KEY, proxyAddress);
            
            logger.info("代理已添加到池中: {}", proxyAddress);
        } catch (Exception e) {
            logger.error("添加代理失败: {}", proxyAddress, e);
        }
    }
    
    public void addProxies(List<String> proxyAddresses) {
        if (proxyAddresses == null || proxyAddresses.isEmpty()) {
            logger.warn("尝试添加空代理列表，已忽略");
            return;
        }
        
        proxyAddresses.forEach(this::addProxy);
        logger.info("批量添加代理完成，共 {} 个", proxyAddresses.size());
    }
    
    public String getNextProxy() {
        List<String> availableProxies = getAvailableProxies();
        
        if (availableProxies.isEmpty()) {
            logger.warn("代理池中没有可用代理");
            return null;
        }
        
        String selectedProxy = switch (rotationStrategy) {
            case ROUND_ROBIN -> selectRoundRobin(availableProxies);
            case RANDOM -> selectRandom(availableProxies);
            case WEIGHTED -> selectWeighted(availableProxies);
        };
        
        logger.debug("选择代理: {} (策略: {})", selectedProxy, rotationStrategy);
        return selectedProxy;
    }
    
    public void recordSuccess(String proxyAddress) {
        try {
            String proxyKey = buildProxyKey(proxyAddress);
            ProxyMetadata metadata = getProxyMetadata(proxyAddress);
            
            if (metadata != null) {
                metadata.recordSuccess();
                cacheService.put(proxyKey, metadata, Duration.ofDays(30));
                
                logger.debug("代理成功记录: {} (成功: {}, 失败: {})", 
                    proxyAddress, metadata.getSuccessCount(), metadata.getFailureCount());
            }
        } catch (Exception e) {
            logger.error("记录代理成功失败: {}", proxyAddress, e);
        }
    }
    
    public void recordFailure(String proxyAddress) {
        try {
            String proxyKey = buildProxyKey(proxyAddress);
            ProxyMetadata metadata = getProxyMetadata(proxyAddress);
            
            if (metadata != null) {
                metadata.recordFailure();
                cacheService.put(proxyKey, metadata, Duration.ofDays(30));
                
                logger.warn("代理失败记录: {} (成功: {}, 失败: {}, 失败率: {})",
                    proxyAddress, metadata.getSuccessCount(), metadata.getFailureCount(), metadata.getFailureRate());
                
                if (shouldRemoveProxy(metadata)) {
                    removeProxy(proxyAddress);
                    logger.error("代理已淘汰（失败率过高）: {} (失败次数: {}, 失败率: {})",
                        proxyAddress, metadata.getFailureCount(), metadata.getFailureRate());
                }
            }
        } catch (Exception e) {
            logger.error("记录代理失败失败: {}", proxyAddress, e);
        }
    }
    
    public void removeProxy(String proxyAddress) {
        try {
            String proxyKey = buildProxyKey(proxyAddress);
            cacheService.delete(proxyKey);
            cacheService.sRemove(PROXY_SET_KEY, proxyAddress);
            
            logger.info("代理已从池中移除: {}", proxyAddress);
        } catch (Exception e) {
            logger.error("移除代理失败: {}", proxyAddress, e);
        }
    }
    
    private List<String> getAvailableProxies() {
        try {
            Set<String> proxySet = cacheService.sMembers(PROXY_SET_KEY, String.class);
            if (proxySet == null || proxySet.isEmpty()) {
                return Collections.emptyList();
            }
            
            return proxySet.stream()
                .map(Object::toString)
                .filter(proxy -> {
                    ProxyMetadata metadata = getProxyMetadata(proxy);
                    return metadata != null && !shouldRemoveProxy(metadata);
                })
                .sorted()
                .collect(Collectors.toList());
        } catch (Exception e) {
            logger.error("获取可用代理失败", e);
            return Collections.emptyList();
        }
    }
    
    private boolean shouldRemoveProxy(ProxyMetadata metadata) {
        if (metadata.getConsecutiveFailures() >= maxFailureCount) {
            return true;
        }
        
        int totalRequests = metadata.getSuccessCount() + metadata.getFailureCount();
        if (totalRequests >= 10 && metadata.getFailureRate() >= failureRateThreshold) {
            return true;
        }
        
        return false;
    }
    
    private String selectRoundRobin(List<String> availableProxies) {
        try {
            Long index = cacheService.increment(ROUND_ROBIN_INDEX_KEY);
            if (index == null) {
                index = 0L;
            }
            
            int selectedIndex = (int) (index % availableProxies.size());
            return availableProxies.get(selectedIndex);
        } catch (Exception e) {
            logger.error("轮询选择代理失败", e);
            return availableProxies.get(0);
        }
    }
    
    private String selectRandom(List<String> availableProxies) {
        Random random = new Random();
        int index = random.nextInt(availableProxies.size());
        return availableProxies.get(index);
    }
    
    private String selectWeighted(List<String> availableProxies) {
        Map<String, Double> weights = new HashMap<>();
        double totalWeight = 0.0;
        
        for (String proxy : availableProxies) {
            ProxyMetadata metadata = getProxyMetadata(proxy);
            if (metadata == null) continue;
            
            double weight = metadata.getSuccessRate();
            if (metadata.getSuccessCount() + metadata.getFailureCount() == 0) {
                weight = 0.5;
            }
            
            weights.put(proxy, weight);
            totalWeight += weight;
        }
        
        Random random = new Random();
        double randomValue = random.nextDouble() * totalWeight;
        double cumulativeWeight = 0.0;
        
        for (String proxy : availableProxies) {
            Double weight = weights.get(proxy);
            if (weight == null) continue;
            
            cumulativeWeight += weight;
            if (randomValue <= cumulativeWeight) {
                return proxy;
            }
        }
        
        return availableProxies.get(0);
    }
    
    public ProxyPoolStatistics getStatistics() {
        try {
            Set<String> proxySet = cacheService.sMembers(PROXY_SET_KEY, String.class);
            int totalProxies = proxySet != null ? proxySet.size() : 0;
            int availableProxies = getAvailableProxies().size();
            
            int totalSuccess = 0;
            int totalFailure = 0;
            
            if (proxySet != null) {
                for (String proxy : proxySet) {
                    ProxyMetadata metadata = getProxyMetadata(proxy);
                    if (metadata != null) {
                        totalSuccess += metadata.getSuccessCount();
                        totalFailure += metadata.getFailureCount();
                    }
                }
            }
            
            double overallSuccessRate = totalSuccess + totalFailure > 0 
                ? (double) totalSuccess / (totalSuccess + totalFailure) 
                : 0.0;
            
            return new ProxyPoolStatistics(
                totalProxies, availableProxies, totalSuccess, totalFailure, overallSuccessRate
            );
        } catch (Exception e) {
            logger.error("获取代理池统计信息失败", e);
            return new ProxyPoolStatistics(0, 0, 0, 0, 0.0);
        }
    }
    
    public ProxyMetadata getProxyMetadata(String proxyAddress) {
        try {
            String proxyKey = buildProxyKey(proxyAddress);
            Optional<ProxyMetadata> metadata = cacheService.get(proxyKey, ProxyMetadata.class);
            return metadata.orElse(null);
        } catch (Exception e) {
            logger.error("获取代理元数据失败: {}", proxyAddress, e);
            return null;
        }
    }
    
    public void clear() {
        try {
            Set<String> proxySet = cacheService.sMembers(PROXY_SET_KEY, String.class);
            if (proxySet != null) {
                for (String proxy : proxySet) {
                    String proxyKey = buildProxyKey(proxy);
                    cacheService.delete(proxyKey);
                }
            }
            
            cacheService.delete(PROXY_SET_KEY);
            cacheService.delete(ROUND_ROBIN_INDEX_KEY);
            
            logger.info("代理池已清空");
        } catch (Exception e) {
            logger.error("清空代理池失败", e);
        }
    }
    
    public int size() {
        try {
            Long size = cacheService.sSize(PROXY_SET_KEY);
            return size != null ? size.intValue() : 0;
        } catch (Exception e) {
            logger.error("获取代理池大小失败", e);
            return 0;
        }
    }
    
    public int availableCount() {
        return getAvailableProxies().size();
    }
    
    private String buildProxyKey(String proxyAddress) {
        return CacheKeyGenerator.generate(PROXY_KEY_PREFIX, proxyAddress);
    }
}
