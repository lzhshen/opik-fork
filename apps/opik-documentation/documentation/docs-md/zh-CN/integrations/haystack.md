> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 的 Haystack 可观测性

> 从这里开始将 Opik 集成到基于 Haystack 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Haystack](https://docs.haystack.deepset.ai/docs/intro) 是一个开源框架，用于构建生产就绪的 LLM 应用、检索增强生成式流水线，以及能够智能处理大规模文档集合的前沿搜索系统。

本指南将展示如何将 Opik 与 Haystack 集成，使所有 Haystack 调用都作为 Trace 记录到 Opik。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=haystack\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=haystack\&utm_campaign=opik) 并获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

Opik 与 Haystack 集成，为所有 Haystack 流水线记录 Trace。

## 入门

### 安装

首先，确保已安装 `opik` 和 `haystack-ai`：

```bash wordWrap
pip install opik haystack-ai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Haystack

要使用 Haystack，你需要配置 OpenAI API Key。如果你使用其他提供商，可将其替换为所需的 API Key。你可以[在此页面查找或创建 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

你可以将其设置为环境变量：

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

## 创建 Haystack 流水线

在本示例中，我们将创建一个简单流水线，使用提示词模板将文本翻译为德语。

要启用 Opik 跟踪，我们将：

1. 通过设置环境变量 `HAYSTACK_CONTENT_TRACING_ENABLED=true` 在 Haystack 中启用内容跟踪
2. 将 `OpikConnector` 组件添加到流水线

注意：`OpikConnector` 组件是一个特殊组件，它会自动将流水线的 Trace 记录为 Opik Trace，不应连接到任何其他组件。

```python wordWrap
import os

os.environ["HAYSTACK_CONTENT_TRACING_ENABLED"] = "true"

from haystack import Pipeline
from haystack.components.builders import ChatPromptBuilder
from haystack.components.generators.chat import OpenAIChatGenerator
from haystack.dataclasses import ChatMessage

from opik.integrations.haystack import OpikConnector

pipe = Pipeline()

# Add the OpikConnector component to the pipeline
pipe.add_component("tracer", OpikConnector("Chat example"))

# Continue building the pipeline
pipe.add_component("prompt_builder", ChatPromptBuilder())
pipe.add_component("llm", OpenAIChatGenerator(model="gpt-3.5-turbo"))

pipe.connect("prompt_builder.prompt", "llm.messages")

messages = [
    ChatMessage.from_system(
        "Always respond in German even if some input data is in other languages."
    ),
    ChatMessage.from_user("Tell me about {{location}}"),
]

response = pipe.run(
    data={
        "prompt_builder": {
            "template_variables": {"location": "Berlin"},
            "template": messages,
        }
    }
)

trace_id = response["tracer"]["trace_id"]
print(f"Trace ID: {trace_id}")
print(response["llm"]["replies"][0])
```

现在该 Trace 已记录到 Opik 平台：

![](../../_assets/images/c3a9b11eb89c-af08f32161404acbff8d3f99cefbf6bed7ca2806bfcc8f84a9c16723c32ac288.webp)

## 成本跟踪

`OpikConnector` 会自动跟踪 Haystack 流水线中使用的所有受支持 LLM 模型的 Token 用量与成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* Token 用量详情
* 基于模型定价的每请求成本
* Trace 总成本

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型和提供商的完整列表。

> **提示**
>
> 为确保 Trace 被正确记录，请在运行流水线之前将环境变量 `HAYSTACK_CONTENT_TRACING_ENABLED` 设置为 `true`。

## 高级用法

### 确保 Trace 被记录

默认情况下，`OpikConnector` 会在每个组件之后以线程阻塞方式将 Trace 刷新到 Opik 平台。因此，你可以通过将 `HAYSTACK_OPIK_ENFORCE_FLUSH` 环境变量设置为 `false` 来禁用每个组件之后的刷新。

**注意**：禁用此功能可能导致数据丢失，如果程序在数据发送到 Opik 之前崩溃。请确保在程序退出前显式调用 `flush()` 方法：

```python wordWrap
from haystack.tracing import tracer

tracer.actual_tracer.flush()
```

### 获取 Trace ID

如果你希望向 Trace 记录额外信息，需要获取 Trace ID。你可以通过流水线响应中的 `tracer` 键来获取：

```python wordWrap
response = pipe.run(
    data={
        "prompt_builder": {
            "template_variables": {"location": "Berlin"},
            "template": messages,
        }
    }
)

trace_id = response["tracer"]["trace_id"]
print(f"Trace ID: {trace_id}")
```

### 更新已记录的 Trace

`OpikConnector` 会在流水线运行响应中返回已记录 Trace 的 ID。你可以使用该 ID 为 Trace 更新反馈分数或其他 metadata：

```python wordWrap
import opik

response = pipe.run(
    data={
        "prompt_builder": {
            "template_variables": {"location": "Berlin"},
            "template": messages,
        }
    }
)

# Get the trace ID from the pipeline run response
trace_id = response["tracer"]["trace_id"]

# Log the feedback score
opik_client = opik.Opik()
opik_client.log_traces_feedback_scores([
    {"id": trace_id, "name": "user-feedback", "value": 0.5}
])
```