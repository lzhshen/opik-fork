> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 LangChain（Python）

> 从这里开始将 Opik 集成到基于 LangChain 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都归属于项目。创建数据集和运行实验时请确保指定 `project_name`，以便它们关联到正确的项目。

Opik 与 LangChain 无缝集成，让你可以轻松记录并追踪基于 LangChain 的应用。通过使用 `OpikTracer` 回调，你可以自动捕获 LangChain 运行的详细信息，包括每一步的输入、输出、元数据和成本跟踪。

## 主要特性

* **自动成本跟踪**，支持主流 LLM 提供商（OpenAI、Anthropic、Google AI、AWS Bedrock 等）
* **完全兼容** `@opik.track` 装饰器，支持混合追踪方式
* **线程支持**，通过 `thread_id` 参数支持对话类应用
* **分布式追踪**，支持多服务应用
* **兼容 LangGraph**，支持复杂的基于图的工作流
* **评估与测试**，支持对 LLM 应用进行自动化测试

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=langchain\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=langchain\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要在 LangChain 中使用 `OpikTracer`，需要同时安装 `opik` 和 `langchain` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik langchain langchain_openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细的配置说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 / Cloud / Enterprise** 部署方式
* **配置文件**与环境变量

## 使用 OpikTracer

下面是一个在 LangChain 链中使用 `OpikTracer` 回调的基础示例：

```python wordWrap
from langchain_openai import ChatOpenAI
from langchain_core.prompts import ChatPromptTemplate
from opik.integrations.langchain import OpikTracer

# Initialize the tracer
opik_tracer = OpikTracer(project_name="langchain-examples")

llm = ChatOpenAI(model="gpt-4o", temperature=0)
prompt = ChatPromptTemplate.from_messages([
    ("human", "Translate the following text to French: {text}")
])
chain = prompt | llm

result = chain.invoke(
    {"text": "Hello, how are you?"},
    config={"callbacks": [opik_tracer]}
)
print(result.content)
```

`OpikTracer` 会自动将运行及其详细信息记录到 Opik，包括输入提示词、输出以及链中每一步的元数据。

关于参数的详细信息，请参阅 [OpikTracer SDK 参考](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html)。

## 追踪智能体

使用 `create_agent`（LangChain v1 及更高版本）构建的智能体也以同样的方式追踪。在调用智能体时，将 `OpikTracer` 传入 `callbacks` 配置即可：

```python wordWrap
from langchain.agents import create_agent
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer(project_name="langchain-examples")

def get_weather(city: str) -> str:
    """Get weather for a given city."""
    return f"It's always sunny in {city}!"

agent = create_agent(
    model="openai:gpt-4o",
    tools=[get_weather],
    system_prompt="You are a helpful assistant",
)

result = agent.invoke(
    {"messages": [{"role": "user", "content": "What is the weather in San Francisco?"}]},
    config={"callbacks": [opik_tracer]},
)
print(result["messages"][-1].content)
```

Opik 会将智能体运行记录为单个 Trace，并为每次模型调用和工具调用创建嵌套 Span。

## 实战示例：带评估的 Text-to-SQL

我们通过一个真实示例演示如何结合 LangChain 与 Opik 完成 text-to-SQL 查询生成任务。该示例展示了如何创建合成数据集、构建 LangChain 链，并评估你的应用。

### 搭建环境

首先，我们安装所需的依赖：

```python wordWrap
import os
import getpass
import opik
from opik.integrations.openai import track_openai
from openai import OpenAI

# Configure Opik
opik.configure(use_local=False)
os.environ["OPIK_PROJECT_NAME"] = "langchain-integration-demo"

# Set up API keys
if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

### 创建合成数据集

我们为 text-to-SQL 任务创建一个由问题组成的合成数据集：

```python wordWrap
import json
from langchain_community.utilities import SQLDatabase

# Download and set up the Chinook database
import requests

url = "https://github.com/lerocha/chinook-database/raw/master/ChinookDatabase/DataSources/Chinook_Sqlite.sqlite"
filename = "./data/chinook/Chinook_Sqlite.sqlite"

folder = os.path.dirname(filename)
if not os.path.exists(folder):
    os.makedirs(folder)

if not os.path.exists(filename):
    response = requests.get(url)
    with open(filename, "wb") as file:
        file.write(response.content)
    print("Chinook database downloaded")

db = SQLDatabase.from_uri(f"sqlite:///{filename}")

# Create synthetic questions using OpenAI
client = OpenAI()
openai_client = track_openai(client)

prompt = """
Create 20 different example questions a user might ask based on the Chinook Database.
These questions should be complex and require the model to think. They should include complex joins and window functions to answer.
Return the response as a json object with a "result" key and an array of strings with the question.
"""

completion = openai_client.chat.completions.create(
    model="gpt-3.5-turbo",
    messages=[{"role": "user", "content": prompt}]
)

synthetic_questions = json.loads(completion.choices[0].message.content)["result"]

# Create dataset in Opik
opik_client = opik.Opik()
dataset = opik_client.get_or_create_dataset(name="synthetic_questions", project_name="my-project")
dataset.insert([{"question": question} for question in synthetic_questions])
```

### 构建 LangChain 链

现在为 SQL 查询生成创建一个 LangChain 链：

```python wordWrap
from langchain.chains import create_sql_query_chain
from langchain_openai import ChatOpenAI
from opik.integrations.langchain import OpikTracer

# Create the LangChain chain with OpikTracer
opik_tracer = OpikTracer(tags=["sql_generation"])

llm = ChatOpenAI(model="gpt-3.5-turbo", temperature=0)
chain = create_sql_query_chain(llm, db).with_config({"callbacks": [opik_tracer]})

# Test the chain
response = chain.invoke({"question": "How many employees are there?"})
print(response)
```

### 评估应用

我们创建一个自定义评估指标并测试应用：

```python wordWrap
import opik
from opik import track
from opik.evaluation import evaluate
from opik.evaluation.metrics import base_metric, score_result
from typing import Any

opik.configure(project_name="my-project")

class ValidSQLQuery(base_metric.BaseMetric):
    def __init__(self, name: str, db: Any):
        self.name = name
        self.db = db

    def score(self, output: str, **ignored_kwargs: Any):
        try:
            db.run(output)
            return score_result.ScoreResult(
                name=self.name, value=1, reason="Query ran successfully"
            )
        except Exception as e:
            return score_result.ScoreResult(name=self.name, value=0, reason=str(e))

# Set up evaluation
valid_sql_query = ValidSQLQuery(name="valid_sql_query", db=db)
dataset = opik_client.get_dataset("synthetic_questions")

@track()
def llm_chain(input: str) -> str:
    response = chain.invoke({"question": input})
    return response

def evaluation_task(item):
    response = llm_chain(item["question"])
    return {"output": response}

# Run evaluation
res = evaluate(
    experiment_name="SQL question answering",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[valid_sql_query],
    nb_samples=20,
    project_name="my-project",
)
```

评估结果会上传到 Opik 平台，并可在 UI 中查看。

![](../../_assets/images/206016649b4f-61d5ef97c1acbd585e26488f59fb0c7062c87c420e8512b2dc5b46c942235274.webp)

## 成本跟踪

`OpikTracer` 会自动跟踪 LangChain 应用中所使用受支持 LLM 模型的 token 用量和成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* token 用量详情
* 基于模型定价的每次请求成本
* Trace 总成本

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持的模型与提供商的完整列表。

要在流式场景中跟踪成本，请确保设置 `stream_usage=True`：

```python wordWrap
from langchain_openai import ChatOpenAI
from opik.integrations.langchain import OpikTracer

llm = ChatOpenAI(
    model="gpt-4o",
    streaming=True,
    stream_usage=True,  # Required for cost tracking with streaming
)

opik_tracer = OpikTracer()

for chunk in llm.stream("Hello", config={"callbacks": [opik_tracer]}):
    print(chunk.content, end="")
```

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持的模型与提供商的完整列表。

### 使用代理（LiteLLM 等）

当 LangChain 的 `ChatOpenAI` 指向一个 OpenAI 兼容代理（例如 LiteLLM 网关）时，成本跟踪可能在两方面失效：每个 LLM Span 上记录的提供商默认为代理的主机名，Opik 无法识别，因此也无法定价；同时代理已经计算好的成本也不会被捕获。

**覆盖提供商。** 向 `OpikTracer` 传入 `provider`，让后端能够为该调用定价。它接受字符串或 `opik.LLMProvider`：

```python wordWrap
from opik.integrations.langchain import OpikTracer

# Record "bedrock" as the provider on every LLM span
opik_tracer = OpikTracer(provider="bedrock")
```

如果单个链或图混用了多个提供商，可以传入一个为每次运行返回提供商的函数。它会收到一个上下文，其中包含从该次运行解析出的模型名称，因此路由通常只需一行。返回 `None` 即可回退到自动检测的提供商：

```python wordWrap
def resolve_provider(context):
    if "anthropic" in (context.model or ""):
        return "bedrock"
    return None  # fall back to auto-detection

opik_tracer = OpikTracer(provider=resolve_provider)
```

`context.model` 已由 Opik 规范化，因此这种路由不依赖代理的响应结构。对于高级场景，原始 LangChain run 字典也可通过 `context.run` 获取。

**透传提供商上报的成本。** 某些代理会在响应头中返回请求的准确成本。`OpikTracer` 会自动捕获并记录到 Span 上，其优先级高于 Opik 自身的估算。LiteLLM 的 `x-litellm-response-cost` 响应头开箱即支持。

为了让 LangChain 将这些响应头暴露给 Opik，创建聊天模型时请设置 `include_response_headers=True`：

```python wordWrap
from langchain_openai import ChatOpenAI
from opik.integrations.langchain import OpikTracer

llm = ChatOpenAI(
    model="my-model",
    base_url="https://my-litellm-proxy.example.com",
    api_key="<proxy API key>",
    include_response_headers=True,  # required for the proxy to surface the cost header
)

opik_tracer = OpikTracer(provider="bedrock")
llm.invoke("Hello", config={"callbacks": [opik_tracer]})
```

## 设置标签与元数据

你可以自定义 `OpikTracer` 回调，以添加额外的元数据、日志选项和对话线程：

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer(
    tags=["langchain", "production"],
    metadata={"use-case": "customer-support", "version": "1.0"},
    thread_id="conversation-123",  # For conversational applications
    project_name="my-langchain-project"
)
```

## 访问已记录的 Trace

你可以使用 [`created_traces`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html) 方法访问 `OpikTracer` 回调收集的 Trace：

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()

# Calling Langchain object
traces = opik_tracer.created_traces()
print([trace.id for trace in traces])
```

`created_traces` 方法返回的 Trace 是 [`Trace`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/Trace.html#opik.api_objects.trace.Trace) 类的实例，你可以用它更新 Trace 的元数据、反馈分数和标签。

### 访问已记录 Trace 的内容

要访问已记录 Trace 的内容，需要使用 [`Opik.get_trace_content`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.get_trace_content) 方法：

```python wordWrap
import opik
from opik.integrations.langchain import OpikTracer
opik_client = opik.Opik()

opik_tracer = OpikTracer()


# Calling Langchain object

# Getting the content of the logged traces
traces = opik_tracer.created_traces()
for trace in traces:
    content = opik_client.get_trace_content(trace.id)
    print(content)
```

### 更新并评分已记录的 Trace

Trace 创建之后，你可以更新其元数据、反馈分数和标签。为此，使用 `created_traces` 方法访问 Trace，然后通过 [`update`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/Trace.html#opik.api_objects.trace.Trace.update) 方法和 [`log_feedback_score`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/Trace.html#opik.api_objects.trace.Trace.log_feedback_score) 方法进行更新：

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer(project_name="langchain-examples")

# ... calling Langchain object

traces = opik_tracer.created_traces()

for trace in traces:
    trace.update(tags=["my-tag"])
    trace.log_feedback_score(name="user-feedback", value=0.5)
```

## 与 @track 装饰器兼容

`OpikTracer` 与 `@track` 装饰器完全兼容，让你可以构建混合追踪方式：

```python wordWrap
import opik
from langchain_openai import ChatOpenAI
from opik.integrations.langchain import OpikTracer

@opik.track
def my_langchain_workflow(user_input: str) -> str:
    llm = ChatOpenAI(model="gpt-4o")
    opik_tracer = OpikTracer()

    # The LangChain call will create spans within the existing trace
    response = llm.invoke(user_input, config={"callbacks": [opik_tracer]})
    return response.content

result = my_langchain_workflow("What is machine learning?")
```

## 线程支持

使用 `thread_id` 参数将相关的对话或交互分组：

```python wordWrap
from opik.integrations.langchain import OpikTracer

# All traces with the same thread_id will be grouped together
opik_tracer = OpikTracer(thread_id="user-session-123")
```

## 分布式追踪

对于多服务 / 多线程 / 多进程的应用，你可以使用分布式追踪头在服务之间连接 Trace：

```python wordWrap
from opik import opik_context
from opik.integrations.langchain import OpikTracer
from opik.types import DistributedTraceHeadersDict

# In your service that receives distributed trace headers.
# The distributed_headers dict can be obtained in the "parent" service via `opik_context.get_distributed_trace_headers()`
distributed_headers = DistributedTraceHeadersDict(
    opik_trace_id="trace-id-from-upstream",
    opik_parent_span_id="parent-span-id-from-upstream"
)

opik_tracer = OpikTracer(distributed_headers=distributed_headers)

# LangChain operations will be attached to the existing distributed trace
chain.invoke(input_data, config={"callbacks": [opik_tracer]})
```

> **提示**
>
> 在[分布式追踪指南](../tracing/advanced/log_distributed_traces.md)中了解更多关于分布式追踪的内容。

## LangGraph 集成

对于 LangGraph 应用，Opik 提供了专门的支持。`OpikTracer` 可与 LangGraph 无缝配合，你也可以可视化图的定义：

```python wordWrap
from langgraph.graph import StateGraph
from opik.integrations.langchain import OpikTracer

# Your LangGraph setup
graph = StateGraph(...)
compiled_graph = graph.compile()

opik_tracer = OpikTracer()
result = compiled_graph.invoke(
    input_data,
    config={"callbacks": [opik_tracer]}
)
```

> **提示**
>
> 关于 LangGraph 集成的详细示例，请参阅 [LangGraph 集成指南](langgraph.md)。

## 高级用法

`OpikTracer` 对象提供 `flush` 方法，用于确保在退出脚本之前所有 Trace 都已记录到 Opik 平台。该方法会在所有 Trace 记录完成或达到超时时间（以先到者为准）后返回。

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()
opik_tracer.flush()
```

## 重要说明

1. **异步流式传输**：如果你使用异步流式模式（调用 `.astream()` 方法），由于 LangChain 在该模式下的限制，Trace UI 中的 `input` 字段可能为空。不过，你可以在该链的嵌套 Span 中找到输入数据。

2. **流式传输与成本跟踪**：如果你计划对 LLM 调用使用流式传输并希望计算 LLM 调用的 token / 成本，需要显式设置 `stream_usage=True`：