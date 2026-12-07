> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Google Gemini（Python）的 Opik 可观测性

> 从本文开始，将 Opik 集成到基于 Google Gemini 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[Gemini](https://aistudio.google.com/welcome) 是由 Google DeepMind 开发的多模态大语言模型系列。

## VertexAI 支持

Opik 同样支持 [Google VertexAI](https://cloud.google.com/vertex-ai?hl=en)，这是 Google 全托管的 AI 开发平台，可通过 `google-genai` 包访问 Gemini 模型。使用 VertexAI 时，你可以为 VertexAI 配置 `google-genai` 客户端，并沿用同一个 `track_genai` 包装器，从而无论使用直接的 Google AI API 还是 VertexAI 企业平台，都能跟踪并监控 Gemini 模型调用。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=gemini\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=gemini\&utm_campaign=opik) 即可获取 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保已安装 `opik` 与 `google-genai` 两个包：

```bash wordWrap
pip install opik google-genai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关以下内容的详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Gemini

要配置 Gemini，你需要准备 Gemini API Key。如何获取请参阅[以下文档页面](https://ai.google.dev/gemini-api/docs/api-key)。

你可以将其设置为环境变量：

```bash wordWrap
export GOOGLE_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "GOOGLE_API_KEY" not in os.environ:
    os.environ["GOOGLE_API_KEY"] = getpass.getpass("Enter your Gemini API key: ")
```

## 记录 LLM 调用

要将 LLM 调用记录到 Opik，需要用 `track_genai` 包装 Gemini 客户端。使用包装后的客户端发起调用时，所有调用都会记录到 Opik：

```python wordWrap
from google import genai
from opik.integrations.genai import track_genai

os.environ["OPIK_PROJECT_NAME"] = "gemini-integration-demo"

client = genai.Client()
gemini_client = track_genai(client)

prompt = """
Write a short two sentence story about Opik.
"""

response = gemini_client.models.generate_content(
    model="gemini-2.0-flash-001", contents=prompt
)
print(response.text)
```

![](../../_assets/images/c1b1d0a1f881-b8dd7e8b1c7a06d620db0d9163bb4225aa083c05e3a5d407109050a0d60175e3.webp)

## 与 VertexAI 配合使用

要将 Opik 与 VertexAI 配合使用，请为 VertexAI 配置 `google-genai` 客户端，然后用 `track_genai` 包装：

```python wordWrap
from google import genai
from opik.integrations.genai import track_genai

# Configure for VertexAI
PROJECT_ID = "your-project-id"
LOCATION = "us-central1"

client = genai.Client(vertexai=True, project=PROJECT_ID, location=LOCATION)
vertexai_client = track_genai(client)

# Set project name for organization
os.environ["OPIK_PROJECT_NAME"] = "vertexai-integration-demo"

# Use the wrapped client
response = vertexai_client.models.generate_content(
    model="gemini-2.0-flash-001",
    contents="Write a short story about AI observability."
)
print(response.text)
```

![](../../_assets/images/d60179102608-062a56870331fca5538257f013c352ecb2abcbd56befbab702aea1499262d022.webp)

## 高级用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 Trace。若 Gemini 在其中某个步骤内被调用，该 LLM 调用会关联到对应的步骤：

```python wordWrap
from opik import track

@track
def generate_story(prompt):
    response = gemini_client.models.generate_content(
        model="gemini-2.0-flash-001", contents=prompt
    )
    return response.text

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    response = gemini_client.models.generate_content(
        model="gemini-2.0-flash-001", contents=prompt
    )
    return response.text

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

现在可以在 UI 中查看该 Trace，层级化的 Span 展示了各步骤之间的关系：

![](../../_assets/images/19eabeb15e41-de1e9770330ec13379266bf4ef3780e6390713c0930ca40b8454f8683da448c5.webp)

## 多模态内容附件

`track_genai` 包装器会自动将多模态内容部分（图像、音频、视频）作为附件记录到你的 Trace 中。当你向 Gemini 模型发送图像或其他媒体时，这些内容会被捕获，并与 Trace 数据一起直接在 Opik UI 中查看。

这使得以下操作变得简单：

* 查看发送给模型的确切媒体内容
* 调试多模态提示词
* 为合规审计模型输入

## 视频生成（Veo）

`track_genai` 包装器还支持 Google 的 Veo 视频生成 API。当你生成视频时，Opik 会自动跟踪视频创建过程，并在你保存时把生成的视频作为附件记录。

```python wordWrap
import os
import time
import opik
from opik import track, opik_context
from opik.integrations.genai import track_genai
import google.genai as genai
from google.genai.types import HttpOptions, GenerateVideosConfig

os.environ["OPIK_PROJECT_NAME"] = "genai-video-demo"

# Configure for VertexAI (required for Veo)
client = genai.Client(
    vertexai=True,
    http_options=HttpOptions(api_version="v1"),
)
genai_client = track_genai(client)


@track
def generate_video(
    prompt: str,
    number_of_videos: int = 1,
    duration_seconds: int = 4,
    resolution: str = "720p",
    generate_audio: bool = False,
) -> dict:
    """Generate a video using Google's Veo model."""
    # Create video
    operation = genai_client.models.generate_videos(
        model="veo-3.1-fast-generate-preview",
        prompt=prompt,
        config=GenerateVideosConfig(
            duration_seconds=duration_seconds,
            resolution=resolution,
            generate_audio=generate_audio,
            number_of_videos=number_of_videos,
        ),
    )

    # Wait for completion
    with opik.start_as_current_span(name="wait_for_completion") as span:
        while not operation.done:
            time.sleep(10)
            operation = genai_client.operations.get(operation)
            result = {"name": operation.name, "done": operation.done}
            opik_context.update_current_span(output=result)

    # Download all videos if generation succeeded
    if operation.response and operation.response.generated_videos:
        output_paths = []
        for i, generated_video in enumerate(operation.response.generated_videos):
            output_path = f"output_video_{i}.mp4"
            generated_video.video.save(output_path)
            output_paths.append(output_path)
        result["output_paths"] = output_paths

    return result


# Generate videos
generate_video("A golden retriever playing in the snow", number_of_videos=2)
```

该 Trace 将展示完整的视频生成工作流，包括视频创建、轮询，以及作为附件生成的视频：

![](../../_assets/images/c1d7a1ec6640-2c4082c868cfcec3489f85661f0f1169e84ad8ada7f1f80ab16acb935fcfa1e4.webp)

## 成本跟踪

`track_genai` 包装器会自动跟踪所有受支持的 Google AI 模型的 Token 用量与成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* Token 用量详情
* 基于 Google AI 定价的每次请求成本
* Trace 总成本

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型与提供方的完整列表。