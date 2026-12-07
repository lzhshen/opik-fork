> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录 Trace

> **提示**
>
> 如果你刚开始使用 Opik，建议先阅读 [快速开始](../../quickstart.md) 指南，
> 它会引导你完成第一次 LLM 调用的记录。

LLM 应用是复杂的系统，除了调用 LLM API 之外，通常还涉及检索、预处理和后处理步骤。
追踪（Tracing）是一种工具，帮助你理解应用的执行流程，并定位应用中可能导致问题的具体环节。

Opik 的追踪功能不仅能记录应用发起的所有 LLM 调用，还能记录其中涉及的其他任何步骤。

![](../../../_assets/images/8e0cf43cc55c-c7a95461653ea7dfc9e8117d86229ce1b6861ab15df21d832ccf2336fea71e44.webp)

Opik 通过 [Typescript SDK](../../integrations/typescript-sdk.md)、
[Python SDK](https://www.comet.com/docs/opik/python-sdk-reference)、[原生 OpenTelemetry 支持](../../integrations/opentelemetry.md)
以及 [REST API](../../reference/rest-api/overview.md) 支持智能体可观测性。

> **提示**
>
> 建议从其中一个集成开始以便快速上手，你可以在[集成概览](../../integrations/overview.md) 页面
> 找到完整的集成列表。

本指南不涉及如何记录聊天对话，相关内容请参阅
[记录对话](log_chat_conversations.md) 指南。

## 启用智能体可观测性

### 1. 安装 SDK

在向应用添加可观测性之前，需要先安装并配置
Opik SDK。

#### Typescript SDK

```bash wordWrap
npm install opik
```

然后可以在 `.env` 文件中设置 Opik 环境变量：

```bash wordWrap
# Set OPIK_API_KEY and OPIK_WORKSPACE in your .env file
OPIK_API_KEY=your_api_key_here
OPIK_WORKSPACE=your_workspace_name

# Optional if you are using Opik Cloud:
OPIK_URL_OVERRIDE=https://www.comet.com/opik/api
```

#### Python SDK

```bash wordWrap
# Install the SDK
pip install opik
```

接着可以使用 `opik configure` CLI 命令，或从 Jupyter Notebook 中调用
[`opik.configure`](https://www.comet.com/docs/opik/python-sdk-reference/configure.html)
来配置 SDK。

#### OpenTelemetry

你需要为 OpenTelemetry 设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'

# If you are using self-hosted instance:
# export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> Opik 是开源的，可以用 Docker 在本地托管，请参阅[自托管指南](../../self-host/overview.md)开始使用。或者，你也可以在
> [Comet](https://www.comet.com/signup?from=llm) 上创建账号，使用我们的托管平台。

### 2. 使用集成

安装并配置好 Opik SDK 后，就可以开始用它追踪智能体调用了：

#### OpenAI (TS)

如果你使用 OpenAI TypeScript SDK，可以按以下方式集成：

安装 Opik TypeScript SDK：

```bash wordWrap
npm install opik-openai
```

使用环境变量配置 Opik TypeScript SDK：

```bash wordWrap
export OPIK_API_KEY="<your-api-key>" # Only required if you are using the Opik Cloud version
export OPIK_URL_OVERRIDE="https://www.comet.com/opik/api" # Cloud version
# export OPIK_URL_OVERRIDE="http://localhost:5173/api" # Self-hosting
```

用 `trackOpenAI` 函数包装你的 OpenAI 客户端：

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

通过 `trackedOpenAI` 发起的所有 OpenAI 调用现在都会记录到 Opik。

#### OpenAI (Python)

如果你使用 OpenAI Python SDK，可以按以下方式集成：

安装 Opik Python SDK：

```bash wordWrap
pip install opik
```

配置 Opik Python SDK，如果你使用 Opik Cloud，它会提示你输入 API key；
如果使用自托管，则提示输入 Opik 服务器地址：

```bash wordWrap
opik configure
```

用 `track_openai` 函数包装你的 OpenAI 客户端：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Wrap your OpenAI client
openai_client = OpenAI()
openai_client = track_openai(openai_client)
```

通过 `openai_client` 发起的所有 OpenAI 调用现在都会记录到 Opik。

#### AI Vercel SDK

如果你使用 AI Vercel SDK，可以按以下方式集成：

安装 Opik Vercel 集成：

```bash wordWrap
npm install opik-vercel
```

使用环境变量配置 Opik AI Vercel SDK，并设置 Opik API key：

```bash wordWrap
export OPIK_API_KEY="<your-api-key>"
export OPIK_URL_OVERRIDE="https://www.comet.com/opik/api" # Cloud version
# export OPIK_URL_OVERRIDE="http://localhost:5173/api" # Self-hosting
```

用你的 AI SDK 初始化 OpikExporter：

```ts wordWrap
import { openai } from "@ai-sdk/openai";
import { generateText } from "ai";
import { NodeSDK } from "@opentelemetry/sdk-node";
import { getNodeAutoInstrumentations } from "@opentelemetry/auto-instrumentations-node";
import { OpikExporter } from "opik-vercel";

// Set up OpenTelemetry with Opik
const sdk = new NodeSDK({
  traceExporter: new OpikExporter(),
  instrumentations: [getNodeAutoInstrumentations()],
});
sdk.start();

// Your AI SDK calls with telemetry enabled
const result = await generateText({
  model: openai("gpt-4o"),
  prompt: "What is love?",
  experimental_telemetry: { isEnabled: true },
});

console.log(result.text);
```

所有设置了 `experimental_telemetry: { isEnabled: true }` 的 AI SDK 调用现在都会记录到 Opik。

#### ADK

如果你使用 ADK，可以按以下方式集成：

安装 Opik SDK：

```bash wordWrap
pip install opik
```

在终端中运行 `opik configure` 命令配置 Opik SDK：

```bash wordWrap
opik configure
```

用 `OpikTracer` 装饰器包装你的 ADK 智能体：

```python wordWrap
from opik.integrations.adk import OpikTracer, track_adk_agent_recursive

opik_tracer = OpikTracer()

# Define your ADK agent

# Wrap your ADK agent with the OpikTracer
track_adk_agent_recursive(agent, opik_tracer)
```

所有 ADK 智能体调用现在都会记录到 Opik。

#### LangGraph

如果你使用 LangGraph，可以按以下方式集成：

安装 Opik SDK：

```bash wordWrap
pip install opik
```

在终端中运行 `opik configure` 命令配置 Opik SDK：

```bash wordWrap
opik configure
```

用 `OpikTracer` 装饰器包装你的 LangGraph 图：

```python wordWrap
from opik.integrations.langchain import OpikTracer

# Create your LangGraph graph
graph = ...
app = graph.compile(...)

# Wrap your LangGraph graph with the OpikTracer
opik_tracer = OpikTracer(graph=app.get_graph(xray=True))

# Pass the OpikTracer callback to the invoke functions
result = app.invoke({"messages": [HumanMessage(content = "How to use LangGraph ?")]},
              config={"callbacks": [opik_tracer]})
```

所有 LangGraph 调用现在都会记录到 Opik。

#### 函数装饰器

如果你使用 Python 函数装饰器，可以按以下方式集成：

安装 Opik Python SDK：

```bash wordWrap
pip install opik
```

配置 Opik Python SDK：

```bash wordWrap
opik configure
```

用 `@track` 装饰器包装你的函数：

```python wordWrap
from opik import track

@track
def my_function(input: str) -> str:
    return input
```

对 `my_function` 的所有调用现在都会记录到 Opik。这适用于任何函数，
包括嵌套函数，并且大多数集成也支持（只需用 `@track` 装饰器包装任意父函数）。

#### AI Wizard

使用这个预置提示词更快地完成 Opik 集成

<path class="st0" d="M457.43,125.94L244.42,2.96c-6.84-3.95-15.28-3.95-22.12,0L9.3,125.94c-5.75,3.32-9.3,9.46-9.3,16.11v247.99c0,6.65,3.55,12.79,9.3,16.11l213.01,122.98c6.84,3.95,15.28,3.95,22.12,0l213.01-122.98c5.75-3.32,9.3-9.46,9.3-16.11v-247.99c0-6.65-3.55-12.79-9.3-16.11h-.01ZM444.05,151.99l-205.63,356.16c-1.39,2.4-5.06,1.42-5.06-1.36v-233.21c0-4.66-2.49-8.97-6.53-11.31L24.87,145.67c-2.4-1.39-1.42-5.06,1.36-5.06h411.26c5.84,0,9.49,6.33,6.57,11.39h-.01Z" />

Open in Cursor

该预置提示词会引导你完成集成过程、安装 Opik SDK 并对代码进行插桩。它同时支持 Python 和 TypeScript 代码库，
如果你使用其他语言，告诉我们即可获得帮助。

集成完成后，只需运行你的应用，就会在 Opik 仪表盘中看到 Trace。

#### 其他

Opik 拥有 30 多个与最流行框架和库的集成，你可以在[此处](../../integrations/overview.md)找到
完整的集成列表。例如：

* [Dify](../../integrations/dify.md)
* [Agno](../../integrations/agno.md)
* [Ollama](../../integrations/ollama.md)

如果你使用的框架或库不在列表中，仍然可以通过函数装饰器或 Opik 客户端记录 Trace，更多信息请参阅
[记录 Trace](log_traces.md) 指南。

> **提示**
>
> Opik 拥有 40 多个集成，覆盖大多数流行的框架和库。你可以在集成
> [概览页面](../../integrations/overview.md)中找到完整列表。

如果你希望对记录过程有更多控制，可以使用底层 SDK 来记录
Trace 和 Span。

### 3. 分析你的智能体

现在你的智能体已启用可观测性，可以开始在 Opik 中查看和分析
智能体调用了。在 Opik UI 中，你可以查看每次智能体调用、查看
[智能体图](log_agent_graphs.md)，并审阅智能体发起的所有工具调用。

![](../../../_assets/images/ca6fc1490ae8-77c0eeafeb92a3acfd67fa0a810ac824c0391a3184ac5d269d9f18dcca38bfa5.webp)

## 高级用法

### 使用函数装饰器

函数装饰器是为现有应用添加 Opik 记录的绝佳方式。给函数添加
`@track` 装饰器后，Opik 会为该函数调用创建一个 Span，并记录该函数的
输入参数和函数输出。如果检测到被装饰的函数在另一个被装饰的函数内
被调用，我们会为内层函数创建嵌套 Span。

装饰器在 Python 中最流行，我们的 Typescript SDK 也支持：

#### Typescript

TypeScript 从版本 5 开始支持装饰器，但其使用仍不广泛。
Opik typescript SDK 也支持装饰器，但目前仍被视为实验性功能。

```typescript maxLines=100 wordWrap
import { track } from "opik";

class TranslationService {
    @track({ type: "llm" })
    async generateText() {
        // Your LLM call here
        return "Generated text";
    }

    @track({ name: "translate" })
    async translate(text: string) {
        // Your translation logic here
        return `Translated: ${text}`;
    }

    @track({ name: "process", projectName: "translation-service" })
    async process() {
        const text = await this.generateText();
        return this.translate(text);
    }
}
```

#### Python

你可以为应用中的任意函数添加 `@track` 装饰器，不仅能追踪
LLM 调用，还能追踪应用中的其他任何步骤：

```python maxLines=100 wordWrap
import opik
import openai

client = openai.OpenAI()

@opik.track
def retrieve_context(input_text):
    # Your retrieval logic here, here we are just returning a
    # hardcoded list of strings
    context =[
        "What specific information are you looking for?",
        "How can I assist you with your interests today?",
        "Are there any topics you'd like to explore?",
    ]
    return context

@opik.track
def generate_response(input_text, context):
    full_prompt = (
        f" If the user asks a non-specific question, use the context to provide a relevant response.\n"
        f"Context: {', '.join(context)}\n"
        f"User: {input_text}\n"
        f"AI:"
    )

    response = client.chat.completions.create(
        model="gpt-3.5-turbo",
        messages=[{"role": "user", "content": full_prompt}]
    )
    return response.choices[0].message.content

@opik.track(name="my_llm_application")
def llm_chain(input_text):
    context = retrieve_context(input_text)
    response = generate_response(input_text, context)

    return response

# Use the LLM chain
result = llm_chain("Hello, how are you?")
print(result)
```

使用 track 装饰器时，可以通过 `opik_args` 参数或
[`opik_context`](https://www.comet.com/docs/opik/python-sdk-reference/opik_context/index.html)
模块自定义与 Trace 和 Span 关联的数据。例如，当你需要指定对话线程 id、标签
和元数据时，这尤其有用。

**`opik_context module`**

```python title="opik_context module" wordWrap
import opik
from opik import opik_context

@opik.track
def llm_chain(text: str) -> str:
    opik_context.update_current_trace(
        tags=["llm_chatbot"],
        metadata={"version": "1.0", "method": "simple"},
        thread_id="conversation-123",
        feedback_scores=[
            {
                "name": "user_feedback",
                "value": 1
            }
        ],
    )
    opik_context.update_current_span(
        metadata={"model": "gpt-4o"},
    )
    return f"Processed: {text}"
```

**`opik_args parameter`**

```python title="opik_args parameter" wordWrap
import opik

@opik.track
def llm_chain(text: str) -> str:
    # LLM chain code
    # ...
    return f"Processed: {text}"

# Call with opik_args - it won't be passed to the function
result = llm_chain(
    "hello world",
    opik_args={
        "span": {
            "tags": ["llm", "agent"],
            "metadata": {"version": "1.0", "method": "simple"}
        },
        "trace": {
            "thread_id": "conversation-123",
            "tags": ["user-session"],
            "metadata": {"user_id": "user-456"}
        }
    }
)

print(result)
```

> **提示**
>
> 如果在函数调用中指定 opik_args 参数，就可以把该配置
> 传播到嵌套函数。

> **注意**
>
> 通过 `opik_context.update_current_span(output=...)` 或
> `opik_context.update_current_trace(output=...)` 设置的 output 是该 Span 或
> Trace 的最终 output：函数结束时，`@track` 不会把返回值记录到那里。input 的行为
> 不同：通过 `update_current_span(input=...)` 或
> `update_current_trace(input=...)` 设置的 input 会与捕获的函数参数合并。如果希望
> 返回值也保留在 output 中，请将其包含在你设置的 output 中。

### 使用底层 SDK

如果需要对记录过程拥有完全控制，可以使用底层 SDK 记录 Trace 和 Span：

#### Typescript

你可以使用 [`Opik`](../../integrations/typescript-sdk.md) 客户端记录 Trace 和 Span：

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({
    apiUrl: "https://www.comet.com/opik/api",
    apiKey: "your-api-key", // Only required if you are using Opik Cloud
    projectName: "your-project-name",
    workspaceName: "your-workspace-name", // Optional
});

// Log a trace with an LLM span
const trace = client.trace({
    name: `Trace`,
    input: {
        prompt: `Hello!`,
    },
    output: {
        response: `Hello, world!`,
    },
});

const span = trace.span({
    name: `Span`,
    type: "llm",
    input: {
        prompt: `Hello, world!`,
    },
    output: {
        response: `Hello, world!`,
    },
});

// Flush the client to send all traces and spans
await client.flush();
```

> **提示**
>
> 请确保在 `.env` 文件中为 Opik 客户端定义环境变量，
> 配置的更多信息见[此处](sdk_configuration.md)。

#### Python

如果希望对记录到 Opik 的数据拥有完全控制，可以使用
[`Opik`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html) 客户端。

记录 Trace 和 Span 的方式是：先用
[`Opik.trace`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.trace)
创建 Trace，再用
[`Trace.span`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/Trace.html#opik.api_objects.trace.Trace.span)
方法向其中添加 Span：

```python wordWrap
from opik import Opik

client = Opik(project_name="Opik client demo")

# Create a trace
trace = client.trace(
    name="my_trace",
    input={"user_question": "Hello, how are you?"},
    output={"response": "Comment ça va?"}
)

# Add a span
trace.span(
    name="Add prompt template",
    input={"text": "Hello, how are you?", "prompt_template": "Translate the following text to French: {text}"},
    output={"text": "Translate the following text to French: hello, how are you?"}
)

# Add an LLM call
trace.span(
    name="llm_call",
    type="llm",
    input={"prompt": "Translate the following text to French: hello, how are you?"},
    output={"response": "Comment ça va?"}
)

# End the trace
trace.end()
```

> **注意**
>
> 建议在 Trace 和 Span 使用完毕后调用 `trace.end()` 和 `span.end()`，以确保
> 结束时间被正确记录。

Opik 的记录功能面向生产环境设计。为优化
性能，所有记录操作都在后台线程中执行。

如果希望确保程序退出前所有 Trace 都已记录到 Opik，可以使用 `opik.Opik.flush` 方法：

```python wordWrap
from opik import Opik

client = Opik()

# Log some traces
client.flush()
```

### 使用上下文管理器记录 Trace/Span

如果使用底层 SDK，可以用上下文管理器记录 Trace 和 Span。上下文管理器提供了一种简洁且符合 Python 习惯的方式来管理 Trace 和 Span 的生命周期，确保正确的清理和错误处理。

#### Python

Opik 提供两个主要的上下文管理器用于记录：

#### `opik.start_as_current_trace()`

使用该上下文管理器创建并管理 Trace。Trace 表示应用的整体执行流程。

详细 API 参考见 [`opik.start_as_current_trace`](https://www.comet.com/docs/opik/python-sdk-reference/context_manager/start_as_current_trace.html)。

```python wordWrap
import opik

# Basic trace creation
with opik.start_as_current_trace("my-trace", project_name="my-project") as trace:
    # Your application logic here
    trace.input = {"user_query": "What is the weather?"}
    trace.output = {"response": "It's sunny today!"}
    trace.tags = ["weather", "api-call"]
    trace.metadata = {"model": "gpt-4", "temperature": 0.7}
```

**参数：**

* `name` (str)：Trace 的名称
* `input` (Dict\[str, Any], optional)：Trace 的输入数据
* `output` (Dict\[str, Any], optional)：Trace 的输出数据
* `tags` (List\[str], optional)：用于对 Trace 分类的标签
* `metadata` (Dict\[str, Any], optional)：附加元数据
* `project_name` (str, optional)：项目名称（回退顺序为活跃的项目上下文，然后是客户端配置）
* `thread_id` (str, optional)：多线程应用的线程标识符
* `flush` (bool, optional)：是否立即刷新数据（默认：False）

#### `opik.start_as_current_span()`

使用该上下文管理器在 Trace 内创建并管理 Span。Span 表示单个操作或函数调用。

详细 API 参考见 [`opik.start_as_current_span`](https://www.comet.com/docs/opik/python-sdk-reference/context_manager/start_as_current_span.html)。

```python wordWrap
import opik

# Basic span creation
with opik.start_as_current_span("llm-call", type="llm", project_name="my-project") as span:
    # Your LLM call here
    span.input = {"prompt": "Explain quantum computing"}
    span.output = {"response": "Quantum computing is..."}
    span.model = "gpt-4"
    span.provider = "openai"
    span.usage = {
        "prompt_tokens": 10,
        "completion_tokens": 50,
        "total_tokens": 60
    }
```

**参数：**

* `name` (str)：Span 的名称
* `type` (SpanType, optional)：Span 的类型（「general」、「tool」、「llm」、「guardrail」等）
* `input` (Dict\[str, Any], optional)：Span 的输入数据
* `output` (Dict\[str, Any], optional)：Span 的输出数据
* `tags` (List\[str], optional)：用于对 Span 分类的标签
* `metadata` (Dict\[str, Any], optional)：附加元数据
* `project_name` (str, optional)：项目名称
* `model` (str, optional)：LLM Span 的模型名称
* `provider` (str, optional)：LLM Span 的提供方名称
* `flush` (bool, optional)：是否立即刷新数据

#### 嵌套上下文管理器

你可以在 Trace 中嵌套 Span，以构建层级结构：

```python wordWrap
import opik

with opik.start_as_current_trace("chatbot-conversation", project_name="chatbot") as trace:
    trace.input = {"user_message": "Help me with Python"}
    
    # First span: Process user input
    with opik.start_as_current_span("process-input", type="general") as span:
        span.input = {"raw_input": "Help me with Python"}
        span.output = {"processed_input": "Python programming help request"}
    
    # Second span: Generate response
    with opik.start_as_current_span("generate-response", type="llm") as span:
        span.input = {"prompt": "Python programming help request"}
        span.output = {"response": "I'd be happy to help with Python!"}
        span.model = "gpt-4"
        span.provider = "openai"
    
    trace.output = {"final_response": "I'd be happy to help with Python!"}
```

#### 错误处理

上下文管理器会自动处理错误并确保正确清理：

```python wordWrap
import opik

try:
    with opik.start_as_current_trace("risky-operation", project_name="my-project") as trace:
        trace.input = {"data": "important data"}
        # This will raise an exception
        result = 1 / 0
        trace.output = {"result": result}
except ZeroDivisionError:
    # The trace is still properly closed and logged
    print("Error occurred, but trace was logged")
```

#### 动态参数更新

你可以在上下文管理器内部和外部修改 Trace 与 Span 的参数：

```python wordWrap
import opik

# Parameters set outside the context manager
with opik.start_as_current_trace(
    "dynamic-trace",
    input={"initial": "data"},
    tags=["initial-tag"],
    project_name="my-project"
) as trace:
    # Override parameters inside the context manager
    trace.input = {"updated": "data"}
    trace.tags = ["updated-tag", "new-tag"]
    trace.metadata = {"custom": "metadata"}
    
    # The final trace will use the updated values
```

#### Flush 控制

控制数据何时发送到 Opik：

```python wordWrap
import opik

# Immediate flush
with opik.start_as_current_trace("immediate-trace", flush=True) as trace:
    trace.input = {"data": "important"}
    # Data is sent immediately when exiting the context

# Deferred flush (default)
with opik.start_as_current_trace("deferred-trace", flush=False) as trace:
    trace.input = {"data": "less urgent"}
    # Data will be sent asynchronously later or when the program exits
```

#### 最佳实践

1. **使用描述性名称**：为 Trace 和 Span 选择清晰、描述性的名称，说明它们代表什么。

2. **设置合适的类型**：使用正确的 Span 类型（「llm」、「retrieval」、「general」等），以便过滤和分析。

3. **包含相关元数据**：添加对调试和分析有用的元数据，例如模型名称、参数和自定义指标。

4. **妥善处理错误**：让上下文管理器负责清理，但确保应用逻辑正确处理错误。

5. **使用项目组织**：按项目组织 Trace，保持 Opik 仪表盘整洁有序。

6. **考虑性能**：仅在需要数据立即可用时使用 `flush=True`，因为它会触发同步的即时数据上传，从而拖慢应用。

### 记录到指定项目

项目用于按使用场景划分 Opik 与智能体数据。每个项目应与你在开发的应用或 LLM 项目保持一对一关系。项目应贯穿该应用的整个生命周期，从开发、预发布到生产。要在同一项目内区分不同环境的数据，请使用[环境标签](#记录到指定环境)。

默认情况下，Trace 会记录到 `Default Project` 项目。可以通过几种方式更改 Trace 记录的目标项目：

#### Typescript

你可以使用 `OPIK_PROJECT_NAME` 环境变量设置 Trace 要记录到的项目，
或向 `Opik` 客户端传入参数。

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({
    projectName: "my_project",
    // apiKey: "my_api_key",
    // apiUrl: "https://www.comet.com/opik/api",
    // workspaceName: "my_workspace",
});
```

#### Python

你可以使用 `OPIK_PROJECT_NAME` 环境变量设置 Trace
要记录到的项目。

如果使用函数装饰器，可以在装饰器参数中设置项目：

```python wordWrap
@track(project_name="my_project")
def my_function():
    pass
```

如果使用底层 SDK，可以在 `Opik` 客户端构造函数中设置项目：

```python wordWrap
from opik import Opik

client = Opik(project_name="my_project")
```

### 项目名称解析（Python SDK）

项目名称的确定方式取决于是否已存在活跃的项目上下文。

#### 没有活跃的项目上下文时

这适用于**顶层** `@track` 装饰的函数调用、`Opik()` 客户端，或在任何被追踪上下文之外使用的原生集成（例如 `track_openai`、`OpikTracer`）。项目名称按以下顺序解析：

1. **显式的 `project_name` 参数** — 直接传给 `@track(project_name="...")`、`Opik(project_name="...")`、`OpikTracer(project_name="...")`，或诸如 `client.trace(project_name="...")` 的客户端方法
2. **客户端配置** — 来自 `OPIK_PROJECT_NAME` 环境变量或 `~/.opik.config` 文件
3. **默认值** — 回退到 `"Default Project"`（会记录一次警告，提醒你配置项目名称）

第一个运行的 `@track(project_name="...")` 或 `opik.project_context("...")` 调用会为所有嵌套操作建立**活跃项目上下文**。

#### 项目上下文处于活跃状态时

一旦项目上下文建立（由父级 `@track(project_name="...")` 或 `opik.project_context("...")` 建立），**所有嵌套操作都使用该上下文中的项目名称**。这包括：

* 嵌套的 `@track` 装饰函数 — 即使它们传入了不同的 `project_name`，外层上下文仍然优先（会记录警告）
* 原生集成（例如 `OpikTracer`、`track_openai`）— 如果在活跃上下文中初始化，上下文项目会覆盖集成的 `project_name` 参数（会记录警告）
* `Opik()` 客户端方法 — 如果诸如 `client.trace(project_name="...")` 的方法被传入了显式 `project_name`，则显式参数优先；如果省略 `project_name`，则使用上下文项目

这确保单次执行流程中的所有 Trace 和 Span 都记录到同一个项目。

#### `@track` 上下文传播

当顶层函数使用 `@track(project_name="...")` 时，它会为整个调用树设置项目上下文：

```python wordWrap
from opik import track

@track(project_name="my-agent")
def agent(query):
    context = retrieve(query)
    return generate(context)

@track
def retrieve(query):
    # Inherits "my-agent" from the parent context
    ...

@track
def generate(context):
    # Also inherits "my-agent" from the parent context
    ...
```

如果嵌套函数指定了不同的 `project_name`，该值会被忽略，外层项目保持不变：

```python wordWrap
@track(project_name="my-agent")
def agent(query):
    helper(query)  # Still logs to "my-agent", NOT "other-project"

@track(project_name="other-project")
def helper(query):
    # Warning is logged: outer project "my-agent" will be used
    ...
```

#### `opik.project_context()`

`opik.project_context()` 上下文管理器为一个代码块内的所有 Opik 操作设置项目名称 — 包括 `@track` 装饰的函数、原生集成以及 `Opik()` 客户端调用（当未显式传入 `project_name` 时）：

```python wordWrap
import opik

with opik.project_context("customer-support"):
    # @track-decorated functions and native integrations
    # all use "customer-support" as the project name
    my_agent(query)
```

嵌套规则相同：第一个运行的 `project_context` 或 `@track(project_name=...)` 拥有该上下文。内部使用不同项目名称的调用会被忽略（会记录警告）。

> **警告**
>
> 当脚本将 `@track` 追踪与其他 Opik API 调用（例如 `evaluate()`、`get_or_create_dataset()` 或 `Prompt()`）结合使用时，如果项目名称设置不一致，Trace 与 API 对象可能落到不同的项目中。请确保传给 `opik.configure(project_name=...)` 的值（它控制 `@track` Trace 的去向）与每个 API 调用显式传入的 `project_name` 参数一致：
>
> ```python wordWrap
> import opik
>
> opik.configure(project_name="my-project")
>
> dataset = client.get_or_create_dataset(name="my-dataset", project_name="my-project")
>
> evaluation = evaluate(
>     dataset=dataset,
>     task=evaluation_task,
>     project_name="my-project",  # must match opik.configure value above
>     ...
> )
> ```

### 记录到指定环境

环境让你可以为 Trace 打上生命周期阶段的标签 — 例如 `development`、`staging` 或 `production` — 从而在 Opik UI 中对可观测性数据进行分段和过滤。

#### Typescript

#### 设置环境

环境按以下顺序解析：

1. **显式参数** — 直接传给 `client.trace(environment: ...)`
2. **`OPIK_ENVIRONMENT` 环境变量**

使用底层 SDK：

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({ projectName: "my-project" });

const trace = client.trace({
    name: "my_trace",
    input: { question: "Hello" },
    environment: "production",
});

trace.end();
await client.flush();
```

#### Python

#### 设置环境

环境按以下顺序解析：

1. **显式参数** — 直接传给 `@track(environment=...)` 或 `client.trace(environment=...)`
2. **`OPIK_ENVIRONMENT` 环境变量**

使用 `@track` 装饰器：

```python wordWrap
import opik

@opik.track(environment="production")
def my_pipeline(input_text: str) -> str:
    return input_text

my_pipeline("Hello, world!")
```

使用底层 SDK：

```python wordWrap
from opik import Opik

client = Opik(project_name="my_project")

trace = client.trace(
    name="my_trace",
    input={"question": "Hello"},
    environment="production",
)
trace.end()
```

你也可以通过 `OPIK_ENVIRONMENT` 环境变量设置环境，而不必在每次调用时显式传入。

#### 管理环境

你可以以编程方式管理工作区中的命名环境集合，也可以在**工作区** **Configuration** 页面的 **Environments** 标签页中管理。提示词库使用相同的环境来[部署提示词版本](../../prompt_engineering/environments.md)。

#### Typescript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Create a new environment
const env = await client.createEnvironment("production", {
    description: "Live production traffic",
    color: "#FF0000",
});

// List all environments
const envs = await client.getEnvironments();

// Update an environment
await client.updateEnvironment("production", { description: "Updated description" });

// Delete an environment
await client.deleteEnvironment("production");
```

#### Python

```python wordWrap
from opik import Opik

client = Opik()

# Create a new environment
env = client.create_environment(
    name="production",
    description="Live production traffic",
    color="#FF0000",
)

# List all environments
envs = client.get_environments()

# Update an environment
client.update_environment("production", description="Updated description")

# Delete an environment
client.delete_environment("production")
```

#### 按环境过滤

Trace 打上标签后，可以通过 `filter_string` 中的 `environment` 字段以编程方式过滤。它支持 `=`、`!=`、`in` 和 `not_in`：

```python wordWrap
from opik import Opik

client = Opik()

# Only production traces
traces = client.search_traces(
    project_name="my_project",
    filter_string='environment = "production"'
)

# Multiple environments
traces = client.search_traces(
    project_name="my_project",
    filter_string='environment in ("production", "staging")'
)

# Same filtering applies to spans
spans = client.search_spans(
    project_name="my_project",
    filter_string='environment = "production"'
)

# And to conversation threads
threads = client.search_threads(
    project_name="my_project",
    filter_string='environment = "production"'
)

# Combine with other thread filters
active_prod_threads = client.search_threads(
    project_name="my_project",
    filter_string='environment = "production" AND status = "active"'
)
```

### 刷新 Trace 与 Span

此过程是可选的，仅当你运行短生命周期的脚本，或在排查为什么 Trace 和 Span 没有记录到 Opik 时
才需要。

#### Typescript

由于 Typescript SDK 面向生产环境设计，我们会批量收集 Trace
和 Span，并在后台发送到 Opik。

如果你运行的是短生命周期脚本，可以使用 `Opik` 客户端的
`flush` 方法将 Trace 刷新到 Opik。

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();
client.flush();
```

#### Python

由于 Python SDK 面向生产环境设计，我们会批量收集 Trace
和 Span，并在后台发送到 Opik。

如果你运行的是短生命周期脚本，可以使用 `Opik` 客户端的
`flush` 方法将 Trace 刷新到 Opik。

```python maxLines=100 wordWrap
from opik import Opik

client = Opik()
client.flush()
```

使用 `@track` 装饰器时，你也可以将 `flush` 参数设为 `True`，以确保
程序退出前 Trace 已刷新到 Opik。

```python wordWrap
from opik import track

@track(flush=True)
def llm_chain(input_text):
    # LLM chain code
    # ...
    return f"Processed: {input_text}"
```

### 禁用记录过程

#### Typescript

可以使用 `OPIK_TRACK_DISABLE` 环境变量全局禁用记录过程
（也可以在配置文件中设置 `track_disable`，或向 `Opik` 客户端构造函数传入 `trackDisable: true`）。

如果需要更多控制，还可以使用 `setTracingActive` 函数
动态禁用记录过程。

```typescript wordWrap
import {
  isTracingActive,
  setTracingActive,
  resetTracingToConfigDefault,
} from "opik";

// Check the current state of the tracing flag
console.log(isTracingActive());

// Disable the logging process
setTracingActive(false);

// Re-enable the logging process
setTracingActive(true);

// Reset to the value resolved from configuration (OPIK_TRACK_DISABLE / trackDisable)
resetTracingToConfigDefault();
```

禁用追踪后，所有追踪都会关闭 — `track` 装饰器、各集成
以及手动 `client.trace()` 调用都会停止向 Opik 发送数据。

#### Python

可以使用 `OPIK_TRACK_DISABLE` 环境变量全局禁用记录过程。

如果需要更多控制，还可以使用 `set_tracing_active` 函数
动态禁用记录过程。

```python wordWrap
import opik

# Check the current state of the tracing flag
print(opik.is_tracing_active())

# Disable the logging process
opik.set_tracing_active(False)

# re-enable the logging process
print(opik.set_tracing_active(True))
```

## 后续步骤

为智能体完成可观测性配置后，你可以进一步：

* [记录聊天对话](log_chat_conversations.md)
* [记录用户反馈](annotate_traces.md)
* [设置在线评估指标](../../production/online-evaluation/rules.md)