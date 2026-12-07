> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# DeepSeek 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 DeepSeek 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

DeepSeek 是一个开源 LLM 模型，可与 OpenAI 的 o1 相媲美。你可以在 [Github](https://github.com/deepseek-ai/DeepSeek-R1) 或
[deepseek.com](https://www.deepseek.com/) 上进一步了解 DeepSeek。

本指南将展示如何使用 Opik 追踪 DeepSeek 调用。由于 DeepSeek 是开源的，运行和调用该模型的方式有很多种。我们将重点介绍如何将 Opik 与以下托管选项集成：

1. DeepSeek API
2. Fireworks AI API
3. Together AI API

## 快速开始

### 配置你的托管服务提供方

在开始追踪 DeepSeek 调用之前，你需要从托管服务提供方获取 API 密钥。

#### DeepSeek API

要使用 DeepSeek API，你需要拥有一个 API 密钥。你可以在 [DeepSeek.com](https://chat.deepseek.com/sign_up) 上注册账户。
注册完成后，即可申请一个 API 密钥。

#### Fireworks AI API

你可以在 [fireworks.ai](https://fireworks.ai/) 上登录 Fireworks AI。随后可在 [API keys](https://fireworks.ai/api-keys) 页面获取你的 API 密钥。

#### Together AI API

你可以在 [together.ai](https://together.ai/) 上登录 Together AI。随后可在 [API keys](https://api.together.ai/settings/api-keys) 页面获取你的 API 密钥。

### 配置 Opik

```bash wordWrap
pip install --upgrade --quiet opik

opik configure
```

> **提示**
>
> Opik 完全开源，可在本地运行，也可通过 Opik Cloud 平台运行。你可以在[自托管指南](../self-host/overview.md)中进一步了解如何在自有基础设施上托管
> Opik。

## 追踪 DeepSeek 调用

使用 Opik 调用 DeepSeek 最简单的方式是使用 OpenAI Python SDK 和 `track_openai` 装饰器。该方法兼容 DeepSeek API、Fireworks AI API 和 Together AI API：

### DeepSeek API

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create the OpenAI client that points to DeepSeek API
client = OpenAI(api_key="<DeepSeek API Key>", base_url="https://api.deepseek.com")

# Wrap your OpenAI client to track all calls to Opik
client = track_openai(client)

# Call the API
response = client.chat.completions.create(
    model="deepseek-chat",
    messages=[
        {"role": "system", "content": "You are a helpful assistant"},
        {"role": "user", "content": "Hello"},
    ],
    stream=False
)

print(response.choices[0].message.content)
```

### Fireworks AI API

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create the OpenAI client that points to DeepSeek API
client = OpenAI(api_key="<Fireworks AI API Key>", base_url="https://api.fireworks.ai/inference/v1")

# Wrap your OpenAI client to track all calls to Opik
client = track_openai(client)

# Call the API
response = client.chat.completions.create(
    model="accounts/fireworks/models/deepseek-v3",
    messages=[
        {"role": "system", "content": "You are a helpful assistant"},
        {"role": "user", "content": "Hello"},
    ],
    stream=False
)

print(response.choices[0].message.content)
```

### Together AI API

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create the OpenAI client that points to Together AI API
client = OpenAI(api_key="<Together AI API Key>", base_url="https://api.together.xyz/v1")

# Wrap your OpenAI client to track all calls to Opik
client = track_openai(client)

# Call the API
response = client.chat.completions.create(
    model="deepseek-ai/DeepSeek-R1",
    messages=[
        {"role": "system", "content": "You are a helpful assistant"},
        {"role": "user", "content": "Hello"},
    ],
    stream=False
)

print(response.choices[0].message.content)
```