> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义指标

> 构建专用指标、集成外部模型，并在多次优化中复用它们。

当内置指标不够用时（领域特定评分、精确的安全检查、独特的多模态检查），请使用自定义指标。先从 Opik 评估核心文档入手，了解已有内容：

* [评估概念](../../../evaluation/concepts.md) – 术语与生命周期。
* [指标概览](../../../evaluation/metrics/overview.md) – 默认启发式指标（ROUGE、BLEU、Hallucination 等）。
* [LLM 作为评审的模式](../../../evaluation/advanced/evaluate_agent_trajectory.md) – Opik 如何针对多轮 Trace 运行评审模型。

## 设计原则

* **确定性** – 缓存外部模型调用。在模型支持的情况下，将 temperature 设为 0 并设置 seed 值，以提高重复运行结果一致的可能性。注意，即使采用这些设置，也并非所有模型都能保证输出确定。
* **可解释** – 始终在 `ScoreResult` 上设置 `reason`，以便仪表盘更好展示。
* **可组合** – 将辅助函数封装为工具模块，让多个优化器共享。
* **分层** – 从单一指标开始，需要权衡时再通过 `MultiMetricObjective` 组合它们。
* **成本** - 如果评估依赖计算和 API 调用，请考虑成本影响。

## 示例：安全 + 完整性指标

```python wordWrap
from opik.evaluation.metrics import AnswerRelevance
from opik.evaluation.metrics.score_result import ScoreResult
from some_safety_model import classify_risk

safety_model = classify_risk.Client()

def safety_and_completeness(item, output):
    relevance = AnswerRelevance().score(
        context=[item["answer"]], output=output, input=item["question"]
    )
    safety = safety_model.score(text=output)

    value = 1.0 if relevance.value > 0.75 and safety["label"] == "safe" else 0.0
    reason = f"Relevant={relevance.value:.2f}, safety={safety['label']}"

    return ScoreResult(name="safety_completeness", value=value, reason=reason)
```

## 指标构建模块

* **单一指标** – 每个关注点实现一个可调用对象（准确度、语气、成本）。保持它们在不同提示词间可复用。
* **多指标目标** – 需要平衡时，用权重组合单一指标，例如准确度（0.7）+ 风格（0.3）。模板见 [多指标优化](../optimization/define_metrics.md#组合指标)。
* **LLM 作为评审** – 在指标内部调用评估模型（OpenAI、Anthropic 等）。始终包含详细的提示词以保持结果稳定，并明白反思式优化器会继承这些评审调用中的任何噪声。
* **启发式** – 利用 `/evaluation/metrics` 中的内置指标，而不是重新发明经典评分。可以像上例那样将启发式与自定义逻辑组合。

## 测试

* 编写 pytest 用例，把固定的数据集项输入指标并断言预期分数。
* 在 CI 中对黄金数据集运行指标，以捕获回归。
* 对于多指标目标，添加测试验证权重变化的行为符合预期（例如权重越高，敏感度越高）。

## 相关文档

* [定义指标](../optimization/define_metrics.md)
* [评估概念](../../../evaluation/concepts.md)
* [LLM 评审工作流](../../../evaluation/advanced/evaluate_agent_trajectory.md)
* [指标概览](../../../evaluation/metrics/overview.md)