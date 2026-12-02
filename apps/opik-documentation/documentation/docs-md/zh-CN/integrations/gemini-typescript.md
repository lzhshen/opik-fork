> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Google Gemini（TypeScript）的 Opik 可观测性

> 从本文开始，将 Opik 集成到基于 Google Gemini 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

Opik 通过 `opik-gemini` 包与 [Google Generative AI Node.js SDK](https://github.com/googleapis/js-genai)（`@google/genai`）无缝集成，让你可以跟踪、监控并调试 Gemini API 调用。

## 功能特性

* **全面跟踪**：自动跟踪 Gemini API 调用，包括文本生成、对话与多模态交互
* **层级可视化**：以带父子关系的结构化 Trace 查看 Gemini 请求
* **详细元数据捕获**：记录模型名称、提示词、补全内容、Token 用量与自定义元数据
* **错误处理**：捕获并可视化 Gemini API 交互中遇到的错误
* **自定义标签**：添加自定义标签以组织和筛选 Trace
* **流式支持**：完整支持流式响应，可逐 Token 跟踪
* **VertexAI 支持**：同时适用于 Google AI Studio 与 Vertex AI 端点

![Gemini TypeScript 集成](../../_assets/images/7f346d937c68-57c2d96d89397429136725e10c67cb883ed1b6b63c2d12af87c56ccd7e582360.webp)

## 安装

### 方式 1：使用 npm

```bash wordWrap
npm install opik-gemini @google/genai
```

### 方式 2：使用 yarn

```bash wordWrap
yarn add opik-gemini @google/genai
```

### 环境要求

* Node.js ≥ 18
* Google Generative AI SDK（`@google/genai` ≥ 1.0.0）
* Opik SDK（作为依赖自动安装）

**注意**：Google GenAI 官方 SDK 包为 `@google/genai`（而非 `@google/generative-ai`）。这是 Google Deepmind 面向 Gemini Developer API 与 Vertex AI 的统一 SDK。

## 基本用法

### 与 Google Generative AI 客户端配合使用

要跟踪 Gemini API 调用，需要用 `trackGemini` 函数包装你的 Gemini 客户端实例：

```typescript wordWrap
import { GoogleGenAI } from "@google/genai";
import { trackGemini } from "opik-gemini";

// Initialize the original Gemini client
const genAI = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
});

// Wrap the client with Opik tracking
const trackedGenAI = trackGemini(genAI);

// Generate content
const response = await trackedGenAI.models.generateContent({
  model: "gemini-2.0-flash-001",
  contents: "Hello, how can you help me today?",
});

console.log(response.text);

// Ensure all traces are sent before your app terminates
await trackedGenAI.flush();
```

### 与流式响应配合使用

该集成完整支持 Gemini 的流式响应：

```typescript wordWrap
import { GoogleGenAI } from "@google/genai";
import { trackGemini } from "opik-gemini";

const genAI = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
const trackedGenAI = trackGemini(genAI);

async function streamingExample() {
  // Create a streaming generation
  const response = await trackedGenAI.models.generateContentStream({
    model: "gemini-2.0-flash-001",
    contents: "Write a short story about AI observability",
  });

  // Process the stream
  let streamedContent = "";
  for await (const chunk of response) {
    const chunkText = chunk.text;
    if (chunkText) {
      process.stdout.write(chunkText);
      streamedContent += chunkText;
    }
  }

  console.log("\nStreaming complete!");

  // Don't forget to flush when done
  await trackedGenAI.flush();
}

streamingExample();
```

## 高级配置

`trackGemini` 函数接受可选的配置对象，用于自定义集成行为：

```typescript wordWrap
import { GoogleGenAI } from "@google/genai";
import { trackGemini } from "opik-gemini";
import { Opik } from "opik";

// Optional: Create a custom Opik client
const customOpikClient = new Opik({
  apiKey: "YOUR_OPIK_API_KEY", // If not using environment variables
  projectName: "gemini-integration-project",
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

const genAI = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
});

// Configure the tracked client with options
const trackedGenAI = trackGemini(genAI, {
  // Optional array of tags to apply to all traces
  traceMetadata: {
    tags: ["gemini", "production", "user-query"],

    // Optional metadata to include with all traces
    environment: "production",
    version: "1.2.3",
    component: "story-generator",
  },

  // Optional custom name for the generation/trace
  generationName: "StoryGenerationService",

  // Optional pre-configured Opik client
  // If not provided, a singleton instance will be used
  client: customOpikClient,

  // Optional parent trace for hierarchical relationships
  parent: existingOpikTrace,
});

// Use the tracked client with your configured options
const response = await trackedGenAI.models.generateContent({
  model: "gemini-2.0-flash-001",
  contents: "Generate a creative story",
});

console.log(response.text);

// Close the existing trace
existingOpikTrace.end();

// Flush before your application exits
await trackedGenAI.flush();
```

## 与 VertexAI 配合使用

该集成同样支持 Google 的 VertexAI 平台。只需为 VertexAI 配置 Gemini 客户端，然后用 `trackGemini` 包装即可：

```typescript wordWrap
import { GoogleGenAI } from "@google/genai";
import { trackGemini } from "opik-gemini";

// Configure for VertexAI
const genAI = new GoogleGenAI({
  vertexai: true,
  project: "your-project-id",
  location: "us-central1",
});

const trackedGenAI = trackGemini(genAI);

const response = await trackedGenAI.models.generateContent({
  model: "gemini-2.0-flash-001",
  contents: "Write a short story about AI observability",
});

console.log(response.text);

// Flush before your application exits
await trackedGenAI.flush();
```

## 对话会话

跟踪与 Gemini 的多轮对话：

```typescript wordWrap
import { GoogleGenAI } from "@google/genai";
import { trackGemini } from "opik-gemini";

const genAI = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
const trackedGenAI = trackGemini(genAI);

async function chatExample() {
  // Multi-turn conversation using generateContent with history
  const response = await trackedGenAI.models.generateContent({
    model: "gemini-2.0-flash-001",
    contents: [
      {
        role: "user",
        parts: [{ text: "Hello, I want to learn about AI observability." }],
      },
      {
        role: "model",
        parts: [
          {
            text: "Great! AI observability helps track and debug LLM applications.",
          },
        ],
      },
      {
        role: "user",
        parts: [{ text: "What are the key benefits of using Opik?" }],
      },
    ],
  });

  console.log(response.text);

  await trackedGenAI.flush();
}

chatExample();
```

## 故障排查

**Trace 缺失**：确认你的 Gemini 与 Opik API 密钥正确，并且在应用退出前调用了 `await trackedGenAI.flush()`。

**数据不完整**：对于流式响应，请确保在结束应用前消费完整个流。

**层级 Trace**：如需建立正确的父子关系，请在希望 Gemini 调用成为其他 Trace 子节点时，使用配置中的 `parent` 选项。

**性能影响**：Opik 集成对 Gemini API 调用带来的额外开销极小。

**VertexAI 认证**：使用 VertexAI 时，请确保已正确配置 Google Cloud 项目凭据。