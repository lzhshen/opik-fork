> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 OpenRouter

> 从这里开始，将 Opik 集成到基于 OpenRouter 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

本指南介绍如何通过 OpenAI SDK 将 Opik 与 OpenRouter 集成。OpenRouter 提供统一的 API，通过单一 OpenAI 兼容接口即可访问数百个 AI 模型。

## 快速开始

首先，请确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

你还需要一个 OpenRouter API Key，可从 [OpenRouter](https://openrouter.ai/) 获取。

## 跟踪 OpenRouter API 调用

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Initialize the OpenAI client with OpenRouter base URL
client = OpenAI(
    base_url="https://openrouter.ai/api/v1",
    api_key="YOUR_OPENROUTER_API_KEY"
)
client = track_openai(client)

# Optional headers for OpenRouter leaderboard
headers = {
    "HTTP-Referer": "YOUR_SITE_URL",  # Optional. Site URL for rankings
    "X-Title": "YOUR_SITE_NAME"  # Optional. Site title for rankings
}

response = client.chat.completions.create(
    model="openai/gpt-4",  # You can use any model available on OpenRouter
    extra_headers=headers,
    messages=[
        {"role": "user", "content": "Hello, world!"}
    ],
    temperature=0.7,
    max_tokens=100
)

print(response.choices[0].message.content)
```

## 可用模型

OpenRouter 提供对大量模型的访问，其中包括来自不同服务商的众多开源模型。

* [OpenAI 模型](https://openrouter.ai/openai)（GPT-4o、o1、o3-mini）
* [Anthropic 模型](https://openrouter.ai/anthropic)（Opus、Sonnet、Haiku）
* [Google 模型](https://openrouter.ai/google)（Gemini Pro、Flash、Flash Thinking）
* 以及众多开源模型

完整可用模型列表请参阅 [OpenRouter 文档](https://openrouter.ai/models)。

## 支持的方法

OpenRouter 支持以下方法：

### 对话补全

* `client.chat.completions.create()`：适用于所有模型
* 提供标准的对话补全功能
* 兼容 OpenAI SDK 接口

### 结构化输出

* `client.beta.chat.completions.parse()`：仅兼容 OpenAI 模型
* 非 OpenAI 模型请参阅 OpenRouter 的[结构化输出文档](https://openrouter.ai/docs/features/structured-outputs)

关于可用方法、参数和最佳实践的详细信息，请参阅 [OpenRouter API 文档](https://openrouter.ai/docs)。