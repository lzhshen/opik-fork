> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Getting started with Observability

Opik makes it easy to add observability to your existing LLM application. The fastest way is to let
your coding agent do it — install the Opik skill in Claude Code, Cursor, Codex, or any other
coding agent and it will instrument your code for you. If you'd rather stay inside Opik, use Opik
Connect to have [Ollie](../ollie.md) set up tracing from the dashboard. You can also add
tracing manually with the SDK.

## Adding observability to your code

#### AI coding agent

The fastest way to add observability is to install the Opik skill in your coding agent and let
it instrument your code for you. The skill is compatible with Claude Code, Codex, Cursor,
OpenCode and any other agent that supports skills.

#### Install the Opik skill

```bash wordWrap
uvx opik mcp configure
```

It installs the Opik skills and connects the Opik MCP server. It needs [`uv`](https://docs.astral.sh/uv/).

#### Run the integration

Ask your coding agent to instrument your code:

```
Instrument my agent with Opik using the /opik-instrument command.
```

The agent will read your code, pick the right Opik integration, and add tracing.

#### Opik Connect

Opik Connect links your local repository to Opik so that [Ollie](../ollie.md), Opik's
built-in AI coding assistant, can inspect your code and add tracing from the dashboard — no
local agent setup required.

#### Install Opik

```bash wordWrap
pip install opik
```

#### Set your environment variables

#### Opik Cloud

```bash wordWrap
export OPIK_API_KEY="<YOUR_API_KEY>"
export OPIK_WORKSPACE="<YOUR_WORKSPACE>"
```

You can find your API key and workspace name in the [Opik dashboard](https://www.comet.com/opik).

#### Self-hosted

```bash wordWrap
export OPIK_URL_OVERRIDE="http://localhost:5173/api"
```

Replace the URL with your Opik instance address if it differs from the default.

#### Connect your repository

Run this command in the repository you want Ollie to work in:

```bash wordWrap
opik connect --project "<YOUR_PROJECT_NAME>"
```

This creates a local connection between Opik and your machine so Ollie can inspect your
code and help add tracing.

Once connected, open Opik and Ollie will help you instrument your code and set up tracing.
See the [Ollie documentation](../ollie.md) for more details.

#### Manual integration

Opik has integrations with all the popular Agent frameworks in both Python and TypeScript as well as
first-class support for OpenTelemetry:

#### [LangChain](../integrations/langchain.md)

#### [LlamaIndex](../integrations/llama_index.md)

#### [Anthropic](../integrations/anthropic.md)

#### [AWS Bedrock](../integrations/bedrock.md)

#### [Google Gemini](../integrations/gemini.md)

#### [CrewAI](../integrations/crewai.md)

**[View all 30+ integrations →](../integrations/overview.md)**

If your framework is not listed, you can use the `@track` decorator (Python) or `track` wrapper
(TypeScript) to manually instrument your code:

**`Python`**

```python title="Python" wordWrap
import opik

opik.configure()

@opik.track
def my_llm_call(user_message):
    # Your LLM call here
    response = call_llm(user_message)
    return response

@opik.track(name="my-agent")
def my_agent(user_message):
    context = retrieve_context(user_message)
    response = my_llm_call(user_message)
    return response
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { track } from "opik";

const myLlmCall = track(
  { name: "my_llm_call" },
  async (userMessage: string) => {
    // Your LLM call here
    const response = await callLlm(userMessage);
    return response;
  }
);

const myAgent = track(
  { name: "my-agent" },
  async (userMessage: string) => {
    const context = await retrieveContext(userMessage);
    const response = await myLlmCall(userMessage);
    return response;
  }
);
```

## Viewing your traces

After running your application, traces will appear in the Opik dashboard. Each trace captures the
full execution path of a request, including all nested spans, inputs, outputs, and timing information.

![Opik traces page showing trace details with span tree, outputs, and feedback scores](../_assets/images/dad70b59ebd5-b304b7f0390ec526378e9a16d118215cc697b451ca640014b9a4b7141155a6ff.webp)

You can use [Ollie](../ollie.md) to analyze your traces, identify issues in your agent's
behavior, and get actionable suggestions for improvement. To do the same from your own editor,
connect your AI coding assistant with the [Opik MCP server](../prompt_engineering/mcp-server.md) — it reads these traces
directly, so you can ask about them where you are already working.

## Next steps

* [Concepts](../tracing/concepts.md) — Learn about traces, spans, threads, and feedback scores
* [Log traces](../tracing/advanced/log_traces.md) — In-depth guide on customizing what gets logged
* [Cost tracking](../tracing/advanced/cost_tracking.md) — Monitor token usage and spending
* [MCP server](../prompt_engineering/mcp-server.md) — Ask your coding assistant about these traces from your editor