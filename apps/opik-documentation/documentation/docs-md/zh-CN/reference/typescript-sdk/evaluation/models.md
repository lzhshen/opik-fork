> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 模型

> **注意**
>
> 在 Opik 2.0 中，实验的作用域为项目。在评估中使用模型时，请于 `evaluate()` 调用中指定 `projectName`，以便结果关联到正确的项目。

TypeScript SDK 通过与 Vercel AI SDK 的直接集成提供灵活的模型配置。你可以使用来自多个提供商的模型，接口简洁统一。

## 概述

TypeScript SDK 支持三种为评估和提示词生成配置模型的方式：

1. **模型 ID 字符串** - 简单的字符串标识符（例如 `"gpt-5-nano"`、`"claude-sonnet-4-6"`）
2. **LanguageModel 实例** - 已预先配置、带自定义设置的 Vercel AI SDK 模型
3. **OpikBaseModel 实现** - 为不支持的提供商提供的自定义模型集成

## 快速开始

### 使用模型 ID 字符串

最简单的方式是直接传入模型 ID 字符串：

```typescript wordWrap
import { evaluatePrompt } from "opik";
import { Hallucination } from "opik";

// OpenAI model
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  projectName: "my-project",
});

// Anthropic model
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "claude-sonnet-4-6",
  projectName: "my-project",
});

// Google Gemini model
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gemini-2.0-flash",
  projectName: "my-project",
});

// Use in metrics
const metric = new Hallucination({ model: "gpt-5-nano" });
```

### 使用 LanguageModel 实例

对于进阶场景，可使用 Vercel AI SDK 的 LanguageModel 实例：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { evaluatePrompt } from "opik";

// Create a LanguageModel instance
const customModel = openai("gpt-5-nano");

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: customModel,
  projectName: "my-project",
});
```

## 生成参数

### 指标参数

所有 LLM 作为评审的指标都支持在构造函数中直接传入这些生成参数：

```typescript wordWrap
import { Hallucination } from "opik";

const metric = new Hallucination({
  model: "gpt-5-nano",
  temperature: 0.3, // Control randomness (0.0-2.0)
  seed: 42, // For reproducible outputs
  maxTokens: 1000, // Maximum response length
});

// Use in evaluation
const score = await metric.score({
  input: "What is the capital of France?",
  output: "The capital of France is Paris.",
  context: ["France is a country in Western Europe."],
});
```

如需更高级的生成参数，请使用 `modelSettings`：

```typescript wordWrap
import { Hallucination } from "opik";

const metric = new Hallucination({
  model: "gpt-5-nano",
  temperature: 0.5,
  modelSettings: {
    topP: 0.9, // Nucleus sampling
    topK: 50, // Top-K sampling
    presencePenalty: 0.1, // Reduce repetition
    frequencyPenalty: 0.2, // Reduce phrase repetition
    stopSequences: ["END"], // Custom stop sequences
  },
});
```

### evaluatePrompt 参数

`evaluatePrompt` 函数仅支持 `temperature` 与 `seed`：

```typescript wordWrap
import { evaluatePrompt } from "opik";
import { Hallucination, AnswerRelevance } from "opik";

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  temperature: 0.7,
  seed: 42,
  scoringMetrics: [
    new Hallucination({
      model: "gpt-5-nano",
      temperature: 0.3, // Full parameter support in metrics
      seed: 12345,
      maxTokens: 1000,
    }),
  ],
  projectName: "my-project",
});
```

**注意**：如需完全控制所有 Vercel AI SDK 参数，请用所需配置创建 `LanguageModel` 实例，并将其传给 `model` 参数。参见下方的[使用 LanguageModel 实例](#使用-languagemodel-实例)。

## 支持的提供商

### OpenAI

OpenAI 模型通过 `@ai-sdk/openai` 包支持。

**示例模型 ID**：

```typescript wordWrap
"gpt-5-nano";
"gpt-5-mini";
"gpt-5";
```

**用法**：

```typescript wordWrap
import { evaluatePrompt } from "opik";

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  projectName: "my-project",
});
```

完整可用模型列表请参见 [Vercel AI SDK OpenAI 提供商文档](https://sdk.vercel.ai/providers/ai-sdk-providers/openai)。

### Anthropic

Anthropic 的 Claude 模型通过 `@ai-sdk/anthropic` 包支持。

**示例模型 ID**：

```typescript wordWrap
"claude-sonnet-4-6";
"claude-haiku-4-5";
```

**用法**：

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "claude-sonnet-4-6",
  projectName: "my-project",
});
```

完整可用模型列表请参见 [Vercel AI SDK Anthropic 提供商文档](https://sdk.vercel.ai/providers/ai-sdk-providers/anthropic)。

### Google Gemini

Google 的 Gemini 模型通过 `@ai-sdk/google` 包支持。

**示例模型 ID**：

```typescript wordWrap
"gemini-2.0-flash";
"gemini-1.5-pro";
```

**用法**：

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gemini-2.0-flash",
  projectName: "my-project",
});
```

完整可用模型列表请参见 [Vercel AI SDK Google 提供商文档](https://ai-sdk.dev/providers/ai-sdk-providers/google#model-capabilities)。

## 在 Opik 中使用模型

### 在 Opik 中使用 LanguageModel 实例

对于需要完整 Vercel AI SDK 能力的进阶场景（例如结构化输出、自定义请求头或提供商特定参数），请直接创建 `LanguageModel` 实例：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { anthropic } from "@ai-sdk/anthropic";
import { evaluatePrompt } from "opik";
import { Hallucination } from "opik";

// Create models with advanced configuration
const genModel = openai("gpt-5-nano", {
  structuredOutputs: true, // Provider-specific feature
});

const evalModel = anthropic("claude-sonnet-4-6");

// Use different models for generation and evaluation
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: genModel,
  scoringMetrics: [new Hallucination({ model: evalModel })],
  projectName: "my-project",
});
```

这种方式让你完全控制 Opik 简洁接口未暴露的 Vercel AI SDK 参数。

## 在指标中使用模型

LLM 作为评审的指标接受模型配置：

### 在指标中使用模型 ID 字符串

```typescript wordWrap
import { Hallucination, AnswerRelevance } from "opik";

// Use different models for different metrics
const hallucinationMetric = new Hallucination({ model: "gpt-5-nano" });
const relevanceMetric = new AnswerRelevance({
  model: "claude-sonnet-4-6",
});

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  scoringMetrics: [hallucinationMetric, relevanceMetric],
  projectName: "my-project",
});
```

### 在指标中使用 LanguageModel 实例

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { Hallucination } from "opik";

// Create model for metric evaluation
const judgeModel = openai("gpt-5-nano");

const metric = new Hallucination({ model: judgeModel });

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  scoringMetrics: [metric],
  projectName: "my-project",
});
```

## 自定义模型实现

对于不受支持的提供商，请实现 `OpikBaseModel` 接口：

### OpikBaseModel 接口

```typescript wordWrap
abstract class OpikBaseModel {
  constructor(public readonly modelName: string) {}

  /**
   * Generate a string response from a text prompt
   */
  abstract generateString(input: string): Promise<string>;

  /**
   * Generate a response from messages with provider-specific format
   */
  abstract generateProviderResponse(messages: OpikMessage[]): Promise<unknown>;
}
```

### 示例实现

```typescript wordWrap
import { OpikBaseModel, OpikMessage } from "opik";

class CustomProviderModel extends OpikBaseModel {
  private apiKey: string;
  private baseUrl: string;

  constructor(modelName: string, apiKey: string, baseUrl: string) {
    super(modelName);
    this.apiKey = apiKey;
    this.baseUrl = baseUrl;
  }

  async generateString(input: string): Promise<string> {
    const messages: OpikMessage[] = [
      {
        role: "user",
        content: input,
      },
    ];

    const response = await this.generateProviderResponse(messages);
    // Extract text from provider response format
    return response.choices[0].message.content;
  }

  async generateProviderResponse(messages: OpikMessage[]): Promise<unknown> {
    const response = await fetch(`${this.baseUrl}/chat/completions`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${this.apiKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        model: this.modelName,
        messages: messages,
      }),
    });

    if (!response.ok) {
      throw new Error(`API request failed: ${response.statusText}`);
    }

    return response.json();
  }
}

// Usage
const customModel = new CustomProviderModel(
  "custom-model-v1",
  process.env.CUSTOM_API_KEY,
  "https://api.custom-provider.com"
);

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: customModel,
  projectName: "my-project",
});
```

## 模型解析

SDK 按以下顺序自动解析模型：

1. **如果提供的是字符串**：自动检测提供商并创建相应模型
2. **如果提供的是 LanguageModel**：直接使用该实例
3. **如果提供的是 OpikBaseModel**：使用自定义实现
4. **如果为 undefined**：默认为 `"gpt-5-nano"`

```typescript wordWrap
// String → Auto-detected as OpenAI
model: "gpt-5-nano";

// LanguageModel → Used directly
import { openai } from "@ai-sdk/openai";
model: openai("gpt-5-nano");

// Custom implementation
model: new CustomProviderModel("my-model", apiKey, baseUrl);

// Undefined → Defaults to "gpt-5-nano"
model: undefined;
```

## 最佳实践

### 1. 使用模型 ID 字符串以简化配置

对大多数使用场景，直接使用模型 ID 字符串：

```typescript wordWrap
import { Hallucination } from "opik";

const metric = new Hallucination({ model: "gpt-5-nano" });
```

Opik SDK 会在内部处理模型配置，以获得最佳的评估性能。

### 2. 让模型能力匹配任务

根据任务需求选择模型：

```typescript wordWrap
// Complex reasoning: GPT-5, Claude Sonnet
model: "gpt-5";
model: "claude-sonnet-4-6";

// Fast responses: GPT-5-nano, Gemini Flash
model: "gpt-5-nano";
model: "gemini-2.0-flash";

// Long context: Claude, Gemini
model: "claude-sonnet-4-6"; // 1M context
model: "gemini-1.5-pro"; // 1M context
```

### 3. 为任务和指标使用不同模型

通过使用不同模型来优化成本：

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano", // Cheaper for generation
  scoringMetrics: [
    new Hallucination({ model: "gpt-5-mini" }), // More accurate for evaluation
  ],
  projectName: "my-project",
});
```

### 4. 配置 API Key

为每个提供商设置环境变量：

```bash wordWrap
# OpenAI
export OPENAI_API_KEY="sk-..."

# Anthropic
export ANTHROPIC_API_KEY="sk-ant-..."

# Google
export GOOGLE_API_KEY="..."
```

### 5. 处理速率限制

使用合适的 worker 数量以避免触发速率限制：

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  taskWorkers: 5, // Limit parallel requests
  projectName: "my-project",
});
```

## 故障排查

### 找不到 API Key

```typescript wordWrap
// Error: API key not found for provider

// Solution: Set environment variable
process.env.OPENAI_API_KEY = "sk-...";
```

### 模型不受支持

```typescript wordWrap
// Error: Unsupported model ID

// Solution: Use custom implementation
class MyModel extends OpikBaseModel {
  // ... implementation
}
```

### 速率限制错误

```typescript wordWrap
// Error: Rate limit exceeded

// Solution: Reduce worker count
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: "gpt-5-nano",
  taskWorkers: 3, // Reduce from default 10
  projectName: "my-project",
});
```

## 另请参阅

* [evaluatePrompt 函数](evaluate_prompt_function.md) - 在提示词评估中使用模型
* [指标](metrics.md) - 在 LLM 作为评审的指标中使用模型
* [Vercel AI SDK 文档](https://sdk.vercel.ai/docs) - LanguageModel 完整文档