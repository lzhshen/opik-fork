> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Claude Code

> 借助 Claude Code 原生 OpenTelemetry 导出，把 Claude Code 会话记录到 Opik，并为 Claude Code 提供 Opik skills 与 MCP 工具。

Opik 通过两种方式与 [Claude Code](https://claude.ai/code) 配合：

* **Skills 与 MCP 工具：** Opik skills 与 Opik MCP server 工具让 Claude Code
  为你的应用埋点、读取并给 trace 打分、运行评估，并解释 Opik
  工作区中的失败原因。
* **Tracing：** Claude Code 的原生 OpenTelemetry 导出会把每个会话作为 trace 发送到 Opik，
  因此你可以查看开发者提了什么、模型答了什么、运行了哪些工具，以及每一轮的消耗。

两者相互独立，你可以只用其中一个，也可以同时使用。

> **想在审查会话之外降低 Claude Code 的开销？**
>
> Opik 展示的是**Claude Code 做了什么**。如果你的问题是**token 花在了哪里、如何少花一些**，
> 那属于 [Cost Intelligence](../cost_intelligence/overview.md)：每一次 Claude
> Code API 调用都在链路上被捕获，并按系统提示词、工具 schema、MCP server、
> skills、记忆与用户输入归因，且可按用户与仓库拆分，配合策略控制通常可
> 削减 15% 到 30% 的开销。离开本机的只有计数与元数据，绝不包含内容。Claude Code
> 是 Cost Intelligence 的首要智能体。

## Opik skills 与 MCP 工具

Opik skills 与 [Opik MCP server](../prompt_engineering/mcp-server.md) 工具让 Claude Code 在你的 Opik
工作区中工作。它们不会把 Claude Code 会话记录到 Opik。要做到这一点，请使用
[OpenTelemetry 导出](#opentelemetry-tracing)。

### 安装

为用户执行安装的编码智能体应先运行 `uvx opik-mcp@latest --help`，
并遵循其中的步骤。

#### Opik Cloud（推荐）

安装 [Opik 插件](https://github.com/comet-ml/opik-mcp)。它会安装 Opik skills
并注册托管的 MCP server。在 Claude Code 内：

```
/plugin install opik --marketplace comet-ml/opik-mcp
```

在 2.1.275 之前的 Claude Code 上，改为运行以下两条命令：

```
/plugin marketplace add comet-ml/opik-mcp
/plugin install opik@opik
```

启动新会话，然后从 `/mcp` → **Authenticate** 登录。登录会在
浏览器中打开，无需设置 API key。`/mcp` 会把该 server 显示为 `plugin:opik:opik-cloud`。

#### Enterprise 部署

专用或自托管的 Comet 部署可以在自己的地址上运行托管 MCP server。
Opik 插件只连接 Opik Cloud，因此请改为注册你部署的 server。

在终端中运行以下命令。它会检查你的部署是否运行托管 server，
若运行则使用它。它还会安装 Opik skills。该命令需要
[uv](https://docs.astral.sh/uv/)。

```bash
uvx opik@latest mcp configure --ai-client claude-code --deployment self-hosted \
  --url https://<company>.comet-hosted.com
```

要手动注册托管 server，请使用你打开 Comet 的地址，后接
`/opik/api/v1/mcp`：

```bash
claude mcp add --transport http opik-mcp https://<company>.comet-hosted.com/opik/api/v1/mcp
```

启动新会话，然后从 `/mcp` → **Authenticate** 登录。无需设置 API key。
如果 server 返回 `404 Not Found`，说明你的部署未运行托管 server。请改用
本地 server，并把 API key 放进 `OPIK_API_KEY`：

```bash
claude mcp add --scope user opik-mcp \
  --env COMET_URL_OVERRIDE=https://<company>.comet-hosted.com \
  --env OPIK_WORKSPACE=<workspace> \
  --env OPIK_API_KEY="$OPIK_API_KEY" \
  -- uvx opik-mcp
```

把 `OPIK_WORKSPACE` 设为你 Opik URL 中 `/opik/` 之后的部分。更多选项请参阅
[自托管与专用部署](../prompt_engineering/mcp-server/advanced-setup.md#自托管和专用部署)。

如果你同时安装了 Opik 插件，请在 `/mcp` 中禁用 `plugin:opik:opik-cloud`。

#### 自托管实例

开源版 Opik 没有托管 MCP server，且 Opik 插件只连接 Opik Cloud。
Claude Code 会在你的机器上通过 `uvx opik-mcp` 运行 MCP server。

在终端中运行以下命令。它会查找运行在 localhost 上的 Opik，或
`~/.opik.config` 中的 Opik，注册 MCP server 并安装 Opik skills。该命令需要
[uv](https://docs.astral.sh/uv/)。

```bash
uvx opik@latest mcp configure
```

要手动注册 server：

```bash
claude mcp add --scope user opik-mcp --env OPIK_URL=http://localhost:5173/api -- uvx opik-mcp
```

若 Opik 运行在服务器上，请设置 `OPIK_URL=https://<host>/api`。仅当你的
部署使用认证时才添加 `OPIK_API_KEY`。开源版 Opik 只有一个工作区，因此无需设置
`OPIK_WORKSPACE`。

添加 server 后请启动新会话。如果你同时安装了 Opik 插件，请在 `/mcp` 中禁用
`plugin:opik:opik-cloud`。

### Skills

Claude Code 会选择符合你请求的 skill。使用 Opik 插件时，这些 skill 以
`opik:<skill>` 形式加载，例如 `opik:opik-instrument`。

| Skill              | 作用                                                                                                                   |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------ |
| `opik`             | Opik SDK 参考：tracing、span 类型、框架集成、线程与提示词库。                       |
| `opik-instrument`  | 为现有应用添加 Opik tracing，并确认 Opik 中收到真实 trace。                                           |
| `opik-diagnose`    | 找出需要关注的 trace：Diagnostics 问题、错误、失败的工具调用、延迟与偏低的在线评估分数。 |
| `opik-explain`     | 定位某个 trace 中失败的根因，或跨 trace 模式的根因。                                                   |
| `opik-evaluate`    | 构建 LLM 评估，对应用运行，并返回带分数的 Opik 实验。                                  |
| `opik-compare`     | 在 Opik 测试套件上以基线对比候选版本，显示哪些用例退化、哪些被修复。                   |
| `opik-test`        | 把失败的 trace 转成测试套件中的回归用例。                                                                  |
| `opik-verify`      | 依据明确的发布策略，判定候选版本是发布还是搁置。                                                       |
| `opik-online-eval` | 创建对生产 trace 打分的在线评估规则。                                                               |
| `opik-optimize`    | 用 Opik Agent Optimizer 改进提示词，并把胜出版本保存为新的提示词版本。                                  |
| `opik-annotate`    | 搭建人工审查：带自定义标注视图的标注队列。                                                        |

### MCP 工具

MCP server 为 Claude Code 提供五个工具。Claude Code 会自行调用，你无需手动调用。

| 工具         | Claude Code 用它做什么                                                                                    |
| ------------ | ---------------------------------------------------------------------------------------------------------------- |
| `read`       | 按 id、名称或 `opik://` URI 获取单个实体。                                                                    |
| `list`       | 列出实体，支持过滤、排序与时间窗口。                                                         |
| `write`      | 记录 trace 与 span、添加分数与评论、保存提示词版本，以及管理测试套件与实验。 |
| `schema`     | 获取写操作所需的精确 payload 结构。                                                              |
| `read_skill` | 按需加载某个 Opik skill。                                                                          |

完整操作列表请参阅 [MCP 工具参考](../prompt_engineering/mcp-server/tools.md)。

### 更新插件

Claude Code 不会自行更新插件。请运行 `/plugin marketplace update opik`，然后
`/plugin update opik@opik`，或在 `/plugin` 中为 marketplace 开启自动更新。

## OpenTelemetry tracing

Claude Code 可以发出 OTel **metrics**、**events**，以及（beta 中）**trace spans**。Opik 只摄取
trace span。

> **警告**
>
> 若未设置 `CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1`，Claude Code 只发送 metrics 与 events，
> Opik 中不会出现任何内容。提示词、工具 I/O 与助手输出**默认被脱敏**；本节中的
> 开关会解除脱敏。把助手输出放到 span 上还需要详细追踪
> beta，该 beta 可用于 Claude Agent SDK 和非交互式 `claude -p` 运行，但在交互式会话中
> 受限。

在启动 Claude Code 之前设置这些变量（示例为 Opik Cloud；请把 endpoint 换成你部署对应的值，
见 [Opik OpenTelemetry 概览](opentelemetry.md)）：

```bash wordWrap
# 1. Enable telemetry and trace-span emission
export CLAUDE_CODE_ENABLE_TELEMETRY=1
export CLAUDE_CODE_ENHANCED_TELEMETRY_BETA=1

# 2. Export traces to Opik
export OTEL_TRACES_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'

# 3. Un-redact prompt and tool input/output
export OTEL_LOG_USER_PROMPTS=1
export OTEL_LOG_TOOL_DETAILS=1
export OTEL_LOG_TOOL_CONTENT=1

# 4. Assistant output on spans (detailed-tracing beta, non-interactive only)
export ENABLE_BETA_TRACING_DETAILED=1
export BETA_TRACING_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
```

Span 以 `claude_code.interaction` 形式到达（每个提示词一个），并带有嵌套的 `claude_code.llm_request`
与 `claude_code.tool` span。Opik 会把它们的内容映射到 trace 与 span 的输入/输出，
并根据模型与 token 属性计算开销。

完整的变量参考、endpoint 模式与验证步骤，请参阅
[Claude Agent SDK 与 Claude Code OpenTelemetry](claude-agent-sdk.md)。

### 验证

1. 运行一个使用工具的简短 Claude Code 回合，例如「列出此目录中的文件」。
2. 在 Opik 中打开你设为 `projectName` 的项目。
3. 确认 trace 带有内容：trace 名为 `claude_code.interaction`，其输入为
   你的提示词，模型的响应在 `claude_code.llm_request` span 上（含模型、
   token 与开销）。trace 级输出保持为空。工具调用以 `claude_code.tool`
   span 出现，带有各自的输入与结果。

## 来源参考

* [opik-mcp：Opik MCP server 与 Claude Code 的 Opik 插件](https://github.com/comet-ml/opik-mcp)
* [Claude Code 监控（官方）](https://code.claude.com/docs/en/monitoring-usage)
* [Opik OpenTelemetry 概览](opentelemetry.md)