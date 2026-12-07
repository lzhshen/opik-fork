> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Few-Shot Bayesian Optimizer

> 了解如何使用 Few-Shot Bayesian Optimizer 通过贝叶斯优化技术，为基于对话的提示词找到最优的少样本示例。

FewShotBayesianOptimizer 是一个成熟的提示词优化工具，它使用贝叶斯优化技术，将你样本问题中的相关示例
添加到系统提示词中。

> **Note**
>
> 当你的主要目标是为主指令提示词找到最优数量和组合的少样本示例（演示），
> 尤其是针对 **对话模型** 时，`FewShotBayesianOptimizer` 是强有力的选择。如果你的任务表现高度依赖上下文示例的质量与相关性，那么该优化器非常理想。

## 工作原理

`FewShotBayesianOptimizer` 使用贝叶斯优化，为对话模型找出随基础指令提示词一起包含的最优少样本示例集合与数量。
它使用 [Optuna](https://optuna.org/)（一个超参数优化框架）来引导对最优少样本示例集合与数量的搜索。

![FewShot Bayesian Optimizer](../../../../_assets/images/a9326b902b53-345b3413b4fd2c3109d59fd857596e971083192ddbe3d5e81affd60a2c427490.webp)

## 快速开始

你可以按以下步骤使用 `FewShotBayesianOptimizer` 优化提示词：

```python maxLines=1000 wordWrap
from opik_optimizer import FewShotBayesianOptimizer
from opik.evaluation.metrics import LevenshteinRatio
from opik_optimizer import datasets, ChatPrompt

# Initialize optimizer
optimizer = FewShotBayesianOptimizer(
    model="openai/gpt-4",
    model_parameters={
        "temperature": 0.1,
        "max_tokens": 5000
    },
)

# Prepare dataset
dataset = datasets.hotpot(count=300)

# Define metric and prompt (see docs for more options)
def levenshtein_ratio(dataset_item, llm_output):
    return LevenshteinRatio().score(reference=dataset_item["answer"], output=llm_output)

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "Provide an answer to the question."},
        {"role": "user", "content": "{question}"}
    ]
)

# Run optimization
results = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    n_samples=100
)

# Access results
results.display()
```

## 配置选项

### 优化器参数

该优化器具有以下参数：

**`model`** `str` — default: openai/gpt-5-nano

优化器内部推理（生成少样本模板）所用的 LiteLLM 模型名称

---

**`model_parameters`** `dict[str, typing.Any] | None`

可选，优化器内部 LLM 调用所用的 LiteLLM 参数字典。常用参数：temperature、max_tokens、max_completion_tokens、top_p。

---

**`min_examples`** `int` — default: 2

提示词中包含的最少示例数量

---

**`max_examples`** `int` — default: 8

提示词中包含的最多示例数量

---

**`n_threads`** `int` — default: 8

用于并行评估的线程数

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

可选的实验配置，用于记录额外的元数据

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

贝叶斯优化的试验次数（默认：10）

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

**`args`** `Any`

---

**`kwargs`** `Any`

---

### 模型支持

使用 `FewShotBayesianOptimizer` 时需要考虑两个模型：

* `FewShotBayesianOptimizer.model`：用于生成少样本模板与占位符的模型。
* `ChatPrompt.model`：用于评估提示词的模型。

`model` 参数接受任何 LiteLLM 支持的模型字符串（例如 `"gpt-4o"`、`"azure/gpt-4"`、
`"anthropic/claude-opus-4-7"`、`"gemini/gemini-1.5-pro"`）。你也可以通过 `model_parameters`
参数传入额外的模型参数：

```python wordWrap
optimizer = FewShotBayesianOptimizer(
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