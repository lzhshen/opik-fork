> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 对 Smolagents 进行可观测性

> 从这里开始，将 Opik 集成到基于 Smolagents 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[Smolagents](https://huggingface.co/docs/smolagents/en/index) 是 HuggingFace 推出的框架，可用于创建具备多种能力的 AI 智能体。

该框架提供了一种简单的方式来构建智能体，使其能够执行编码、网页搜索等任务，并内置对多种工具与 LLM 提供商的支持。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=smolagents\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=smolagents\&utm_campaign=opik)并获取 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要在 Opik 中使用 Smolagents 集成，你需要安装 Smolagents 以及所需的 OpenTelemetry 包：

```bash wordWrap
pip install --upgrade opik 'smolagents[telemetry,toolkit]' opentelemetry-sdk opentelemetry-exporter-otlp
```

### 配置 Smolagents

要使用 Smolagents，你需要配置 LLM 提供商的 API Key。本示例使用 OpenAI。你可以[在这些页面中查找或创建 API Key](https://platform.openai.com/settings/organization/api-keys)：

你可以将它们设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

### 配置 OpenTelemetry

你需要设置以下环境变量，以配置 OpenTelemetry 将数据发送到 Opik：

#### Opik Cloud

如果你使用 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 你也可以将 `Comet-Workspace` 参数改为其他值，以便将数据记录到不同的工作区。

#### 企业版部署

如果你使用 Opik 企业版部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 你也可以将 `Comet-Workspace` 参数改为其他值，以便将数据记录到不同的工作区。

#### 自托管实例

如果你自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 若要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 在 Smolagents 中使用 Opik

要追踪你的 Smolagents 应用，需要配置 OpenTelemetry 对该框架进行插桩：

```python wordWrap
# Import telemetry components
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import SimpleSpanProcessor

# Import SmolAgents instrumentation
from openinference.instrumentation.smolagents import SmolagentsInstrumentor

# Import OTLP exporter
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter

# Set up the tracer provider with span processor
trace_provider = TracerProvider()
trace_provider.add_span_processor(
    SimpleSpanProcessor(OTLPSpanExporter())
)

# Instrument SmolAgents
SmolagentsInstrumentor().instrument(tracer_provider=trace_provider)

# Now use SmolAgents as usual
from smolagents import CodeAgent, WebSearchTool, OpenAIServerModel

model = OpenAIServerModel(model_id="gpt-4o")
agent = CodeAgent(
    tools=[WebSearchTool()],
    model=model,
    stream_outputs=True
)

agent.run("How many seconds would it take for a leopard at full speed to run through Pont des Arts?")
```

![Smolagents Trace 追踪](../../_assets/images/87104a86f7dc-5b116a8944ec6322262ccd79a27c1ab91866efdff6309bd1bc42c28f840ab59c.webp)

## 进一步改进

如果你希望我们改进此集成，只需在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。