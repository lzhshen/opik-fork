> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 对 Straitly 进行可观测性

> 了解如何通过 OpenAI SDK 包装器将 Straitly 与 Opik 集成，从而追踪并评估跨 150+ 模型的 LLM 调用。

[Straitly](https://straitly.ai/) 是一个 AI 网关，为 150+ 模型（包括 Claude、GPT、Gemini、Grok 和 DeepSeek）提供唯一的 OpenAI 兼容 API Key 与 base URL。

## 网关概览

Straitly 为多模型应用提供单一的 OpenAI 兼容端点：

* **统一 API**：通过 `https://api.straitly.ai/v1`，使用 OpenAI SDK（Chat Completions 与 Responses）或 Anthropic Messages SDK 访问 150+ 模型。
* **即插即用迁移**：只需更新 base URL 与 API Key，即可切换现有 OpenAI SDK 代码。
* **自动故障转移**：当某个提供商出现故障时，请求会自动转移到提供同一模型的其他提供商。
* **按 Token 预付费计费**：使用预付费额度按 Token 付费，无订阅、无最低消费，失败请求不收费。

完整的受支持模型 ID 列表，请参阅 [Straitly 模型目录](https://straitly.ai/models)。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=straitly\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=straitly\&utm_campaign=opik)并获取 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已安装 `opik` 与 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管、Cloud 与 Enterprise** 配置
* **配置文件** 与环境变量

### 配置 Straitly

你需要一个 Straitly API Key，可在 [Straitly](https://straitly.ai/) 中创建（参见 [Straitly quickstart](https://straitly.ai/docs/quickstart)）。

将 API Key 设置为环境变量：

```bash wordWrap
export STRAITLY_API_KEY="YOUR_STRAITLY_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "STRAITLY_API_KEY" not in os.environ:
    os.environ["STRAITLY_API_KEY"] = getpass.getpass("Enter your Straitly API key: ")
```

## 记录 LLM 调用

由于 Straitly 提供 OpenAI 兼容 API，你可以使用 [Opik OpenAI SDK 包装器](openai.md) 将 Straitly 调用自动记录为 Opik 中的 generation。

### 简单 LLM 调用

```python wordWrap
import os
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create an OpenAI client pointed at Straitly's base URL
client = OpenAI(
    api_key=os.environ["STRAITLY_API_KEY"],
    base_url="https://api.straitly.ai/v1",
)

# Wrap the client with Opik tracking
client = track_openai(client, project_name="straitly-integration-demo")

# Make a chat completion request
response = client.chat.completions.create(
    model="deepseek/deepseek-v4-1-flash-1017",
    messages=[
        {"role": "system", "content": "You are a helpful AI assistant."},
        {"role": "user", "content": "What is the largest city in France?"},
    ],
)

print(response.choices[0].message.content)
```

## 进阶用法

### 配合 `@track` 装饰器使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器将嵌套的 Straitly 调用归组到单个 Trace 中：

```python wordWrap
import os
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

client = OpenAI(
    api_key=os.environ["STRAITLY_API_KEY"],
    base_url="https://api.straitly.ai/v1",
)
client = track_openai(client)


@track
def generate_response(prompt: str):
    response = client.chat.completions.create(
        model="deepseek/deepseek-v4-1-flash-1017",
        messages=[
            {"role": "system", "content": "You are a helpful AI assistant."},
            {"role": "user", "content": prompt},
        ],
    )
    return response.choices[0].message.content


@track
def refine_response(initial_response: str):
    response = client.chat.completions.create(
        model="claude-sonnet-5-5",
        messages=[
            {"role": "system", "content": "Summarize text clearly in one sentence."},
            {"role": "user", "content": f"Summarize this: {initial_response}"},
        ],
    )
    return response.choices[0].message.content


@track(project_name="straitly-integration-demo")
def generate_and_refine(prompt: str):
    initial = generate_response(prompt)
    return refine_response(initial)


result = generate_and_refine("Explain quantum computing in two sentences.")
print(result)
```

Trace 将把两次模型调用显示为 `generate_and_refine` Trace 下的嵌套 LLM Span。

## 进一步改进

如果你对改进 Straitly 集成有建议，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 Issue 告知我们。