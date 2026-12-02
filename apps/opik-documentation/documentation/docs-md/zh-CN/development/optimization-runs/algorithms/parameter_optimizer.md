> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Parameter Optimizer：贝叶斯参数调优

> 了解如何使用 Parameter Optimizer，在不改动提示词的情况下，通过贝叶斯优化找到最优的 LLM 调用参数（temperature、top_p 等）。

`ParameterOptimizer` 使用贝叶斯优化来调优 LLM 调用参数，例如 temperature、top_p、frequency_penalty 以及其他采样参数。与其他修改提示词本身的优化器不同，该优化器保持你的提示词不变，只专注于为你的特定任务找到最佳参数配置。

> **注意**
>
> **适用时机：** 在不改动提示词的情况下优化 LLM 参数（temperature、top_p）。当你已有良好的提示词、但需要调整模型行为时最合适。
>
> **主要权衡：** 需要定义参数搜索空间；不修改提示词文本；采用两阶段贝叶斯搜索。

> **信息**
>
> 对 `ParameterOptimizer` 有疑问？我们的[优化器与 SDK 常见问题](../faq.md)解答了常见问题，包括何时使用该优化器、`default_n_trials` 与 `local_search_ratio` 等参数如何工作，以及如何定义自定义参数搜索空间。

## 工作原理

该优化器使用 [Optuna](https://optuna.org/)（一个超参数优化框架）来搜索最佳 LLM 参数：

1. **基线评估**：首先用当前参数（或默认参数）评估你的提示词，以建立基线分数。

2. **参数空间定义**：你使用 `ParameterSearchSpace` 定义要优化哪些参数及其有效范围。例如：
   * `temperature`：0.0 到 2.0 之间的 float
   * `top_p`：0.0 到 1.0 之间的 float
   * `frequency_penalty`：-2.0 到 2.0 之间的 float

3. **全局搜索阶段**：
   * Optuna 使用贝叶斯优化（默认 TPESampler）探索整个参数空间。
   * 尝试各种参数组合，寻找有潜力的区域。
   * 用指定的指标对每个组合在你的数据集上进行评估。

4. **局部搜索阶段**（可选）：
   * 在全局搜索之后，聚焦于找到的最佳参数区域。
   * 在最佳参数附近执行细粒度优化。
   * 由 `local_search_ratio` 和 `local_search_scale` 控制。

5. **参数重要性分析**：
   * 计算哪些参数对表现的影响最大。
   * 使用 FANOVA 重要性（需要 scikit-learn），否则回退到基于相关性的敏感度分析。

6. **结果**：返回找到的最佳参数配置，以及详细的优化历史和参数重要性排名。

该优化器在探索（尝试多样化的参数）与利用（精炼有潜力的配置）之间智能地取得平衡，从而高效地找到最优设置。

> **提示**
>
> 该优化器的核心依赖稳健的评估：即用你的 `metric` 在 `dataset` 上评估每一种参数配置。理解 Opik 的评估平台是高效使用的关键：
>
> * [评估概览](../../../evaluation/overview.md)
> * [指标概览](../../../evaluation/metrics/overview.md)

## 配置选项

### 基础配置

```python wordWrap
from opik_optimizer import ParameterOptimizer
from opik_optimizer.algorithms.parameter_optimizer.parameter_search_space import (
    ParameterSearchSpace,
)

optimizer = ParameterOptimizer(
    model="openai/gpt-4",
    default_n_trials=20,    # Number of optimization trials
    n_threads=4,            # Parallel evaluation threads
    seed=42
)
```

### 高级配置

```python wordWrap
optimizer = ParameterOptimizer(
    model="openai/gpt-4",
    default_n_trials=50,        # More trials for thorough optimization
    n_threads=8,                # More parallel threads
    local_search_ratio=0.3,     # 30% of trials for local refinement
    local_search_scale=0.2,     # Scale of local search range
    seed=42,
    verbose=1                   # Verbosity level (0=off, 1=info, 2=debug)
)
```

关键参数如下：

* `model`：用于以不同参数配置进行评估的 LLM。
* `default_n_trials`：默认的优化试验次数（可在 `optimize_parameter` 中覆盖）。
* `n_threads`：用于评估的并行线程数（需与 API 速率限制平衡）。
* `local_search_ratio`：用于最佳参数附近局部搜索的试验比例（0.0-1.0）。
* `local_search_scale`：局部搜索范围的缩放因子（0.0 = 不做局部搜索，越大范围越宽）。
* `seed`：用于复现的随机种子。
* `verbose`：日志级别（0=仅警告，1=信息，2=调试）。

## 使用示例

### 基础示例

```python wordWrap
from opik_optimizer import ParameterOptimizer, ChatPrompt
from opik_optimizer.algorithms.parameter_optimizer.parameter_search_space import (
    ParameterSearchSpace,
)
from opik.evaluation.metrics import LevenshteinRatio
from opik_optimizer import datasets

# Initialize optimizer
optimizer = ParameterOptimizer(
    model="openai/gpt-4o-mini",
    default_n_trials=30,
    n_threads=8,
    seed=42
)

# Prepare dataset
dataset = datasets.hotpot(count=300)

# Define metric
def levenshtein_ratio(dataset_item, llm_output):
    return LevenshteinRatio().score(reference=dataset_item["answer"], output=llm_output)

# Define prompt (this stays unchanged)
prompt = ChatPrompt(
    project_name="parameter-optimization",
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ]
)

# Define parameter search space
parameter_space = ParameterSearchSpace(
    parameters=[
        {
            "name": "temperature",
            "distribution": "float",
            "low": 0.0,
            "high": 2.0
        },
        {
            "name": "top_p",
            "distribution": "float",
            "low": 0.1,
            "high": 1.0
        }
    ]
)

# Run optimization
results = optimizer.optimize_parameter(
    prompt=prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    parameter_space=parameter_space,
    n_samples=100
)

# Access results
results.display()
print(f"Best temperature: {results.details['optimized_parameters']['temperature']}")
print(f"Best top_p: {results.details['optimized_parameters']['top_p']}")
print(f"Parameter importance: {results.details['parameter_importance']}")
```

### 使用自定义参数的高级示例

```python wordWrap
# Optimize more parameters including model selection
parameter_space = ParameterSearchSpace(
    parameters=[
        {
            "name": "temperature",
            "distribution": "float",
            "low": 0.0,
            "high": 1.5,
            "step": 0.05  # Optional: quantize values
        },
        {
            "name": "top_p",
            "distribution": "float",
            "low": 0.5,
            "high": 1.0
        },
        {
            "name": "frequency_penalty",
            "distribution": "float",
            "low": -1.0,
            "high": 1.0
        },
        {
            "name": "presence_penalty",
            "distribution": "float",
            "low": -1.0,
            "high": 1.0
        },
        {
            "name": "model",
            "distribution": "categorical",
            "choices": ["openai/gpt-4o-mini", "openai/gpt-4o", "openai/gpt-4-turbo"]
        }
    ]
)

# Run with more trials and custom Optuna sampler
import optuna

results = optimizer.optimize_parameter(
    prompt=prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    parameter_space=parameter_space,
    n_trials=100,  # Override default_n_trials
    n_samples=150,
    sampler=optuna.samplers.TPESampler(seed=42, n_startup_trials=20)
)
```

## 参数搜索空间

`ParameterSearchSpace` 定义要优化哪些参数及其有效范围。它支持：

### Float 参数

```python wordWrap
{
    "name": "temperature",
    "distribution": "float",
    "low": 0.0,
    "high": 2.0,
    "step": 0.1,      # Optional: quantize to 0.1 increments
    "log": False      # Optional: use log scale for sampling
}
```

### Integer 参数

```python wordWrap
{
    "name": "max_tokens",
    "distribution": "int",
    "low": 100,
    "high": 4000,
    "step": 100,      # Optional: sample in steps of 100
    "log": False      # Optional: use log scale
}
```

### Categorical 参数

```python wordWrap
{
    "name": "model",
    "distribution": "categorical",
    "choices": ["gpt-4o-mini", "gpt-4o", "claude-haiku-4-5"]
}
```

### Boolean 参数

```python wordWrap
{
    "name": "stream",
    "distribution": "bool"
}
```

### 定位嵌套参数

你可以在 `model_parameters` 中优化嵌套参数：

```python wordWrap
{
    "name": "model_parameters.response_format.type",
    "distribution": "categorical",
    "choices": ["text", "json_object"]
}
```

## 模型支持

ParameterOptimizer 支持通过 LiteLLM 可用的所有模型。这提供了与 OpenAI、Azure OpenAI、Anthropic、Google 等众多提供商（包括本地托管模型）的广泛兼容性。

### 使用 LiteLLM 模型字符串的配置示例

```python wordWrap
optimizer = ParameterOptimizer(
    model="openai/gpt-4o-mini",  # Using OpenAI via LiteLLM
    default_n_trials=30,
    n_threads=8
)
```

## 最佳实践

1. **从简单开始**
   * 从 1-2 个关键参数开始（例如 temperature、top_p）
   * 理解其影响后再增加参数
   * 参数过多会增加搜索空间和试验需求

2. **定义合理的范围**
   * 基于领域知识使用更紧的范围
   * temperature：事实类任务用 0.0-1.0，创意类任务用 0.5-1.5
   * top_p：大多数任务用 0.8-1.0

3. **试验预算**
   * 2-3 个参数从 20-30 次试验开始
   * 4 个以上参数增至 50-100 次试验
   * 监控收敛情况——若改进停滞就停止

4. **局部搜索**
   * 使用 `local_search_ratio=0.3`（默认值）进行精炼
   * 若全局搜索很快找到良好区域，可增至 0.4-0.5
   * 若想更多探索，可降至 0.1-0.2

5. **并行评估**
   * 根据 API 速率限制设置 `n_threads`
   * 线程越多优化越快，但可能触及限制
   * 在速度与成本和速率限制之间取得平衡

6. **参数重要性**
   * 检查结果中的 `parameter_importance`
   * 将后续优化聚焦于高影响参数
   * 可考虑固定低影响参数以缩小搜索空间

7. **验证**
   * **注意**：虽然 ParameterOptimizer 接受 `validation_dataset` 参数，但由于优化器的内部实现，它并不会提升表现，我们不建议使用
   * 替代做法：优化完成后在留出的测试数据集上使用 `evaluate_prompt()`
   * 这可以确认优化后的参数能泛化到未见数据
   * 示例：
     ```python wordWrap
     # After optimization
     from opik.evaluation import evaluate_prompt

     test_dataset = client.get_dataset(name="test-set")
     test_results = evaluate_prompt(
         prompt=result.prompt,
         dataset=test_dataset,
         scoring_metrics=[my_metric],
         project_name="my-project",
     )
     print(f"Test score: {test_results.mean_scores}")
     ```

## 研究与参考

* [Optuna: A hyperparameter optimization framework](https://optuna.org/)

## 后续步骤

1. 浏览各个[优化器](overview.md)，了解算法细节。
2. 参阅[常见问题](../faq.md)，了解常见疑问和故障排查。
3. 参阅 [API 参考](../advanced/api_reference.md)，了解详细配置选项。