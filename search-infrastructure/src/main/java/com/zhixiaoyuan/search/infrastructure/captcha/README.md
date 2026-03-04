# 验证码处理模块

## 概述

本模块实现了增强的验证码处理功能，支持多种验证码识别服务和人工介入队列。

**设计特性 7：可靠性增强 - 增强验证码处理**

## 核心功能

### 1. 多种验证码解决策略

- **人工介入（Manual）**：将验证码任务加入队列，等待人工处理
- **2Captcha 服务**：使用 2Captcha API 自动解决验证码
- **Anti-Captcha 服务**：使用 Anti-Captcha API 自动解决验证码
- **自动切换（Auto-Switch）**：检测到验证码后自动切换代理和 User-Agent

### 2. 支持的验证码类型

- **reCAPTCHA v2**：Google 的图片选择验证码
- **reCAPTCHA v3**：Google 的无感验证码（基于行为分析）
- **hCaptcha**：Cloudflare 的验证码服务
- **图片验证码**：传统的字符识别验证码

### 3. 人工介入队列

- 支持将验证码任务加入队列
- 提供 REST API 管理人工介入任务
- 支持任务状态跟踪（待处理、处理中、已解决、失败、超时）
- 支持超时控制和任务取消

## 组件说明

### CaptchaResolver

验证码解析器，负责根据配置选择合适的解决策略。

```java
@Component
public class CaptchaResolver {
    public CaptchaResolutionResult resolve(
        BrowserDriver driver,
        String engineName,
        CaptchaType captchaType
    ) throws CaptchaDetectedException;
}
```

### CaptchaSolverService

验证码解决服务，集成第三方验证码识别服务（2Captcha, Anti-Captcha）。

```java
@Service
public class CaptchaSolverService {
    public String solve(String solverName, CaptchaParameters params) throws Exception;
}
```

### ManualInterventionQueue

人工介入队列，管理需要人工处理的验证码任务。

```java
@Component
public class ManualInterventionQueue {
    public void enqueue(ManualInterventionTask task);
    public ManualInterventionTask dequeue() throws InterruptedException;
    public boolean waitForResolution(String taskId, int timeoutSeconds);
}
```

### CaptchaManagementController

验证码管理控制器，提供 REST API 管理人工介入任务。

```java
@RestController
@RequestMapping("/api/v1/captcha")
public class CaptchaManagementController {
    // GET /api/v1/captcha/pending - 获取待处理任务
    // GET /api/v1/captcha/{taskId} - 获取任务详情
    // POST /api/v1/captcha/{taskId}/resolve - 提交解决方案
    // POST /api/v1/captcha/{taskId}/fail - 标记任务为失败
    // GET /api/v1/captcha/stats - 获取队列统计
}
```

## 配置说明

在 `application.yml` 中配置验证码处理：

```yaml
search:
  automation:
    captcha:
      resolver: manual                      # 验证码解决策略
      manualInterventionTimeoutSeconds: 300 # 人工介入超时时间（秒）
      twoCaptchaApiKey: ""                  # 2Captcha API Key
      antiCaptchaApiKey: ""                 # Anti-Captcha API Key
      solvingTimeoutSeconds: 120            # 验证码解决超时时间（秒）
      autoSwitchProxy: true                 # 是否自动切换代理
      autoSwitchUserAgent: true             # 是否自动切换 User-Agent
      cooldownSeconds: 60                   # 冷却时间（秒）
```

### 配置项说明

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| resolver | String | manual | 验证码解决策略：manual, 2captcha, anti-captcha, auto-switch |
| manualInterventionTimeoutSeconds | int | 300 | 人工介入超时时间（秒） |
| twoCaptchaApiKey | String | - | 2Captcha API Key（可选） |
| antiCaptchaApiKey | String | - | Anti-Captcha API Key（可选） |
| solvingTimeoutSeconds | int | 120 | 验证码解决超时时间（秒） |
| autoSwitchProxy | boolean | true | 是否在验证码检测后自动切换代理 |
| autoSwitchUserAgent | boolean | true | 是否在验证码检测后自动切换 User-Agent |
| cooldownSeconds | int | 60 | 验证码检测后的冷却时间（秒） |

## 使用示例

### 1. 使用人工介入策略

```yaml
search:
  automation:
    captcha:
      resolver: manual
      manualInterventionTimeoutSeconds: 300
```

当检测到验证码时，任务会被加入人工介入队列。可以通过 REST API 查看和处理：

```bash
# 获取待处理任务
curl http://localhost:8080/api/v1/captcha/pending

# 提交解决方案
curl -X POST http://localhost:8080/api/v1/captcha/{taskId}/resolve \
  -H "Content-Type: application/json" \
  -d '{"solution": "03AGdBq24PBCbwiDRaS_MJ7owfaF..."}'
```

### 2. 使用 2Captcha 服务

```yaml
search:
  automation:
    captcha:
      resolver: 2captcha
      twoCaptchaApiKey: "your-api-key-here"
      solvingTimeoutSeconds: 120
```

### 3. 使用 Anti-Captcha 服务

```yaml
search:
  automation:
    captcha:
      resolver: anti-captcha
      antiCaptchaApiKey: "your-api-key-here"
      solvingTimeoutSeconds: 120
```

### 4. 使用自动切换策略

```yaml
search:
  automation:
    captcha:
      resolver: auto-switch
      autoSwitchProxy: true
      autoSwitchUserAgent: true
      cooldownSeconds: 60
```

## REST API 文档

### 获取待处理任务

```
GET /api/v1/captcha/pending
```

**响应示例**：
```json
[
  {
    "taskId": "550e8400-e29b-41d4-a716-446655440000",
    "engineName": "google",
    "captchaType": "recaptcha_v2",
    "currentUrl": "https://www.google.com/search?q=test",
    "timestamp": "2024-01-15T10:30:00Z",
    "status": "PENDING",
    "screenshot": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAA..."
  }
]
```

### 获取任务详情

```
GET /api/v1/captcha/{taskId}
```

**响应示例**：
```json
{
  "taskId": "550e8400-e29b-41d4-a716-446655440000",
  "engineName": "google",
  "captchaType": "recaptcha_v2",
  "currentUrl": "https://www.google.com/search?q=test",
  "timestamp": "2024-01-15T10:30:00Z",
  "status": "PENDING",
  "screenshot": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAA..."
}
```

### 提交解决方案

```
POST /api/v1/captcha/{taskId}/resolve
Content-Type: application/json

{
  "solution": "03AGdBq24PBCbwiDRaS_MJ7owfaF..."
}
```

**响应示例**：
```json
{
  "taskId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "resolved",
  "message": "验证码已解决"
}
```

### 标记任务为失败

```
POST /api/v1/captcha/{taskId}/fail
```

**响应示例**：
```json
{
  "taskId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "failed",
  "message": "任务已标记为失败"
}
```

### 获取队列统计

```
GET /api/v1/captcha/stats
```

**响应示例**：
```json
{
  "queueSize": 5,
  "pendingTasks": 3
}
```

## 工作流程

### 人工介入流程

```
1. 检测到验证码
   ↓
2. 创建 ManualInterventionTask
   ↓
3. 加入 ManualInterventionQueue
   ↓
4. 等待人工处理（带超时）
   ↓
5. 人工通过 REST API 提交解决方案
   ↓
6. 标记任务为已解决
   ↓
7. 通知等待线程
   ↓
8. 继续搜索流程
```

### 自动化解决流程

```
1. 检测到验证码
   ↓
2. 提取验证码参数（siteKey, pageUrl 等）
   ↓
3. 调用第三方服务 API（2Captcha 或 Anti-Captcha）
   ↓
4. 轮询获取解决方案
   ↓
5. 提交解决方案到页面
   ↓
6. 验证是否成功
   ↓
7. 继续搜索流程
```

### 自动切换流程

```
1. 检测到验证码
   ↓
2. 记录当前代理和 User-Agent
   ↓
3. 标记当前代理为失败
   ↓
4. 抛出 CaptchaDetectedException
   ↓
5. 上层重试逻辑自动切换代理和 User-Agent
   ↓
6. 重新尝试搜索
```

## 注意事项

1. **API Key 安全**：不要将 API Key 硬编码在代码中，使用环境变量或配置文件
2. **成本控制**：第三方验证码识别服务按次数收费，注意控制成本
3. **超时设置**：合理设置超时时间，避免长时间等待
4. **错误处理**：验证码解决失败时应该有合适的降级策略
5. **合规性**：使用验证码识别服务应遵守目标网站的服务条款

## 测试

运行单元测试：

```bash
mvn test -Dtest=CaptchaResolverTest
mvn test -Dtest=ManualInterventionQueueTest
```

## 相关文档

- [需求文档](../../../../../.kiro/specs/selenium-search-automation/requirements.md) - 需求 4.4
- [设计文档](../../../../../.kiro/specs/selenium-search-automation/design.md) - 设计特性 7
- [任务列表](../../../../../.kiro/specs/selenium-search-automation/tasks.md) - 任务 18.3
