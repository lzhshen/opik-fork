> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 编码智能体的可观测性

> 如何将 Claude Code、Cursor、GitHub Copilot 与 OpenAI Codex 会话接入 Opik，以及何时 Cost Intelligence 或 MCP server 是更合适的选择。

采用 AI 编码智能体的团队有三类需求：看清智能体做了什么、在做事时少花钱，或者用智能体为自己的应用添加可观测性。

| 你希望…                                                                                                                        | 使用                                                              | 你会得到                                                                                                                                                 |
| --------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **看清智能体做了什么。** 阅读对话、检查运行了哪些工具、调试一次糟糕的运行、与队友共享会话。 | [Opik Trace](#为你的智能体设置-trace)，按智能体分别配置 | 每一次提示词、响应与工具调用，按线程分组，可评分、标注与共享。                                                                |
| **在做事时少花钱。** 找出 token 究竟流向何处，按用户与按仓库统计，然后削减浪费。                      | [Cost Intelligence](../cost_intelligence/overview.md)                 | Token 用量按系统提示词、工具、MCP server、技能与记忆拆分统计，并提供策略控制。仅元数据——绝不包含你的代码或对话。 |
| **为自己的应用添加可观测性。** 对代码进行插桩、为输出评分，并在编码智能体中运行实验。      | [Opik MCP server](../prompt_engineering/mcp-server.md)                                   | `uvx opik mcp configure` 会向你的智能体注册该 server 与 Opik 技能。                                                                           |

## 为你的智能体设置 Trace

每个智能体把会话导出的方式各不相同。**快速开始**列是完成大部分工作的单一步骤；链接页面包含完整配置、端点模式与验证方法。

| 智能体                                                         | 进入 Opik 的路径                                                | 快速开始                                                                                         | 捕获的内容                                                             | Cost Intelligence     |
| ------------------------------------------------------------- | ------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------- | --------------------- |
| [Claude Code](claude-code.md)                      | 原生 OTel 导出（beta）                                     | `CLAUDE_CODE_ENABLE_TELEMETRY=1` 和 `CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1` 加上 Opik 端点 | 除非启用，否则内容被脱敏                                                      | 支持             |
| [GitHub Copilot](github-copilot.md)（VS Code、CLI） | 原生 OTel 导出                                            | `github.copilot.chat.otel.enabled: true` 加上 Opik 端点                                     | 除非启用 `captureContent`，否则关闭                                       | 请咨询你的客户团队 |
| [Cursor](cursor.md)                                | Opik Cursor 扩展                                         | 安装 `Opik` 扩展并粘贴你的 API key                                                 | 是                                                                          | 支持             |
| [OpenAI Codex](openai-codex.md)                    | 原生 OTel 导出（仅内部 Span 与 `codex.*` 事件） | 在 `~/.codex/config.toml` 中配置 `[otel.trace_exporter.otlp-http]` 表                                | 否。提示词文本与 token 进入日志信号，Opik 不会摄取 | 支持             |
| 其他智能体（opencode、Gemini CLI……）                      | 若智能体发出 `gen_ai.*` Span，则使用原生 OTel 导出        | 将智能体的 OTLP 导出端指向 [Opik OTel 端点](opentelemetry.md)            | 取决于该智能体                                                         | 尚未支持               |

[Claude Code](claude-code.md)

原生 OpenTelemetry 导出（beta）将每次提示词、模型调用与工具调用作为 Span 发送到 Opik。Opik 插件会添加 Opik 技能与 MCP 工具。

[GitHub Copilot](github-copilot.md)

从 VS Code 中的 Copilot Chat 与 Copilot CLI 进行原生 OpenTelemetry 导出。企业托管设置可在整个组织范围内强制启用。

[Cursor](cursor.md)

Opik Cursor 扩展记录每一次对话，包含来自你的 Cursor 账户的 token 用量与成本。

[OpenAI Codex](openai-codex.md)

在 `config.toml` 中配置的原生 OpenTelemetry 导出。仅导出运维 Span 与事件；Trace 信号中不含提示词文本、token 或成本。
> **注意**
>
> 所有原生 OpenTelemetry 路径（GitHub Copilot、OpenAI Codex、Claude Code OTel、其他智能体）
> 都具备同一个特性：**内容默认被脱敏**，必须显式开启。
> 启用提示词与响应导出前，请先检查你所在组织的策略。无论是否启用，结构、时序与 token 数量都会被记录。