> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Evolutionary Optimizer：遗传算法

> 了解如何使用 Evolutionary Optimizer 通过遗传算法发现最优提示词，支持多目标优化与由 LLM 驱动的遗传操作。

`EvolutionaryOptimizer` 使用遗传算法来精炼并发现有效的提示词。它迭代地进化提示词种群，应用选择、交叉和变异操作，
找出能最大化给定评估指标的提示词。该优化器还可以执行多目标优化（例如在最大化分数的同时最小化提示词长度），
并利用 LLM 实现更复杂的遗传操作。

> **Note**
>
> 当你想探索一个非常多样的提示词结构范围，或需要同时优化多个目标（例如性能分数与提示词长度）时，
> `EvolutionaryOptimizer` 是很好的选择。它的优势在于能够跳出局部最优，并通过其进化机制发现新颖的提示词
> 方案，尤其是在搭配由 LLM 驱动的遗传算子时。

## 工作原理

`EvolutionaryOptimizer` 构建在 [DEAP](https://deap.readthedocs.io/) 进化计算库之上。该优化器的核心概念是：
我们在多个代际中进化一个提示词种群，以找出最好的那一个。

我们使用不同的技术来进化提示词种群：

* **选择（Selection）**：我们从种群中选出最好的提示词作为下一代的父代。
* **交叉（Crossover）**：我们交叉父代以生成下一代的子代。
* **变异（Mutation）**：我们对子代进行变异，形成新的提示词种群。

我们重复这一过程若干代，直到找到最佳提示词。

![Evolutionary Optimizer](../../../../_assets/images/09297d0a8e47-8ff8f88d1c3a5609fb072da58920937893032cf4fb458d9465c2cfdbd1bf7d91.webp)

> **Tip**
>
> 该优化器是开源的，你可以在
> [Opik 仓库](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/src/opik_optimizer/algorithms/evolutionary_optimizer)中查看代码。

## 快速开始

你可以使用 `EvolutionaryOptimizer` 来优化提示词：

```python maxLines=1000 wordWrap
from opik_optimizer import EvolutionaryOptimizer
from opik.evaluation.metrics import LevenshteinRatio # or any other suitable metric
from opik_optimizer import datasets, ChatPrompt

# 1. Define your evaluation dataset
dataset = datasets.tiny_test() # Replace with your actual dataset

# 2. Configure the evaluation metric
def levenshtein_ratio(dataset_item, llm_output):
    return LevenshteinRatio().score(reference=dataset_item["label"], output=llm_output)

# 3. Define your base prompt and task configuration
initial_prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{text}"}
    ]
)

# 4. Initialize the EvolutionaryOptimizer
optimizer = EvolutionaryOptimizer(
    model="openai/gpt-4o-mini",
    model_parameters={"temperature": 0.4},
    population_size=20,
    num_generations=10,
)

# 5. Run the optimization
optimization_result = optimizer.optimize_prompt(
    prompt=initial_prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    n_samples=5
)

# 6. View the results
optimization_result.display()
```

## 配置选项

### 优化器参数

该优化器具有以下参数：

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`population_size`** `int` — default: 30

---

**`num_generations`** `int` — default: 15

---

**`mutation_rate`** `float` — default: 0.2

---

**`crossover_rate`** `float` — default: 0.8

---

**`tournament_size`** `int` — default: 4

---

**`elitism_size`** `int` — default: 3

---

**`adaptive_mutation`** `bool` — default: True

---

**`enable_moo`** `bool` — default: True

---

**`enable_llm_crossover`** `bool` — default: True

---

**`output_style_guidance`** `str | None`

---

**`infer_output_style`** `bool` — default: False

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

### `optimize_prompt` 参数

`optimize_prompt` 方法具有以下参数：

**`prompt`** `ChatPrompt`

要优化的提示词

---

**`dataset`** `Dataset`

用于评估的数据集

---

**`metric`** `Callable`

用于优化的指标函数，应接受 `dataset_item` 与 `llm_output` 参数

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

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具。

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

优化器可以修改哪些提示词角色，例如 `"system"`、`"user"`，或角色列表。

---

**`optimize_tools`** `bool | dict[str, bool] | None`

优化 `ChatPrompt.tools` 中定义的工具描述。参见[优化工具（MCP）](../optimization/optimize_tools.md)。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

## 模型支持

使用 `EvolutionaryOptimizer` 时需要考虑两个模型：

* `EvolutionaryOptimizer.model`：用于进化提示词种群的模型。
* `ChatPrompt.model`：用于评估提示词的模型。

`model` 参数接受任何 LiteLLM 支持的模型字符串（例如 `"gpt-4o"`、`"azure/gpt-4"`、
`"anthropic/claude-opus-4-7"`、`"gemini/gemini-1.5-pro"`）。你也可以通过 `model_parameters`
参数传入额外的模型参数：

```python wordWrap
optimizer = EvolutionaryOptimizer(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

## 后续步骤

1. 浏览具体的[优化器](overview.md)了解算法细节。
2. 参阅[常见问题](../faq.md)获取常见问题与故障排除帮助。
3. 参阅 [API 参考](../advanced/api_reference.md)了解详细的配置选项。