> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 为 Cohere 提供可观测性

> 从这里开始，将 Opik 集成到基于 Cohere 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[Cohere](https://cohere.com/) 提供业界领先的大语言模型，在文本生成、摘要、分类与检索增强生成方面表现优异。

用 `track_cohere` 包装你的 Cohere 客户端，每一次 `chat()` 和 `chat_stream()` 调用都会连同消息、响应、模型与 token 用量记录到 Opik。异步客户端开箱即用。

Cohere 的原生 API 并非 OpenAI 形态——`chat()` 接收仅关键字参数，流式则是由独立的 `chat_stream()` 方法返回事件联合类型——因此如果你的代码使用 Cohere SDK，请使用 `track_cohere`，而不是针对兼容性端点使用 `track_openai`。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=cohere\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=cohere\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 开始使用

### 安装

```bash
pip install opik cohere
```

### 配置 Opik

运行 `opik configure` 并按提示操作。其他选项参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)，例如在代码中或通过环境变量配置 Opik。

### 配置 Cohere

将你的 Cohere API key 设为环境变量：

```bash
export CO_API_KEY="YOUR_API_KEY"
```

## 记录 LLM 调用

创建一个 Cohere 客户端，用 `track_cohere` 包装后照常使用：

```python
import cohere
from opik.integrations.cohere import track_cohere

client = track_cohere(cohere.ClientV2())

response = client.chat(
    model="command-r-plus",
    messages=[{"role": "user", "content": "Why is the sky blue?"}],
)

print(response.message.content[0].text)
```

## 高级用法

### 与 `@track` 装饰器配合使用

在被 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰的函数内部，使用被跟踪客户端发起的调用会嵌套在该函数的 Trace 之下：

```python
import cohere
from opik import track
from opik.integrations.cohere import track_cohere

client = track_cohere(cohere.ClientV2())


@track
def generate_story(prompt: str) -> str:
    response = client.chat(
        model="command-r-plus",
        messages=[{"role": "user", "content": prompt}],
    )
    return response.message.content[0].text


generate_story("Write a short story about Opik.")
```

### 流式

Cohere 通过独立的 `chat_stream()` 方法进行流式传输。流被完全消费后 Span 结束，事件会被聚合为单个记录的响应：

```python
stream = client.chat_stream(
    model="command-r-plus",
    messages=[{"role": "user", "content": "Why is the sky blue?"}],
)

for event in stream:
    if event.type == "content-delta":
        print(event.delta.message.content.text, end="")
```

### 异步客户端

`track_cohere` 同样适用于 `cohere.AsyncClientV2`，`chat()` 与 `chat_stream()` 均支持：

```python
import asyncio

import cohere
from opik.integrations.cohere import track_cohere

async_client = track_cohere(cohere.AsyncClientV2())


async def main():
    response = await async_client.chat(
        model="command-r-plus",
        messages=[{"role": "user", "content": "Why is the sky blue?"}],
    )
    print(response.message.content[0].text)


asyncio.run(main())
```

## 成本跟踪

Opik 记录 Cohere 在每次调用中返回的 token 用量。Cohere 上报 `tokens.input_tokens` 与 `tokens.output_tokens`，集成会将其映射为 Opik 的 `prompt_tokens` / `completion_tokens` 名称。

## 支持的方法

`track_cohere` 会记录 `cohere.ClientV2` 与 `cohere.AsyncClientV2` 上的 `chat()` 和 `chat_stream()`。其他方法（如 `embed()` 与 `rerank()`）不会被记录；如需跟踪，请在被 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰的函数内部调用它们。

## 通过 OpenAI 兼容性 API 使用 Cohere

如果你的代码通过 OpenAI SDK 调用 Cohere 的兼容性端点，请保留该代码，并按下方说明使用 `track_openai`。

### 兼容性 API 入门

#### 配置 Opik

要开始跟踪你的 Cohere LLM 调用，需要同时安装 `opik` 与 `openai` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik openai
```

此外，你可以使用 `opik configure` 命令配置 Opik，它会提示你输入正确的本地服务器地址，或在使用 Cloud 平台时输入 API key：

```bash wordWrap
opik configure
```

#### 配置 Cohere

你需要将 Cohere API key 设为环境变量：

```bash wordWrap
export COHERE_API_KEY="YOUR_API_KEY"
```

### 通过兼容性 API 跟踪 Cohere API 调用

利用 OpenAI 兼容性 API，在初始化客户端时将 base URL 替换为 Cohere 的端点：

```python wordWrap
import os
from opik.integrations.openai import track_openai
from openai import OpenAI

client = OpenAI(
    api_key=os.environ.get("COHERE_API_KEY"),
    base_url="https://api.cohere.ai/compatibility/v1"  # Cohere Compatibility API endpoint
)

client = track_openai(client)

response = client.chat.completions.create(
    model="command-r7b-12-2024",  # Replace with the desired Cohere model
    messages=[
        {"role": "system", "content": "You are an assistant."},
        {"role": "user", "content": "Why is tracking and evaluation of LLMs important?"}
    ],
    temperature=0.7,
    max_tokens=100
)

print(response.choices[0].message.content)
```

`track_openai` 会自动跟踪并记录该 API 调用，包括输入提示词、所用模型与生成的响应。你可以在 Opik 项目仪表盘中查看这些日志。

![](../../_assets/images/b6d4c81c8f3e-675530d3edcc9da078becb65e9a52fb408b50721858a9a36fb997289acfddfa3.webp)

### 在受跟踪的函数中使用兼容性 API

如果你在被 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器跟踪的函数中使用 Cohere，可以照常使用被跟踪的客户端：

```python wordWrap
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI
import os

client = OpenAI(
    api_key=os.environ.get("COHERE_API_KEY"),
    base_url="https://api.cohere.ai/compatibility/v1"
)
tracked_client = track_openai(client)

@track
def generate_story(prompt):
    response = tracked_client.chat.completions.create(
        model="command-r7b-12-2024",
        messages=[
            {"role": "user", "content": prompt}
        ]
    )
    return response.choices[0].message.content

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    response = tracked_client.chat.completions.create(
        model="command-r7b-12-2024",
        messages=[
            {"role": "user", "content": prompt}
        ]
    )
    return response.choices[0].message.content

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

generate_opik_story()
```

![](../../_assets/images/2c8a893b5075-252608e545db2f7dc8b80bdb2a2fe22eafb779d5ff1e45cd22b9118fb1ff4eca.webp)

### 支持的 Cohere 模型

配合 Cohere 兼容性 API 的 `track_openai` 包装器支持以下 Cohere 模型：

* `command-r7b-12-2024` - Command R 7B model
* `command-r-plus` - Command R Plus model
* `command-r` - Command R model
* `command-light` - Command Light model
* `command` - Command model

### 支持的 OpenAI 方法

与 Cohere 配合使用时，`track_openai` 包装器支持以下 OpenAI 方法：

* `client.chat.completions.create()`，包括对 stream=True 模式的支持
* `client.beta.chat.completions.parse()`
* `client.beta.chat.completions.stream()`
* `client.responses.create()`

如果你想跟踪其他 OpenAI 方法，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。