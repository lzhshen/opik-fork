> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 TrueFoundry

> 从这里开始，将 TrueFoundry AI Gateway 与 Opik 集成，追踪通过该网关的每一次 LLM 和 MCP 调用。

[TrueFoundry AI Gateway](https://www.truefoundry.com/ai-gateway) 是位于你的应用与 LLM 提供商、MCP Server 之间的代理层。它是一个企业级平台，让用户通过统一接口访问 1000+ 个 LLM，同时负责可观测性与治理。

该网关会导出 OpenTelemetry Trace，Opik 在其原生 OTLP 端点接收它们。无需修改应用代码，你就能获得通过网关的每个请求对应的一个 Trace。

## 网关概览

TrueFoundry AI Gateway 提供以下功能：

* **统一的 OpenAI 兼容端点**：一个端点即可路由到任意受支持的模型，无论是商业提供商还是你自己的部署。
* **原生 MCP 支持**：将企业工具连接到你的智能体，并对每次工具调用应用 OAuth2、RBAC 和元数据策略。
* **路由与可靠性**：按权重、延迟或优先级进行负载均衡，并具备自动回退链和重试。
* **治理控制**：速率限制、按用户和按团队的配额、预算告警、支出上限，以及带 RBAC 的限定作用域 API key。
* **可观测性**：每个请求的 token、延迟、成本和错误指标，并支持将 OpenTelemetry 导出到 Opik 等平台。
* **数据主权**：VPC 和本地部署选项，满足合规与数据隐私需求。

要了解更多关于该网关的信息，请参阅 [TrueFoundry AI Gateway 文档](https://www.truefoundry.com/docs/ai-gateway/intro-to-llm-gateway)。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=truefoundry\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=truefoundry\&utm_campaign=opik) 即可获取 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

## 集成选项

你可以通过两种方式将 TrueFoundry 连接到 Opik。这两种方式可以配合使用，因此也可以同时采用。

| 选项                                          | 工作方式                                                                                                | 适用场景                                                                                            |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| [网关 Trace 导出](#网关-trace-导出)      | 在网关设置中启用 OpenTelemetry exporter。网关为每个请求发送一个 Trace。                                 | 你需要所有团队的全部流量，且不希望修改应用代码。                                                    |
| [应用追踪](#应用追踪)              | 在代码中用 Opik SDK 包装 OpenAI 客户端。                                                                 | 你需要将 LLM 调用归入多步骤 Trace，并添加标签、元数据和反馈分数。                                  |

## 网关 Trace 导出

该网关通过 OTLP 导出 OpenTelemetry Trace。Opik 在其原生 OTLP 端点接收这些 Trace。TrueFoundry 也在 [TrueFoundry 文档中的 Comet Opik 页面](https://www.truefoundry.com/docs/ai-gateway/comet-opik)记录了此设置，并为每个字段提供了截图。

### 前置条件

* 一个可访问 AI Gateway 的 TrueFoundry 账户。请参阅 [TrueFoundry 快速开始](https://www.truefoundry.com/docs/ai-gateway/quick-start)。
* 一个 Opik 账户，可以是 Opik Cloud 或你自己的部署。
* 你的 Opik API key、Opik 工作区名称，以及用于存放 Trace 的 Opik 项目名称。

> **警告**
>
> Opik 仅接收 Trace。请将 **Otel Metrics Exporter Configuration** 开关保持关闭。Opik 也只接受 HTTP
> 传输，因此不要选择 gRPC 配置。

### Trace 端点

Opik OTLP 基础端点为 `/api/v1/private/otel`。TrueFoundry 将 Trace 发送到信号专用端点，即基础端点末尾加上 `/v1/traces`。TrueFoundry 不会为你添加此路径，因此请在 **Endpoint** 字段中输入完整路径。

#### Opik Cloud

```text wordWrap
https://www.comet.com/opik/api/v1/private/otel/v1/traces
```

#### 自托管部署

```text wordWrap
http://<YOUR-OPIK-INSTANCE>/api/v1/private/otel/v1/traces
```

#### 企业版部署

```text wordWrap
https://<COMET-SERVER>/api/v1/private/otel/v1/traces
```

### 配置 Exporter

#### 获取 Opik API key、工作区和项目

打开你的 Opik 账户设置并复制 API key。从工作区切换器中记下工作区名称。然后
选择用于存放 Trace 的项目名称。如果项目不存在，Opik 会在收到第一个 Trace 时创建它。

#### 在 TrueFoundry 中打开 OTEL 配置

在 TrueFoundry 仪表盘中，依次进入 **AI Gateway** → **Controls** → **Settings**。找到 **OTEL Config** 部分
并点击编辑按钮。

#### 启用 Trace exporter

打开 **Otel Traces Exporter Configuration** 开关，然后输入下面的值。

| 字段                     | 值                                                             |
| ------------------------ | -------------------------------------------------------------- |
| Protocol                 | HTTP Configuration                                             |
| Endpoint                 | 你的部署对应的 Trace 端点，见上一节                            |
| Encoding                 | Proto                                                          |
| Header `Authorization`   | 你的 Opik API key                                              |
| Header `Comet-Workspace` | 你的 Opik 工作区名称                                           |
| Header `projectName`     | 用于存放 Trace 的 Opik 项目名称                                |

> **警告**
>
> `Authorization` 请求头的值是原始 API key。不要添加 `Bearer ` 前缀。

#### 保存配置

将 **Otel Metrics Exporter Configuration** 开关保持关闭，然后点击 **Save**。

#### 验证集成

通过网关发送一个请求。然后在 Opik 中打开你项目的 Trace 视图。你会看到来自
`tfy-llm-gateway` 的 Span，包含输入、输出、token 数量、延迟和成本。

### 配置参考

| 配置              | 值                                                                              |
| ----------------- | ------------------------------------------------------------------------------- |
| Traces endpoint   | `<opik-host>/api/v1/private/otel/v1/traces`                                     |
| Metrics endpoint  | 不支持。Opik 仅接收 Trace。                                                     |
| Protocol          | HTTP。Opik 不接受 gRPC。                                                        |
| Encoding          | Proto。Opik 也接受 JSON。                                                       |
| `Authorization`   | 你的 Opik API key，原始值，不带 `Bearer ` 前缀                                  |
| `Comet-Workspace` | 你的 Opik 工作区名称                                                            |
| `projectName`     | 目标 Opik 项目。省略该请求头时，Opik 使用 `Default Project`。                   |

> **注意**
>
> 关于 Opik OTLP 端点及其请求头的更多信息，请参阅 [OpenTelemetry 集成](opentelemetry.md)指南。

### 故障排查

#### Opik 中没有出现 Trace

检查 **Endpoint** 字段是否以 `/v1/traces` 结尾。TrueFoundry 不会为你添加此路径，因此仅填写基础
OTLP 端点会返回错误。同时检查协议是否为 **HTTP Configuration**、编码是否为 **Proto**。

#### 网关报告认证错误

`Authorization` 请求头接收原始 Opik API key。如果你添加了 `Bearer ` 前缀，请将其移除。然后检查
`Comet-Workspace` 请求头是否与你的 Opik 工作区名称完全一致。

#### Trace 落到错误的项目

`projectName` 请求头用于指定项目。当此请求头缺失或为空时，Opik 使用名为 `Default Project` 的项目。添加该请求头，然后发送新请求。

#### 指标没有出现在 Opik 中

这是预期行为。Opik 仅接收 Trace，并会拒绝 OTLP 指标。请将 **Otel Metrics Exporter
Configuration** 开关保持关闭。

## 应用追踪

该网关暴露了 OpenAI 兼容的 API，因此你可以使用 [Opik OpenAI SDK wrapper](openai.md) 将网关调用记录为 Opik 中的 generation。如果你希望将多次 LLM 调用归入一个 Trace，请使用此选项。

### 安装

首先，确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关以下内容的详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs 企业版** 设置
* **配置文件** 和环境变量

### 配置 TrueFoundry

你需要一个 TrueFoundry API key 以及网关的基础 URL。

* **基础 URL**：TrueFoundry SaaS 为 `https://gateway.truefoundry.ai`。对于自托管网关，请从 TrueFoundry playground 的 **Code Snippet** 标签页获取基础 URL。
* **API key**：在 TrueFoundry 平台的 **Access** 部分创建 Personal Access Token 或 Virtual Account Token。请参阅 [生成 TrueFoundry API key](https://www.truefoundry.com/docs/ai-gateway/authentication)。

将你的配置设置为环境变量：

```bash wordWrap
export TRUEFOUNDRY_API_KEY="<your-truefoundry-api-key>"
export TRUEFOUNDRY_BASE_URL="<your-truefoundry-base-url>"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "TRUEFOUNDRY_API_KEY" not in os.environ:
    os.environ["TRUEFOUNDRY_API_KEY"] = getpass.getpass("Enter your TrueFoundry API key: ")

if "TRUEFOUNDRY_BASE_URL" not in os.environ:
    os.environ["TRUEFOUNDRY_BASE_URL"] = input("Enter your TrueFoundry base URL: ")
```

### 简单 LLM 调用

```python wordWrap
import os
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create an OpenAI client with TrueFoundry's base URL
client = OpenAI(
    api_key=os.environ["TRUEFOUNDRY_API_KEY"],
    base_url=os.environ["TRUEFOUNDRY_BASE_URL"]
)

# Wrap the client with Opik tracking
client = track_openai(client, project_name="truefoundry-integration-demo")

# Make a chat completion request
response = client.chat.completions.create(
    model="openai-main/gpt-4o",
    messages=[
        {"role": "system", "content": "You are a knowledgeable AI assistant."},
        {"role": "user", "content": "What is the largest city in France?"}
    ]
)

# Print the assistant's reply
print(response.choices[0].message.content)
```

> **注意**
>
> `model` 的值是 TrueFoundry 模型 ID，格式为 `provider_account/model_name`。请从 TrueFoundry playground 的 **Code
> Snippet** 标签页复制它。完整请求格式请参阅 [TrueFoundry Chat Completions API](https://www.truefoundry.com/docs/ai-gateway/chat-completions-overview)。

### 多步骤 Trace

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 Trace。如果其中某个步骤内部调用了 TrueFoundry，该 LLM 调用将关联到对应的步骤：

```python wordWrap
import os
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

# Create and wrap the OpenAI client with TrueFoundry's base URL
client = OpenAI(
    api_key=os.environ["TRUEFOUNDRY_API_KEY"],
    base_url=os.environ["TRUEFOUNDRY_BASE_URL"]
)
client = track_openai(client)

@track
def generate_response(prompt: str):
    response = client.chat.completions.create(
        model="openai-main/gpt-4o",
        messages=[
            {"role": "system", "content": "You are a knowledgeable AI assistant."},
            {"role": "user", "content": prompt}
        ]
    )
    return response.choices[0].message.content

@track
def refine_response(initial_response: str):
    response = client.chat.completions.create(
        model="openai-main/gpt-4o",
        messages=[
            {"role": "system", "content": "You enhance and polish text responses."},
            {"role": "user", "content": f"Please improve this response: {initial_response}"}
        ]
    )
    return response.choices[0].message.content

@track(project_name="truefoundry-integration-demo")
def generate_and_refine(prompt: str):
    # First LLM call: Generate initial response
    initial = generate_response(prompt)

    # Second LLM call: Refine the response
    refined = refine_response(initial)

    return refined

# Example usage
result = generate_and_refine("Explain quantum computing in simple terms.")
```

该 Trace 将显示具有层级关系的嵌套 LLM 调用。

## TrueFoundry 文档

* [Comet Opik 集成](https://www.truefoundry.com/docs/ai-gateway/comet-opik) — OpenTelemetry 导出的 TrueFoundry 侧内容，含每个字段的截图。
* [AI Gateway 快速开始](https://www.truefoundry.com/docs/ai-gateway/quick-start) — 创建账户、添加模型，并获取基础 URL、API key 和模型 ID。
* [Chat Completions API](https://www.truefoundry.com/docs/ai-gateway/chat-completions-overview) — 适用于所有受支持模型的统一请求格式。
* [认证](https://www.truefoundry.com/docs/ai-gateway/authentication) — Personal Access Token 与 Virtual Account Token。

## 后续步骤

* [记录 Trace](../tracing/advanced/log_traces.md) — 为来自网关的 Trace 添加标签、元数据和反馈分数。
* [评估你的 LLM 应用](../evaluation/overview.md) — 用网关流量构建数据集并对其进行评分。
* [网关集成](../production/gateway-guardrails/gateway.md) — Opik 支持的其他 LLM 网关。

## 后续改进

如果你对改进 TrueFoundry 集成有建议，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。