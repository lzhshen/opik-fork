> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 批处理与更新操作

默认情况下，Opik Python SDK 会将 Trace 和 Span 的创建请求批量发送，以提升数据接入吞吐量。虽然这是大多数使用场景推荐的设置，但在创建 Span 或 Trace 后很快对其进行更新时，可能会引发问题。

## 可能出现的问题

启用批处理后，创建请求会排队并分批发送到服务端。如果你在批量创建请求刷新之前对 Span 或 Trace 调用 `.end()` 或 `.update()`，更新请求可能会先到达服务端。由于服务端尚无该 Span 或 Trace 的记录，更新会被静默丢弃，数据随之丢失。

这仅影响低级客户端 API（`client.trace()`、`client.span()`、`client.update_trace()`、`client.update_span()`、`.end()`、`.update()`）。[`@track` 装饰器](../../../tracing/advanced/log_traces.md)与 [`start_as_current_span` 上下文管理器](../../../tracing/advanced/log_traces.md)会自动处理生命周期，不受此影响。

## 推荐做法

### 使用装饰器或上下文管理器（推荐）

创建和管理 Span 与 Trace 最安全的方式是使用 [`@track` 装饰器或 `start_as_current_span` 上下文管理器](../../../tracing/advanced/log_traces.md)。它们在单个操作中处理完整生命周期——创建、数据采集与收尾——无需单独的更新步骤。

```python wordWrap
import opik

# Using the @track decorator
@opik.track
def my_llm_call(prompt: str) -> str:
    response = call_llm(prompt)
    return response

# Using context managers
with opik.start_as_current_span(name="my_span") as span:
    result = call_llm("Hello")
```

### 重新发送完整负载以覆盖

如果需要使用低级客户端 API，可以用相同 ID 和完整数据再次调用 `client.trace()` 或 `client.span()`。后端将每个创建请求视为 upsert——如果该 ID 的 Trace 或 Span 已存在，新负载会完全覆盖先前的负载。由于不再依赖在原始创建之后到达的单独更新，因此避免了竞态条件。

```python wordWrap
import datetime
import opik

client = opik.Opik()

# First call — creates the trace (batched)
trace = client.trace(
    name="my_trace",
    input={"prompt": "Hello"},
)

# ... do work ...

# Second call with the same ID — overwrites the trace with full data
client.trace(
    id=trace.id,
    name="my_trace",
    input={"prompt": "Hello"},
    output={"response": "Hi there"},
    end_time=datetime.datetime.now(datetime.timezone.utc),
)
```

这对 Span 同样适用——用相同的 `id` 和 `trace_id` 调用 `client.span()` 即可覆盖。

### 禁用批处理

如果你的工作流需要先创建 Span、随后很快更新（例如，添加只有在异步操作完成后才能获得的输出数据），可以禁用批处理。这样每个创建请求都会立即发送，后续更新始终能在服务端找到该 Span。

```python wordWrap
import opik

client = opik.Opik(batching=False)

trace = client.trace(name="my_trace", input={"prompt": "Hello"})
span = trace.span(name="llm_call", input={"prompt": "Hello"})

# Safe to call .end() because the create was sent immediately
span.end(output={"response": "Hi there"})
trace.end(output={"response": "Hi there"})
```

> **警告**
>
> 禁用批处理会降低数据接入吞吐量。仅当需要在创建后很快调用 `.end()` 或 `.update()` 时才使用此选项。

### 抑制警告

如果你在创建很久之后才调用 `.end()` 或 `.update()`（例如，长时间运行的操作完成后），批量创建请求早已刷新，不存在数据丢失风险。此时可以通过设置环境变量来抑制该警告：

```bash wordWrap
export OPIK_SUPPRESS_BATCHING_UPDATE_WARNING=true
```

或在 Opik 配置文件（`~/.opik.config`）中设置：

```ini wordWrap
[opik]
suppress_batching_update_warning = true
```

## 使用集成

所有 Opik 集成（LangChain、LlamaIndex、DSPy、OpenAI、Anthropic 等）都在内部处理 Span 与 Trace 的生命周期，不受此问题影响。如果使用集成，无需做任何改动。