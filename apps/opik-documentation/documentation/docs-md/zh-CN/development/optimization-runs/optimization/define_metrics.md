> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 定义指标

> 为 Agent Optimizer 运行创建可靠的指标与复合目标。

指标驱动优化器的决策。本指南介绍如何从 Opik 的评估目录中快速挑选经过验证的预设，并说明在你的用例有需要时如何扩展它们。如果你需要完整理论，请参阅[评估概念](../../../evaluation/concepts.md)和[指标总览](../../../evaluation/metrics/overview.md)。

## 指标构成

指标是一个可调用对象，签名为 `(dataset_item, llm_output) -> ScoreResult | float`。使用 `ScoreResult` 可以附加名称和原因。

```python wordWrap
from opik.evaluation.metrics.score_result import ScoreResult

def short_answer(item, output):
    is_short = len(output) <= 200
    return ScoreResult(
        name="short_answer",
        value=1.0 if is_short else 0.0,
        reason="Answer under 200 chars" if is_short else "Answer too long"
    )
```

## 组合指标

使用 `MultiMetricObjective` 平衡多个目标（准确率、风格、安全性）。

```python wordWrap
from opik_optimizer import MultiMetricObjective
from opik.evaluation.metrics import LevenshteinRatio, AnswerRelevance

objective = MultiMetricObjective(
    weights=[0.6, 0.4],
    metrics=[
        lambda item, output: LevenshteinRatio().score(reference=item["answer"], output=output),
        lambda item, output: AnswerRelevance().score(
            context=[item["answer"]], output=output, input=item["question"]
        ),
    ],
    name="accuracy_and_relevance",
)
```

> **提示**
>
> 权重之和不必等于 1；请选择能突出对用例最关键指标的数字。

### 纳入成本与时长指标

在复合目标中加入基于 Span 的指标（如成本和时长），就可以在优化质量的同时优化效率。这些指标需要访问 `task_span` 参数：

```python wordWrap
from opik_optimizer import MultiMetricObjective
from opik.evaluation.metrics import AnswerRelevance
from opik_optimizer.metrics import SpanCost, SpanDuration

# Regular metric without task_span
def answer_relevance(dataset_item, llm_output):
    metric = AnswerRelevance()
    return metric.score(
        context=[dataset_item["answer"]], 
        output=llm_output, 
        input=dataset_item["question"]
    )

# Built-in span metrics can be normalized with target= for clean multi-metric weighting.
# invert=True (default) means lower raw value -> higher score.
cost = SpanCost(target=0.01, invert=True, name="cost_score")
duration = SpanDuration(target=6.0, invert=True, name="duration_score")

# Combine quality, cost, and speed metrics on a common [0, 1] scale
objective = MultiMetricObjective(
    metrics=[answer_relevance, cost, duration],
    weights=[0.33, 0.33, 0.33],  # equally optimize for accuracy, cost and duration/latency
    name="quality_cost_speed",
)
```

仓库中的完整端到端示例参见：
[multi_metric_cost_duration_example.py](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/scripts/multi_metric_cost_duration_example.py)

> **注意**
>
> 像 `SpanCost` 和 `SpanDuration` 这类基于 Span 的指标在评估时会自动接收 `task_span` 参数，其中包含智能体运行的执行信息。使用原始（未归一化）的成本或时长值时，请在 `MultiMetricObjective` 中使用负权重以最小化它们。使用按目标归一化的指标（`target=`）时，请使用正权重，因为这些分数会被映射为「越高越好」的尺度。

> **注意**
>
> 方向控制是显式的：
>
> * `invert=True`（默认）用于效率类指标，即原始值越低得分越高。
> * 如果你的目标应当奖励更高的原始值，则使用 `invert=False`。
>   省略 `target` 时，这些指标返回原始值（而非归一化分数）。

## 推荐预设

| 场景                | 指标                                                                       | 说明                                                                    |
| ----------------------- | ---------------------------------------------------------------------------- | ------------------------------------------------------------------------ |
| 事实问答              | `LevenshteinRatio` 或 `ExactMatch`                                           | 适用于纯文本数据集；确定性且成本低。               |
| 检索 / 落地   | `AnswerRelevance`                                                            | 通过 `context=[item["answer"]]` 或检索到的文档传入参考上下文。 |
| 安全性                  | `Moderation` 或自定义 LLM 作为评审                                        | 与 `MultiMetricObjective` 组合以拦截不安全的回答。              |
| 多轮轨迹 | [Agent 轨迹评估器](../../../evaluation/advanced/evaluate_agent_trajectory.md) | 评估完整对话，而不仅是最终输出。                   |

在编写自定义指标前，请先复用这些经验做法——它们大多已从 `opik.evaluation.metrics` 导入。

## 优化器内置指标

Opik Optimizer 还内置了用于常见优化设置的指标辅助工具：

| 指标                      | 导入                                                         | 使用场景                                                                        |
| --------------------------- | -------------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| `LevenshteinAccuracyMetric` | `from opik_optimizer.metrics import LevenshteinAccuracyMetric` | 使用 `answer` 或 `highlights` 等数据集键进行快速的字符串相似度准确率计算。 |
| `SpanCost`                  | `from opik_optimizer.metrics import SpanCost`                  | 通过 `target=` 归一化和 `invert=` 方向控制来计算成本。          |
| `SpanDuration`              | `from opik_optimizer.metrics import SpanDuration`              | 通过 `target=` 归一化和 `invert=` 方向控制来计算时长。      |

使用内置指标的示例：

```python wordWrap
from opik_optimizer import MultiMetricObjective
from opik_optimizer.metrics import LevenshteinAccuracyMetric, SpanCost, SpanDuration

accuracy = LevenshteinAccuracyMetric(reference_key="answer")
cost = SpanCost(target=0.01, invert=True, name="cost_score")
duration = SpanDuration(target=6.0, invert=True, name="duration_score")

objective = MultiMetricObjective(
    metrics=[accuracy, cost, duration],
    weights=[0.5, 0.25, 0.25],  # all metrics already normalized to [0, 1]
    name="accuracy_cost_duration",
)
```

## 打造优秀指标的检查清单

* **返回解释**——填充 `reason`，以便反思型优化器对失败模式进行归类。
* **避免随机性**——确定性指标可避免优化器追逐噪声。
* **限制运行时间**——尽可能使用缓存的参考或轻量模型；过重的指标会拖慢试验。
* **记录元数据**——如果后续想按样本可视化属性，请在 `ScoreResult` 中包含 `details`。

当预设无法满足需求时，可转向[自定义指标](../advanced/custom_metrics.md)，实现 LLM 作为评审的流程或领域特定的评分。

## 测试指标

1. 在启动优化前，先针对少量数据集行进行试运行。
2. 使用 `optimizer.task_evaluator.evaluate_prompt` 用你的指标评估单个提示词。
3. 在 Opik 仪表盘中查看每个样本的原因，确认它们符合预期。

## 相关资源

* 深入阅读：[多指标优化指南](#组合指标)
* API 参考：[`ScoreResult`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/ScoreResult.html)
* 进阶主题：[自定义指标](../advanced/custom_metrics.md)