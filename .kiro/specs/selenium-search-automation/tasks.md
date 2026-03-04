# 实现计划：Selenium 搜索自动化系统

## 概述

本实现计划基于多模块 Maven 架构和 Clean Architecture 原则，将系统分为 8 个独立模块。实现顺序遵循依赖关系：从底层的 common 和 domain 层开始，逐步向上构建到 application 和 api 层，最后完成启动模块和部署配置。

### 四大核心设计特性

本实现计划包含四个核心设计特性，将显著提升系统性能、成功率、安全性和稳定性：

1. **设计特性 1：资源复用（软重置机制）** - 降低 90% 的 WebDriver 启动开销
2. **设计特性 2：混合解析（启发式兜底）** - 提升 70% 的 Locator 失效场景成功率
3. **设计特性 3：反爬对抗（CDP + Stealth）** - 降低 75% 的反爬检测率
4. **设计特性 4：金丝雀监测（主动健康检查）** - 实现 15 分钟内发现 Locator 失效

### 八大进阶设计特性

在核心特性基础上，系统进一步引入八个进阶设计方向：

5. **设计特性 5：简化架构复杂性** - 适配器版本管理、核心抽象独立、领域事件
6. **设计特性 6：性能优化** - 连接池预热、预测性缓存、启发式解析优化
7. **设计特性 7：可靠性增强** - 自适应超时、优雅降级、增强验证码处理
8. **设计特性 8：可观测性增强** - 业务指标、SLA 监控、用户行为追踪
9. **设计特性 9：安全增强** - 敏感词过滤、请求签名、数据脱敏
10. **设计特性 10：测试改进** - 混沌测试、性能基准、Mock 服务
11. **设计特性 11：运维优化** - 热配置重载、自动扩缩容、自愈能力
12. **设计特性 12：文档补充** - ADR、性能测试报告、灾难演练文档

## 任务列表

- [x] 1. 创建 Maven 多模块项目结构
  - 创建父 POM 和 8 个子模块目录
  - 配置模块间依赖关系
  - 配置 Java 17 和 Spring Boot 3.x
  - _需求: 需求 1-12（架构基础）_

- [x] 2. 实现 search-common 模块（公共工具层）
  - [x] 2.1 创建异常层次结构
    - 实现 SearchAutomationException 基类
    - 实现 CaptchaDetectedException（致命错误）
    - 实现 SearchTimeoutException（瞬态错误）
    - 实现 AdapterNotFoundException
    - 实现 WebDriverAcquisitionException
    - 实现 ValidationException
    - _需求: 4.1, 4.4, 4.6_
  
  - [x] 2.2 创建枚举类型
    - 实现 BrowserType 枚举（Chrome, Firefox, Edge）
    - 实现 DeviceType 枚举（Desktop, Mobile, Tablet）
    - 实现 TimeRange 枚举（Any, Past_Hour, Past_24H 等）
    - 实现 DriverType 枚举（Selenium, Playwright）
    - _需求: 1.2, 1.6, 6.1_
  
  - [x] 2.3 编写 search-common 模块单元测试
    - 测试异常类的构造和字段访问
    - 测试枚举类型的值和转换
    - _需求: 4.1, 4.4, 4.6_

- [x] 3. 实现 search-domain 模块（领域模型层）
  - [x] 3.1 创建核心值对象
    - 实现 SearchQuery Record（包含 JSR-303 校验注解）
    - 实现 SearchResult Record（包含 Jackson 序列化注解）
    - 实现 Locator 类（CSS/XPath 定位器抽象）
    - 实现 WaitCondition 接口
    - _需求: 1.1, 1.4, 2.1, 6.2_
  
  - [x] 3.2 定义核心接口
    - 定义 SearchEngineAdapter 接口（5 个核心方法）
    - 定义 BrowserDriver 接口（支持 Selenium/Playwright 抽象）
    - 定义 WebElement 接口（元素操作抽象）
    - 定义 CacheService 接口
    - 定义 ResultParser 接口
    - _需求: 1.1, 3.1, 5.1, 5.2_
  
  - [x] 3.3 编写属性测试：序列化往返一致性
    - **属性 33: 序列化往返一致性**
    - **验证需求: 9.1**
    - 使用 jqwik 生成随机 SearchResult 对象
    - 验证 JSON 序列化后反序列化结果一致
  
  - [x] 3.4 编写单元测试：SearchQuery 校验
    - 测试空关键词被拒绝
    - 测试超长关键词被拒绝
    - 测试包含非法字符的关键词被拒绝
    - _需求: 1.4_

- [ ] 4. 实现 search-infrastructure 模块（基础设施层）
  - [x] 4.1 实现 Selenium WebDriver 封装（增强版：CDP + Stealth）
    - [x] 4.1.1 实现 SeleniumBrowserDriver 基础类
      - 实现 BrowserDriver 接口
      - 实现基础导航、截图、元素查找功能
      - 实现 Locator 到 Selenium By 的转换
      - 实现 WaitCondition 到 ExpectedConditions 的转换
      - _需求: 3.1, 7.1, 7.2_
    
    - [x] 4.1.2 集成 CDP（Chrome DevTools Protocol）
      - 初始化 DevTools 会话
      - 实现 CDP 命令发送接口
      - 处理 CDP 连接异常和重连
      - _需求: 3.4, 设计特性 3_
    
    - [x] 4.1.3 实现 StealthScriptInjector 组件
      - 生成掩盖 navigator.webdriver 的脚本
      - 生成随机化 Canvas 指纹的脚本（添加微小噪声）
      - 生成随机化 WebGL 指纹的脚本（随机 vendor/renderer）
      - 生成伪造 Chrome 对象的脚本
      - 生成伪造 Permissions API 的脚本
      - 生成伪造 Plugins 的脚本（Chrome PDF Plugin/Viewer）
      - _需求: 3.4, 设计特性 3_
    
    - [x] 4.1.4 在 SeleniumBrowserDriver 中注入 Stealth 脚本
      - 使用 Page.addScriptToEvaluateOnNewDocument 注入
      - 确保脚本在每个新页面加载前自动执行
      - 添加注入成功/失败日志
      - _需求: 3.4, 设计特性 3_
    
    - [x] 4.1.5 实现 SeleniumWebElement 类
      - 实现 WebElement 接口
      - 封装 Selenium WebElement 操作
      - _需求: 3.1_
  
  - [x] 4.2 实现 WebDriver 工厂和配置
    - 实现 BrowserDriverFactory 类
    - 实现 Chrome 配置（无头模式、反检测、设备模拟）
    - 实现 Firefox 配置
    - 实现代理配置应用
    - 实现用户数据目录挂载
    - _需求: 3.3, 3.4, 3.5, 3.6, 1.6_
  
  - [x] 4.3 实现 WebDriver 对象池（增强版：软重置机制）
    - [x] 4.3.1 实现 DriverMetadata 类
      - 跟踪每个 Driver 的使用次数（AtomicInteger）
      - 记录创建时间（Instant）
      - 提供增加使用次数的方法
      - _需求: 3.7, 设计特性 1_
    
    - [x] 4.3.2 实现软重置逻辑（performSoftReset 方法）
      - 清除所有 Cookies（通过 JavaScript）
      - 清除 LocalStorage 和 SessionStorage
      - 导航到 about:blank 释放页面资源
      - 等待页面加载完成（ReadyState = complete）
      - 抛出 SoftResetException 如果失败
      - _需求: 3.7, 设计特性 1_
    
    - [x] 4.3.3 实现 WebDriverPool 类（基于 Apache Commons Pool2）
      - 使用 GenericKeyedObjectPool 管理不同配置的 Driver
      - 实现 borrowObject 方法（借用时增加使用计数）
      - 实现 returnObject 方法（归还时判断是否软重置或销毁）
      - 判断逻辑：usageCount >= maxUsageCount 则销毁，否则软重置
      - 实现对象池统计方法（getActiveCount, getIdleCount, getPoolStatistics）
      - _需求: 3.7, 设计特性 1_
    
    - [x] 4.3.4 实现 WebDriverFactory（KeyedPooledObjectFactory）
      - 实现 create 方法（创建新 Driver）
      - 实现 wrap 方法（包装为 PooledObject）
      - 实现 validateObject 方法（验证 Driver 是否可用）
      - 实现 destroyObject 方法（销毁 Driver）
      - _需求: 3.7, 设计特性 1_
    
    - [x] 4.3.5 实现对象池配置和预热
      - 配置最大/最小实例数、验证策略
      - 实现 warmUp 方法（预创建常用配置的实例）
      - 配置 testOnBorrow 和 testOnReturn
      - _需求: 3.7, 设计特性 1_
  
  - [x] 4.4 编写属性测试：WebDriver 对象池生命周期
    - **属性 11: WebDriver 对象池生命周期**
    - **验证需求: 3.1, 3.7**
    - 验证池中实例数不超过最大值
    - 验证借用和归还操作的正确性
    - 验证软重置机制正常工作
  
  - [x] 4.5 实现僵尸进程清理守护线程（增强版：反爬对抗）
    - [x] 4.5.1 实现 ZombieProcessCleaner 组件
      - 使用 @Scheduled 定时任务（每 5 分钟执行）
      - 实现 startCleaning 和 stopCleaning 生命周期方法
      - _需求: 3.2, 设计特性 3_
    
    - [x] 4.5.2 实现 Unix/Linux 系统进程清理
      - 使用 pgrep -f chromedriver 查找所有进程
      - 使用 ps -p <pid> -o etime= 获取运行时间
      - 解析运行时间格式（支持 "HH:MM:SS" 和 "DD-HH:MM:SS"）
      - 判断是否为僵尸进程（运行时间 > 1 小时）
      - 使用 kill -9 <pid> 强制杀死僵尸进程
      - _需求: 3.2, 设计特性 3_
    
    - [x] 4.5.3 实现 Windows 系统进程清理
      - 使用 tasklist /FI "IMAGENAME eq chromedriver.exe" 查找进程
      - 解析 CSV 输出获取 PID
      - 使用 taskkill /F /PID <pid> 强制杀死进程
      - _需求: 3.2, 设计特性 3_
    
    - [x] 4.5.4 配置进程清理策略
      - 配置清理间隔时间（默认 5 分钟）
      - 配置僵尸进程判定阈值（默认 1 小时）
      - 添加进程清理日志记录（INFO/WARN 级别）
      - _需求: 3.2, 设计特性 3_
  
  - [x] 4.6 实现 Redis 缓存服务
    - 实现 RedisCacheService 类（实现 CacheService 接口）
    - 配置 RedisTemplate 和序列化器
    - 实现缓存键生成策略
    - 实现 TTL 管理
    - _需求: 11.4_
  
  - [x] 4.7 编写属性测试：缓存命中和一致性
    - **属性 35: 缓存命中和一致性**
    - **验证需求: 11.4**
    - 验证相同查询在 TTL 内返回缓存结果
    - 验证缓存结果与首次执行结果一致
  
  - [x] 4.8 实现代理池管理器
    - 实现 ProxyPoolManager 类
    - 实现代理轮换策略
    - 实现代理失败计数和自动淘汰
    - _需求: 12.3_
  
  - [x] 4.9 编写属性测试：代理 IP 轮换
    - **属性 37: 代理 IP 轮换**
    - **验证需求: 12.3**
    - 验证连续请求使用不同代理 IP
  
  - [x] 4.10 实现 robots.txt 验证器
    - 实现 RobotsTxtValidator 类
    - 实现 robots.txt 解析逻辑
    - 实现 URL 访问权限检查
    - _需求: 12.4_

- [x] 5. 检查点 - 确保基础设施层测试通过
  - 确保所有测试通过，如有问题请询问用户

- [ ] 6. 实现 search-adapter 模块（搜索引擎适配器层）
  - [x] 6.1 创建 Locators 配置加载器
    - 实现 LocatorConfigLoader 类
    - 实现 YAML 配置文件解析
    - 实现配置热加载机制（定时检查）
    - 创建 EngineLocators Record
    - _需求: 5.3_
  
  - [x] 6.2 实现适配器注册中心
    - 实现 AdapterRegistry 类
    - 实现适配器注册和查找逻辑
    - 实现多版本适配器管理
    - 实现活跃版本切换（灰度发布）
    - _需求: 5.4, 5.5_
  
  - [x] 6.3 编写属性测试：适配器动态加载
    - **属性 21: 适配器动态加载**
    - **验证需求: 5.4**
    - 验证注册中心能正确加载已注册的适配器
  
  - [ ] 6.4 实现启发式解析器（HeuristicParser）
    - [x] 6.4.1 实现 DOM 树遍历算法
      - 递归遍历所有 DOM 节点
      - 限制遍历深度（最大 10 层，避免性能问题）
      - 跳过 script、style、noscript 等无关节点
      - _需求: 2.1, 2.7, 设计特性 2_
    
    - [x] 6.4.2 实现候选节点特征识别和评分
      - 检查是否包含 h1-h6 标签：+30 分
      - 检查是否包含 a[href] 链接：+30 分
      - 检查是否包含描述性文本（长度 > 50）：+20 分
      - 检查是否包含 cite/span.url 元素：+10 分
      - 检查节点深度是否适中（3-6 层）：+10 分
      - 检查是否包含广告标识（class/id 包含 "ad"/"sponsor"）：-20 分
      - 设置最低分数阈值：50 分
      - _需求: 2.1, 设计特性 2_
    
    - [x] 6.4.3 实现候选节点排序和筛选
      - 按分数降序排序候选节点
      - 过滤掉分数低于阈值的节点
      - 返回前 N 个高分节点（默认 10 个）
      - _需求: 2.1, 设计特性 2_
    
    - [x] 6.4.4 实现从启发式节点提取结构化数据
      - 提取标题（优先级：h3 > h2 > h1 > a）
      - 提取 URL（查找 a[href] 元素）
      - 提取描述（移除标题后的剩余文本）
      - 提取显示 URL（查找 cite 或 span.url 元素）
      - 生成 SearchResult 对象（标记 parsedBy="heuristic"）
      - _需求: 2.1, 设计特性 2_
  
  - [ ] 6.5 实现结果解析器（增强版：混合解析策略）
    - [x] 6.5.1 实现主策略：CSS 选择器解析
      - 使用配置的 CSS 选择器提取结果容器
      - 从每个容器中提取 title、url、description 等字段
      - 实现 HTML 清洗逻辑（去除标签、脚本、空白符）
      - 实现字段提取逻辑（支持可选字段返回 null）
      - _需求: 2.1, 2.2, 2.4, 2.5_
    
    - [x] 6.5.2 集成混合解析策略
      - 主策略：使用配置的 CSS 选择器提取结果
      - 兜底策略：CSS 选择器提取结果为空时触发启发式解析
      - 记录 WARN 日志提示 Locator 配置可能已过期
      - 返回启发式解析的结果
      - _需求: 2.1, 2.7, 设计特性 2_
    
    - [x] 6.5.3 实现广告识别逻辑
      - 检查元素 class/id 是否包含广告标识
      - 设置 isAd 字段
      - _需求: 2.5_
    
    - [x] 6.5.4 实现容错机制
      - 部分字段缺失返回 null 而不是抛出异常
      - 解析失败返回已成功解析的部分结果
      - _需求: 2.7, 4.2_
  
  - [x] 6.6 编写属性测试：结果解析和清洗
    - **属性 5: 结果解析和清洗**
    - **验证需求: 2.1**
    - 验证 HTML 标签和脚本被正确清除
  
  - [x] 6.7 编写属性测试：可选字段缺失时返回 null
    - **属性 6: 可选字段缺失时返回 null**
    - **验证需求: 2.4**
    - 验证缺少可选字段时不抛出异常
  
  - [x] 6.8 实现 Google 搜索适配器（V1 和 V2）
    - 实现 GoogleAdapterV1 类
    - 实现 GoogleAdapterV2 类
    - 实现 buildRequestUrl 方法（参数映射）
    - 实现 executeSearch 方法（导航、等待、解析）
    - 实现 detectCaptcha 方法
    - 实现 handlePopups 方法（Cookie 同意框）
    - 创建 google-v1.yaml 和 google-v2.yaml 配置文件
    - _需求: 1.1, 1.2, 4.4, 6.3, 7.3_
  
  - [x] 6.9 实现 Bing 搜索适配器
    - 实现 BingAdapter 类
    - 创建 bing.yaml 配置文件
    - _需求: 1.2_
  
  - [x] 6.10 实现百度搜索适配器
    - 实现 BaiduAdapter 类
    - 创建 baidu.yaml 配置文件
    - _需求: 1.2_
  
  - [x] 6.11 实现 DuckDuckGo 搜索适配器
    - 实现 DuckDuckGoAdapter 类
    - 创建 duckduckgo.yaml 配置文件
    - _需求: 1.2_
  
  - [x] 6.12 编写单元测试：适配器参数映射
    - 测试通用参数到引擎特定参数的映射
    - 测试 URL 构建的正确性
    - _需求: 6.3_

- [ ] 7. 实现 search-monitoring 模块（监控和追踪层）
  - [x] 7.1 实现追踪上下文管理
    - 实现 TraceContext 类（ThreadLocal 存储）
    - 实现 Trace ID 生成逻辑（UUID）
    - 实现 Trace ID 透传机制
    - _需求: 8.1_
  
  - [x] 7.2 编写属性测试：Trace ID 生成和透传
    - **属性 29: Trace ID 生成和透传**
    - **验证需求: 8.1**
    - 验证每个请求生成唯一 Trace ID
    - 验证 Trace ID 在所有日志中透传
  
  - [x] 7.3 实现结构化日志工具
    - 实现 StructuredLogger 类
    - 配置 Logback JSON 格式输出
    - 实现核心指标记录（引擎、关键词、耗时）
    - _需求: 8.2, 8.3_
  
  - [x] 7.4 实现 Prometheus 指标收集器
    - 实现 MetricsCollector 类
    - 注册搜索成功率/失败率指标
    - 注册响应时长指标（平均值、P95、P99）
    - 注册活跃 WebDriver 实例数指标
    - _需求: 8.4_
  
  - [x] 7.5 实现健康检查指标
    - 实现自定义 HealthIndicator
    - 检查 WebDriver 池状态
    - 检查 Redis 连接状态
    - _需求: 8.4_
  
  - [ ] 7.6 实现 Locator 健康检查器（增强版：金丝雀监测）
    - [x] 7.6.1 实现 EngineHealthStatus 模型
      - 跟踪引擎健康状态（健康/失败）
      - 跟踪连续失败次数（AtomicInteger）
      - 记录最后检查时间、最后成功时间、最后失败时间
      - 实现 recordSuccess 和 recordFailure 方法
      - _需求: 8.4, 设计特性 4_
    
    - [x] 7.6.2 实现 LocatorHealthChecker 组件
      - 使用 @Scheduled 定时任务（每 15 分钟执行）
      - 初始化所有注册引擎的健康状态
      - 注册 Micrometer Gauge 指标（engine.health.status, consecutive_failures）
      - _需求: 8.4, 设计特性 4_
    
    - [x] 7.6.3 实现健康检查逻辑（checkEngineHealth 方法）
      - 随机选择基准关键词（test, example, hello world）
      - 对每个引擎执行真实搜索
      - 验证返回结果非空且关键字段完整（title, url）
      - 验证结果数量合理（>= 3）
      - 返回健康状态（true/false）
      - _需求: 8.4, 设计特性 4_
    
    - [x] 7.6.4 实现健康状态更新逻辑
      - 健康时重置失败计数（recordSuccess）
      - 失败时增加失败计数（recordFailure）
      - 连续失败 3 次触发告警（triggerAlert）
      - 连续失败 5 次触发断路器熔断（triggerCircuitBreaker）
      - _需求: 8.4, 设计特性 4_
    
    - [x] 7.6.5 实现告警触发机制
      - 记录 ERROR 级别日志
      - 发送 Micrometer 事件（engine.health.alert 计数器）
      - 可选：集成外部告警系统（PagerDuty, Slack, 钉钉）
      - _需求: 8.4, 设计特性 4_
    
    - [x] 7.6.6 实现断路器熔断触发
      - 获取 CircuitBreaker 实例
      - 强制打开断路器（transitionToOpenState）
      - 记录 ERROR 日志和发送告警
      - _需求: 8.4, 设计特性 4_
  
  - [x] 7.7 集成健康检查指标到 Prometheus
    - [x] 7.7.1 注册 Micrometer Gauge 指标
      - engine.health.status{engine="google"} = 1/0
      - engine.health.consecutive_failures{engine="google"}
      - engine.health.alert{engine="google"}
      - _需求: 8.4, 设计特性 4_
  
  - [x] 7.8 实现健康状态 REST API
    - [x] 7.8.1 实现 EngineHealthController
      - GET /api/health/engines - 获取所有引擎健康状态
      - GET /api/health/engines/{name} - 获取单个引擎健康状态
      - POST /api/health/check - 手动触发健康检查
      - _需求: 8.4, 设计特性 4_
    - [x] 7.8.2 实现 EngineHealthStatusDTO
      - 包含引擎名称、健康状态、连续失败次数
      - 包含最后检查时间、最后成功时间、最后失败时间
      - 实现 from 静态方法转换 EngineHealthStatus
      - _需求: 8.4, 设计特性 4_

- [x] 8. 实现 search-application 模块（应用服务层）
  - [x] 8.1 实现重试管理器
    - 实现 RetryManager 类（基于 Resilience4j）
    - 配置指数退避策略（带抖动）
    - 实现瞬态错误判断逻辑
    - _需求: 4.3, 4.6_
  
  - [x] 8.2 编写属性测试：重试机制和指数退避
    - **属性 16: 重试机制和指数退避**
    - **验证需求: 4.3**
    - 验证瞬态错误触发重试
    - 验证重试次数不超过最大值
    - 验证重试间隔遵循指数退避
  
  - [x] 8.3 实现断路器管理器
    - 实现 CircuitBreakerManager 类（基于 Resilience4j）
    - 配置失败率阈值和滑动窗口
    - 实现断路器状态监听和日志记录
    - _需求: 4.5_
  
  - [x] 8.4 编写属性测试：断路器模式
    - **属性 18: 断路器模式**
    - **验证需求: 4.5**
    - 验证连续失败后断路器打开
    - 验证打开状态下请求快速失败
  
  - [x] 8.5 实现速率限制管理器
    - 实现 RateLimiterManager 类（基于 Resilience4j）
    - 配置每秒请求数限制
    - 实现按搜索引擎的独立速率限制
    - _需求: 12.1_
  
  - [x] 8.6 编写属性测试：速率限制遵守
    - **属性 36: 速率限制遵守**
    - **验证需求: 12.1**
    - 验证时间窗口内请求数不超过限制
  
  - [x] 8.7 实现并发管理器
    - 实现 ConcurrencyManager 类
    - 配置线程池（核心/最大线程数）
    - 实现并发限制（Semaphore）
    - 实现并发任务执行和超时控制
    - _需求: 10.1, 10.4_
  
  - [x] 8.8 编写属性测试：并发执行和隔离
    - **属性 34: 并发执行和隔离**
    - **验证需求: 10.1, 10.2, 10.4**
    - 验证并发任务相互隔离
    - 验证并发数不超过配置限制
  
  - [x] 8.9 实现搜索编排器
    - 实现 SearchOrchestrator 类（核心编排逻辑）
    - 实现缓存检查逻辑
    - 实现 WebDriver 获取和释放（try-finally）
    - 集成重试、断路器、速率限制
    - 实现结果去重逻辑
    - 实现错误上下文捕获（截图、DOM 快照）
    - _需求: 1.1, 2.6, 3.2, 4.1_
  
  - [x] 8.10 编写属性测试：WebDriver 资源释放
    - **属性 12: WebDriver 资源释放**
    - **验证需求: 3.2**
    - 验证无论成功或异常，WebDriver 都被释放
  
  - [x] 8.11 编写属性测试：URL 去重
    - **属性 9: URL 去重**
    - **验证需求: 2.6**
    - 验证重复 URL 被正确去重

- [x] 9. 检查点 - 确保应用层测试通过
  - 确保所有测试通过，如有问题请询问用户

- [ ] 10. 实现 search-api 模块（对外接口层）
  - [x] 10.1 创建 DTO 对象
    - 实现 SearchRequest Record（包含校验注解）
    - 实现 SearchResponse Record
    - 实现 BatchSearchRequest Record
    - 实现 BatchSearchResponse Record
    - _需求: 1.1, 6.2_
  
  - [x] 10.2 实现 REST API 控制器
    - 实现 SearchController 类
    - 实现 POST /api/v1/search 端点
    - 实现 POST /api/v1/search/batch 端点
    - 实现 GET /api/v1/search/engines 端点
    - 实现 POST /api/v1/search/engines/{engineName}/version 端点
    - _需求: 1.1, 5.5_
  
  - [x] 10.3 实现全局异常处理器
    - 实现 GlobalExceptionHandler 类
    - 处理 ValidationException（返回 400）
    - 处理 CaptchaDetectedException（返回 503）
    - 处理 SearchTimeoutException（返回 504）
    - 处理 AdapterNotFoundException（返回 404）
    - _需求: 1.4, 4.1, 4.4_
  
  - [x] 10.4 编写集成测试：API 端点
    - 测试搜索端点返回正确的结果结构
    - 测试无效请求返回 400 错误
    - 测试批量搜索端点
    - _需求: 1.1, 1.4_

- [ ] 11. 实现 search-boot 模块（启动和配置层）
  - [x] 11.1 创建 Spring Boot 主类
    - 实现 SearchAutomationApplication 类
    - 配置组件扫描
    - _需求: 所有需求（应用入口）_
  
  - [x] 11.2 创建配置类
    - 实现 SearchAutomationConfig 类（@ConfigurationProperties）
    - 定义 WebDriverConfig 内部类
    - 定义 CacheConfig 内部类
    - 定义 RetryConfig 内部类
    - 定义 CircuitBreakerConfig 内部类
    - 定义 RateLimitConfig 内部类
    - 定义 ConcurrencyConfig 内部类
    - _需求: 3.7, 4.3, 4.5, 10.4, 11.4, 12.1_
  
  - [x] 11.3 创建 Bean 配置类
    - 实现 BeanConfiguration 类
    - 配置 ObjectMapper Bean
    - 配置 RedisTemplate Bean
    - 配置 RestTemplate Bean（用于 robots.txt）
    - _需求: 9.1, 11.4, 12.4_
  
  - [x] 11.4 创建 application.yml 配置文件
    - 配置 Spring 应用基础信息
    - 配置 Redis 连接信息
    - 配置 Kafka 连接信息（可选）
    - 配置 search.automation 自定义配置
    - 配置 management 端点（Actuator）
    - 配置日志格式
    - _需求: 所有需求（配置管理）_
  
  - [x] 11.5 创建 application-production.yml 配置文件
    - 配置生产环境特定参数
    - 配置 Redis SSL 和认证
    - 配置 Kafka 安全配置
    - _需求: 所有需求（生产环境配置）_
  
  - [x] 11.6 配置 Logback JSON 日志
    - 创建 logback-spring.xml 配置文件
    - 配置 JSON 格式输出
    - 配置日志级别和 Appender
    - _需求: 8.3_

- [ ] 12. 创建部署配置
  - [x] 12.1 创建 Dockerfile
    - 基于 eclipse-temurin:17-jre-alpine
    - 安装 Chrome 和 ChromeDriver
    - 配置环境变量
    - 配置健康检查
    - _需求: 11.1, 11.2_
  
  - [ ] 12.2 创建 Kubernetes Deployment 配置
    - 创建 k8s/deployment.yaml
    - 配置 Deployment（3 副本）
    - 配置 Service（LoadBalancer）
    - 配置资源限制和健康检查
    - _需求: 11.2_
  
  - [ ] 12.3 创建 Kubernetes ConfigMap
    - 创建 k8s/configmap.yaml
    - 配置 Locators YAML 文件
    - _需求: 5.3_
  
  - [ ] 12.4 创建 Kubernetes HPA 配置
    - 创建 k8s/hpa.yaml
    - 配置基于 CPU/内存的自动扩缩容
    - 配置基于自定义指标的扩缩容
    - _需求: 11.2_
  
  - [x] 12.5 创建 docker-compose.yml（本地开发）
    - 配置应用服务
    - 配置 Redis 服务
    - 配置 Kafka 服务（可选）
    - 配置网络和卷
    - _需求: 11.4_

- [ ] 13. 编写集成测试和端到端测试
  - [ ]* 13.1 编写端到端测试：完整搜索流程
    - 测试从 API 请求到返回结果的完整流程
    - 使用 Testcontainers 启动 Redis
    - 使用 WireMock 模拟搜索引擎响应
    - _需求: 1.1, 1.3_
  
  - [ ]* 13.2 编写属性测试：搜索执行返回结构化结果
    - **属性 1: 搜索执行返回结构化结果**
    - **验证需求: 1.1, 1.3**
    - 验证返回结果符合 SearchResult 结构
    - 验证必需字段都存在
  
  - [ ]* 13.3 编写属性测试：无效查询被正确拒绝
    - **属性 2: 无效查询被正确拒绝**
    - **验证需求: 1.4**
    - 验证空字符串、超长字符串、非法字符被拒绝
  
  - [ ]* 13.4 编写属性测试：搜索超时机制
    - **属性 3: 搜索超时机制**
    - **验证需求: 1.5, 4.1**
    - 验证超时后抛出异常并包含截图

- [ ] 14. 创建项目文档
  - [x] 14.1 创建 README.md
    - 项目简介和特性
    - 快速开始指南
    - 架构说明
    - API 文档链接
    - _需求: 所有需求（项目文档）_
  
  - [x] 14.2 创建 DEPLOYMENT.md
    - 本地开发环境搭建
    - Docker 部署指南
    - Kubernetes 部署指南
    - 配置说明
    - _需求: 11.1, 11.2_
  
  - [ ] 14.3 创建 API.md
    - REST API 端点文档
    - 请求/响应示例
    - 错误码说明
    - _需求: 1.1_

- [ ] 15. 最终检查点 - 完整系统测试
  - 运行所有单元测试和属性测试
  - 运行集成测试
  - 验证 Docker 镜像构建成功
  - 验证本地 docker-compose 启动成功
  - 确保所有测试通过，如有问题请询问用户

## 进阶设计特性（可选增强）

以下任务实现八大进阶设计特性，可根据项目需求和时间安排选择性实现：

- [ ] 16. 设计特性 5：简化架构复杂性（可选）
  - [ ] 16.1 简化适配器版本管理
    - 采用语义化版本号（SemVer）
    - 引入适配器兼容性矩阵
    - 支持自动版本选择和回退机制
    - _设计特性 5_
  
  - [ ] 16.2 提取核心抽象为独立 JAR
    - 将 search-domain 模块打包为独立的 search-core.jar
    - 提供稳定的 API 契约，供第三方扩展使用
    - 版本独立演进，避免破坏性变更
    - _设计特性 5_
  
  - [ ] 16.3 引入领域事件（Domain Events）
    - 定义核心事件：SearchStartedEvent, SearchCompletedEvent, SearchFailedEvent, CaptchaDetectedEvent
    - 使用 Spring ApplicationEventPublisher 发布事件
    - 支持异步事件处理和事件溯源
    - _设计特性 5_

- [ ] 17. 设计特性 6：性能优化（可选）
  - [x] 17.1 连接池预热（Connection Pool Warm-up）
    - 应用启动时预创建 WebDriver 实例
    - 支持按使用频率预热不同配置的实例
    - 定期健康检查并替换失效实例
    - _设计特性 6_
  
  - [x] 17.2 预测性缓存（Predictive Caching）
    - 基于历史查询模式预加载热门关键词结果
    - 使用 LRU 策略管理缓存容量
    - 支持缓存预热任务调度
    - _设计特性 6_
  
  - [x] 17.3 优化启发式解析性能
    - 限制 DOM 遍历深度（最大 10 层）
    - 使用并行流处理候选节点
    - 引入早停机制（找到足够结果即停止）
    - 缓存已评分的节点模式
    - _设计特性 6_

- [ ] 18. 设计特性 7：可靠性增强（可选）
  - [x] 18.1 自适应超时（Adaptive Timeout）
    - 根据历史响应时间动态调整超时阈值
    - 按搜索引擎和时段分别统计
    - 使用移动平均算法平滑波动
    - _设计特性 7_
  
  - [x] 18.2 优雅降级与备用引擎（Graceful Degradation）
    - 主引擎失败时自动切换到备用引擎
    - 支持配置引擎优先级列表
    - 记录降级事件并触发告警
    - _设计特性 7_
  
  - [x] 18.3 增强验证码处理
    - 集成多种验证码识别服务（2Captcha, Anti-Captcha）
    - 支持人工介入队列
    - 验证码检测后自动切换代理和 User-Agent
    - _设计特性 7_

- [ ] 19. 设计特性 8：可观测性增强（可选）
  - [x] 19.1 业务指标监控
    - 搜索结果质量评分（基于结果数量、完整性）
    - 广告结果占比统计
    - 搜索意图分类统计
    - _设计特性 8_
  
  - [ ] 19.2 SLA 监控
    - 定义 SLA 目标（如 99.9% 可用性，P95 < 3s）
    - 实时计算 SLA 达成率
    - SLA 违约自动告警
    - _设计特性 8_
  
  - [x] 19.3 用户行为追踪
    - 记录搜索关键词分布
    - 统计热门搜索引擎
    - 分析搜索时段分布
    - 追踪重试和失败模式
    - _设计特性 8_

- [ ] 20. 设计特性 9：安全增强（可选）
  - [ ] 20.1 敏感关键词过滤
    - 维护敏感词库（政治、色情、暴力等）
    - 搜索前进行关键词审查
    - 支持自定义敏感词规则
    - _设计特性 9_
  
  - [ ] 20.2 请求签名验证
    - 使用 HMAC-SHA256 对请求进行签名
    - 防止请求篡改和重放攻击
    - 支持 API Key 和签名双重验证
    - _设计特性 9_
  
  - [ ] 20.3 数据脱敏（Data Masking）
    - 日志中自动脱敏敏感信息（IP、用户标识）
    - 支持配置脱敏规则
    - 导出数据时自动应用脱敏策略
    - _设计特性 9_

- [ ] 21. 设计特性 10：测试改进（可选）
  - [ ] 21.1 混沌工程测试（Chaos Testing）
    - 随机注入网络延迟和丢包
    - 模拟 WebDriver 崩溃
    - 模拟搜索引擎返回异常响应
    - 验证系统的容错和恢复能力
    - _设计特性 10_
  
  - [ ] 21.2 性能基准测试（Performance Benchmarking）
    - 建立性能基准套件
    - 定期运行并对比历史数据
    - 检测性能退化
    - 生成性能报告
    - _设计特性 10_
  
  - [ ] 21.3 Mock 服务器（WireMock）
    - 使用 WireMock 模拟搜索引擎响应
    - 支持录制和回放真实请求
    - 提供稳定的测试环境
    - 加速测试执行
    - _设计特性 10_

- [ ] 22. 设计特性 11：运维优化（可选）
  - [ ] 22.1 热配置重载（Hot Configuration Reload）
    - 使用 Spring Cloud Config 或 Nacos
    - 支持配置变更实时生效
    - 无需重启应用
    - 配置变更审计日志
    - _设计特性 11_
  
  - [ ] 22.2 自动扩缩容脚本
    - 基于 CPU/内存使用率自动扩缩容
    - 基于请求队列长度动态调整实例数
    - 集成 Kubernetes HPA（Horizontal Pod Autoscaler）
    - 提供扩缩容决策日志
    - _设计特性 11_
  
  - [ ] 22.3 自愈脚本（Self-Healing）
    - 自动检测并重启失败的 WebDriver 实例
    - 自动清理僵尸进程
    - 自动恢复断路器状态
    - 自动切换故障代理 IP
    - _设计特性 11_

- [ ] 23. 设计特性 12：文档补充（可选）
  - [ ] 23.1 架构决策记录（ADR - Architecture Decision Records）
    - 记录重要的架构决策及其背景
    - 使用 Markdown 格式，版本控制
    - 包含决策上下文、备选方案、后果分析
    - 定期回顾和更新
    - _设计特性 12_
  
  - [ ] 23.2 性能测试报告模板
    - 标准化性能测试报告格式
    - 包含测试场景、数据、结果、分析
    - 自动生成图表和趋势分析
    - 与 CI/CD 集成
    - _设计特性 12_
  
  - [ ] 23.3 灾难演练报告模板
    - 记录灾难演练计划和执行过程
    - 包含故障注入、影响范围、恢复步骤
    - 总结经验教训和改进措施
    - 定期演练并更新文档
    - _设计特性 12_

## 注意事项

- 标记 `*` 的任务为可选测试任务，可根据时间和需求跳过
- 任务 16-23 为进阶设计特性，属于可选增强功能，可根据项目需求选择性实现
- 每个任务都应该是可独立执行的，包含明确的输入和输出
- 实现过程中遵循 Clean Architecture 原则，确保依赖方向正确
- 所有代码应包含必要的注释和 Javadoc
- 属性测试使用 jqwik 框架，每个测试至少运行 100 次迭代
- 单元测试使用 JUnit 5 框架，使用 Mockito 进行 Mock
- 集成测试使用 Testcontainers 启动依赖服务
- **所有注释/日志都需要使用中文**

## 四大核心设计特性实现位置

### 设计特性 1：资源复用（软重置机制）
- **实现位置**：任务 4.3（search-infrastructure/WebDriverPool）
- **核心逻辑**：任务 4.3.2（performSoftReset 方法）
- **配置项**：`search.automation.webDriver.maxUsageCount: 100`
- **预期效果**：降低 90% 的 WebDriver 启动开销

### 设计特性 2：混合解析（启发式兜底）
- **实现位置**：任务 6.4（search-adapter/HeuristicParser）和任务 6.5（search-adapter/ResultParser）
- **核心逻辑**：任务 6.4.2（候选节点评分）和任务 6.5.2（混合解析策略）
- **评分规则**：h1-h6 (+30), a[href] (+30), 描述文本 (+20), cite/span.url (+10), 广告标识 (-20)
- **预期效果**：提升 70% 的 Locator 失效场景成功率

### 设计特性 3：反爬对抗（CDP + Stealth + 僵尸进程清理）
- **实现位置**：任务 4.1（SeleniumBrowserDriver + StealthScriptInjector）和任务 4.5（ZombieProcessCleaner）
- **核心逻辑**：任务 4.1.3（Stealth 脚本生成）、任务 4.1.4（CDP 注入）、任务 4.5.2（进程清理）
- **配置项**：`search.automation.webDriver.enableStealth: true`, `enableZombieProcessCleaner: true`
- **预期效果**：降低 75% 的反爬检测率，防止进程泄漏

### 设计特性 4：金丝雀监测（主动健康检查）
- **实现位置**：任务 7.6（search-monitoring/LocatorHealthChecker）和任务 7.8（EngineHealthController）
- **核心逻辑**：任务 7.6.3（健康检查逻辑）和任务 7.6.4（健康状态更新）
- **告警策略**：连续失败 3 次触发告警，5 次触发熔断
- **监控指标**：`engine.health.status`, `engine.health.consecutive_failures`, `engine.health.alert`
- **预期效果**：实现 15 分钟内发现 Locator 失效，从被动发现到主动监测

## 实现优先级建议

### 第一阶段（核心功能）：任务 1-15
- 完成基础架构和四大核心设计特性
- 实现所有必需的模块和组件
- 完成基础测试和部署配置

### 第二阶段（可选增强）：任务 16-23
- 根据项目需求选择性实现进阶设计特性
- 优先级建议：
  1. 设计特性 6（性能优化）- 如果性能是关键需求
  2. 设计特性 7（可靠性增强）- 如果稳定性是关键需求
  3. 设计特性 8（可观测性增强）- 如果运维监控是关键需求
  4. 其他特性根据具体业务需求选择

## 配置参考

### 核心设计特性配置示例

```yaml
search:
  automation:
    # 设计特性 1：资源复用
    webDriver:
      maxUsageCount: 100              # 软重置阈值
      poolSize: 10                    # 对象池大小
    
    # 设计特性 3：反爬对抗
    webDriver:
      enableStealth: true             # 启用 Stealth 脚本
      enableZombieProcessCleaner: true # 启用僵尸进程清理
    
    # 设计特性 4：金丝雀监测
    healthCheck:
      enabled: true
      intervalMinutes: 15             # 健康检查间隔
      alertThreshold: 3               # 触发告警的连续失败次数
      circuitBreakerThreshold: 5      # 触发熔断的连续失败次数
      benchmarkKeywords:              # 基准关键词列表
        - test
        - example
        - hello world
```

## 测试覆盖率目标

- 单元测试代码覆盖率：≥ 80%
- 属性测试覆盖所有核心正确性属性（38 个）
- 集成测试覆盖主要用户场景
- 每个搜索引擎适配器都有独立的测试套件
- 四大核心设计特性都有对应的属性测试或单元测试验证