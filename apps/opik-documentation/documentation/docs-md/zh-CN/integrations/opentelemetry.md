> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenTelemetry

Opik 原生支持 OpenTelemetry（OTel），让你可以用分布式追踪来为 ML/AI 应用埋点。本指南介绍如何将 OpenTelemetry SDK 直接接入 Opik。

> **注意**
>
> Opik 中的 OpenTelemetry 集成目前仅支持 HTTP 传输。我们正在积极扩展功能集，敬请期待后续更新！

## OpenTelemetry 端点配置

### 基础端点

要开始向 Opik 发送 Trace，请用以下端点之一配置你的 OpenTelemetry exporter：

#### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT="https://www.comet.com/opik/api/v1/private/otel"
export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,projectName=<your-project-name>,Comet-Workspace=<your-workspace-name>"
```

#### 自托管部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT="http://localhost:5173/api/v1/private/otel"
```

#### 企业版部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT="https://<comet deployment url>/opik/api/v1/private/otel"
export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,projectName=<your-project-name>,Comet-Workspace=<your-workspace-name>"
```

### 按信号区分的端点

如果你的 OpenTelemetry 配置需要按信号（signal）区分，可以使用 traces 端点。当不同的信号（traces、metrics、logs）需要发送到不同端点时，这一点尤其有用：

```bash wordWrap
export OTEL_EXPORTER_OTLP_TRACES_ENDPOINT="http://<YOUR-OPIK-INSTANCE>/api/v1/private/otel/v1/traces"
```

## 通过 OpenTelemetry SDK 自定义接入

你可以使用任意 OpenTelemetry SDK 将 Trace 直接发送到 Opik。OpenTelemetry 为多种语言提供 SDK（C++、.NET、Erlang/Elixir、Go、Java、JavaScript、PHP、Python、Ruby、Rust、Swift）。这使 Opik 的语言支持不再局限于官方 SDK（Python 和 TypeScript）。更多说明请参阅 [OpenTelemetry 文档](https://opentelemetry.io/docs/languages/)。

以下 Python 示例展示如何配合 Opik 配置 OpenTelemetry：

```python wordWrap
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import (
    OTLPSpanExporter
)
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor

# For Comet-hosted installations
OPIK_ENDPOINT = "https://<COMET-SERVER>/api/v1/private/otel/v1/traces"
API_KEY = "<your-api-key>"
PROJECT_NAME = "<your-project-name>"
WORKSPACE_NAME = "<your-workspace-name>"

# Initialize the trace provider
provider = TracerProvider()
processor = BatchSpanProcessor(
    OTLPSpanExporter(
        endpoint=OPIK_ENDPOINT,
        headers={
            "Authorization": API_KEY,
            "projectName": PROJECT_NAME,
            "Comet-Workspace": WORKSPACE_NAME
        }
    )
)
provider.add_span_processor(processor)
trace.set_tracer_provider(provider)
```

> **提示**
>
> 要追踪 OpenAI 调用，需要使用面向 OpenAI 的 OpenTelemetry instrumentation：
>
> ```bash wordWrap
> pip install opentelemetry-instrumentation-openai
> ```
>
> 然后为你的 OpenAI 客户端埋点：
>
> ```python wordWrap
> from opentelemetry.instrumentation.openai import OpenAIInstrumentor
>
> OpenAIInstrumentor().instrument()
> ```

> **警告**
>
> 务必导入 `http` trace exporter（`opentelemetry.exporter.otlp.proto.http.trace_exporter`），若使用 GRPC exporter 将会遇到错误。

## Opik 如何从 Span 构建 Trace

OpenTelemetry 只发送 Span。Opik 从每个 OpenTelemetry trace 的根 Span 创建 Trace：即没有父 Span 的那个 Span。根 Span 的 name、input、output、metadata、tags 和 errors 会成为 Trace 的对应值。

满足以下任一条件时，Opik 将该 Span 视为根 Span：

* 该 Span 的 `parentSpanId` 为空。
* 该 Span 的 `parentSpanId` 与其 `traceId` 相同。

> **警告**
>
> 每个 Trace 必须有一个根 Span。如果某个 Trace 的所有 Span 都有父 Span，Opik 会存储这些 Span，但不会创建 Trace。此时这些 Span 会出现在 **Spans** 标签页中，但 **Traces** 标签页保持为空，且 Span 详情无法加载。修复方法见[故障排查](#故障排查)。

> **注意**
>
> 带有 `opik.trace_id` 属性的 Span 会挂载到一个已存在的 Opik Trace 上，因此 Opik 不会为它创建 Trace。参见[分布式 Trace](../tracing/advanced/log_distributed_traces.md)。

## 支持的属性约定

Opik 读取每个 Span 的属性，并将其映射到 Opik Span 的字段。Opik 支持 [OpenTelemetry GenAI 语义约定](https://opentelemetry.io/docs/specs/semconv/gen-ai/)、[OpenInference 约定](https://github.com/Arize-ai/openinference/tree/main/spec)，以及一组 Opik 通用属性。Opik 还能读取部分框架 instrumentation 的属性，例如 Logfire、Pydantic AI、LiteLLM、smolagents、LiveKit 和 Langfuse。

| Opik field  | GenAI                                                                                                                                                                                                                       | OpenInference       | Opik general         |
| ----------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------- | -------------------- |
| Input       | `gen_ai.prompt`, `gen_ai.input.*`, `gen_ai.system_instructions`, `gen_ai.request.*`, `gen_ai.tool.call.arguments`                                                                                                           | `input.value`       | `input`, `input.*`   |
| Output      | `gen_ai.completion`, `gen_ai.output.*`, `gen_ai.response.*`, `gen_ai.tool.call.result`                                                                                                                                      | `output.value`      | `output`, `output.*` |
| Model       | `gen_ai.request.model`, `gen_ai.response.model`                                                                                                                                                                             | `llm.model_name`    |                      |
| Provider    | `gen_ai.system`, `gen_ai.provider.name`                                                                                                                                                                                     |                     |                      |
| Token usage | `gen_ai.usage.*`                                                                                                                                                                                                            | `llm.token_count.*` |                      |
| Cost        | `gen_ai.usage.cost`, `gen_ai.usage.cost.amount`                                                                                                                                                                             |                     |                      |
| Metadata    | `gen_ai.request.temperature`, `gen_ai.response.id`, `gen_ai.response.finish_reasons`, `gen_ai.operation.name`, `gen_ai.agent.*`, `gen_ai.tool.*`, `gen_ai.cost.*`, `gen_ai.usage.cost.currency`, `gen_ai.usage.cost.source` |                     | `opik.metadata.*`    |
| Tags        |                                                                                                                                                                                                                             |                     | `opik.tags`          |
| Thread ID   | `gen_ai.conversation.id`                                                                                                                                                                                                    |                     | `thread_id`          |

此外还有一些规则：

* 更具体的属性优先于前缀。例如，`gen_ai.request.model` 设置模型，其余 `gen_ai.request.*` 属性进入 input。
* `gen_ai.usage.cost` 和 `gen_ai.usage.cost.amount` 设置 Span 的预估成本。`gen_ai.usage.cost.currency` 和 `gen_ai.usage.cost.source` 存入 metadata。Opik 不做货币换算：无论上报何种货币，预估成本都以 USD 显示并汇总。
* Opik 将 `input_tokens` 和 `output_tokens` 这两个 usage key 重命名为 `prompt_tokens` 和 `completion_tokens`。如果 Span 没有 `total_tokens`，Opik 会计算它。
* 当 Span 带有 GenAI 或 OpenInference 的 model 或 token usage 属性时，Opik 将 Span 类型设为 `llm`。当 Span 带有 `gen_ai.tool.call.arguments` 或 `gen_ai.tool.call.result` 时，Opik 将 Span 类型设为 `tool`。
* 当 `input`、`output` 或 `opik.metadata` 的值是字符串形式的 JSON 对象时，Opik 会把该对象的 key 添加到对应字段。
* Opik 将 Span 事件添加到该 Span 的 metadata。`exception` 事件或 `ERROR` 的 Span 状态会成为该 Span 的错误。

> **注意**
>
> Opik 会将每个无法识别的属性放入 Span 的 **Input** 字段，并以属性名作为 key。如果你的 Span 的 input 只显示框架带来的属性名，请在希望于 Opik 中读取的 Span 上设置 `input.value` 和 `output.value`（或 GenAI 属性）。

## Opik 专有 Span 属性

Opik 会读取一小组 Span 属性并将其映射到 Opik 字段。请通过标准 OpenTelemetry API 在任意 Span 上设置它们。

| Attribute                                              | Effect                                                                                                                                                                                                                    |
| ------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `opik.project_name`                                    | 将 Span 发送到该项目，而非 `projectName` header 指定的项目。请将其设为 resource 属性，使每个 Span 都带有它。参见[将 Span 路由到项目](#将-span-路由到项目)。              |
| `opik.environment`                                     | 设置 Span 的环境；对根 Span 还会设置 Trace 的环境。Opik 也会读取标准的 `deployment.environment.name` 属性。参见[设置环境](#设置环境)。                       |
| `opik.tags`                                            | 为 Span 添加标签。在根 Span 上，Opik 还会把标签加到 Trace 上，因此你可以按标签筛选 Trace。                                                                                                      |
| `opik.metadata.<key>`                                  | 将 `<key>` 添加到 Span 的 metadata。根 Span 的 metadata 也会成为 Trace 的 metadata。                                                                                                           |
| `thread_id`                                            | 将多个 Trace 归入同一个对话线程。参见[多轮对话](../evaluation/evaluate_threads.md)。                                                                                                               |
| `opik.trace_id`, `opik.parent_span_id`, `opik.span_id` | 将 Span 挂载到已存在的 Opik Trace 和父 Span 上。同一次导出请求中该 Span 的后代 Span 会进入同一个 Trace。参见[分布式 Trace](../tracing/advanced/log_distributed_traces.md)。 |

### 为 Trace 和 Span 打标签

Opik 接受 `opik.tags` 属性的三种格式：

* 字符串列表：`["production", "chatbot"]`
* 字符串形式的 JSON 数组：`'["production", "chatbot"]'`
* 逗号分隔的字符串：`"production,chatbot"`

```python wordWrap
with tracer.start_as_current_span("chatbot_conversation") as conversation_span:
    # The root span carries the tags, so the trace carries them too
    conversation_span.set_attribute("opik.tags", ["production", "chatbot"])
    conversation_span.set_attribute("opik.metadata.release", "2026.11")

    with tracer.start_as_current_span("llm_completion") as llm_span:
        # A child span carries the tags on the span only
        llm_span.set_attribute("opik.tags", ["llm-call"])
```

> **注意**
>
> 如果希望按标签筛选 Trace，请在根 Span 上设置 `opik.tags`。子 Span 上的标签仅作用于该 Span。

### 设置环境

Opik 按以下属性顺序取第一个有值的属性来设置每个 Span 的环境：

1. Span 上的 `opik.environment`，其次是其 resource 上的
2. Span 上的 `deployment.environment.name`，其次是其 resource 上的
3. Span 上的 `deployment.environment`（已废弃），其次是其 resource 上的

Trace 继承其根 Span 的环境，环境会显示在工作区的 Environment 选择器中。Opik 会忽略超过 150 个字符的值。不含上述任何属性的 Span 没有环境。

若要为某个进程发送的所有 Span 设置环境，请使用 resource 属性：

```bash
export OTEL_RESOURCE_ATTRIBUTES="deployment.environment.name=staging"
```

### 将 Span 路由到项目

某些 OpenTelemetry Collector 处理器（例如 `tail_sampling`）不会转发传入请求的 HTTP header。此时请改用 `opik.project_name` 属性设置项目，而不是 `projectName` header。

Opik 按以下顺序确定每个 Span 的项目：

1. Span 的 `opik.project_name` 属性
2. Span 的 resource 的 `opik.project_name` 属性
3. 同一次导出请求中最近祖先 Span 的项目（来自该 Span 或其 resource）
4. `projectName` header
5. `Default Project`

Opik 会忽略超过 150 个字符的值。

> **警告**
>
> 请将项目设为 resource 属性，使每个 Span 都带有它。Opik 仅在单次导出请求内复制祖先 Span 的项目。OpenTelemetry 会将长 Trace 的 Span 分批导出，且根 Span 通常最后到达。如果你只在根 Span 上设置该属性，其他批次中的 Span 会进入 header 指定的项目，且不会显示在任何 Trace 下。

#### 为每个 Span 设置项目

resource 属性作用于该进程发送的每个 Span。可使用以下任一方法：

#### 环境变量

OpenTelemetry SDK 从 `OTEL_RESOURCE_ATTRIBUTES` 读取 resource 属性：

```bash
export OTEL_RESOURCE_ATTRIBUTES="opik.project_name=<your-project-name>"
```

#### Python SDK

将该属性添加到 tracer provider 的 resource 中：

```python
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider

provider = TracerProvider(
    resource=Resource.create({"opik.project_name": "<your-project-name>"})
)
```

#### OpenTelemetry Collector

使用 `transform` 处理器设置该属性。以下示例复制 `service.name`，使每个服务发送到各自的项目：

```yaml
processors:
  transform/opik_project:
    trace_statements:
      - context: resource
        statements:
          - set(attributes["opik.project_name"], attributes["service.name"])

service:
  pipelines:
    traces:
      processors: [transform/opik_project, tail_sampling]
```

若要将所有 Span 发送到同一个项目，请使用固定值（例如 `"<your-project-name>"`）代替 `attributes["service.name"]`。

> **注意**
>
> 同一个 Trace 的所有 Span 必须属于同一个项目。如果一次 Trace 经过分别发送到不同项目的服务，那么不属于根 Span 所在项目的 Span 将不会显示在任何 Trace 下。

## 同时向 Opik 和其他后端发送 Span

一个 OpenTelemetry `TracerProvider` 可以将每个 Span 发送到多个后端。为每个 exporter 添加一个 `BatchSpanProcessor`。使用 OpenTelemetry 的框架（例如 Strands Agents、LangGraph、LlamaIndex 和 CrewAI）会将 Span 发送到全局 tracer provider，因此一次配置即可覆盖它们全部。

### 新建 tracer provider

创建 tracer provider，并分别为 Opik 和其他后端添加一个 exporter：

```python wordWrap
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor

provider = TracerProvider()

# Opik
provider.add_span_processor(
    BatchSpanProcessor(
        OTLPSpanExporter(
            endpoint="https://www.comet.com/opik/api/v1/private/otel/v1/traces",
            headers={
                "Authorization": "<your-api-key>",
                "Comet-Workspace": "<your-workspace-name>",
                "projectName": "<your-project-name>",
            },
        )
    )
)

# Other backend
provider.add_span_processor(
    BatchSpanProcessor(OTLPSpanExporter(endpoint="https://<other-backend>/v1/traces"))
)

trace.set_tracer_provider(provider)
```

### 复用已有的 tracer provider

某些平台会在你的代码启动之前就配置好 tracer provider。例如，Amazon Bedrock AgentCore 使用 AWS Distro for OpenTelemetry（ADOT）运行你的智能体，并将 Span 发送到 CloudWatch。此时请将 Opik exporter 添加到该 tracer provider：

```python wordWrap
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor

provider = trace.get_tracer_provider()
if not isinstance(provider, TracerProvider):
    # No SDK tracer provider is set yet, so create one
    provider = TracerProvider()
    trace.set_tracer_provider(provider)

provider.add_span_processor(
    BatchSpanProcessor(
        OTLPSpanExporter(
            endpoint="https://www.comet.com/opik/api/v1/private/otel/v1/traces",
            headers={
                "Authorization": "<your-api-key>",
                "Comet-Workspace": "<your-workspace-name>",
                "projectName": "<your-project-name>",
            },
        )
    )
)
```

请在该智能体产生第一个 Span 之前运行这段代码一次。

> **警告**
>
> 请在代码中为 exporter 提供 Opik 端点和 header。不要为 Opik 使用 `OTEL_EXPORTER_OTLP_ENDPOINT` 和 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量：进程内所有 OTLP exporter 都会读取它们，导致其他后端也收到 Opik 端点以及你的 Opik API key。

当平台续接一条传入的 Trace 时，你的智能体的第一个 Span 会带有父 Span。这种情况下，请为每次调用添加一个根 Span，如[故障排查](#故障排查)所示。

## 故障排查

### exporter 返回 401 或 403 错误

* 确认 `Authorization` header 中包含你的 Opik API key，且不带 `Bearer ` 前缀。
* 确认 `Comet-Workspace` 是你的 API key 有权访问的工作区名称。

### Span 显示在 Spans 标签页，但 Traces 标签页为空

该 Trace 中没有任何 Span 是根 Span，因此 Opik 未创建 Trace。

当 instrumentation 续接一条始于其他进程的 Trace 时会出现此问题。例如，Amazon Bedrock AgentCore 或 API 网关之类的运行时会在每个请求中发送 trace context。此时你的智能体的第一个 Span 就是 Opik 永远不会收到的某个 Span 的子 Span。

要判断是否存在该问题，请使用 `ConsoleSpanExporter` 打印 Span，并查看 `parent_id` 字段。每条 Trace 至少有一个 Span 必须具有 `"parent_id": null`。

要修复该问题，请在每次智能体调用开始时新建一个根 Span。传入空的 `Context`，使该 Span 不使用传入的 trace context：

```python wordWrap
import json

from opentelemetry import trace
from opentelemetry.context import Context
from opentelemetry.trace import Link

tracer = trace.get_tracer("my-agent")


def invoke(payload: dict) -> str:
    # Keep a link to the incoming trace, so that other backends can still connect the two traces
    incoming = trace.get_current_span().get_span_context()
    links = [Link(incoming)] if incoming.is_valid else []

    with tracer.start_as_current_span("agent_invocation", context=Context(), links=links) as root_span:
        root_span.set_attribute("input.value", json.dumps(payload))
        result = str(agent(payload["prompt"]))
        root_span.set_attribute("output.value", result)
        return result
```

智能体在 `with` 块中创建的所有 Span 都是 `agent_invocation` 的子 Span，因此 Opik 会为每次调用创建一条 Trace。

### Span 显示在其他 Trace 下，或不在任何 Trace 下

同一个 Trace 的所有 Span 必须发送到同一个项目。如果你设置了 `opik.project_name`，请将其设为 resource 属性。参见[将 Span 路由到项目](#将-span-路由到项目)。

### Span 的 input 只显示框架属性，没有 model 或 token usage

你的 instrumentation 使用了 Opik 无法识别的属性名。Opik 会把这些属性放入 input。请在 Span 上设置[受支持的约定](#支持的属性约定)之一的属性。

### exporter 报协议错误

Opik 仅接受基于 HTTP 的 OTLP。请使用 `http` exporter（`opentelemetry.exporter.otlp.proto.http.trace_exporter`），而不是 gRPC exporter。