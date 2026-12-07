> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Agno

> 从这里开始，将 Opik 集成到基于 Agno 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Agno](https://github.com/agno-agi/agno) 是一个轻量、高性能的 AI 智能体构建库。

Agno 的主要优势在于其极低的开销和高效的执行，因此它非常适合性能至关重要的生产环境，同时保持智能体开发的简洁性。

![Agno tracing](../../_assets/images/76c332178d15-1153f16782e5167cf5a46c328c99672036d57274acc2fe43a6ab044284b2918c.webp)

## 快速开始

要将 Agno 集成与 Opik 搭配使用，需要先安装以下软件包：

```bash wordWrap
pip install -U agno openai opentelemetry-sdk opentelemetry-exporter-otlp openinference-instrumentation-agno yfinance
```

此外，还需要设置以下环境变量来配置 OpenTelemetry 集成：

### Opik Cloud

如果使用的是 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### Enterprise 部署

如果使用的是 Opik 的 Enterprise 部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### 自托管实例

如果自行托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 要将 Trace 记录到指定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 将 Opik 与 Agno 搭配使用

下面的示例展示了如何将 Agno 集成与 Opik 搭配使用：

```python wordWrap
from agno.agent import Agent
from agno.models.openai import OpenAIChat
from agno.tools.yfinance import YFinanceTools
from openinference.instrumentation.agno import AgnoInstrumentor
from opentelemetry import trace as trace_api
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import SimpleSpanProcessor

# Configure the tracer provider
tracer_provider = TracerProvider()
tracer_provider.add_span_processor(SimpleSpanProcessor(OTLPSpanExporter()))
trace_api.set_tracer_provider(tracer_provider=tracer_provider)

# Start instrumenting agno
AgnoInstrumentor().instrument()

# Create and configure the agent
agent = Agent(
    name="Stock Price Agent",
    model=OpenAIChat(id="gpt-4o-mini"),
    tools=[YFinanceTools()],
    instructions="You are a stock price agent. Answer questions in the style of a stock analyst.",
    debug_mode=True,
)

# Use the agent
agent.print_response("What is the current price of Apple?")
```

## 后续改进

如果希望帮助我们改进此集成，只需在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。