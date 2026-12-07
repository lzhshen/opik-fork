> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 VoltAgent 可观测性

> 从这里开始，把 Opik 集成到你基于 VoltAgent 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

VoltAgent 是一个智能体框架，旨在简化 AI 智能体的创建与管理，内置对工具使用、记忆管理和多智能体协作的支持。它提供了灵活的架构，用于构建可用于生产环境的 AI 智能体系统。

VoltAgent 的主要优势在于其模块化设计，使开发者能够轻松创建、定制和部署具备全面工具集成与记忆能力的 AI 智能体。

## 入门

要在 Opik 中使用 VoltAgent 集成，你需要安装 VoltAgent 以及所需的 OpenTelemetry 包：

```bash wordWrap
npm install @voltagent/core @opentelemetry/api @opentelemetry/sdk-trace @opentelemetry/exporter-trace-otlp-http
```

## 环境配置

根据你的 Opik 部署方式配置环境变量：

### Opik Cloud

如果你使用的是 Opik Cloud，需要设置以下
环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你想将数据记录到其他工作区，也可以把 `Comet-Workspace`
> 参数修改为不同的值。

### Enterprise 部署

如果你使用的是 Opik 的 Enterprise 部署，需要设置以下
环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，你可以在
> `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你想将数据记录到其他工作区，也可以把 `Comet-Workspace`
> 参数修改为不同的值。

### 自托管实例

如果你自托管 Opik，需要设置以下环境
变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 要将 Trace 记录到特定项目，你可以在 `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

## 在 VoltAgent 中使用 Opik

为 VoltAgent 设置 OpenTelemetry 插桩：

```typescript wordWrap
import { trace, SpanStatusCode } from "@opentelemetry/api";
import { NodeTracerProvider } from "@opentelemetry/sdk-trace-node";
import { BatchSpanProcessor } from "@opentelemetry/sdk-trace-base";
import { OTLPTraceExporter } from "@opentelemetry/exporter-trace-otlp-http";

// Configure the OTLP exporter
const otlpExporter = new OTLPTraceExporter();

// Set up the tracer provider
const provider = new NodeTracerProvider();
provider.addSpanProcessor(new BatchSpanProcessor(otlpExporter));
provider.register();

// Your VoltAgent code will now automatically send traces to Opik
import { Agent } from "@voltagent/core";

const agent = new Agent();
// ... agent configuration
```

## 进一步改进

如果你对改进 VoltAgent 集成有任何问题或建议，请在我们的 GitHub 仓库中[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。