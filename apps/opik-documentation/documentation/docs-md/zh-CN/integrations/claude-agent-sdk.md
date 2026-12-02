> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Claude Agent SDK

> 配置 Claude Code 遥测与 OTLP 导出设置，并明确信号与兼容性预期，以便用于 Opik。

Claude Code 遥测通过环境变量配置。

## 适用场景

当你想配置 Claude Code 官方 OpenTelemetry 设置，并使 endpoint/header 取值与你的 Opik 部署模式一致时，可使用本指南。

> **注意**
>
> Opik 摄取 OTel **trace span**。设置
> `CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1` 与 `OTEL_TRACES_EXPORTER=otlp` 后，Claude Code 才会发送 span。
> 提示词、工具 I/O 与助手输出**默认被脱敏**，只有在启用下文的内容开关与详细追踪 beta 后，
> 才会被记录到 span 上。

## Opik OTLP endpoint 模式

完整的 endpoint/header 细节，请参阅 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需 header：

* `Authorization`
* `Comet-Workspace`

可选 header：

* `projectName`（建议设置，便于确定性路由）

### Enterprise 部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需 header：

* `Authorization`
* `Comet-Workspace`

可选 header：

* `projectName`

### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

必需 header：

* 默认没有（取决于你的认证配置）

可选 header：

* `projectName`（建议设置）
* 若你的实例强制认证，则需认证 header

## 完整 Trace 可见性的最小配置

以下是最小的环境变量集合，可将**用户提示词、工具输入/输出与助手输出**作为 span 记录到 Opik（示例为 Opik Cloud；请把 endpoint 换成上文与你部署模式对应的值）。在启动 Claude Agent SDK 应用或 `claude -p`（非交互）运行之前设置这些变量。

> **注意**
>
> 助手输出（第 4 块）依赖详细追踪 beta，该 beta 仅对
> Claude Agent SDK 与非交互式 `claude -p` 无限制开放。在**交互式** `claude` 会话中该 beta
> 受限，因此你会拿到用户提示词与工具 I/O，但**不会**拿到 `response.model_output`。

```bash wordWrap
# 1. Enable Claude Code telemetry and trace-span emission
export CLAUDE_CODE_ENABLE_TELEMETRY=1
export CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1

# 2. Export traces to Opik
export OTEL_TRACES_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'

# 3. Un-redact content (prompt + tool input/output)
export OTEL_LOG_USER_PROMPTS=1
export OTEL_LOG_TOOL_DETAILS=1
export OTEL_LOG_TOOL_CONTENT=1

# 4. Capture assistant/AI output on spans (detailed-tracing beta)
export ENABLE_BETA_TRACING_DETAILED=1
export BETA_TRACING_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
```

### 各代码块的作用

* **第 1-2 块**让 `claude_code.*` span 进入 Opik。若未设置 `CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1`，Claude Code 只发出指标/日志（不含 span），Opik 中不会出现任何内容。
* **第 3 块**解除用户提示词与工具输入/输出的脱敏，这些内容默认被脱敏。
* **第 4 块**是获取**助手/AI 输出**的必要条件。Claude Code 只在详细追踪 beta 下把响应文本（`response.model_output`）放到 span 上；否则它会进入 OTel *logs* 信号，而 Opik 不摄取该信号。`BETA_TRACING_ENDPOINT` 是标准 OTLP base URL——请将其指向同一个 Opik endpoint。其 exporter 复用 `OTEL_EXPORTER_OTLP_HEADERS`（第 2 块），因此 Opik Cloud 与 Enterprise 要求的 `Authorization` / `Comet-Workspace` header 会自动发送，无需单独的 header 变量。对于 Claude Agent SDK 及其他非交互（`claude -p`）运行，该 beta 无需额外的服务端启用操作。

> **注意**
>
> `OTEL_LOG_ASSISTANT_RESPONSES=1` 也会解除响应文本的脱敏，但作用于 OTel logs 信号——Opik 没有对应的接收端。请使用第 4 块（详细追踪 beta）把助手输出送入 Opik。

## 验证

1. 设置上述变量后，启动你的 Claude Agent SDK 应用（或 `claude -p`）。
2. 在 Opik 中打开目标项目，找到 `claude_code.interaction` trace。
3. 确认 span 带有内容：用户提示词（trace 输入）、`claude_code.tool` span 上的 `tool_input` / 工具输出，以及 `claude_code.llm_request` span 上的 `response.model_output`。

## 来源参考

* [Claude Code 监控（官方）](https://code.claude.com/docs/en/monitoring-usage)
* [Opik OpenTelemetry 概览](opentelemetry.md)
* [OpenTelemetry SDK 环境变量](https://opentelemetry.io/docs/specs/otel/configuration/sdk-environment-variables/)