> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# HRPO（Hierarchical Reflective Prompt Optimizer）

> 了解如何使用 HRPO（Hierarchical Reflective Prompt Optimizer），通过对失败模式的系统化根本原因分析和针对性改进来提升提示词。

`HRPO`（Hierarchical Reflective Prompt Optimizer）使用分层根本原因分析来识别并处理提示词中的特定失败模式。它分析评估结果，识别失败样本中的模式，并生成针对性改进，以系统地解决每种失败模式。

> **注意**
>
> 在代码中使用 `HRPO` 类（例如 `from opik_optimizer import HRPO`）。底层模块名仍为 `hierarchical_reflective_optimizer`，以保持向后兼容。

> **注意**
>
> 当你有一个复杂的提示词，并希望基于「为什么」它会失败的理解来改进它时，`HRPO` 是最理想的选择。与其他生成大量随机变体的优化器不同，该优化器会系统化地分析失败、识别根本原因，并针对每个具体问题做出精准改进。

## 工作原理

HRPO（Hierarchical Reflective Prompt Optimizer）由 Opik 团队开发，用于改进那些可能已经过数轮人工提示词工程的提示词。它专注于识别提示词失败的原因，然后更新提示词以解决这些问题。

由于数据集可能很大，我们把分析拆分为多个批次并行处理，然后综合所有批次的发现，识别出提示词的核心问题。

![HRPO (Hierarchical Reflective Prompt Optimizer)](../../../../_assets/images/8cc00d1cf616-c87ce55f64966aec2c7891b93dcc7591026fe92f7d9233fc68a224f29a62d6bd.webp)

> **提示**
>
> 该优化器是开源的，你可以在 [Opik 仓库](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/src/opik_optimizer/algorithms/hierarchical_reflective_optimizer)中查看根本原因分析代码和提示词。

## 快速开始

你可以使用 `HRPO` 优化提示词：

```python maxLines=1000 wordWrap
from opik_optimizer import HRPO, ChatPrompt, datasets
from opik.evaluation.metrics.score_result import ScoreResult

# 1. Define your evaluation dataset
dataset = datasets.hotpot(count=300)  # or use your own dataset

# 2. Configure the evaluation metric (MUST return reasons!)
def answer_quality_metric(dataset_item, llm_output):
    reference = dataset_item.get("answer", "")

    # Your scoring logic
    is_correct = reference.lower() in llm_output.lower()
    score = 1.0 if is_correct else 0.0

    # IMPORTANT: Provide detailed reasoning
    if is_correct:
        reason = f"Output contains the correct answer: '{reference}'"
    else:
        reason = f"Output does not contain expected answer '{reference}'. Output was too vague or incorrect."

    return ScoreResult(
        name="answer_quality",
        value=score,
        reason=reason  # Critical for root cause analysis!
    )

# 3. Define your initial prompt
initial_prompt = ChatPrompt(
    messages=[
        {
            "role": "system",
            "content": "You are a helpful assistant that answers questions accurately."
        },
        {
            "role": "user",
            "content": "Question: {question}\n\nProvide a concise answer."
        }
    ]
)

# 4. Initialize HRPO
optimizer = HRPO(
    model="gpt-4o",
    n_threads=8,
    max_parallel_batches=5,
    seed=42,
    model_parameters={"temperature": 0.7}
)

# 5. Run the optimization
optimization_result = optimizer.optimize_prompt(
    prompt=initial_prompt,
    dataset=dataset,
    metric=answer_quality_metric,
    n_samples=100,
    max_trials=5,
    project_name="reflective_optimization",
)

# 6. View the results
optimization_result.display()
```

## 配置选项

### 优化器参数

该优化器具有以下参数：

**`model`** `str`

优化器内部推理/生成调用所使用的 LiteLLM 模型名

---

**`n_threads`** `int`

---

**`verbose`** `int`

控制内部日志/进度条（0=关闭，1=开启）。

---

**`seed`** `int`

用于复现的随机种子（默认值：42）

---

**`max_parallel_batches`** `int`

---

**`batch_size`** `int`

---

**`convergence_threshold`** `float`

---

**`model_parameters`** `dict[str, typing.Any] | None`

可选的字典，包含优化器内部 LLM 调用的 LiteLLM 参数。

---

### `optimize_prompt` 参数

`optimize_prompt` 方法具有以下参数：

**`prompt`** `ChatPrompt`

---

**`dataset`** `Dataset`

Opik 数据集名称，或 Opik 数据集

---

**`metric`** `Callable`

指标函数，该函数应有两个参数：

---

**`agent`** `OptimizableAgent | None`

用于运行提示词的 Agent 实例。请传入实例而非类。若为 None，则使用默认的基于 LiteLLM 的 Agent。

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

每次评估使用的数据集条目数。可使用数量（例如 `50`）、小数（例如 `0.1`）、百分比（例如 "10%"），或用 "all"/"full"/None 表示完整数据集。

---

**`n_samples_minibatch`** `int | None`

内部循环 minibatch 的可选样本数（默认为 n_samples）。

---

**`n_samples_strategy`** `str | None`

子采样策略（默认值："random_sorted"）。

---

**`auto_continue`** `bool`

---

**`project_name`** `str | None`

优化运行所使用的 Opik 项目。回退顺序为 `OPIK_PROJECT_NAME` 环境变量，然后是 "Optimization"。试验的 Trace 记录到数据集所属的项目。

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时使用的可选 ID。

---

**`validation_dataset`** `Dataset | None`

可选的验证数据集，用于对候选进行排序。

---

**`max_trials`** `int`

---

**`allow_tool_use`** `bool`

评估期间是否允许执行工具。

---

**`optimize_prompts`** `bool | str | list[str] | None`

优化器可以修改哪些提示词角色，例如 `"system"`、`"user"`，或角色列表。

---

**`optimize_tools`** `bool | dict[str, bool] | None`

优化 `ChatPrompt.tools` 中定义的工具描述。参见[优化工具（MCP）](../optimization/optimize_tools.md)。

---

**`kwargs`** `Any`

---

### 模型支持

使用 `HRPO` 时需要考虑两个模型：

* `HRPO.model`：用于根本原因分析和失败模式归纳的模型。
* `ChatPrompt.model`：用于评估提示词的模型。

`model` 参数接受任何 LiteLLM 支持的模型字符串（例如 `"gpt-4o"`、`"azure/gpt-4"`、`"anthropic/claude-opus-4-7"`、`"gemini/gemini-1.5-pro"`）。你也可以通过 `model_parameters` 参数传入额外的模型参数：

```python wordWrap
optimizer = HRPO(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

## 后续步骤

1. 浏览各个[优化器](overview.md)，了解算法细节。
2. 参阅[常见问题](../faq.md)，了解常见疑问和故障排查。
3. 参阅 [API 参考](../advanced/api_reference.md)，了解详细配置选项。