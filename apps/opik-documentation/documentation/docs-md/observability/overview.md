> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Observability Overview

> **Tip**
>
> If you want to jump straight to code, head to the [Getting started](getting-started.md) guide to add tracing in under five minutes.

LLM applications are more than a single API call. A typical agent involves retrieval steps, tool calls, prompt assembly, multiple LLM invocations, and post-processing — all wired together in ways that are invisible at runtime. When something goes wrong, you need to see exactly what happened at every step.

Opik gives you full visibility into every request your agent handles. Every LLM call, every tool invocation, every retrieval step is captured as a trace you can inspect, search, and analyze.

![](../_assets/images/dad70b59ebd5-b304b7f0390ec526378e9a16d118215cc697b451ca640014b9a4b7141155a6ff.webp)

## Why use Opik for observability

Debugging LLM applications without observability means guessing. You see the final output but not why the model hallucinated, which retrieval step returned irrelevant context, or where latency spiked.

With Opik, you can:

* **See the full execution path** of every request — from user input through tool calls and LLM completions to the final response
* **Root-cause production issues fast** — filter and search traces by status, latency, cost, or custom tags to find the problem in seconds
* **Track costs and latency over time** — monitor token usage and spending across models and providers
* **Capture multi-turn conversations** — group related traces into threads to understand how interactions evolve across turns
* **Close the feedback loop** — attach human or automated scores to traces and use them to drive evaluations

## What you can capture

#### [Traces & spans](../tracing/concepts.md)

Full execution trees with inputs, outputs, timing, and metadata for every step

#### [Conversations](../tracing/advanced/log_chat_conversations.md)

Multi-turn threads that group related traces into coherent sessions

#### [Cost tracking](../tracing/advanced/cost_tracking.md)

Token usage and spending broken down by model, provider, and trace

#### [Media & attachments](../tracing/advanced/log_multimodal_traces.md)

Images, audio, video, and files logged alongside your traces

#### [User feedback](../tracing/advanced/annotate_traces.md)

Qualitative and quantitative scores attached to individual traces

#### [Agent graphs](../tracing/advanced/log_agent_graphs.md)

Visual execution graphs showing how your agent's steps connect

## How it works

#### Connect your project

Run `opik connect` from your agent's directory to pair it with Opik:

```bash wordWrap
opik connect --project <YOUR_PROJECT_NAME>
```

#### Instrument your code

The fastest way to add tracing is with [opik-skills](https://github.com/comet-ml/opik-skills) — install the skill and let your coding agent handle the rest:

```bash wordWrap
uvx opik mcp configure
```

It installs the Opik skills and connects the Opik MCP server. It needs [`uv`](https://docs.astral.sh/uv/).

Then ask your coding agent:

```
Instrument my agent with Opik using the /opik-instrument command.
```

This works with Claude Code, Cursor, Codex, OpenCode, and other coding agents. You can also instrument manually with the SDK:

**`Python`**

```python title="Python" wordWrap
import opik

@opik.track
def my_agent(user_message):
    context = retrieve_context(user_message)
    response = call_llm(user_message, context)
    return response
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { track } from "opik";

const myAgent = track(
  { name: "my-agent" },
  async (userMessage: string) => {
    const context = await retrieveContext(userMessage);
    return await callLlm(userMessage, context);
  }
);
```

#### View traces in the dashboard

Every request creates a trace with detailed span-level information. You can inspect the full execution tree, see inputs and outputs at each step, and filter by duration, cost, status, or tags.

![](../_assets/images/d8b0bab75788-traces_page_for_quickstart.png)

#### Analyze and improve

Use traces to debug failures, identify slow steps, and track quality over time. Attach feedback scores, run evaluations against datasets, and use [Ollie](debug_agents.md) — Opik's AI assistant — to help root-cause issues automatically.

## Integrations

Opik has first-class support for 30+ frameworks in Python, TypeScript, and OpenTelemetry — so you can start capturing traces without changing how your application is built.

#### [LangChain](../integrations/langchain.md)

#### [LlamaIndex](../integrations/llama_index.md)

#### [Anthropic](../integrations/anthropic.md)

#### [AWS Bedrock](../integrations/bedrock.md)

#### [Google Gemini](../integrations/gemini.md)

#### [CrewAI](../integrations/crewai.md)

**[View all integrations →](../integrations/overview.md)**

## Next steps

* [Getting started](getting-started.md) — Add observability to your agent in minutes
* [Concepts](../tracing/concepts.md) — Understand traces, spans, threads, and feedback scores
* [Debugging agents with Ollie](debug_agents.md) — Use AI-assisted root-cause analysis
* [Cost tracking](../tracing/advanced/cost_tracking.md) — Monitor token usage and spending
* [MCP server](../prompt_engineering/mcp-server.md) — Read these traces from your AI coding assistant, without leaving your editor