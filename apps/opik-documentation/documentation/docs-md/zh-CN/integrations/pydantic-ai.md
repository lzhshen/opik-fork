> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Pydantic AI 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Pydantic AI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Pydantic AI](https://ai.pydantic.dev/) 是一个 Python 智能体框架，用于构建生产级的生成式 AI 应用。

Pydantic AI 的主要优势在于集成了 Pydantic 的类型安全数据校验，确保 AI 应用返回结构化且可靠的响应。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=pydantic-ai\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=pydantic-ai\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要使用 Opik 与 Pydantic AI 的集成，你需要安装 Pydantic AI 和 logfire：

```bash wordWrap
pip install --upgrade pydantic-ai logfire 'logfire[httpx]'
```

### 配置 Pydantic AI

要使用 Pydantic AI，你需要配置 LLM 提供商的 API 密钥。本示例使用 OpenAI。你可以[在这些页面中查找或创建 API 密钥](https://platform.openai.com/settings/organization/api-keys)：

可以将它们设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或者以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

### 配置 OpenTelemetry

你需要设置以下环境变量，确保数据记录到 Opik：

#### Opik Cloud

如果你使用 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
export OTEL_METRICS_EXPORTER=none
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你希望将数据记录到其他工作区，也可以将 `Comet-Workspace` 参数改为不同的值。

#### Enterprise 部署

如果你使用 Opik 的 Enterprise 部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
export OTEL_METRICS_EXPORTER=none
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在
> `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你希望将数据记录到其他工作区，也可以将
> `Comet-Workspace` 参数改为不同的值。

#### 自托管实例

如果你自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_METRICS_EXPORTER=none
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 将 Opik 与 Pydantic AI 配合使用

要跟踪 Pydantic AI 智能体，你需要配置 logfire，因为这是 Pydantic AI 用于启用跟踪的框架。

```python wordWrap
import logfire

logfire.configure(
    send_to_logfire=False,
)
logfire.instrument_pydantic_ai()
```

## 实践示例

一切配置完成后，你可以创建并运行 Pydantic AI 智能体：

```python wordWrap
import nest_asyncio
from pydantic_ai import Agent

# Enable async support in Jupyter notebooks
nest_asyncio.apply()

# Create a simple agent
agent = Agent(
    "openai:gpt-4o",
    system_prompt="Be concise, reply with one sentence.",
)

# Run the agent
result = agent.run_sync('Where does "hello world" come from?')
print(result.output)
```

![Pydantic AI 跟踪](../../_assets/images/5066081655b5-73c02d4146fc064daa08becefe9c96a940e72926386e34148f7301fa4084ff6f.webp)

## 记录线程

你可以通过将 `thread_id` 设置为根 Logfire Span 的 Span 属性，将多次智能体调用归入同一对话线程。Opik 的 OTEL 数据摄取会识别该属性，并将其直接映射到 Trace 的 `thread_id` 字段：

```python wordWrap
# Logfire wraps OTEL - thread_id becomes a span attribute automatically
with logfire.span("chat_turn", thread_id=thread_id):
    result = agent.run_sync("What is machine learning?")
```

## 与 `@track` 组合使用

如果你将智能体调用包装在 `@track` 装饰的函数中（例如为了获得带有自身输入/输出的清晰入口），Pydantic AI / logfire 的 Span 和 `@track` 的 Span 通常会被分到两个不同的 Trace 中，因为 logfire 生成 OpenTelemetry Span，而 `@track` 保留自己的上下文。

在 logfire 的 tracer provider 上注册 `OpikSpanProcessor`，即可将它们合并到单个 Trace。该处理器会自动将 OpenTelemetry Span 关联到活跃的 `@track` Span，无需传播请求头或逐次调用接线：

```python wordWrap
import opik
import logfire
from pydantic_ai import Agent
from opik.integrations.otel import OpikSpanProcessor

logfire.configure(
    send_to_logfire=False,
    additional_span_processors=[OpikSpanProcessor()],
)
logfire.instrument_pydantic_ai()

agent = Agent("openai:gpt-4o")

@opik.track
def run(question: str) -> str:
    return agent.run_sync(question).output

run('Where does "hello world" come from?')
```

结果是一个 Trace，以 `run` 入口为根，`agent run` / 模型 Span 嵌套在其下。通用机制请参阅[将 OpenTelemetry Span 关联到现有 Opik Trace](opentelemetry-python-sdk.md#将-opentelemetry-span-关联到已有的-opik-trace)。

## 后续改进

如果你希望我们改进此集成，请在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。