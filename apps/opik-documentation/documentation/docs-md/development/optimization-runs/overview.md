> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Agent Optimization

> Learn about Opik's automated LLM prompt and agent optimization SDK. Discover MetaPrompt, Few-shot Bayesian, and Evolutionary optimization algorithms for enhanced performance.

**Opik Agent Optimizer** is a turnkey, open-source agent and prompt optimization SDK. It automatically tunes prompts, tools, and agent workflows using the datasets, metrics, and traces you already log to Opik. Instead of hand-editing instructions and re-running evaluations, pick an optimizer (MetaPrompt, HRPO, Evolutionary, GEPA, etc.) and let it iterate for you online or fully offline inside Docker and Kubernetes.

![Opik Agent Optimizer Dashboard showing optimization progress](../../_assets/images/6c885e26a9a2-dfc45085258e8caa46a93a958877fe236fd9164a21c3f2ff3fedb21c395b2da8.webp)

## Why teams choose Opik Agent Optimizer

* **Automatic prompt optimization** – end-to-end workflow that installs in minutes and runs locally or in your stack.
* **Open-source and framework agnostic** – no lock-in, use Opik’s first-party optimizers or community favorites like GEPA in the same SDK.
* **Agent-aware** – optimize beyond system prompts, including MCP tool signatures, function-calling schemas, and multi-step agent workflows.
* **Deep observability** – every trial logs prompts, tool calls, traces, and metric reasons to Opik so you can explain and ship changes confidently.

## Key capabilities

#### [Optimizer suite](algorithms/overview.md)

MetaPrompt, HRPO, Few-Shot Bayesian, Evolutionary, GEPA, Parameter tuning. Swap optimizers without changing your workflow.

#### [Multi-agent + multi-prompt](optimization/optimize_agents.md)

Optimize full agent systems with multiple prompts, tools, and orchestration logic, not just a single system message.

#### [Tool & function calling](algorithms/tool_optimization.md)

Optimize tool schemas and function calling alongside prompt text with the same metrics and datasets.

#### [Dashboard analytics](optimization/dashboard_results.md)

Track trials, candidates, datasets, and trace-level evidence to explain and ship improvements confidently.

#### [Optimization Studio](optimization_studio.md)

Run optimizer workflows directly from the UI with no-code configuration and result review.

#### [Secure & offline](../../self-host/overview.md)

Run the SDK locally or inside Opik Docker to keep data inside your network.

## How it works

#### 1. Prepare data & metrics

Use Opik datasets (CSV upload, API, or trace exports) plus deterministic metrics/`ScoreResult` functions. See [Define datasets](optimization/define_datasets.md) and [Define metrics](optimization/define_metrics.md).

#### 2. Pick an optimizer

Choose the best algorithm for your task (see [Optimization algorithms](algorithms/overview.md)). All optimizers expose the same API, so you can swap them easily or chain runs.

#### 3. Inspect & ship

Results land in the Opik dashboard under **Development → Optimization runs**, where you can compare trials and their prompts before promoting the change.

## Start fast

* Want a no-code workflow? Use [Optimization Studio](optimization_studio.md) to run optimizations from the Opik UI.
* Follow the [Quickstart](quickstart.md) to run your first optimization locally.
* Prefer notebooks? Launch the [Quickstart notebook](quickstart_notebook.md).
* Need scenario-specific guidance? Explore the [Cookbooks](quickstart_notebook.md).

## Optimization Algorithms

The optimizer implements both proprietary and open-source optimization algorithms. Each one has its
strengths and weaknesses, we recommend first trying out either GEPA or HRPO (Hierarchical Reflective Prompt Optimizer)
as a first step:

| **Algorithm**                                                                                                                | **Description**                                                                                                                                                                                                                                                                     |
| ---------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [MetaPrompt Optimization](algorithms/metaprompt_optimizer.md)                                    | Uses an LLM ("reasoning model") to critique and iteratively refine an initial instruction prompt. Good for general prompt wording, clarity, and structural improvements. **Supports [MCP tool calling optimization](algorithms/tool_optimization.md).** |
| [HRPO (Hierarchical Reflective Prompt Optimizer)](algorithms/hierarchical_adaptive_optimizer.md) | Uses hierarchical root cause analysis to systematically improve prompts by analyzing failures in batches, synthesizing findings, and addressing identified failure modes. Best for complex prompts requiring systematic refinement based on understanding why they fail.            |
| [Few-shot Bayesian Optimization](algorithms/fewshot_bayesian_optimizer.md)                       | Specifically for chat models, this optimizer uses Bayesian optimization (Optuna) to find the optimal number and combination of few-shot examples (demonstrations) to accompany a system prompt.                                                                                     |
| [Evolutionary Optimization](algorithms/evolutionary_optimizer.md)                                | Employs genetic algorithms to evolve a population of prompts. Can discover novel prompt structures and supports multi-objective optimization (e.g., score vs. length). Can use LLMs for advanced mutation/crossover.                                                                |
| [GEPA Optimization](algorithms/gepa_optimizer.md)                                                | Wraps the external GEPA package to optimize a single system prompt for single-turn tasks using a reflection model. Requires `pip install gepa`.                                                                                                                                     |
| [Parameter Optimization](algorithms/parameter_optimizer.md)                                      | Optimizes LLM call parameters (temperature, top_p, etc.) using Bayesian optimization. Uses Optuna for efficient parameter search with global and local search phases. Best for tuning model behavior without changing the prompt.                                                   |

> **Tip**
>
> Want to see numbers? Check the new [optimizer benchmarks](algorithms/benchmarks.md) page for the latest performance table and instructions for running the benchmark suite yourself.

## Next Steps

1. Explore specific [Optimizers](algorithms/overview.md) for algorithm details.
2. Refer to the [FAQ](faq.md) for common questions and troubleshooting.
3. Refer to the [API Reference](advanced/api_reference.md) for detailed configuration options.

> **Info**
>
> 🚀 Want to see Opik Agent Optimizer in action? Check out our [Example Projects & Cookbooks](quickstart_notebook.md) for runnable Colab notebooks covering real-world optimization workflows, including HotPotQA and synthetic data generation.