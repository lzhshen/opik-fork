> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录媒体与附件

Opik 支持多模态 Trace，让你不仅能追踪 LLM 的文本输入与输出，
还能追踪图像、视频、音频以及任何其他媒体。

![](../../../_assets/images/579ed3c7ead8-99d85955ae6b263e219b27d9c0a9dee39ded4bb713ca6da0cad52ca9a3b70de3.webp)

## 大小限制

为保证写入快速可靠，Opik 对**内联**内容——即直接写入 Span/Trace 的 `input`、`output` 或 `metadata` 的内容——实施大小限制：

* **按字段（\~20 MB）：** 每个内联的非媒体 `input`/`output` 字段应保持在 \~20 MB 以下——同样的
  上限也适用于 `input` 与 `output` 的合计大小。较新的 Opik SDK 版本会在发送前于客户端截断过大的
  `input`/`output`（用截断标记替换并记录一条警告），从而让单个 Span 和 Trace 保持在限制内。`metadata` **不会**被截断——
  也要保持它足够小，因为它仍然计入下面的单请求限制。
* **按请求：** 单个写入批次的上限约为 **\~50 MB（压缩后）** 和
  **\~256 MB（未压缩）**；更大的请求会被拒绝并返回 `413`。

**Base64 编码内容单独处理，不受上述两项限制约束。** 当你在字段中嵌入较大的 base64 数据块时——
图像、音频、视频、PDF，以及其他可识别的格式（如 JSON）——SDK 会自动将任何大于 \~250 KB 的内容提取出来并作为附件上传

* 这是一次单独的上传，不属于 JSON 写入请求的一部分——因此单个嵌入值最大可达
  **100 MB**。参见下方的 [嵌入 base64 的大小限制](#嵌入-base64-的大小限制)。

附件是在不触碰这些限制的前提下保留大体积内容的推荐方式：不要把大负载内联嵌入 `input`/`output`，
而是将其作为附件记录（见下文）。完整负载通过对象存储保存，而你的 Trace 保持轻量。经验法则是：
摘要、Top-K 结果或 ID 内联记录，其他大体积内容一律作为附件。

## 记录附件

在 Python SDK 中，你可以使用 `Attachment` 类型向 Trace 添加文件。
附件可以是图像、视频、音频文件，或任何其他你想记录到 Opik 的文件。

每个附件由以下字段组成：

* `data`：文件路径、原始字节，或文件的 base64 编码字符串
* `file_name`：附件的可选名称（在使用原始字节且没有文件路径时必填）
* `content_type`：文件的内容类型，格式为 MIME 类型

随后可以使用 `opik_context.update_current_span` 和 `opik_context.update_current_trace`
方法将这些附件记录到 Trace 与 Span：

### 使用文件路径

最常见的附件记录方式是提供文件路径：

```python wordWrap
from opik import opik_context, track, Attachment

@track
def my_llm_agent(input):
    # LLM chain code
    # ...

    # Update the trace with a file path
    opik_context.update_current_trace(
        attachments=[
            Attachment(
                data="<path to the image>",
                content_type="image/png",
            )
        ]
    )

    return "World!"

print(my_llm_agent("Hello!"))
```

### 使用原始字节（类文件数据）

你也可以直接把原始字节传给附件。当你内存中已有文件内容（例如来自 API 响应、生成的内容或流式数据）
而不希望先写入磁盘时，这种方式很有用：

```python wordWrap
from opik import opik_context, track, Attachment

@track
def process_image(image_bytes: bytes):
    # Process the image
    # ...

    # Log the raw bytes as an attachment
    opik_context.update_current_trace(
        attachments=[
            Attachment(
                data=image_bytes,  # Raw bytes
                file_name="processed_image.png",  # Required for bytes
                content_type="image/png",
            )
        ]
    )

    return "Image processed!"

# Example: Reading a file into memory and logging it
with open("image.png", "rb") as f:
    image_data = f.read()

print(process_image(image_data))
```

> **注意**
>
> 使用原始字节时，Opik 会自动创建一个临时文件用于上传，并在附件上传完成后清理。
> 如果你没有指定 `content_type`，Opik 会尝试根据 `file_name` 推断，
> 若无法推断则默认为 `application/octet-stream`。

### 记录来自 HTTP 响应的图像

一个常见用例是记录从外部 API 或 URL 获取的图像：

```python wordWrap
import httpx
from opik import opik_context, track, Attachment

@track
def analyze_remote_image(image_url: str):
    # Fetch image from URL
    response = httpx.get(image_url)
    image_bytes = response.content
    content_type = response.headers.get("content-type", "image/jpeg")

    # Log the fetched image as an attachment
    opik_context.update_current_trace(
        attachments=[
            Attachment(
                data=image_bytes,
                file_name="remote_image.jpg",
                content_type=content_type,
            )
        ]
    )

    # Process the image...
    return "Image analyzed!"

# Analyze an image from a URL
result = analyze_remote_image("https://example.com/image.jpg")
```

### 记录生成的内容

你还可以记录动态生成的内容，例如图表或报告：

```python wordWrap
from opik import opik_context, track, Attachment
import json

@track
def generate_report(data: dict):
    # Generate a JSON report
    report_bytes = json.dumps(data, indent=2).encode("utf-8")

    opik_context.update_current_trace(
        attachments=[
            Attachment(
                data=report_bytes,
                file_name="report.json",
                content_type="application/json",
            )
        ]
    )

    return "Report generated!"
```

### 直接使用 Opik 客户端

你也可以直接使用 Opik 客户端记录附件，同时支持文件路径与原始字节：

```python wordWrap
import opik
from opik import Attachment

client = opik.Opik()

# Create a trace
trace = client.trace(
    name="my-trace",
    input={"query": "Process this data"},
    project_name="my-project",
)

# Log attachment with file path
span_with_file = client.span(
    trace_id=trace.id,
    name="file-attachment-span",
    attachments=[
        Attachment(
            data="/path/to/document.pdf",
            content_type="application/pdf",
        )
    ],
)

# Log attachment with raw bytes
binary_data = b"Hello, this is binary content!"
span_with_bytes = client.span(
    trace_id=trace.id,
    name="bytes-attachment-span",
    attachments=[
        Attachment(
            data=binary_data,
            file_name="data.bin",
            content_type="application/octet-stream",
        )
    ],
)

client.flush()
```

附件会上传到 Opik 平台，并可在 UI 中预览和下载。

![](../../../_assets/images/579ed3c7ead8-99d85955ae6b263e219b27d9c0a9dee39ded4bb713ca6da0cad52ca9a3b70de3.webp)

> **注意**
>
> 要在 UI 中预览附件，你需要为附件提供受支持的内容类型。我们支持以下内容类型：
>
> * 图像：`image/jpeg`、`image/png`、`image/gif` 和 `image/svg+xml`
> * 视频：`video/mp4` 和 `video/webm`
> * 音频：`audio/wav`、`audio/vorbis` 和 `audio/x-wav`
> * 文本：`text/plain` 和 `text/markdown`
> * PDF：`application/pdf`
> * 其他：`application/json` 和 `application/octet-stream`

## 以编程方式管理附件

你也可以使用 [`AttachmentClient`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/AttachmentClient.html) 以编程方式管理附件：

```python wordWrap
import opik

opik_client = opik.Opik()
attachment_client = opik_client.get_attachment_client()

# Get list of attachments
attachments_details = attachment_client.get_attachment_list(
    project_name="my-project",
    entity_id="some-trace-uuid-7",
    entity_type="trace"
)

# Download an attachment
attachment_data = attachment_client.download_attachment(
    project_name="my-project",
    entity_type="trace",
    entity_id="some-trace-uuid-7",
    file_name="report.pdf",
    mime_type="application/pdf"
)

# Upload a new attachment
attachment_client.upload_attachment(
    project_name="my-project",
    entity_type="trace", 
    entity_id="some-trace-uuid-7",
    file_path="/path/to/document.pdf"
)
```

## 预览 base64 编码图像与图像 URL

Opik 会自动识别记录到平台的 base64 编码图像和 URL；
一旦检测到图像，我们会隐藏该字符串以使内容更易读，并在 UI 中显示图像。
这适用于 Trace 视图、数据集视图和实验视图。

例如，如果你使用 OpenAI SDK，并向模型以 URL 形式传入图像，
Opik 会自动检测到它并在 UI 中显示该图像：

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Make sure to wrap the OpenAI client to enable Opik tracing
client = track_openai(OpenAI())

response = client.chat.completions.create(
  model="gpt-4o-mini",
  messages=[
    {
      "role": "user",
      "content": [
        {"type": "text", "text": "What's in this image?"},
        {
          "type": "image_url",
          "image_url": {
            "url": "https://upload.wikimedia.org/wikipedia/commons/thumb/d/dd/Gfp-wisconsin-madison-the-nature-boardwalk.jpg/2560px-Gfp-wisconsin-madison-the-nature-boardwalk.jpg",
          },
        },
      ],
    }
  ],
  max_tokens=300,
)

print(response.choices[0])
```

![](../../../_assets/images/b94721575be0-b28450e12ff7f45f2e58ce32b39edb07a359baf00ec7eb23dbcd8edd0a5e824e.webp)

## 嵌入附件

当你直接把 base64 编码的媒体嵌入 Trace/Span 的 `input`、`output` 或 `metadata` 字段时，Opik 会自动优化存储与读取以提升性能。

### 工作原理

对于大于 250KB 的 base64 编码内容，Opik 会自动提取并单独存储。此过程是透明的——你无需修改代码。

之后检索 Trace 或 Span 时，默认会自动包含这些附件。若需要更快的查询且不需要附件数据，请使用 `strip_attachments=true` 参数。

### 嵌入 base64 的大小限制

Opik Cloud 支持每个字段最大 **100MB** 的嵌入附件。该限制适用于 `input`、`output` 或 `metadata` 字段中的单个 base64 字符串值，并且与上文的[内联字段/请求限制](#大小限制)相互独立——因为大于 \~250KB 的 base64 媒体会被提取并作为附件上传，而不是内联发送。

> **注意**
>
> Base64 编码会使文件大小增加约 33%。例如，一个 75MB 的视频在 base64 编码后约为 \~100MB。

如果你需要处理更大的文件：

1. **使用 Attachment API** —— 通过 `AttachmentClient` 单独上传文件（对于大于 50MB 的文件推荐此方式）。参见[以编程方式管理附件](#以编程方式管理附件)

2. **联系我们** —— 如需更高的限制，请[与我们联系](https://www.comet.com/site/about-us/contact-us/)

3. **自托管 Opik** —— 配置你自己的限制。参见[自托管指南](../../self-host/overview.md)

### 最佳实践

* 直接嵌入较小的文件——Opik 能高效处理它们
* 对于大于 50MB 的文件，使用 Attachment API 以获得更好的性能
* 查询时若不需要附件数据，请使用 `strip_attachments=true`

## 下载附件

你可以通过两种方式下载附件：

1. **从 UI**：将鼠标悬停在附件上，点击下载图标
2. **以编程方式**：按上述示例使用 `AttachmentClient`

> **提示**
>
> 如果你希望我们支持更多图像格式，请在 [Github](https://github.com/comet-ml/opik/issues/new/choose) 上告诉我们。