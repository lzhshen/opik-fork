> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Observability for Claude Managed Agents with Opik

[Claude Managed Agents](https://platform.claude.com/docs/en/managed-agents/overview) runs Claude as an autonomous agent: Anthropic runs the agent loop, and the agent's tools run in a sandbox. The service exports an OpenTelemetry trace of each session, so you can send it to Opik without changes to your agent.

In Opik, each agent turn shows its prompt, its model requests with token usage and cost, and each tool call. Each session becomes an Opik thread.

![](../_assets/images/e42d4d308cb8-834d578ac009c526d4de16ee25b495fe3a1f30df979ee9014a2c1741a7a42fb4.webp)

## Send traces to Opik

Managed Agents runs on the Claude Platform, or on your own infrastructure with [self-hosted Claude Managed Agents](https://platform.claude.com/docs/en/managed-agents/self-hosted). Pick the tab for your setup.

#### Claude Platform

On the Claude Platform, the Claude API sends spans to a *telemetry destination*. To add one, you need the admin role in your Claude Console organization.

#### Add a destination

Open the [OpenTelemetry settings page](https://platform.claude.com/settings/telemetry-destinations) in the Claude Console and click **Add destination**. Enter these values:

| Field                 | Value                                                                                                                    |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| **Provider**          | Custom                                                                                                                   |
| **OTLP endpoint URL** | `https://www.comet.com/opik/api/v1/private/otel`                                                                         |
| **Request headers**   | `Authorization`: your Opik API key `Comet-Workspace`: your workspace name `projectName`: the Opik project for the traces |
| **Content mode**      | Full content                                                                                                             |
| **Workspaces**        | The Claude workspaces where your agents run                                                                              |

For an Enterprise deployment, use `https://<comet-deployment-url>/opik/api/v1/private/otel`. For a self-hosted Opik instance, use `https://<your-opik-host>/api/v1/private/otel`.

> **Warning**
>
> The `Authorization` header value is your Opik API key alone, without the `Bearer ` prefix.

#### Test the destination

In the destination's **More actions** menu, click **Test**. An `anthropic.test` trace appears in your Opik project.

#### Run a session

Start a Managed Agents session in a workspace that the destination covers. Within about a minute, the **Delivery** column on the OpenTelemetry settings page shows **Healthy**, and the session's traces appear in Opik.

You can also add the destination from a terminal with the [`ant` CLI](https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart), signed in with the admin scope:

```bash wordWrap
ant auth login --admin
ant beta:organization:telemetry-destinations create \
  --display-name "Opik" \
  --endpoint-url https://www.comet.com/opik/api/v1/private/otel \
  --headers '{"authorization": "<your-api-key>", "comet-workspace": "<your-workspace>", "projectname": "<your-project-name>"}' \
  --traces.content-mode content \
  --workspaces '{"type": "include", "workspace_ids": ["<claude-workspace-id>"]}'
```

> **Note**
>
> A destination receives the spans of every request in the workspaces that it covers, Messages API requests included. To send only your agents' traces to Opik, run your agents in a dedicated Claude workspace and select only that workspace.

The Claude API sends spans only to an HTTPS endpoint on port 443 with a public hostname. A self-hosted Opik instance must be reachable from the internet at such an address.

#### Self-hosted

A self-hosted Managed Agents server sends traces when you set the standard OpenTelemetry environment variables on the server. The Claude Console destinations don't apply to a self-hosted server.

```bash wordWrap
OTEL_TRACES_EXPORTER=otlp
OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
OTEL_EXPORTER_OTLP_HEADERS=Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>
```

For an Enterprise deployment, use `https://<comet-deployment-url>/opik/api/v1/private/otel`. For a self-hosted Opik instance, use `http://<your-opik-host>:5173/api/v1/private/otel` and set only the `projectName` header, unless your instance requires authentication. Your Opik instance can run in the same network as the server, so the traces stay in your network.

To set the variables:

* **Docker Compose:** Add each variable name to the `environment:` list of the `cma-server` service in `docker-compose.yml`, and set its value in `.env`. Then run `docker compose up -d`. A restart doesn't read `.env` again.
* **Kubernetes:** Set the variables in the environment of the server pods, and restart the servers.

The server also needs a network route to the Opik endpoint. If you run an egress proxy or a firewall, allow the Opik host.

> **Note**
>
> Self-hosted Managed Agents is in private beta. To get access, contact your Anthropic account team.

## Link the traces to your application

This step is optional.

Your application, for example a backend server, receives a message from a user and sends it to a Managed Agents session through the Claude API. The Claude API sends the agent's spans to Opik. Your application can also send its own spans to Opik:

![](../_assets/images/c46539b42d36-c9ae281283d71877faa9874ef6076efb96c62a8cbfaf64a9095cbb11e66eadfd.webp)

Without application spans, each user message that you send to a session starts a new trace in Opik, with only the agent's spans. To see a request from end to end in one trace, create a span in your application for each user message. The Anthropic SDK sends the trace context with each request, so the agent's spans become children of your span.

On your span, set `input`, `output`, and `thread_id`. Opik shows `input` and `output` as the input and output of the trace, and uses `thread_id` to group the traces into a thread.

```bash
pip install anthropic opentelemetry-sdk opentelemetry-exporter-otlp-proto-http
```

```python wordWrap
import json

from anthropic import Anthropic
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor

provider = TracerProvider(resource=Resource.create({"service.name": "sales-analyst"}))
provider.add_span_processor(
    BatchSpanProcessor(
        OTLPSpanExporter(
            endpoint="https://www.comet.com/opik/api/v1/private/otel/v1/traces",
            headers={
                "Authorization": "<your-api-key>",
                "Comet-Workspace": "<your-workspace>",
                "projectName": "<your-project-name>",
            },
        )
    )
)
trace.set_tracer_provider(provider)
tracer = trace.get_tracer("sales-analyst")

client = Anthropic(open_telemetry={"traces": {"content_mode": "content"}})


def ask(session_id: str, question: str) -> str:
    with tracer.start_as_current_span("sales_analyst.chat") as span:
        span.set_attribute("thread_id", session_id)
        span.set_attribute("input", json.dumps({"question": question}))

        answer = []
        with client.beta.sessions.events.stream(session_id) as stream:
            client.beta.sessions.events.send(
                session_id,
                events=[{"type": "user.message", "content": [{"type": "text", "text": question}]}],
            )
            for event in stream:
                if event.type == "agent.message":
                    answer += [block.text for block in event.content if block.type == "text"]
                elif event.type == "session.status_idle":
                    break

        span.set_attribute("output", json.dumps({"answer": "".join(answer)}))
        return "".join(answer)
```

Send your application's spans to the same Opik project as the destination. Call `provider.shutdown()` before your application exits, so that the last spans are sent.

## View the traces in Opik

The **Threads** tab of your project lists each Managed Agents session, with its first and last message, duration, token count, and cost.

![](../_assets/images/1006f1728d30-5e1dba07df4037093668adae448444a4a5df9fcf66917f4c2e5dfd8146193262.webp)

Open a trace to see the spans of one agent turn:

![](../_assets/images/24704fa315c3-344f8c876368c3ed2c406734d55fd88b7cbb20efb4f1c69bfbc60bf8d4442367.webp)

| Span                                                                 | Type in Opik | What it shows                                                                             |
| -------------------------------------------------------------------- | ------------ | ----------------------------------------------------------------------------------------- |
| Your application span, if you add one, such as `sales_analyst.chat`  | General      | The values that you set, such as the question and the answer                              |
| `anthropic.sessions.events.send`, `anthropic.sessions.events.stream` | General      | The Sessions API requests                                                                 |
| `anthropic.session.turn`                                             | General      | The system prompt, the turn's input messages, and the agent's output, tool calls included |
| `anthropic.model_request`                                            | LLM          | The model, the token usage, and the cost of each model request                            |
| `anthropic.tool_use <tool>`, `anthropic.mcp_tool_use <tool>`         | Tool         | The arguments and the result of each tool call that the API runs                          |

The trace shows the user message as its input and the agent's answer as its output. In a multiagent session, the spans of all the agents go to the same Opik thread.

## Next steps

* [OpenTelemetry tracing for the Claude API](https://platform.claude.com/docs/en/manage-claude/opentelemetry), for the span reference and the destination limits
* [Opik OpenTelemetry overview](opentelemetry.md), for the Opik OTLP endpoint and its attributes
* [Claude Agent SDK](claude-agent-sdk.md), to trace agents that you run with the Agent SDK