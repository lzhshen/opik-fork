> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 扩展优化器

> 了解如何用自定义算法扩展 Opik 的优化框架，并为项目开发做出贡献。

Opik Agent Optimizer 被设计为提示词与智能体优化的灵活框架。它虽然
提供了一整套强大的内置算法，但你可能仍有独特的优化策略或
特殊需求。本指南展示如何通过扩展 `BaseOptimizer`
类来构建你自己的优化器，所有内置优化器都使用该类。

## 架构概览

SDK 中的所有优化器都扩展 `BaseOptimizer`，因此你可以使用相同的基础设施：

```mermaid
classDiagram
    class BaseOptimizer {
        <<abstract>>
        +DEFAULT_PROMPTS: dict
        +model: str
        +seed: int
        +prompts: PromptLibrary
        +optimize_prompt()* OptimizationResult
        +evaluate_prompt() float
        +get_prompt() str
        +list_prompts() list
        +get_history() list
    }

    class MetaPromptOptimizer {
        +DEFAULT_PROMPTS
        +optimize_prompt()
    }

    class EvolutionaryOptimizer {
        +DEFAULT_PROMPTS
        +optimize_prompt()
    }

    class YourCustomOptimizer {
        +DEFAULT_PROMPTS
        +optimize_prompt()
    }

    BaseOptimizer <|-- MetaPromptOptimizer
    BaseOptimizer <|-- EvolutionaryOptimizer
    BaseOptimizer <|-- YourCustomOptimizer
```

## 自定义优化器的核心概念

要在 Opik 生态中设计新的优化算法，你的优化器需要与几个关键组件交互：

1. **提示词（`ChatPrompt`）**：你的优化器接收一个 `ChatPrompt` 对象作为输入。chat prompt
   是一组消息的列表，每条消息包含角色、内容以及可选的额外
   字段。其中还包括需要用实际值替换的变量。

2. **评估机制（指标与数据集）**：你的优化器需要一种为候选提示词评分的方式。
   这通过创建一个 `metric`（以 `dataset_item` 和
   `llm_output` 为参数并返回浮点数的函数）以及一个评估 `dataset` 实现。

3. **优化循环**：这是自定义优化器的核心。它包括：
   * **候选生成**：创建新提示词变体的逻辑。可以是基于规则的、由 LLM 驱动的，或基于任何其他启发式方法。
   * **候选评估**：使用 `metric` 和 `dataset` 为每个候选打分。
   * **选择/推进**：决定保留哪些候选、进一步改进哪些，或如何根据分数调整生成策略的逻辑。
   * **终止条件**：停止优化的标准（例如轮数、分数阈值、无改进）。

4. **返回结果（`OptimizationResult`）**：完成时，你的优化器返回一个
   `OptimizationResult` 对象，用于标准化结果报告方式，包括找到的最佳提示词、
   其分数、优化过程历史以及成本/用量指标。

## 创建自定义优化器

### 步骤 1：定义优化器类

扩展 `BaseOptimizer` 并定义你的 `DEFAULT_PROMPTS` —— 算法使用的内部提示词：

```python wordWrap
from opik_optimizer.base_optimizer import BaseOptimizer, OptimizationRound
from opik_optimizer.optimization_result import OptimizationResult
from opik_optimizer.api_objects.chat_prompt import ChatPrompt
from opik import Dataset
from typing import Any, Callable

class MyCustomOptimizer(BaseOptimizer):
    """
    A custom optimizer that implements [your algorithm description].
    """

    # Define internal prompts used by your algorithm.
    # Users can customize these via the prompt_overrides parameter.
    DEFAULT_PROMPTS = {
        "analysis_prompt": """Analyze the following prompt and identify improvement opportunities:

Current prompt:
{current_prompt}

Failure cases from evaluation:
{failures}

Identify specific issues and suggest concrete improvements.""",

        "generation_prompt": """Generate an improved version of this prompt:

Original prompt:
{current_prompt}

Focus areas for improvement:
{improvement_focus}

Return only the improved prompt text.""",
    }

    def __init__(
        self,
        model: str,
        max_iterations: int = 5,
        candidates_per_round: int = 3,
        improvement_threshold: float = 0.01,
        verbose: int = 1,
        seed: int = 42,
        **kwargs: Any,
    ) -> None:
        """
        Initialize the custom optimizer.

        Args:
            model: LiteLLM model name for the optimizer's internal LLM calls
            max_iterations: Maximum optimization rounds
            candidates_per_round: Number of candidate prompts to generate per round
            improvement_threshold: Minimum score improvement to continue
            verbose: Logging verbosity (0=off, 1=on)
            seed: Random seed for reproducibility
            **kwargs: Additional BaseOptimizer parameters (model_parameters, etc.)
        """
        super().__init__(model=model, verbose=verbose, seed=seed, **kwargs)
        self.max_iterations = max_iterations
        self.candidates_per_round = candidates_per_round
        self.improvement_threshold = improvement_threshold

    def get_optimizer_metadata(self) -> dict[str, Any]:
        """
        Expose optimizer-specific parameters for logging and tracking.
        This metadata appears in Opik experiment configurations.
        """
        return {
            "max_iterations": self.max_iterations,
            "candidates_per_round": self.candidates_per_round,
            "improvement_threshold": self.improvement_threshold,
        }
```

### 步骤 2：实现 optimize_prompt() 方法

这是实现你的优化逻辑的核心方法：

```python wordWrap
def optimize_prompt(
    self,
    prompt: ChatPrompt,
    dataset: Dataset,
    metric: Callable,
    agent: Any = None,
    experiment_config: dict | None = None,
    n_samples: int | None = None,
    auto_continue: bool = False,
    project_name: str = "Optimization",
    optimization_id: str | None = None,
    validation_dataset: Dataset | None = None,
    max_trials: int = 10,
    **kwargs: Any,
) -> OptimizationResult:
    """
    Optimize a prompt using the custom algorithm.

    Args:
        prompt: The ChatPrompt to optimize
        dataset: Training dataset for feedback and context
        metric: Scoring function(dataset_item, llm_output) -> float
        agent: Optional custom agent for evaluation
        experiment_config: Optional experiment metadata
        n_samples: Limit dataset samples per evaluation (None = all)
        project_name: Opik project name for tracing
        validation_dataset: Optional separate dataset for candidate ranking
        max_trials: Maximum evaluation trials
        **kwargs: Algorithm-specific parameters

    Returns:
        OptimizationResult with best prompt, scores, and history
    """
    # 1. Initialize: Reset counters and set project context
    self._reset_counters()
    self.project_name = project_name

    # 2. Evaluate baseline prompt to establish starting point
    baseline_score = self.evaluate_prompt(
        prompt=prompt,
        dataset=dataset,
        metric=metric,
        n_samples=n_samples,
        verbose=self.verbose,
    )

    # 3. Check if baseline is already good enough (skip optimization)
    if self._should_skip_optimization(baseline_score):
        return self._build_early_result(
            optimizer_name=self.__class__.__name__,
            prompt=prompt,
            score=baseline_score,
            metric_name=metric.__name__,
            initial_prompt=prompt,
            details={"reason": "baseline_score_sufficient"},
        )

    # 4. Main optimization loop
    best_prompt = prompt
    best_score = baseline_score
    previous_best_score = baseline_score

    for iteration in range(self.max_iterations):
        # 4a. Generate candidate prompts based on current_best_prompt
        candidates = self._generate_candidates(
            current_prompt=best_prompt,
            dataset=dataset,
            metric=metric,
        )

        # 4b. Evaluate each candidate
        round_best_prompt = best_prompt
        round_best_score = best_score

        for candidate in candidates:
            # Use validation_dataset if provided, otherwise use training dataset
            eval_dataset = validation_dataset or dataset
            score = self.evaluate_prompt(
                prompt=candidate,
                dataset=eval_dataset,
                metric=metric,
                n_samples=n_samples,
                verbose=0,  # Reduce noise during candidate evaluation
            )

            # 4c. Select the best candidate from this round
            if score > round_best_score:
                round_best_score = score
                round_best_prompt = candidate

        # Update global best if this round improved
        if round_best_score > best_score:
            best_score = round_best_score
            best_prompt = round_best_prompt

        # 4d. Record optimization history
        self._add_to_history(OptimizationRound(
            round_number=iteration,
            current_prompt=best_prompt,
            current_score=best_score,
            generated_prompts=candidates,
            best_prompt=best_prompt,
            best_score=best_score,
            improvement=best_score - baseline_score,
        ))

        # 4e. Check termination conditions
        improvement = best_score - previous_best_score
        if improvement < self.improvement_threshold:
            if self.verbose:
                print(f"Converged at iteration {iteration}")
            break

        previous_best_score = best_score

    # 5. Prepare and return OptimizationResult
    return OptimizationResult(
        optimizer=self.__class__.__name__,
        prompt=best_prompt,
        score=best_score,
        metric_name=metric.__name__,
        initial_prompt=prompt,
        initial_score=baseline_score,
        details={
            "iterations_completed": iteration + 1,
            "total_candidates_evaluated": (iteration + 1) * self.candidates_per_round,
        },
        history=self.get_history(),
        llm_calls=self.llm_call_counter,
        llm_calls_tools=self.llm_calls_tools_counter,
        llm_cost_total=self.llm_cost_total,
        llm_token_usage_total=self.llm_token_usage_total,
    )
```

### 步骤 3：实现候选生成

用于创建新提示词变体的自定义逻辑。使用 `get_prompt()` 访问内部提示词（会遵循用户的 `prompt_overrides`）：

```python wordWrap
from opik_optimizer._llm_calls import call_model

def _generate_candidates(
    self,
    current_prompt: ChatPrompt,
    dataset: Dataset,
    metric: Callable,
) -> list[ChatPrompt]:
    """
    Generate candidate prompts using LLM-based improvement.

    Args:
        current_prompt: The prompt to improve
        dataset: Dataset for context (can analyze failures)
        metric: Metric for understanding what "good" means

    Returns:
        List of candidate ChatPrompt objects
    """
    candidates = []

    for i in range(self.candidates_per_round):
        # Get the generation prompt template (respects prompt_overrides)
        generation_request = self.get_prompt(
            "generation_prompt",
            current_prompt=current_prompt.get_messages(),
            improvement_focus=f"variation {i+1}: explore different approaches",
        )

        # Call LLM to generate an improved prompt
        response = call_model(
            messages=[{"role": "user", "content": generation_request}],
            model=self.model,
            seed=self.seed + i,  # Vary seed for diversity
            model_parameters=self.model_parameters,
            project_name=self.project_name,
        )

        # Parse the response and create a new ChatPrompt
        new_prompt = self._parse_prompt_from_response(response, current_prompt)
        if new_prompt is not None:
            candidates.append(new_prompt)

    return candidates

def _parse_prompt_from_response(
    self,
    response: str,
    template_prompt: ChatPrompt,
) -> ChatPrompt | None:
    """
    Parse LLM response into a new ChatPrompt.
    """
    try:
        new_prompt = template_prompt.model_copy(deep=True)
        # Update the system message with the improved prompt
        for msg in new_prompt.messages:
            if msg.get("role") == "system":
                msg["content"] = response.strip()
                break
        return new_prompt
    except Exception:
        return None
```

## BaseOptimizer 提供的能力

> **Info**
>
> `BaseOptimizer` 类提供了健壮的提示词评估机制，所有现有优化器都在利用它。你的
> 自定义优化器复用这些内部评估工具，以确保与 Opik 生态的一致性。

| 组件                     | 说明                                                                                           |
| ----------------------------- | ----------------------------------------------------------------------------------------------------- |
| `evaluate_prompt()`           | 使用指标在数据集上评估提示词。处理线程、采样与结果聚合。 |
| `get_prompt(key, **fmt)`      | 获取内部提示词模板，可选格式化。遵循 `prompt_overrides`。                  |
| `list_prompts()`              | 列出该优化器所有可用的提示词键。                                                   |
| `_reset_counters()`           | 重置 LLM 调用/成本计数器。在 `optimize_prompt()` 开始时调用。                                  |
| `_add_to_history()`           | 跟踪优化轮次，用于结果报告。                                                      |
| `_should_skip_optimization()` | 检查基线分数是否超过 `perfect_score` 阈值。                                           |
| `_build_early_result()`       | 在跳过优化时创建 `OptimizationResult`。                                              |
| `llm_call_counter`            | 跟踪已发起的 LLM 调用次数。                                                                      |
| `llm_cost_total`              | 跟踪 API 总成本（当提供商提供时）。                                                 |
| `llm_token_usage_total`       | 跟踪所有调用的 token 用量。                                                                  |

## 使用结构化输出

对于复杂的生成任务，使用 Pydantic 模型来获得结构化的 LLM 响应：

```python wordWrap
from opik_optimizer._llm_calls import call_model
from pydantic import BaseModel

class PromptAnalysis(BaseModel):
    issues: list[str]
    suggestions: list[str]
    priority: str

# Returns a parsed Pydantic object, not raw text
analysis = call_model(
    messages=[{"role": "user", "content": "Analyze this prompt: ..."}],
    model=self.model,
    response_model=PromptAnalysis,
    project_name=self.project_name,
)

print(analysis.issues)      # ['Issue 1', 'Issue 2']
print(analysis.suggestions) # ['Suggestion 1', ...]
```

## 如何贡献

Opik 在持续演进，社区贡献非常宝贵！

* **功能需求与想法**：如果你对新优化算法、功能或对现有算法的
  改进有想法，请通过我们的社区渠道分享，或在我们的 [GitHub 仓库](https://github.com/comet-ml/opik)
  上提交 issue。
* **缺陷报告**：如果你遇到问题或意外行为，详细的缺陷报告将
  非常受欢迎。
* **使用场景与反馈**：分享你的使用场景，以及 Opik Agent Optimizer 是否
  满足你的需求，有助于我们确定开发优先级。
* **代码贡献**：欢迎为新优化器提交 Pull Request！详细说明见
  [贡献指南](../../../contributing/guides/agent-optimizer-sdk.md)。

## 关键要点

* 扩展 `BaseOptimizer` 即可创建自定义优化算法，并完全访问 Opik 的基础设施
* 为算法的内部提示词定义 `DEFAULT_PROMPTS` —— 用户可通过 `prompt_overrides` 自定义它们
* 用你的优化逻辑实现 `optimize_prompt()`，使用继承的 `evaluate_prompt()` 为候选打分
* 返回标准化的 `OptimizationResult` 对象，以获得一致的结果报告和仪表盘集成
* 使用 `_llm_calls.call_model()` 进行 LLM 交互，它会自动跟踪成本/用量

建议你浏览现有的 [优化器算法](../algorithms/overview.md)，了解应对这些挑战的不同思路。

## 相关

* [自定义优化器提示词](prompt_customization.md) - 自定义内部提示词
* [自定义指标](custom_metrics.md) - 构建评估指标
* [API 参考](api_reference.md) - 完整的参数文档