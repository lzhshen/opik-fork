> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 Vercel AI SDK 可观测性

> 从这里开始，把 Opik 集成到你基于 Vercel AI SDK 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

## 设置

AI SDK 通过 OpenTelemetry 支持 Trace。借助 `OpikExporter`，你可以将这些 Trace 收集到 Opik 中。
遥测目前仍处于实验阶段（[文档](https://sdk.vercel.ai/docs/ai-sdk-core/telemetry#enabling-telemetry)），你可以在每个需要追踪的请求上设置 `experimental_telemetry` 来启用它。

```ts wordWrap
const result = await generateText({
  model: openai("gpt-4o"),
  prompt: "Tell a joke",
  experimental_telemetry: { isEnabled: true },
});
```

要在 Opik 中收集 Trace，需要把 `OpikExporter` 添加到你的应用中，首先需要设置环境变量

用途：
将 `OpikExporter` 用作 AI SDK 遥测的 OTEL Trace 导出器。

适用场景：
你正在使用 `generateText`/`streamText` 并搭配 `experimental_telemetry`。

必填字段：

* `OPIK_API_KEY`

可选字段：

* `OPIK_WORKSPACE`（Cloud/Enterprise 默认为 `default`；可覆盖）
* `OPIK_PROJECT_NAME`（默认为 "Default Project"；可覆盖）
* `OPIK_URL_OVERRIDE`（非默认部署 URL 时必填）
* `OPIK_LOG_LEVEL`

部署端点示例：

* Opik Cloud：`OPIK_URL_OVERRIDE=https://www.comet.com/opik/api`
* Enterprise：`OPIK_URL_OVERRIDE=https://<comet-deployment-url>/opik/api`
* 自托管：`OPIK_URL_OVERRIDE=http://localhost:5173/api`

**`.env`**

```bash filename=".env" wordWrap
OPIK_API_KEY="<opik-api-key>"
OPIK_URL_OVERRIDE=https://www.comet.com/opik/api # in case you are using the Cloud version
OPIK_PROJECT_NAME="<custom-project-name>"
OPIK_WORKSPACE="<your-workspace>"
OPENAI_API_KEY="<openai-api-key>" # in case you are using an OpenAI model
```

```ts wordWrap
import { OpikExporter } from "opik-vercel";

new OpikExporter();
```

现在需要通过 OpenTelemetry SDK 注册这个导出器。

### Next.js

Next.js 在框架层面支持 OpenTelemetry 插桩。更多信息请参阅 [Next.js OpenTelemetry 指南](https://nextjs.org/docs/app/building-your-application/optimizing/open-telemetry)。

安装依赖：

```bash wordWrap
npm install opik-vercel @vercel/otel @opentelemetry/api-logs @opentelemetry/instrumentation @opentelemetry/sdk-logs
```

将 `OpikExporter` 添加到你的插桩文件：

**`instrumentation.ts`**

```ts filename="instrumentation.ts" wordWrap
import { registerOTel } from "@vercel/otel";
import { OpikExporter } from "opik-vercel";

export function register() {
  registerOTel({
    serviceName: "opik-vercel-ai-nextjs-example",
    traceExporter: new OpikExporter(),
  });
}
```

### Node.js

安装依赖：

```bash wordWrap
npm install opik-vercel ai @ai-sdk/openai @opentelemetry/sdk-node @opentelemetry/auto-instrumentations-node
```

```ts wordWrap
import { openai } from "@ai-sdk/openai";
import { generateText } from "ai";
import { NodeSDK } from "@opentelemetry/sdk-node";
import { getNodeAutoInstrumentations } from "@opentelemetry/auto-instrumentations-node";
import { OpikExporter } from "opik-vercel";

const sdk = new NodeSDK({
  traceExporter: new OpikExporter(),
  instrumentations: [getNodeAutoInstrumentations()],
});

sdk.start();

async function main() {
  const result = await generateText({
    model: openai("gpt-4o"),
    maxTokens: 50,
    prompt: "What is love?",
    experimental_telemetry: OpikExporter.getSettings({
      name: "opik-nodejs-example",
    }),
  });

  console.log(result.text);

  await sdk.shutdown(); // Flushes the trace to Opik
}

main().catch(console.error);
```

完成！所有包含 AI SDK Span 的 Trace 都会自动被 Opik 捕获。

## AI SDK 版本与 Vercel eve

`OpikExporter` 支持所有当前 AI SDK 版本 —— **v4、v5、v6 和 v7** ——
无需额外配置。它还支持 **Vercel eve**，这是基于 AI SDK v7 构建的智能体框架，
会将每次运行捕获为嵌套的 LLM 与工具 Span。上面展示的设置即全部所需，升级后你的代码也能继续工作。

### 多轮 eve 对话

运行 Vercel eve 时，多轮对话会自动归组到单个 Opik
线程中，因此每一轮都会集中显示 —— 你无需自行设置
`threadId`。

### 缓存 Token 用量

如果你的模型报告提示词缓存，缓存 Token 会与常规的输入和输出 Token
一同被跟踪，从而使 Token 与成本指标保持准确。

## 配置

### 自定义标签与元数据

你可以为 `OpikExporter` 生成的所有 Trace 添加自定义标签和元数据：

```ts wordWrap
const exporter = new OpikExporter({
  // Optional: add custom tags to all traces
  tags: ["production", "gpt-4o"],
  // Optional: add custom metadata to all traces
  metadata: {
    environment: "production",
    version: "1.0.0",
    team: "ai-team",
  },
  // Optional: associate traces with a conversation thread
  threadId: "conversation-123",
});
```

标签可用于筛选和归组 Trace，而元数据则提供额外的上下文，便于调试和分析。`threadId` 参数可用于跟踪多轮对话或对相关的 AI 交互进行归组。

### 传入自定义 Trace 名称

```ts wordWrap
const result = await generateText({
  model: openai("gpt-4o"),
  prompt: "Tell a joke",
  experimental_telemetry: OpikExporter.getSettings({
    name: "custom-trace-name",
  }),
});
```

### 线程 ID 支持

你可以通过设置 `threadId` 参数将 Trace 关联到对话线程。这对于跟踪多轮对话或对相关的 AI 交互进行归组很有用。

通过遥测元数据为每个请求设置 `threadId`（这会覆盖导出器级别的 `threadId`）：

```ts wordWrap
const result = await generateText({
  model: openai("gpt-4o"),
  prompt: "Continue the conversation",
  experimental_telemetry: OpikExporter.getSettings({
    name: "chat-message",
    metadata: {
      threadId: "conversation-456",
    },
  }),
});
```

## 调试

使用日志级别查看导出器更详细的日志。

**`.env`**

```bash filename=".env" wordWrap
OPIK_LOG_LEVEL=DEBUG
```

## 验证

1. 启用 `experimental_telemetry` 运行一次 AI SDK 请求。
2. 确认 `OpikExporter` 初始化时没有鉴权错误。
3. 在目标 Opik 工作区/项目中检查 Trace。

## 参考资料

* [Vercel AI SDK 遥测](https://sdk.vercel.ai/docs/ai-sdk-core/telemetry)
* [Next.js OpenTelemetry 指南](https://nextjs.org/docs/app/building-your-application/optimizing/open-telemetry)
* [Opik Vercel 导出器包](https://www.npmjs.com/package/opik-vercel)