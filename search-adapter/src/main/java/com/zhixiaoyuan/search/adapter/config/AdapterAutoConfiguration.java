package com.zhixiaoyuan.search.adapter.config;

import com.zhixiaoyuan.search.adapter.registry.AdapterRegistry;
import com.zhixiaoyuan.search.domain.adapter.SearchEngineAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 适配器自动配置类
 * 
 * 功能：
 * - 自动发现所有 SearchEngineAdapter Bean
 * - 自动注册到 AdapterRegistry
 * 
 * @author zhixiaoyuan
 * @since 1.0.0
 */
@Component
public class AdapterAutoConfiguration implements ApplicationRunner, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(AdapterAutoConfiguration.class);

    private final AdapterRegistry adapterRegistry;
    private final List<SearchEngineAdapter> adapters;

    /**
     * 构造函数
     * <p>
     * Spring 会自动注入所有 SearchEngineAdapter 类型的 Bean
     *
     * @param adapterRegistry 适配器注册中心
     * @param adapters        所有适配器实例
     */
    public AdapterAutoConfiguration(
            AdapterRegistry adapterRegistry,
            List<SearchEngineAdapter> adapters
    ) {
        this.adapterRegistry = adapterRegistry;
        this.adapters = adapters;
    }

    /**
     * 初始化方法
     * <p>
     * 在 Bean 创建后自动执行：
     * 1. 遍历所有适配器
     * 2. 注册到 AdapterRegistry
     */
    @Override
    public void run(ApplicationArguments args) throws Exception {
        logger.info("开始自动注册搜索引擎适配器，共 {} 个", adapters.size());

        for (SearchEngineAdapter adapter : adapters) {
            try {
                adapterRegistry.register(adapter);
                logger.info("成功注册适配器: {} v{}", adapter.getName(), adapter.getVersion());
            } catch (Exception e) {
                logger.error("注册适配器失败: {} v{}", adapter.getName(), adapter.getVersion(), e);
            }
        }

        logger.info("适配器自动注册完成，支持的搜索引擎: {}",
                adapterRegistry.getSupportedEngines());
    }

    @Override
    public void destroy() throws Exception {

    }
}
