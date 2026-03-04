# 搜索引擎健康状态 REST API

## 概述

本 API 提供搜索引擎健康状态的查询和手动触发健康检查功能，支持金丝雀监测（设计特性 4）。

## API 端点

### 1. 获取所有引擎健康状态

**端点**: `GET /api/health/engines`

**描述**: 获取所有注册搜索引擎的健康状态列表

**响应示例**:
```json
{
  "engines": [
    {
      "engine_name": "google",
      "healthy": true,
      "consecutive_failures": 0,
      "alert_count": 0,
      "last_check_time": "2024-01-15T10:30:00Z",
      "last_success_time": "2024-01-15T10:30:00Z",
      "last_failure_time": null
    },
    {
      "engine_name": "bing",
      "healthy": false,
      "consecutive_failures": 3,
      "alert_count": 1,
      "last_check_time": "2024-01-15T10:30:00Z",
      "last_success_time": "2024-01-15T09:00:00Z",
      "last_failure_time": "2024-01-15T10:30:00Z"
    }
  ],
  "total": 2,
  "healthy_count": 1,
  "unhealthy_count": 1
}
```

**状态码**:
- `200 OK`: 成功获取健康状态
- `500 Internal Server Error`: 服务器内部错误

---

### 2. 获取单个引擎健康状态

**端点**: `GET /api/health/engines/{name}`

**描述**: 获取指定搜索引擎的健康状态

**路径参数**:
- `name` (string, required): 搜索引擎名称（如 `google`, `bing`, `baidu`, `duckduckgo`）

**响应示例（成功）**:
```json
{
  "engine_name": "google",
  "healthy": true,
  "consecutive_failures": 0,
  "alert_count": 0,
  "last_check_time": "2024-01-15T10:30:00Z",
  "last_success_time": "2024-01-15T10:30:00Z",
  "last_failure_time": null
}
```

**响应示例（引擎不存在）**:
```json
{
  "error": "引擎不存在",
  "engine_name": "unknown"
}
```

**状态码**:
- `200 OK`: 成功获取健康状态
- `404 Not Found`: 引擎不存在
- `500 Internal Server Error`: 服务器内部错误

---

### 3. 手动触发健康检查

**端点**: `POST /api/health/check`

**描述**: 手动触发健康检查（可选择检查所有引擎或单个引擎）

**请求体（可选）**:
```json
{
  "engine_name": "google"
}
```

**说明**:
- 如果不提供请求体或 `engine_name` 为空，则检查所有引擎
- 如果提供 `engine_name`，则只检查指定引擎

**响应示例（检查所有引擎）**:
```json
{
  "message": "健康检查已触发",
  "triggered_at": "2024-01-15T10:30:00Z",
  "scope": "all"
}
```

**响应示例（检查单个引擎）**:
```json
{
  "message": "健康检查已触发",
  "triggered_at": "2024-01-15T10:30:00Z",
  "scope": "single",
  "engine_name": "google"
}
```

**响应示例（引擎不存在）**:
```json
{
  "error": "引擎不存在",
  "engine_name": "unknown"
}
```

**状态码**:
- `200 OK`: 成功触发健康检查
- `404 Not Found`: 指定的引擎不存在
- `500 Internal Server Error`: 服务器内部错误

---

## 字段说明

### EngineHealthStatusDTO

| 字段 | 类型 | 说明 |
|------|------|------|
| `engine_name` | string | 搜索引擎名称 |
| `healthy` | boolean | 当前健康状态（true=健康, false=失败） |
| `consecutive_failures` | integer | 连续失败次数 |
| `alert_count` | integer | 告警触发次数 |
| `last_check_time` | string (ISO 8601) | 最后检查时间 |
| `last_success_time` | string (ISO 8601) | 最后成功时间（可能为 null） |
| `last_failure_time` | string (ISO 8601) | 最后失败时间（可能为 null） |

---

## 使用示例

### cURL 示例

#### 获取所有引擎健康状态
```bash
curl -X GET http://localhost:8080/api/health/engines
```

#### 获取单个引擎健康状态
```bash
curl -X GET http://localhost:8080/api/health/engines/google
```

#### 手动触发所有引擎健康检查
```bash
curl -X POST http://localhost:8080/api/health/check
```

#### 手动触发单个引擎健康检查
```bash
curl -X POST http://localhost:8080/api/health/check \
  -H "Content-Type: application/json" \
  -d '{"engine_name": "google"}'
```

---

## 监控集成

健康状态 API 与 Prometheus 监控指标集成，提供以下指标：

- `engine.health.status{engine="xxx"}`: 引擎健康状态（1=健康, 0=失败）
- `engine.health.consecutive_failures{engine="xxx"}`: 连续失败次数
- `engine.health.alert{engine="xxx"}`: 告警触发次数

可通过 Grafana 等工具可视化这些指标。

---

## 告警策略

- **连续失败 3 次**: 触发告警（记录 ERROR 日志，发送告警事件）
- **连续失败 5 次**: 触发断路器熔断（强制打开断路器，快速失败）

---

## 相关文档

- [设计文档](../../.kiro/specs/selenium-search-automation/design.md) - 设计特性 4：金丝雀监测
- [需求文档](../../.kiro/specs/selenium-search-automation/requirements.md) - 需求 8.4：可观测性
- [任务列表](../../.kiro/specs/selenium-search-automation/tasks.md) - 任务 7.8：实现健康状态 REST API
