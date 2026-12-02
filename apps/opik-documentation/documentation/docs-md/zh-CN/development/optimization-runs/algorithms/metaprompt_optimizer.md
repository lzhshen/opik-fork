> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# MetaPrompt Optimizer

> 了解如何使用 MetaPrompt Optimizer，通过系统化分析与迭代改进来精炼和提升你的 LLM 提示词。

MetaPrompter 是一个专为元提示词优化而设计的优化器。它通过对提示词模板、指令和示例进行系统化分析与改进，专注于提升提示词的结构与有效性。

> **注意**
>
> 当你已有一个初始指令提示词，并希望借助 LLM 驱动的建议迭代改进其措辞、结构和清晰度时，`MetaPromptOptimizer` 是一个很好的选择。它擅长通用性的提示词改进，适用于你的提示词核心思路不错、但对 LLM 而言表达还可以更好，或者你希望探索推理模型所提出的变体的场景。

## 工作原理

`MetaPromptOptimizer` 使用一个「推理」LLM 来评审和改进你的初始提示词，从而自动完成提示词的精炼过程。以下是概念层面的拆解：

![MetaPrompt Optimizer](../../../../_assets/images/d58278ded49f-d27fed22f853edaa0861efb4eef43ada0602833b04b1ea0b94d7cb564f8c8b00.webp)

> **提示**
>
> 该优化器是开源的，你可以在 [Opik 仓库](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/src/opik_optimizer/algorithms/meta_prompt_optimizer)中查看代码。

## 快速开始

你可以按以下步骤使用 `MetaPromptOptimizer` 优化提示词：

```python maxLines=1000 wordWrap
from opik_optimizer import MetaPromptOptimizer
from opik.evaluation.metrics import LevenshteinRatio
from opik_optimizer import datasets, ChatPrompt

# Initialize optimizer
optimizer = MetaPromptOptimizer(
    model="openai/gpt-4",
    model_parameters={
        "temperature": 0.1,
        "max_tokens": 5000
    },
    n_threads=8,
    seed=42
)

# Prepare dataset
dataset = datasets.hotpot(count=300)

# Define metric and task configuration (see docs for more options)
def levenshtein_ratio(dataset_item, llm_output):
    return LevenshteinRatio().score(reference=dataset_item['answer'], output=llm_output)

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

**`model`** `str` — 默认值：openai/gpt-5-nano

优化器内部推理/生成调用所使用的 LiteLLM 模型名

---

**`model_parameters`** `dict[str, typing.Any] | None`

可选的字典，包含优化器内部 LLM 调用的 LiteLLM 参数。常用参数：temperature、max_tokens、max_completion_tokens、top_p。

---

**`prompts_per_round`** `int` — 默认值：4

每轮优化生成的候选提示词数量

---

**`enable_context`** `bool` — 默认值：True

推理改进方案时是否包含任务相关的上下文

---

**`n_threads`** `int` — 默认值：12

用于提示词评估的并行线程数

---

**`verbose`** `int` — 默认值：1

控制内部日志/进度条（0=关闭，1=开启）

---

**`seed`** `int` — 默认值：42

用于复现的随机种子

---

### `optimize_prompt` 参数

`optimize_prompt` 方法具有以下参数：

**`prompt`** `ChatPrompt`

待优化的 ChatPrompt。可包含 system/user/assistant 消息、工具以及模型配置。

---

**`dataset`** `Dataset`

包含评估样本的 Opik Dataset。评估时每个条目都会传入提示词。

---

**`metric`** `Callable`

评估函数，接收 (dataset_item, llm_output) 并返回分数（float）。分数越高表示表现越好。

---

**`agent`** `OptimizableAgent | None`

用于运行提示词的 Agent 实例。请传入实例而非类。若为 None，则使用默认的基于 LiteLLM 的 Agent。

---

**`experiment_config`** `dict | None`

可选元数据字典，随 Opik 实验一起记录。便于追踪实验参数和上下文。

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

**`auto_continue`** `bool` — 默认值：False

若为 True，优化器在仍有改进时可能越过 max_trials 继续运行。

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

**`max_trials`** `int` — 默认值：10

所有轮次中总共评估的提示词上限。达到该上限时优化器停止。

---

**`allow_tool_use`** `bool` — 默认值：True

评估期间是否允许执行工具。

---

**`optimize_prompts`** `bool | str | list[str] | None` — 默认值：system

优化器可以修改哪些提示词角色，例如 `"system"`、`"user"`，或角色列表。

---

**`optimize_tools`** `bool | dict[str, bool] | None`

优化 `ChatPrompt.tools` 中定义的工具描述。参见[优化工具（MCP）](../optimization/optimize_tools.md)。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

### 模型支持

使用 `MetaPromptOptimizer` 时需要考虑两个模型：

* `MetaPromptOptimizer.model`：用于推理和候选生成的模型。
* `ChatPrompt.model`：用于评估提示词的模型。

`model` 参数接受任何 LiteLLM 支持的模型字符串（例如 `"gpt-4o"`、`"azure/gpt-4"`、`"anthropic/claude-opus-4-7"`、`"gemini/gemini-1.5-pro"`）。你也可以通过 `model_parameters` 参数传入额外的模型参数：

```python wordWrap
optimizer = MetaPromptOptimizer(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

## MCP 工具调用支持

MetaPrompt Optimizer 是目前唯一支持 **MCP（Model Context Protocol）工具调用优化** 的优化器。这意味着你可以优化包含 MCP 工具和 function call 的提示词。

> **注意**
>
> MCP 工具调用优化是一项专门功能，使优化器能够理解和优化通过 Model Context Protocol 使用外部工具和函数的提示词。对于需要工具使用的复杂智能体工作流尤其实用。

关于工具优化的全面信息，参见[工具优化指南](tool_optimization.md)。

## 研究与参考

* [Meta-Prompting for Language Models](https://arxiv.org/abs/2401.12954)