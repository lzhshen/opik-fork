> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 智能体优化器 API 参考

> **注意**
>
> 在 Opik 2.0 中，数据集和实验按项目隔离。创建数据集和运行实验时请务必指定 `project_name`，以便它们关联到正确的项目。

Opik 智能体优化器 SDK 提供了一整套用于优化 LLM 提示词和智能体的工具。本参考文档记录了所有优化器都遵循的标准化 API，以确保不同优化算法之间的一致性与互操作性。

## 关键特性

* **标准化 API**：所有优化器都遵循相同的 `optimize_prompt()` 方法接口
* **多种算法**：支持多种优化策略，包括进化式、少样本、元提示词和 GEPA
* **MCP 支持**：内置对 Model Context Protocol 工具调用与优化的支持
* **一致的结果**：所有优化器都返回标准化的 `OptimizationResult` 对象
* **计数器跟踪**：内置 LLM 与工具调用计数器，用于监控用量
* **向后兼容**：通过 kwargs 提取保留所有原始参数
* **弃用警告**：对已弃用参数给出清晰警告并提供迁移指导

## 核心类

SDK 提供多个优化器类，它们都继承自 `BaseOptimizer` 并实现同一套标准化接口：

* **ParameterOptimizer**：使用贝叶斯优化调整 LLM 调用参数（temperature、top_p 等）
* **FewShotBayesianOptimizer**：使用少样本学习结合贝叶斯优化
* **MetaPromptOptimizer**：采用元提示词技术进行优化
* **EvolutionaryOptimizer**：使用遗传算法进行提示词演化
* **GepaOptimizer**：利用 GEPA（Genetic-Pareto）优化方法
* **HRPO（Hierarchical Reflective Prompt Optimizer）**：使用分层根因分析进行有针对性的提示词精炼

## 标准化方法签名

所有优化器都以相同签名实现这些核心方法：

### optimize_prompt()

```python wordWrap
def optimize_prompt(
    self,
    prompt: ChatPrompt | dict[str, ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    **kwargs: Any,
) -> OptimizationResult
```

## 弃用警告

以下参数已弃用，并将在未来版本中移除：

### 构造函数参数

* 优化器构造函数中的 **`num_threads`**：请改用 `n_threads`

### 迁移示例

```python wordWrap
# ❌ Deprecated
optimizer = FewShotBayesianOptimizer(
    model="gpt-4o-mini",
    num_threads=16,  # Deprecated
)

# ✅ Correct
optimizer = FewShotBayesianOptimizer(
    model="gpt-4o-mini",
    n_threads=16,  # Use n_threads instead
)
```

## FewShotBayesianOptimizer

```python wordWrap
FewShotBayesianOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    min_examples: int = 2,
    max_examples: int = 8,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    enable_columnar_selection: bool = True,
    enable_diversity: bool = True,
    enable_multivariate_tpe: bool = True,
    enable_optuna_pruning: bool = True,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95
)
```

**参数：**

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`min_examples`** `int` — default: 2

---

**`max_examples`** `int` — default: 8

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`name`** `str | None`

---

**`enable_columnar_selection`** `bool` — default: True

---

**`enable_diversity`** `bool` — default: True

---

**`enable_multivariate_tpe`** `bool` — default: True

---

**`enable_optuna_pruning`** `bool` — default: True

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的具名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用只含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

可选的采样标签，用于对每个候选执行确定性下采样。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool = False,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool` — default: False

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt 或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集，用于反馈/上下文）TODO/FIXME：该参数将被 dataset_training 取代。目前它作为训练数据集参数使用。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于提示词执行的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

实验的可选配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 Trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可使用的可选 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于对候选排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认 True）

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许优化的提示词角色

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅由明确说明支持工具优化的优化器提供。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

优化上下文

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**参数：**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等的优化上下文。

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**参数：**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**参数：**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

## GepaOptimizer

```python wordWrap
GepaOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None
)
```

**参数：**

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`name`** `str | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的具名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用只含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

可选的采样标签，用于对每个候选执行确定性下采样。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt 或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集，用于反馈/上下文）TODO/FIXME：该参数将被 dataset_training 取代。目前它作为训练数据集参数使用。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于提示词执行的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

实验的可选配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 Trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可使用的可选 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于对候选排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认 True）

---
**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许哪些提示词角色参与优化

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅由明确声明支持工具优化的优化器提供支持。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**Parameters:**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等的优化上下文。

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**Parameters:**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**Parameters:**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

## MetaPromptOptimizer

```python wordWrap
MetaPromptOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    prompts_per_round: int = 4,
    enable_context: bool = True,
    num_task_examples: int = 5,
    task_context_columns: list[str] | None = None,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    use_hall_of_fame: bool = True,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95
)
```

**Parameters:**

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`prompts_per_round`** `int` — default: 4

---

**`enable_context`** `bool` — default: True

---

**`num_task_examples`** `int` — default: 5

---

**`task_context_columns`** `list[str] | None`

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`name`** `str | None`

---

**`use_hall_of_fame`** `bool` — default: True

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的命名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用只含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

可选的采样标签，用于对每个候选进行确定性二次采样。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**Parameters:**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**Parameters:**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**Parameters:**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**Parameters:**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt 或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集——用于反馈/上下文） TODO/FIXME：该参数将被 dataset_training 取代。目前它充当训练数据集参数。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于执行提示词的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

可选实验配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批量的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认为 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时使用的可选 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于对候选排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认 True）

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许哪些提示词角色参与优化

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅由明确声明支持工具优化的优化器提供支持。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

优化上下文

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**Parameters:**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等的优化上下文。

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**Parameters:**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**Parameters:**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

## EvolutionaryOptimizer

```python wordWrap
EvolutionaryOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    population_size: int = 30,
    num_generations: int = 15,
    mutation_rate: float = 0.2,
    crossover_rate: float = 0.8,
    tournament_size: int = 4,
    elitism_size: int = 3,
    adaptive_mutation: bool = True,
    enable_moo: bool = True,
    enable_llm_crossover: bool = True,
    enable_semantic_crossover: bool = False,
    output_style_guidance: str | None = None,
    infer_output_style: bool = False,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95
)
```

**Parameters:**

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

**`enable_semantic_crossover`** `bool` — default: False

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

**`name`** `str | None`

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的命名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用只含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

可选的采样标签，用于对每个候选进行确定性二次采样。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**Parameters:**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**Parameters:**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt，或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集，用于反馈/上下文）TODO/FIXME：该参数将被 dataset_training 取代。目前它用作训练数据集参数。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于执行提示词的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

实验的可选配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认为 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 Trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可使用的可选 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于对候选项排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认为 True）

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许参与优化的提示词角色

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅由明确文档说明支持工具优化的优化器支持。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**参数：**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等内容的优化上下文

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**参数：**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**参数：**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

## HierarchicalReflectiveOptimizer

```python wordWrap
HierarchicalReflectiveOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    reasoning_model: str | None = None,
    reasoning_model_parameters: dict[str, typing.Any] | None = None,
    max_parallel_batches: int = 5,
    batch_size: int = 25,
    convergence_threshold: float = 0.01,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95
)
```

**参数：**

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`reasoning_model`** `str | None`

---

**`reasoning_model_parameters`** `dict[str, typing.Any] | None`

---

**`max_parallel_batches`** `int` — default: 5

---

**`batch_size`** `int` — default: 25

---

**`convergence_threshold`** `float` — default: 0.01

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`name`** `str | None`

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的具名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用仅含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

用于对每个候选项进行确定性采样的可选采样标签。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt，或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集，用于反馈/上下文）TODO/FIXME：该参数将被 dataset_training 取代。目前它用作训练数据集参数。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于执行提示词的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

实验的可选配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认为 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 Trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可使用的可选 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于对候选项排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认为 True）

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许参与优化的提示词角色

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅由明确文档说明支持工具优化的优化器支持。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

优化上下文

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**参数：**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等内容的优化上下文

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**参数：**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**参数：**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

## ParameterOptimizer

```python wordWrap
ParameterOptimizer(
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    default_n_trials: int = 20,
    local_search_ratio: float = 0.3,
    local_search_scale: float = 0.2,
    n_threads: int = 12,
    verbose: int = 1,
    seed: int = 42,
    name: str | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95
)
```

**参数：**

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`default_n_trials`** `int` — default: 20

---

**`local_search_ratio`** `float` — default: 0.3

---

**`local_search_scale`** `float` — default: 0.2

---

**`n_threads`** `int` — default: 12

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`name`** `str | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

### 方法

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的具名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用仅含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

用于对每个候选项进行确定性采样的可选采样标签。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**
**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_optimizer_metadata

```python wordWrap
get_optimizer_metadata()
```

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_parameter

```python wordWrap
optimize_parameter(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    parameter_space: opik_optimizer.algorithms.parameter_optimizer.ops.search_ops.ParameterSearchSpace | collections.abc.Mapping[str, typing.Any],
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    experiment_config: dict | None = None,
    max_trials: int | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    project_name: str = 'Optimization',
    sampler: optuna.samplers._base.BaseSampler | None = None,
    callbacks: list[collections.abc.Callable[[optuna.study.study.Study, optuna.trial._frozen.FrozenTrial], None]] | None = None,
    timeout: float | None = None,
    local_trials: int | None = None,
    local_search_scale: float | None = None,
    optimization_id: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

用于配合调优参数进行评估的提示词或提示词字典。当传入字典时，每个提示词的参数会被独立优化。

---

**`dataset`** `Dataset`

提供评估样本的数据集

---

**`metric`** `MetricFunction`

需要最大化的目标函数

---

**`parameter_space`** `opik_optimizer.algorithms.parameter_optimizer.ops.search_ops.ParameterSearchSpace | collections.abc.Mapping[str, typing.Any]`

可调参数的搜索空间定义。对于多提示词场景，不带前缀的参数会按每个提示词分别展开；已带前缀的参数（例如 'analyze.temperature'）保持原样。

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

可选的验证数据集。注意：由于 ParameterOptimizer 的内部实现限制，该参数当前尚未被充分利用，建议在使用此优化器时不要使用。

---

**`experiment_config`** `dict | None`

可选的实验元数据

---

**`max_trials`** `int | None`

试验总次数（为 None 时使用 default_n_trials）

---

**`n_samples`** `int | float | str | None`

每次试验用于评估的数据集样本数量（为 None 表示全部）

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认 "random_sorted"）

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于执行评估的可选自定义智能体实例

---

**`project_name`** `str` — default: Optimization

用于记录 Trace 的 Opik 项目名称（默认："Optimization"）

---

**`sampler`** `optuna.samplers._base.BaseSampler | None`

要使用的 Optuna 采样器（默认：带随机种子的 TPESampler）

---

**`callbacks`** `list[collections.abc.Callable[[optuna.study.study.Study, optuna.trial._frozen.FrozenTrial], None]] | None`

Optuna study 的回调函数列表

---

**`timeout`** `float | None`

优化允许的最长时间（秒）

---

**`local_trials`** `int | None`

局部搜索的试验次数（覆盖 local_search_ratio）

---

**`local_search_scale`** `float | None`

局部搜索收窄的缩放因子（0.0-1.0）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可选使用的 ID；若提供，必须是合法的 UUIDv7 字符串。

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

优化上下文

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**参数：**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**参数：**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**参数：**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

## ParameterSearchSpace

```python wordWrap
ParameterSearchSpace(
    parameters: list[opik_optimizer.algorithms.parameter_optimizer.ops.search_ops.ParameterSpec] = PydanticUndefined
)
```

**参数：**

**`parameters`** `list[opik_optimizer.algorithms.parameter_optimizer.ops.search_ops.ParameterSpec]` — default: PydanticUndefined

---

## ParameterSpec

```python wordWrap
ParameterSpec(
    name: <class 'str'>,
    description: str | None = None,
    distribution: <enum 'ParameterType'>,
    low: float | None = None,
    high: float | None = None,
    step: float | None = None,
    scale: Literal['linear', 'log'] = 'linear',
    choices: list[Any] | None = None,
    target: str | collections.abc.Sequence[str] | None = None,
    default: Any | None = None
)
```

**参数：**

**`name`** `<class 'str'>` — default: PydanticUndefined

---

**`description`** `str | None`

---

**`distribution`** `<enum 'ParameterType'>` — default: PydanticUndefined

---

**`low`** `float | None`

---

**`high`** `float | None`

---

**`step`** `float | None`

---

**`scale`** `Literal['linear', 'log']` — default: linear

---

**`choices`** `list[Any] | None`

---

**`target`** `str | collections.abc.Sequence[str] | None`

---

**`default`** `Any | None`

---

## ParameterType

```python wordWrap
ParameterType(
    args: Any,
    kwds: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwds`** `Any`

---

## BaseOptimizer

```python wordWrap
BaseOptimizer(
    model: str,
    verbose: int = 1,
    seed: int = 42,
    model_parameters: dict[str, typing.Any] | None = None,
    reasoning_model: str | None = None,
    reasoning_model_parameters: dict[str, typing.Any] | None = None,
    name: str | None = None,
    skip_perfect_score: bool = True,
    perfect_score: float = 0.95,
    prompt_overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None,
    display: opik_optimizer.utils.display.run.RunDisplay | None = None
)
```

**参数：**

**`model`** `str`

---

**`verbose`** `int` — default: 1

---

**`seed`** `int` — default: 42

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`reasoning_model`** `str | None`

---

**`reasoning_model_parameters`** `dict[str, typing.Any] | None`

---

**`name`** `str | None`

---

**`skip_perfect_score`** `bool` — default: True

---

**`perfect_score`** `float` — default: 0.95

---

**`prompt_overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

---

**`display`** `opik_optimizer.utils.display.run.RunDisplay | None`

---

### Methods

#### begin_round

```python wordWrap
begin_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### cleanup

```python wordWrap
cleanup()
```

#### evaluate

```python wordWrap
evaluate(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

本次运行的优化上下文。

---

**`prompts`** `dict`

要评估的命名提示词字典（例如 \{"main": ChatPrompt(...)}）。单提示词优化使用仅含一个条目的字典。

---

**`experiment_config`** `dict[str, typing.Any] | None`

可选的实验配置。

---

**`sampling_tag`** `str | None`

可选采样标签，用于对每个候选项进行确定性抽样。

---

#### evaluate_prompt

```python wordWrap
evaluate_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    n_threads: int | None = None,
    verbose: int = 1,
    dataset_item_ids: list[str] | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    seed: int | None = None,
    return_evaluation_result: bool = False,
    allow_tool_use: bool | None = None,
    use_evaluate_on_dict_items: bool | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

---

**`dataset`** `Dataset`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`n_threads`** `int | None`

---

**`verbose`** `int` — default: 1

---

**`dataset_item_ids`** `list[str] | None`

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`seed`** `int | None`

---

**`return_evaluation_result`** `bool` — default: False

---

**`allow_tool_use`** `bool | None`

---

**`use_evaluate_on_dict_items`** `bool | None`

---

**`sampling_tag`** `str | None`

---

#### evaluate_with_result

```python wordWrap
evaluate_with_result(
    context: OptimizationContext,
    prompts: dict,
    experiment_config: dict[str, typing.Any] | None = None,
    empty_score: float | None = None,
    n_samples: int | float | str | None = None,
    n_samples_strategy: str | None = None,
    sampling_tag: str | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`empty_score`** `float | None`

---

**`n_samples`** `int | float | str | None`

---

**`n_samples_strategy`** `str | None`

---

**`sampling_tag`** `str | None`

---

#### finish_candidate

```python wordWrap
finish_candidate(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### finish_round

```python wordWrap
finish_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### get_config

```python wordWrap
get_config(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_default_prompt

```python wordWrap
get_default_prompt(
    key: str
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

#### get_history_entries

```python wordWrap
get_history_entries()
```

#### get_history_rounds

```python wordWrap
get_history_rounds()
```

#### get_metadata

```python wordWrap
get_metadata(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### get_prompt

```python wordWrap
get_prompt(
    key: str,
    fmt: Any
)
```

**参数：**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `Any`

---

#### list_prompts

```python wordWrap
list_prompts()
```

#### on_trial

```python wordWrap
on_trial(
    context: OptimizationContext,
    prompts: dict,
    score: float,
    prev_best_score: float | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`prompts`** `dict`

---

**`score`** `float`

---

**`prev_best_score`** `float | None`

---

#### optimize_mcp

```python wordWrap
optimize_mcp(
    args: Any,
    kwargs: Any
)
```

**参数：**

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### optimize_prompt

```python wordWrap
optimize_prompt(
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    dataset: Dataset,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None = None,
    experiment_config: dict | None = None,
    n_samples: int | float | str | None = None,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str | None = None,
    auto_continue: bool = False,
    project_name: str | None = None,
    optimization_id: str | None = None,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None = None,
    max_trials: int = 10,
    allow_tool_use: bool = True,
    optimize_prompts: bool | str | list[str] | None = 'system',
    optimize_tools: bool | dict[str, bool] | None = None,
    args: Any,
    kwargs: Any
)
```

**参数：**

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]`

要优化的提示词（单个 ChatPrompt 或提示词字典）

---

**`dataset`** `Dataset`

Opik 数据集（训练集——用于反馈/上下文）TODO/FIXME：该参数将被 dataset_training 取代。目前它仍作为训练数据集参数使用。

---

**`metric`** `MetricFunction`

签名为 (dataset_item, llm_output) -> float 的指标函数

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

用于执行提示词的可选智能体（默认为 LiteLLMAgent）

---

**`experiment_config`** `dict | None`

实验的可选配置

---

**`n_samples`** `int | float | str | None`

用于评估的样本数量

---

**`n_samples_minibatch`** `int | None`

内层循环小批次的可选样本数量

---

**`n_samples_strategy`** `str | None`

采样策略名称（默认 "random_sorted"）

---

**`auto_continue`** `bool` — default: False

是否自动继续优化

---

**`project_name`** `str | None`

用于记录 Trace 的 Opik 项目名称（默认为 OPIK_PROJECT_NAME 环境变量或 "Optimization"）

---

**`optimization_id`** `str | None`

创建 Opik 优化运行时可选使用的 ID

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

用于候选项排序的可选验证数据集

---

**`max_trials`** `int` — default: 10

优化试验的最大次数

---

**`allow_tool_use`** `bool` — default: True

评估期间是否允许执行工具（默认 True）

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

允许优化的提示词角色

---

**`optimize_tools`** `bool | dict[str, bool] | None`

可选的工具优化选择器。仅支持明确声明支持工具优化的优化器。

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

#### post_baseline

```python wordWrap
post_baseline(
    context: OptimizationContext,
    score: float
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`score`** `float`

---

#### post_optimize

```python wordWrap
post_optimize(
    context: OptimizationContext,
    result: OptimizationResult
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`result`** `OptimizationResult`

---

#### post_round

```python wordWrap
post_round(
    round_handle: Any,
    context: opik_optimizer.core.state.OptimizationContext | None = None,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    dataset_split: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None
)
```

**参数：**

**`round_handle`** `Any`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`dataset_split`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### post_trial

```python wordWrap
post_trial(
    context: OptimizationContext,
    candidate_handle: Any,
    score: float | None,
    metrics: dict[str, typing.Any] | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    trial_index: int | None = None,
    timestamp: str | None = None,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate_handle`** `Any`

---

**`score`** `float | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`trial_index`** `int | None`

---

**`timestamp`** `str | None`

---

**`round_handle`** `typing.Any | None`

---

#### pre_baseline

```python wordWrap
pre_baseline(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

---

#### pre_optimize

```python wordWrap
pre_optimize(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

优化上下文

---

#### pre_round

```python wordWrap
pre_round(
    context: OptimizationContext,
    extras: Any
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`extras`** `Any`

---

#### pre_trial

```python wordWrap
pre_trial(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### record_candidate_entry

```python wordWrap
record_candidate_entry(
    prompt_or_payload: Any,
    score: float | None = None,
    id: str | None = None,
    metrics: dict[str, typing.Any] | None = None,
    notes: str | None = None,
    extra: dict[str, typing.Any] | None = None,
    context: opik_optimizer.core.state.OptimizationContext | None = None
)
```

**参数：**

**`prompt_or_payload`** `Any`

---

**`score`** `float | None`

---

**`id`** `str | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`notes`** `str | None`

---

**`extra`** `dict[str, typing.Any] | None`

---

**`context`** `opik_optimizer.core.state.OptimizationContext | None`

---

#### run_optimization

```python wordWrap
run_optimization(
    context: OptimizationContext
)
```

**参数：**

**`context`** `OptimizationContext`

包含提示词、数据集、指标等的优化上下文

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**参数：**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**参数：**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_candidate

```python wordWrap
start_candidate(
    context: OptimizationContext,
    candidate: Any,
    round_handle: typing.Any | None = None
)
```

**参数：**

**`context`** `OptimizationContext`

---

**`candidate`** `Any`

---

**`round_handle`** `typing.Any | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**参数：**

**`dataset_split`** `str | None`

---

## ChatPrompt

```python wordWrap
ChatPrompt(
    name: str = 'chat-prompt',
    system: str | None = None,
    user: str | None = None,
    messages: list[dict[str, typing.Any]] | None = None,
    tools: list[dict[str, typing.Any]] | collections.abc.Mapping[str, typing.Any] | None = None,
    function_map: collections.abc.Mapping[str, collections.abc.Callable[..., typing.Any]] | None = None,
    model: str = 'openai/gpt-5-nano',
    model_parameters: dict[str, typing.Any] | None = None,
    model_kwargs: dict[str, typing.Any] | None = None,
    kwargs: Any
)
```

**参数：**

**`name`** `str` — default: chat-prompt

---

**`system`** `str | None`

系统提示词

---

**`user`** `str | None`

---

**`messages`** `list[dict[str, typing.Any]] | None`

由 role/content 组成的字典列表，其中 content 可包含 \{input-dataset-field}

---

**`tools`** `list[dict[str, typing.Any]] | collections.abc.Mapping[str, typing.Any] | None`

---

**`function_map`** `collections.abc.Mapping[str, collections.abc.Callable[..., typing.Any]] | None`

---

**`model`** `str` — default: openai/gpt-5-nano

---

**`model_parameters`** `dict[str, typing.Any] | None`

---

**`model_kwargs`** `dict[str, typing.Any] | None`

---

**`kwargs`** `Any`

---

### 方法

#### copy

```python wordWrap
copy()
```

#### get_messages

```python wordWrap
get_messages(
    dataset_item: dict[str, typing.Any] | None = None
)
```

**Parameters:**

**`dataset_item`** `dict[str, typing.Any] | None`

---

#### replace_in_messages

```python wordWrap
replace_in_messages(
    messages: list,
    label: str,
    value: str
)
```

**Parameters:**

**`messages`** `list`

---

**`label`** `str`

---

**`value`** `str`

---

#### set_messages

```python wordWrap
set_messages(
    messages: list
)
```

**Parameters:**

**`messages`** `list`

---

#### to_dict

```python wordWrap
to_dict()
```

## AlgorithmResult

```python wordWrap
AlgorithmResult(
    best_prompts: dict,
    best_score: float,
    history: Sequence = <factory>,
    metadata: dict = <factory>
)
```

**Parameters:**

**`best_prompts`** `dict`

---

**`best_score`** `float`

---

**`history`** `Sequence` — default: \<factory>

---

**`metadata`** `dict` — default: \<factory>

---

## OptimizationResult

```python wordWrap
OptimizationResult(
    schema_version: <class 'str'> = 'v1',
    details_version: <class 'str'> = 'v1',
    optimizer: <class 'str'> = 'Optimizer',
    prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt],
    score: <class 'float'>,
    metric_name: <class 'str'>,
    optimization_id: str | None = None,
    dataset_id: str | None = None,
    initial_prompt: opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt] | None = None,
    initial_score: float | None = None,
    details: dict[str, Any] = PydanticUndefined,
    history: list[dict[str, Any]] = [],
    llm_calls: int | None = None,
    llm_calls_tools: int | None = None,
    llm_cost_total: float | None = None,
    llm_token_usage_total: dict[str, int] | None = None
)
```

**Parameters:**

**`schema_version`** `<class 'str'>` — default: v1

---

**`details_version`** `<class 'str'>` — default: v1

---

**`optimizer`** `<class 'str'>` — default: Optimizer

---

**`prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt]` — default: PydanticUndefined

---

**`score`** `<class 'float'>` — default: PydanticUndefined

---

**`metric_name`** `<class 'str'>` — default: PydanticUndefined

---

**`optimization_id`** `str | None`

---

**`dataset_id`** `str | None`

---

**`initial_prompt`** `opik_optimizer.api_objects.chat_prompt.ChatPrompt | dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt] | None`

---

**`initial_score`** `float | None`

---

**`details`** `dict[str, Any]` — default: PydanticUndefined

---

**`history`** `list[dict[str, Any]]` — default: \[]

---

**`llm_calls`** `int | None`

---

**`llm_calls_tools`** `int | None`

---

**`llm_cost_total`** `float | None`

---

**`llm_token_usage_total`** `dict[str, int] | None`

---

## OptimizationContext

```python wordWrap
OptimizationContext(
    prompts: dict,
    initial_prompts: dict,
    is_single_prompt_optimization: bool,
    dataset: Dataset,
    evaluation_dataset: Dataset,
    validation_dataset: opik.api_objects.dataset.dataset.Dataset | None,
    metric: MetricFunction,
    agent: opik_optimizer.agents.optimizable_agent.OptimizableAgent | None,
    optimization: opik.api_objects.optimization.optimization.Optimization | None,
    optimization_id: str | None,
    experiment_config: dict[str, typing.Any] | None,
    n_samples: int | float | str | None,
    max_trials: int,
    project_name: str,
    n_samples_minibatch: int | None = None,
    n_samples_strategy: str = 'random_sorted',
    allow_tool_use: bool = True,
    baseline_score: float | None = None,
    extra_params: dict = <factory>,
    trials_completed: int = 0,
    should_stop: bool = False,
    finish_reason: Optional = None,
    current_best_score: float | None = None,
    current_best_prompt: dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt] | None = None,
    dataset_split: str | None = None,
    scoring_health: dict[str, int] | None = None
)
```

**Parameters:**

**`prompts`** `dict`

---

**`initial_prompts`** `dict`

---

**`is_single_prompt_optimization`** `bool`

---

**`dataset`** `Dataset`

---

**`evaluation_dataset`** `Dataset`

---

**`validation_dataset`** `opik.api_objects.dataset.dataset.Dataset | None`

---

**`metric`** `MetricFunction`

---

**`agent`** `opik_optimizer.agents.optimizable_agent.OptimizableAgent | None`

---

**`optimization`** `opik.api_objects.optimization.optimization.Optimization | None`

---

**`optimization_id`** `str | None`

---

**`experiment_config`** `dict[str, typing.Any] | None`

---

**`n_samples`** `int | float | str | None`

---

**`max_trials`** `int`

---

**`project_name`** `str`

---

**`n_samples_minibatch`** `int | None`

---

**`n_samples_strategy`** `str` — default: random_sorted

---

**`allow_tool_use`** `bool` — default: True

---

**`baseline_score`** `float | None`

---

**`extra_params`** `dict` — default: \<factory>

---

**`trials_completed`** `int` — default: 0

---

**`should_stop`** `bool` — default: False

---

**`finish_reason`** `Optional`

---

**`current_best_score`** `float | None`

---

**`current_best_prompt`** `dict[str, opik_optimizer.api_objects.chat_prompt.ChatPrompt] | None`

---

**`dataset_split`** `str | None`

---

**`scoring_health`** `dict[str, int] | None`

---

## OptimizationHistoryState

```python wordWrap
OptimizationHistoryState(
    context: Any = None
)
```

**Parameters:**

**`context`** `Any`

---

### 方法

#### clear

```python wordWrap
clear()
```

#### end_round

```python wordWrap
end_round(
    round_handle: Any,
    best_score: float | None = None,
    best_candidate: typing.Any | None = None,
    best_prompt: typing.Any | None = None,
    stop_reason: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    pareto_front: list[dict[str, typing.Any]] | None = None,
    selection_meta: dict[str, typing.Any] | None = None,
    dataset_split: str | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`best_score`** `float | None`

---

**`best_candidate`** `typing.Any | None`

---

**`best_prompt`** `typing.Any | None`

---

**`stop_reason`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

**`selection_meta`** `dict[str, typing.Any] | None`

---

**`dataset_split`** `str | None`

---

#### finalize_stop

```python wordWrap
finalize_stop(
    stop_reason: str | None = None
)
```

**Parameters:**

**`stop_reason`** `str | None`

---

#### get_entries

```python wordWrap
get_entries()
```

#### get_rounds

```python wordWrap
get_rounds()
```

#### record_trial

```python wordWrap
record_trial(
    round_handle: Any,
    score: float | None,
    candidate: typing.Any | None = None,
    trial_index: int | None = None,
    metrics: dict[str, typing.Any] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    timestamp: str | None = None,
    stop_reason: str | None = None,
    candidate_id_prefix: str | None = None
)
```

**Parameters:**

**`round_handle`** `Any`

---

**`score`** `float | None`

---

**`candidate`** `typing.Any | None`

---

**`trial_index`** `int | None`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`timestamp`** `str | None`

---

**`stop_reason`** `str | None`

---

**`candidate_id_prefix`** `str | None`

---

#### set_context

```python wordWrap
set_context(
    context: Any
)
```

**Parameters:**

**`context`** `Any`

---

#### set_default_dataset_split

```python wordWrap
set_default_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

#### set_pareto_front

```python wordWrap
set_pareto_front(
    pareto_front: list[dict[str, typing.Any]] | None
)
```

**Parameters:**

**`pareto_front`** `list[dict[str, typing.Any]] | None`

---

#### set_selection_meta

```python wordWrap
set_selection_meta(
    selection_meta: dict[str, typing.Any] | None
)
```

**Parameters:**

**`selection_meta`** `dict[str, typing.Any] | None`

---

#### start_round

```python wordWrap
start_round(
    round_index: int | None = None,
    extras: dict[str, typing.Any] | None = None,
    timestamp: str | None = None
)
```

**Parameters:**

**`round_index`** `int | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`timestamp`** `str | None`

---

#### with_dataset_split

```python wordWrap
with_dataset_split(
    dataset_split: str | None
)
```

**Parameters:**

**`dataset_split`** `str | None`

---

## OptimizationRound

```python wordWrap
OptimizationRound(
    round_index: int,
    trials: list = <factory>,
    best_score: float | None = None,
    best_so_far: float | None = None,
    best_prompt: typing.Any | None = None,
    best_candidate: typing.Any | None = None,
    candidates: list[dict[str, typing.Any]] | None = None,
    generated_prompts: list[dict[str, typing.Any]] | None = None,
    stop_reason: str | None = None,
    stopped: bool | None = None,
    dataset_split: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    timestamp: str = <factory>
)
```

**Parameters:**

**`round_index`** `int`

---

**`trials`** `list` — default: \<factory>

---

**`best_score`** `float | None`

---

**`best_so_far`** `float | None`

---

**`best_prompt`** `typing.Any | None`

---

**`best_candidate`** `typing.Any | None`

---

**`candidates`** `list[dict[str, typing.Any]] | None`

---

**`generated_prompts`** `list[dict[str, typing.Any]] | None`

---

**`stop_reason`** `str | None`

---

**`stopped`** `bool | None`

---

**`dataset_split`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`timestamp`** `str` — default: \<factory>

---

### 方法

#### to_dict

```python wordWrap
to_dict()
```

## OptimizationTrial

```python wordWrap
OptimizationTrial(
    trial_index: int | None,
    score: float | None,
    candidate: Any,
    metrics: dict[str, typing.Any] | None = None,
    dataset: str | None = None,
    dataset_split: str | None = None,
    candidate_id: str | None = None,
    extras: dict[str, typing.Any] | None = None,
    timestamp: str = <factory>
)
```

**Parameters:**

**`trial_index`** `int | None`

---

**`score`** `float | None`

---

**`candidate`** `Any`

---

**`metrics`** `dict[str, typing.Any] | None`

---

**`dataset`** `str | None`

---

**`dataset_split`** `str | None`

---

**`candidate_id`** `str | None`

---

**`extras`** `dict[str, typing.Any] | None`

---

**`timestamp`** `str` — default: \<factory>

---

### 方法

#### to_dict

```python wordWrap
to_dict()
```

## OptimizableAgent

```python wordWrap
OptimizableAgent(
    prompt: Any = None,
    project_name: Any = None,
    kwargs: Any
)
```

**Parameters:**

**`prompt`** `Any`

---

**`project_name`** `Any`

---

**`kwargs`** `Any`

---

### 方法

#### init_agent

```python wordWrap
init_agent(
    prompt: Any
)
```

**Parameters:**

**`prompt`** `Any`

---

#### init_llm

```python wordWrap
init_llm()
```

#### invoke

```python wordWrap
invoke(
    messages: list,
    seed: int | None = None
)
```

**Parameters:**

**`messages`** `list`

消息字典列表

---

**`seed`** `int | None`

可选的随机种子，用于复现结果。

---

#### invoke_agent

```python wordWrap
invoke_agent(
    prompts: Any,
    dataset_item: Any,
    allow_tool_use: Any = False,
    seed: Any = None
)
```

**Parameters:**

**`prompts`** `Any`

---

**`dataset_item`** `Any`

---

**`allow_tool_use`** `Any` — default: False

---

**`seed`** `Any`

---

#### invoke_agent_candidates

```python wordWrap
invoke_agent_candidates(
    prompts: Any,
    dataset_item: Any,
    allow_tool_use: Any = False,
    seed: Any = None
)
```

**Parameters:**

**`prompts`** `Any`

提示词名称到 ChatPrompt 的映射。

---

**`dataset_item`** `Any`

用于渲染提示词消息的数据集行。

---

**`allow_tool_use`** `Any` — default: False

本次调用是否允许执行工具。

---

**`seed`** `Any`

可选的随机种子，用于复现结果。

---

#### invoke_dataset_item

```python wordWrap
invoke_dataset_item(
    dataset_item: dict
)
```

**Parameters:**

**`dataset_item`** `dict`

---

#### invoke_prompt

```python wordWrap
invoke_prompt(
    prompt: Any,
    dataset_item: Any,
    allow_tool_use: Any = False,
    seed: Any = None
)
```

**Parameters:**

**`prompt`** `Any`

---

**`dataset_item`** `Any`

---

**`allow_tool_use`** `Any` — default: False

---

**`seed`** `Any`

---

#### llm_invoke

```python wordWrap
llm_invoke(
    query: str | None = None,
    messages: list[dict[str, str]] | None = None,
    seed: int | None = None,
    allow_tool_use: bool | None = False
)
```

**Parameters:**

**`query`** `str | None`

---

**`messages`** `list[dict[str, str]] | None`

---

**`seed`** `int | None`

---

**`allow_tool_use`** `bool | None` — default: False

---

## MultiMetricObjective

```python wordWrap
MultiMetricObjective(
    metrics: list,
    weights: list[float] | None = None,
    name: str = 'multi_metric_objective',
    reason: str | None = None,
    reason_builder: collections.abc.Callable[[list[_opik._score_result.ScoreResult], list[float], float], str | None] | None = None
)
```

**Parameters:**

**`metrics`** `list`

---

**`weights`** `list[float] | None`

---

**`name`** `str` — default: multi_metric_objective

---

**`reason`** `str | None`

---

**`reason_builder`** `collections.abc.Callable[[list[_opik._score_result.ScoreResult], list[float], float], str | None] | None`

---

## ScoringFailedError

```python wordWrap
ScoringFailedError(
    failed: int,
    total: int,
    objective_metric_name: str | None = None,
    message: str | None = None
)
```

**Parameters:**

**`failed`** `int`

---

**`total`** `int`

---

**`objective_metric_name`** `str | None`

---

**`message`** `str | None`

---

## PromptLibrary

```python wordWrap
PromptLibrary(
    defaults: dict,
    overrides: dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None = None
)
```

**Parameters:**

**`defaults`** `dict`

默认提示词模板字典

---

**`overrides`** `dict[str, str] | collections.abc.Callable[[opik_optimizer.utils.prompt_library.PromptLibrary], None] | None`

用于自定义提示词的可选字典或可调用对象

---

### 方法

#### get

```python wordWrap
get(
    key: str,
    fmt: object
)
```

**Parameters:**

**`key`** `str`

要获取的提示词键

---

**`fmt`** `object`

---

#### get_default

```python wordWrap
get_default(
    key: str
)
```

**Parameters:**

**`key`** `str`

要获取的提示词键

---

#### keys

```python wordWrap
keys()
```

#### set

```python wordWrap
set(
    key: str,
    value: str
)
```

**Parameters:**

**`key`** `str`

要设置的提示词键

---

**`value`** `str`

新的提示词模板

---

#### update

```python wordWrap
update(
    overrides: dict
)
```

**Parameters:**

**`overrides`** `dict`

要更新的键值对字典

---