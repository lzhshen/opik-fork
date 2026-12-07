> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# n8n 的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 n8n 的工作流自动化中，实现端到端的 LLM 可观测性。

[n8n](https://n8n.io) 是一个强大的工作流自动化平台，让你可以通过可视化界面连接各种服务并自动化任务。借助 `n8n-observability` 包，你可以使用 OpenTelemetry 自动追踪工作流执行和节点操作。

> **警告**
>
> 此集成仅适用于**自托管 n8n** 安装。它与 n8n Cloud 不兼容。

![Opik 中的 n8n 追踪](../../_assets/images/78e234b4e222-3857b0415b7a5500d720494299b3de241cd3e94d8d32c0210e5d67ea1f175007.webp)

## 功能特性

* 🔍 **自动追踪**工作流执行与单个节点操作
* 📊 使用官方 Node.js SDK 的**标准 OpenTelemetry** 仪表化
* 🎯 通过 n8n 的 hook 系统实现**零代码配置**
* 🔌 **兼容 OTLP** —— 可与 Opik 的 OpenTelemetry 端点配合使用
* ⚙️ **可配置**的 I/O 捕获、节点过滤等

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=n8n\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=n8n\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 使用 Docker 快速开始

最快的上手方式是使用 Docker Compose：

```bash wordWrap
# Clone and navigate to the example
git clone https://github.com/comet-ml/n8n-observability.git
cd n8n-observability/examples/docker-compose

# Set your Opik API key (get one free at https://www.comet.com/signup)
export OPIK_API_KEY=your_api_key_here

# Build and run
docker-compose up --build
```

打开 [http://localhost:5678](http://localhost:5678)，创建一个工作流，然后在你的 [Opik 仪表盘](https://www.comet.com)中查看 Trace！

## 安装选项

### Docker（推荐）

创建一个自定义 Dockerfile，全局安装 `n8n-observability` 包：

```dockerfile wordWrap
FROM n8nio/n8n:latest

USER root
RUN npm install -g n8n-observability

ENV EXTERNAL_HOOK_FILES=/usr/local/lib/node_modules/n8n-observability/dist/hooks.cjs

USER node
```

然后在 docker-compose.yml 中配置 OTLP 设置：

#### Opik Cloud

```yaml wordWrap
services:
  n8n:
    build: .
    environment:
      OTEL_EXPORTER_OTLP_ENDPOINT: "https://www.comet.com/opik/api/v1/private/otel"
      OTEL_EXPORTER_OTLP_HEADERS: "Authorization=${OPIK_API_KEY},Comet-Workspace=default"
      N8N_OTEL_SERVICE_NAME: "my-n8n"
    volumes:
      - n8n_data:/home/node/.n8n
    ports:
      - "5678:5678"

volumes:
  n8n_data:
```

> **提示**
>
> 要将追踪记录写入特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```yaml wordWrap
> OTEL_EXPORTER_OTLP_HEADERS: "Authorization=${OPIK_API_KEY},Comet-Workspace=default,projectName=my-n8n-project"
> ```

#### 企业版部署

```yaml wordWrap
services:
  n8n:
    build: .
    environment:
      OTEL_EXPORTER_OTLP_ENDPOINT: "https://<comet-deployment-url>/opik/api/v1/private/otel"
      OTEL_EXPORTER_OTLP_HEADERS: "Authorization=${OPIK_API_KEY},Comet-Workspace=default"
      N8N_OTEL_SERVICE_NAME: "my-n8n"
    volumes:
      - n8n_data:/home/node/.n8n
    ports:
      - "5678:5678"

volumes:
  n8n_data:
```

#### 自托管实例

```yaml wordWrap
services:
  n8n:
    build: .
    environment:
      OTEL_EXPORTER_OTLP_ENDPOINT: "http://localhost:5173/api/v1/private/otel"
      OTEL_EXPORTER_OTLP_HEADERS: "projectName=my-n8n-project"
      N8N_OTEL_SERVICE_NAME: "my-n8n"
    volumes:
      - n8n_data:/home/node/.n8n
    ports:
      - "5678:5678"

volumes:
  n8n_data:
```

### 裸机 / npm

如果你直接在本机运行 n8n：

```bash wordWrap
# Install globally
npm install -g n8n-observability
```

然后设置所需的环境变量：

#### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
export N8N_OTEL_SERVICE_NAME=my-n8n
export EXTERNAL_HOOK_FILES=$(npm root -g)/n8n-observability/dist/hooks.cjs

# Start n8n
n8n start
```

#### 企业版部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
export N8N_OTEL_SERVICE_NAME=my-n8n
export EXTERNAL_HOOK_FILES=$(npm root -g)/n8n-observability/dist/hooks.cjs

# Start n8n
n8n start
```

#### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=my-n8n-project'
export N8N_OTEL_SERVICE_NAME=my-n8n
export EXTERNAL_HOOK_FILES=$(npm root -g)/n8n-observability/dist/hooks.cjs

# Start n8n
n8n start
```

## 配置

以下环境变量可用于配置此集成：

| 变量                      | 用途                                   | 默认值 |
| ----------------------------- | ----------------------------------------- | ------- |
| `OTEL_EXPORTER_OTLP_ENDPOINT` | OTLP 导出器端点                    | —       |
| `OTEL_EXPORTER_OTLP_HEADERS`  | OTLP 请求头（例如认证 token）          | —       |
| `N8N_OTEL_SERVICE_NAME`       | 遥测使用的服务名称                | `n8n`   |
| `N8N_OTEL_NODE_INCLUDE`       | 仅追踪列出的节点（逗号分隔） | —       |
| `N8N_OTEL_NODE_EXCLUDE`       | 排除列出的节点（逗号分隔）    | —       |
| `N8N_OTEL_CAPTURE_INPUT`      | 捕获节点输入数据                   | `true`  |
| `N8N_OTEL_CAPTURE_OUTPUT`     | 捕获节点输出数据                  | `true`  |
| `N8N_OTEL_AUTO_INSTRUMENT`    | 启用 HTTP/Express 仪表化       | `false` |
| `N8N_OTEL_METRICS`            | 启用指标采集                 | `false` |
| `N8N_OTEL_DEBUG`              | 启用调试日志                      | `false` |
| `EXTERNAL_HOOK_FILES`         | hooks.cjs 的路径（自动设置）     | —       |

### 节点过滤

你可以使用环境变量过滤要追踪的节点：

```bash wordWrap
# Only trace specific nodes
export N8N_OTEL_NODE_INCLUDE="OpenAI,HTTP Request"

# Exclude noisy nodes
export N8N_OTEL_NODE_EXCLUDE="Wait,Set"

# Disable I/O capture for privacy
export N8N_OTEL_CAPTURE_INPUT=false
export N8N_OTEL_CAPTURE_OUTPUT=false
```

## 追踪内容

### 工作流 Span

每次工作流执行都会创建一个 Span，包含以下属性：

* `n8n.workflow.id` - 工作流 ID
* `n8n.workflow.name` - 工作流名称
* `n8n.span.type` - `"workflow"`

### 节点 Span

每个节点操作都会创建一个 Span，包含：

* `n8n.node.type` - 节点类型（例如 `n8n-nodes-base.httpRequest`）
* `n8n.node.name` - 节点名称
* `n8n.span.type` - `"llm"`、`"prompt"`、`"evaluation"` 或未定义
* `n8n.node.input` - JSON 输入（如果启用了捕获）
* `n8n.node.output` - JSON 输出（如果启用了捕获）
* `gen_ai.system` - AI 提供商（例如 `openai`、`anthropic`）
* `gen_ai.request.model` - 模型名称（例如 `gpt-4`）

## 验证安装

检查包是否已正确安装：

```bash wordWrap
node -e "console.log(require.resolve('n8n-observability/hooks'))"
```

启动时，你应该看到类似以下的日志：

```
[otel-setup] OpenTelemetry initialized: my-n8n (OTLP export enabled, n8n spans only)
[n8n-observability] observability ready and patches applied
```

## 后续改进

如果你希望我们改进此集成，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。

有关 n8n-observability 包特有的问题，请访问 [n8n-observability 仓库](https://github.com/comet-ml/n8n-observability)。