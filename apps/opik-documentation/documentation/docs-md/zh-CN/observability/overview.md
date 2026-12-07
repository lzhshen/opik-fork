> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 可观测性概览

> **提示**
>
> 如果想直接看代码，请前往[入门指南](getting-started.md)，在五分钟内添加追踪。

LLM 应用远不止一次 API 调用。一个典型的智能体包含检索步骤、工具调用、提示词组装、多次 LLM 调用和后处理 —— 它们以某种在运行时不可见的方式串联在一起。出问题时，你需要确切看到每一步发生了什么。

Opik 让你完整洞察智能体处理的每一个请求。每次 LLM 调用、每次工具调用、每个检索步骤都会被记录为一个 Trace，你可以检查、搜索和分析。

![](../../_assets/images/dad70b59ebd5-b304b7f0390ec526378e9a16d118215cc697b451ca640014b9a4b7141155a6ff.webp)

## 为什么用 Opik 做可观测性

没有可观测性，调试 LLM 应用就只能靠猜。你只看到最终输出，却不知道模型为何产生幻觉、哪一步检索返回了无关上下文，或延迟在哪里飙升。

使用 Opik，你可以：

* **查看每个请求的完整执行路径** —— 从用户输入，经工具调用和 LLM 生成，到最终响应
* **快速定位生产问题根因** —— 按状态、延迟、成本或自定义标签过滤和搜索 Trace，几秒内找到问题
* **持续追踪成本与延迟** —— 监控跨模型和提供商的 token 用量与花费
* **捕获多轮对话** —— 把相关 Trace 归组为线程，理解交互如何跨轮演进
* **闭环反馈** —— 为 Trace 附加人工或自动评分，并用它们驱动评估

## 可以采集的内容

[Trace 与 Span](../tracing/concepts.md)

每一步的完整执行树，包含输入、输出、时间信息和元数据

[对话](../tracing/advanced/log_chat_conversations.md)

把相关 Trace 归组为连贯会话的多轮线程

[成本追踪](../tracing/advanced/cost_tracking.md)

按模型、提供商和 Trace 拆分的 token 用量与花费

[媒体与附件](../tracing/advanced/log_multimodal_traces.md)

与 Trace 一同记录的图片、音频、视频和文件

[用户反馈](../tracing/advanced/annotate_traces.md)

附加到单个 Trace 上的定性或定量评分

[智能体图](../tracing/advanced/log_agent_graphs.md)

展示智能体各步骤如何连接的可视化执行图

## 工作原理

### 连接你的项目

在智能体所在目录运行 `opik connect`，把项目与 Opik 配对：

```bash wordWrap
opik connect --project <YOUR_PROJECT_NAME>
```

### 为代码添加埋点

最快的添加追踪方式是使用 [opik-skills](https://github.com/comet-ml/opik-skills) —— 安装该 skill，让编码智能体完成剩余工作：

```bash wordWrap
uvx opik mcp configure
```

它会安装 Opik skill 并连接 Opik MCP server，需要 [`uv`](https://docs.astral.sh/uv/)。

然后让你的编码智能体执行：

```
Instrument my agent with Opik using the /opik-instrument command.
```

这适用于 Claude Code、Cursor、Codex、OpenCode 及其他编码智能体。你也可以用 SDK 手动添加埋点：

**`Python`**

```python title="Python" wordWrap
import opik

@opik.track
def my_agent(user_message):
    context = retrieve_context(user_message)
    response = call_llm(user_message, context)
    return response
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { track } from "opik";

const myAgent = track(
  { name: "my-agent" },
  async (userMessage: string) => {
    const context = await retrieveContext(userMessage);
    return await callLlm(userMessage, context);
  }
);
```

### 在仪表盘中查看 Trace

每个请求都会生成一个 Trace，包含详细的 Span 级信息。你可以检查完整执行树，查看每一步的输入和输出，并按耗时、成本、状态或标签过滤。

![](../../_assets/images/d8b0bab75788-traces_page_for_quickstart.png)

### 分析与改进

用 Trace 调试失败、定位慢步骤并持续跟踪质量。附加反馈分数、对数据集运行评估，并使用 Opik 的 AI 助手 [Ollie](debug_agents.md) 自动协助定位根因。

## 集成

Opik 对 Python、TypeScript 和 OpenTelemetry 中的 30+ 框架提供一等支持 —— 无需改变应用构建方式即可开始采集 Trace。

[LangChain](../integrations/langchain.md)

[LlamaIndex](../integrations/llama_index.md)

[Anthropic](../integrations/anthropic.md)

[AWS Bedrock](../integrations/bedrock.md)

[Google Gemini](../integrations/gemini.md)

[CrewAI](../integrations/crewai.md)

**[查看全部集成 →](../integrations/overview.md)**

## 后续步骤

* [入门指南](getting-started.md) —— 几分钟内为智能体添加可观测性
* [核心概念](../tracing/concepts.md) —— 了解 Trace、Span、线程和反馈分数
* [使用 Ollie 调试智能体](debug_agents.md) —— 使用 AI 辅助的根因分析
* [成本追踪](../tracing/advanced/cost_tracking.md) —— 监控 token 用量与花费
* [MCP server](../prompt_engineering/mcp-server.md) —— 在 AI 编码助手中读取这些 Trace，无需离开编辑器