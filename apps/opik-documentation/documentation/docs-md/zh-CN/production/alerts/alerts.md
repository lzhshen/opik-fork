> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 告警

> 配置自动化 webhook 通知，及时了解 Opik 工作区中的各类事件，从 Trace 错误到反馈分数和提示词变更。

> **注意**
>
> 在 Opik 2.0 中，提示词、数据集和实验均以项目为范围。提示词变更和反馈分数等告警事件现在与特定项目关联。

当你希望在 Opik 工作区中发生重要的、可操作的事件时收到通知 —— 例如 Trace 错误激增、质量分数下降、生产环境中提示词在你不知情的情况下被修改 —— 就可以设置告警。

设置告警只需做两个决定：

1. **你希望在什么时候收到告警？** 选择一个或多个[事件类型](#支持的事件类型)，并设置其过滤条件 —— 阈值、比较方式、时间窗口以及要监控的项目。
2. **谁需要收到通知，以什么方式？** 将告警指向一个目标：
   * **Slack** —— 原生集成，消息按 Slack 格式排版
   * **PagerDuty** —— 原生集成，事件按 PagerDuty Events API v2 格式排版
   * **General** —— 任意 webhook 端点、无代码自动化平台或中间件服务

Opik 以 HTTP POST 的形式投递每条通知，事件数据放在请求体中。

![Opik 中某个项目的告警列表](../../../_assets/images/f6377c478979-d36e5b3400d06615f235de196346aff329d21bc9da64f842283c3bce9d5954c4.webp)

## 创建告警

### 前置条件

* 一个用于限定告警范围的项目
* 一个能够接收 HTTP POST 请求的 webhook 端点
* （可选）用于生产环境的、带有效 SSL 证书的 HTTPS 端点

### 分步指南

![创建告警表单](../../../_assets/images/61f6243c8a01-961548c25ec25f2e5657eab854a9a7ab931973d9be6f74a4a9b926b3dbff5725.webp)

1. **进入 Alerts**
   * 打开你的项目，在侧边栏 Production 下进入 **Alerts**
   * 点击 **Create alert**

2. **添加触发器**
   * 点击 "Add trigger"，勾选一个或多个事件类型
   * 为可观测性事件配置项目范围（可选）
   * 对于基于阈值的触发器（错误、成本、延迟、反馈分数）：
     * **Threshold**：设置触发告警的阈值
     * **Operator**：为反馈分数告警选择比较运算符（`>`、`<`）
     * **Window**：选择指标聚合所使用的时间窗口
     * **Feedback Score Name**：选择要监控的反馈分数（仅限反馈分数告警）。项目中记录过的任何分数都可选，包括你自定义的[自定义指标](../../evaluation/metrics/custom_metric.md)。
   * 在触发器上展开 **Example payload** 可查看它将发送的 JSON，点击 **Test trigger** 可将该载荷发送到你的端点

3. **配置 webhook 设置**
   * **Destination**：选择告警目标类型：
     * **General**：用于自定义 webhook、无代码自动化平台或中间件服务
     * **Slack**：用于原生 Slack webhook 集成（自动将消息格式化为 Slack 格式）
     * **PagerDuty**：用于原生 PagerDuty 集成（自动将事件格式化为 PagerDuty 格式）
   * **Endpoint URL**：输入你的 webhook URL（必须以 `http://` 或 `https://` 开头）
     * 对于 Slack：使用你的 Slack Incoming Webhook URL（例如 `https://hooks.slack.com/services/...`）
     * 对于 PagerDuty：使用你的 PagerDuty Events API v2 集成 URL（例如 `https://events.pagerduty.com/v2/enqueue`）
     * 对于 General：使用任何能够接收 POST 请求的 HTTP 端点
   * 点击 Endpoint URL 字段旁的 **Test connection**，发送一条示例 webhook 并检查响应状态

4. **高级 webhook 设置**（可选）
   * **Secret token**：添加密钥令牌以校验 webhook 的真实性（General 目标建议使用）
   * **Custom headers**：添加用于认证或路由的 HTTP 头
     * 示例：`X-Custom-Auth: Bearer your-token-here`
   * **Custom fields**：仅当你的部署会将告警发布到 AWS EventBridge 时显示。最多可添加 20 个键值对（键最长 64 个字符，值最长 255 个字符，均不可为空），以字符串值形式发送到告警 EventBridge 事件 `detail` 的顶层，例如事件处理流程中的 `impact: 1` 或 `level: Error`
     * 键不能复用事件自身的键，例如 `alertId`、`eventType`、`opik` 或 `payload`。API 会拒绝这些键并指出冲突的键名

5. **为告警命名**
   * **Name**：该字段位于表单顶部，但可以留到最后填写 —— 只要你添加了第一个触发器，Opik 就会据此建议一个名称，例如 `Trace errors > 5 in 5 mins` 或 `Trace feedback score: policy_compliance < 0.8`。更多触发器会汇总显示为 `+N more`。
   * 如果项目中已存在同名告警，建议名称会自动编号 —— `Trace errors > 5 in 5 mins (2)` —— 这样由同一触发器构建的两个告警仍可区分
   * 你可以随时输入自己的名称以覆盖建议名称；清空字段即可恢复建议名称

6. **创建告警**
   * 点击 "Create alert" 保存配置
   * 新告警默认启用，并立即开始监控事件
   * 若之后要暂停告警，打开该告警并在表单底部关闭 **Enable alert**

## 集成示例

Opik 支持三种将告警与外部系统集成的主要方式：

1. **原生集成**（Slack、PagerDuty）：使用面向主流服务的内置格式化 - 无需中间件
2. **通用 webhook**：将告警发送到自定义端点、无代码平台或中间件服务
3. **中间件服务**（可选）：在转发到目标前添加自定义逻辑、路由或转换

### Slack 集成（原生）

Opik 提供原生 Slack 集成，可自动将告警消息格式化为 Slack 的 Block Kit 格式。

#### 前置条件

* [创建 Slack 应用并启用 Incoming Webhooks](https://docs.slack.dev/messaging/sending-messages-using-incoming-webhooks/)
* 生成 webhook URL（例如 `https://hooks.slack.com/services/T00000000/B00000000/XXXX`）

#### 设置步骤

1. **在 Slack 中**：
   * 在你的工作区中创建一个 Slack 应用
   * 启用 Incoming Webhooks
   * 将 webhook 添加到目标频道
   * 复制 webhook URL

2. **在 Opik 中**：
   * 打开你的项目，在侧边栏 Production 下进入 **Alerts**
   * 点击 **Create alert**
   * 为要监控的事件添加触发器
   * 选择 **Slack** 作为目标类型
   * 在 Endpoint URL 字段中粘贴你的 Slack webhook URL
   * 点击 "Test connection" 进行验证
   * 如需不同名称，可调整建议的告警名称
   * 点击 "Create alert"

Opik 会自动将所有告警载荷格式化为 Slack 兼容的富文本消息，包括：

* 告警名称与事件类型
* 事件数量与详情
* 相关元数据
* 在 Opik 中查看完整详情的链接

### PagerDuty 集成（原生）

Opik 提供原生 PagerDuty 集成，可自动将告警事件格式化为 PagerDuty 的 Events API v2 格式。

#### 前置条件

* 一个具有创建集成权限的 PagerDuty 账户
* 对要接收告警的服务的访问权限

#### 设置步骤

1. **在 PagerDuty 中**：
   * 进入 Services → 选择你的服务 → Integrations 选项卡
   * 点击 "Add Integration"
   * 选择 "Events API V2"
   * 为集成命名（例如 "Opik Alerts"）
   * 保存集成并复制 Integration Key

2. **在 Opik 中**：
   * 打开你的项目，在侧边栏 Production 下进入 **Alerts**
   * 点击 **Create alert**
   * 为要监控的事件添加触发器
   * 选择 **PagerDuty** 作为目标类型
   * 输入 PagerDuty Events API v2 端点：`https://events.pagerduty.com/v2/enqueue`
   * 在 **Routing Key** 字段中输入你的 PagerDuty Integration Key（该字段在选择 PagerDuty 作为目标时出现）
   * 点击 "Test connection" 进行验证
   * 如需不同名称，可调整建议的告警名称
   * 点击 "Create alert"

Opik 会自动将所有告警载荷格式化为 PagerDuty 兼容的事件，包含：

* 基于事件类型的严重级别
* 详细的事件信息
* 用于过滤和路由的自定义字段
* 防止重复事件的去重键

### 使用中间件服务的自定义集成（可选）

对于更复杂的集成或自定义格式化需求，你可以使用中间件服务，在将 Opik 载荷发送到目标之前对其进行转换。这种方式适用于任何目标类型（General、Slack 或 PagerDuty）。

#### 何时使用中间件

* **自定义消息格式**：转换载荷结构或添加自定义字段
* **多目标路由**：根据事件类型将告警发送到不同端点
* **额外处理**：用其他系统的数据丰富告警内容
* **遗留系统**：将 Opik 告警适配为较旧的 webhook 格式

#### 用于 Slack 的自定义格式化中间件示例

```python wordWrap
import requests

def transform_to_slack(opik_payload):
    event_type = opik_payload.get('event_type')
    alert_name = opik_payload['payload']['alertName']
    event_count = opik_payload['payload']['eventCount']
    
    # Custom formatting logic
    return {
        "blocks": [
            {
                "type": "header",
                "text": {
                    "type": "plain_text",
                    "text": f"🚨 {alert_name}"
                }
            },
            {
                "type": "section",
                "text": {
                    "type": "mrkdwn",
                    "text": f"*{event_count}* new `{event_type}` events"
                }
            },
            {
                "type": "section",
                "text": {
                    "type": "mrkdwn",
                    "text": f"View in Opik: https://www.comet.com/opik"
                }
            },
            {
                "type": "section",
                "fields": [
                    {
                        "type": "mrkdwn",
                        "text": f"*Environment:*\nProduction"
                    },
                    {
                        "type": "mrkdwn",
                        "text": f"*Priority:*\nHigh"
                    }
                ]
            }
        ]
    }

@app.route('/opik-to-slack', methods=['POST'])
def opik_to_slack():
    opik_data = request.json
    slack_payload = transform_to_slack(opik_data)
    
    # Forward to Slack
    requests.post(
        SLACK_WEBHOOK_URL,
        json=slack_payload
    )
    
    return {'status': 'success'}, 200
```

#### 中间件方式的设置

1. 将你的中间件服务部署到可公开访问的端点
2. 在 Opik 中创建一个目标类型为 **General** 的告警
3. 使用你的中间件服务 URL 作为 Endpoint URL
4. 配置中间件转发到最终目标（Slack、PagerDuty 等）

### 使用无代码自动化平台

诸如 [n8n](https://n8n.io)、[Make.com](https://www.make.com) 和 [IFTTT](https://ifttt.com) 这类无代码自动化工具，可以将 Opik 告警与其他服务连接起来 —— 无需编写或部署代码。这些平台可以接收来自 Opik 的 webhook，应用过滤条件或判断，并触发诸如发送 Slack 消息、在 Google Sheets 中记录数据或在 PagerDuty 中创建事件等操作。

![无代码自动化流程示例](../../../_assets/images/33ea9ba8186b-6baae2765b9a91c3762b86b3a360a9676e34a3f8b58db2dc640cc46822cce6ab.webp)

**使用方法：**

1. **创建一个新的工作流或场景**，并添加 **Webhook trigger** 节点/模块
2. **复制平台生成的 webhook URL**
3. **在 Opik 中**创建一个目标类型为 **General** 的告警，并粘贴自动化平台提供的 webhook URL
4. **保护连接**：校验 Authorization 头，或包含一个 secret token 参数
5. **添加过滤或路由逻辑**，以处理来自 Opik 的不同 event_type 值（例如 trace:errors 或 trace:feedback_score）
6. **串联所需动作**，例如发送通知、更新数据库或进行统计分析

这些工具还提供内置的监控、重试和可视化流程编辑器，适合希望安全高效地自动化 Opik 告警处理的技术与非技术用户。当你需要将告警路由到多个目标或应用复杂业务逻辑时，这种方式效果很好。

### 自定义仪表盘集成

构建一个自定义监控仪表盘，使用 **General** 目标类型接收告警：

```python wordWrap
from fastapi import FastAPI, Request
from datetime import datetime

app = FastAPI()

# In-memory storage (use a database in production)
alert_history = []

@app.post("/webhook")
async def receive_webhook(request: Request):
    data = await request.json()
    
    # Store alert
    alert_history.append({
        'timestamp': datetime.utcnow(),
        'event_type': data.get('event_type'),
        'alert_name': data['payload']['alertName'],
        'event_count': data['payload']['eventCount'],
        'data': data
    })
    
    # Keep only last 1000 alerts
    if len(alert_history) > 1000:
        alert_history.pop(0)
    
    return {"status": "success"}

@app.get("/dashboard")
async def get_dashboard():
    # Return aggregated statistics
    return {
        'total_alerts': len(alert_history),
        'by_type': group_by_type(alert_history),
        'recent_alerts': alert_history[-10:]
    }
```

## 支持的事件类型

Opik 支持十种告警事件。选择一种可跳转到其完整说明。

| 事件 | 事件类型 | 触发条件 |
| --- | --- | --- |
| [Trace 错误阈值超出](#trace-错误阈值超出) | `trace:errors` | 时间窗口内 Trace 错误数超过阈值 |
| [Trace 反馈分数阈值超出](#trace-反馈分数阈值超出) | `trace:feedback_score` | Trace 反馈分数平均值越过设置的阈值 |
| [线程反馈分数阈值超出](#线程反馈分数阈值超出) | `trace_thread:feedback_score` | 线程反馈分数平均值越过设置的阈值 |
| [护栏被触发](#护栏被触发) | `trace:guardrails_triggered` | 某个 Trace 上的护栏检查失败 |
| [成本阈值超出](#成本阈值超出) | `trace:cost` | 时间窗口内 Trace 总成本超过阈值 |
| [延迟阈值超出](#延迟阈值超出) | `trace:latency` | 时间窗口内 Trace 平均延迟超过阈值 |
| [新增提示词](#新增提示词) | `prompt:created` | 提示词库中创建了提示词 |
| [新增提示词版本](#新增提示词版本) | `prompt:committed` | 向提示词提交了新版本 |
| [提示词已删除](#提示词已删除) | `prompt:deleted` | 提示词库中的提示词被移除 |
| [实验已完成](#实验已完成) | `experiment:finished` | 实验完成 |

### 可观测性事件

#### Trace 错误阈值超出

* **Event type**：`trace:errors`
* **Triggered when**：时间窗口内 Trace 错误总数超过指定阈值
* **Project scope**：可配置为特定项目
* **Configuration**：需要阈值（错误数）和时间窗口（以秒为单位）
* **Payload**：包含错误数详情的指标告警载荷
* **Use case**：主动错误监控、检测错误激增、防止系统劣化

#### Trace 反馈分数阈值超出

* **Event type**：`trace:feedback_score`
* **Triggered when**：时间窗口内 Trace 反馈分数平均值满足指定的阈值条件
* **Project scope**：可配置为特定项目
* **Configuration**：需要反馈分数名称、阈值、运算符（`>`、`<`）和时间窗口
* **Payload**：包含平均反馈分数详情的指标告警载荷
* **Use case**：跟踪模型表现、监控用户满意度、检测质量下降

#### 线程反馈分数阈值超出

* **Event type**：`trace_thread:feedback_score`
* **Triggered when**：时间窗口内线程反馈分数平均值满足指定的阈值条件
* **Project scope**：可配置为特定项目
* **Configuration**：需要反馈分数名称、阈值、运算符（`>`、`<`）和时间窗口
* **Payload**：包含平均反馈分数详情的指标告警载荷
* **Use case**：监控对话质量、跟踪多轮交互、检测线程满意度问题

#### 基于自定义指标告警

两个反馈分数事件都以分数的**名称**为阈值依据，项目中记录过的任何分数都可用 —— 因此自定义指标可以像 Opik 内置指标一样设置告警。选择上面的触发器，然后在 **Feedback Score Name** 中选择你的指标名称。

分数必须位于生产环境的 Trace、Span 或线程上，告警才能看到它。仅存在于实验内部的分数无法用于阈值判断。关于如何让自定义指标为生产数据打分，参见[在生产环境中使用你的自定义指标](../../evaluation/metrics/custom_metric.md#在生产环境中使用自定义指标)。

> **注意**
>
> 只有当项目中至少记录过一次该名称的分数后，分数名称才会出现在 **Feedback Score Name** 下拉列表中。

#### 护栏被触发

* **Event type**：`trace:guardrails_triggered`
* **Triggered when**：某个 Trace 的护栏检查失败
* **Project scope**：可配置为特定项目
* **Payload**：护栏结果对象数组
* **Use case**：安全监控、合规跟踪、PII 检测

#### 成本阈值超出

* **Event type**：`trace:cost`
* **Triggered when**：时间窗口内 Trace 总成本超过指定阈值
* **Project scope**：可配置为特定项目
* **Configuration**：需要阈值（以货币单位计）和时间窗口（以秒为单位）
* **Payload**：包含成本详情的指标告警载荷
* **Use case**：预算监控、成本控制、防止费用失控

#### 延迟阈值超出

* **Event type**：`trace:latency`
* **Triggered when**：时间窗口内 Trace 平均延迟超过指定阈值
* **Project scope**：可配置为特定项目
* **Configuration**：需要阈值（以秒为单位）和时间窗口（以秒为单位）
* **Payload**：包含延迟详情的指标告警载荷
* **Use case**：性能监控、SLA 合规、用户体验跟踪

### 提示词工程事件

#### 新增提示词

* **Event type**：`prompt:created`
* **Triggered when**：提示词库中创建了新提示词
* **Project scope**：整个工作区
* **Payload**：包含元数据的提示词对象
* **Use case**：跟踪提示词库变更、审计提示词创建

#### 新增提示词版本

* **Event type**：`prompt:committed`
* **Triggered when**：向提示词添加了新版本（提交）
* **Project scope**：整个工作区
* **Payload**：包含模板和元数据的提示词版本对象
* **Use case**：监控提示词迭代、跟踪版本历史

#### 提示词已删除

* **Event type**：`prompt:deleted`
* **Triggered when**：提示词库中的提示词被移除
* **Project scope**：整个工作区
* **Payload**：被删除的提示词对象数组
* **Use case**：审计提示词删除、维护提示词治理

### 评估事件

#### 实验已完成

* **Event type**：`experiment:finished`
* **Triggered when**：工作区中的实验完成
* **Project scope**：整个工作区
* **Payload**：包含完成详情的实验对象数组
* **Use case**：自动化实验通知、跟踪评估完成情况

### 希望我们支持更多事件类型？

如果你的用例需要更多事件类型，请[在 GitHub 上创建 issue](https://github.com/comet-ml/opik/issues/new?title=Alert%20Event%20Request%3A%20%3Cevent-name%3E\&labels=enhancement) 并告诉我们你想监控什么。

## Webhook 载荷结构

所有 webhook 事件都遵循一致的载荷结构。顶层键为 snake_case（`event_type`、`alert_id`、`created_at`），而 `payload` 内部的键为 camelCase（`alertName`、`eventCount`）：

```json wordWrap
{
  "id": "webhook-event-id",
  "event_type": "trace:errors",
  "alert_id": "alert-uuid",
  "alert_name": "Production Errors Alert",
  "workspace_id": "workspace-id",
  "workspace_name": "workspace-name",
  "payload": {
    "alertId": "alert-uuid",
    "alertName": "Production Errors Alert",
    "eventType": "trace:errors",
    "eventIds": ["event-id-1", "event-id-2"],
    "userNames": ["user@example.com"],
    "eventCount": 2,
    "aggregationType": "consolidated",
    "message": "Alert 'Production Errors Alert': 2 trace:errors events aggregated",
    "metadata": [
      {
        "event_type": "TRACE_ERRORS",
        "metric_name": "trace:errors",
        "metric_value": "15",
        "threshold": "10",
        "window_seconds": 3600,
        "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
        "project_names": "Demo Project,Default Project"
      }
    ]
  },
  "created_at": "2025-01-15T10:30:00Z",
  "max_retries": 3
}
```

你可以从 `GET /v1/private/alerts/webhooks/examples` 端点获取每种事件类型的示例载荷。

### 载荷字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 唯一的 webhook 事件标识符 |
| `event_type` | string | 事件类型（例如 `trace:errors`） |
| `alert_id` | string (UUID) | 告警配置标识符 |
| `alert_name` | string | 告警名称 |
| `workspace_id` | string | 工作区标识符 |
| `workspace_name` | string | 工作区名称 |
| `created_at` | string (ISO 8601) | 创建 webhook 时的时间戳 |
| `max_retries` | number | 该事件的最大投递重试次数 |
| `payload.eventIds` | array | 聚合后的事件 ID 列表 |
| `payload.userNames` | array | 与事件关联的用户 |
| `payload.eventCount` | number | 聚合的事件数量 |
| `payload.aggregationType` | string | 始终为 "consolidated" |
| `payload.metadata` | array | 事件特定数据（因事件类型而异）。始终为列表。对于护栏、实验和 `prompt:deleted` 事件，每个条目本身是一个对象列表 |

## 各事件的载荷

下面每个示例展示某一事件类型的 `payload.metadata` 值。

### Trace 错误阈值超出载荷

```json wordWrap
{
  "metadata": [
    {
      "event_type": "TRACE_ERRORS",
      "metric_name": "trace:errors",
      "metric_value": "15",
      "threshold": "10",
      "window_seconds": 3600,
      "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
      "project_names": "Demo Project,Default Project"
    }
  ]
}
```

### Trace 反馈分数阈值超出载荷

```json wordWrap
{
  "metadata": [
    {
      "event_type": "TRACE_FEEDBACK_SCORE",
      "metric_name": "trace:feedback_score",
      "metric_value": "0.7500",
      "threshold": "0.5",
      "window_seconds": 3600,
      "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
      "project_names": "Demo Project,Default Project"
    }
  ]
}
```

### 线程反馈分数阈值超出载荷

```json wordWrap
{
  "metadata": [
    {
      "event_type": "TRACE_THREAD_FEEDBACK_SCORE",
      "metric_name": "trace_thread:feedback_score",
      "metric_value": "0.7500",
      "threshold": "0.5",
      "window_seconds": 3600,
      "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
      "project_names": "Demo Project,Default Project"
    }
  ]
}
```

### 提示词创建载荷

```json wordWrap
{
  "metadata": [
    {
      "id": "prompt-uuid",
      "name": "Prompt Name",
      "description": "Prompt description",
      "type": "mustache",
      "template_structure": "text",
      "tags": ["system", "assistant"],
      "created_at": "2025-01-15T10:00:00Z",
      "created_by": "user@example.com",
      "last_updated_at": "2025-01-15T10:00:00Z",
      "last_updated_by": "user@example.com"
    }
  ]
}
```

### 提示词版本创建载荷

```json wordWrap
{
  "metadata": [
    {
      "id": "version-uuid",
      "prompt_id": "prompt-uuid",
      "commit": "abc12345",
      "template": "You are a helpful assistant. {{question}}",
      "metadata": {
        "version": "1.0",
        "model": "gpt-4"
      },
      "type": "mustache",
      "version_type": "prompt_version",
      "created_at": "2025-01-15T10:00:00Z",
      "created_by": "user@example.com"
    }
  ]
}
```

### 提示词删除载荷

```json wordWrap
{
  "metadata": [
    [
      {
        "id": "prompt-uuid",
        "name": "Prompt Name",
        "description": "Prompt description",
        "type": "mustache",
        "template_structure": "text",
        "tags": ["deprecated"],
        "created_at": "2025-01-10T10:00:00Z",
        "created_by": "user@example.com",
        "last_updated_at": "2025-01-15T10:00:00Z",
        "last_updated_by": "user@example.com",
        "latest_version": {
          "id": "version-uuid",
          "commit": "abc12345",
          "template": "Template content",
          "type": "mustache",
          "version_type": "prompt_version",
          "created_at": "2025-01-15T10:00:00Z",
          "created_by": "user@example.com"
        }
      }
    ]
  ]
}
```

### 护栏触发载荷

```json wordWrap
{
  "metadata": [
    [
      {
        "id": "guardrail-check-uuid",
        "entity_id": "trace-uuid",
        "project_name": "Project Name",
        "project_id": "project-uuid",
        "name": "PII",
        "result": "failed",
        "details": {
          "detected_entities": ["EMAIL", "PHONE_NUMBER"],
          "message": "PII detected in response: email and phone number"
        }
      }
    ]
  ]
}
```

### 实验完成载荷

```json wordWrap
{
  "metadata": [
    [
      {
        "id": "experiment-uuid",
        "dataset_id": "dataset-uuid",
        "name": "Experiment Name",
        "metadata": {
          "model": "gpt-4o-mini"
        },
        "type": "regular"
      }
    ]
  ]
}
```

### 成本阈值超出载荷

```json wordWrap
{
  "metadata": [
    {
      "event_type": "TRACE_COST",
      "metric_name": "trace:cost",
      "metric_value": "150.75",
      "threshold": "100.00",
      "window_seconds": 3600,
      "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
      "project_names": "Demo Project,Default Project"
    }
  ]
}
```

### 延迟阈值超出载荷

```json wordWrap
{
  "metadata": [
    {
      "event_type": "TRACE_LATENCY",
      "metric_name": "trace:latency",
      "metric_value": "5250.5000",
      "threshold": "5",
      "window_seconds": 1800,
      "project_ids": "0198ec68-6e06-7253-a20b-d35c9252b9ba,0198ec68-6e06-7253-a20b-d35c9252b9bb",
      "project_names": "Demo Project,Default Project"
    }
  ]
}
```

## 保护你的 webhook

### 使用密钥令牌

在 webhook 配置中添加密钥令牌，以校验传入请求确实来自 Opik：

1. 生成一个安全的随机令牌（例如使用 `openssl rand -hex 32`）
2. 将其添加到告警的 "Secret token" 字段
3. Opik 会在 `Authorization` 头中发送它：`Authorization: Bearer your-secret-token`
4. 在处理请求之前，先在 webhook 处理器中校验该令牌

### 校验示例（Python/Flask）

```python wordWrap
from flask import Flask, request, abort
import hmac

app = Flask(__name__)
SECRET_TOKEN = "your-secret-token-here"

@app.route('/webhook', methods=['POST'])
def handle_webhook():
    # Verify the secret token
    auth_header = request.headers.get('Authorization', '')
    if not auth_header.startswith('Bearer '):
        abort(401, 'Missing or invalid Authorization header')
    
    token = auth_header.split(' ', 1)[1]
    if not hmac.compare_digest(token, SECRET_TOKEN):
        abort(401, 'Invalid secret token')
    
    # Process the webhook
    data = request.json
    event_type = data.get('event_type')
    
    # Handle different event types
    if event_type == 'trace:errors':
        handle_trace_errors(data)
    elif event_type == 'trace:feedback_score':
        handle_feedback_score(data)
    elif event_type == 'experiment:finished':
        handle_experiment_finished(data)
    
    return {'status': 'success'}, 200
```

### 使用自定义头

你可以添加自定义头，用于额外的认证或路由：

```python wordWrap
# In your webhook handler
api_key = request.headers.get('X-API-Key')
environment = request.headers.get('X-Environment')

if api_key != EXPECTED_API_KEY:
    abort(401, 'Invalid API key')

# Route to different handlers based on environment
if environment == 'production':
    handle_production_webhook(data)
else:
    handle_staging_webhook(data)
```

## 故障排查

### Webhook 未投递

**检查端点可访问性：**

* 确保端点可公开访问（如果使用云服务）
* 确认防火墙规则允许传入连接
* 用 curl 测试端点：`curl -X POST -H "Content-Type: application/json" -d '{"test": "data"}' https://your-endpoint.com/webhook`

**检查 webhook 配置：**

* 确认 URL 以 `http://` 或 `https://` 开头
* 检查端点是否返回 2xx 状态码
* 检查自定义头是否存在语法错误

**检查告警状态：**

* 确保告警已启用
* 确认至少配置了一个触发器
* 检查项目范围是否与你的事件匹配（对于可观测性事件）

### Webhook 超时

Opik 要求 webhook 在配置的超时时间内响应（默认 10 秒，其中连接超时为 5 秒）。如果你的端点耗时更长：

**优化处理器：**

* 立即返回 200 响应
* 在后台异步处理 webhook
* 对长时间运行的任务使用队列系统（例如 Celery、RabbitMQ）

**异步处理示例：**

```python wordWrap
from flask import Flask
from threading import Thread

app = Flask(__name__)

def process_webhook_async(data):
    # Long-running processing
    send_to_slack(data)
    update_dashboard(data)
    log_to_database(data)

@app.route('/webhook', methods=['POST'])
def handle_webhook():
    data = request.json
    
    # Start background processing
    thread = Thread(target=process_webhook_async, args=(data,))
    thread.start()
    
    # Return immediately
    return {'status': 'accepted'}, 200
```

### 重复的 webhook

如果你收到重复的 webhook：

**检查重试配置：**

* Opik 会以指数退避方式重试失败的 webhook
* 确保端点在成功时返回 2xx 状态码
* 使用 webhook 的 `id` 字段实现幂等

**幂等处理器示例：**

```python wordWrap
processed_webhook_ids = set()

@app.route('/webhook', methods=['POST'])
def handle_webhook():
    data = request.json
    webhook_id = data.get('id')
    
    # Skip if already processed
    if webhook_id in processed_webhook_ids:
        return {'status': 'already_processed'}, 200
    
    # Process webhook
    process_alert(data)
    
    # Mark as processed
    processed_webhook_ids.add(webhook_id)
    
    return {'status': 'success'}, 200
```

### 事件未触发告警

**检查事件类型匹配：**

* 确认告警包含针对该事件类型的触发器
* 对于可观测性事件，检查项目范围配置
* 检查触发器配置中的项目 ID

**检查工作区上下文：**

* 确保事件记录到正确的工作区
* 确认告警与你的事件处于同一工作区

**检查告警评估：**

* 查看后端日志中的告警评估消息
* 确认事件已发布到事件总线
* 在 Redis 中检查告警 bucket（自托管部署）

### SSL 证书错误

如果日志中出现 SSL 证书错误：

**用于开发/测试：**

* 在正确配置的前提下使用自签名证书
* 或使用 HTTP 端点（不建议用于生产）

**用于生产：**

* 使用来自受信任 CA 的有效 SSL 证书
* 确保证书链完整
* 检查证书过期日期
* 使用 Let's Encrypt 等服务获取免费 SSL

## 架构与内部实现

了解 Opik 的告警架构有助于排查问题和优化。

### 告警如何工作

Opik Alerts 系统监控工作区中的特定事件，并将聚合后的 webhook 通知发送到你配置的端点。流程如下：

1. **事件发生**：工作区中发生某个事件（例如 Trace 错误、提示词创建、护栏触发、新的反馈分数）
2. **告警评估**：系统检查是否有已启用的告警与该事件类型匹配，并评估阈值条件（对于错误、成本、延迟和反馈分数等基于指标的告警）
3. **事件聚合**：在短暂的时间窗口内聚合多个事件（去抖）
4. **Webhook 投递**：向你的 webhook URL 发送一条聚合的 HTTP POST 请求
5. **重试处理**：失败的请求会自动以指数退避方式重试

#### 事件去抖

为避免压垮 webhook 端点，Opik 会在短暂的时间窗口内（默认 60 秒）聚合同一类型的多个事件，并将其作为单条聚合 webhook 发送。这对于反馈分数等高频事件尤为有用。

### 事件流转

```
1. Event occurs (e.g., trace error logged)
   ↓
2. Service publishes AlertEvent to EventBus
   ↓
3. AlertEventListener receives event
   ↓
4. AlertEventEvaluationService evaluates against configured alerts
   ↓
5. Matching events added to AlertBucketService (Redis)
   ↓
6. AlertJob (runs every 5 seconds) processes ready buckets
   ↓
7. WebhookPublisher publishes to Redis stream
   ↓
8. WebhookSubscriber consumes from stream
   ↓
9. WebhookHttpClient sends HTTP POST request
   ↓
10. Retries on failure with exponential backoff
```

### 去抖机制

Opik 使用基于 Redis 的 bucket 聚合事件：

* **Bucket 键格式**：`alert_bucket:{alertId}:{eventType}`
* **窗口大小**：可配置（默认 60 秒）
* **索引**：Redis Sorted Set，用于高效检索 bucket
* **TTL**：bucket 处理完成后自动过期

这样可以避免用单个事件压垮 webhook 端点，并降低高频事件的成本。

### 重试策略

失败的 webhook 会自动重试：

* **最大重试次数**：可配置（默认 3）
* **初始延迟**：500 毫秒
* **最大延迟**：30 秒
* **退避**：带抖动的指数退避
* **可重试错误**：任何非 2xx 响应、连接与超时错误

## 最佳实践

### 告警设计

**创建聚焦的告警：**

* 为不同用途使用不同的告警（例如一个用于错误，一个用于反馈）
* 配置项目范围以避免测试项目带来的噪声
* 使用能说明告警用途的描述性名称

**针对你的工作流优化：**

* 将严重错误发送到 PagerDuty 或值班系统
* 将反馈分数路由到分析平台
* 将提示词变更发送到审计日志或 Slack 频道

**充分测试：**

* 在保存告警前，用 **Test connection** 检查端点，用 **Test trigger** 检查给定事件将发送的载荷
* 在你的端点日志中监控 webhook 投递情况
* 从小项目范围开始，逐步扩大

### Webhook 端点设计

**优雅处理失败：**

* 立即返回 2xx 状态码
* 异步处理 webhook
* 在你的处理器中实现重试逻辑
* 对永久性失败使用死信队列

**实现安全措施：**

* 始终校验密钥令牌
* 使用带有效证书的 HTTPS 端点
* 实现速率限制以防止滥用
* 记录所有 webhook 尝试以便审计

**监控性能：**

* 跟踪 webhook 处理耗时
* 对处理器失败设置告警
* 监控异步处理的队列长度
* 建立死信队列监控

### 扩展性考量

**对于高流量工作区：**

* 使用事件去抖（内置）
* 在处理器中实现批处理
* 使用消息队列进行异步处理
* 考虑使用无服务器函数（AWS Lambda、Cloud Functions）

**对于多个项目：**

* 通过范围配置创建项目专属告警
* 使用自定义头将请求路由到不同的处理器
* 在 webhook 处理器中实现过滤
* 考虑为不同事件类型使用独立端点

## 后续步骤

* 为生产环境错误监控配置你的第一个告警
* 设置 Slack 集成以便团队收到通知
* 了解[在线评估规则](../online-evaluation/rules.md)，实现模型自动监控
* 了解[护栏](../../guardrails/guardrails.md)，主动检测风险
* 查看[生产监控](../../tracing/dashboards/production_monitoring.md)最佳实践