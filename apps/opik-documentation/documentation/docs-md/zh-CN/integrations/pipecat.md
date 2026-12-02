> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Pipecat 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Pipecat 的实时语音智能体应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Pipecat](https://github.com/pipecat-ai/pipecat) 是一个开源 Python 框架，用于构建实时语音与多模态对话式 AI 智能体。它由 Daily 开发，支持完全可编程的 AI 语音智能体以及多模态交互，是开发者构建对话式 AI 系统的灵活方案。

本指南说明如何将 Opik 与 Pipecat 集成，以实现实时语音智能体的可观测性与追踪，从而在 Opik 仪表盘中监控、调试并优化你的 Pipecat 智能体。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=pipecat\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=pipecat\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

![](../../_assets/images/7391507c54ca-e0255a70fb119731e60c84d4c71070dec37476872a69213e4b3f5714246ed7e4.webp)

## 快速开始

要在 Opik 中使用 Pipecat 集成，你需要安装 Pipecat 及所需的 OpenTelemetry 包：

```bash wordWrap
pip install pipecat-ai[daily,webrtc,silero,cartesia,deepgram,openai,tracing] opentelemetry-exporter-otlp-proto-http websockets
```

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

### 企业版部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

## 将 Opik 与 Pipecat 配合使用

基础示例需要一个 OpenAI API key。你可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_OPENAI_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

通过设置 OpenTelemetry 埋点并配置 pipeline task，在 Pipecat 应用中启用追踪。有关 Pipecat OpenTelemetry 实现的完整说明，请参阅[官方 Pipecat OpenTelemetry 文档](https://docs.pipecat.ai/server/utilities/opentelemetry)：

```python wordWrap
# Initialize OpenTelemetry with the http exporter
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from pipecat.utils.tracing.setup import setup_tracing

# Configured automatically from .env
exporter = OTLPSpanExporter()

setup_tracing(
    service_name="pipecat-demo",
    exporter=exporter,
)

# Enable tracing in your PipelineTask
task = PipelineTask(
    pipeline,
    params=PipelineParams(
        allow_interruptions=True,
        enable_metrics=True,  # Required for some service metrics
    ),
    enable_tracing=True,  # Enables both turn and conversation tracing
    conversation_id="customer-123",  # Optional - will auto-generate if not provided
)
```

## Trace 结构

Pipecat 按照对话的自然结构对 Trace 进行层级组织，详见其 [OpenTelemetry 指南](https://docs.pipecat.ai/server/utilities/opentelemetry)：

```
Conversation (conversation_id)
├── turn
│   ├── stt (Speech-to-Text)
│   ├── llm (Language Model)
│   └── tts (Text-to-Speech)
└── turn
    ├── stt
    ├── llm
    └── tts
```

该结构让你可以追踪对话的完整生命周期，并度量各个轮次与服务的延迟。

## 理解 Trace

基于 Pipecat 的 [OpenTelemetry 实现](https://docs.pipecat.ai/server/utilities/opentelemetry)，Trace 包含：

* **对话 Span**：带有对话 ID 和类型的顶层 Span
* **轮次 Span**：各个对话轮次，包含轮次编号、时长与中断状态
* **服务 Span**：详细的服务操作，附带丰富属性：
  * **LLM 服务**：模型、输入/输出 token、响应文本、工具配置、TTFB 指标
  * **TTS 服务**：音色 ID、字符数、合成文本、TTFB 指标
  * **STT 服务**：转写文本、语言检测、语音活动检测
* **性能指标**：每项服务的首字节时间（TTFB）与处理时长

## 查看结果

当你的 Pipecat 应用被 Opik 追踪后，你可以在 Opik UI 中查看 OpenTelemetry Trace。你将看到：

* Pipecat 发送的层级化对话与轮次结构
* 带 Pipecat 所提供属性的服务级 Span（LLM token、TTS 字符数、STT 转写）
* Pipecat 提供的处理时长与首字节时间等性能指标
* 标准的 OpenTelemetry Trace 可视化与搜索能力

### 获取帮助

* 查看 [Pipecat OpenTelemetry 文档](https://docs.pipecat.ai/server/utilities/opentelemetry)，了解追踪设置与配置
* 参阅 [OpenTelemetry Python 文档](https://opentelemetry.io/docs/instrumentation/python/)，了解通用 OTEL 设置
* 访问 [Pipecat GitHub 仓库](https://github.com/pipecat-ai/pipecat)，查看框架相关问题
* 查看 Opik 文档，了解 Trace 查看与 OpenTelemetry 端点配置

## 后续改进

如果你希望我们改进此集成，请在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。