> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Together AI

> 从这里开始，将 Opik 集成到你基于 Together AI 的 genai 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[Together AI](https://www.together.ai/) 为 Llama、Mistral、Qwen 等众多领先的开源模型提供快速推理。

用 `track_together` 包装你的 Together 客户端，每次聊天补全都会连同其消息、响应、模型和 token 用量一起记录到 Opik。流式调用和异步客户端开箱即用。

Together 的 SDK 形似 OpenAI，但定义了自己的客户端和流类，因此 `track_openai` 无法对其进行补丁 —— 请改用 `track_together`。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=together\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=together\&utm_campaign=opik) 即可获取 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

```bash wordWrap
pip install opik together
```

### 配置 Opik

运行 `opik configure` 并按提示操作。其他选项（例如在代码中或通过环境变量配置 Opik）请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)。

### 配置 Together AI

将 Together AI API key 设置为环境变量：

```bash wordWrap
export TOGETHER_API_KEY="YOUR_API_KEY"
```

## 记录 LLM 调用

创建一个 Together 客户端，用 `track_together` 包装它，然后照常使用：

```python wordWrap
import together
from opik.integrations.together import track_together

client = track_together(together.Together())

response = client.chat.completions.create(
    model="meta-llama/Llama-3.3-70B-Instruct-Turbo",
    messages=[{"role": "user", "content": "Why is the sky blue?"}],
)

print(response.choices[0].message.content)
```

## 高级用法

### 与 `@track` 装饰器配合使用

在带有 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器的函数内部使用被追踪的客户端发起的调用，会嵌套在该函数的 Trace 之下：

```python wordWrap
import together
from opik import track
from opik.integrations.together import track_together

client = track_together(together.Together())


@track
def generate_story(prompt: str) -> str:
    response = client.chat.completions.create(
        model="meta-llama/Llama-3.3-70B-Instruct-Turbo",
        messages=[{"role": "user", "content": prompt}],
    )
    return response.choices[0].message.content


generate_story("Write a short story about Opik.")
```

### 流式调用

传入 `stream=True` 并照常迭代。流被完全消费后 Span 会结束，各数据块会被聚合为单个已记录的响应：

```python wordWrap
stream = client.chat.completions.create(
    model="meta-llama/Llama-3.3-70B-Instruct-Turbo",
    messages=[{"role": "user", "content": "Why is the sky blue?"}],
    stream=True,
)

for chunk in stream:
    if chunk.choices and chunk.choices[0].delta.content:
        print(chunk.choices[0].delta.content, end="")
```

### 异步客户端

`track_together` 同样适用于 `together.AsyncTogether`，包括流式调用：

```python wordWrap
import asyncio

import together
from opik.integrations.together import track_together

async_client = track_together(together.AsyncTogether())


async def main():
    response = await async_client.chat.completions.create(
        model="meta-llama/Llama-3.3-70B-Instruct-Turbo",
        messages=[{"role": "user", "content": "Why is the sky blue?"}],
    )
    print(response.choices[0].message.content)


asyncio.run(main())
```

## 成本追踪

Opik 会记录 Together 在每次调用中返回的 token 用量。Together 的 Span 目前尚不估算成本，因此它们只显示 token 数量而不显示价格。

## 支持的方法

`track_together` 会记录 `together.Together` 和 `together.AsyncTogether` 上的 `chat.completions.create()`，包括带流式与不带流式两种形式。其他方法不会被记录；如需追踪，请在带有 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器的函数中调用它们。

## 通过 LiteLLM 使用 Together AI

如果你通过 LiteLLM 而非 Together SDK 调用 Together AI，请使用 LiteLLM 集成，而不是 `track_together`。

### 配置 Opik 与 LiteLLM

#### 配置 Opik

要开始追踪你的 Together AI 调用，需要同时安装 `opik` 和 `litellm`。可以用 pip 安装：

```bash wordWrap
pip install opik litellm
```

此外，你可以使用 `opik configure` 命令配置 Opik，它会提示你输入正确的本地服务器地址，或者在使用 Cloud 平台时提示输入 API key：

```bash wordWrap
opik configure
```

#### 配置 Together AI

你需要将 Together AI API key 设置为环境变量：

```bash wordWrap
export TOGETHER_API_KEY="YOUR_API_KEY"
```

### 通过 LiteLLM 记录 LLM 调用

为了将 LLM 调用记录到 Opik，需要创建 OpikLogger 回调。创建 OpikLogger 回调并将其添加到 LiteLLM 后，就可以照常调用 LiteLLM：

```python wordWrap
from litellm.integrations.opik.opik import OpikLogger
import litellm

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

response = litellm.completion(
    model="together_ai/meta-llama/Llama-3.2-3B-Instruct-Turbo",
    messages=[
        {"role": "user", "content": "Why is tracking and evaluation of LLMs important?"}
    ]
)
```

### 在受追踪的函数内记录 LiteLLM 调用

如果你在带有 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器的受追踪函数中使用 LiteLLM，需要将 `current_span_data` 作为 metadata 传入 `litellm.completion` 调用：

```python wordWrap
from opik import track, opik_context
import litellm

@track
def generate_story(prompt):
    response = litellm.completion(
        model="together_ai/meta-llama/Llama-3.2-3B-Instruct-Turbo",
        messages=[{"role": "user", "content": prompt}],
        metadata={
            "opik": {
                "current_span_data": opik_context.get_current_span_data(),
            },
        },
    )
    return response.choices[0].message.content


@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    response = litellm.completion(
        model="together_ai/meta-llama/Llama-3.2-90B-Vision-Instruct-Turbo",
        messages=[{"role": "user", "content": prompt}],
        metadata={
            "opik": {
                "current_span_data": opik_context.get_current_span_data(),
            },
        },
    )
    return response.choices[0].message.content


@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story


generate_opik_story()
```