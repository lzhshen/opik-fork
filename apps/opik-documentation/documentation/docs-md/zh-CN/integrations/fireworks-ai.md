> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Fireworks AI 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Fireworks AI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Fireworks AI](https://fireworks.ai/) 为流行的开源模型提供快速推理，以优化的推理基础设施为 Llama、Mistral、Qwen 等模型提供高性能 API 访问。

本指南介绍如何使用 Fireworks AI 兼容 OpenAI 的 API 端点将 Opik 与其集成。借助 Opik 的 OpenAI 集成，你可以轻松在 Opik 项目中追踪并评估 Fireworks AI API 调用，因为 Opik 会自动记录输入提示词、所用模型、Token 用量以及生成的响应。

![Fireworks AI 集成结果](../../_assets/images/92c350fb6f69-653b446d67413fb8e641f38b78d78f35c771d29bc1eb95b8b56477f90da24320.webp)

## 快速开始

### 账户设置

首先，你需要一个 Comet.com 账户才能使用 Opik。如果尚未注册，可以[免费注册](https://www.comet.com/signup?utm_source=opik\&utm_medium=docs\&utm_campaign=fireworks-ai-integration)。

### 安装

安装所需的包：

```bash wordWrap
pip install opik openai
```

### 配置

配置 Opik，将 Trace 发送到你的 Comet 项目：

```python wordWrap
import opik

opik.configure(
    project_name="your-project-name",
    workspace="your-workspace-name",
)
```

### 环境设置

将你的 Fireworks AI API 密钥设置为环境变量：

```bash wordWrap
export FIREWORKS_API_KEY="your-fireworks-api-key"
```

你可以从 [Fireworks AI 仪表盘](https://fireworks.ai/api-keys)获取 Fireworks AI API 密钥。

## 基本用法

### 导入与设置

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create your OpenAI client
client = OpenAI(
    api_key="your-fireworks-api-key",
    base_url="https://api.fireworks.ai/inference/v1"
)

# Wrap the client with Opik tracking
tracked_client = track_openai(client, project_name="your-project-name")
```

### 发起 API 调用

```python wordWrap
# Make a chat completion call
response = tracked_client.chat.completions.create(
    model="accounts/fireworks/models/llama-v3p1-8b-instruct",
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "What are the benefits of using fast inference platforms?"}
    ]
)

print(response.choices[0].message.content)
```

## 高级用法

### 与 @track 装饰器配合使用

你可以将已追踪的客户端与 Opik 的 `@track` 装饰器结合使用，以获得更全面的追踪：

```python wordWrap
from opik import track

@track
def analyze_text_with_fireworks(text: str):
    response = tracked_client.chat.completions.create(
        model="accounts/fireworks/models/llama-v3p1-8b-instruct",
        messages=[
            {"role": "user", "content": f"Analyze this text: {text}"}
        ],
    )
    return response.choices[0].message.content

# Use the function
result = analyze_text_with_fireworks("Open source AI models are becoming increasingly powerful.")
```

![使用 @track 装饰器进行 Fireworks AI 函数追踪](../../_assets/images/9ef04b1502b1-6c091b8ee6ddc51b24f7c2b1f3308e1243b8ae53e1475bfb05041a56156b74b2.webp)

### 流式响应

Fireworks AI 支持流式响应，Opik 同样会对其进行追踪：

```python wordWrap
response = tracked_client.chat.completions.create(
    model="accounts/fireworks/models/llama-v3p1-8b-instruct",
    messages=[
        {"role": "user", "content": "Explain quantum computing in simple terms."}
    ],
    stream=True
)

for chunk in response:
    if chunk.choices[0].delta.content is not None:
        print(chunk.choices[0].delta.content, end="")
```

## 支持的模型

Fireworks AI 为大量流行的开源模型提供快速推理。部分热门模型包括：

* **Llama 模型**：`accounts/fireworks/models/llama-v3p1-8b-instruct`、`accounts/fireworks/models/llama-v3-70b-instruct`
* **Mistral 模型**：`accounts/fireworks/models/mixtral-8x7b-instruct-hf`、`accounts/fireworks/models/mistral-7b-instruct-v0.1`
* **Qwen 模型**：`accounts/fireworks/models/qwen-72b-chat`、`accounts/fireworks/models/qwen-14b-chat`
* **代码模型**：`accounts/fireworks/models/starcoder-16b`、`accounts/fireworks/models/codellama-34b-instruct-hf`

完整可用模型列表请访问 [Fireworks AI 模型目录](https://fireworks.ai/models)。

## 查看结果

Fireworks AI 调用记录到 Opik 后，你可以在 Opik 仪表盘中查看详细的 Trace。每次 API 调用都会创建一个 Trace，其中包含：

* 输入提示词与消息
* 模型参数与配置
* 响应内容与元数据
* Token 用量统计
* 耗时信息
* 你添加的任何自定义元数据

## 故障排查

### 常见问题

**API 密钥问题**：请确保 `FIREWORKS_API_KEY` 环境变量设置正确，且账户有足够的额度。

**模型名称格式**：Fireworks AI 模型使用 `accounts/fireworks/models/{model-name}` 格式。请确保使用正确的模型标识符。

**速率限制**：Fireworks AI 会根据你的套餐实施速率限制。如果遇到速率限制，可考虑在应用中实现指数退避。

**Base URL**：Fireworks AI 的 Base URL 为 `https://api.fireworks.ai/inference/v1`。请确保使用正确的端点。

### 获取帮助

如果你在集成过程中遇到问题：

1. 检查你的 API 密钥和模型名称
2. 验证你的 Opik 配置
3. 查看 [Fireworks AI 文档](https://docs.fireworks.ai/)
4. 查阅 [Opik OpenAI 集成文档](openai.md)

## 环境变量

请确保设置以下环境变量：

```bash wordWrap
# Fireworks AI Configuration
export FIREWORKS_API_KEY="your-fireworks-api-key"

# Opik Configuration
export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```