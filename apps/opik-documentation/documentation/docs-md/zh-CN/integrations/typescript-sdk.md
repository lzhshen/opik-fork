> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik TypeScript SDK

Opik TypeScript SDK 提供了强大且易用的接口，用于追踪、监控和调试你的 JavaScript 与 TypeScript 应用。它为 LLM 应用、智能体工作流和 AI 驱动的系统提供全面的可观测性。

## 集成

Opik 与流行的 JavaScript/TypeScript 框架和库提供无缝集成：

**框架：**

* **[Agno](agno.md)** - 追踪并监控你的 Agno AI 智能体应用
* **[BeeAI](beeai.md)** - 追踪并监控你的 BeeAI 智能体应用
* **[LangChain](langchainjs.md)** - 追踪并监控你的 LangChain 应用，包括链、智能体、工具和检索器
* **[Mastra](mastra.md)** - 追踪并监控你的 Mastra AI 应用
* **[Vercel AI SDK](vercel-ai-sdk.md)** - 将 Opik 与 Vercel AI SDK 集成，以监控 AI 驱动的应用

**模型提供商：**

* **[Cloudflare Workers AI](cloudflare-workers-ai.md)** - 追踪并监控你的 Cloudflare Workers AI 应用
* **[Gemini](gemini-typescript.md)** - 追踪并监控使用 Google Generative AI Node.js SDK 的应用
* **[OpenAI](openai-typescript.md)** - 追踪并监控使用官方 OpenAI Node.js SDK 的应用

有关 TypeScript/JavaScript 集成及其他语言集成的完整列表，请参见[集成概览](overview.md)。

## 安装

### 选项 1：使用 Opik TS（推荐）

最快的入门方式是使用 [Opik TS](../reference/typescript-sdk/opik-ts.md)，这是一个交互式 CLI 工具，会自动在你的项目中设置 Opik：

```bash wordWrap
npx opik-ts configure
```

该 CLI 会：

* 检测你的项目设置
* 安装 Opik SDK 和集成包
* 配置环境变量
* 为你的 LLM 集成设置 Opik 客户端

### 选项 2：手动安装

你也可以使用你喜欢的包管理器手动安装 `opik` 包：

```bash wordWrap
npm install opik
```

## Opik 配置

你可以使用环境变量配置 Opik 客户端。

```bash wordWrap
export OPIK_API_KEY="your-api-key"

# If running on Opik Cloud
export OPIK_URL_OVERRIDE="https://www.comet.com/opik/api"

# If running locally
export OPIK_URL_OVERRIDE="http://localhost:5173/api"

export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```

或者你可以将配置传递给 Opik 客户端构造函数。

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({
  apiKey: "<your-api-key>",
  apiUrl: "https://www.comet.com/opik/api",
  projectName: "<your-project-name>",
  workspaceName: "<your-workspace-name>",
});
```

## 使用

> **提示**
>
> 你可以在这里找到完整的 TypeScript 参考文档
> [此处](https://www.jsdocs.io/package/opik)。

```typescript wordWrap
import { Opik } from "opik";

// Create a new Opik client with your configuration
const client = new Opik();

// Log 10 traces
for (let i = 0; i < 10; i++) {
  const someTrace = client.trace({
    name: `Trace ${i}`,
    input: {
      prompt: `Hello, world! ${i}`,
    },
    output: {
      response: `Hello, world! ${i}`,
    },
  });

  // For each trace, log 10 spans
  for (let j = 0; j < 10; j++) {
    const someSpan = someTrace.span({
      name: `Span ${i}-${j}`,
      type: "llm",
      input: {
        prompt: `Hello, world! ${i}:${j}`,
      },
      output: {
        response: `Hello, world! ${i}:${j}`,
      },
    });

    // Some LLM work
    await new Promise((resolve) => setTimeout(resolve, 100));

    // Mark the span as ended
    someSpan.end();
  }

  // Mark the trace as ended
  someTrace.end();
}

// Flush the client to send all traces and spans
await client.flush();
```