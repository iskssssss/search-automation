# Locators 配置文件说明

## 概述

本目录存放搜索引擎定位器（Locators）配置文件，用于定义各搜索引擎的 CSS/XPath 选择器。

## 配置文件格式

每个配置文件使用 YAML 格式，命名规则为：`{engine}-{version}.yaml`

### 示例配置

```yaml
version: "1.0"
engine: "google"
selectors:
  # 搜索结果容器
  result_container: "div.g"
  
  # 标题选择器
  title: "h3"
  
  # URL 选择器
  url: "a[href]"
  
  # 描述选择器
  description: "div.VwiC3b"
  
  # 显示 URL 选择器
  display_url: "cite"
  
  # 广告标识选择器
  ad_indicator: "span:contains('广告')"
  
  # 位置属性
  position_attribute: "data-position"
  
  # 富文本片段选择器（可选）
  rich_snippet_rating: "span.z3HNkc"
  rich_snippet_price: "span.a8Pemb"
```

## 必需字段

- `version`: 配置版本号（字符串）
- `engine`: 搜索引擎名称（字符串）
- `selectors`: 选择器映射表（Map<String, String>）

## 标准选择器字段

| 字段名 | 说明 | 是否必需 |
|--------|------|----------|
| `result_container` | 搜索结果容器选择器 | 是 |
| `title` | 标题选择器 | 是 |
| `url` | URL 选择器 | 是 |
| `description` | 描述选择器 | 是 |
| `display_url` | 显示 URL 选择器 | 否 |
| `ad_indicator` | 广告标识选择器 | 否 |
| `position_attribute` | 位置属性名 | 否 |
| `rich_snippet_*` | 富文本片段选择器 | 否 |

## 版本管理

### 多版本共存

系统支持同一搜索引擎的多个版本配置共存，例如：

- `google-1.0.yaml` - Google 搜索引擎 V1 配置
- `google-2.0.yaml` - Google 搜索引擎 V2 配置（更新的选择器）

### 版本切换

可以通过配置或灰度策略动态切换不同版本的适配器。

## 热加载机制

配置文件支持热加载，系统会定期检查文件变更（默认每 60 秒）：

1. 检测文件最后修改时间
2. 如果文件被修改，重新加载配置
3. 更新内存缓存
4. 记录日志

## 配置路径

默认配置路径：`classpath:locators`

可通过以下配置项修改：

```yaml
search:
  automation:
    locators:
      config:
        path: classpath:locators  # 或绝对路径 /path/to/locators
      reload:
        enabled: true  # 是否启用热加载
```

## 使用示例

### Java 代码中使用

```java
@Autowired
private LocatorConfigLoader locatorConfigLoader;

// 获取 Google V1 配置
EngineLocators locators = locatorConfigLoader.getLocators("google", "1.0");

// 获取选择器
String titleSelector = locators.getSelector("title");
String urlSelector = locators.getSelector("url");

// 检查选择器是否存在
if (locators.hasSelector("rich_snippet_rating")) {
    String ratingSelector = locators.getSelector("rich_snippet_rating");
}
```

## 最佳实践

1. **版本号使用语义化版本**：如 1.0, 1.1, 2.0
2. **添加注释**：在 YAML 中添加注释说明每个选择器的用途
3. **测试验证**：修改配置后在测试环境验证选择器有效性
4. **备份旧版本**：创建新版本前备份旧配置
5. **渐进式更新**：使用灰度策略逐步切换到新版本

## 故障排查

### 配置未加载

1. 检查文件名格式是否正确：`{engine}-{version}.yaml`
2. 检查 YAML 格式是否正确（缩进、语法）
3. 检查必需字段是否完整（version, engine, selectors）
4. 查看日志中的错误信息

### 选择器失效

1. 使用浏览器开发者工具检查 DOM 结构变化
2. 更新选择器并创建新版本配置
3. 测试新配置的有效性
4. 通过灰度策略切换到新版本

## 支持的搜索引擎

当前已配置的搜索引擎：

- Google (google-1.0.yaml, google-2.0.yaml)
- Bing (bing-1.0.yaml)
- 百度 (baidu-1.0.yaml)
- DuckDuckGo (duckduckgo-1.0.yaml)

## 扩展新搜索引擎

1. 创建新的 YAML 配置文件：`{engine}-1.0.yaml`
2. 定义必需的选择器字段
3. 实现对应的适配器类
4. 在适配器注册中心注册
5. 编写单元测试验证
