> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# evaluatePrompt 函数

> **注意**
>
> 在 Opik 2.0 中，实验是项目范围的。调用 `evaluatePrompt()` 时请务必指定 `projectName`，以便结果与正确的项目关联。

`evaluatePrompt` 函数提供了一种精简的方式，基于数据集评估提示词模板。它会自动用数据集变量格式化消息模板、生成 LLM 响应，并使用指定指标评估结果。

## 概述

`evaluatePrompt` 是对 [`evaluate`](evaluate_function.md) 函数的便捷封装，负责处理：

* **模板格式化**：自动用数据集项变量格式化消息模板
* **模型调用**：使用你指定的模型生成 LLM 响应
* **实验跟踪**：创建与特定提示词版本关联的实验
* **指标评估**：使用指定指标对输出评分

这在提示词工程流程中尤其有用：你可以快速针对数据集测试不同的提示词模板。

## 函数签名

```typescript wordWrap
function evaluatePrompt(
  options: EvaluatePromptOptions
): Promise<EvaluationResult>;
```

### EvaluatePromptOptions

```typescript wordWrap
interface EvaluatePromptOptions extends Omit<EvaluateOptions, "task"> {
  // Required parameters
  dataset: Dataset;
  messages: OpikMessage[];

  // Optional parameters
  model?: SupportedModelId | LanguageModel | OpikBaseModel;
  templateType?: "mustache" | "jinja2";
  scoringMetrics?: BaseMetric[];
  experimentName?: string;
  experimentConfig?: Record<string, unknown>;
  prompts?: Prompt[];
  projectName?: string;
  nbSamples?: number;
  scoringKeyMapping?: Record<string, string>;
}
```

## 参数

### 必填参数

#### dataset

* **类型**：`Dataset`
* **描述**：用于评估提示词的数据集。每个数据集项都会用于格式化消息模板并生成响应。

```typescript wordWrap
const dataset = await client.getOrCreateDataset("my-dataset", "Evaluation dataset", "my-project");
```

#### messages

* **类型**：`OpikMessage[]`
* **描述**：包含 `{{placeholders}}` 的消息模板数组，占位符会被数据集变量格式化。

```typescript wordWrap
messages: [
  { role: "system", content: "You are a helpful assistant" },
  { role: "user", content: "Translate to {{language}}: {{text}}" },
];
```

### 可选参数

#### model

* **类型**：`SupportedModelId | LanguageModel | OpikBaseModel`
* **默认值**：`"gpt-5-nano"`
* **描述**：用于生成的语言模型。可以是：
  * 模型 ID 字符串（例如 `"gpt-5-nano"`、`"claude-sonnet-4-6"`、`"gemini-2.0-flash"`）
  * Vercel AI SDK 中预配置的 `LanguageModel` 实例
  * 自定义的 `OpikBaseModel` 实现

```typescript wordWrap
// Using model ID string
model: "gpt-5-nano";

// Using LanguageModel instance
import { openai } from "@ai-sdk/openai";
const customModel = openai("gpt-5-nano");
model: customModel;
```

#### templateType

* **类型**：`"mustache" | "jinja2"`
* **默认值**：`"mustache"`
* **描述**：用于消息内容变量替换的模板引擎。

```typescript wordWrap
// Mustache syntax (default)
templateType: "mustache";
messages: [{ role: "user", content: "Hello {{name}}" }];

// Jinja2 syntax
templateType: "jinja2";
messages: [{ role: "user", content: "Hello {{ name }}" }];
```

#### scoringMetrics

* **类型**：`BaseMetric[]`
* **描述**：用于评估生成输出的指标数组。可同时包含启发式指标与 LLM 作为评审的指标。

```typescript wordWrap
import { ExactMatch, Hallucination } from "opik";

scoringMetrics: [new ExactMatch(), new Hallucination()];
```

#### experimentName

* **类型**：`string`
* **描述**：实验名称。若未提供，将自动生成名称。

```typescript wordWrap
experimentName: "Prompt Evaluation - Translation Task";
```

#### experimentConfig

* **类型**：`Record<string, unknown>`
* **描述**：随实验一起存储的额外元数据。该函数会自动向此配置添加 `prompt_template` 和 `model`。

```typescript wordWrap
experimentConfig: {
  temperature: 0.7,
  max_tokens: 1000,
  version: "v2",
};
```

#### prompts

* **类型**：`Prompt[]`
* **描述**：要关联到此实验的 Opik Prompt 对象数组。适用于跟踪使用了哪些提示词版本。

```typescript wordWrap
const prompt = await client.createPrompt({
  name: "translation-prompt",
  prompt: "Translate to {{language}}: {{text}}",
});

prompts: [prompt];
```

#### projectName

* **类型**：`string`
* **描述**：用于记录 Trace 的 Opik 项目名称。

```typescript wordWrap
projectName: "prompt-engineering";
```

#### nbSamples

* **类型**：`number`
* **描述**：要评估的数据集项最大数量。适用于快速测试。

```typescript wordWrap
nbSamples: 10; // Only evaluate first 10 items
```

#### scoringKeyMapping

* **类型**：`Record<string, string>`
* **描述**：当指标参数名与数据集/输出字段名不一致时，用于建立映射。

```typescript wordWrap
scoringKeyMapping: {
  input: "question", // Map 'input' param to 'question' field
  expected: "reference_answer", // Map 'expected' param to 'reference_answer' field
};
```

## 返回值

返回 `Promise<EvaluationResult>`，包含：

```typescript wordWrap
interface EvaluationResult {
  experimentId: string; // ID of created experiment
  experimentName: string; // Name of experiment
  testResults: TestResult[]; // Results for each dataset item
}
```

## 示例

### 基本用法

使用默认设置的简单提示词评估：

```typescript wordWrap
import { Opik, evaluatePrompt } from "opik";

const client = new Opik();
const dataset = await client.getOrCreateDataset("qa-dataset", "Evaluation dataset", "my-project");

await dataset.insert([
  {
    question: "What is the capital of France?",
    expected_answer: "Paris",
  },
  {
    question: "How do you calculate the area of a circle?",
    expected_answer: "π × radius²",
  },
]);

const result = await evaluatePrompt({
  dataset,
  messages: [
    {
      role: "system",
      content:
        "You are a helpful assistant. Answer questions accurately and concisely.",
    },
    { role: "user", content: "{{question}}" },
  ],
  model: "gpt-5-nano",
  projectName: "my-project",
});

console.log(`Experiment ID: ${result.experimentId}`);
console.log(`Evaluated ${result.testResults.length} items`);
```

### 结合评分指标

使用自动评分评估提示词：

```typescript wordWrap
import { evaluatePrompt } from "opik";
import { Hallucination, ExactMatch } from "opik";

// Create dataset with expected answers
const dataset = await client.getOrCreateDataset("geography-qa", "Geography evaluation dataset", "my-project");
await dataset.insert([
  {
    country: "France",
    expected_answer: "Paris",
  },
  {
    country: "Japan",
    expected_answer: "Tokyo",
  },
]);

await evaluatePrompt({
  dataset,
  messages: [
    {
      role: "user",
      content: "What is the capital of {{country}}?",
    },
  ],
  model: "gpt-5-nano",
  scoringMetrics: [
    new ExactMatch(), // Check exact match with expected output
    new Hallucination(), // Check for hallucinations
  ],
  experimentName: "Geography Quiz Evaluation",
  projectName: "my-project",
});
```

### 使用 LanguageModel 实例

使用 LanguageModel 实例以支持提供方特有的功能：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { evaluatePrompt } from "opik";

// Create model instance
const customModel = openai("gpt-5-nano");

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "Summarize: {{text}}" }],
  model: customModel,
  experimentConfig: {
    model_provider: "openai",
    model_name: "gpt-5-nano",
  },
  projectName: "my-project",
});
```

### 多提供方模型支持

该函数支持来自多个提供方的模型：

```typescript wordWrap
// OpenAI
model: "gpt-5-nano";

// Anthropic
model: "claude-sonnet-4-6";

// Google Gemini
model: "gemini-2.0-flash";

// Or use provider-specific LanguageModel instances
import { anthropic } from "@ai-sdk/anthropic";
const claude = anthropic("claude-sonnet-4-6");
model: claude;
```

### 关联提示词版本

跟踪评估中使用的提示词版本：

```typescript wordWrap
import { Opik, evaluatePrompt } from "opik";

const client = new Opik();

// Create or get a prompt
const prompt = await client.createPrompt({
  name: "customer-support-prompt",
  prompt: "{{system_message}}\n\nUser: {{user_query}}",
});

// Link the prompt to the evaluation
await evaluatePrompt({
  dataset,
  messages: [
    { role: "system", content: "{{system_message}}" },
    { role: "user", content: "{{user_query}}" },
  ],
  model: "gpt-5-nano",
  prompts: [prompt], // Link to prompt
  experimentName: "Customer Support - v2.1",
  projectName: "my-project",
});
```

### 模板类型

#### Mustache 模板（默认）

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [
    {
      role: "user",
      content: "Hello {{name}}, your order #{{order_id}} is ready.",
    },
  ],
  templateType: "mustache", // This is the default
  projectName: "my-project",
});
```

#### Jinja2 模板

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [
    {
      role: "user",
      content: "Hello {{ name }}, your order #{{ order_id }} is ready.",
    },
  ],
  templateType: "jinja2",
  projectName: "my-project",
});
```

### 评分键映射

将数据集字段映射到指标参数名：

```typescript wordWrap
// Dataset has: { question: "...", reference_answer: "..." }
// Metric expects: { input: "...", expected: "..." }

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{question}}" }],
  scoringMetrics: [new ExactMatch()],
  scoringKeyMapping: {
    input: "question",
    expected: "reference_answer",
  },
  projectName: "my-project",
});
```

### 子集评估

为快速迭代只评估数据集的一个子集：

```typescript wordWrap
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{prompt}}" }],
  nbSamples: 5, // Only evaluate first 5 items
  experimentName: "Quick Test",
  projectName: "my-project",
});
```

## 工作方式

调用 `evaluatePrompt` 时会执行以下流程：

1. **模板格式化**：对每个数据集项，用该项的变量格式化消息模板
2. **模型调用**：将格式化后的消息发送给指定模型以生成响应
3. **创建实验**：创建（或更新）包含元数据的实验
4. **指标评分**：若提供了指标，则对每个输出评分
5. **结果聚合**：收集并返回结果

## 实验配置

该函数会自动为实验配置补充以下内容：

* `prompt_template`：使用的消息模板
* `model`：模型标识（名称或类型）

你可以通过 `experimentConfig` 添加额外元数据：

```typescript wordWrap
experimentConfig: {
  // Auto-added by evaluatePrompt:
  // prompt_template: [{ role: 'user', content: '...' }]
  // model: 'gpt-5-nano'

  // Your custom metadata:
  temperature: 0.7,
  version: "v2.0",
  author: "team-ai",
  description: "Testing improved prompt structure",
};
```

## 最佳实践

### 1. 先保持简单，再添加指标

先进行基础的提示词评估，再按需添加指标：

```typescript wordWrap
// Step 1: Basic evaluation to see outputs
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  projectName: "my-project",
});

// Step 2: Add metrics after reviewing outputs
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  scoringMetrics: [new Hallucination()],
  projectName: "my-project",
});
```

### 2. 使用描述性的实验名称

让实验易于查找和比较：

```typescript wordWrap
experimentName: "Translation - GPT-4o - v2.3 - 2025-01-15";
```

### 3. 为提示词设置版本

将评估关联到提示词版本，以便更好地跟踪：

```typescript wordWrap
const prompt = await client.createPrompt({
  name: "qa-prompt",
  prompt: "Answer: {{question}}",
  version: "v2.3",
});

await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "Answer: {{question}}" }],
  prompts: [prompt],
  projectName: "my-project",
});
```

### 4. 从小样本开始

在完整评估前使用 `nbSamples` 快速迭代：

```typescript wordWrap
// Quick test with 10 samples
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  nbSamples: 10,
  projectName: "my-project",
});

// Full evaluation once satisfied
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  projectName: "my-project",
  // Evaluate entire dataset
});
```

### 5. 在系统消息中提供上下文

用清晰的系统消息组织提示词结构：

```typescript wordWrap
messages: [
  {
    role: "system",
    content:
      "You are an expert {{domain}} assistant. Provide accurate, concise answers.",
  },
  {
    role: "user",
    content: "{{question}}",
  },
];
```

## 错误处理

该函数会校验输入，并针对常见问题抛出错误：

```typescript wordWrap
try {
  await evaluatePrompt({
    dataset,
    messages: [],
  });
} catch (error) {
  console.error(error.message);
  // Error: Messages array is required and cannot be empty
}
```

常见校验错误：

* 缺少必填的 `dataset` 参数
* `messages` 数组为空
* `experimentConfig` 无效（必须是普通对象）
* `templateType` 无效（必须是 'mustache' 或 'jinja2'）

## 另请参阅

* [evaluate 函数](evaluate_function.md) - 用于评估自定义任务
* [数据集](datasets.md) - 使用评估数据集
* [指标](metrics.md) - 可用的评估指标
* [模型](models.md) - 模型配置与使用
* [提示词](../prompts.md) - 管理提示词模板