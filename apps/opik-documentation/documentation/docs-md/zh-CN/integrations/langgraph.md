> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# LangGraph 与 Opik 的可观测性

> 从这里开始将 Opik 集成到你的基于 LangGraph 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

Opik 与 LangGraph 无缝集成，让你可以轻松记录并追踪基于 LangGraph 的应用。通过使用 `OpikTracer` 回调，你可以在开发与生产环境中自动捕获 LangGraph 图执行的详细信息。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=langgraph\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=langgraph\&utm_campaign=opik)并获取你的 API 密钥。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

## 开始使用

### 安装

要在 LangGraph 中使用 [`OpikTracer`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html)，你需要安装 `opik` 与 `langgraph` 这两个包。你可以使用 pip 安装它们：

```bash wordWrap
pip install opik langgraph langchain
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs 企业版**设置
* **配置文件**与环境变量

## 在 LangGraph 中使用 Opik

Opik 提供两种方式追踪 LangGraph 应用。我们推荐使用 `track_langgraph` 函数以获得更简洁的体验，但如果你需要更多控制，也可以直接使用 `OpikTracer` 回调。

### 方式 1：使用 `track_langgraph`（推荐）

追踪 LangGraph 应用最简单的方式是使用 [`track_langgraph`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/track_langgraph.html) 函数。该函数会一次性包装你编译好的图，之后所有调用都会被自动追踪，无需再传入回调：

```python wordWrap
from typing import List, Annotated
from pydantic import BaseModel
from opik.integrations.langchain import OpikTracer, track_langgraph
from langchain_core.messages import HumanMessage
from langgraph.graph import StateGraph, START, END
from langgraph.graph.message import add_messages

# create your LangGraph graph
class State(BaseModel):
    messages: Annotated[list, add_messages]

def chatbot(state):
    # Typically your LLM calls would be done here
    return {"messages": "Hello, how can I help you today?"}

graph = StateGraph(State)
graph.add_node("chatbot", chatbot)
graph.add_edge(START, "chatbot")
graph.add_edge("chatbot", END)
app = graph.compile()

# Create OpikTracer and track the graph once - no need to pass callbacks anymore!
# The graph visualization is automatically extracted by track_langgraph
opik_tracer = OpikTracer(
    tags=["production"],
    metadata={"version": "1.0"}
)
app = track_langgraph(app, opik_tracer)

# Now all invocations are automatically tracked
for s in app.stream({"messages": [HumanMessage(content = "How to use LangGraph ?")]}):
    print(s)

# No callbacks needed here either!
result = app.invoke({"messages": [HumanMessage(content = "How to use LangGraph ?")]})
```

这与其他 Opik 集成（如 OpenAI、Anthropic 等）的用法类似：只需包装一次客户端或对象，之后正常使用即可。

### 方式 2：使用 `OpikTracer` 回调

如果你需要更细粒度的控制，或希望针对不同调用使用不同的 tracer，可以直接使用 [`OpikTracer`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html) 回调：

```python wordWrap
from typing import List, Annotated
from pydantic import BaseModel
from opik.integrations.langchain import OpikTracer
from langchain_core.messages import HumanMessage
from langgraph.graph import StateGraph, START, END
from langgraph.graph.message import add_messages

# create your LangGraph graph
class State(BaseModel):
    messages: Annotated[list, add_messages]

def chatbot(state):
    # Typically your LLM calls would be done here
    return {"messages": "Hello, how can I help you today?"}

graph = StateGraph(State)
graph.add_node("chatbot", chatbot)
graph.add_edge(START, "chatbot")
graph.add_edge("chatbot", END)
app = graph.compile()

# Create the OpikTracer
opik_tracer = OpikTracer()

# Pass the OpikTracer callback to each invocation
for s in app.stream({"messages": [HumanMessage(content = "How to use LangGraph ?")]},
                      config={"callbacks": [opik_tracer]}):
    print(s)

result = app.invoke({"messages": [HumanMessage(content = "How to use LangGraph ?")]},
                      config={"callbacks": [opik_tracer]})
```

### 在 UI 中查看 Trace

使用任一方法启用追踪后，你将开始在 Opik UI 中看到 Trace：

![](../../_assets/images/370550a90737-58dfba81ba4e6ac60276ede33633712a3466ff97fb5c620dd32ddc3dc93cdcf2.webp)

## 实战示例：分类工作流

我们来演练一个真实示例：使用 LangGraph 与 Opik 构建分类工作流。该示例演示如何创建一个带条件路由的图并追踪其执行。

### 搭建环境

首先，让我们安装必要的依赖来搭建环境：

```python wordWrap
import opik

# Configure Opik
opik.configure(use_local=False)
```

### 创建 LangGraph 工作流

我们将创建一个包含 3 个节点、演示条件路由的 LangGraph 工作流：

```python wordWrap
from langgraph.graph import StateGraph, END
from typing import TypedDict, Optional

# Define the graph state
class GraphState(TypedDict):
    question: Optional[str] = None
    classification: Optional[str] = None
    response: Optional[str] = None

# Create the node functions
def classify(question: str) -> str:
    return "greeting" if question.startswith("Hello") else "search"

def classify_input_node(state):
    question = state.get("question", "").strip()
    classification = classify(question)
    return {"classification": classification}

def handle_greeting_node(state):
    return {"response": "Hello! How can I help you today?"}

def handle_search_node(state):
    question = state.get("question", "").strip()
    search_result = f"Search result for '{question}'"
    return {"response": search_result}

# Create the workflow
workflow = StateGraph(GraphState)
workflow.add_node("classify_input", classify_input_node)
workflow.add_node("handle_greeting", handle_greeting_node)
workflow.add_node("handle_search", handle_search_node)

# Add conditional routing
def decide_next_node(state):
    return (
        "handle_greeting"
        if state.get("classification") == "greeting"
        else "handle_search"
    )

workflow.add_conditional_edges(
    "classify_input",
    decide_next_node,
    {"handle_greeting": "handle_greeting", "handle_search": "handle_search"},
)

workflow.set_entry_point("classify_input")
workflow.add_edge("handle_greeting", END)
workflow.add_edge("handle_search", END)

app = workflow.compile()
```

### 启用 Opik 追踪执行

现在使用 `track_langgraph` 在启用 Opik 追踪的情况下执行该工作流：

```python wordWrap
from opik.integrations.langchain import OpikTracer, track_langgraph

# Create OpikTracer and track the graph once
# The graph visualization is automatically extracted by track_langgraph
opik_tracer = OpikTracer(
    project_name="classification-workflow"
)
app = track_langgraph(app, opik_tracer)

# Execute the workflow - no callbacks needed!
inputs = {"question": "Hello, how are you?"}
result = app.invoke(inputs)
print(result)

# Test with a different input - still tracked automatically
inputs = {"question": "What is machine learning?"}
result = app.invoke(inputs)
print(result)
```

现在图执行会记录在 Opik 平台上，并可在 UI 中查看。Trace 会展示流经图的完整执行路径，包括分类决策以及所选中的响应路径。

## 与 Opik 追踪上下文的兼容性

LangGraph 追踪与 Opik 的追踪上下文无缝集成，允许你在图的节点内调用由 `@track` 装饰的函数（以及大多数其他 Opik 原生集成），并自动将它们挂接到 Trace 树上。

### 同步执行（invoke）

对于使用 `invoke()` 的同步图执行，一切开箱即用。你可以从 LangGraph 节点中访问当前的 Span/Trace，并在其中调用被追踪的函数：

```python wordWrap
from opik import track, opik_context
from opik.integrations.langchain import OpikTracer, track_langgraph
from langgraph.graph import StateGraph, START, END

@track
def process_data(value: int) -> int:
    """Custom tracked function that will be attached to the trace tree."""
    return value * 2

def my_node(state):
    current_trace_data = opik_context.get_current_trace_data()
    current_span_data = opik_context.get_current_span_data()  # will return the span for `my_node`, created by OpikTracer

    # This tracked function call will automatically be part of the trace tree
    result = process_data(state["value"])
    return {"value": result}

# Build and execute graph
graph = StateGraph(dict)
graph.add_node("processor", my_node)
graph.add_edge(START, "processor")
graph.add_edge("processor", END)

app = graph.compile()
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

# Synchronous execution - tracked functions work automatically
result = app.invoke({"value": 21})
```

### 异步执行（ainvoke）

对于使用 `ainvoke()` 的异步图执行，情况相同。`OpikTracer` 会设置 `run_inline = True`，因此 LangChain 在调用任务中运行其回调，节点代码会继承追踪上下文，与 `invoke()` 下完全一致。被 `@track` 装饰的函数会嵌套在该节点的 Span 之下，`opik_context.get_current_span_data()` 会返回该 Span。

```python wordWrap
from opik import track, opik_context
from opik.integrations.langchain import OpikTracer, track_langgraph
from langgraph.graph import StateGraph, START, END

@track
def process_data(value: int) -> int:
    """Custom tracked function that will be attached to the trace tree."""
    return value * 2

async def my_async_node(state):
    current_trace_data = opik_context.get_current_trace_data()
    current_span_data = opik_context.get_current_span_data()  # will return the span for `my_async_node`, created by OpikTracer

    # This tracked function call will automatically be part of the trace tree
    result = process_data(state["value"])
    return {"value": result}

# Build and execute graph
graph = StateGraph(dict)
graph.add_node("processor", my_async_node)
graph.add_edge(START, "processor")
graph.add_edge("processor", END)

app = graph.compile()
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

# Asynchronous execution - tracked functions work automatically
result = await app.ainvoke({"value": 21})
```

#### 显式的 Trace 上下文传递（可选）

在针对 [#3175](https://github.com/comet-ml/opik/issues/3175) 的修复之前的 SDK 版本中，`run_inline` 保持默认值 `False`。此时 LangChain 在异步执行时会在副本上下文中运行 tracer 回调，节点代码无法看到 Trace。节点代码必须借助 `extract_current_langgraph_span_data` 辅助函数和分布式请求头显式传递 Trace 上下文。该辅助函数仍然可用，并为保持兼容性而保留。在修复前的 SDK 上，`OpikTracer.run_inline` 为 `False`；在修复后的版本上为 `True`。

```python wordWrap
from opik import track
from opik.integrations.langchain import OpikTracer, track_langgraph, extract_current_langgraph_span_data
from langgraph.graph import StateGraph, START, END

@track
def process_data(value: int) -> int:
    """Custom tracked function, attached to the trace tree via distributed trace headers."""
    return value * 2

async def my_async_node(state, config):
    # Extract current span data from LangGraph config; None when OpikTracer is not configured
    span_data = extract_current_langgraph_span_data(config)
    headers = span_data.get_distributed_trace_headers() if span_data is not None else None

    # Pass distributed trace headers explicitly to the tracked function
    result = process_data(
        state["value"],
        opik_distributed_trace_headers=headers,  # the track decorator adds this parameter to every decorated function
    )
    return {"value": result}

# Build and execute graph
graph = StateGraph(dict)
graph.add_node("processor", my_async_node)
graph.add_edge(START, "processor")
graph.add_edge("processor", END)

app = graph.compile()
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

# Asynchronous execution with explicit trace context propagation
result = await app.ainvoke({"value": 21})
```

使用 `opik.start_as_current_span` 上下文管理器代替 `@track` 装饰器的等效写法：

```python wordWrap
import opik
from opik.integrations.langchain import OpikTracer, track_langgraph, extract_current_langgraph_span_data
from langgraph.graph import StateGraph, START, END

async def my_async_node(state, config):
    span_data = extract_current_langgraph_span_data(config)
    headers = span_data.get_distributed_trace_headers() if span_data is not None else None

    # Use context manager with distributed headers
    with opik.start_as_current_span(
        name="custom_operation",
        input={"input": state["value"]},
        opik_distributed_trace_headers=headers,
    ) as span_data:
        # Your custom logic here
        result = state["value"] * 2
        span_data.output = {"output": result}
    
    return {"value": result}

# Build and execute graph
graph = StateGraph(dict)
graph.add_node("processor", my_async_node)
graph.add_edge(START, "processor")
graph.add_edge("processor", END)

app = graph.compile()
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

result = await app.ainvoke({"value": 21})
```

## 记录线程

当你使用 [LangGraph 持久化](https://langchain-ai.github.io/langgraph/concepts/persistence/#threads)进行多轮对话时，Opik 会将 LangGraph 的 thread_id 用作 Opik 的 thread_id。示例如下：

```python wordWrap
import sqlite3
from langgraph.checkpoint.sqlite import SqliteSaver
from typing import Annotated
from pydantic import BaseModel
from opik.integrations.langchain import OpikTracer, track_langgraph
from langchain_core.messages import HumanMessage
from langgraph.graph import StateGraph, START, END
from langgraph.graph.message import add_messages
from langchain.chat_models import init_chat_model

llm = init_chat_model("openai:gpt-4.1")


# create your LangGraph graph
class State(BaseModel):
    messages: Annotated[list, add_messages]


def chatbot(state):
    # Typically your LLM calls would be done here
    return {"messages": [llm.invoke(state.messages)]}


graph = StateGraph(State)
graph.add_node("chatbot", chatbot)
graph.add_edge(START, "chatbot")
graph.add_edge("chatbot", END)

# Create a new SqliteSaver instance
# Note: check_same_thread=False is OK as the implementation uses a lock
# to ensure thread safety.
conn = sqlite3.connect("checkpoints.sqlite", check_same_thread=False)
memory = SqliteSaver(conn)

app = graph.compile(checkpointer=memory)

# Create the OpikTracer and track the graph
opik_tracer = OpikTracer()
app = track_langgraph(app, opik_tracer)

thread_id = "e424a45e-7763-443a-94ae-434b39b67b72"
config = {"configurable": {"thread_id": thread_id}}

# Initialize the state
state = State(**app.get_state(config).values) or State(messages=[])
print("STATE", state)

# Add the user message
state.messages.append(HumanMessage(content="Hello, my name is Bob, how are you doing ?"))
# state.messages.append(HumanMessage(content="What is my name ?"))

result = app.invoke(state, config=config)

print("Result", result)
```

## 更新已记录的 Trace

你可以使用 [`OpikTracer.created_traces`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html#opik.integrations.langchain.OpikTracer.created_traces) 方法访问 OpikTracer 回调收集到的 Trace ID：

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()

# Calling LangGraph stream or invoke functions

traces = opik_tracer.created_traces()
print([trace.id for trace in traces])
```

随后可将它们与 [`Opik.log_traces_feedback_scores`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.log_traces_feedback_scores) 方法配合使用，以更新已记录的 Trace。

## 高级用法

`OpikTracer` 对象有一个 `flush` 方法，可用于确保在脚本退出前所有 Trace 都已记录到 Opik 平台。该方法会返回：要么所有 Trace 都已记录完成，要么超时时间已到，以先发生者为准。

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()
opik_tracer.flush()
```