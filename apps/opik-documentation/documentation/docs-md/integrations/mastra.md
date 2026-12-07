> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Observability for Mastra with Opik

> Start here to integrate Opik into your Mastra-based genai application for end-to-end LLM observability, unit testing, and optimization.

Mastra is the TypeScript agent framework designed to provide the essential primitives for building AI applications. It enables developers to create AI agents with memory and tool-calling capabilities, implement deterministic LLM workflows, and leverage RAG for knowledge integration.

Mastra's primary advantage is its built-in telemetry support that automatically captures agent interactions, LLM calls, and workflow executions, making it easy to monitor and debug AI applications.

![Mastra tracing](../_assets/images/9406361ed0a3-1dba45cb77ffd57ecce116f9ab57bb36a8c073841bd401d45aa0f651b2837a3d.webp)

## Getting started

### Create a Mastra project

If you don't have a Mastra project yet, you can create one using the Mastra CLI:

```bash wordWrap
npx create-mastra
cd your-mastra-project
```

### Install required packages

Install the necessary dependencies for Mastra observability:

```bash wordWrap
npm install @mastra/observability @mastra/otel
```

### Add environment variables

Create or update your `.env` file with the following variables:

#### Opik Cloud

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_API_KEY=<your-opik-api-key>
OPIK_WORKSPACE_NAME=<your-workspace>
OPIK_PROJECT_NAME=<your-project-name>
```

#### Enterprise deployment

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_API_KEY=<your-opik-api-key>
OPIK_WORKSPACE_NAME=<your-workspace>
OPIK_PROJECT_NAME=<your-project-name>
```

#### Self-hosted instance

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_PROJECT_NAME=<your-project-name>
```

## Set up an agent

Create an agent in your project. For example, create a file `src/mastra/index.ts`:

#### Opik Cloud

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_API_KEY = process.env.OPIK_API_KEY!;
const OPIK_WORKSPACE_NAME = process.env.OPIK_WORKSPACE_NAME!;
const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "https://www.comet.com/opik/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  Authorization: OPIK_API_KEY,
                  "Comet-Workspace": OPIK_WORKSPACE_NAME,
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

#### Enterprise deployment

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_API_KEY = process.env.OPIK_API_KEY!;
const OPIK_WORKSPACE_NAME = process.env.OPIK_WORKSPACE_NAME!;
const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "https://<comet-deployment-url>/opik/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  Authorization: OPIK_API_KEY,
                  "Comet-Workspace": OPIK_WORKSPACE_NAME,
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

#### Self-hosted instance

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "http://localhost:5173/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

## Run Mastra development server

Start the Mastra development server:

```bash wordWrap
npm run dev
```

Head over to the developer playground with the provided URL and start chatting with your agent.

## What gets traced

With this setup, your Mastra application will automatically trace:

* **Agent interactions**: Complete conversation flows with agents
* **LLM calls**: Model requests, responses, and token usage
* **Tool executions**: Function calls and their results
* **Workflow steps**: Individual steps in complex workflows
* **Memory operations**: Context and memory updates

## Validation

1. Run the Mastra dev server and execute one agent chat.
2. Confirm OTLP export requests are sent to your configured endpoint.
3. Verify the trace in Opik under the expected workspace/project.

## Source references

* [Mastra docs](https://mastra.ai/)
* [Mastra telemetry docs](https://mastra.ai/en/docs/observability/overview)
* [Opik OpenTelemetry overview](opentelemetry.md)

## Further improvements

If you have any questions or suggestions for improving the Mastra integration, please [open an issue](https://github.com/comet-ml/opik/issues/new/choose) on our GitHub repository.