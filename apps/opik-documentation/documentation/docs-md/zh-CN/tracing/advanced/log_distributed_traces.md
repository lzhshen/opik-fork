> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录分布式 Trace

在处理复杂的 LLM 应用时，常常需要跨多个服务跟踪 Trace。使用函数装饰器进行集成时，Opik 开箱即支持分布式跟踪，其机制与 OpenTelemetry 实现分布式跟踪的方式类似。

本指南假设你有一个简单的 LLM 应用，由两个服务组成：客户端与服务端。假设客户端创建 Trace 和 Span，而服务端添加一个嵌套 Span。为此，`trace_id` 和 `span_id` 会通过客户端到服务端的请求头传递。

![分布式跟踪](../../../_assets/images/d0bab48c95b2-distributed_tracing.svg)

Python SDK 包含一些辅助函数，便于在客户端获取请求头并在服务端接收它们：

**`client.py`**

```python title="client.py" wordWrap
from opik import track, opik_context

@track()
def my_client_function(prompt: str) -> str:
    headers = {}

    # Update the headers to include Opik Trace ID and Span ID
    headers.update(opik_context.get_distributed_trace_headers())

    # Make call to backend service
    response = requests.post("http://.../generate_response", headers=headers, json={"prompt": prompt})
    return response.json()
```

在服务端，你可以将请求头传给被装饰的函数：

**`server.py`**

```python title="server.py" wordWrap
from opik import track
from fastapi import FastAPI, Request

@track()
def my_llm_application():
    pass

app = FastAPI()  # Or Flask, Django, or any other framework


@app.post("/generate_response")
def generate_llm_response(request: Request) -> str:
    return my_llm_application(opik_distributed_trace_headers=request.headers)
```

> **注意**
>
> `opik_distributed_trace_headers` 参数由 `track` 装饰器添加到每个被装饰的函数
> 上，它是一个包含 `opik_trace_id` 和 `opik_parent_span_id` 两个键的字典。

## 使用 distributed_headers 上下文管理器

作为传递 `opik_distributed_trace_headers` 参数的替代方案，你可以使用 `distributed_headers()` 上下文管理器，以更明确地控制分布式请求头的处理。这种方式提供自动清理、错误处理以及可选的数据刷新。

**`server.py`**

```python title="server.py" wordWrap
from opik import track
from opik.decorator.context_manager import distributed_headers
from fastapi import FastAPI, Request

@track()
def my_llm_application():
    pass

app = FastAPI()  # Or Flask, Django, or any other framework


@app.post("/generate_response")
def generate_llm_response(request: Request) -> str:
    # Extract distributed headers from the request
    headers = {
        "opik_trace_id": request.headers.get("opik_trace_id"),
        "opik_parent_span_id": request.headers.get("opik_parent_span_id"),
    }

    # Use the context manager to handle distributed headers
    with distributed_headers(headers, flush=False):
        result = my_llm_application()

    return result
```

`distributed_headers()` 上下文管理器接受两个参数：

* `headers`：包含分布式 Trace 请求头（`opik_trace_id` 和 `opik_parent_span_id`）的字典
* `flush`（可选）：是否在处理完根 Span 后刷新 Opik 客户端数据。默认为 `False`。若希望确保数据立即传输，请设为 `True`。

> **注意**
>
> 该上下文管理器会根据提供的请求头自动创建根 Span，处理执行期间发生的任何错误，并在完成时清理上下文。

更多细节和示例请参阅 [`distributed_headers` 上下文管理器 API 参考](https://www.comet.com/docs/opik/python-sdk-reference/context_manager/distributed_headers.html)。

## 使用 OpenTelemetry 与远程服务进行分布式跟踪

当下游服务使用标准 OpenTelemetry SDK（而非 Opik SDK）进行埋点时，Opik 提供了桥接两个系统的辅助工具，使远程服务产生的 OTel Span 仍能挂到正确的 Opik Trace 与父 Span 下。

该桥接通过从客户端传到远程服务的两个 HTTP 请求头工作：

* `opik_trace_id` —— 该 OTel Span 应附加到的 Opik Trace。
* `opik_parent_span_id` —— 用作父级的 Opik Span（可选）。

在接收端，辅助工具会将这些请求头转换为两个 OpenTelemetry Span 属性（`opik.trace_id`、`opik.parent_span_id`），Opik OTLP 摄取端点能够识别它们。两个值都必须是合法的 UUID；空白或格式错误的值会被丢弃并给出警告，以避免配置错误的调用方悄无声息地破坏父子关系。

### 客户端：发出分布式跟踪请求头

#### Python

**`client.py`**

```python title="client.py" wordWrap
import requests
from opik import opik_context, track

@track()
def my_client_function(prompt: str) -> str:
    headers = {
        # Adds 'opik_trace_id' and 'opik_parent_span_id'
        **opik_context.get_distributed_trace_headers(),
    }
    response = requests.post(
        "http://.../generate_response",
        headers=headers,
        json={"prompt": prompt},
    )
    return response.json()
```

#### TypeScript

**`client.ts`**

```ts title="client.ts" wordWrap
import { getDistributedTraceHeaders, track } from "opik";

const myClientFunction = track(
  { name: "client" },
  async (prompt: string) => {
    const response = await fetch("http://.../generate_response", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        // Adds 'opik_trace_id' and 'opik_parent_span_id'.
        // Returns null outside of a track() context.
        ...(getDistributedTraceHeaders() ?? {}),
      },
      body: JSON.stringify({ prompt }),
    });
    return response.json();
  }
);
```

### 远程服务：将请求头附加到 OpenTelemetry Span

远程服务照常使用 OpenTelemetry SDK 创建 Span，然后用传入的 HTTP 请求头调用 Opik 的桥接辅助函数。该辅助函数只会在**边界** Span 上设置 `opik.trace_id` / `opik.parent_span_id` / `opik.span_id` 属性。

为确保后代 OpenTelemetry Span（在边界 Span 内通过 `start_as_current_span` / `tracer.startSpan` 创建的子 Span）也能落在原始 Opik Trace 与父级之下，请在与 OTLP exporter 相同的 `TracerProvider` 上注册 `OpikSpanProcessor`。否则，只有边界 Span 会被关联，其后代会在一个合成的 Opik Trace 中成为孤立 Span。

在 Python 中，`OpikSpanProcessor` 随主 `opik` 包一起提供，位于 `opik.integrations.otel` 下。在 TypeScript 中，它位于独立的 `opik-otel` 包中 —— 请与 `opik` 一同安装（`npm install opik-otel @opentelemetry/api @opentelemetry/sdk-trace-base`）。

#### Python

**`server.py`**

```python title="server.py" wordWrap
from fastapi import FastAPI, Request
from opentelemetry import trace
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opik.integrations.otel import OpikSpanProcessor, distributed_trace

# Configure the tracer provider with the OTLP exporter that ships spans to Opik
provider = TracerProvider()
provider.add_span_processor(BatchSpanProcessor(OTLPSpanExporter()))

# Register OpikSpanProcessor so descendants of the boundary span inherit
# opik.trace_id / opik.parent_span_id automatically.
provider.add_span_processor(OpikSpanProcessor())
trace.set_tracer_provider(provider)

app = FastAPI()
tracer = trace.get_tracer("my-service")


@app.post("/generate_response")
def generate_response(request: Request) -> str:
    with tracer.start_as_current_span("server-span") as span:
        # Reads opik_trace_id / opik_parent_span_id from the request headers
        # and sets the corresponding OTel span attributes on the boundary span.
        distributed_trace.attach_to_parent(span, dict(request.headers))

        # Any descendants are picked up automatically by OpikSpanProcessor.
        with tracer.start_as_current_span("child-span"):
            # ... handle the request, set additional span attributes ...
            pass
        return "ok"
```

#### TypeScript

**`server.ts`**

```ts title="server.ts" wordWrap
import http from "node:http";
import { context, trace } from "@opentelemetry/api";
import {
  BasicTracerProvider,
  BatchSpanProcessor,
} from "@opentelemetry/sdk-trace-base";
import { OTLPTraceExporter } from "@opentelemetry/exporter-trace-otlp-http";
import { attachToParent, OpikSpanProcessor } from "opik-otel";

// Configure the tracer provider with the OTLP exporter that ships spans to Opik.
// OpikSpanProcessor must be registered before the exporter so the opik.* attributes
// it sets at span start are visible at export time.
const provider = new BasicTracerProvider({
  spanProcessors: [
    new OpikSpanProcessor(),
    new BatchSpanProcessor(new OTLPTraceExporter()),
  ],
});
provider.register();

const tracer = trace.getTracer("my-service");

const server = http.createServer((req, res) => {
  const boundary = tracer.startSpan("server-span");
  // Reads opik_trace_id / opik_parent_span_id from req.headers
  // and sets the corresponding OTel span attributes on the boundary span.
  attachToParent(boundary, req.headers);

  // Set the boundary as the active parent so child spans inherit its OTel
  // context — this is what lets OpikSpanProcessor see the boundary's
  // opik.trace_id / opik.span_id when the child starts. Plain
  // `tracer.startSpan("child")` would otherwise create an orphan root span.
  const parentCtx = trace.setSpan(context.active(), boundary);
  const child = tracer.startSpan("child-span", {}, parentCtx);
  // ... handle the request, set additional span attributes ...
  child.end();

  boundary.end();
  res.end("ok");
});
```

> **注意**
>
> 在这条跨进程路径上，`OpikSpanProcessor` 只会修改那些父级已携带 Opik 属性的 Span（这些属性由边界上的 `attach_to_parent` / `attachToParent` 设置，或从上游 W3C `baggage` 继承）。附加子树之外的 Span 不受影响，因此无关 OTel Trace 的行为保持不变。Python 处理器还会额外关联同一进程内在活动的 `@track` 函数中启动的 Span —— 参见[将 OpenTelemetry Span 关联到已有 Opik Trace](../../integrations/opentelemetry-python-sdk.md#将-opentelemetry-span-关联到已有的-opik-trace)。

远程服务必须配置指向 Opik 后端（`/v1/private/otel/v1/traces`）的 OTLP exporter。完整的 exporter 配置示例请参阅 [OpenTelemetry Python SDK](../../integrations/opentelemetry-python-sdk.md) 集成指南；OpenTelemetry JS/Node SDK 使用相同的端点。