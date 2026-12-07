> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenTelemetry Python SDK

# 使用 OpenTelemetry Python SDK

本指南展示如何直接使用 OpenTelemetry SDK 为 Python 应用添加埋点，从而将 trace 数据发送到 Opik。

## 安装

首先，安装所需的 OpenTelemetry 包：

```bash wordWrap
pip install opentelemetry-api opentelemetry-sdk opentelemetry-exporter-otlp
```

## 完整示例

下面是一个完整示例，演示如何用 OpenTelemetry 为聊天机器人应用添加埋点，并将 trace 发送到 Opik：

```python wordWrap
# Dependencies: opentelemetry-exporter-otlp

import os
import time
from opentelemetry import trace
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.resources import Resource
from opentelemetry.semconv.resource import ResourceAttributes


# Configure OpenTelemetry

# For comet.com
os.environ["OTEL_EXPORTER_OTLP_ENDPOINT"] = "https://www.comet.com/opik/api/v1/private/otel"
os.environ["OTEL_EXPORTER_OTLP_HEADERS"] = "Authorization=<your-api-key>,Comet-Workspace=<your-workspace-name>,projectName=<your-project-name>"

# Configure the tracer provider
resource = Resource.create({
    ResourceAttributes.SERVICE_NAME: "opentelemetry-example"
})

# Create a tracer provider
tracer_provider = TracerProvider(resource=resource)

# Set up the OTLP HTTP exporter
otlp_exporter = OTLPSpanExporter()

# Add the exporter to the tracer provider
tracer_provider.add_span_processor(BatchSpanProcessor(otlp_exporter))

# Set the tracer provider
trace.set_tracer_provider(tracer_provider)

# Get a tracer
tracer = trace.get_tracer("example-tracer")

def main():
    # Simulate user request
    user_request = "What's the weather like today?"

    # Create a parent span representing the entire chatbot conversation
    with tracer.start_as_current_span("chatbot_conversation") as conversation_span:
        print(f"User request: {user_request}")

        # Add user request as an attribute to the parent span
        conversation_span.set_attribute("input", user_request)
        conversation_span.set_attribute("conversation.id", "conv_12345")
        conversation_span.set_attribute("conversation.type", "weather_inquiry")

        # Add thread ID as an attribute to the parent span to group related spans into
        # a single conversational thread
        conversation_span.set_attribute("thread_id", "user_12345")

        # Process the user request

        # Simulate initial processing
        time.sleep(0.2)

        # Create a child span for LLM generation using GenAI conventions
        with tracer.start_as_current_span("llm_completion") as llm_span:
            print("Generating LLM response...")

            # Create a prompt for the LLM
            llm_prompt = f"User question: {user_request}\n\nProvide a concise answer about the weather."

            # Add GenAI semantic convention attributes
            llm_span.set_attribute("gen_ai.operation.name", "completion")
            llm_span.set_attribute("gen_ai.system", "gpt")
            llm_span.set_attribute("gen_ai.request.model", "gpt-4")
            llm_span.set_attribute("gen_ai.response.model", "gpt-4")
            llm_span.set_attribute("gen_ai.request.input", llm_prompt)  # Add the prompt
            llm_span.set_attribute("gen_ai.usage.input_tokens", 10)  # Example token count
            llm_span.set_attribute("gen_ai.usage.output_tokens", 25)  # Example token count
            llm_span.set_attribute("gen_ai.usage.total_tokens", 35)   # Example token count
            llm_span.set_attribute("gen_ai.request.temperature", 0.7)
            llm_span.set_attribute("gen_ai.request.max_tokens", 100)

            # Simulate LLM thinking time
            time.sleep(0.5)

            # Generate chatbot response
            chatbot_response = "It's sunny with a high of 75°F in your area today!"

            # Set response in the LLM span
            llm_span.set_attribute("gen_ai.response.output", chatbot_response)

            print("LLM generation completed")

        # Back in parent span context
        conversation_span.set_attribute("output", chatbot_response)
        # Response has been generated

        print(f"Chatbot response: {chatbot_response}")

if __name__ == "__main__":
    main()

    # Ensure all spans are flushed before the program exits
    tracer_provider.shutdown()

    print("\nSpans have been sent to OpenTelemetry collector.")
    print("If you configured Comet.com, you can view the traces in your Comet project.")
```

将 `thread_id` 用作 Span 属性，可以把相关的 Span 归入同一个对话线程。
创建的线程可用于评估多轮对话，具体做法参见 [多轮对话](../evaluation/evaluate_threads.md) 指南。

## 将 OpenTelemetry Span 关联到已有的 Opik Trace

如果某个添加了 OpenTelemetry 埋点的服务被另一个已在产生 Opik Trace 的服务调用（通过 Opik SDK 或 `@track`），你可以通过传播两个 HTTP 头（`opik_trace_id`、`opik_parent_span_id`）并在接收侧调用 Opik 桥接辅助函数，将 OpenTelemetry Span 关联到已有的 Opik Trace 和父 Span。该辅助函数会在 OpenTelemetry 边界 Span 上设置 `opik.trace_id` / `opik.parent_span_id` 属性，使 Opik OTLP 摄取端点将该 Span 挂到正确的父级下。

### 推荐配置：注册 `OpikSpanProcessor`

`distributed_trace.attach_to_parent` 只会在这一个*边界* Span 上设置 Opik 属性。通过 `start_as_current_span` 在该 Span 内创建的子 Span 会继承 OTel 上下文，但不会继承这些属性——如果没有额外的接线，它们最终会在一个合成的 Opik Trace 中变成孤立 Span。请在与 OTLP exporter 相同的 `TracerProvider` 上注册 `OpikSpanProcessor`，以便将 Opik ID 向下传播到整个已关联的子树：

```python wordWrap
from opentelemetry import trace
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opik.integrations.otel import OpikSpanProcessor

provider = TracerProvider()
provider.add_span_processor(BatchSpanProcessor(OTLPSpanExporter()))

# Mints opik.span_id and threads opik.trace_id / opik.parent_span_id onto every
# descendant of a span that was attached via distributed_trace.attach_to_parent.
provider.add_span_processor(OpikSpanProcessor())

trace.set_tracer_provider(provider)
```

当满足以下任一条件时（按优先级顺序），该处理器会为 Span 打上 Opik ID：

1. 父 Span 已带有 Opik 属性（由边界上的 `attach_to_parent` 设置，或由更早的处理器执行时设置）；
2. 这些 ID 继承自上游的 W3C `baggage`（跨进程）；
3. 当前进程中有一个处于活动状态的 `@track` Span（见下文）。

不满足上述任何条件的 Span 保持原样，因此仅使用 OpenTelemetry 的 trace 不受影响。

### 同进程：`@track` 函数内的 OpenTelemetry Span

当某个添加了 OpenTelemetry 埋点的库（例如 logfire / PydanticAI）从 `@track` 装饰的函数内部发出 Span 时，既没有边界 Span，也没有可供继承的 `baggage`——`@track` 维护自己的上下文，而不是 OpenTelemetry 上下文。注册 `OpikSpanProcessor` 后，这些 Span 会自动关联到活动的 `@track` Span，从而产生单个 trace，而不是另一个独立的合成 trace。无需调用 `attach_to_parent`，也无需传播 HTTP 头：

```python wordWrap
import opik
from opentelemetry import trace

tracer = trace.get_tracer("my-service")

@opik.track
def handler(question: str) -> str:
    # Spans started here nest under the `handler` span automatically.
    with tracer.start_as_current_span("retrieve"):
        ...
    return "answer"
```

这是一种进程内桥接。跨进程场景（服务 A → 服务 B）仍然需要通过 `attach_to_parent` 传播 HTTP 头，因为没有共享上下文可供读取。

关于使用 Python 和 TypeScript 示例的完整客户端/服务端模式，参见 [使用 OpenTelemetry 与远程服务的分布式 Trace](../tracing/advanced/log_distributed_traces.md#使用-opentelemetry-与远程服务进行分布式跟踪)。