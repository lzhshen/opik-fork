> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# HRPO (Hierarchical Reflective Prompt Optimizer)

> Learn how to use HRPO (Hierarchical Reflective Prompt Optimizer) to improve prompts through systematic root cause analysis of failure modes and targeted refinement.

`HRPO` (Hierarchical Reflective Prompt Optimizer) uses hierarchical root cause analysis to identify and address
specific failure modes in your prompts. It analyzes evaluation results, identifies patterns in
failures, and generates targeted improvements to address each failure mode systematically.

> **Note**
>
> In code, use the `HRPO` class (for example `from opik_optimizer import HRPO`). The underlying module name still uses
> `hierarchical_reflective_optimizer` for backwards compatibility.

> **Note**
>
> `HRPO` is ideal when you have a complex prompt that you want to refine
> based on understanding *why* it's failing. Unlike optimizers that generate many random variations,
> this optimizer systematically analyzes failures, identifies root causes, and makes surgical
> improvements to address each specific issue.

## How It Works

HRPO (Hierarchical Reflective Prompt Optimizer) has been developed by the Opik team to improve prompts that
might have already gone through a few rounds of manual prompt engineering. It focuses on identifying
why a prompt is failing and then updating the prompts to address the issues.

As datasets can be large, we split the analysis into batches and analyze them in parallel. We then
synthesize the findings across all batches to identify the core issues with the prompt.

![HRPO (Hierarchical Reflective Prompt Optimizer)](../../../_assets/images/8cc00d1cf616-c87ce55f64966aec2c7891b93dcc7591026fe92f7d9233fc68a224f29a62d6bd.webp)

> **Tip**
>
> The optimizer is open-source, you can check out the root cause analysis code and prompts in the
> [Opik repository](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/src/opik_optimizer/algorithms/hierarchical_reflective_optimizer).

## Quickstart

You can use `HRPO` to optimize a prompt:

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

## Configuration Options

### Optimizer parameters

The optimizer has the following parameters:

**`model`** `str`

LiteLLM model name for optimizer's internal reasoning/generation calls

---

**`n_threads`** `int`

---

**`verbose`** `int`

Controls internal logging/progress bars (0=off, 1=on).

---

**`seed`** `int`

Random seed for reproducibility (default: 42)

---

**`max_parallel_batches`** `int`

---

**`batch_size`** `int`

---

**`convergence_threshold`** `float`

---

**`model_parameters`** `dict[str, typing.Any] | None`

Optional dict of LiteLLM parameters for optimizer's internal LLM calls.

---

### `optimize_prompt` parameters

The `optimize_prompt` method has the following parameters:

**`prompt`** `ChatPrompt`

---

**`dataset`** `Dataset`

Opik dataset name, or Opik dataset

---

**`metric`** `Callable`

A metric function, this function should have two arguments:

---

**`agent`** `OptimizableAgent | None`

Agent instance used to run the prompts. Pass an instance, not a class. If None, the default LiteLLM-based agent is used.

---

**`experiment_config`** `dict | None`

---

**`n_samples`** `int | float | str | None`

Number of dataset items to use per evaluation. Use counts (e.g., `50`), fractions (e.g., `0.1`), percentages (e.g., "10%"), or "all"/"full"/None for the full dataset.

---

**`n_samples_minibatch`** `int | None`

Optional number of samples for inner-loop minibatches (defaults to n_samples).

---

**`n_samples_strategy`** `str | None`

Sampling strategy for subsampling (default: "random_sorted").

---

**`auto_continue`** `bool`

---

**`project_name`** `str | None`

Opik project for the optimization run. Falls back to the `OPIK_PROJECT_NAME` environment variable, then "Optimization". Trial traces are logged to the dataset's project.

---

**`optimization_id`** `str | None`

Optional ID to use when creating the Opik optimization run.

---

**`validation_dataset`** `Dataset | None`

Optional validation dataset used to rank candidates.

---

**`max_trials`** `int`

---

**`allow_tool_use`** `bool`

Whether tools may be executed during evaluation.

---

**`optimize_prompts`** `bool | str | list[str] | None`

Which prompt roles the optimizer may change, for example `"system"`, `"user"`, or a list of roles.

---

**`optimize_tools`** `bool | dict[str, bool] | None`

Optimize the tool descriptions defined in `ChatPrompt.tools`. See [Optimize tools (MCP)](../optimization/optimize_tools.md).

---

**`kwargs`** `Any`

---

### Model Support

There are two models to consider when using `HRPO`:

* `HRPO.model`: The model used for the root cause analysis and failure mode synthesis.
* `ChatPrompt.model`: The model used to evaluate the prompt.

The `model` parameter accepts any LiteLLM-supported model string (e.g., `"gpt-4o"`, `"azure/gpt-4"`,
`"anthropic/claude-opus-4-7"`, `"gemini/gemini-1.5-pro"`). You can also pass in extra model parameters
using the `model_parameters` parameter:

```python wordWrap
optimizer = HRPO(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

## Next Steps

1. Explore specific [Optimizers](overview.md) for algorithm details.
2. Refer to the [FAQ](../faq.md) for common questions and troubleshooting.
3. Refer to the [API Reference](../advanced/api_reference.md) for detailed configuration options.