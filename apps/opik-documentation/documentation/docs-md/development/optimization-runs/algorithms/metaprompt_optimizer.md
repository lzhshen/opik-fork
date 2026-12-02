> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# MetaPrompt Optimizer

> Learn how to use the MetaPrompt Optimizer to refine and improve your LLM prompts through systematic analysis and iterative refinement.

The MetaPrompter is a specialized optimizer designed for meta-prompt optimization. It focuses on
improving the structure and effectiveness of prompts through systematic analysis and refinement of
prompt templates, instructions, and examples.

> **Note**
>
> The `MetaPromptOptimizer` is a strong choice when you have an initial instruction prompt and want to
> iteratively refine its wording, structure, and clarity using LLM-driven suggestions. It excels at
> general-purpose prompt improvement where the core idea of your prompt is sound but could be
> phrased better for the LLM, or when you want to explore variations suggested by a reasoning model.

## How it works

The `MetaPromptOptimizer` automates the process of prompt refinement by using a "reasoning" LLM to
critique and improve your initial prompt. Here's a conceptual breakdown:

![MetaPrompt Optimizer](../../../_assets/images/d58278ded49f-d27fed22f853edaa0861efb4eef43ada0602833b04b1ea0b94d7cb564f8c8b00.webp)

> **Tip**
>
> The optimizer is open-source, you can check out the code in the
> [Opik repository](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/src/opik_optimizer/algorithms/meta_prompt_optimizer).

## Quickstart

You can use the `MetaPromptOptimizer` to optimize a prompt by following these steps:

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

## Configuration Options

### Optimizer parameters

The optimizer has the following parameters:

**`model`** `str` — default: openai/gpt-5-nano

LiteLLM model name for optimizer's internal reasoning/generation calls

---

**`model_parameters`** `dict[str, typing.Any] | None`

Optional dict of LiteLLM parameters for optimizer's internal LLM calls. Common params: temperature, max_tokens, max_completion_tokens, top_p.

---

**`prompts_per_round`** `int` — default: 4

Number of candidate prompts to generate per optimization round

---

**`enable_context`** `bool` — default: True

Whether to include task-specific context when reasoning about improvements

---

**`n_threads`** `int` — default: 12

Number of parallel threads for prompt evaluation

---

**`verbose`** `int` — default: 1

Controls internal logging/progress bars (0=off, 1=on)

---

**`seed`** `int` — default: 42

Random seed for reproducibility

---

### `optimize_prompt` parameters

The `optimize_prompt` method has the following parameters:

**`prompt`** `ChatPrompt`

The ChatPrompt to optimize. Can include system/user/assistant messages, tools, and model configuration.

---

**`dataset`** `Dataset`

Opik Dataset containing evaluation examples. Each item is passed to the prompt during evaluation.

---

**`metric`** `Callable`

Evaluation function that takes (dataset_item, llm_output) and returns a score (float). Higher scores indicate better performance.

---

**`agent`** `OptimizableAgent | None`

Agent instance used to run the prompts. Pass an instance, not a class. If None, the default LiteLLM-based agent is used.

---

**`experiment_config`** `dict | None`

Optional metadata dictionary to log with Opik experiments. Useful for tracking experiment parameters and context.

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

**`auto_continue`** `bool` — default: False

If True, optimizer may continue beyond max_trials if improvements are still being found.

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

**`max_trials`** `int` — default: 10

Maximum total number of prompts to evaluate across all rounds. Optimizer stops when this limit is reached.

---

**`allow_tool_use`** `bool` — default: True

Whether tools may be executed during evaluation.

---

**`optimize_prompts`** `bool | str | list[str] | None` — default: system

Which prompt roles the optimizer may change, for example `"system"`, `"user"`, or a list of roles.

---

**`optimize_tools`** `bool | dict[str, bool] | None`

Optimize the tool descriptions defined in `ChatPrompt.tools`. See [Optimize tools (MCP)](../optimization/optimize_tools.md).

---

**`args`** `Any`

---

**`kwargs`** `Any`

---

### Model Support

There are two models to consider when using the `MetaPromptOptimizer`:

* `MetaPromptOptimizer.model`: The model used for the reasoning and candidate generation.
* `ChatPrompt.model`: The model used to evaluate the prompt.

The `model` parameter accepts any LiteLLM-supported model string (e.g., `"gpt-4o"`, `"azure/gpt-4"`,
`"anthropic/claude-opus-4-7"`, `"gemini/gemini-1.5-pro"`). You can also pass in extra model parameters
using the `model_parameters` parameter:

```python wordWrap
optimizer = MetaPromptOptimizer(
    model="anthropic/claude-sonnet-4-6",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 4096
    }
)
```

## MCP Tool Calling Support

The MetaPrompt Optimizer is the only optimizer that currently supports **MCP (Model Context
Protocol) tool calling optimization**. This means you can optimize prompts that include MCP tools
and function calls.

> **Note**
>
> MCP tool calling optimization is a specialized feature that allows the optimizer to understand and optimize prompts
> that use external tools and functions through the Model Context Protocol. This is particularly useful for complex
> agent workflows that require tool usage.

For comprehensive information about tool optimization, see the [Tool Optimization Guide](tool_optimization.md).

## Research and References

* [Meta-Prompting for Language Models](https://arxiv.org/abs/2401.12954)