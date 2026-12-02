> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenAI Codex 的 Opik 可观测性

> 配置 OpenAI Codex 的 OpenTelemetry 导出，将 Trace 遥测数据发送到 Opik。

[OpenAI Codex](https://developers.openai.com/codex) 支持通过 Codex 配置文件选择启用的 OpenTelemetry 导出。

## 本指南的适用范围

如果你运行 Codex（CLI/IDE/应用）并希望其 OTEL Trace 导出器将遥测数据发送到 Opik，请使用本指南。

> **警告**
>
> **在依赖 Codex 的 Trace 导出器之前，请先了解它发送什么。** Codex 导出的是其内部
> 追踪 Span（`session_loop`、`handle_responses`、`append_items`、`auth` 等），而不是 LLM 调用
> Span。对话事实以 Span **事件** 的形式到达（`codex.user_prompt`、`codex.api_request`、
> `codex.tool_result`、`codex.turn_ttft`），Opik 会将这些事件存储在 Span 元数据中的
> `opentelemetry.events` 下，其中包含模型名、工具名、耗时以及提示词*长度*。Trace 信号
> 从不包含提示词文本、响应文本、token 数或成本，即使设置了
> `log_user_prompt = true` 也是如此；Codex 会将这些发送到其 **日志** 导出器（`otel.exporter`），
> Opik 并不接收该数据。此集成用于 Codex 的运行遥测。如需按用户统计跨 Codex 会话的 token
> 与成本归属，请使用 [Cost Intelligence](../cost_intelligence/overview.md)。

> **注意**
>
> 本指南涵盖 **从 Codex 到 Opik** 的遥测数据。至于相反方向——让 Codex
> 读取你的 Trace、为输出打分并运行评估——请为其注册
> [Opik MCP 服务器](../prompt_engineering/mcp-server.md)。一条命令 `uvx opik mcp configure` 即可安装该服务器
> 与 Opik 技能，无需 SDK。两者相互独立，你可以使用其中任意一个，也可以同时使用。

> **想减少 Codex 开销而不是审查会话？**
>
> Opik 向你展示 **Codex 做了什么**。如果你的问题是 **token 都花在哪里、如何少花一些**，
> 那就是 [Cost Intelligence](../cost_intelligence/overview.md)：每一次 Codex API 调用
> 都在链路上被捕获，并归属到系统提示词、工具、MCP 服务器和用户输入，可按用户和
> 按仓库查看，还配有策略控制，通常可将开销降低 15% 到 30%。只有计数和元数据离开
> 机器，绝不包含内容。它与本页的 OTel 导出并行运行。

> **警告**
>
> 除非 `log_user_prompt = true`，否则 Codex 会对提示词文本进行脱敏。在默认值 `false` 下，Opik 的 Trace
> 会显示结构、时序和 token 数，但不显示开发者输入的内容。只有在你的策略允许导出提示词时才启用它。

> **注意**
>
> 下面的块结构遵循当前 Codex 运行时配置形式，即本地 `config.toml` 中的 `[otel.trace_exporter.otlp-http]`。

## 在何处配置 Codex

Codex 从以下位置读取配置：

* 用户配置：`~/.codex/config.toml`
* 项目配置：`.codex/config.toml`

参见 [Codex 配置基础](https://developers.openai.com/codex/config-basic)。

## Opik OTLP Trace 端点模式

关于 Opik OTEL 端点的行为，参见 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```toml wordWrap
[otel]
environment = "prod"
log_user_prompt = false

[otel.trace_exporter.otlp-http]
endpoint = "https://www.comet.com/opik/api/v1/private/otel/v1/traces"
protocol = "binary"
headers = { "Authorization" = "<your-api-key>", "Comet-Workspace" = "<your-workspace>", "projectName" = "<your-project-name>" }
```

必需的 header：

* `Authorization`
* `Comet-Workspace`

可选的 header：

* `projectName`（推荐）

### 企业部署

```toml wordWrap
[otel]
environment = "prod"
log_user_prompt = false

[otel.trace_exporter.otlp-http]
endpoint = "https://<comet-deployment-url>/opik/api/v1/private/otel/v1/traces"
protocol = "binary"
headers = { "Authorization" = "<your-api-key>", "Comet-Workspace" = "<your-workspace>", "projectName" = "<your-project-name>" }
```

必需的 header：

* `Authorization`
* `Comet-Workspace`

可选的 header：

* `projectName`（推荐）

### 自托管实例

```toml wordWrap
[otel]
environment = "prod"
log_user_prompt = false

[otel.trace_exporter.otlp-http]
endpoint = "http://localhost:5173/api/v1/private/otel/v1/traces"
protocol = "binary"
headers = { "projectName" = "<your-project-name>" }
```

必需的 header：

* 默认没有（取决于你的自托管认证设置）

可选的 header：

* `projectName`（推荐）
* 若你的实例强制要求认证，则需要认证 header

## 示例意图与最小可用配置

意图：
将 Codex OTEL Trace 导出路由到 Opik，并带项目/工作区归属。

适用于：
你已启用 Codex OTEL 导出，并在配置中选择了 OTLP/HTTP 导出器。

必需字段：

* 一个 `[otel.trace_exporter.otlp-http]` 表。该表本身就选定了导出器；请**不要**
  再在 `[otel]` 下写入字符串形式的 `trace_exporter = "otlp-http"`，否则 Codex 会拒绝该文件，
  并报错 `cannot extend value of type string with a dotted key`。
* `endpoint`
* `protocol`（`binary` 或 `json`，推荐 binary）

可选字段：

* `headers`（强烈推荐 `projectName`）
* `otel.environment`
* `otel.log_user_prompt`（除非策略允许导出提示词，否则保持 `false`）

最小可用配置：

```toml wordWrap
[otel]
log_user_prompt = false

[otel.trace_exporter.otlp-http]
endpoint = "https://www.comet.com/opik/api/v1/private/otel/v1/traces"
protocol = "binary"
headers = { "Authorization" = "<your-api-key>", "Comet-Workspace" = "<your-workspace>", "projectName" = "<your-project-name>" }
```

## 验证

1. 更新 `config.toml` 后运行一次 Codex 会话。
2. 确认 OTLP HTTP 请求已发送到 `/otel/v1/traces`。
3. 验证 Trace 出现在预期的 Opik 工作区/项目中。每个会话预期会有许多简短的内部
   Trace（`auth`、`turn/start`、`codex.exec` 等）；打开一个 `session_loop` 或
   `dispatch_tool_call_with_terminal_outcome` Span，在 **Metadata →
   opentelemetry.events** 下查看 `codex.*` 事件。

## 注意事项

* Codex 的遥测导出需要主动启用。
* 提示词文本与 token 用量仅在日志信号（`otel.exporter`）中可用，而 Opik 不会接收该数据。
* 除非你的策略明确允许导出提示词文本，否则保持 `log_user_prompt = false`。
* 如果你的 Codex 构建使用不同的导出器键路径，请与你所安装版本的配置参考保持一致。

## 参考链接

* [Codex 安全与 OTEL 启用](https://developers.openai.com/codex/security/)
* [Codex 配置基础](https://developers.openai.com/codex/config-basic)
* [Codex 配置参考](https://developers.openai.com/codex/config-reference)
* [Opik OpenTelemetry 概览](opentelemetry.md)