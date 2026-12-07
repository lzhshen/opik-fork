> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 追踪 Instructor 的结构化输出

> 从这里开始，将 Opik 集成到你的 Instructor 生成式 AI 应用中，实现结构化输出追踪、Schema 校验监控和 LLM 调用可观测性。

[Instructor](https://github.com/instructor-ai/instructor) 是一个用于处理 LLM 结构化输出的 Python 库，
构建于 Pydantic 之上。它提供了一种简单的方式来管理 Schema 校验、重试和流式响应。

本指南将展示如何将 Opik 与 Instructor 集成，使所有 Instructor 调用都作为 trace 记录到 Opik 中。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=instructor\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=instructor\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已安装 `opik` 和 `instructor`：

```bash wordWrap
pip install opik instructor
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Instructor

要使用 Instructor，你需要配置 LLM 提供商的 API key。本示例将使用 OpenAI、Anthropic 和 Gemini。你可以在[这些页面上查找或创建 API key](https://platform.openai.com/settings/organization/api-keys)：

可以将它们设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
export ANTHROPIC_API_KEY="YOUR_API_KEY"
export GOOGLE_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")

if "ANTHROPIC_API_KEY" not in os.environ:
    os.environ["ANTHROPIC_API_KEY"] = getpass.getpass("Enter your Anthropic API key: ")

if "GOOGLE_API_KEY" not in os.environ:
    os.environ["GOOGLE_API_KEY"] = getpass.getpass("Enter your Google API key: ")
```

## 将 Opik 与 Instructor 库配合使用

为了将 Instructor 的 trace 记录到 Opik，我们将对 `instructor` 库进行 patch。这样每次 LLM 调用都会记录到 Opik 平台。

对于所有集成，我们都会先给 LLM 客户端添加追踪，然后再传给 Instructor 库：

```python wordWrap
from opik.integrations.openai import track_openai
import instructor
from pydantic import BaseModel
from openai import OpenAI

# We will first create the OpenAI client and add the `track_openai`
# method to log data to Opik
openai_client = track_openai(OpenAI())

# Patch the OpenAI client for Instructor
client = instructor.from_openai(openai_client)

# Define your desired output structure
class UserInfo(BaseModel):
    name: str
    age: int

user_info = client.chat.completions.create(
    model="gpt-4o-mini",
    response_model=UserInfo,
    messages=[{"role": "user", "content": "John Doe is 30 years old."}],
)

print(user_info)
```

借助 `track_openai` 方法，所有发往 OpenAI 的调用都会记录到 Opik 平台。如果你同时使用了 `opik.track` 装饰器，这种方式同样适用，它会自动将 Instructor 发起的 LLM 调用记录到相关的 trace 中。

![](../../_assets/images/b70865e33e98-e5eab0f3516719fda2da8842fc576fb46e642b731a8235689bc43e10de0360d5.webp)

## 与其他 LLM 提供商集成

instructor 库除 OpenAI 外还支持众多 LLM 提供商，包括：Anthropic、AWS Bedrock、Gemini 等。Opik 也支持其中的大多数提供商。

以下是集成不同提供商所需的代码片段：

### Anthropic

```python wordWrap
from opik.integrations.anthropic import track_anthropic
import instructor
from anthropic import Anthropic

# Add Opik tracking
anthropic_client = track_anthropic(Anthropic())

# Patch the Anthropic client for Instructor
client = instructor.from_anthropic(
    anthropic_client, mode=instructor.Mode.ANTHROPIC_JSON
)

user_info = client.chat.completions.create(
    model="claude-sonnet-4-6",
    response_model=UserInfo,
    messages=[{"role": "user", "content": "John Doe is 30 years old."}],
    max_tokens=1000,
)

print(user_info)
```

### Gemini

```python wordWrap
from opik.integrations.genai import track_genai
import instructor
from google import genai

# Add Opik tracking
gemini_client = track_genai(genai.Client())

# Patch the GenAI client for Instructor
client = instructor.from_genai(
    gemini_client, mode=instructor.Mode.GENAI_STRUCTURED_OUTPUTS
)

user_info = client.chat.completions.create(
    model="gemini-2.0-flash-001",
    response_model=UserInfo,
    messages=[{"role": "user", "content": "John Doe is 30 years old."}],
)

print(user_info)
```

你可以通过[他们的文档](https://python.useinstructor.com/)了解更多关于 Instructor 库的使用方法。