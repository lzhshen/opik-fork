> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 OpenAI (Python)

> 从这里开始，将 Opik 集成到基于 OpenAI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

> **提示**
>
> 如果你使用的是 OpenAI 的 Agents 框架，建议改用 [OpenAI Agents 集成](openai_agents.md)。

本指南介绍如何将 Opik 与 OpenAI Python SDK 集成。通过使用 opik 提供的 `track_openai` 方法，你可以轻松地在 Opik 项目中跟踪和评估 OpenAI API 调用，因为 Opik 会自动记录输入提示词、所使用的模型、token 用量以及生成的响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=openai\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=openai\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，请确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 OpenAI

要配置 OpenAI，你需要有 OpenAI API Key。你可以在[此页面查找或创建 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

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

为了将 LLM 调用记录到 Opik，你需要使用 `track_openai` 包装 OpenAI 客户端。使用该包装后的客户端发起调用时，所有调用都会被记录到 Opik：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI
import os

os.environ["OPIK_PROJECT_NAME"] = "openai-integration-demo"

client = OpenAI()
openai_client = track_openai(client)

prompt = """
Write a short two sentence story about Opik.
"""

completion = openai_client.chat.completions.create(
    model="gpt-3.5-turbo",
    messages=[{"role": "user", "content": prompt}]
)

print(completion.choices[0].message.content)
```

![](../../_assets/images/a624e213346a-c129d46db91474d4adeae8d99a6eabc50bca72cab1c7a016951bf8dd800419d2.webp)

## 进阶用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 Trace。如果 OpenAI 在其中某个步骤内被调用，该 LLM 调用会关联到对应步骤：

```python wordWrap
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

os.environ["OPIK_PROJECT_NAME"] = "openai-integration-demo"

client = OpenAI()
openai_client = track_openai(client)

@track
def generate_story(prompt):
    res = openai_client.chat.completions.create(
        model="gpt-3.5-turbo", messages=[{"role": "user", "content": prompt}]
    )
    return res.choices[0].message.content

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    res = openai_client.chat.completions.create(
        model="gpt-3.5-turbo", messages=[{"role": "user", "content": prompt}]
    )
    return res.choices[0].message.content

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

现在可以在 UI 中查看该 Trace，层级化的 Span 会展示不同步骤之间的关系：

![](../../_assets/images/80c65f0350c7-e0440b1da1b17e09a1b5c1dac0e1791e389eb887ba95f96fb4f8bc658fbfcfbc.webp)

### 设置服务商名称

OpenAI SDK 常被用作其他 OpenAI 兼容 API 的客户端（Together、OpenRouter、vLLM、DeepSeek 等）。在这种情况下，每个 LLM Span 上记录的服务商默认为客户端 base URL 的主机名，并不总是具有描述性。你可以通过向 `track_openai` 传入 `provider` 来覆盖它：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# OpenAI client pointing to an OpenAI-compatible provider
client = OpenAI(api_key="<DeepSeek API Key>", base_url="https://api.deepseek.com")

# Record "deepseek" as the provider on every LLM span
client = track_openai(client, provider="deepseek")
```

`provider` 可以是任意字符串，也可以是 Opik 通过 `opik.LLMProvider` 枚举识别的、用于成本跟踪的服务商之一：

```python wordWrap
from opik import LLMProvider
from opik.integrations.openai import track_openai

client = track_openai(client, provider=LLMProvider.ANTHROPIC)
```

> **提示**
>
> 设置 `provider` 只会改变 Span 上的服务商标签。token 用量始终按 OpenAI 的 usage 格式解析，因为 `track_openai` 是为 OpenAI 的请求/响应结构设计的。

## 使用 Azure OpenAI

OpenAI 集成同样支持 Azure OpenAI Services。要使用 Azure OpenAI，请用 Azure 配置初始化客户端，然后像标准 OpenAI 客户端一样与 `track_openai` 配合使用：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import AzureOpenAI

# gets the API Key from environment variable AZURE_OPENAI_API_KEY
azure_client = AzureOpenAI(
    # https://learn.microsoft.com/azure/ai-services/openai/reference#rest-api-versioning
    api_version="2023-07-01-preview",
    # https://learn.microsoft.com/azure/cognitive-services/openai/how-to/create-resource?pivots=web-portal#create-a-resource
    azure_endpoint="https://example-endpoint.openai.azure.com",
)
azure_client = track_openai(azure_client)

completion = azure_client.chat.completions.create(
    model="deployment-name",  # e.g. gpt-35-instant
    messages=[
        {
            "role": "user",
            "content": "How do I output all files in a directory using Python?",
        },
    ],
)
```

## 成本跟踪

`track_openai` 包装器会自动跟踪所有受支持 OpenAI 模型的 token 用量与成本。

成本信息会自动采集并显示在 Opik UI 中，包括：

* Token 用量详情
* 基于 OpenAI 定价的每请求成本
* Trace 总成本

> **提示**
>
> 在[受支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型与服务商的完整列表。

## 使用 `thread_id` 将 Trace 分组为对话线程

Opik 中的线程是通过唯一的 `thread_id` 分组在一起的 Trace 集合。

`thread_id` 可以作为参数传给 OpenAI 客户端，用于将所有 Trace 归入同一个线程。

```python wordWrap
import openai

from opik.integrations.openai import track_openai

client = openai.OpenAI()
wrapped_client = track_openai(
    openai_client=client,
    project_name="opik_args demo",
)
messages = [
    {"role": "system", "content": "You are a helpful assistant."},
    {"role": "user", "content": "What is Opik?"},
]

_ = wrapped_client.responses.create(
    model="gpt-4o-mini",
    input=messages,
    opik_args={"trace": {"thread_id": "f174a"}}
)
```

关于记录对话聊天的更多信息，请参阅[记录对话](../tracing/advanced/log_chat_conversations.md)章节。

## Decisions API

`track_openai` 包装器还会跟踪 OpenAI 的 [Decisions API](https://developers.openai.com/api/docs/guides/decisions)，该 API 以校准后的概率（而非自由文本）回答关于输入的类型化问题。它要求 `openai>=3.26.0`。

```python
from opik.integrations.openai import track_openai
from openai import OpenAI

client = track_openai(OpenAI())

decision = client.decisions.create(
    model="gpt-6-luna",
    input="I was charged twice for my subscription this month!",
    questions=[
        {
            "name": "is_complaint",
            "type": "predicate",
            "instructions": "Is the customer complaining?",
        },
        {
            "name": "topic",
            "type": "choice",
            "instructions": "What is the message about?",
            "choices": [{"value": "billing"}, {"value": "shipping"}, {"value": "other"}],
        },
    ],
)
```

每次调用都会记录为一个名为 `decisions_create` 的 LLM Span，`input` 和 `questions` 作为 Span 输入，返回的 `answers` 作为 Span 输出，并记录 token 用量。

## 视频生成（Sora）

`track_openai` 包装器还支持 OpenAI 的视频生成 API（Sora）。生成视频时，Opik 会自动跟踪视频创建过程，并在你通过客户端 API 下载时将生成的视频作为附件记录。

```python wordWrap
import os
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

os.environ["OPIK_PROJECT_NAME"] = "openai-video-demo"

client = OpenAI()
tracked_client = track_openai(client)


@track
def generate_video(prompt: str) -> dict:
    """Generate a video using OpenAI's Sora model."""
    # Create video and wait for completion
    video = tracked_client.videos.create_and_poll(
        model="sora-2",
        prompt=prompt,
    )

    result = {"id": video.id, "status": video.status}

    # Download the video if generation succeeded
    # If OpenAI moderation rejected your request - you'll see it in the create_and_poll span output
    if video.status == "completed":
        content = tracked_client.videos.download_content(video_id=video.id)
        content.write_to_file("output_video.mp4")
        result["output_path"] = "output_video.mp4"

    return result


# Generate a video
generate_video("A golden retriever playing in the snow")
```

该 Trace 会展示完整的视频生成工作流，包括视频创建、轮询、下载，以及作为附件的生成视频：

![](../../_assets/images/d9b868357145-ffba319ffbf1e0d7df9cb449a51e0718efb7cf10929e2767443b9c343d268749.webp)

> **提示**
>
> `videos.retrieve` 方法有意不被跟踪，因为 `poll` 方法内部会发起大量 retrieve 调用，会在 Trace 中产生过多噪声。如果你需要跟踪 retrieve 调用（例如不使用 `poll` 而手动检查进度），可以自行装饰该方法：
>
> ```python wordWrap
> tracked_client.videos.retrieve = opik.track(name="videos.retrieve")(
>     tracked_client.videos.retrieve
> )
> ```

## 支持的 OpenAI 方法

`track_openai` 包装器支持以下 OpenAI 方法：

* `openai_client.chat.completions.create()`，包括支持 stream=True 模式。
* `openai_client.beta.chat.completions.parse()`
* `openai_client.beta.chat.completions.stream()`
* `openai_client.responses.create()`
* `openai_client.decisions.create()`
* `openai_client.videos.create()`
* `openai_client.videos.create_and_poll()`
* `openai_client.videos.poll()`
* `openai_client.videos.download_content()`
* `openai_client.videos.list()`
* `openai_client.videos.delete()`

如果你想跟踪其他 OpenAI 方法，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告诉我们。