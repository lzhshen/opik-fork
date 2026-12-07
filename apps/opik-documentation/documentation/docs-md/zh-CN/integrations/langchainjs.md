> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 LangChain（JavaScript）

> 从这里开始将 Opik 集成到基于 LangChain 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

Opik 通过 `opik-langchain` 包与 [LangChain](https://js.langchain.com/) 无缝集成，让你可以追踪、监控并调试 LangChain 应用。

## 主要特性

* **全面的追踪**：自动追踪 LLM 调用、链、工具、检索器和智能体
* **层级可视化**：以带有父子关系的结构化 Trace 查看 LangChain 执行过程
* **详细的元数据捕获**：记录模型名称、提示词、补全内容、用量统计和自定义元数据
* **错误处理**：捕获并可视化 LangChain 执行过程中每一步的错误
* **自定义标签**：添加自定义标签以组织和筛选你的 Trace

## 安装

### 方式 1：使用 npm

```bash wordWrap
npm install opik-langchain
```

### 方式 2：使用 yarn

```bash wordWrap
yarn add opik-langchain
```

### 环境要求

* Node.js ≥ 18
* LangChain（`@langchain/core` ≥ 0.3.78）
* Opik SDK（`opik` peer 依赖）

## 基础用法

### 用于 LLM 调用

在 LangChain 中有两种方式添加 OpikCallbackHandler：在构造时添加和在执行时添加。以下展示两种方式的用法：

```typescript wordWrap
import { OpikCallbackHandler } from "opik-langchain";
import { ChatOpenAI } from "@langchain/openai";

// Create the Opik callback handler
const opikHandler = new OpikCallbackHandler();

// Option 1: Add the handler at model initialization time
const llm = new ChatOpenAI({
  callbacks: [opikHandler], // Will be used for all calls to this model
});

// Run LLM
const response = await llm.invoke("Hello, how can you help me today?");

// Option 2: Add the handler at invocation time (or both)
const llmWithoutHandler = new ChatOpenAI();
const response2 = await llmWithoutHandler.invoke("What's the weather like today?", {
  callbacks: [opikHandler], // Will be used just for this specific call
});

// You can also combine both approaches
const anotherResponse = await llm.invoke("Tell me a joke", {
  callbacks: [opikHandler], // Will use both the constructor handler and this one
});

// Ensure all traces are sent before your app terminates
await opikHandler.flushAsync();
```

### 为所有组件统一配置

你也可以将 handler 设置为应用内所有 LangChain 组件共用：

```typescript wordWrap
import { OpikCallbackHandler } from "opik-langchain";
import { ChatOpenAI } from "@langchain/openai";
import { PromptTemplate } from "@langchain/core/prompts";
import { LLMChain } from "langchain/chains";
import { setGlobalCallbacks } from "@langchain/core/callbacks/manager";

// Create the Opik callback handler
const opikHandler = new OpikCallbackHandler({
  tags: ["global"],
  projectName: "langchain-app",
});

// Set as global handler (will be used for all LangChain components)
setGlobalCallbacks([opikHandler]);

// These components will now automatically use the global handler
const llm = new ChatOpenAI();
const template = PromptTemplate.fromTemplate("Answer this question: {question}");
const chain = new LLMChain({ llm, prompt: template });

// Global handlers are used automatically
const result = await chain.call({ question: "What is 2+2?" });

// Flush before your app exits
await opikHandler.flushAsync();
```

## 高级配置

`OpikCallbackHandler` 构造函数接受多个选项来自定义集成行为：

```typescript wordWrap
const opikHandler = new OpikCallbackHandler({
  // Optional array of tags to apply to all traces
  tags: ["langchain", "production", "user-query"],

  // Optional metadata to include with all traces
  metadata: {
    environment: "production",
    version: "1.0.0",
  },

  // Optional project name for Opik
  projectName: "my-langchain-project",

  // Optional pre-configured Opik client
  // If not provided, a new client will be created automatically
  client: customOpikClient,
});
```

## 故障排查

**Trace 缺失**：请确保在组件构造函数和每次 invoke 调用中都提供了 `OpikCallbackHandler`。

**层级不完整**：为了获得正确的父子关系，请在整个应用中始终使用同一个 handler 实例。

**性能影响**：Opik 集成给 LangChain 应用带来的额外开销极小。