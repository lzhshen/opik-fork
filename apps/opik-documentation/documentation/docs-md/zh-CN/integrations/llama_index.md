> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 LlamaIndex

> 从这里开始，将 Opik 集成到基于 LlamaIndex 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[LlamaIndex](https://github.com/run-llama/llama_index) 是一个灵活的数据框架，用于构建 LLM 应用：

LlamaIndex 是一个"数据框架"，帮助你构建 LLM 应用。它提供以下工具：

* 提供数据连接器，用于摄取你已有的数据源与数据格式（API、PDF、文档、SQL 等）。
* 提供组织数据的方式（索引、图），使这些数据可以方便地供 LLM 使用。
* 提供针对数据的高级检索/查询接口：输入任意 LLM 提示词，返回检索到的上下文与知识增强后的输出。
* 可与外层应用框架轻松集成（例如 LangChain、Flask、Docker、ChatGPT 等）。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=llamaindex\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需注册账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=llamaindex\&utm_campaign=opik)即可获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要将 Opik 集成与 LlamaIndex 配合使用，你需要同时安装 `opik` 与 `llama_index` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik llama-index llama-index-agent-openai llama-index-llms-openai llama-index-callbacks-opik
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)，包括：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管、Cloud 与企业版**部署方式
* **配置文件**与环境变量

### 配置 LlamaIndex

要使用 LlamaIndex，你需要配置 LLM 提供商的 API key。本示例使用 OpenAI。你可以在[这些页面中查找或创建 API key](https://platform.openai.com/settings/organization/api-keys)：

可以将它们设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 使用 Opik 集成

要将 Opik 集成与 LLamaIndex 配合使用，可以使用 LlamaIndex 包中的 `set_global_handler` 函数设置全局 tracer：

```python wordWrap
from llama_index.core import global_handler, set_global_handler

set_global_handler("opik")
opik_callback_handler = global_handler
```

集成配置完成后，所有 LlamaIndex 运行都会被追踪并记录到 Opik。

你也可以直接配置回调处理器以获得更多控制：

```python wordWrap
from llama_index.core import Settings
from llama_index.core.callbacks import CallbackManager
from opik.integrations.llama_index import LlamaIndexCallbackHandler

# Basic setup
opik_callback = LlamaIndexCallbackHandler()

# Or with optional parameters
opik_callback = LlamaIndexCallbackHandler(
    project_name="my-llamaindex-project",  # Set custom project name
    skip_index_construction_trace=True     # Skip tracking index construction
)

Settings.callback_manager = CallbackManager([opik_callback])
```

当你只想追踪查询操作而不追踪索引构建阶段时（尤其是面对大型文档集或预先构建好的索引），`skip_index_construction_trace` 参数会很有用。

## 示例

为展示该集成，我们将创建一个查询引擎，使用 Paul Graham 的文章作为数据源。

**第一步：**
配置 Opik 集成：

```python wordWrap
import os
from llama_index.core import global_handler, set_global_handler

# Set project name for better organization
os.environ["OPIK_PROJECT_NAME"] = "llamaindex-integration-demo"

set_global_handler("opik")
opik_callback_handler = global_handler
```

**第二步：**
下载示例数据：

```python wordWrap
import os
import requests

# Create directory if it doesn't exist
os.makedirs('./data/paul_graham/', exist_ok=True)

# Download the file using requests
url = 'https://raw.githubusercontent.com/run-llama/llama_index/main/docs/examples/data/paul_graham/paul_graham_essay.txt'
response = requests.get(url)
with open('./data/paul_graham/paul_graham_essay.txt', 'wb') as f:
    f.write(response.content)
```

**第三步：**

配置 OpenAI API key：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

**第四步：**

现在可以加载数据、创建索引与查询引擎：

```python wordWrap
from llama_index.core import VectorStoreIndex, SimpleDirectoryReader

documents = SimpleDirectoryReader("./data/paul_graham").load_data()
index = VectorStoreIndex.from_documents(documents)
query_engine = index.as_query_engine()

response = query_engine.query("What did the author do growing up?")
print(response)
```

由于已配置与 Opik 的集成，所有 trace 都会记录到 Opik 平台：

![](../../_assets/images/71a657c4ed99-4776cfda85dce7e93d9548506e9dc31bc7ccc982225f14437c299543de170b11.webp)

## 与 @track 装饰器配合使用

LlamaIndex 集成可与 Opik 的 `@track` 装饰器无缝配合。当在被追踪的函数内调用 LlamaIndex 操作时，LlamaIndex 的 trace 会自动作为子 Span 挂到你现有的 trace 上。

```python wordWrap
import opik
from llama_index.core import global_handler, set_global_handler
from llama_index.llms.openai import OpenAI
from llama_index.core.llms import ChatMessage

# Configure Opik integration
set_global_handler("opik")
opik_callback_handler = global_handler

@opik.track()
def my_llm_application(user_query: str):
    """Process user query with LlamaIndex"""
    llm = OpenAI(model="gpt-3.5-turbo")
    messages = [
        ChatMessage(role="system", content="You are a helpful assistant."),
        ChatMessage(role="user", content=user_query),
    ]
    
    response = llm.chat(messages)
    return response.message.content

# Call the tracked function
result = my_llm_application("What is the capital of France?")
print(result)
```

在此示例中，Opik 会为 `my_llm_application` 函数创建一条 trace，所有 LlamaIndex 操作（如 LLM 对话调用）都会作为嵌套 Span 出现在该 trace 中，让你完整了解应用的执行过程。

## 手动创建 Trace

你也可以使用 `opik.start_as_current_trace()` 手动创建 trace，并将 LlamaIndex 操作嵌套其中：

```python wordWrap
import opik
from llama_index.core import global_handler, set_global_handler
from llama_index.llms.openai import OpenAI
from llama_index.core.llms import ChatMessage

# Configure Opik integration
set_global_handler("opik")
opik_callback_handler = global_handler

# Create a manual trace
with opik.start_as_current_trace(name="user_query_processing"):
    llm = OpenAI(model="gpt-3.5-turbo")
    messages = [
        ChatMessage(role="user", content="Explain quantum computing in simple terms"),
    ]
    
    response = llm.chat(messages)
    print(response.message.content)
```

当你希望对 trace 命名有更多控制、并想把多个 LlamaIndex 操作归入同一条 trace 时，这种方法很有用。

## 追踪 LlamaIndex 工作流

LlamaIndex 工作流是面向 LLM 应用的多步骤处理流水线。要在 Opik 中追踪工作流执行，可以手动为工作流步骤添加装饰器，并用 `opik.start_as_current_span()` 包裹工作流执行。

### 基础工作流追踪

你可以使用 `@opik.track()` 装饰工作流步骤，并使用 `opik.start_as_current_span()` 追踪工作流执行：

```python wordWrap
import opik
from llama_index.core.workflow import Workflow, StartEvent, StopEvent, step, Event
from llama_index.core import Settings
from llama_index.core.callbacks import CallbackManager
from llama_index.core import global_handler, set_global_handler

# Configure Opik integration for LLM calls within steps
set_global_handler("opik")

class QueryEvent(Event):
    """Event for passing query through workflow."""
    query: str

class MyRAGWorkflow(Workflow):
    """Simple RAG workflow with tracked steps."""
    
    @step
    @opik.track()
    async def retrieve_context(self, ev: StartEvent) -> QueryEvent:
        """Retrieve relevant context for the query."""
        query = ev.get("query", "")
        # Your retrieval logic here
        context = f"Context for: {query}"
        return QueryEvent(query=f"{context} | {query}")
    
    @step
    @opik.track()
    async def generate_response(self, ev: QueryEvent) -> StopEvent:
        """Generate final response using the context."""
        # Your generation logic here
        result = f"Response based on: {ev.query}"
        return StopEvent(result=result)

# Create workflow instance
workflow = MyRAGWorkflow()

# Use start_as_current_span to track workflow execution
with opik.start_as_current_span(
    name="rag_workflow_execution",
    input={"query": "What are the key features?"},
    project_name="llama-index-workflows"
) as span:
    result = await workflow.run(query="What are the key features?")
    span.update(output={"result": result})
    
print(result)
opik.flush_tracker()  # Ensure all traces are sent
```

在此示例中：

* 每个工作流步骤都用 `@opik.track()` 装饰，以创建 Span
* `@step` 装饰器放在 `@opik.track()` 之前，以确保 LlamaIndex 能正确发现工作流步骤
* `opik.start_as_current_span()` 追踪整体工作流执行
* 步骤内的 LLM 调用通过全局 Opik 处理器自动追踪
* 所有工作流步骤都作为嵌套 Span 出现在工作流 trace 中

> **提示**
>
> 如果你确定该工作流是顶层调用，只想创建 trace 而不需要额外的 Span，可以使用 `opik.start_as_current_trace()` 代替 `opik.start_as_current_span()`。不过 `start_as_current_span()` 更灵活，在独立与嵌套场景中都能工作。

### 最佳实践

1. **为所有工作流步骤添加装饰器**：用 `@opik.track()` 将每个步骤捕获为 Span
2. **装饰器顺序很重要**：把 `@step` 放在 `@opik.track()` 之前，这样 LlamaIndex 的工作流引擎才能正确发现并执行步骤
3. **使用 `opik.start_as_current_span()`** 包裹工作流执行——它在独立与嵌套场景中都能工作
4. **配置全局处理器**，以自动追踪步骤内的 LLM 调用
5. **使用有描述性的名称**命名 Span，便于调试
6. **始终在末尾调用 `opik.flush_tracker()`**，确保所有 trace 都已发送
7. **在 Span 更新中包含输入/输出**，便于调试

## 流式响应中的 Token 用量

使用 OpenAI 模型的流式对话响应时（例如 `llm.stream_chat()`），你需要通过配置 `stream_options` 参数显式启用 token 用量追踪：

```python wordWrap
from llama_index.llms.openai import OpenAI
from llama_index.core.llms import ChatMessage
from llama_index.core import global_handler, set_global_handler

# Configure Opik integration
set_global_handler("opik")

# Configure OpenAI LLM with stream_options to include usage information
llm = OpenAI(
    model="gpt-3.5-turbo",
    additional_kwargs={
        "stream_options": {"include_usage": True}
    }
)

messages = [
    ChatMessage(role="user", content="Tell me a short joke")
]

# Token usage will now be tracked in streaming responses
response = llm.stream_chat(messages)
for chunk in response:
    print(chunk.delta, end="", flush=True)
```

> **注意**
>
> 如果不设置 `stream_options={'include_usage': True}`，OpenAI 模型的流式响应不会在 Opik trace 中包含 token 用量信息。这是 OpenAI 流式 API 的要求。

## 成本追踪

Opik 的 LlamaIndex 集成会自动追踪 LlamaIndex 应用中所用全部受支持 LLM 模型的 token 用量与成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* token 用量详情
* 按模型定价计算的单次请求成本
* trace 总成本

> **提示**
>
> 在[受支持模型](../tracing/advanced/cost_tracking.md)页面查看完整的受支持模型与提供商列表。