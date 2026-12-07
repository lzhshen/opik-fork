> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Vercel AI Gateway

> 从这里开始，将 Vercel AI Gateway 与 Opik 集成，以边缘优化的性能统一访问多个 AI 提供商。

[Vercel AI Gateway](https://vercel.com/docs/ai-gateway) 提供统一接口来访问多个 AI 提供商，具备边缘优化性能、内置缓存和全面分析能力。它专为与 Vercel 的边缘基础设施无缝协作而设计。

## 网关概览

Vercel AI Gateway 提供企业级功能来管理 AI API 访问，包括：

* **统一 API**：通过 Vercel AI Gateway 以极少的代码改动访问各提供商之间的数百个模型
* **透明定价**：token 无加价，并支持「自带密钥」
* **自动故障转移**：高可靠性，当主提供商不可用时请求会路由到备用提供商
* **低延迟**：通过 Vercel 的全球边缘网络实现低于 20ms 的路由延迟
* **智能缓存**：通过智能缓存降低成本并改善响应时间

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=vercel-ai-gateway\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=vercel-ai-gateway\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保你已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关详细说明，请参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Vercel AI Gateway

你需要在 Vercel 项目中设置 Vercel AI Gateway。请按照 [Vercel AI Gateway 设置指南](https://vercel.com/docs/ai-gateway) 配置你的网关。

将你的 API 密钥设置为环境变量：

```bash wordWrap
export VERCEL_AI_GATEWAY_URL="YOUR_VERCEL_AI_GATEWAY_URL"
export OPENAI_API_KEY="YOUR_OPENAI_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "VERCEL_AI_GATEWAY_URL" not in os.environ:
    os.environ["VERCEL_AI_GATEWAY_URL"] = input("Enter your Vercel AI Gateway URL: ")

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 记录 LLM 调用

由于 Vercel AI Gateway 提供与 OpenAI 兼容的 API，我们可以使用 [Opik OpenAI SDK 包装器](openai.md) 将 Vercel AI Gateway 调用自动记录为 Opik 中的 generation。

### 简单的 LLM 调用

```python wordWrap
import os
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create an OpenAI client with Vercel AI Gateway's base URL
client = OpenAI(
    api_key=os.environ["OPENAI_API_KEY"],
    base_url=os.environ["VERCEL_AI_GATEWAY_URL"]
)

# Wrap the client with Opik tracking
client = track_openai(client, project_name="vercel-ai-gateway-demo")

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

## 高级用法

### 与 `@track` 装饰器一起使用

如果你的 LLM 流水线中有多个步骤，可以使用 `@track` 装饰器为每个步骤记录 Trace。如果 Vercel AI Gateway 在其中某个步骤内被调用，该 LLM 调用会与对应的步骤关联：

```python wordWrap
import os
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create and wrap the OpenAI client with Vercel AI Gateway's base URL
client = OpenAI(
    api_key=os.environ["OPENAI_API_KEY"],
    base_url=os.environ["VERCEL_AI_GATEWAY_URL"]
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

@track(project_name="vercel-ai-gateway-demo")
def generate_and_refine(prompt: str):
    # First LLM call: Generate initial response
    initial = generate_response(prompt)
    
    # Second LLM call: Refine the response
    refined = refine_response(initial)
    
    return refined

# Example usage
result = generate_and_refine("Explain quantum computing in simple terms.")
```

该 Trace 会以层级 Span 展示嵌套的 LLM 调用。

## 进一步改进

如果你对改进 Vercel AI Gateway 集成有建议，请通过 [GitHub](https://github.com/comet-ml/opik/issues) 提交 issue 告知我们。