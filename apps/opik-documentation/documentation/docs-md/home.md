> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Home

Opik is an [open-source](https://github.com/comet-ml/opik) platform that helps you understand what your LLM application is doing, measure how well it's working, and systematically make it better. Whether you're building a chatbot, a RAG pipeline, or a multi-step agent, Opik gives you the tools to go from "it works on my laptop" to "it works reliably in production."

## End-to-End AI Engineering

![](_assets/images/4d5e32d2df6a-0f352b4e1aaa3b5796c2aa07e59052735c9b9cb1d5b0623aabc1d4ca4726843f.webp)

> **Tip**
>
> Opik is Open Source! You can find the full source code on [GitHub](https://github.com/comet-ml/opik) and the complete
> self-hosting guide can be found [here](self-host/local_deployment.md).

## How to use Opik

> **Tip**
>
> **Using Claude Code, Cursor, VS Code Copilot, Codex, or opencode?** Install the [Opik MCP server](prompt_engineering/mcp-server.md) and drive your entire workspace from chat — read traces, score outputs, save prompts, and run experiments without opening the UI.

### See what your application is doing

Opik records every LLM call, tool invocation, and agent step so you can inspect the full chain of events that led to any output. Add a few lines of code and you'll have a complete log of every request and response.

[Start logging traces →](observability/getting-started.md)

### Build test suites from your traces

When you spot a trace that looks wrong, turn it into a test case. Use [Ollie](ollie.md) to do this automatically (just describe what went wrong), or add test cases through the UI or SDK. Then run your test suite with Ollie or from the SDK to verify your fixes.

Over time, your test suite grows from real production failures, not hypothetical examples.

[Build your first test suite →](evaluation/building_evaluation_suites.md)

### Track quality in production

Set up online evaluation rules that automatically score incoming traces, and monitor feedback scores, latency, cost, and error rates from the project dashboard.

[Set up production monitoring →](production/online-evaluation/rules.md)

### Automatically improve your prompts

Opik's optimization algorithms test variations of your prompts against your metrics and datasets to find what works best, without manual trial and error.

[Run your first optimization →](development/optimization-runs/quickstart.md)

## Explore by feature

#### [Quickstart](quickstart.md)

Get Opik running with your existing AI stack in minutes. Works with OpenAI, Anthropic, LangChain, and 50+ other providers and frameworks.

#### [MCP Server](prompt_engineering/mcp-server.md)

Connect Claude Code, Cursor, VS Code Copilot, Codex, or opencode directly to your Opik workspace. Read traces, score outputs, and run experiments from chat — no UI required.

#### [Log traces](tracing/advanced/log_traces.md)

Record every LLM call, tool invocation, and agent step. Debug failures, track token costs, and understand what your application is doing.

#### [Evaluate performance](evaluation/overview.md)

Score your application on hallucination, context recall, relevance, and more using automated LLM-as-a-judge and heuristic metrics.

#### [Optimize prompts](development/optimization-runs/overview.md)

Automatically generate and test better prompts for every step in your agent using six optimization algorithms.

#### [Manage prompts](prompt_engineering/getting-started.md)

Store and version your prompts, compare results in the [Prompt Playground](prompt_engineering/playground.md), and experiment with different models.

#### [Self-host Opik](self-host/overview.md)

Deploy on your own infrastructure with Docker locally or Kubernetes at scale. Full control over your data.

## See it in action

## Open-source access meets enterprise performance

All Opik versions ([cloud](https://www.comet.com/signup?from=llm),
[open source](https://github.com/comet-ml/opik), and
[enterprise](https://www.comet.com/site/pricing/)) include the full AI engineering feature set
and run on the Comet platform, with proven performance at scale supporting many of the world's
largest organizations.