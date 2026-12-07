> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 快速上手

本指南帮助你通过现有 Agent 接入 Opik 平台。目标是让你记录第一批 Trace，并开始在 Opik
中追踪提示词与 Agent 配置。

![Opik 的 traces 页面，显示包含 Span 树、输出与反馈分数的 Trace 详情](../_assets/images/dad70b59ebd5-b304b7f0390ec526378e9a16d118215cc697b451ca640014b9a4b7141155a6ff.webp)

## 前置条件

开始之前，你需要先确定使用 Opik 的方式：

* **Opik Cloud**：在 [comet.com/opik](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=quickstart\&utm_campaign=opik) 创建免费账号
* **自托管**：按照[自托管指南](self-host/overview.md)在本地或 Kubernetes 上部署 Opik

## 记录你的第一批 LLM 调用

Opik 可以轻松接入你现有的 LLM 应用。选择与你的技术栈匹配的标签页，按三个步骤记录第一批 Trace：

### Python SDK

如果你使用 Python 函数装饰器，可以这样接入：

安装 Opik Python SDK：

```bash wordWrap
pip install opik
```

配置 Opik Python SDK：

```bash wordWrap
opik configure
```

用 `@track` 装饰器包裹你的函数：

```python wordWrap
from opik import track

@track
def my_function(input: str) -> str:
    return input
```

现在，对 `my_function` 的所有调用都会被记录到 Opik。这适用于任意函数，
包括嵌套函数，并且大多数集成也支持此方式（只需用 `@track` 装饰器包裹任一父级函数）。

### TypeScript SDK

如果你想用 TypeScript SDK 直接记录 Trace：

安装 Opik TypeScript SDK：

```bash wordWrap
npm install opik
```

运行交互式 CLI 工具来配置 Opik TypeScript SDK：

```bash wordWrap
npx opik-ts configure
```

该工具会检测你的项目配置、安装所需依赖，并帮助你配置环境变量。

使用 Opik 客户端记录一条 Trace：

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const trace = client.trace({
  name: "My LLM Application",
  input: { prompt: "What is the capital of France?" },
  output: { response: "The capital of France is Paris." },
});

trace.end();
await client.flush();
```

现在，所有 Trace 都会被记录到 Opik。你也可以在 Trace 中记录 Span，以获得更细粒度的可观测性。

### OpenAI (Python)

如果你使用 OpenAI Python SDK，可以这样接入：

安装 Opik Python SDK：

```bash wordWrap
pip install opik
```

配置 Opik Python SDK，若使用 Opik Cloud 会提示你输入 API key，若使用自托管则会
提示你输入 Opik 服务器地址：

```bash wordWrap
opik configure
```

用 `track_openai` 函数包裹你的 OpenAI 客户端：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Wrap your OpenAI client
client = OpenAI()
client = track_openai(client)

# Use the client as normal
completion = client.chat.completions.create(
    model="gpt-4o",
    messages=[
        {"role": "user", "content": "Hello, how are you?",
        },
    ],
)
print(completion.choices[0].message.content)
```

现在，通过 `client` 发起的所有 OpenAI 调用都会被记录到 Opik。你可以将其与
`@track` 装饰器结合使用，以记录 Agent 每一步的 Trace。

### OpenAI (TS)

如果你使用 OpenAI TypeScript SDK，可以这样接入：

安装 Opik TypeScript SDK：

```bash wordWrap
npm install opik-openai
```

运行交互式 CLI 工具来配置 Opik TypeScript SDK：

```bash wordWrap
npx opik-ts configure
```

该工具会检测你的项目配置、安装所需依赖，并帮助你配置环境变量。

用 `trackOpenAI` 函数包裹你的 OpenAI 客户端：

```typescript wordWrap
import OpenAI from "openai";
import { trackOpenAI } from "opik-openai";

// Initialize the original OpenAI client
const openai = new OpenAI({
  apiKey: process.env.OPENAI_API_KEY,
});

// Wrap the client with Opik tracking
const trackedOpenAI = trackOpenAI(openai);

// Use the tracked client just like the original
const completion = await trackedOpenAI.chat.completions.create({
  model: "gpt-4",
  messages: [{ role: "user", content: "Hello, how can you help me today?" }],
});
console.log(completion.choices[0].message.content);

// Ensure all traces are sent before your app terminates
await trackedOpenAI.flush();
```

现在，通过 `trackedOpenAI` 发起的所有 OpenAI 调用都会被记录到 Opik。

### LangGraph

如果你使用 LangGraph，可以这样接入：

安装 Opik SDK：

```bash wordWrap
pip install opik
```

在终端运行 `opik configure` 命令来配置 Opik SDK：

```bash wordWrap
opik configure
```

用 `track_langgraph` 追踪你的 LangGraph 图：

```python wordWrap
from opik.integrations.langchain import OpikTracer, track_langgraph

# Create your LangGraph graph
graph = ...
app = graph.compile(...)

# Create OpikTracer and track the graph once
# The graph visualization is automatically extracted by track_langgraph
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

# Now all invocations are automatically tracked!
result = app.invoke({"messages": [HumanMessage(content = "How to use LangGraph ?")]})
```

现在，所有 LangGraph 调用都会被记录到 Opik。无需在每次调用时传递回调！

### AI 集成

如果你已经在使用编码智能体（Claude Code、Codex、Cursor、OpenCode 等），可以让它借助 Opik skills
为你的应用自动接入埋点。

### 安装 Opik skill

```bash wordWrap
uvx opik mcp configure
```

该命令会安装 Opik skills 并连接 Opik MCP 服务器。它需要 [`uv`](https://docs.astral.sh/uv/)。

### 运行集成

安装完 skill 后，你可以使用以下提示词接入 Opik：

```
Instrument my agent with Opik using the /opik-instrument command.
```

### 所有集成

Opik 与主流框架和模型提供商有 **30+ 集成**：

[LangChain](integrations/langchain.md)

[LlamaIndex](integrations/llama_index.md)

[Anthropic](integrations/anthropic.md)

[AWS Bedrock](integrations/bedrock.md)

[Google Gemini](integrations/gemini.md)

[CrewAI](integrations/crewai.md)

**[查看全部 30+ 集成 →](integrations/overview.md)**

## 分析你的 Trace

运行应用之后，你将开始在 Opik 中看到这些 Trace，并可以使用 Ollie 分析它们并改进你的 Agent。

如果没有看到 Trace 出现，请在 [Slack](https://chat.comet.com) 上联系我们，或在
[GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue，我们会协助你排查。

> **提示**
>
> **如果你使用 AI 编码助手开发，推荐这样做。** 将你的助手（Claude Code、
> Codex、Cursor 等）连接到 Opik，它就能在聊天中读取这些 Trace、为输出打分并运行评估，
> 让你在已经工作的地方保持可观测性。一条命令
> `uvx opik mcp configure` 即可同时安装 MCP 服务器和 Opik skills，无需 SDK；
> 参见 [MCP 服务器](prompt_engineering/mcp-server.md)。

## 下一步

现在你已经记录了第一批 Trace，接下来可以探索：

1. [Agent 可观测性深入指南](tracing/advanced/log_traces.md)：了解如何自定义记录到 Opik 的数据，
   以及如何记录对话。
2. [Opik 实验](evaluation/concepts.md)：Opik 允许你自动化 LLM 应用的评估流程，
   从而无需再逐条人工审阅每个 LLM 响应。
3. [Opik 的评估指标](evaluation/metrics/overview.md)：Opik 提供一套评估
   指标（幻觉、答案相关性、上下文召回率等），可用于为你的
   LLM 响应打分。
4. [Opik 的 MCP 服务器](prompt_engineering/mcp-server.md)：将你的 AI 编码助手连接到 Opik，使其无需离开编辑器即可读取 Trace、
   记录分数并运行评估。