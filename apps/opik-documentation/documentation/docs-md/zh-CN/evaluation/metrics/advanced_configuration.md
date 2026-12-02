> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 高级配置

> 通过异步评分、评估器温度和 logprob 处理来微调 Opik 指标

# 高级配置

Opik 的指标提供了多个面向高级用户的控制项，让你可以把评估调整为适合自身工作流的形式。本指南介绍最常见的调整方式：异步评分、评估器随机性以及对数概率（log probability）处理。

## 使用 `ascore` 进行异步评分

每个内置指标都继承自 `BaseMetric`，其中定义了 `score` 的异步对应方法 `ascore`。当你需要在异步流水线中运行评估，或者底层提供方（例如 LangChain、Ragas）要求事件循环时，请使用它。

**`Awaiting an async metric`**

```python title="Awaiting an async metric" wordWrap
import asyncio

from opik.evaluation.metrics import Hallucination

metric = Hallucination()

async def evaluate_async():
    result = await metric.ascore(
        input="What is the capital of France?",
        output="The capital is Berlin.",
    )
    return result

score = asyncio.run(evaluate_async())
print(score.value, score.reason)
```

在同步代码中你仍然可以调用 `score`——需要时 Opik 会在底层运行异步实现。与异步框架（FastAPI 端点、流式智能体，或使用 `nest_asyncio` 的 notebook）集成时，优先采用显式的 `await metric.ascore(...)` 形式。

## 控制评估器温度

基于 GEval 的评审器接受 `temperature` 参数。较低的温度通过保持评估器确定性来提升可复现性；较高的值会探索更多评分标准变化，并可能暴露边界情况。

**`Custom temperature`**

```python title="Custom temperature" wordWrap
from opik.evaluation.metrics import ComplianceRiskJudge

deterministic = ComplianceRiskJudge(temperature=0.0)
exploratory = ComplianceRiskJudge(temperature=0.4)
```

Opik 按 `(task, criteria, model, completion_kwargs)` 组合缓存评估器的思维链提示词。更改 `temperature` 或其他 LiteLLM 关键字参数（例如 `top_p`）会生成新的缓存条目，从而保证实验相互隔离。

## 对数概率与评估器模型

当 LiteLLM 后端支持 `logprobs` 和 `top_logprobs` 时，Opik 会自动请求它们以稳定 GEval 分数（与原始论文保持一致）。如果你切换到不暴露对数概率的模型，指标仍然可用——分数仅由原始判定结果计算得出。

你可以在运行时检查评估器的能力：

```python wordWrap
metric = ComplianceRiskJudge(model="gpt-4o-mini")
print("logprobs" in metric._model.supported_params)
```

如果你需要传递额外的 LiteLLM 选项（例如 `response_format` 或 `frequency_penalty`），请手动实例化 `LiteLLMChatModel` 并将其传给指标：

**`Custom LiteLLM configuration`**

```python title="Custom LiteLLM configuration" wordWrap
from opik.evaluation.models.litellm import LiteLLMChatModel
from opik.evaluation.metrics import Hallucination

custom_provider = LiteLLMChatModel(
    model_name="gpt-4o-mini",
    temperature=0.2,
    frequency_penalty=0.3,
)

metric = Hallucination(model=custom_provider)
```

由于模型指纹是缓存键的一部分，更改这些关键字参数会强制生成新的评估器评分标准。

## 追踪控制

大多数指标都接受 `track` 和 `project_name` 关键字参数，你可以借此决定每次运行是否写入 Opik，以及归属哪个项目：

```python wordWrap
metric = DialogueHelpfulnessJudge(track=False)
```

当在 LLM 评审指标（例如 `Hallucination`、`AnswerRelevance` 或 `DialogueHelpfulnessJudge`）上设置 `track=False` 时，它会同时禁用该指标 `score` 方法以及评审器所用的底层 LLM 调用的追踪。这样可以确保追踪行为一致——如果你为某个指标禁用了追踪，所有相关的 LLM 调用也会从 Trace 中排除。

在本地运行快速的临时实验时请禁用追踪，或者设置 `project_name="llm-migration"` 按计划对评估进行分组。