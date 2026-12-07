> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 BeeAI（TypeScript）可观测性

> 从这里开始，将 Opik 集成到基于 BeeAI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试和优化。

[BeeAI](https://beeai.dev/) 是一个智能体框架，旨在简化 AI 智能体的开发，注重简洁性和性能。它提供了简洁的 API 用于构建智能体，内置对工具使用、对话管理的支持，并具备可扩展的架构。

BeeAI 的主要优势在于其轻量设计，无需不必要的复杂性即可轻松创建和部署 AI 智能体，同时保持适用于生产环境的强大能力。

![BeeAI TypeScript 跟踪](../../_assets/images/83c7ca36f0f6-053fbef66a334831227e178ebd209fef0caf23fc6f4e1bd5e5247d81ae560e7e.webp)

## 快速开始

要在 Opik 中使用 BeeAI 集成，你需要安装 BeeAI 以及所需的 OpenTelemetry 包。

### 安装

#### 方式 1：使用 npm

```bash wordWrap
npm install beeai-framework@0.1.13 @ai-sdk/openai @arizeai/openinference-instrumentation-beeai @opentelemetry/sdk-node dotenv
```

#### 方式 2：使用 yarn

```bash wordWrap
yarn add beeai-framework@0.1.13 @ai-sdk/openai @arizeai/openinference-instrumentation-beeai @opentelemetry/sdk-node dotenv
```

> **信息**
>
> **版本兼容性**：BeeAI 插桩目前支持 `beeai-framework` 0.1.13 版本。使用更新版本可能导致兼容性问题。

### 要求

* Node.js ≥ 18
* BeeAI Framework（`beeai-framework`）
* BeeAI 的 OpenInference 插桩（`@arizeai/openinference-instrumentation-beeai`）
* Node.js 的 OpenTelemetry SDK（`@opentelemetry/sdk-node`）

## 环境配置

根据你的 Opik 部署方式配置环境变量：

用途：
通过 OTLP 将 BeeAI 的 OpenInference Span 路由到 Opik。没有破坏性变更：现有的 BeeAI 配置继续可用；仅在需要将 Trace 发送到 Opik 时才需要这些设置。

适用场景：
使用 `@arizeai/openinference-instrumentation-beeai` 运行 BeeAI（TypeScript）。

必填字段：

* `OTEL_EXPORTER_OTLP_ENDPOINT`
* `OTEL_EXPORTER_OTLP_HEADERS`（Cloud/Enterprise 需要 `Authorization`、`Comet-Workspace`）

可选字段：

* `OTEL_EXPORTER_OTLP_HEADERS` 中的 `projectName`（推荐）
* 用于采样/资源标签的其他 OpenTelemetry 环境变量

最小有效输入：

* 适用于你部署模式的 endpoint
* 匹配的认证与路由 headers

### Opik Cloud

```bash wordWrap
# Your LLM API key
export OPENAI_API_KEY="your-openai-api-key"

# Opik configuration
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### Enterprise 部署

```bash wordWrap
# Your LLM API key
export OPENAI_API_KEY="your-openai-api-key"

# Opik configuration
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果希望将数据记录到其他工作区，也可以将 `Comet-Workspace`
> 参数改为其他值。

### 自托管实例

```bash wordWrap
# Your LLM API key
export OPENAI_API_KEY="your-openai-api-key"

# Opik configuration
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

## 在 BeeAI 中使用 Opik

为 BeeAI 配置 OpenTelemetry 插桩：

```typescript wordWrap
import "dotenv/config";
import { NodeSDK } from "@opentelemetry/sdk-node";
import { OTLPTraceExporter } from "@opentelemetry/exporter-trace-otlp-http";
import { BeeAIInstrumentation } from "@arizeai/openinference-instrumentation-beeai";
import * as beeaiFramework from "beeai-framework";

// Initialize BeeAI Instrumentation
const beeAIInstrumentation = new BeeAIInstrumentation();

// Configure and start the OpenTelemetry SDK
const sdk = new NodeSDK({
  traceExporter: new OTLPTraceExporter(),
  instrumentations: [beeAIInstrumentation],
});
sdk.start();

// Manually patch BeeAI framework (required for trace collection)
beeAIInstrumentation.manuallyInstrument(beeaiFramework);

// Now you can use BeeAI as normal
import { ReActAgent } from "beeai-framework/agents/react";
import { OpenAIChatModel } from "beeai-framework/adapters/openai/backend/chat";
import { WikipediaTool } from "beeai-framework/tools/search/wikipedia";
import { OpenMeteoTool } from "beeai-framework/tools/weather/openmeteo";
import { TokenMemory } from "beeai-framework/memory";

// Initialize the OpenAI language model
const llm = new OpenAIChatModel("gpt-5-nano", {
  temperature: 0.7,
});

// Create tools for the agent
const tools = [
  new WikipediaTool(),
  new OpenMeteoTool(),
];

// Create a ReAct agent with memory
const agent = new ReActAgent({
  llm,
  tools,
  memory: new TokenMemory({ llm }),
});

// Run the agent
async function main() {
  const response = await agent.run({
    prompt: "I'm planning a trip to Barcelona, Spain. Can you research key attractions and landmarks I should visit, and also tell me what the current weather conditions are like there?",
    execution: {
      maxRetriesPerStep: 3,
      totalMaxRetries: 10,
      maxIterations: 5,
    },
  });
  
  console.log("Agent Response:", response.result.text);
  return response;
}

// Run the example
main();
```

## 验证

1. 启动应用并运行一次智能体请求。
2. 确认 OTLP 导出成功。
3. 在 Opik 中于预期的工作区/项目下验证该 Trace。

## 参考资料

* [BeeAI framework](https://beeai.dev/)
* [BeeAI 的 OpenInference 插桩](https://www.npmjs.com/package/@arizeai/openinference-instrumentation-beeai)
* [OpenTelemetry JS OTLP exporter](https://opentelemetry.io/docs/languages/js/exporters/)
* [Opik OpenTelemetry 概览](opentelemetry.md)

## 进一步改进

如果你对改进 BeeAI 集成有任何问题或建议，请在我们的 GitHub 仓库中[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。