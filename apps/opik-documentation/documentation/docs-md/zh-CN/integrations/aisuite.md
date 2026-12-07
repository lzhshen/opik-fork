> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# AISuite 的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 AISuite 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

本指南介绍如何将 Opik 与 aisuite Python SDK 集成。通过使用 opik 提供的 `track_aisuite` 方法，你可以轻松地在 Opik 项目中跟踪和评估 aisuite API 调用，因为 Opik 会自动记录输入提示词、所使用的模型、token 用量以及生成的响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=aisuite\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=aisuite\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已同时安装 `opik` 和 `aisuite` 包：

```bash wordWrap
pip install opik "aisuite[openai]"
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 AISuite

要配置 AISuite，你需要拥有自己的 OpenAI API Key。你可以在[此页面查找或创建 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或通过代码设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 记录 LLM 调用

为了将 LLM 调用记录到 Opik，你需要使用 `track_aisuite` 包装 AISuite 客户端。使用该包装后的客户端发起调用时，所有调用都会被记录到 Opik：

```python wordWrap
from opik.integrations.aisuite import track_aisuite
import aisuite as ai

client = track_aisuite(ai.Client(), project_name="aisuite-integration-demo")

messages = [
    {"role": "user", "content": "Write a short two sentence story about Opik."},
]

response = client.chat.completions.create(
    model="openai:gpt-4o",
    messages=messages,
    temperature=0.75
)
print(response.choices[0].message.content)
```

![](../../_assets/images/55f949c40418-011204f47e2a587292bf977efe2d5ff4eac5f64f0d5586d6431c187eac578996.webp)

## 高级用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器为每个步骤记录 Trace。如果 AISuite 在其中一个步骤中被调用，该 LLM 调用会关联到相应的步骤：

```python wordWrap
from opik import track
from opik.integrations.aisuite import track_aisuite
import aisuite as ai

client = track_aisuite(ai.Client(), project_name="aisuite-integration-demo")

@track
def generate_story(prompt):
    res = client.chat.completions.create(
        model="openai:gpt-3.5-turbo", messages=[{"role": "user", "content": prompt}]
    )
    return res.choices[0].message.content

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    res = client.chat.completions.create(
        model="openai:gpt-3.5-turbo", messages=[{"role": "user", "content": prompt}]
    )
    return res.choices[0].message.content

@track(project_name="aisuite-integration-demo")
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

现在可以在 UI 中查看该 Trace，层级化的 Span 展示了不同步骤之间的关系：

![](../../_assets/images/22a5a0da5028-a7e4412f1c40a355b802a226b2440d2ae4c57db6d318e6a4d7f30e6cf0f18655.webp)

## 支持的 aisuite 方法

`track_aisuite` 包装器支持以下 aisuite 方法：

* `aisuite.Client.chat.completions.create()`

如果你希望跟踪其他 aisuite 方法，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。