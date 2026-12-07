> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 BeeAI（Python）可观测性

> 从这里开始，将 Opik 集成到基于 BeeAI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试和优化。

[BeeAI](https://beeai.dev/) 是一个智能体框架，旨在简化 AI 智能体的开发，注重简洁性和性能。它提供了简洁的 API 用于构建智能体，内置对工具使用、对话管理的支持，并具备可扩展的架构。

BeeAI 的主要优势在于其轻量设计，无需不必要的复杂性即可轻松创建和部署 AI 智能体，同时保持适用于生产环境的强大能力。

![BeeAI 跟踪](../../_assets/images/67e0df9734c9-e43e8510c31ff7c97a4d695f3c8396049c291d67dee8fe766dd7f79335542c38.webp)

## 快速开始

要在 Opik 中使用 BeeAI 集成，你需要安装 BeeAI 以及所需的 OpenTelemetry 包：

```bash wordWrap
pip install beeai-framework openinference-instrumentation-beeai "beeai-framework[wikipedia]" opentelemetry-api opentelemetry-sdk opentelemetry-exporter-otlp
```

## 环境配置

根据你的 Opik 部署方式配置环境变量：

### Opik Cloud

如果使用 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### Enterprise 部署

如果使用 Opik 的 Enterprise 部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### 自托管实例

如果自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 在 BeeAI 中使用 Opik

为 BeeAI 配置 OpenTelemetry 插桩：

```python wordWrap
from opentelemetry import trace
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from openinference.instrumentation.beeai import (
    BeeAIInstrumentor,
)  # or SemanticKernelInstrumentor

# Configure the OTLP exporter for Opik
otlp_exporter = OTLPSpanExporter()


# Set up the tracer provider
trace.set_tracer_provider(TracerProvider())

trace.get_tracer_provider().add_span_processor(
    BatchSpanProcessor(otlp_exporter)  # OTLP for sending to Opik
)

# Instrument your framework
BeeAIInstrumentor().instrument()  # or SemanticKernelInstrumentor().instrument()

import asyncio
from beeai_framework.agents.react import ReActAgent
from beeai_framework.agents.types import AgentExecutionConfig
from beeai_framework.backend.chat import ChatModel
from beeai_framework.backend.types import ChatModelParameters
from beeai_framework.memory import TokenMemory
from beeai_framework.tools.search.wikipedia import WikipediaTool
from beeai_framework.tools.weather.openmeteo import OpenMeteoTool

# Initialize the language model
llm = ChatModel.from_name(
    "openai:gpt-4o-mini",  # or "ollama:granite3.3:8b" for local Ollama
    ChatModelParameters(temperature=0.7),
)

# Create tools for the agent
tools = [
    WikipediaTool(),
    OpenMeteoTool(),
]

# Create a ReAct agent with memory
agent = ReActAgent(llm=llm, tools=tools, memory=TokenMemory(llm))


# Run the agent
async def main():
    response = await agent.run(
        prompt="I'm planning a trip to Barcelona, Spain. Can you research key attractions and landmarks I should visit, and also tell me what the current weather conditions are like there?",
        execution=AgentExecutionConfig(
            max_retries_per_step=3, total_max_retries=10, max_iterations=5
        ),
    )
    print("Agent Response:", response.result.text)
    return response


# Run the example
if __name__ == "__main__":
    asyncio.run(main())
```

## 进一步改进

如果你对改进 BeeAI 集成有任何问题或建议，请在我们的 GitHub 仓库中[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。