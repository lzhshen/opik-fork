> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Helicone

> 了解如何通过标准的 Helicone 集成配置，将 Helicone 与 Opik 集成，以记录并监控你的 LLM 流量。

[Helicone](https://www.helicone.ai/) 是一个开源的 LLM 可观测性平台，为 LLM 应用提供监控、日志和数据分析能力。它作为应用与 LLM 提供商之间的代理层，提供请求记录、缓存、速率限制和成本追踪等功能。

## 网关概览

Helicone 为 LLM 应用提供全面的可观测性层，功能包括：

* **统一 API**：兼容 OpenAI 的 API，可通过 Helicone 的模型注册表访问 100+ 个模型
* **智能路由**：跨提供商自动处理失败与回退，确保可靠性
* **无速率限制**：跳过提供商的分级限制，额度零加价
* **请求记录**：自动记录所有 LLM 请求与响应
* **缓存**：通过语义缓存降低成本并改善延迟
* **成本追踪**：以统一的可观测性监控不同模型与提供商的支出
* **多提供商支持**：支持 OpenAI、Anthropic、Azure OpenAI 等

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=helicone\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=helicone\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Helicone

你需要一个 Helicone API key。可在 [Helicone](https://www.helicone.ai/) 注册获取。

将 API key 设置为环境变量：

```bash wordWrap
export HELICONE_API_KEY="YOUR_HELICONE_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "HELICONE_API_KEY" not in os.environ:
    os.environ["HELICONE_API_KEY"] = getpass.getpass("Enter your Helicone API key: ")

```

## 记录 LLM 调用

由于 Helicone 提供兼容 OpenAI 的代理，我们可以使用 [Opik OpenAI SDK 封装](openai.md) 将 Helicone 调用自动记录为 Opik 中的 generation。

### 简单 LLM 调用

```python wordWrap
import os
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create an OpenAI client with Helicone's base URL
client = OpenAI(
    api_key=os.environ["HELICONE_API_KEY"],
    base_url="https://ai-gateway.helicone.ai"
)

# Wrap the client with Opik tracking
client = track_openai(client, project_name="helicone-integration-demo")

# Make a chat completion request
response = client.chat.completions.create(
    model="gpt-3.5-turbo",
    messages=[
        {"role": "system", "content": "You are a knowledgeable AI assistant."},
        {"role": "user", "content": "What is the largest city in France?"}
    ]
)

# Print the assistant's reply
print(response.choices[0].message.content)
```

## 进阶用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 trace。若 Helicone 在某一步骤内被调用，该 LLM 调用会关联到对应的步骤：

```python wordWrap
import os
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create and wrap the OpenAI client with Helicone's base URL
client = OpenAI(
    api_key=os.environ["HELICONE_API_KEY"],
    base_url="https://ai-gateway.helicone.ai"
)
client = track_openai(client)

@track
def generate_response(prompt: str):
    response = client.chat.completions.create(
        model="gpt-3.5-turbo",
        messages=[
            {"role": "system", "content": "You are a knowledgeable AI assistant."},
            {"role": "user", "content": prompt}
        ]
    )
    return response.choices[0].message.content

@track
def refine_response(initial_response: str):
    response = client.chat.completions.create(
        model="gpt-4",
        messages=[
            {"role": "system", "content": "You enhance and polish text responses."},
            {"role": "user", "content": f"Please improve this response: {initial_response}"}
        ]
    )
    return response.choices[0].message.content

@track(project_name="helicone-integration-demo")
def generate_and_refine(prompt: str):
    # First LLM call: Generate initial response
    initial = generate_response(prompt)
    
    # Second LLM call: Refine the response
    refined = refine_response(initial)
    
    return refined

# Example usage
result = generate_and_refine("Explain quantum computing in simple terms.")
```

该 trace 会以层级化的 Span 展示嵌套的 LLM 调用。

## 进一步改进

如果你对改进 Helicone 集成有建议，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。