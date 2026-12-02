> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Mistral AI（Python）的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 Mistral AI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Mistral AI](https://mistral.ai/) 提供前沿的大型语言模型，在文本生成、推理以及代码生成等专门任务上具备出色的性能。

本指南介绍如何将 Opik 与 Mistral AI Python SDK 集成。通过使用 Opik 提供的 `track_mistral` 方法，你可以轻松地在 Opik 项目中跟踪和评估 Mistral API 调用，因为 Opik 会自动记录输入提示词、所使用的模型、token 用量以及生成的响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=mistral\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=mistral\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已安装 `opik` 和 `mistralai` 两个包。此集成面向 Mistral Python SDK v1（`from mistralai import Mistral`），版本需为 1.3.0 或更高：

```bash wordWrap
pip install opik "mistralai>=1.3.0,<2"
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。关于以下内容的详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管、Cloud 与 Enterprise** 的部署方式
* **配置文件**与环境变量

### 配置 Mistral AI

你需要设置 Mistral AI 的 API key。你可以在[控制台中查找或创建 Mistral API Key](https://console.mistral.ai/api-keys/)：

```bash wordWrap
export MISTRAL_API_KEY="YOUR_API_KEY"
```

## 记录 LLM 调用

为了将 LLM 调用记录到 Opik，你需要使用 `track_mistral` 包装 Mistral 客户端。使用包装后的客户端发起调用时，所有调用都会记录到 Opik：

```python wordWrap
import os
from mistralai import Mistral
from opik.integrations.mistral import track_mistral

os.environ["OPIK_PROJECT_NAME"] = "mistral-integration-demo"

client = Mistral(api_key=os.environ["MISTRAL_API_KEY"])
mistral_client = track_mistral(client)

response = mistral_client.chat.complete(
    model="mistral-small-latest",
    messages=[
        {"role": "user", "content": "Write a short two sentence story about Opik."}
    ],
)

print(response.choices[0].message.content)
```

`track_mistral` 也会包装异步与流式方法——`chat.complete_async`、`chat.stream` 和 `chat.stream_async`——因此这些调用会以相同方式记录，流式响应会聚合成单个 Span。

## 高级用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 Trace。如果在其中某个步骤内调用了 Mistral，该 LLM 调用会关联到对应的步骤：

```python wordWrap
import os
from mistralai import Mistral
from opik import track
from opik.integrations.mistral import track_mistral

os.environ["OPIK_PROJECT_NAME"] = "mistral-integration-demo"

client = Mistral(api_key=os.environ["MISTRAL_API_KEY"])
mistral_client = track_mistral(client)


@track
def generate_story(prompt):
    response = mistral_client.chat.complete(
        model="mistral-small-latest",
        messages=[{"role": "user", "content": prompt}],
    )
    return response.choices[0].message.content


@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    response = mistral_client.chat.complete(
        model="mistral-small-latest",
        messages=[{"role": "user", "content": prompt}],
    )
    return response.choices[0].message.content


@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story


generate_opik_story()
```

现在你可以在 UI 中查看该 Trace，其层级化的 Span 展示了不同步骤之间的关系。

### 流式响应

流式响应同样会被追踪——各个数据块会连同完整输出与 token 用量聚合成单个 Span：

```python wordWrap
stream = mistral_client.chat.stream(
    model="mistral-small-latest",
    messages=[{"role": "user", "content": "Tell me a fact about space."}],
)

for event in stream:
    print(event.data.choices[0].delta.content, end="")
```

### 结构化输出

`chat.parse()`（及其异步、流式变体）也会被追踪。它在内部委托给
`complete()`/`stream()`，因此该调用会记录为单个
`chat_completion_create` / `chat_completion_stream` Span，输出中包含结构化
JSON：

```python wordWrap
from pydantic import BaseModel


class Person(BaseModel):
    name: str
    age: int


response = mistral_client.chat.parse(
    model="mistral-small-latest",
    messages=[{"role": "user", "content": "Extract: John is 30 years old."}],
    response_format=Person,
)

print(response.choices[0].message.parsed)
```

### 设置提供商名称

默认情况下，每个 LLM Span 上记录的提供商是 `mistral`，Opik 依靠它进行成本追踪。你可以通过向 `track_mistral` 传入 `provider` 来覆盖该值：

```python wordWrap
from opik import LLMProvider
from opik.integrations.mistral import track_mistral

# Accepts any string, or the opik.LLMProvider enum
mistral_client = track_mistral(client, provider=LLMProvider.MISTRALAI)
```

## 成本追踪

`track_mistral` 集成会根据模型和提供商，自动为每个被追踪的 LLM 调用记录 token 用量和预估成本。

成本信息会被自动采集并展示在 Opik UI 中，包括：

* **每个 Trace 的成本**
* 项目层面的**总成本**汇总

## 支持的方法

`track_mistral` 会记录对 Mistral 客户端以下方法的调用：

* `chat.complete()` 和 `chat.complete_async()`
* `chat.stream()` 和 `chat.stream_async()`
* `chat.parse()` 和 `chat.parse_async()`（结构化输出）
* `chat.parse_stream()` 和 `chat.parse_stream_async()`

## 通过 LiteLLM 使用 Mistral AI

如果你希望经由 [LiteLLM](litellm.md) 路由 Mistral 调用——例如在多个提供商之间复用同一份代码——可以改用 LiteLLM 集成，而不是 `track_mistral`。

要追踪通过 LiteLLM 发起的 Mistral 调用，请创建 `OpikLogger` 回调并添加到 LiteLLM：

```python wordWrap
from litellm.integrations.opik.opik import OpikLogger
import litellm

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

response = litellm.completion(
    model="mistral/mistral-large-2407",
    messages=[
        {"role": "user", "content": "Why is tracking and evaluation of LLMs important?"}
    ]
)
```

如果在使用 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器追踪的函数中调用 LiteLLM，请将 `current_span_data` 作为 metadata 传入 `litellm.completion` 调用：

```python wordWrap
from opik import track, opik_context
import litellm

@track
def generate_story(prompt):
    response = litellm.completion(
        model="mistral/mistral-large-2407",
        messages=[{"role": "user", "content": prompt}],
        metadata={
            "opik": {
                "current_span_data": opik_context.get_current_span_data(),
            },
        },
    )
    return response.choices[0].message.content
```