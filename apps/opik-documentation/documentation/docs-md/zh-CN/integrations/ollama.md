> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Ollama（Python）的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 Ollama 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Ollama](https://ollama.com/) 可在你自己的机器上运行 Llama、Qwen 和 Gemma 等开放模型。

用 `track_ollama` 包装你的 Ollama 客户端后，每次对话调用都会连同消息、响应、模型与 token 用量一起记录到 Opik。流式、异步调用、工具调用以及思考模型均可开箱使用。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=ollama\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=ollama\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

```bash wordWrap
pip install -U "opik>=2.2.93" ollama
```

### 配置 Opik

运行 `opik configure` 并按提示操作。其他选项（例如在代码中或通过环境变量配置 Opik）请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)。

### 配置 Ollama

[安装 Ollama](https://ollama.com/download)，它会启动 Ollama 服务器，然后下载一个模型：

```bash wordWrap
ollama pull llama3.1
```

如果你的 Ollama 服务器不在 `localhost`，请设置 `OLLAMA_HOST` 环境变量，或向客户端传入 `host`：`ollama.Client(host="http://my-server:11434")`。

## 记录 LLM 调用

创建一个 Ollama 客户端，用 `track_ollama` 包装它，然后照常使用：

```python wordWrap
import os

import ollama
from opik.integrations.ollama import track_ollama

os.environ["OPIK_PROJECT_NAME"] = "ollama-integration-demo"

client = track_ollama(ollama.Client())

response = client.chat(
    model="llama3.1",
    messages=[{"role": "user", "content": "Why is the sky blue? Answer in one sentence."}],
)

print(response.message.content)
```

脚本运行时，Opik 会打印指向你项目的链接。打开它即可看到包含消息、响应和 token 用量的 Trace：

![](../../_assets/images/bc00e48efb74-9b8a40edf26fd84506144987116e23d100d138775c4d7b89f5b9a2c429292186.webp)

只有通过被包装客户端发起的调用才会被记录。如果你从 Ollama README 复制了 `ollama.chat(...)`，请将其改为 `client.chat(...)`。

## 高级用法

下面的代码片段复用 [记录 LLM 调用](#记录-llm-调用) 中的 `client`。

### 与 `@track` 装饰器配合使用

用 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰应用中的函数，可将多次 LLM 调用归入一个 Trace：

```python wordWrap
from opik import track


@track
def generate_topic():
    response = client.chat(
        model="llama3.1",
        messages=[{"role": "user", "content": "Give me a one-word topic for a story."}],
    )
    return response.message.content


@track
def generate_story(topic):
    response = client.chat(
        model="llama3.1",
        messages=[{"role": "user", "content": f"Write a two sentence story about {topic}."}],
    )
    return response.message.content


@track
def generate_opik_story():
    return generate_story(generate_topic())


print(generate_opik_story())
```

Opik 会显示一个 `generate_opik_story` Trace，其中嵌套了两次 LLM 调用。

### 流式响应

流式响应会被记录为一个 Span，包含完整文本与 token 用量：

```python wordWrap
stream = client.chat(
    model="llama3.1",
    messages=[{"role": "user", "content": "Count from 1 to 5."}],
    stream=True,
)

for chunk in stream:
    print(chunk.message.content, end="", flush=True)
```

### 异步客户端

`track_ollama` 同样适用于 `ollama.AsyncClient`，包括流式场景：

```python wordWrap
import asyncio

import ollama
from opik.integrations.ollama import track_ollama

async_client = track_ollama(ollama.AsyncClient())


async def main():
    response = await async_client.chat(
        model="llama3.1",
        messages=[{"role": "user", "content": "Why is the sky blue? Answer in one sentence."}],
    )
    print(response.message.content)


asyncio.run(main())
```

### 工具调用

你传入的工具以及模型发起的工具调用都会被记录：

```python wordWrap
def get_weather(city: str) -> str:
    """Get the current weather for a city.

    Args:
      city: The name of the city
    """
    return "sunny"


response = client.chat(
    model="llama3.1",
    messages=[{"role": "user", "content": "What's the weather in Paris?"}],
    tools=[get_weather],
)

print(response.message.tool_calls)
```

### 思考模型

使用 Qwen 3 或 DeepSeek-R1 等思考模型时，传入 `think=True`。Opik 会将模型的推理过程记录在最终答案旁边：

```python wordWrap
response = client.chat(
    model="qwen3:0.6b",
    messages=[{"role": "user", "content": "Is 7 a prime number? Answer in one word."}],
    think=True,
)

print(response.message.thinking)
print(response.message.content)
```

## 成本跟踪

Opik 会记录你的 Ollama 调用的 token 用量。你在自己的 Ollama 服务器上运行的模型没有按 token 计费的价格，因此不会估算成本。

## 支持的方法

`track_ollama` 会记录 `ollama.Client` 和 `ollama.AsyncClient` 上的 `chat()`，无论是否使用流式。其他方法（例如 `generate()` 和 `embed()`）不会被记录；如需跟踪它们，请在用 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰的函数中调用。

## 通过 OpenAI 或 LangChain 使用 Ollama

如果你的代码通过 OpenAI 库或 LangChain 调用 Ollama，请保留该代码，并使用相应的 Opik 集成来替代 `track_ollama`。

将 OpenAI 库指向 Ollama 的 [OpenAI 兼容 API](https://docs.ollama.com/api/openai-compatibility) 时，请使用 [OpenAI 集成](openai.md)：

```python wordWrap
from openai import OpenAI
from opik.integrations.openai import track_openai

client = track_openai(
    OpenAI(
        base_url="http://localhost:11434/v1/",
        api_key="ollama",  # required by the library, ignored by Ollama
    )
)

completion = client.chat.completions.create(
    model="llama3.1",
    messages=[{"role": "user", "content": "Say this is a test"}],
)

print(completion.choices[0].message.content)
```

使用 LangChain 的 `ChatOllama`（`pip install -U langchain-ollama`）时，请使用 [LangChain 集成](langchain.md)：

```python wordWrap
from langchain_ollama import ChatOllama
from opik.integrations.langchain import OpikTracer

llm = ChatOllama(model="llama3.1").with_config({"callbacks": [OpikTracer()]})

print(llm.invoke("Translate to French: I love programming.").content)
```