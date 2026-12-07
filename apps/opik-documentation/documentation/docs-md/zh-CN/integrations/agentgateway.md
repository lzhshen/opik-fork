> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 agentgateway

> 通过 OpenTelemetry 将 agentgateway 的 LLM Trace 导出到 Opik，并将每个调用方的 Trace 路由到各自的项目和线程。

[agentgateway](https://agentgateway.dev) 是一个用于 LLM、MCP 和智能体之间流量的开源代理。它既可以作为独立二进制运行，也可以运行在 Kubernetes 上，并且能为它处理的每个请求导出 OpenTelemetry Trace。

Opik 通过其原生 OTLP 端点接收这些 Trace，无需插件或收集器。每次 LLM 调用都会成为一个 Opik Trace，其中包含一个 `llm` Span，展示模型、提供方、Token 用量、成本和延迟。一个子 Span 展示网关发送给 LLM 提供方的请求。你还可以捕获提示词和响应，并将每个调用方的 Trace 发送到各自的项目和线程。

> **注意**
>
> 本指南需要 Opik 2.3.2 或更高版本。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agentgateway\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agentgateway\&utm_campaign=opik) 并获取 API Key。

> 也可以在本地运行 Opik 平台，详情请参阅 [安装指南](../self-host/overview.md)。

导出需要三个值：

* **API key**：从 Opik 账号设置中复制。自托管的开源部署不需要它：从下方配置中删除 `Authorization` 和 `Comet-Workspace` 请求头即可。
* **Workspace**：你的 Opik 工作区名称。
* **Project**：用于未指定项目的 Trace 的 Opik 项目。Opik 会在收到第一条 Trace 时创建该项目。

## Trace 端点

agentgateway 通过 OTLP/HTTP 导出 Trace。请使用与你的部署对应的主机和路径。

| Deployment              | Host                                   | Path                                  |
| ----------------------- | -------------------------------------- | ------------------------------------- |
| Opik Cloud              | `www.comet.com:443`                    | `/opik/api/v1/private/otel/v1/traces` |
| Enterprise deployment   | `<your-comet-host>:443`                | `/opik/api/v1/private/otel/v1/traces` |
| Self-hosted open source | `<your-opik-host>:5173` (default port) | `/api/v1/private/otel/v1/traces`      |

> **警告**
>
> Opik 只接受基于 HTTP 的 OTLP。请将协议设置为 `http`，而非 `grpc`。

## 将 Trace 导出到 Opik

### 独立部署

在启动 agentgateway 的 shell 中设置 Opik 凭据：

```bash
export OPIK_API_KEY="<your-api-key>"
export OPIK_WORKSPACE="<your-workspace>"
export OPIK_PROJECT="agentgateway"
```

然后向 agentgateway 配置添加追踪策略。agentgateway 在加载文件时会将 `${...}` 变量替换为环境中的值。

**`config.yaml`**

```yaml title="config.yaml"
frontendPolicies:
  tracing:
    host: www.comet.com:443
    protocol: http
    path: /opik/api/v1/private/otel/v1/traces
    randomSampling: true
    policies:
      backendTLS: {}
      requestHeaderModifier:
        set:
          Authorization: "${OPIK_API_KEY}"
          Comet-Workspace: "${OPIK_WORKSPACE}"
          projectName: "${OPIK_PROJECT}"
```

对于自托管部署，请将 `host` 和 `path` 替换为 [Trace 端点](#trace-端点) 表中的值。如果端点使用纯 HTTP，请删除 `backendTLS`。

### Kubernetes

将 Opik 凭据存储在下一步创建的后端所在命名空间的 Secret 中：

```bash
kubectl create secret generic opik-credentials \
  -n agentgateway-system \
  --from-literal=api-key="<your-api-key>" \
  --from-literal=workspace="<your-workspace>" \
  --from-literal=project="agentgateway"
```

然后为 Opik 端点创建后端，并将追踪策略附加到承载 LLM 路由的 Gateway 上：

**`opik-tracing.yaml`**

```yaml title="opik-tracing.yaml"
apiVersion: agentgateway.dev/v1alpha1
kind: AgentgatewayBackend
metadata:
  name: opik-otlp
  namespace: agentgateway-system
spec:
  static:
    host: www.comet.com
    port: 443
  policies:
    tls: {}
    auth:
      credentials:
      - location:
          header:
            name: Authorization
        secretRef:
          name: opik-credentials
          key: api-key
      - location:
          header:
            name: Comet-Workspace
        secretRef:
          name: opik-credentials
          key: workspace
      - location:
          header:
            name: projectName
        secretRef:
          name: opik-credentials
          key: project
---
apiVersion: agentgateway.dev/v1alpha1
kind: AgentgatewayPolicy
metadata:
  name: opik-tracing
  namespace: agentgateway-system
spec:
  targetRefs:
  - group: gateway.networking.k8s.io
    kind: Gateway
    name: agentgateway-proxy
  frontend:
    tracing:
      backendRef:
        group: agentgateway.dev
        kind: AgentgatewayBackend
        name: opik-otlp
        port: 443
      protocol: HTTP
      path: /opik/api/v1/private/otel/v1/traces
      randomSampling: "true"
```

```bash
kubectl apply -f opik-tracing.yaml
```

对于自托管部署，请将 `spec.static.host`、`spec.static.port` 和 `path` 替换为 [Trace 端点](#trace-端点) 表中的值。如果端点使用纯 HTTP，请删除 `tls`。

> **警告**
>
> `Authorization` 请求头的值就是原始的 Opik API Key。不要添加 `Bearer ` 前缀。

通过网关发送请求，然后在 Opik 中打开你的项目。几秒后即可看到该调用的 Trace。其根 Span 是一个 `llm` Span，其子 Span 展示了发给 LLM 提供方的请求。Opik 会从标准的 `gen_ai.*` 属性中读取模型、提供方和 Token 用量，并计算成本。其他网关属性（例如路由和 HTTP 状态码）位于 Span 元数据中。

## 捕获提示词与响应

agentgateway 默认不导出消息内容。要将提示词显示在 Trace 输入中、将响应显示在 Trace 输出中，请向追踪策略添加以下两个属性：

### 独立部署

```yaml
frontendPolicies:
  tracing:
    # ...host, protocol, path, and policies as above
    attributes:
      gen_ai.prompt: 'toJson(llm.prompt)'
      gen_ai.completion: 'toJson(llm.completion)'
```

### Kubernetes

```yaml
spec:
  frontend:
    tracing:
      # ...backendRef, protocol, path, and randomSampling as above
      attributes:
        add:
        - name: gen_ai.prompt
          expression: 'toJson(llm.prompt)'
        - name: gen_ai.completion
          expression: 'toJson(llm.completion)'
```

> **注意**
>
> 提示词和响应可能包含敏感数据。只有当你的数据策略允许 Opik 存储消息内容时，才添加这些属性。agentgateway
> 会读取请求和响应正文来对其进行求值，这会为大型消息带来一些额外开销。

## 将 Trace 路由到项目和线程

一个网关通常服务于多个应用。Opik 会读取两个 Span 属性，将每个调用方的 Trace 发送到正确的位置：

| Attribute                | Opik field | Typical source                                                   |
| ------------------------ | ---------- | ---------------------------------------------------------------- |
| `opik.project_name`      | Project    | The caller's API key metadata, or a request header               |
| `gen_ai.conversation.id` | Thread     | A conversation ID that the application sends in a request header |

没有 `opik.project_name` 的 Trace 会进入 `projectName` 请求头指定的项目。网关的子 Span 会进入其请求 Span 所属的项目。Opik 只有在子 Span 与其请求 Span 出现在同一次导出中时才能这样做。agentgateway 通常会将它们一起导出，但在高负载下，子 Span 可能单独到达并进入 `projectName` 请求头指定的项目。

### 独立部署

```yaml
frontendPolicies:
  tracing:
    # ...host, protocol, path, and policies as above
    attributes:
      opik.project_name: 'default(request.headers["x-opik-project"], apiKey.opik_project)'
      gen_ai.conversation.id: 'request.headers["x-conversation-id"]'

llm:
  policies:
    apiKey:
      mode: strict
      location:
        header:
          name: Authorization
          prefix: "Bearer "
      keys:
      - key: "${RETAIL_TEAM_KEY}"
        metadata:
          opik_project: retail-assistant
      - key: "${CARDS_TEAM_KEY}"
        metadata:
          opik_project: cards-assistant
```

### Kubernetes

```yaml
spec:
  frontend:
    tracing:
      # ...backendRef, protocol, path, and randomSampling as above
      attributes:
        add:
        - name: opik.project_name
          expression: 'default(request.headers["x-opik-project"], apiKey.opik_project)'
        - name: gen_ai.conversation.id
          expression: 'request.headers["x-conversation-id"]'
```

在 [API Key 认证](https://agentgateway.dev/docs/kubernetes/latest/security/apikey/) Secret 中为每个 key 的元数据添加 `opik_project` 字段。

使用此配置，调用方可以通过 `x-opik-project` 请求头选择项目。如果没有该请求头，项目则来自调用方 API Key 的元数据。如果你的调用方使用 JWT 认证，可以使用 `jwt.team` 之类的 claim 替代 `apiKey.opik_project`。

要将一次对话中的调用归入同一个 Opik 线程，请在每次调用时发送相同的 `x-conversation-id` 请求头：

```python
from openai import OpenAI

client = OpenAI(base_url="https://<your-agentgateway-host>/v1", api_key="<your-team-key>")

response = client.chat.completions.create(
    model="gpt-4o-mini",
    messages=[{"role": "user", "content": "What is my balance?"}],
    extra_headers={"x-conversation-id": "conversation-1234"},
)
```

## 将网关调用嵌套到应用 Trace 中

如果你的应用已经使用 Opik SDK 记录自己的步骤，网关的 LLM Span 可以出现在应用的 Trace 内部，而不是作为一条独立的 Trace。这也适用于 `evaluate()` 在实验中创建的 Trace。

向追踪策略添加两个属性：

### 独立部署

```yaml
frontendPolicies:
  tracing:
    attributes:
      opik.trace_id: 'request.headers["x-opik-trace-id"]'
      opik.parent_span_id: 'request.headers["x-opik-parent-span-id"]'
```

### Kubernetes

```yaml
spec:
  frontend:
    tracing:
      attributes:
        add:
        - name: opik.trace_id
          expression: 'request.headers["x-opik-trace-id"]'
        - name: opik.parent_span_id
          expression: 'request.headers["x-opik-parent-span-id"]'
```

然后在每次调用时发送当前的 Trace 上下文：

```python
from openai import OpenAI
from opik import opik_context, track

client = OpenAI(base_url="https://<your-agentgateway-host>/v1", api_key="<your-team-key>")


@track(project_name="retail-assistant")
def answer(question: str) -> str:
    context = opik_context.get_distributed_trace_headers()
    response = client.chat.completions.create(
        model="gpt-4o-mini",
        messages=[{"role": "user", "content": question}],
        extra_headers={
            "x-opik-trace-id": context["opik_trace_id"],
            "x-opik-parent-span-id": context["opik_parent_span_id"],
            "x-opik-project": "retail-assistant",
        },
    )
    return response.choices[0].message.content
```

> **警告**
>
> 网关 Span 和应用 Trace 必须位于同一个 Opik 工作区和项目中。请通过 `x-opik-project` 请求头发送应用 Trace
> 所属的项目。在 `evaluate()` 运行中，这就是数据集所在的项目。嵌套的 `@track(project_name=...)` 不会改变已存在
> Trace 的项目。

## 将 Trace 发送到多个工作区

Opik 从导出请求的 `Comet-Workspace` 请求头中读取工作区，因此一个追踪策略只会写入一个工作区。要将调用方发送到不同的工作区，请将 Trace 导出到 [OpenTelemetry Collector](https://opentelemetry.io/docs/collector/) 并在那里进行拆分：

1. 将追踪策略指向收集器的 OTLP/HTTP 接收器（例如 `host: <collector-host>:4318` 和 `path: /v1/traces`），并添加一个 `opik.workspace` 属性，例如来自 `apiKey.opik_workspace`。
2. 在收集器中，丢弃 agentgateway 的子 Span。agentgateway 只会向请求 Span 添加自定义属性，因此子 Span 没有 `opik.workspace`，无法随其 Trace 一起路由。
3. 使用 [routing connector](https://github.com/open-telemetry/opentelemetry-collector-contrib/tree/main/connector/routingconnector) 将 Span 发送到每个工作区对应的一个管道。
4. 为每个管道配置各自的 `otlphttp` 导出器，带上该工作区的 `Comet-Workspace` 请求头和 API Key。

**`otel-collector.yaml`**

```yaml title="otel-collector.yaml"
receivers:
  otlp:
    protocols:
      http:
        endpoint: 0.0.0.0:4318

processors:
  filter/drop_child_spans:
    error_mode: ignore
    trace_conditions:
      - span.attributes["agentgateway.outbound.kind"] != nil

connectors:
  routing:
    default_pipelines: [traces/platform]
    table:
      - condition: span.attributes["opik.workspace"] == "retail"
        pipelines: [traces/retail]
      # ...one entry for each workspace

exporters:
  otlphttp/retail:
    traces_endpoint: https://www.comet.com/opik/api/v1/private/otel/v1/traces
    headers:
      Authorization: ${env:OPIK_RETAIL_API_KEY}
      Comet-Workspace: retail
      projectName: agentgateway
  # ...one exporter for each workspace, plus one for traces without a workspace

service:
  pipelines:
    traces/in:
      receivers: [otlp]
      processors: [filter/drop_child_spans]
      exporters: [routing]
    traces/retail:
      receivers: [routing]
      exporters: [otlphttp/retail]
    # ...one pipeline for each workspace
```

> **提示**
>
> 将没有 `opik.workspace` 属性的 Trace 发送到只有平台团队可读的工作区。这些 Trace 来自没有 Opik 元数据的
> key，因此可能包含任何团队的提示词。

## 故障排查

### Opik 中没有出现 Trace

检查 [Trace 端点](#trace-端点) 表中与你的部署对应的主机和路径。Opik Cloud 和企业版的路径以
`/opik/api` 开头，开源版的路径以 `/api` 开头。还要检查协议是否为 `http`，以及 `randomSampling` 是否为
`true`。如果没有 `randomSampling`，agentgateway 不会为没有传入 Trace 上下文的请求启动 Trace。

### 导出失败并返回 401 或 403 错误

`Authorization` 请求头接受原始的 Opik API Key，不带 `Bearer ` 前缀。还要检查该 Key 是否有权访问
`Comet-Workspace` 请求头中指定的工作区。

### Trace 进入了错误的项目

没有 `opik.project_name` 属性的 Trace 会进入 `projectName` 请求头指定的项目，如果没有该请求头，则进入
`Default Project`。请检查调用方的 API Key 是否带有 `opik_project` 元数据字段，或者请求是否带有
`x-opik-project` 请求头。

### 来自已接入 OpenTelemetry 的应用的网关调用未出现

当应用发送 `traceparent` 请求头时，网关 Span 会作为子 Span 加入应用的 OpenTelemetry Trace。Opik 随后会在该
Trace 中显示这个 Span。请将应用自身的 Span 导出到同一个 Opik 项目，以便 Opik 收到完整的 Trace。

### 被拒绝的请求显示为 Trace

agentgateway 也会追踪其拒绝的请求，例如带有无效 API Key 的请求。这些 Trace 没有 key 元数据，因此会进入
`projectName` 请求头指定的项目，除非请求带有 `x-opik-project` 请求头。要只导出成功的调用，请在追踪策略中添加
`filter: 'response.code == 200'`。该过滤器还会丢弃被 LLM 提供方拒绝的调用。

## agentgateway 文档

* [LLM 可观测性](https://agentgateway.dev/docs/standalone/latest/integrations/llm-observability/)：agentgateway 的追踪选项以及其他可观测性集成。
* [CEL 参考](https://agentgateway.dev/docs/standalone/latest/reference/cel/)：追踪属性可以使用的变量，例如 `llm.prompt` 和 `apiKey`。
* [API Key 认证](https://agentgateway.dev/docs/kubernetes/latest/security/apikey/)：如何定义 key 及其元数据。

## 后续步骤

* [OpenTelemetry 集成](opentelemetry.md)：Opik OTLP 端点、其请求头，以及 Opik 所映射的属性。
* [日志分布式 Trace](../tracing/advanced/log_distributed_traces.md)：Opik SDK 如何在服务之间传递 Trace 上下文。
* [评估你的 LLM 应用](../evaluation/overview.md)：从网关流量构建数据集并对其评分。
* [网关集成](../production/gateway-guardrails/gateway.md)：Opik 支持的其他 LLM 网关。