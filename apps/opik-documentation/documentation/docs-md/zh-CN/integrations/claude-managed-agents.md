> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Claude Managed Agents

[Claude Managed Agents](https://platform.claude.com/docs/en/managed-agents/overview) 把 Claude 作为自主智能体运行：Anthropic 运行智能体循环，智能体的工具在沙箱中运行。该服务会为每个会话导出 OpenTelemetry trace，因此你可以直接发送到 Opik，无需改动你的智能体。

在 Opik 中，每个智能体回合都会显示其提示词、带 token 用量与开销的模型请求，以及每次工具调用。每个会话会成为一个 Opik 线程。

![](../../_assets/images/e42d4d308cb8-834d578ac009c526d4de16ee25b495fe3a1f30df979ee9014a2c1741a7a42fb4.webp)

## 将 trace 发送到 Opik

Managed Agents 运行在 Claude Platform 上，或运行在你自己的基础设施上（[自托管 Claude Managed Agents](https://platform.claude.com/docs/en/managed-agents/self-hosted)）。请选择与你的配置对应的标签页。

### Claude Platform

在 Claude Platform 上，Claude API 会把 span 发送到*遥测目标*。要添加一个目标，你需要具备 Claude Console 组织的管理员角色。

### 添加目标

在 Claude Console 中打开 [OpenTelemetry 设置页面](https://platform.claude.com/settings/telemetry-destinations)，点击 **Add destination**。填入以下值：

| 字段                 | 值                                                                                                                    |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| **Provider**          | Custom                                                                                                                   |
| **OTLP endpoint URL** | `https://www.comet.com/opik/api/v1/private/otel`                                                                         |
| **Request headers**   | `Authorization`：你的 Opik API key `Comet-Workspace`：你的工作区名称 `projectName`：trace 所属的 Opik 项目 |
| **Content mode**      | Full content                                                                                                             |
| **Workspaces**        | 你的智能体运行所在的 Claude 工作区                                                                              |

对于 Enterprise 部署，请使用 `https://<comet-deployment-url>/opik/api/v1/private/otel`。对于自托管 Opik 实例，请使用 `https://<your-opik-host>/api/v1/private/otel`。

> **警告**
>
> `Authorization` header 的值仅为你的 Opik API key，不带 `Bearer ` 前缀。

### 测试目标

在目标的 **More actions** 菜单中，点击 **Test**。你 Opik 项目中会出现一个 `anthropic.test` trace。

### 运行会话

在目标覆盖的工作区中启动一个 Managed Agents 会话。约一分钟后，OpenTelemetry 设置页面上的 **Delivery** 列会显示 **Healthy**，该会话的 trace 会出现在 Opik 中。

你也可以在终端中用 [`ant` CLI](https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart) 添加目标，并以管理员 scope 登录：

```bash wordWrap
ant auth login --admin
ant beta:organization:telemetry-destinations create \
  --display-name "Opik" \
  --endpoint-url https://www.comet.com/opik/api/v1/private/otel \
  --headers '{"authorization": "<your-api-key>", "comet-workspace": "<your-workspace>", "projectname": "<your-project-name>"}' \
  --traces.content-mode content \
  --workspaces '{"type": "include", "workspace_ids": ["<claude-workspace-id>"]}'
```

> **注意**
>
> 目标会接收其覆盖的工作区内每个请求的 span，包括 Messages API 请求。若只想把智能体的 trace 发送到 Opik，请让智能体在专用的 Claude 工作区中运行，并只选择该工作区。

Claude API 只会把 span 发送到端口 443 上、具有公共主机名的 HTTPS endpoint。自托管 Opik 实例必须能通过此类地址从互联网访问。

### 自托管

在服务器上设置标准 OpenTelemetry 环境变量后，自托管的 Managed Agents 服务器就会发送 trace。Claude Console 的目标不适用于自托管服务器。

```bash wordWrap
OTEL_TRACES_EXPORTER=otlp
OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
OTEL_EXPORTER_OTLP_HEADERS=Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>
```

对于 Enterprise 部署，请使用 `https://<comet-deployment-url>/opik/api/v1/private/otel`。对于自托管 Opik 实例，请使用 `http://<your-opik-host>:5173/api/v1/private/otel`，并且除非你的实例要求认证，否则只设置 `projectName` header。你的 Opik 实例可以与服务器运行在同一网络中，这样 trace 就不会离开你的网络。

设置这些变量的方式：

* **Docker Compose：** 在 `docker-compose.yml` 中把每个变量名加入 `cma-server` 服务的 `environment:` 列表，并在 `.env` 中设置其值。然后运行 `docker compose up -d`。重启不会重新读取 `.env`。
* **Kubernetes：** 在服务器 Pod 的环境中设置这些变量，并重启服务器。

服务器还需要到 Opik endpoint 的网络路由。如果你运行了出口代理或防火墙，请允许访问 Opik 主机。

> **注意**
>
> 自托管 Managed Agents 处于私有 beta 阶段。如需访问权限，请联系你的 Anthropic 客户团队。

## 将 trace 关联到你的应用

此步骤是可选的。

你的应用（例如后端服务器）收到用户消息后，通过 Claude API 将其发送到 Managed Agents 会话。Claude API 会把智能体的 span 发送到 Opik。你的应用也可以把自己的 span 发送到 Opik：

![](../../_assets/images/c46539b42d36-c9ae281283d71877faa9874ef6076efb96c62a8cbfaf64a9095cbb11e66eadfd.webp)

如果没有应用 span，你发送到会话的每条用户消息都会在 Opik 中开启一个新的 trace，且只包含智能体的 span。要在一个 trace 中端到端查看一次请求，请在你的应用中为每条用户消息创建一个 span。Anthropic SDK 会在每个请求中发送 trace context，因此智能体的 span 会成为你 span 的子 span。

在你的 span 上设置 `input`、`output` 与 `thread_id`。Opik 会把 `input` 与 `output` 显示为 trace 的输入与输出，并用 `thread_id` 把 trace 归组为线程。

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

把应用的 span 发送到与目标相同的 Opik 项目。在应用退出前调用 `provider.shutdown()`，以便发送最后的 span。

## 在 Opik 中查看 trace

项目的 **Threads** 标签页会列出每个 Managed Agents 会话，包含其首条与末条消息、时长、token 数量与开销。

![](../../_assets/images/1006f1728d30-5e1dba07df4037093668adae448444a4a5df9fcf66917f4c2e5dfd8146193262.webp)

打开一个 trace 查看某个智能体回合的 span：

![](../../_assets/images/24704fa315c3-344f8c876368c3ed2c406734d55fd88b7cbb20efb4f1c69bfbc60bf8d4442367.webp)

| Span                                                                 | Opik 中的类型 | 展示内容                                                                             |
| -------------------------------------------------------------------- | ------------ | ----------------------------------------------------------------------------------------- |
| 你添加的应用 span（如 `sales_analyst.chat`）  | General      | 你设置的值，例如问题与答案                              |
| `anthropic.sessions.events.send`、`anthropic.sessions.events.stream` | General      | Sessions API 请求                                                                 |
| `anthropic.session.turn`                                             | General      | 系统提示词、该回合的输入消息，以及智能体的输出（含工具调用） |
| `anthropic.model_request`                                            | LLM          | 每次模型请求的模型、token 用量与开销                            |
| `anthropic.tool_use <tool>`、`anthropic.mcp_tool_use <tool>`         | Tool         | API 运行的每次工具调用的参数与结果                          |

trace 会把用户消息显示为其输入，把智能体的回答显示为其输出。在多智能体会话中，所有智能体的 span 都会进入同一个 Opik 线程。

## 后续步骤

* [Claude API 的 OpenTelemetry tracing](https://platform.claude.com/docs/en/manage-claude/opentelemetry)，了解 span 参考与目标限制
* [Opik OpenTelemetry 概览](opentelemetry.md)，了解 Opik OTLP endpoint 及其属性
* [Claude Agent SDK](claude-agent-sdk.md)，用于观测你用 Agent SDK 运行的智能体