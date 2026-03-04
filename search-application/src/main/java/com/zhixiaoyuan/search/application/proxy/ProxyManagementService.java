package com.zhixiaoyuan.search.application.proxy;

import com.zhixiaoyuan.search.infrastructure.proxy.ProxyPoolManager;
import com.zhixiaoyuan.search.infrastructure.proxy.ProxyPoolStatistics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 代理管理服务
 * 
 * 封装代理池管理逻辑，提供简化的代理操作接口：
 * - 获取可用代理
 * - 记录代理成功/失败
 * - 自动切换代理
 * - 代理池统计
 * 
 * 简化调用方的使用，将复杂的代理管理逻辑封装在服务层。
 * 
 * 模块：search-application
 */
@Service
public class ProxyManagementService {
    
    private static final Logger logger = LoggerFactory.getLogger(ProxyManagementService.class);
    
    private final ProxyPoolManager proxyPoolManager;
    
    public ProxyManagementService(ProxyPoolManager proxyPoolManager) {
        this.proxyPoolManager = proxyPoolManager;
    }
    
    /**
     * 获取下一个可用代理
     * 
     * @return 代理地址（格式：host:port），如果没有可用代理则返回 null
     */
    public String getNextProxy() {
        String proxy = proxyPoolManager.getNextProxy();
        
        if (proxy != null) {
            logger.debug("获取代理: {}", proxy);
        } else {
            logger.warn("代理池中没有可用代理");
        }
        
        return proxy;
    }
    
    /**
     * 记录代理使用成功
     * 
     * @param proxyAddress 代理地址
     */
    public void recordSuccess(String proxyAddress) {
        if (proxyAddress == null || proxyAddress.isEmpty()) {
            return;
        }
        
        proxyPoolManager.recordSuccess(proxyAddress);
        logger.debug("代理成功: {}", proxyAddress);
    }
    
    /**
     * 记录代理使用失败
     * 
     * @param proxyAddress 代理地址
     */
    public void recordFailure(String proxyAddress) {
        if (proxyAddress == null || proxyAddress.isEmpty()) {
            return;
        }
        
        proxyPoolManager.recordFailure(proxyAddress);
        logger.warn("代理失败: {}", proxyAddress);
    }
    
    /**
     * 自动切换代理（当前代理失败时）
     * 
     * @param currentProxy 当前失败的代理
     * @return 新的代理地址，如果没有可用代理则返回 null
     */
    public String switchProxy(String currentProxy) {
        if (currentProxy != null && !currentProxy.isEmpty()) {
            recordFailure(currentProxy);
        }
        
        String newProxy = getNextProxy();
        
        if (newProxy != null) {
            logger.info("代理切换: {} -> {}", currentProxy, newProxy);
        } else {
            logger.error("代理切换失败，没有可用代理");
        }
        
        return newProxy;
    }
    
    /**
     * 检查是否有可用代理
     * 
     * @return true 如果有可用代理
     */
    public boolean hasAvailableProxy() {
        return proxyPoolManager.availableCount() > 0;
    }
    
    /**
     * 获取代理池统计信息
     * 
     * @return 统计信息
     */
    public ProxyPoolStatistics getStatistics() {
        return proxyPoolManager.getStatistics();
    }
    
    /**
     * 添加代理到池中
     * 
     * @param proxyAddress 代理地址（格式：host:port）
     */
    public void addProxy(String proxyAddress) {
        proxyPoolManager.addProxy(proxyAddress);
        logger.info("添加代理: {}", proxyAddress);
    }
    
    /**
     * 批量添加代理
     * 
     * @param proxyAddresses 代理地址列表
     */
    public void addProxies(java.util.List<String> proxyAddresses) {
        proxyPoolManager.addProxies(proxyAddresses);
        logger.info("批量添加代理: count={}", proxyAddresses.size());
    }
    
    /**
     * 移除代理
     * 
     * @param proxyAddress 代理地址
     */
    public void removeProxy(String proxyAddress) {
        proxyPoolManager.removeProxy(proxyAddress);
        logger.info("移除代理: {}", proxyAddress);
    }
    
    /**
     * 清空代理池
     */
    public void clearAll() {
        proxyPoolManager.clear();
        logger.info("代理池已清空");
    }
}
