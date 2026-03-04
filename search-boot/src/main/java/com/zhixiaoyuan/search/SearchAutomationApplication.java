package com.zhixiaoyuan.search;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Selenium 搜索自动化系统 - Spring Boot 主启动类
 * 
 * <p>功能说明：
 * <ul>
 *   <li>作为整个应用的启动入口</li>
 *   <li>自动扫描所有模块的组件（@Component, @Service, @Repository, @Controller）</li>
 *   <li>启用配置属性扫描（@ConfigurationProperties）</li>
 *   <li>启用异步任务支持（@EnableAsync）</li>
 *   <li>启用定时任务支持（@EnableScheduling）</li>
 * </ul>
 * 
 * <p>模块依赖：
 * <ul>
 *   <li>search-api - REST API 接口层</li>
 *   <li>search-application - 应用服务层</li>
 *   <li>search-adapter - 搜索引擎适配器层</li>
 *   <li>search-infrastructure - 基础设施层</li>
 *   <li>search-monitoring - 监控和追踪层</li>
 *   <li>search-domain - 领域模型层</li>
 *   <li>search-common - 公共工具层</li>
 * </ul>
 * 
 * <p>组件扫描范围：
 * <ul>
 *   <li>com.zhixiaoyuan.search.api - REST 控制器</li>
 *   <li>com.zhixiaoyuan.search.application - 应用服务</li>
 *   <li>com.zhixiaoyuan.search.adapter - 搜索引擎适配器</li>
 *   <li>com.zhixiaoyuan.search.infrastructure - 基础设施实现</li>
 *   <li>com.zhixiaoyuan.search.monitoring - 监控组件</li>
 * </ul>
 * 
 * <p>启用的功能：
 * <ul>
 *   <li>@EnableAsync - 支持异步方法执行（用于并发搜索）</li>
 *   <li>@EnableScheduling - 支持定时任务（用于健康检查、僵尸进程清理）</li>
 *   <li>@ConfigurationPropertiesScan - 自动扫描配置属性类</li>
 * </ul>
 * 
 * @author zhixiaoyuan
 * @version 1.0
 * @since 2024-01-01
 */
@SpringBootApplication(
    scanBasePackages = {
        "com.zhixiaoyuan.search.api",           // REST API 层
        "com.zhixiaoyuan.search.application",   // 应用服务层
        "com.zhixiaoyuan.search.adapter",       // 适配器层
        "com.zhixiaoyuan.search.infrastructure",// 基础设施层
        "com.zhixiaoyuan.search.monitoring",    // 监控层
        "com.zhixiaoyuan.search.config"         // 配置层（BeanConfiguration）
    }
)
@ConfigurationPropertiesScan("com.zhixiaoyuan.search")
@EnableAsync
@EnableScheduling
public class SearchAutomationApplication {

    /**
     * 应用启动入口
     * 
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(SearchAutomationApplication.class, args);
    }
}
