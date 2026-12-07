> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenAI（TypeScript）的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 OpenAI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

Opik 通过 `opik-openai` 包与官方 [OpenAI Node.js SDK](https://github.com/openai/openai-node) 提供无缝集成，让你能够跟踪、监控和调试 OpenAI API 调用。

## 功能特性

* **全面跟踪**：自动跟踪 OpenAI API 调用，包括对话补全、embedding、图像等
* **层级可视化**：以具有父子关系的结构化 Trace 查看你的 OpenAI 请求
* **详细元数据捕获**：记录模型名、提示词、补全内容、token 用量和自定义元数据
* **错误处理**：捕获并可视化 OpenAI API 交互中遇到的错误
* **自定义标签**：添加自定义标签以组织和筛选你的 Trace
* **流式支持**：完整支持流式响应，可逐 token 跟踪

## 安装

### 方式 1：使用 npm

```bash wordWrap
npm install opik-openai openai
```

### 方式 2：使用 yarn

```bash wordWrap
yarn add opik-openai openai
```

### 环境要求

* Node.js ≥ 18
* OpenAI SDK（`openai` ≥ 6.0.1）
* Opik SDK（`opik` peer 依赖）

## 基本用法

### 与 OpenAI 客户端配合使用

要跟踪你的 OpenAI API 调用，需要用 `trackOpenAI` 函数包装你的 OpenAI 客户端实例：

```typescript wordWrap
import OpenAI from "openai";
import { trackOpenAI } from "opik-openai";

// Initialize the original OpenAI client
const openai = new OpenAI({
  apiKey: process.env.OPENAI_API_KEY,
});

// Wrap the client with Opik tracking
const trackedOpenAI = trackOpenAI(openai);

// Use the tracked client just like the original
const completion = await trackedOpenAI.chat.completions.create({
  model: "gpt-5",
  messages: [{ role: "user", content: "Hello, how can you help me today?" }],
});

console.log(completion.choices[0].message.content);

// Ensure all traces are sent before your app terminates
await trackedOpenAI.flush();
```

### 与流式响应配合使用

该集成完整支持 OpenAI 的流式响应：

```typescript wordWrap
import OpenAI from "openai";
import { trackOpenAI } from "opik-openai";

const openai = new OpenAI({ apiKey: process.env.OPENAI_API_KEY });
const trackedOpenAI = trackOpenAI(openai);

async function streamingExample() {
  // Create a streaming chat completion
  const stream = await trackedOpenAI.chat.completions.create({
    model: "gpt-5-nano",
    messages: [{ role: "user", content: "What is streaming?" }],
    stream: true,
    // Include usage in the stream
    stream_options: {
      include_usage: true,
    },
  });

  // Process the stream
  let streamedContent = "";
  for await (const chunk of stream) {
    const content = chunk.choices[0]?.delta?.content || "";
    process.stdout.write(content);
    streamedContent += content;
  }

  console.log("\nStreaming complete!");

  // Don't forget to flush when done
  await trackedOpenAI.flush();
}

streamingExample();
```

### 与 Decisions API 配合使用

对 OpenAI [Decisions API](https://developers.openai.com/api/docs/guides/decisions)（`openai` ≥ 7.30.0）的调用同样会被跟踪。Opik 会将 `input` 和 `questions` 记录为 Span 输入，将返回的 `answers` 记录为 Span 输出，并记录 token 用量。

```typescript
const decision = await trackedOpenAI.decisions.create({
  model: "gpt-6-luna",
  input: "I was charged twice for my subscription this month!",
  questions: [
    {
      name: "is_complaint",
      type: "predicate",
      instructions: "Is the customer complaining?",
    },
  ],
});

await trackedOpenAI.flush();
```

## 高级配置

`trackOpenAI` 函数接受一个可选配置对象，用于自定义该集成：

```typescript wordWrap
import OpenAI from "openai";
import { trackOpenAI } from "opik-openai";
import { Opik } from "opik";

// Optional: Create a custom Opik client
const customOpikClient = new Opik({
  apiKey: "YOUR_OPIK_API_KEY", // If not using environment variables
  projectName: "openai-integration-project",
});

const existingOpikTrace = customOpikClient.trace({
  name: `Trace`,
  input: {
    prompt: `Hello, world!`,
  },
  output: {
    response: `Hello, world!`,
  },
});

const openai = new OpenAI({
  apiKey: process.env.OPENAI_API_KEY,
});

// Configure the tracked client with options
const trackedOpenAI = trackOpenAI(openai, {
  // Optional array of tags to apply to all traces
  traceMetadata: {
    tags: ["openai", "production", "user-query"],

    // Optional metadata to include with all traces
    environment: "production",
    version: "1.2.3",
    component: "recommendation-engine",
  },

  // Optional custom name for the generation/trace
  generationName: "ProductRecommendationService",

  // Optional pre-configured Opik client
  // If not provided, a singleton instance will be used
  client: customOpikClient,

  // Optional parent trace for hierarchical relationships
  parent: existingOpikTrace,
});

// Use the tracked client with your configured options
const response = await trackedOpenAI.embeddings.create({
  model: "text-embedding-ada-002",
  input: "This is a sample text for embeddings",
});

// Close the existing trace
existingOpikTrace.end();

// Flush before your application exits
await trackedOpenAI.flush();
```

## 故障排查

**Trace 缺失**：请确认你的 OpenAI 与 Opik API Key 正确，并且在应用退出前调用了 `await trackedOpenAI.flush()`。

**数据不完整**：对于流式响应，请确保在结束应用前消费完整个流。

**层级 Trace**：要创建正确的父子关系，当你希望 OpenAI 调用成为另一个 Trace 的子项时，请使用配置中的 `parent` 选项。

**性能影响**：Opik 集成给你的 OpenAI API 调用带来的额外开销极小。