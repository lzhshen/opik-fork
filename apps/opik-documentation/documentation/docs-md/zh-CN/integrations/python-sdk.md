> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik Python SDK

# 使用 Opik Python SDK

本指南说明如何直接使用 Opik SDK 对 Python 应用进行埋点，从而将 Trace 数据发送到 Opik。

当你追踪的是自己的代码，而不是受支持的框架或提供商时，请使用这种方式。如果你正在使用某个
[受支持的集成](overview.md)（LangChain、OpenAI、LiteLLM 等）——
请优先使用该集成：它只需一行配置即可为你采集输入、输出、Token 用量与成本。

## 安装

首先，安装 Opik 包：

```bash wordWrap
pip install opik
```

## 配置

可以通过在机器上运行一次 `opik configure` 来配置 SDK 凭据：

```bash wordWrap
opik configure
```

也可以通过设置环境变量：

### Opik Cloud

```bash wordWrap
export OPIK_API_KEY="<YOUR_API_KEY>"
export OPIK_WORKSPACE="<YOUR_WORKSPACE>"
```

你可以在 [Opik 仪表盘](https://www.comet.com/opik) 中找到 API Key 和工作区名称。

### 自托管

```bash wordWrap
export OPIK_URL_OVERRIDE="http://localhost:5173/api"
```

如果你的 Opik 实例地址与默认值不同，请将该 URL 替换为你的实例地址。

设置 `OPIK_PROJECT_NAME` 可控制 Trace 记录到哪个项目；默认值为 `Default Project`。完整选项列表与优先级规则请参见
[SDK 配置](../tracing/advanced/sdk_configuration.md)。

## 完整示例

下面是一个完整示例，演示如何使用 Opik SDK 为一个聊天机器人应用埋点：

```python wordWrap
# Dependencies: opik

import time

import opik
from opik import opik_context


@opik.track(type="llm")
def llm_completion(user_request: str) -> str:
    """Simulates a call to an LLM provider."""
    llm_prompt = f"User question: {user_request}\n\nProvide a concise answer about the weather."

    # Simulate LLM thinking time
    time.sleep(0.5)

    chatbot_response = "It's sunny with a high of 75°F in your area today!"

    # Attach model, provider and token usage so Opik can compute cost
    opik_context.update_current_span(
        input={"prompt": llm_prompt},
        model="gpt-4",
        provider="openai",
        usage={
            "prompt_tokens": 10,
            "completion_tokens": 25,
            "total_tokens": 35,
        },
        metadata={"temperature": 0.7, "max_tokens": 100},
    )

    return chatbot_response


@opik.track(project_name="opik-sdk-example")
def chatbot_conversation(user_request: str) -> str:
    """The entrypoint: creates the trace that every nested span is attached to."""
    print(f"User request: {user_request}")

    # Group related traces into a single conversational thread, and tag the trace
    opik_context.update_current_trace(
        thread_id="user_12345",
        metadata={"conversation.id": "conv_12345", "conversation.type": "weather_inquiry"},
        tags=["chatbot", "weather"],
    )

    # Simulate initial processing
    time.sleep(0.2)

    print("Generating LLM response...")
    chatbot_response = llm_completion(user_request)
    print("LLM generation completed")

    print(f"Chatbot response: {chatbot_response}")
    return chatbot_response


if __name__ == "__main__":
    chatbot_conversation("What's the weather like today?")

    # Ensure all traces are flushed before the program exits
    opik.flush_tracker()

    print("\nTraces have been sent to Opik.")
    print("You can view them in your Opik project.")
```

`@opik.track` 装饰器会为它包装的每个函数创建一个 Span。最外层的被装饰调用还会创建
Trace，嵌套调用会自动挂载到该 Trace 上——因此 `llm_completion` 会作为
`chatbot_conversation` 的子 Span 出现，无需手动传递 ID。默认情况下，输入和输出取自函数的参数
与返回值。

使用 `thread_id` 可以将相关 Trace 归组到同一个对话线程中。
创建的线程可用于评估多轮对话，详见 [多轮对话](../evaluation/evaluate_threads.md) 指南。

## Span 类型

通过 `type` 参数告诉 Opik 该 Span 代表哪种工作类型。支持的取值有 `general`（默认）、
`llm`、`tool` 和 `guardrail`：

```python wordWrap
@opik.track(type="tool")
def search_weather(city: str) -> dict:
    return {"city": city, "forecast": "sunny"}
```

将 Span 标记为 `llm` 才能使其参与 Token 与成本核算，因此请为任何调用模型提供商的函数
使用该类型。

## 追踪成本

Opik 根据 `llm` Span 上的 `model`、`provider` 和 `usage` 字段计算成本。可像上面的示例那样使用
`update_current_span` 设置这些字段，并采用标准的 OpenAI Token 键名：

```python wordWrap
@opik.track(type="llm")
def llm_call(prompt: str) -> str:
    opik_context.update_current_span(
        model="gpt-4",
        provider="openai",
        usage={"prompt_tokens": 10, "completion_tokens": 25, "total_tokens": 35},
    )
    return "..."
```

对于 Opik 不会自动定价的模型，你可以直接设置 `total_cost`。详情请参见
[成本追踪](../tracing/advanced/cost_tracking.md)。

## 追踪无法使用装饰器的代码

当你想追踪的代码不是可装饰的函数时——例如较长函数中的某个代码块，或第三方
调用——请改用 `start_as_current_span` 上下文管理器。如果当前没有活跃的 Trace，
它会创建父 Trace：

```python wordWrap
import opik

with opik.start_as_current_span(name="retrieve_documents", type="tool") as span:
    span.update(input={"query": "weather today"})
    documents = my_retriever("weather today")
    span.update(output={"documents": documents})
```

## 退出前刷新

SDK 会在后台批量发送数据，因此短生命周期的脚本可能在数据全部送达前就退出。
请在进程结束前调用 `opik.flush_tracker()`（如上面的示例所示），或者为入口函数上的 `@opik.track`
传入 `flush=True`：

```python wordWrap
@opik.track(flush=True)
def main():
    ...
```

长时间运行的服务不需要这样做——后台发送器会自行跟上。

## 后续步骤

* [记录 Trace](../tracing/advanced/log_traces.md) —— 底层的 `Opik` 客户端，适用于装饰器与上下文
  管理器都不适用的场景
* [SDK 配置](../tracing/advanced/sdk_configuration.md) —— 所有配置选项及其优先级
* [记录分布式 Trace](../tracing/advanced/log_distributed_traces.md) —— 跨多个服务追踪一个请求
* [Python SDK 参考](https://www.comet.com/docs/opik/python-sdk-reference/index.html) —— 完整的 API 参考