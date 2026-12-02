> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 常见问题

本常见问题汇集了用户最常提出的问题。如果你有任何疑问或需要更多帮助，请在
[GitHub 上提交 issue](https://github.com/comet-ml/opik/issues)。

## 通用

### Opik 与 Comet 的关系是什么？

Opik 由 Comet 开发，并提供多种部署方式：

* 作为开源独立产品，可在本地使用，或自托管在你自己的基础设施上
* 作为 Comet MLOps 平台的集成组成部分（包括 Comet 托管版和自托管部署）

这意味着你既可以独立于 Comet 平台使用 Opik，也可以将其作为现有 Comet MLOps 配置的一部分使用。

### Opik 提供哪些 SDK？

Opik 目前为以下语言提供官方 SDK：

* Python：功能最完整的 SDK，支持 Opik 的全部功能
* TypeScript：具备丰富的 Trace 能力

这些 SDK 均在积极维护并定期更新。对于其他语言，你可以直接使用 REST API —— 详情参见
[API 文档](reference/rest-api/overview.md)。

### start_time 应使用什么格式？

`start_time` 字段支持带 UTC 时区的 **ISO 8601 日期时间格式**。为了在所有 Opik SDK 与后端之间获得
最佳兼容性，请使用：

```
2024-01-01T10:20:30.123456Z
```

**格式说明：**

* 模式：`YYYY-MM-DDTHH:MM:SS.ffffffZ`
* 时区：UTC（始终带 `Z` 后缀）
* 精度：微秒（6 位小数）

**示例：**

* `2024-01-01T10:20:30Z`（仅秒）
* `2024-01-01T10:20:30.123Z`（毫秒）
* `2024-01-01T10:20:30.123456Z`（微秒 —— 推荐）

该格式受以下组件支持：

* Python SDK
* TypeScript SDK
* Java 后端
* 前端 UI
* ClickHouse 数据库

**为什么使用带 Z 后缀的 UTC？**

* 避免时区转换问题
* 在各类编程语言中普遍支持
* 明确表示 UTC 时区
* 符合 RFC 3339

### 能否使用 Opik 监控生产环境的 LLM 应用？

可以。Opik 从一开始就是为监控生产应用而设计的。如果你自托管 Opik 平台，我们建议使用
[Kubernetes 部署](self-host/overview.md)方案，以确保 Opik 能够按需扩展。

### Opik Cloud 与开源版 Opik 平台有什么区别？

Opik Cloud 平台是 Opik 的托管版本，免费用户和付费客户均可使用。它包含你在开源版 Opik 中喜爱的
全部功能，并额外提供用户管理、计费与支持，免去了搭建和维护自有 Opik 平台的繁琐工作。

开源版 Opik 产品包含 Trace 与在线评估功能，可用于监控生产环境中的 LLM。它还提供高级评估功能，
包括评估指标和高级实验对比 UI。非技术用户也可以使用 Opik 审阅生产 Trace，或直接从 Opik Playground
运行实验。

## Opik Cloud

### 在哪里可以找到 Opik API 密钥？

向 Opik Cloud 平台记录数据需要使用 Opik API 密钥。你可以在账户设置中，或页面右上角的用户菜单中
找到 API 密钥。

![](../_assets/images/6e4cb7edd840-1a0ba62c5714b0df49fe08e9a848ec049e1b96cc4b2e28b2067c7890ca331548.webp)

> **提示**
>
> 如果你使用的是开源版 Opik 平台，则不会有 Opik API 密钥。你可以在终端中运行
> `opik configure` 来配置 Opik，该命令会提示你输入 Opik 部署信息，并创建所有必需的配置。

### 如何找到我的工作区和项目名称？

你的**工作区名称**和**项目名称**会显示在 Opik UI 中：

**工作区名称：**

* 查看页面顶部面包屑导航
* 它显示为面包屑路径中 "opik" 之后的第一个条目
* 示例：`opik > your-workspace-name > Projects > your-project-name`

**项目名称：**

* 进入项目后，它会作为内容区域的主标题显示
* 它同时也是面包屑导航中的最后一项
* 示例：`opik > your-workspace-name > Projects > your-project-name`

你也可以在左侧边栏的 "Projects" 下查看工作区信息，其中显示了工作区中的项目数量。

### Opik Cloud 有速率限制吗？

有。为确保所有用户都能获得良好体验，我们实施了速率限制。遇到速率限制时，端点会返回状态码 `429`。

所有 REST API 端点对每个用户有一个 `2,000` 请求/分钟的全局速率限制，并额外允许 `100` 个请求的突发量。

此外，对每个用户还有一个 `10,000` 事件/分钟的数据摄取限制。事件是指被 Opik 摄取、存储并持久化的
任何 Trace、Span、反馈分数、数据集条目、实验条目等。

另外，对每个工作区且每个用户还有另一个 `5,000` 事件/分钟的数据摄取限制。

`Get span by id` 端点 `GET /api/v1/private/spans/:id` 对每个用户有 `250` 请求/分钟的速率限制。

最后，用于读取/导出 Trace 和 Span 的搜索与列表端点，限制为每个工作区 `30` 请求/分钟，各自拥有独立的
配额桶：`search_traces` 和 `search_spans`（供 SDK 的 `Opik.search_traces` / `Opik.search_spans` 方法使用），
以及分页的 `GET /traces` 和 `GET /spans` 端点。这是你在规模化导出数据时最可能触发的限制；有关如何保持在
限制内，参见[规模化导出](observability/export_data.md#大规模导出)。

> **注意**
>
> Python SDK 已实现一些逻辑来降低记录速度，以避免在遇到速率限制时丢失数据。你会看到如下消息：
> `OPIK: Ingestion rate limited, retrying in 55 seconds, remaining queue size: 1, ...`。
>
> SDK 还会在读取/搜索端点上自动退避并重试，因此 `Opik.search_traces`、`Opik.search_spans` 和
> `Opik.search_threads` 方法会为你遵守这些限制。如果你使用其他方法，则需要自行实现"退避并重试"策略。

如有关于速率限制的疑问，请通过 [Slack](https://chat.comet.com) 与我们联系。

### Trace 或 Span 的大小是否有限制？

有。Opik 同时限制 `input`/`output` 的单字段大小（较新的 SDK 会在客户端截断过大的 `input`/`output`，
替换为截断标记并记录警告）以及单请求负载大小（超大请求会被拒绝并返回 `413`）。`metadata` 不会被截断，
嵌入的 base64 内容（图片、音频、视频、PDF 或 JSON）会作为附件单独处理。

精确数值与完整行为参见[**大小限制**](tracing/advanced/log_multimodal_traces.md#大小限制)。如果你需要
保留大体积内容 —— 文档、完整检索结果、图片或音频 —— 请将其作为[附件](tracing/advanced/log_multimodal_traces.md)
记录，而不是内联记录。经验法则是：记录 top-K 结果、ID 或摘要，而不是整个结果集或语料库。

## 集成

### Opik 支持哪些集成？

Opik 支持广泛的主流 LLM 框架、模型提供商与工具。你可以在
[集成概览](integrations/overview.md)中找到详细的集成指南。

**模型提供商：**
Anthropic、AWS Bedrock、BytePlus、Cloudflare Workers AI、Cohere、DeepSeek、Fireworks AI、Google
Gemini、Groq、Mistral AI、Novita AI、Ollama、OpenAI（Python 与 JS/TS）、Predibase、Together AI、IBM
WatsonX、xAI Grok

**框架：**
AG2、Agent Spec、Agno、Autogen、CrewAI、DSPy、Haystack、Instructor、LangChain（Python 与 JS/TS）、LangGraph、
LlamaIndex、Mastra、Pydantic AI、Semantic Kernel、Smolagents、Spring AI、Strands Agents、VoltAgent、
OpenAI Agents、Google Agent Development Kit、LiveKit Agents、BeeAI

**评估与测试：**
Ragas

**网关与代理：**
LiteLLM、OpenRouter、AISuite

**无代码工具：**
Dify、Flowise

**OpenTelemetry：**
OpenTelemetry（Python 与 Ruby SDK）

**其他工具：**
Guardrails AI

### 我的编码智能体可以使用 Opik 吗？

可以。Claude Code、Cursor、VS Code Copilot、Codex、opencode 以及任何其他 MCP 客户端，都可以通过
[Opik MCP server](prompt_engineering/mcp-server.md) 读取你的 Trace、为输出打分并运行评估。一条命令即可完成
配置，无需 SDK：

```bash wordWrap
uvx opik mcp configure
```

### 如果 Opik 不支持我偏好的框架或工具怎么办？

如果你在我们的集成列表中没有看到偏好的框架或工具，我们鼓励你：

1. 在 [GitHub 上提交 issue](https://github.com/comet-ml/opik/issues) 请求该集成
2. 在此期间，你可以使用 SDK 的核心记录功能手动记录 LLM 交互 —— 示例参见
   [Trace 文档](tracing/advanced/log_traces.md)

我们会根据社区反馈积极维护并扩展集成支持。

## 故障排查

### 为什么会收到 403 错误？

如果你遇到 403（Forbidden）错误，通常表示认证或授权问题。如果你尚未配置凭证，最简单的入门方式是运行：

```bash wordWrap
opik configure
```

该交互式命令会引导你完成所需配置。

否则，请仔细检查你现有的配置：

对于 Comet 的 Opik Cloud：

* `api_key`（必需）：确认你的 API 密钥正确且有效
* `workspace`（可选）：如果指定了，请确认你有权访问指定的工作区
* `project_name`（可选）：如果指定了，请确保项目名称有效
* `url_override`：应设置为 `https://www.comet.com/opik/api`（这是默认值）

对于自托管 Opik：

* `url_override`（必需）：确认你的基础 URL 指向你的 Opik 实例（例如 `http://your-instance:5173/api`）

你可以在 Opik 配置文件（`~/.opik.config`）中查看当前配置，或检查环境变量（`OPIK_API_KEY`、
`OPIK_WORKSPACE`、`OPIK_URL_OVERRIDE`、`OPIK_PROJECT_NAME`）。有关配置的更多细节，参见
[SDK 配置指南](tracing/advanced/sdk_configuration.md)。

### 为什么会收到 413（"payload too large"）错误？

你的请求超出了 Opik 的摄取[大小限制](tracing/advanced/log_multimodal_traces.md#大小限制) —— 单请求负载上限，
或单个文档过大。这通常意味着某个 Span 或 Trace 记录了非常大的 `input`/`output`，例如内联记录了整个检索结果集
或文档。修复方法：

* 只记录你需要观测的内容 —— top-K 结果、ID 或摘要 —— 而不是完整的结果集或文档。
* 将大体积内容改为[附件](tracing/advanced/log_multimodal_traces.md#大小限制)，而不要内联到 `input`/`output`。
* 升级到最新的 Opik SDK，它会在发送前于客户端截断过大的 `input`/`output` 字段，使单个 Span 和 Trace 保持在
  单字段限制之内。这解决的是超大单个 Span 和 Trace 的问题；非常大的批次（一个请求中包含许多或很大的
  Span/Trace）仍可能被拒绝，因此在这种情况下请减少负载或改用附件。

## 如何诊断 Opik 的问题？

如果你在使用 Opik 时遇到任何问题，例如后端返回 400 或 500 错误，或完全无法连接，我们建议在终端中运行以下命令：

```bash wordWrap
opik healthcheck
```

该命令会分析你的配置与后端连通性，为潜在问题提供有用的线索。

![](../_assets/images/911d1614944e-b45a8ca94ca0cac84d712811711f01e4e1730c2830e283c59d7060336018aa5d.webp)

查看这些部分有助于定位问题来源并给出可能的解决建议。

### 使用 Comet 调试模式（UI/浏览器）

**Comet Debugger Mode** 是 **Opik Web 应用**中的一项隐藏诊断功能，可显示实时技术信息以帮助你排查问题。
在调查连接问题、反馈缺陷或确认部署版本时，该模式尤为有用。

**切换 Comet Debugger Mode：**

在 macOS 上按 `Command + Shift + .`，在 Windows/Linux 上按 `Ctrl + Shift + .`

![Comet Debugger Mode 显示 RTT 与版本信息](../_assets/images/c477bf71e8ec-2e495e318ba4461e72e0d65f9a269acb5e0c40d666813796c868de47b0d268a2.webp)

**它显示的内容：**

* **网络状态**：实时连通性指示器，包含 RTT（往返时间），以秒为单位显示到 Opik 后端服务器的延迟
* **Opik 版本**：你当前运行的 Opik 版本（点击可复制到剪贴板）

这些信息在以下场景中很有帮助：

* 向 Opik 团队反馈问题（附上版本号和 RTT）
* 确认你的 Opik 版本与预期部署一致
* 诊断 UI 与后端之间的连接问题（检查 RTT 以判断延迟问题）
* 排查与 UI 相关的问题或异常行为
* 确认更新或部署成功
* 监控到后端服务器的网络性能与延迟

**工作原理：**

该键盘快捷键可开关调试信息浮层。启用后，UI 中会出现一个小状态栏，显示网络连通状态和版本信息。
该模式在浏览器会话之间保持（存储在本地存储中），因此你只需启用一次，除非再次将其关闭。

> **注意**
>
> 调试模式设置会跨会话保持，并存储在浏览器的本地存储中。再次按下该键盘快捷键即可隐藏调试信息。