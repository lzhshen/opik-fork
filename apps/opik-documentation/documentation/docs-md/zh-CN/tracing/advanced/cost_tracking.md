> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 成本跟踪

Opik 的设计目标是：通过测量所有 Trace 中的 token 用量，跟踪并监控 LLM 应用的成本。使用 Opik 仪表盘，你可以分析支出模式并快速识别成本异常。Opik 中的所有成本均为估算值，以 USD 显示。

## 在仪表盘中监控成本

你可以使用 Opik 仪表盘在三个层级查看成本：Span、Trace 和项目。每个层级都会提供关于应用成本结构的不同视角。

### Span 级成本

单个 Span 会显示 Trace 中各 LLM Span 计算出的成本（USD）：

![](../../../_assets/images/00a4f42b7dbb-26e16cce0421d3bda2609c11088a4375cf8714c0f37c619cfb380fcfa8c4e186.webp)

### Trace 级成本

如果你使用了 Opik 的某个集成，我们会自动汇总 Trace 中所有 Span 的成本，以计算 Trace 总成本：

![](../../../_assets/images/4b587f7aa79a-8cf4021c1de6be704bbc119840d0008c6a50346bfd640e976835a573bf367f21.webp)

### 项目级分析

在以下位置跟踪项目整体成本：

1. 主项目视图，通过 Estimated Cost 列查看：

   ![](../../../_assets/images/1eae961b5272-7f41db7266ca09606d32be42bf220a1b53c90001172875d77417535c1834b731.webp)

2. 项目的 Metrics 标签页，显示成本随时间变化的趋势：

   ![](../../../_assets/images/a346163fb3ab-ec4d95fdeb6758d97e362584f5eec766cdf92ea1661d8d0e44b92042eb8faa48.webp)

## 以编程方式获取成本

你可以通过编程方式获取 Span 和 Trace 的估算成本。请注意，如果 Span 或 Trace 使用了不支持的模型，成本将为 `None`。

### 获取 Span 成本

```python wordWrap
import opik

client = opik.Opik()

span = client.get_span_content("<SPAN_ID>")
# Returns estimated cost in USD, or None for unsupported models
print(span.total_estimated_cost)
```

### 获取 Trace 成本

```python wordWrap
import opik

client = opik.Opik()

trace = client.get_trace_content("<TRACE_ID>")
# Returns estimated cost in USD, or None for unsupported models
print(trace.total_estimated_cost)
```

## 手动设置提供商和模型名称

如果你没有使用 Opik 的集成，Opik 仍然可以计算成本。为此，你需要确保 Span 类型为 `llm`，并且需要传入：

1. `provider`：提供商名称，通常是 `openai`、`anthropic` 或 `google_ai` 等（最新的提供商列表可在 `opik.LLMProvider` 枚举对象中找到）
2. `model`：模型名称
3. `usage`：本次 LLM 调用的输入、输出和总 token 数。

然后你可以更新代码以记录 Trace 和 Span：

### 函数装饰器

如果你使用函数装饰器，则需要使用 `update_current_span` 方法：

```python wordWrap
from opik import track, opik_context

@track(type="llm") # Note - Specifying the type is this is important
def llm_call(input):
  opik_context.update_current_span(
    provider="openai",
    model="gpt-3.5-turbo",
    usage={
      "prompt_tokens": 4,
      "completion_tokens": 6,
      "total_tokens": 10
    }
  )
  return "Hello, world!"

llm_call("Hello world!")
```

### 底层 Python SDK

使用底层 Python SDK 时，你需要更新 `client.span` 或 `trace.span` 方法：

```python wordWrap
import opik

client = opik.Opik()

trace = client.trace(
  name="custom_trace",
  input={"text": "Hello world!"},
)

# Logging the LLM call
span = trace.span(
  name="llm_call",
  type="llm",
  input={"text": "Hello world!"},
  output={"response": "Hello world!"},
  provider="openai",
  model="gpt-3.5-turbo",
  usage={
    "prompt_tokens": 4,
    "completion_tokens": 6,
    "total_tokens": 10
  }
)
```

## 手动设置 Span 成本

当你需要设置自定义成本或使用不支持的模型时，可以手动设置 Span 的成本。根据使用场景，有两种方法：

### 在创建 Span 时设置成本

如果你手动创建 Span，可以在创建 Span 时直接设置成本：

```python wordWrap
from opik import track, opik_context

@track
def llm_call(input):
  opik_context.update_current_span(
    total_cost=0.05,
  )
  return "Hello, world!"

llm_call("Hello world!")
```

### 在 Span 完成后更新成本

使用 Opik 集成时，Span 会被自动创建和关闭，因此无法在它们处于打开状态时更新。不过，你可以在之后使用 `update_span` 方法更新成本。这非常适合实现周期性的成本估算任务：

```python wordWrap
from opik import Opik
from opik.rest_api.types.span_public import SpanPublic

# Define your own cost mapping for different models
TOKEN_COST = {
    ("openai.chat", "gpt-4o-2024-08-06"): {
        "input_tokens": 2.5e-06,
        "output_tokens": 1e-05,
    }
}

# This part would be custom for your use-case and is only here for example
def compute_cost_for_span(span: SpanPublic):
    provider = span.provider or span.input.get("ai.model.provider")
    model = span.model or span.output.get("gen_ai.response.model")
    usage = span.usage

    if (provider, model) in TOKEN_COST:
        model_cost = TOKEN_COST[(provider, model)]
        cost = (
            usage["input_tokens"] * model_cost["input_tokens"]
            + usage["output_tokens"] * model_cost["output_tokens"]
        )
        return cost
    return None

def update_span_costs(project_name, trace_id=None):
    opik_client = Opik()

    # Find LLM spans that don't have estimated costs
    spans = opik_client.search_spans(
        project_name=project_name,
        trace_id=trace_id,
        filter_string='type="llm" and total_estimated_cost=0',
    )

    for span in spans:
        cost = compute_cost_for_span(span)

        if cost:
            print(f"Updating span {span.id} of trace {span.trace_id} with cost: {cost}")
            opik_client.update_span(
                trace_id=span.trace_id,
                parent_span_id=span.parent_span_id,
                project_name=project_name,
                id=span.id,
                total_cost=cost,
            )

# Example usage in a CRON job
if __name__ == "__main__":
    update_span_costs("your-project-name")
```

这种方法在以下场景中尤其有用：

* 使用自动成本跟踪尚不支持的模型或提供商
* 你与提供商有自定义的价格协议
* 你想跟踪模型用量之外的其他成本
* 你需要将成本估算实现为后台进程
* 使用 Span 被自动管理的集成

> **提示**
>
> 你可以将成本更新函数作为 CRON 任务运行，自动为创建时没有成本信息的 Span 更新成本。这在生产环境中尤其有价值，因为此时所有 Span 的准确成本数据至关重要。

## 支持的模型、提供商与集成

Opik 目前会为以下 Python SDK 集成中的所有 LLM 调用自动计算成本：

* [Google ADK 集成](../../integrations/adk.md)
* [AWS Bedrock 集成](../../integrations/bedrock.md)
* [LangChain 集成](../../integrations/langchain.md)
* [OpenAI 集成](../../integrations/openai.md)
* [LiteLLM 集成](https://docs.litellm.ai/docs/observability/opik_integration)
* [Anthropic 集成](../../integrations/anthropic.md)
* [CrewAI 集成](../../integrations/crewai.md)
* [Google AI 集成](../../integrations/gemini.md)
* [Haystack 集成](../../integrations/haystack.md)
* [LlamaIndex 集成](../../integrations/llama_index.md)

### 支持的提供商

以下 LLM 提供商支持成本跟踪（将括号中的名称作为 Span 的 `provider` 传入；最常见的几个也可在 `opik.LLMProvider` 枚举中找到）：

* **OpenAI**（`openai`）- 由 OpenAI 托管的模型（[https://platform.openai.com](https://platform.openai.com)）
* **Anthropic**（`anthropic`）- 由 Anthropic 托管的模型（[https://www.anthropic.com](https://www.anthropic.com)）
* **Vertex AI 上的 Anthropic**（`anthropic_vertexai`）- 由 Google Vertex AI 托管的 Anthropic 模型
* **Google AI**（`google_ai`）- 托管在 Google AI Studio 中的 Gemini 模型（[https://ai.google.dev/aistudio](https://ai.google.dev/aistudio)）
* **Google Vertex AI**（`google_vertexai`）- 托管在 Google Vertex AI 中的 Gemini 模型（[https://cloud.google.com/vertex-ai](https://cloud.google.com/vertex-ai)）
* **AWS Bedrock**（`bedrock`）- 由 AWS Bedrock 托管的模型（[https://aws.amazon.com/bedrock](https://aws.amazon.com/bedrock)）
* **Groq**（`groq`）- 由 Groq 托管的模型（[https://groq.com](https://groq.com)）
* **TypeSafe AI**（`typesafe`）- 由 TypeSafe AI 托管的 Jev System One 模型（[https://typesafe.ai](https://typesafe.ai)）

你可以在
[model_prices_and_context_window.json 文件](https://github.com/comet-ml/opik/blob/main/apps/opik-backend/src/main/resources/model_prices_and_context_window.json)中找到这些提供商支持模型的完整列表。

> **提示**
>
> 我们正在积极扩展成本跟踪支持。需要支持更多模型或提供商？请[提交功能请求](https://github.com/comet-ml/opik/issues)，帮助我们确定开发优先级。