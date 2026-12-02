> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Best practices for evaluating agents

> **Note**
>
> In Opik 2.0, datasets and experiments are project-scoped. Make sure to specify a `project_name` when creating datasets and running experiments so they are associated with the correct project.

Building AI agents isn’t just about making them work: it’s about making them reliable, intelligent, and scalable.

As agents reason, act, and interact with real users, treating them like black boxes isn’t enough.

To ship production-grade agents, teams need a clear path from development to deployment, grounded in **observability, testing, and optimization**.

This guide walks you through the agent lifecycle and shows how Opik helps at every stage.

### 1. Start with Observability

The first step in agent development is making its behavior transparent. From day one, you should instrument your agent with trace logging — capturing inputs, intermediate steps, tool calls, outputs, and errors.

With **just two lines of code**, you unlock full visibility into how your agent thinks and acts. Using Opik, you can inspect every step, understand what happened, and quickly debug issues.

![Adding tracing capabilities to an AI agent](../_assets/images/06a076e75de9-6fe56a1494dae10486f9a67a1478d8de7fb0392852a73b7e913f4770eae4adc4.webp)

> **Tip**
>
> This guide uses a Python agent built with LangGraph to illustrate tracing and evaluation. If you're using other
> frameworks like OpenAI Agents, CrewAI, Haystack, or LlamaIndex, you can check out our [Integrations Overview](../integrations/overview.md) to get started with tracing in your setup.

Once you’ve logged your first traces, Opik gives you immediate access to valuable insights, not just about what your agent did, but how it performed. You can explore detailed trace data, see how many traces and spans your agent is generating, track token usage, and monitor response latency across runs.

![Dashboard displaying trace data, spans, and token usage for AI agents](../_assets/images/1318887c239a-0a8ee5c720cb6047852a5bbbf61ebbe8cd51ab3d6ca8d1d677242e294e64e888.webp)

For each interaction with the end user, you can also know how the agent planned, chose tools, or crafted an answer based on the user input, the agent graph and much more.

![Detailed visualization of a single agent trace with steps and tool interactions](../_assets/images/793c48b04543-668f263c92e664e734d98601ad2faf52d74ffe69b131a8aefaf2940625ddbd89.webp)

During development phase, having access to all this information is fundamental for debugging and understanding what is working as expected and what’s not.

**Error detection**

Having immediate access to all traces that returned an error can also be life-saving, and Opik makes it extremely easy to achieve:

![List view of multiple agent traces with error detection highlights](../_assets/images/254f49788b9d-b914fea9c430c044a506f6235d625bd18f935dc41aa69ed4e27ada294215b5fc.webp)

For each of the errors and exceptions captured, you have access to all the details you need to fix the issue:

![Expanded error report showing causes and contexts of agent failures](../_assets/images/4d528b66ddbd-2650b6e599a5850aca0e4b5e65c7e9c41bee42161f909f2ef5937d60effc938b.webp)

### 2. Evaluate Agent's End-to-end Behavior

Once you have full visibility on the agent interactions, memory and tool usage, and you made sure everything is working at the technical level, the next logical step is to start checking the quality of the responses and the actions your agent takes.

**Human Feedback**

The fastest and easiest way to do it is providing manual human feedback. Each trace and each span can be rated “Correct” or “Incorrect” by a person (most probably you!) and that will give a baseline to understand the quality of the responses.

You can provide human feedback and a comment for each trace’s score in Opik and when you’re done you can store all results in a dataset that you will be using in next iterations of agent optimization.

![Human feedback interface for agent traces with scores and comments](../_assets/images/61fb66446307-255bf67910dccf3d24270fb1d6b79b402548e9ff20a07dfb3bcf71bbddf8f7d9.webp)

**Online evaluation**

Marking an answer as simply “correct” or “incorrect” is a useful first step, but it’s rarely enough. As your agent grows more complex, you’ll want to measure how well it performs across more nuanced dimensions.

That’s where online evaluation becomes essential.

With Opik, you can automatically score traces using a wide range of metrics, such as answer relevance, hallucination detection, agent moderation, user moderation, or even custom criteria tailored to your specific use case. These evaluations run continuously, giving you structured feedback on your agent’s quality without requiring manual review.

> **Tip**
>
> Want to dive deeper? Check out the [Metrics Documentation](metrics/overview.md) to explore all the heuristic
> metrics and LLM-as-a-judge evaluations that Opik offers out of the box.

### 3. Evaluate Agent’s Steps

When building complex agents, evaluating only the final output isn't enough. Agents reason through **sequences of actions**—choosing tools, calling functions, retrieving memories, and generating intermediate messages.

Each of these **steps** can introduce errors long before they show up in the final answer.

That’s why **evaluating agent steps independently** is a core best practice.

Without step-level evaluation, you might only notice failures after they impact the final user response, without knowing where things went wrong.
With step evaluation, you can catch issues as they occur and identify exactly which part of your agent’s reasoning or architecture needs fixing.

#### **What Steps Should You Evaluate?**

Depending on your agent architecture, you might want to score:

| Step Type                 | Example Evaluation Questions                                                      |
| ------------------------- | --------------------------------------------------------------------------------- |
| **Tool Calls**            | Did the agent pick the right tool for the job? Did it provide correct parameters? |
| **Memory Retrievals**     | Was the retrieved memory relevant to the query?                                   |
| **Plans**                 | Did the agent generate a coherent, executable plan?                               |
| **Intermediate Messages** | Was the internal reasoning logical and consistent?                                |

For each of those steps you can use one of Opik’s predefined metrics or create your own custom metric that adapts to your needs.

### 4. Example: Evaluating Tool Selection Quality with Opik

When building agents that use tools (like web search, calculators, APIs…), it’s critical to know **how well your agent is choosing and using those tools**.

Are they picking the right tool? Are they using it correctly? Are they wasting time or making mistakes?

The easiest way to measure this in Opik is by running a **custom evaluation experiment**.

#### **What We'll Do**

In this example, we'll use Opik's SDK to create a **script that will run an experiment** to **measure how well an agent selects tools**.

When you run the experiment, Opik will:

* Execute the agent against every item in a dataset of examples.
* Evaluate each agent interaction using a custom metric.
* Log results (scores and reasoning) into a dashboard you can explore.

This will give you a **clear, data-driven view** of how good (or bad!) your agent’s tool selection behavior really is.

#### **What We Need**

For every Experiment we want to run, the most important elements we need to create are the following:

#### A Dataset

A set of example user queries and expected correct tool usage.

#### A Metric

A way to automatically decide if the agent’s behavior was correct or not (we’ll create a custom one).

#### An Evaluation Task

A function that tells Opik how to run your agent on each dataset item.

#### Full Example: Tool Selection Evaluation Script

Here’s the full example:

```python wordWrap

import os
from opik import Opik
from opik.evaluation import evaluate
from agent import agent_executor
from langchain_core.messages import HumanMessage
from experiments.tool_selection_metric import ToolSelectionQuality

os.environ["OPIK_API_KEY"] = "YOUR_API_KEY"
os.environ["OPIK_WORKSPACE"] = "YOUR_WORKSPACE"

client = Opik()

# This is the dataset with the examples of good tool selection
dataset = client.get_dataset(name="Your_Dataset")

"""
Note: if you don't have a dataset yet, you can easily create it this way:
dataset = client.get_or_create_dataset(name="My_Dataset", project_name="my-project")

# Define the items
items = [
    {
        "input": "Find information about adding numbers.",
        "expected_output": "tavily_search_results_json"
    },
    {
        "input": "Multiply 7×6",
        "expected_output": "simple_math_tool"
    }
    [...]
]

# Insert the dataset items
dataset.insert(items)
"""

# This function defines how each item in the dataset will be evaluated.
# For each dataset item:
# - It sends the `input` as a message to the agent (`agent_executor`).
# - It captures the agent's actual tool calls from its outputs.
# - It packages the original input, the agent's outputs, the detected tool calls, and the expected tool calls.
# This structured output is what the evaluation platform will use to compare expected vs actual behavior using the custom metric(s) you define.

def evaluation_task(dataset_item):
    try:
        user_message_content = dataset_item["input"]
        expected_tool = dataset_item["expected_output"]

        # This is where you call your agent with the input message and get the real execution results.
        result = agent_executor.invoke({"messages": [HumanMessage(content=user_message_content)]})

        tool_calls = []

        # Here we extract the tool calls the agent actually made.
        # We loop through the agent's messages, check tool calls,
        # and for each tool call, we capture its metadata.
        for msg in result.get("messages", []):
            if hasattr(msg, "tool_calls") and msg.tool_calls:
                for tool_call in msg.tool_calls:
                    tool_calls.append({
                        "function_name": tool_call.get("name"),
                        "function_parameters": tool_call.get("args", {})
                    })

        return {
            "input": user_message_content,
            "output": result,
            "tool_calls": tool_calls,
            "expected_tool_calls": [{"function_name": expected_tool, "function_parameters": {}}]
        }

    except Exception as e:
        return {
            "input": dataset_item.get("input", {}),
            "output": "Error processing input.",
            "tool_calls": [],
            "expected_tool_calls": [{"function_name": "unknown", "function_parameters": {}}],
            "error": str(e)
        }

# This is the custom metric we have defined
metrics = [ToolSelectionQuality()]

# This function runs the full evaluation process.
# It loops over each dataset item and applies the `evaluation_task` function to generate outputs.
# It then applies the custom `ToolSelectionQuality` metric (or any provided metrics) to score each result.
# It logs the evaluation results to Opik under the specified experiment name ("AgentToolSelectionExperiment").
# This allows tracking, comparing, and analyzing your agent's tool selection quality over time in Opik.

eval_results = evaluate(
  experiment_name="AgentToolSelectionExperiment",
  dataset=dataset,
  task=evaluation_task,
  scoring_metrics=metrics,
  project_name="my-project"
)

```

The Custom Tool Selection metric looks like this:

```python wordWrap
from opik.evaluation.metrics import base_metric, score_result

class ToolSelectionQuality(base_metric.BaseMetric):
    def __init__(self, name: str = "tool_selection_quality"):
        self.name = name

    def score(self, tool_calls, expected_tool_calls, **kwargs):
        try:
            actual_tool = tool_calls[0]["function_name"]
            expected_tool = expected_tool_calls[0]["function_name"]

            if actual_tool == expected_tool:
                return score_result.ScoreResult(
                    name=self.name,
                    value=1,
                    reason=f"Correct tool selected: {actual_tool}"
                )
            else:
                return score_result.ScoreResult(
                    name=self.name,
                    value=0,
                    reason=f"Wrong tool. Expected {expected_tool}, got {actual_tool}"
                )
        except Exception as e:
            return score_result.ScoreResult(
                name=self.name,
                value=0,
                reason=f"Scoring error: {e}"
            )
```

After running this script:

* You will see a **new experiment in Opik**.
* Each item will have a **tool selection score** and a **reason** explaining why it was correct or incorrect.
* You can then **analyze results**, **filter mistakes**, and **build better training data** for your agent.

This method is a scalable way to **move from gut feelings to hard evidence** when improving your agent's behavior.

![Experiments dashboard in Opik](../_assets/images/0f60faf0de52-dda2b388a7deca1e1b3b5473ffdc659df31298eda6215ffb49ee63cdcaa7c05b.webp)

#### What Happens Next? Iterate, Improve, and Compare

Running the experiment once gives you a **baseline**: a first measurement of how good (or bad) your agent's tool selection behavior is.

But the real power comes from **using these results to improve your agent** — and then **re-running the experiment** to measure progress.

Here’s how you can use this workflow:

#### Run the initial evaluation experiment

See where your agent is making tool selection mistakes.

#### Analyze the results in Opik

Look at the most common errors and read the reasoning behind low scores.

#### Make improvements to your agent

Update the **system prompt** to improve instructions, refine **tool descriptions**, and
adjust **tool names or input formats** to be more intuitive.

#### Re-run the evaluation experiment

Use the same dataset to measure how your changes affected tool selection quality.

#### Compare the results

Review improvements in score, spot reductions in errors, and identify new patterns or regressions.

![Comparing results between experiments in Opik](../_assets/images/d18087f363d2-7d20f64d60d96bb1c9e464f8ab45d66ec4234dcf2d291164320c312c731d1206.webp)

#### Repeat the cycle until quality is met

Iterate as many times as needed to reach the level of performance you want from your agent.

And this is just for one module! You can next move to the next component of your agent

**You can evaluate modules with metrics like the following:**

* **Router**: tool selection and parameter extraction
* **Tools**: Output accuracy, hallucinations
* **Planner**: Plan length, validity, sufficiency
* **Paths**: Looping, redundant steps
* **Reflection**: Output quality, retry logic

### 5. Wrapping Up: Where to Go From Here

Building great agents is a journey that doesn’t stop at getting them to “work.”
It’s about creating agents you can trust, understand, and continuously improve.

In this guide, you’ve learned how to make agent behavior observable, how to evaluate outputs and reasoning steps, and how to design experiments that drive real, measurable improvements.

But this is just the beginning.

From here, you might want to:

* Optimize your prompts to drive better agent behavior with **[Prompt Optimization](../development/optimization-runs/overview.md)**.
* Monitor agents in production to catch regressions, errors, and drift in real-time with **[Production Monitoring](../tracing/dashboards/production_monitoring.md)**.
* Add **[Guardrails](../guardrails/guardrails.md)** for security, content safety, and sensitive data leakage prevention, ensuring your agents behave responsibly even in dynamic environments.
* Hand this whole loop to your AI coding assistant with the **[MCP server](../prompt_engineering/mcp-server.md)** — it can read the traces, change the code, and re-run the evaluation between its own iterations.

Each of these steps builds on the foundation you’ve set: observability, evaluation, and continuous iteration.

By combining them, you’ll be ready to take your agents from early prototypes to production-grade systems that are powerful, safe, and scalable.