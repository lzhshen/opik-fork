> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 对 Semantic Kernel（Python）进行可观测性

> 从这里开始，将 Opik 集成到基于 Semantic Kernel 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[Semantic Kernel](https://github.com/microsoft/semantic-kernel) 是微软推出的强大开源 SDK。它便于将 LLM 与 C#、Python、Java 等流行编程语言结合使用。Semantic Kernel 通过无缝整合 AI 服务、数据源与自定义逻辑，帮助开发者构建复杂的 AI 应用，加速交付企业级 AI 解决方案。

在[官方文档](https://learn.microsoft.com/en-us/semantic-kernel/overview/)中了解更多关于 Semantic Kernel 的内容。

![Semantic Kernel 集成](../../_assets/images/7ceff646999d-3a7db88e7d601f229767a72177bd6c35b0a5a0f954be25ba2586479bec840342.webp)

## 快速开始

要在 Opik 中使用 Semantic Kernel 集成，你需要安装 Semantic Kernel 以及所需的 OpenTelemetry 包：

```bash wordWrap
pip install semantic-kernel opentelemetry-exporter-otlp-proto-http
```

## 环境配置

根据你的 Opik 部署方式配置环境变量：

### Opik Cloud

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

### 企业版部署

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

### 自托管实例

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

## 在 Semantic Kernel 中使用 Opik

> **警告**
>
> **重要：** 默认情况下，Semantic Kernel 不会为 AI 连接器生成 Span，因为这些 Span 包含实验性的 `gen_ai` 属性。你**必须**设置以下环境变量之一以启用遥测：
>
> * `SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS_SENSITIVE=true` - 包含**敏感数据**（提示词与补全）
> * `SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS=true` - **仅包含非敏感数据**（模型名称、操作名称、Token 用量）
>
> 若未设置其中任一变量，则不会生成任何 AI 连接器 Span。
>
> 更多细节请参阅[微软 Semantic Kernel 环境变量文档](https://learn.microsoft.com/en-us/semantic-kernel/concepts/enterprise-readiness/observability/telemetry-with-console?tabs=Powershell-CreateFile%2CEnvironmentFile\&pivots=programming-language-python#environment-variables)。

Semantic Kernel 内置 OpenTelemetry 支持。启用遥测并配置 OTLP 导出器：

```python wordWrap
import asyncio
import os

# REQUIRED: Enable Semantic Kernel diagnostics
# Option 1: Include sensitive data (prompts and completions)
os.environ["SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS_SENSITIVE"] = (
    "true"
)

# Option 2: Hide sensitive data (prompts and completions)
# os.environ["SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS"] = "true"

from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.semconv.resource import ResourceAttributes
from opentelemetry.trace import set_tracer_provider
from semantic_kernel import Kernel
from semantic_kernel.connectors.ai.function_choice_behavior import (
    FunctionChoiceBehavior,
)
from semantic_kernel.connectors.ai.open_ai import OpenAIChatCompletion
from semantic_kernel.connectors.ai.prompt_execution_settings import (
    PromptExecutionSettings,
)
from semantic_kernel.functions.kernel_arguments import KernelArguments
from semantic_kernel.functions.kernel_function_decorator import kernel_function


class BookingPlugin:
    @kernel_function(
        name="find_available_rooms",
        description="Find available conference rooms for today.",
    )
    def find_available_rooms(
        self,
    ) -> list[str]:
        return ["Room 101", "Room 201", "Room 301"]

    @kernel_function(
        name="book_room",
        description="Book a conference room.",
    )
    def book_room(self, room: str) -> str:
        return f"Room {room} booked."


def set_up_tracing():
    # Create a resource to represent the service/sample
    resource = Resource.create(
        {ResourceAttributes.SERVICE_NAME: "semantic-kernel-app"}
    )

    exporter = OTLPSpanExporter()

    # Initialize a trace provider for the application. This is a factory for creating tracers.
    tracer_provider = TracerProvider(resource=resource)
    # Span processors are initialized with an exporter which is responsible
    # for sending the telemetry data to a particular backend.
    tracer_provider.add_span_processor(BatchSpanProcessor(exporter))
    # Sets the global default tracer provider
    set_tracer_provider(tracer_provider)


# This must be done before any other telemetry calls
set_up_tracing()


async def main():
    # Create a kernel and add a service
    kernel = Kernel()
    kernel.add_service(OpenAIChatCompletion(ai_model_id="gpt-4.1"))
    kernel.add_plugin(BookingPlugin(), "BookingPlugin")

    answer = await kernel.invoke_prompt(
        "Reserve a conference room for me today.",
        arguments=KernelArguments(
            settings=PromptExecutionSettings(
                function_choice_behavior=FunctionChoiceBehavior.Auto(),
            ),
        ),
    )
    print(answer)


if __name__ == "__main__":
    asyncio.run(main())
```

> **提示**
>
> **如何在两个环境变量之间选择：**
>
> * 如果你希望完整查看 LLM 交互，包括实际的提示词与响应，请使用 `SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS_SENSITIVE=true`。这适用于调试与开发。
>
> * 在生产环境中，如果你希望避免记录敏感数据，同时仍采集 Token 用量、模型名称和操作性能等重要指标，请使用 `SEMANTICKERNEL_EXPERIMENTAL_GENAI_ENABLE_OTEL_DIAGNOSTICS=true`。

## 进一步改进

如果你对改进 Semantic Kernel 集成有任何问题或建议，请在我们的 GitHub 仓库上[提交 Issue](https://github.com/comet-ml/opik/issues/new/choose)。