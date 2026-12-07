> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Observability 入门

Opik 让你可以轻松地为现有 LLM 应用添加可观测性。最快的方式是让编码智能体来完成 —— 在 Claude Code、Cursor、Codex 或其他任意编码智能体中安装 Opik skill，它就会为你的代码添加埋点。如果你更希望留在 Opik 内，可以使用 Opik Connect，让 [Ollie](../ollie.md) 从仪表盘为你配置 Trace。你也可以用 SDK 手动添加 Trace。

## 为代码添加可观测性

### AI 编码智能体

添加可观测性最快的方式是在编码智能体中安装 Opik skill，让它为你的代码添加埋点。该 skill 兼容 Claude Code、Codex、Cursor、OpenCode 以及任何其他支持 skill 的智能体。

### 安装 Opik skill

```bash wordWrap
uvx opik mcp configure
```

它会安装 Opik skill 并连接 Opik MCP 服务器。需要 [`uv`](https://docs.astral.sh/uv/)。

### 运行集成

请编码智能体为你的代码添加埋点：

```
Instrument my agent with Opik using the /opik-instrument command.
```

智能体会读取你的代码，选择合适的 Opik 集成，并添加 Trace。

### Opik Connect

Opik Connect 会把本地仓库链接到 Opik，使 [Ollie](../ollie.md) —— Opik 内置的 AI 编码助手 —— 能够检查你的代码并从仪表盘添加 Trace，无需在本地设置智能体。

### 安装 Opik

```bash wordWrap
pip install opik
```

### 设置环境变量

### Opik Cloud

```bash wordWrap
export OPIK_API_KEY="<YOUR_API_KEY>"
export OPIK_WORKSPACE="<YOUR_WORKSPACE>"
```

你可以在 [Opik 仪表盘](https://www.comet.com/opik)中找到 API key 和工作区名称。

### 自托管

```bash wordWrap
export OPIK_URL_OVERRIDE="http://localhost:5173/api"
```

如果你的 Opik 实例地址与默认值不同，请替换该 URL。

### 连接你的仓库

在希望 Ollie 工作的仓库中运行以下命令：

```bash wordWrap
opik connect --project "<YOUR_PROJECT_NAME>"
```

这会在 Opik 与你的机器之间建立本地连接，使 Ollie 能够检查你的代码并帮助添加 Trace。

连接完成后，打开 Opik，Ollie 会帮助你为代码添加埋点并配置 Trace。更多细节见 [Ollie 文档](../ollie.md)。

### 手动集成

Opik 与 Python 和 TypeScript 中所有主流智能体框架都有集成，并且原生支持 OpenTelemetry：

[LangChain](../integrations/langchain.md)

[LlamaIndex](../integrations/llama_index.md)

[Anthropic](../integrations/anthropic.md)

[AWS Bedrock](../integrations/bedrock.md)

[Google Gemini](../integrations/gemini.md)

[CrewAI](../integrations/crewai.md)

**[查看全部 30+ 集成 →](../integrations/overview.md)**
如果你的框架不在列表中，可以使用 `@track` 装饰器（Python）或 `track` 包装函数（TypeScript）手动为代码添加埋点：
**`Python`**

```python title="Python" wordWrap
import opik

opik.configure()

@opik.track
def my_llm_call(user_message):
    # Your LLM call here
    response = call_llm(user_message)
    return response

@opik.track(name="my-agent")
def my_agent(user_message):
    context = retrieve_context(user_message)
    response = my_llm_call(user_message)
    return response
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { track } from "opik";

const myLlmCall = track(
  { name: "my_llm_call" },
  async (userMessage: string) => {
    // Your LLM call here
    const response = await callLlm(userMessage);
    return response;
  }
);

const myAgent = track(
  { name: "my-agent" },
  async (userMessage: string) => {
    const context = await retrieveContext(userMessage);
    const response = await myLlmCall(userMessage);
    return response;
  }
);
```

## 查看 Trace

运行应用后，Trace 会出现在 Opik 仪表盘中。每个 Trace 都会记录一次请求的完整执行路径，包括所有嵌套的 Span、输入、输出以及耗时信息。

![Opik Trace 页面，展示 Trace 详情、Span 树、输出和反馈分数](../../_assets/images/dad70b59ebd5-b304b7f0390ec526378e9a16d118215cc697b451ca640014b9a4b7141155a6ff.webp)

你可以使用 [Ollie](../ollie.md) 分析 Trace、找出智能体行为中的问题，并获得可执行的改进建议。如果希望在自己的编辑器中完成同样的工作，可以把 AI 编码助手连接到 [Opik MCP 服务器](../prompt_engineering/mcp-server.md) —— 它直接读取这些 Trace，因此你可以在正在工作的地方询问它们。

## 后续步骤

* [核心概念](../tracing/concepts.md) —— 了解 Trace、Span、线程和反馈分数
* [记录 Trace](../tracing/advanced/log_traces.md) —— 关于自定义记录内容的深入指南
* [成本跟踪](../tracing/advanced/cost_tracking.md) —— 监控 token 用量与花费
* [MCP 服务器](../prompt_engineering/mcp-server.md) —— 在编辑器中向编码助手询问这些 Trace