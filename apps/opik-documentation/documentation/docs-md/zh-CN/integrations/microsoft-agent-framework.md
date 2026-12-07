> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Microsoft Agent Framework（Python）的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 Microsoft Agent Framework 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Microsoft Agent Framework](https://learn.microsoft.com/en-us/agent-framework/overview/) 是一个全面的多语言框架，用于构建、编排和部署 AI 智能体与多智能体工作流，同时支持 Python 和 .NET 实现。

该框架提供了从简单聊天智能体到基于图编排的复杂多智能体工作流的一切能力，内置 OpenTelemetry 集成用于分布式追踪与监控，并提供灵活的中间件系统来处理请求与响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agent-framework\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agent-framework\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

![Microsoft Agent Framework 追踪](../../_assets/images/7e0b59f732de-4f813616929060fbe08bfde8081beedce5d2728e600cb0ca1b72bb1db59b15e5.webp)

## 快速开始

要在 Opik 中使用 Microsoft Agent Framework 集成，你需要先安装 Agent Framework 以及所需的 OpenTelemetry 包：

```bash wordWrap
pip install --pre agent-framework opentelemetry-api opentelemetry-sdk opentelemetry-exporter-otlp
```

此外，你还需要设置以下环境变量，以配置 OpenTelemetry 将数据发送到 Opik：

### Opik Cloud

如果你使用的是 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将追踪记录写入特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据写入其他工作区，你也可以将
> `Comet-Workspace` 参数修改为其他值。

### 企业版部署

如果你使用的是 Opik 企业版部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将追踪记录写入特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据写入其他工作区，你也可以将
> `Comet-Workspace` 参数修改为其他值。

### 自托管实例

如果你自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 要将追踪记录写入特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName`
> 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 将 Opik 与 Microsoft Agent Framework 配合使用

Microsoft Agent Framework 内置了 OpenTelemetry 仪表化。配置好上述环境变量后，你就可以开始创建智能体，其追踪记录会自动发送到 Opik：

```python wordWrap
import asyncio
import os

os.environ["ENABLE_OTEL"] = "True"
os.environ["ENABLE_SENSITIVE_DATA"] = "True"

from agent_framework.openai import OpenAIChatClient
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor


def setup_telemetry():
    """Configure OpenTelemetry with HTTP exporter"""
    # Create a resource with service name and other metadata
    resource = Resource.create(
        {
            "service.name": "agent-framework-demo",
            "service.version": "1.0.0",
            "deployment.environment": "development",
        }
    )

    # Create TracerProvider with the resource
    provider = TracerProvider(resource=resource)

    # Create BatchSpanProcessor with OTLPSpanExporter
    processor = BatchSpanProcessor(OTLPSpanExporter())
    provider.add_span_processor(processor)

    # Set the TracerProvider
    trace.set_tracer_provider(provider)

    tracer = trace.get_tracer(__name__)

    return tracer, provider


setup_telemetry()


async def main():
    # Initialize a chat agent with Azure OpenAI Responses
    agent = OpenAIChatClient(model_id="gpt-4.1").create_agent(
        name="HaikuBot",
        instructions="You are an upbeat assistant that writes beautifully.",
    )

    # This will automatically create a trace in Opik
    result = await agent.run("Write a haiku about Microsoft Agent Framework.")
    print(result)


asyncio.run(main())
```

该框架会自动：

* 为智能体执行创建 Trace
* 记录输入提示词与输出
* 追踪 token 用量与性能指标
* 捕获任何错误或异常

## 后续改进

如果你希望我们改进此集成，欢迎在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。