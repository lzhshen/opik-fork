> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# GitHub Copilot 的 Opik 可观测性

> 通过 OpenTelemetry 将 GitHub Copilot Chat（VS Code）与 Copilot CLI 会话发送到 Opik，并明确内容捕获与端点的预期行为。

[GitHub Copilot](https://github.com/features/copilot) 可以从 VS Code 中的 Copilot Chat 扩展与 Copilot CLI 两处，通过 OpenTelemetry（OTel）导出 Trace、指标与事件。这些 Span 遵循 [OTel GenAI 语义约定](https://opentelemetry.io/docs/specs/semconv/gen-ai/)，Opik 原生支持摄取，因此每一轮对话、每次模型调用与每次工具执行都会作为 Trace 进入 Opik，供你查看、评估和分享。

## 本指南的适用范围

如果你想**将 Copilot 对话记录到 Opik**，请使用本指南：包括开发者发送的提示词、Copilot 调用的模型、它运行的工具，以及每轮对话消耗的 Token。

> **注意**
>
> 本指南介绍**从 Copilot 到 Opik** 的遥测数据流。若要反向操作，让 Copilot 读取你的 Trace、给输出打分并在对话中运行评估，请为其注册 [Opik MCP server](../prompt_engineering/mcp-server.md)。只需一条命令 `uvx opik mcp configure`，即可安装该服务端与 Opik 技能。两者相互独立，你可以只用其中一个，也可以同时使用。

> **想削减编码智能体开支，而不是审查会话？**
>
> Opik 向你展示**你的智能体做了什么**。如果你的问题是**Token 都花在哪里、如何少花一些**，那就是 [Cost Intelligence](../cost_intelligence/overview.md)：它按每次调用精确归属 Token 消耗，覆盖系统提示词、工具、MCP 服务器、技能与记忆，可按用户和按仓库细分，并带有策略控制，通常可削减 15% 到 30% 的开支。Cost Intelligence 目前支持 [Claude Code、Codex 和 Cursor](../cost_intelligence/overview.md#支持的智能体)；关于 Copilot 的支持情况，请联系你的 Comet 客户团队。

## 快速开始

VS Code 中的 Copilot Chat 与 Copilot CLI 都遵循标准 OpenTelemetry 环境变量。对于 Opik Cloud 上的单个开发者，完整设置如下：

```bash wordWrap
export COPILOT_OTEL_ENABLED=true
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
export COPILOT_OTEL_CAPTURE_CONTENT=true   # omit to log structure and tokens only, no prompt text
```

然后在该终端中执行 `code .` 启动 VS Code（CLI 则运行 `copilot`），并开始对话。Trace 会出现在 `projectName` 指定的 Opik 项目中。本页其余部分介绍其他配置方式、自托管端点、Span 包含的内容以及如何验证。

## 前置条件

* 一个 Opik API 密钥与工作区名称。Opik Cloud：[comet.com/api/my/settings](https://www.comet.com/api/my/settings)。
* 已登录的 VS Code 中的 GitHub Copilot Chat 扩展，或 GitHub Copilot CLI。
* 若计划启用内容捕获，需获得组织导出提示词内容的许可。

## Opik 接收的内容

Copilot 会发出四种 Span，均带 `gen_ai.*` 属性：

| Span           | 代表什么             | Opik 映射的关键属性                                                                                                                    |
| -------------- | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `invoke_agent` | 一轮对话（根 Span）  | `gen_ai.agent.name`、`gen_ai.conversation.id`                                                                                          |
| `chat`         | 一次模型请求         | `gen_ai.request.model`、`gen_ai.response.model`、`gen_ai.usage.input_tokens`、`gen_ai.usage.output_tokens`、缓存读取/创建 Token        |
| `execute_tool` | 一次工具调用         | `gen_ai.tool.name`、`gen_ai.tool.type`、`gen_ai.tool.call.id`                                                                          |
| `execute_hook` | 一次钩子运行         | 钩子元数据                                                                                                                             |

Opik 将 `gen_ai.input.messages` 与 `gen_ai.output.messages` 映射为 Trace 与 Span 的**输入**和**输出**，并使用 `gen_ai.usage.*` 统计 Token 数量。`gen_ai.conversation.id` 会把多轮对话归组为 Opik **Threads** 标签页中的一个线程。

> **警告**
>
> **内容捕获默认关闭。** 除非你开启内容捕获（`github.copilot.chat.otel.captureContent` 或 `COPILOT_OTEL_CAPTURE_CONTENT`），Copilot 不会导出提示词文本、响应或工具参数。未开启时，你的 Opik Trace 会显示结构、耗时和 Token 数量，但输入与输出为空。启用前请确认你组织的政策。

## Opik OTLP 端点模式

本页示例使用 Opik Cloud 端点。请按你的部署，从此处的标签页中替换为相应端点；其他内容保持不变。Copilot 会自行在基础端点后追加信号路径（`/v1/traces`、`/v1/metrics`、`/v1/logs`），因此请始终提供**基础** URL，而不是 `/v1/traces` URL。关于端点行为的通用说明，请参阅 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需的请求头：

* `Authorization`
* `Comet-Workspace`

可选的请求头：

* `projectName`（推荐；默认为 `Default Project`）

### 企业部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需的请求头：

* `Authorization`
* `Comet-Workspace`

可选的请求头：

* `projectName`（推荐）

### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

必需的请求头：

* 默认无（取决于你的自托管认证设置）

可选的请求头：

* `projectName`（推荐）
* 若你的实例强制认证，则需认证请求头

## 配置 VS Code 中的 Copilot Chat

Copilot Chat 会从 VS Code 设置、环境变量或企业托管设置中读取 OTel 配置。请选择与你的配置下发方式相符的一种。

### VS Code 设置 + 环境变量请求头

导出器设置在 `settings.json` 中，但**导出器请求头无法在 `settings.json` 中设置**。Opik Cloud 与企业部署需要 `Authorization` 与 `Comet-Workspace` 请求头，因此这些仍需通过环境变量提供。

1. 将以下内容加入你的用户或工作区 `settings.json`：

**`settings.json`**

```json title="settings.json" wordWrap
{
  "github.copilot.chat.otel.enabled": true,
  "github.copilot.chat.otel.exporterType": "otlp-http",
  "github.copilot.chat.otel.otlpEndpoint": "https://www.comet.com/opik/api/v1/private/otel",
  "github.copilot.chat.otel.captureContent": true
}
```

2. 在你的 shell 配置文件中导出请求头：

```bash wordWrap
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

3. 在该终端中执行 `code .` 启动 VS Code，然后重新加载窗口。

同样适用 macOS 的注意事项：从 Dock 或 Spotlight 启动不会继承该变量。

### 仅使用环境变量

每个设置都有对应的环境变量。当 VS Code 从终端或包装脚本启动时，这是最简单的方式。将以下代码块放入你的 shell 配置文件（`~/.zshrc`、`~/.bashrc` 或 Windows 的对应文件）。

```bash wordWrap
export COPILOT_OTEL_ENABLED=true
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
export COPILOT_OTEL_CAPTURE_CONTENT=true
export OTEL_SERVICE_NAME=copilot-chat
```

在同一终端中执行 `code .` 启动 VS Code，使扩展宿主继承这些变量。

> **注意**
>
> 在 macOS 上，从 Dock 或 Spotlight 启动的 VS Code 不会继承 shell 配置文件中设置的变量。请改用终端执行 `code .` 启动，或使用托管设置方式。

### 企业托管设置（推荐用于团队）

组织可以通过 [Copilot 托管设置](https://github.blog/changelog/2026-07-08-enterprise-managed-opentelemetry-export-for-vs-code-and-cli/)中的 `telemetry` 块，**强制规定** Copilot 将 OTel 数据发送到哪里。管理员可通过原生 MDM（Windows 注册表或 macOS 托管偏好设置）、与已登录 GitHub 账户绑定的服务端托管策略，或磁盘上的 `managed-settings.json` 文件来下发。该设置同时适用于 VS Code 中的 Copilot Chat 扩展，以及 Copilot CLI 背后的智能体宿主进程。

该块允许你设置：

* OTLP 端点与协议（Opik 使用 `otlp-http`）
* OTel 服务名与资源属性
* 导出器请求头，Opik 的 `Authorization`、`Comet-Workspace` 与 `projectName` 请求头就放在这里
* 是否捕获提示词、响应与工具内容，以及开发者能否更改该项

托管值始终优先于环境变量与用户设置，且托管请求头仅应用于 Copilot Chat 导出器，绝不会通过环境变量传递，因此 Opik API 密钥不会泄露到子进程工具中。

关于你的 Copilot 计划中 `telemetry` 块的确切 schema，请参阅此标签页开头链接的 GitHub 更新日志。

## 配置 Copilot CLI

Copilot CLI 使用与快速开始相同的导出器和环境变量。它仅通过 HTTP 导出 OTLP（`http/protobuf` 或 `http/json`）；不支持 gRPC。

```bash wordWrap
export COPILOT_OTEL_ENABLED=true
export COPILOT_OTEL_EXPORTER_TYPE=otlp-http
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
export COPILOT_OTEL_CAPTURE_CONTENT=true
export OTEL_SERVICE_NAME=copilot-cli
```

在该终端中运行 `copilot`，你在工作过程中 Trace 就会被导出。

## 验证

1. 应用配置后重新加载 VS Code（或启动新的 Copilot CLI 会话）。
2. 向 Copilot 提出会触发工具调用的问题，例如“列出此仓库中的文件”。
3. 在 Opik 中打开目标项目。你应看到一个 `invoke_agent` Trace，其中嵌套了 `chat` 与 `execute_tool` Span，`chat` Span 上带有 Token 数量，若启用了内容捕获，还可看到 Trace 输入与输出中的提示词和响应。
4. 打开 **Threads** 标签页，查看按 `gen_ai.conversation.id` 归组的对话。

如果没有任何数据到达，请设置 `COPILOT_OTEL_LOG_LEVEL=debug`，并在 VS Code 的 **GitHub Copilot Chat** 输出通道中检查导出器错误。`401` 表示 `Authorization` 或 `Comet-Workspace` 请求头未到达导出器；最常见的原因是 VS Code 未继承环境变量。

## 说明

* Opik 仅摄取 **traces** 信号。Copilot 还会向同一基础端点下的 `/v1/metrics` 发送指标、向 `/v1/logs` 发送事件；Opik 没有对应的接收器，会拒绝这些数据，这不会造成问题，也不影响 Trace 摄取。
* 除非你的政策明确允许导出提示词与响应，否则请保持内容捕获关闭。即使不开启，元数据、耗时与 Token 数量仍会被记录。
* 当 `gen_ai.request.model` 或 `gen_ai.response.model` 的值匹配 Opik 价格表中的模型（例如 `gpt-4.1`）时，`chat` Span 的成本会根据 `gen_ai.usage.*` 计算。若某个 Span 未显示成本，请检查其 `model` 字段，并联系我们以便添加该别名。

## 源码参考

* [使用 OpenTelemetry 监控智能体使用情况（VS Code）](https://code.visualstudio.com/docs/agents/guides/monitoring-agents)
* [VS Code 与 CLI 的企业托管 OpenTelemetry 导出（GitHub 更新日志）](https://github.blog/changelog/2026-07-08-enterprise-managed-opentelemetry-export-for-vs-code-and-cli/)
* [Copilot Chat 智能体监控参考（microsoft/vscode-copilot-chat）](https://github.com/microsoft/vscode-copilot-chat/blob/main/docs/monitoring/agent_monitoring.md)
* [Opik OpenTelemetry 概览](opentelemetry.md)