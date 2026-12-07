> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# GEPA 优化器

> 通过 Opik 的 `GepaOptimizer` 调用外部 GEPA 包，借助反思模型为单轮任务优化单个系统提示词。

`GepaOptimizer` 封装了外部 [GEPA](https://github.com/gepa-ai/gepa) 包，用于为单轮任务优化
单个系统提示词。它把 Opik 数据集与指标映射为 GEPA 期望的格式，使用任务模型和反思模型执行
GEPA 的优化过程，并返回与 Opik SDK 兼容的标准 `OptimizationResult`。

> **Note**
>
> 当你有一个单轮任务（一次用户输入 → 一次模型响应）并希望用反思驱动的搜索来优化
> 系统提示词时，`GepaOptimizer` 非常理想。

## 工作原理

GEPA 优化器结合两种关键方法来优化智能体：

1. **反思（Reflection）**：优化器利用评估结果来改进提示词。
2. **进化（Evolution）**：优化器使用进化算法来探索提示词空间。

你可以在 [GEPA 论文](https://arxiv.org/abs/2507.19457)中了解更多算法细节，简而言之，
优化器会：

![GEPA Optimizer](../../../../_assets/images/dfba89061d61-dbd510a3af98454deb7d178897c244838a025c4b3db5ac88170c9762d62a9420.webp)

## 快速开始

```python wordWrap
"""
Optimize a simple system prompt on the tiny_test dataset.
Requires: pip install gepa, and a valid OPENAI_API_KEY for LiteLLM-backed models.
"""
from typing import Any, Dict

from opik.evaluation.metrics import LevenshteinRatio
from opik.evaluation.metrics.score_result import ScoreResult

from opik_optimizer import ChatPrompt, datasets
from opik_optimizer.gepa_optimizer import GepaOptimizer

def levenshtein_ratio(dataset_item: Dict[str, Any], llm_output: str) -> ScoreResult:
    return LevenshteinRatio().score(reference=dataset_item["label"], output=llm_output)

dataset = datasets.tiny_test()

prompt = ChatPrompt(
    system="You are a helpful assistant. Answer concisely with the exact answer.",
    user="{text}",
)

optimizer = GepaOptimizer(
    model="openai/gpt-4o-mini",
    n_threads=6,
    model_parameters={"temperature": 0.2, "max_tokens": 200},
)

result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    max_trials=12,
    reflection_minibatch_size=2,
    n_samples=5,
)

result.display()
```

### 确定性与工具使用

* GEPA 的种子会直接传递给底层的 `gepa.optimize` 调用，但提示词中的任何非确定性因素（工具调用、非零温度、外部 API）仍会引入方差。若要单独验证种子效果，请禁用工具或使用缓存响应。
* GEPA 会在优化循环内部发出自己的基线评估。你会看到一个来自 Opik 包装层的基线分数，以及第一个试验之前来自 GEPA 的另一个基线分数；这是预期行为，不会重复消耗指标预算。
* 只有当 GEPA 接受了至少 `reflection_minibatch_size` 个不重复的提示词后，反思才会触发。如果 minibatch 大于试验预算，优化器会记录一条警告并跳过反思。
* 反思调用使用 `GepaOptimizer.model`，以 Opik Span 的形式记录，并计入本次运行报告的 LLM 成本。它们**不是**指标调用，因此 `max_trials` 不会限制它们——一次运行通常产生的反思调用远多于试验次数，因为一次候选在 mini-batch 上落败的迭代只会消耗 `2 * reflection_minibatch_size` 次指标调用。运行会在结果详情中以 `reflection_call_count` 报告总数；可设置 `max_reflection_calls` 来限制它。
* GEPA 支持**评估期间使用工具**（`allow_tool_use=True`），但**尚不支持** `optimize_tools=True`。在适配器支持之前，工具描述优化请求会被降级/阻止。

### GEPA 分数与 Opik 分数

* **GEPA Score** 列反映 GEPA 在其训练/验证划分上计算出的聚合分数，用于决定哪些候选留在 Pareto 前沿上。它有助于理解 GEPA 的进化搜索如何对提示词排序。
* **Opik Score** 列是通过 Opik 指标流水线在同一数据集上（遵循 `n_samples`）新执行的评估。与基线或其他优化器对比时，你应该使用这个分数。
* 由于 GEPA 分数基于 GEPA 的内部聚合，它对同一提示词可能与 Opik 分数不同。这是预期现象——把 GEPA 分数视为解释 GEPA 为何保留或丢弃某个候选的提示，最终对比则依赖 Opik 分数。

### `skip_perfect_score`

* 当 `skip_perfect_score=True` 时，GEPA 会立即忽略任何 GEPA 分数达到或超过 `perfect_score` 阈值（默认 `1.0`）的候选。这样搜索会继续朝不完美的提示词推进，而不是把预算花在精炼已经完美的提示词上。
* 如果你的指标上限低于 `1.0`，或者你仍想看到 GEPA 如何变异一个满分提示词——例如你关心的是由 Opik 的重新打分环节而非 GEPA 的聚合来打破平局——请设置 `skip_perfect_score=False`。

## 配置选项

### 优化器参数

该优化器具有以下参数：

**`model`** `str` — default: openai/gpt-5-nano

优化算法所用的 LiteLLM 模型名称

---

**`model_parameters`** `dict[str, typing.Any] | None`

可选，优化器内部 LLM 调用所用的 LiteLLM 参数字典。常用参数：temperature、max_tokens、max_completion_tokens、top_p。

---

**`n_threads`** `int` — default: 6

用于评估的并行线程数

---

**`verbose`** `int` — default: 1

控制内部日志/进度条（0=关闭，1=开启）

---

**`seed`** `int` — default: 42

用于可复现的随机种子

---

### `optimize_prompt` 参数

`optimize_prompt` 方法具有以下参数：

**`prompt`** `ChatPrompt`

要优化的提示词

---

**`dataset`** `Dataset`

用于优化的 Opik 数据集

---

**`metric`** `Callable`

用于评估的指标函数

---

**`agent`** `OptimizableAgent | None`

用于运行提示词的智能体实例。请传入实例，而非类。如果为 None，则使用默认的基于 LiteLLM 的智能体。

---

**`experiment_config`** `dict | None`

可选的实验配置

---

**`n_samples`** `int | float | str | None`

每次评估使用的数据集条目数量。可以使用计数（例如 `50`）、小数比例（例如 `0.1`）、百分比（例如 "10%"），或 "all"/"full"/None 表示完整数据集。

---

**`n_samples_minibatch`** `int | None`

内层循环 minibatch 的可选样本数量（默认取 n_samples）。

---

**`n_samples_strategy`** `str | None`

子采样的抽样策略（默认："random_sorted"）。

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

优化运行所属的 Opik 项目。回退顺序为 `OPIK_PROJECT_NAME` 环境变量，然后是 "Optimization"。试验 Trace 会记录到数据集所在的项目。

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可选的 ID。

---

**`validation_dataset`** `Dataset | None`

可选，用于对候选进行排序的验证数据集。

---

**`max_trials`** `int` — default: 10

要测试的不同提示词的最大数量（默认：10）

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具。

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

优化器可以修改哪些提示词角色，例如 `"system"`、`"user"`，或角色列表。

---

**`optimize_tools`** `bool | dict[str, bool] | None`

该优化器不支持此参数。系统会记录一条警告并忽略该值。

---

**`reflection_minibatch_size`** `int` — default: 3

反思 minibatch 的大小（默认：3）

---

**`max_reflection_calls`** `int` — default: 0

反思 LLM 调用的上限——即 GEPA 为提出新候选而发起的调用，它们不属于指标调用，会在此基础上另行计费。默认值为 `0`，表示无上限：GEPA 会按搜索所需频繁地进行反思。设置正数可为反思开销设定边界；达到上限后运行即停止，并报告 `finish_reason="reflection_budget"`（若一次运行同时耗尽完整指标预算，则报告 `max_trials`，因为试验才是其结束的原因）。反思调用随引擎迭代次数而非试验次数增长，因此请依据运行报告的 `reflection_call_count` 来设定，而不是依据 `max_trials`。

---

**`candidate_selection_strategy`** `str` — default: pareto

候选选择策略（可选 "pareto"、"current_best" 或 "epsilon_greedy"；默认："pareto"）

---

**`skip_perfect_score`** `bool` — default: True

跳过满分的候选（默认：True）

---

**`perfect_score`** `float` — default: 1.0

视为满分的分数（默认：1.0）

---

**`use_merge`** `bool` — default: False

启用合并操作（默认：False）

---

**`max_merge_invocations`** `int` — default: 5

合并调用的最大次数（默认：5）

---

**`run_dir`** `str | None`

运行输出目录（默认：None）

---

**`track_best_outputs`** `bool` — default: False

在优化过程中跟踪最佳输出（默认：False）

---

**`display_progress_bar`** `bool` — default: False

显示进度条（默认：False）

---

**`seed`** `int` — default: 42

用于可复现的随机种子（默认：42）

---

**`raise_on_exception`** `bool` — default: True

抛出异常而不是继续执行（默认：True）

---

**`kwargs`** `Any`

---

### 模型支持

GEPA 协调两个模型上下文：

* `GepaOptimizer.model`：优化器用于内部推理（反思、变异提示词等）的 LiteLLM 模型字符串。
* `ChatPrompt.model`：针对你的数据集进行评估的模型——它应与你在生产环境中运行的模型一致。

将 `model` 设为任何 LiteLLM 支持的提供方（例如 `"gpt-4o"`、`"azure/gpt-4"`、`"anthropic/claude-opus-4-7"`、`"gemini/gemini-1.5-pro"`），并在需要调节 temperature、最大 token 数或其他限制时通过 `model_parameters` 传入额外参数：

```python wordWrap
optimizer = GepaOptimizer(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

反思在内部处理；没有单独的 `reflection_model` 参数可设置。

## 限制与建议

* **聚焦指令**：当前包装层优化的是提示词中的指令/系统部分。如果你高度依赖少样本示例，可以考虑将 GEPA 与 Few-Shot Bayesian 优化器或 Evolutionary 运行搭配使用。
* **反思可能失准**：GEPA 的反思式变异效果取决于你提供的指标理由。如果 `ScoreResult.reason` 含义模糊，优化器可能会强化不良行为。在大规模运行 GEPA 之前，请先投入精力完善描述性的指标。
* **关注成本**：尽管 GEPA 比某些基于 RL 的方法更节省样本，反思与 Pareto 打分在每次试验中仍会消耗多次 LLM 调用。请从较小的 `max_trials` 开始，并监控 API 用量。

## 后续步骤

1. 浏览具体的[优化器](overview.md)了解算法细节。
2. 参阅[常见问题](../faq.md)获取常见问题与故障排除帮助。
3. 参阅 [API 参考](../advanced/api_reference.md)了解详细的配置选项。