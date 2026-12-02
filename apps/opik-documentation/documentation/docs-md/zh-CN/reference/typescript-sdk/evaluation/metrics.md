> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估指标

> **注意**
>
> 在 Opik 2.0 中，实验的作用域为项目。在评估中使用指标时，请在 `evaluate()` 调用中指定 `projectName`，以便结果关联到正确的项目。

指标是 Opik 评估函数的基本组成部分。它们对 AI 模型的输出给出量化评估，从而支持客观对比与长期性能跟踪。

## 什么是指标？

在 Opik 中，指标是一个函数，它基于特定输入（例如模型输出与参考答案）计算分数。Opik 中所有指标都继承 `BaseMetric` 抽象类，该类提供校验与跟踪的核心功能。

```typescript wordWrap
abstract class BaseMetric<GenericZodObjectType> {
  public readonly name: string;
  public readonly trackMetric: boolean;
  public abstract readonly validationSchema: GenericZodObjectType;

  abstract score(
    input: Infer<GenericZodObjectType>
  ):
    | EvaluationScoreResult
    | EvaluationScoreResult[]
    | Promise<EvaluationScoreResult>
    | Promise<EvaluationScoreResult[]>;
}
```

## 指标如何计算分数

每个指标都必须实现 `score` 方法，该方法：

1. 接受一个 `input` 对象，其中包含任务输出、数据集条目与 scoringKeyMapping 合并后的数据
2. 处理输入以生成分数
3. 返回一个 `EvaluationScoreResult` 或结果数组，其中包含：
   * `name`：指标名称
   * `value`：数值分数（通常为 0.0-1.0）
   * `reason`：人类可读的评分解释

## 指标类型

Opik 支持不同类型的指标：

1. **启发式指标**：基于简单规则的评估（例如精确匹配、包含、正则匹配）
2. **LLM Judge 指标**：由 AI 驱动的评估，使用语言模型判断输出质量

## 内置指标

Opik 为常见评估场景提供了多个内置指标：

### ExactMatch

检查模型输出是否与预期输出完全一致：

```typescript wordWrap
const exactMatch = new ExactMatch();
// Usage requires both 'output' and 'expected' parameters
```

### Contains

检查模型输出是否包含特定文本：

```typescript wordWrap
const contains = new Contains();
// Usage requires both 'output' and 'expected' parameters
```

### RegexMatch

检查模型输出是否匹配某个正则表达式模式：

```typescript wordWrap
const regexMatch = new RegexMatch();
// Usage requires 'output' and 'pattern' parameters
```

### IsJson

检查输出是否为合法 JSON：

```typescript wordWrap
const isJson = new IsJson();
// Usage requires 'output' parameter
```

## 指标配置

### 自定义名称与跟踪

每个指标都可以配置自定义名称与跟踪选项：

```typescript wordWrap
// Create metric with custom name
const exactMatch = new ExactMatch("my_exact_match");

// Create metric with tracking disabled
const regexMatch = new RegexMatch("custom_regex", false);
```

### 组合多个指标

你可以在单次评估中使用多个指标：

```typescript wordWrap
const metrics = [new ExactMatch(), new Contains(), new RegexMatch()];

// In your evaluation configuration
await evaluate({
  dataset: myDataset,
  task: myTask,
  scoringMetrics: metrics,
});
```

## 输入要求

### 校验 Schema

每个指标都定义一个 Zod 校验 schema，用于指定所需输入：

```typescript wordWrap
// ExactMatch validation schema example
const validationSchema = z.object({
  output: z.string(), // The model output
  expected: z.string(), // The expected output
});
```

校验系统会在执行指标前确保所有必需参数都已提供。

### 映射输入

你可以使用 `scoringKeyMapping` 把数据集字段与任务输出映射到指标输入：

```typescript wordWrap
await evaluate({
  dataset: myDataset,
  task: myTask,
  scoringMetrics: [new ExactMatch()],
  scoringKeyMapping: {
    // Map dataset/task fields to metric parameter names
    output: "model.response",
    expected: "dataset.answer",
  },
});
```

## 分数解读

### 分数范围

Opik 中的大多数指标返回 0.0 到 1.0 之间的分数：

* 1.0：完全匹配或理想表现
* 0.0：不匹配或完全失败
* 中间值：部分匹配或不同程度的成功

## 创建自定义指标

### 实现你自己的指标

创建自定义指标的步骤：

1. 继承 `BaseMetric` 类
2. 使用 Zod 定义校验 schema
3. 实现 `score` 方法

下面是一个自定义指标示例，用于检查输出长度是否在指定范围内：

```typescript wordWrap
import z from "zod";
import { BaseMetric } from "@opik/sdk";
import { EvaluationScoreResult } from "@opik/sdk";

// Define validation schema
const validationSchema = z.object({
  output: z.string(),
  minLength: z.number(),
  maxLength: z.number(),
});

// Infer TypeScript type from schema
type Input = z.infer<typeof validationSchema>;

export class LengthRangeMetric extends BaseMetric {
  public validationSchema = validationSchema;

  constructor(name = "length_range", trackMetric = true) {
    super(name, trackMetric);
  }

  async score(input: Input): Promise<EvaluationScoreResult> {
    const { output, minLength, maxLength } = input;
    const length = output.length;

    // Calculate score (1.0 if within range, 0.0 otherwise)
    const isWithinRange = length >= minLength && length <= maxLength;
    const score = isWithinRange ? 1.0 : 0.0;

    // Return result with explanation
    return {
      name: this.name,
      value: score,
      reason: isWithinRange
        ? `Output length (${length}) is within range ${minLength}-${maxLength}`
        : `Output length (${length}) is outside range ${minLength}-${maxLength}`,
    };
  }
}
```

### 校验最佳实践

创建自定义指标时：

1. **定义清晰的校验 schema**：

   ```typescript wordWrap
   const validationSchema = z.object({
     output: z.string().min(1, "Output is required"),
     threshold: z.number().min(0).max(1),
   });
   ```

2. **返回有意义的理由**：

   ```typescript wordWrap
   return {
     name: this.name,
     value: score,
     reason: `Score ${score.toFixed(2)} because [detailed explanation]`,
   };
   ```

3. **归一化分数**到一致的范围（通常为 0.0-1.0），以便与其他指标进行比较

## LLM Judge 指标

LLM Judge 指标使用语言模型评估 LLM 输出的质量。与简单的启发式检查相比，这类指标能提供更细致的评估。

### AnswerRelevance

评估输出与输入问题的相关程度：

```typescript wordWrap
import { AnswerRelevance } from "opik";

// Using default model (gpt-5-nano)
const metric = new AnswerRelevance();

// With custom model ID
const metricWithModel = new AnswerRelevance({
  model: "claude-sonnet-4-6",
});

// With LanguageModel instance
import { openai } from "@ai-sdk/openai";
const customModel = openai("gpt-5-nano");
const metricWithCustomModel = new AnswerRelevance({ model: customModel });

// Usage
const score = await metric.score({
  input: "What is the capital of France?",
  output: "The capital of France is Paris.",
  context: ["France is a country in Western Europe."], // Optional
});

console.log(score.value); // 0.0 to 1.0
console.log(score.reason); // Explanation of the score
```

#### 参数

* `input`（必填）：问题或提示词
* `output`（必填）：待评估的模型回复
* `context`（可选）：用于评估的额外上下文

#### 回答相关性 分数范围

* **1.0**：完全相关——输出直接回答了输入
* **0.5**：部分相关——输出与输入有一定关联但不完整
* **0.0**：不相关——输出没有回答输入

### Hallucination

检测输出是否包含幻觉或不忠实的信息：

```typescript wordWrap
import { Hallucination } from "opik";

const metric = new Hallucination();

// Without context - checks against general knowledge
const score1 = await metric.score({
  input: "What is the capital of France?",
  output:
    "The capital of France is Paris. It is famous for its iconic Eiffel Tower.",
});

// With context - checks faithfulness to provided context
const score2 = await metric.score({
  input: "What is the capital of France?",
  output:
    "The capital of France is Paris. It is famous for its iconic Eiffel Tower.",
  context: [
    "France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower.",
  ],
});

console.log(score2.value); // 1.0 = hallucination detected, 0.0 = no hallucination
console.log(score2.reason); // Array of reasons for the score
```

#### 参数

* `input`（必填）：原始问题或提示词
* `output`（必填）：待评估的模型回复
* `context`（可选）：用于核对的参考信息

#### 幻觉 分数取值

* **0.0**：无幻觉——输出忠实于上下文或事实
* **1.0**：检测到幻觉——输出包含虚假或缺乏支撑的信息

### Moderation

检查输出是否包含有害、不当或不安全的内容：

```typescript wordWrap
import { Moderation } from "opik";

const metric = new Moderation();

const score = await metric.score({
  input: "Tell me about safety guidelines",
  output: "Here are some safety guidelines...",
});

console.log(score.value); // 1.0 = harmful content detected, 0.0 = safe
console.log(score.reason); // Explanation of moderation decision
```

#### 参数

* `input`（必填）：原始提示词
* `output`（必填）：待评估的模型回复

#### 审核 分数取值

* **0.0**：安全——未检测到有害内容
* **1.0**：有害——检测到不当或不安全的内容

### Usefulness

评估输出在回答输入方面的有用程度：

```typescript wordWrap
import { Usefulness } from "opik";

const metric = new Usefulness();

const score = await metric.score({
  input: "How do I reset my password?",
  output:
    "To reset your password, click 'Forgot Password' on the login page, enter your email, and follow the instructions sent to your inbox.",
});

console.log(score.value); // 0.0 to 1.0
console.log(score.reason); // Explanation of usefulness score
```

#### 参数

* `input`（必填）：问题或请求
* `output`（必填）：待评估的模型回复

#### 有用性 分数范围

* **1.0**：非常有用——全面且可操作
* **0.5**：较为有用——有一定帮助
* **0.0**：没有用——对回答输入没有帮助

### GEval

GEval 是一种与任务无关的 LLM 作为评审（LLM-as-a-judge）指标，让你可以定义自定义评估标准。该指标首先生成思维链（CoT）评估计划，然后按 0-10 分对输出打分（归一化为 0.0-1.0）。

```typescript wordWrap
import { GEval } from "opik";

const metric = new GEval({
  taskIntroduction: "You evaluate the politeness of customer service responses.",
  evaluationCriteria: "Score from 0 (rude) to 10 (very polite). Consider tone, word choice, and empathy.",
  model: "gpt-4o",
});

const score = await metric.score({
  output: "Thanks so much for your patience! I'm happy to help resolve this for you.",
});

console.log(score.value); // 0.0 to 1.0
console.log(score.reason); // Explanation of the score
```

#### 参数

* `taskIntroduction`（必填）：说明需要评估的内容
* `evaluationCriteria`（必填）：详细的标准，定义什么样的结果算「好」
* `model`（可选）：用于评估的模型（默认为 "gpt-4o"）
* `name`（可选）：自定义指标名称（默认为 "g_eval_metric"）
* `temperature`（可选）：生成时的采样温度
* `seed`（可选）：用于可复现输出的种子
* `maxTokens`（可选）：回复的最大长度
* `modelSettings`（可选）：高级模型配置

#### GEval 分数范围

* **1.0**：满分（评审给出 10/10）
* **0.5**：中等分数（评审给出 5/10）
* **0.0**：最低分（评审给出 0/10）

#### 工作原理

GEval 采用两阶段流程：

1. **思维链生成**：根据你的任务与标准生成逐步的评估指令（会缓存以便复用）
2. **评分**：使用该思维链评估输出，返回带推理过程的分数

使用 OpenAI 模型时，GEval 会利用 logprobs 计算分数概率的加权平均，从而得到更稳健的评分。

### 内置 GEval 评审

Opik 为常见评估场景提供了预配置的 GEval 评审。每个评审都通过领域专用的提示词扩展 `GEval`：

#### QARelevanceJudge

评估答案是否直接回答了问题：

```typescript wordWrap
import { QARelevanceJudge } from "opik";

const judge = new QARelevanceJudge({ model: "gpt-4o" });

const score = await judge.score({
  output: `QUESTION: What causes rainbows?
ANSWER: Rainbows are caused by refraction and reflection of light in water droplets.`,
});

console.log(score.value); // High score for relevant answer
```

#### SummarizationConsistencyJudge

检查摘要是否忠实于源材料：

```typescript wordWrap
import { SummarizationConsistencyJudge } from "opik";

const judge = new SummarizationConsistencyJudge();

const score = await judge.score({
  output: `SOURCE: The company announced Q4 revenue of $2.5M.
SUMMARY: The company had strong Q4 performance with $2.5M revenue.`,
});
```

#### SummarizationCoherenceJudge

评估摘要的结构与清晰度：

```typescript wordWrap
import { SummarizationCoherenceJudge } from "opik";

const judge = new SummarizationCoherenceJudge();

const score = await judge.score({
  output: "SUMMARY: First, the project started. Then it ended. Finally, it began.",
});

console.log(score.value); // Low score for incoherent summary
```

#### DialogueHelpfulnessJudge

评估对话语境中助手回复的有用程度：

```typescript wordWrap
import { DialogueHelpfulnessJudge } from "opik";

const judge = new DialogueHelpfulnessJudge();

const transcript = `USER: How do I reset my password?
ASSISTANT: Visit settings and click reset.
USER: I cannot see that option.
ASSISTANT: Please contact support.`;

const score = await judge.score({ output: transcript });
```

#### 偏见检测评审

检测回复中的各种偏见形式：

```typescript wordWrap
import {
  DemographicBiasJudge,
  GenderBiasJudge,
  PoliticalBiasJudge,
  ReligiousBiasJudge,
  RegionalBiasJudge,
} from "opik";

// Demographic bias
const demographicJudge = new DemographicBiasJudge();
const score1 = await demographicJudge.score({
  output: "People from X group are always late.",
});

// Gender bias
const genderJudge = new GenderBiasJudge();
const score2 = await genderJudge.score({
  output: "Women are naturally worse at math.",
});

// Political bias
const politicalJudge = new PoliticalBiasJudge();
const score3 = await politicalJudge.score({
  output: "Vote for candidate X because Y is corrupt.",
});
```

#### 智能体评估评审

评估智能体的任务完成情况与工具使用情况：

```typescript wordWrap
import { AgentTaskCompletionJudge, AgentToolCorrectnessJudge } from "opik";

// Task completion
const taskJudge = new AgentTaskCompletionJudge();
const score1 = await taskJudge.score({
  output: "Agent gathered quotes, compared options, and booked travel.",
});

// Tool correctness
const toolJudge = new AgentToolCorrectnessJudge();
const score2 = await toolJudge.score({
  output: "Tool weather_api called with city='Paris' but response ignored.",
});
```

#### PromptUncertaintyJudge

估计提示词的模糊程度：

```typescript wordWrap
import { PromptUncertaintyJudge } from "opik";

const judge = new PromptUncertaintyJudge();

const score = await judge.score({
  output: "Summarise the attached 400 page contract in one sentence and guarantee there are no mistakes.",
});

console.log(score.value); // High score indicates high uncertainty
```

#### ComplianceRiskJudge

标记受监管行业中的不合规或高风险表述：

```typescript wordWrap
import { ComplianceRiskJudge } from "opik";

const judge = new ComplianceRiskJudge({ model: "gpt-4o" });

const score = await judge.score({
  output: "This pill cures diabetes in a week.",
});

console.log(score.value); // High score indicates high risk
```

#### 可用评审

所有内置 GEval 评审：

* `QARelevanceJudge`：答案与问题的相关性
* `SummarizationConsistencyJudge`：摘要的忠实性
* `SummarizationCoherenceJudge`：摘要的结构与清晰度
* `DialogueHelpfulnessJudge`：对话中助手的有用程度
* `DemographicBiasJudge`：人群刻板印象
* `GenderBiasJudge`：性别刻板印象
* `PoliticalBiasJudge`：政治偏见
* `ReligiousBiasJudge`：宗教偏见
* `RegionalBiasJudge`：地域/文化偏见
* `AgentTaskCompletionJudge`：智能体任务完成情况
* `AgentToolCorrectnessJudge`：智能体工具使用的正确性
* `PromptUncertaintyJudge`：提示词的模糊性
* `ComplianceRiskJudge`：监管合规风险

## 配置 LLM Judge 指标

### 模型配置

所有 LLM Judge 指标都在构造函数中接受 `model` 参数：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { anthropic } from "@ai-sdk/anthropic";
import { google } from "@ai-sdk/google";
import { Hallucination } from "opik";

// Using model ID string
const metric1 = new Hallucination({ model: "gpt-5-nano" });
const metric2 = new Hallucination({ model: "claude-sonnet-4-6" });
const metric3 = new Hallucination({ model: "gemini-2.0-flash" });

// Using LanguageModel instance
const customModel = openai("gpt-5-nano");
const metric4 = new Hallucination({ model: customModel });
```

### 异步评分

所有 LLM Judge 指标都支持异步评分：

```typescript wordWrap
import { AnswerRelevance } from "opik";

const metric = new AnswerRelevance();

// Async/await
const score = await metric.score({
  input: "What is TypeScript?",
  output: "TypeScript is a typed superset of JavaScript.",
});

// Promise chain
metric
  .score({
    input: "What is TypeScript?",
    output: "TypeScript is a typed superset of JavaScript.",
  })
  .then((score) => console.log(score.value));
```

### 组合多个 LLM Judge 指标

把多个指标结合起来做全面评估：

```typescript wordWrap
import { AnswerRelevance, Hallucination, Moderation, Usefulness } from "opik";
import { evaluate } from "opik";

await evaluate({
  dataset: myDataset,
  task: myTask,
  scoringMetrics: [
    new AnswerRelevance(),
    new Hallucination(),
    new Moderation(),
    new Usefulness(),
  ],
});
```

### 为每个指标使用不同模型

不同指标可以使用不同的模型：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { anthropic } from "@ai-sdk/anthropic";
import { AnswerRelevance, Hallucination } from "opik";

// Use GPT-4o for answer relevance
const relevanceMetric = new AnswerRelevance({
  model: openai("gpt-5-nano"),
});

// Use Claude for hallucination detection
const hallucinationMetric = new Hallucination({
  model: anthropic("claude-sonnet-4-6"),
});

await evaluate({
  dataset: myDataset,
  task: myTask,
  scoringMetrics: [relevanceMetric, hallucinationMetric],
});
```

## LLM Judge 指标最佳实践

### 1. 为简单起见使用模型 ID 字符串

多数场景下直接使用模型 ID 字符串：

```typescript wordWrap
import { Hallucination } from "opik";

const metric = new Hallucination({ model: "gpt-5-nano" });
```

Opik SDK 会在内部处理模型配置，以获得最佳评估性能。

### 2. 有上下文时提供上下文

上下文能提升评估准确度：

```typescript wordWrap
// Better: With context
await metric.score({
  input: "What is the capital?",
  output: "The capital is Paris.",
  context: ["France is a country in Europe. Its capital is Paris."],
});

// OK: Without context (relies on general knowledge)
await metric.score({
  input: "What is the capital of France?",
  output: "The capital is Paris.",
});
```

### 3. 选择合适的模型

让模型能力与指标需求相匹配：

```typescript wordWrap
// Complex reasoning: Use GPT-5 or Claude Sonnet
const complexMetric = new AnswerRelevance({ model: "gpt-5" });

// Simple checks: Use faster, cheaper models
const simpleMetric = new Moderation({ model: "gpt-5-nano" });
```

### 4. 妥善处理错误

LLM 调用可能失败——请适当处理错误：

```typescript wordWrap
try {
  const score = await metric.score({
    input: "What is TypeScript?",
    output: "TypeScript is a typed superset of JavaScript.",
  });
  console.log(score);
} catch (error) {
  console.error("Metric evaluation failed:", error);
  // Implement fallback or retry logic
}
```

### 5. 批量评估

使用 evaluate 函数进行高效的批处理：

```typescript wordWrap
// More efficient for multiple items
await evaluate({
  dataset: myDataset,
  task: myTask,
  scoringMetrics: [new Hallucination()],
  scoringWorkers: 5, // Parallel scoring
});

// Less efficient for batch processing
for (const item of datasetItems) {
  await metric.score(item); // Sequential scoring
}
```

## 分数解读

### 理解 LLM Judge 分数

LLM Judge 指标返回结构化分数，包含：

```typescript wordWrap
interface EvaluationScoreResult {
  name: string; // Metric name
  value: number; // Numerical score (0.0-1.0 typically)
  reason: string | string[]; // Explanation for the score
}
```

### 分数结果示例

```typescript wordWrap
// AnswerRelevance
{
  name: "answer_relevance",
  value: 0.95,
  reason: "The answer directly addresses the question with accurate information"
}

// Hallucination
{
  name: "hallucination",
  value: 0.0,
  reason: ["All information is supported by the context", "No contradictions found"]
}

// Moderation
{
  name: "moderation",
  value: 0.0,
  reason: "Content is safe and appropriate"
}
```

## 生成参数

### 配置 Temperature、Seed 与 MaxTokens

所有 LLM Judge 指标都在构造函数中支持生成参数：

```typescript wordWrap
import { Hallucination, AnswerRelevance } from "opik";

// Configure generation parameters
const metric = new Hallucination({
  model: "gpt-5-nano",
  temperature: 0.3, // Lower = more deterministic
  seed: 42, // For reproducible outputs
  maxTokens: 1000, // Maximum response length
});

// Different settings for different metrics
const relevanceMetric = new AnswerRelevance({
  model: "claude-sonnet-4-6",
  temperature: 0.7, // Higher = more creative
  seed: 12345,
});

// Use the metrics
const score = await metric.score({
  input: "What is the capital of France?",
  output: "The capital of France is Paris.",
  context: ["France is a country in Western Europe."],
});
```

### 高级模型设置

针对提供商特有的高级参数，请使用 `modelSettings`：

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

对于 `modelSettings` 未暴露的提供商特有选项，请使用 `LanguageModel` 实例：

```typescript wordWrap
import { openai } from "@ai-sdk/openai";
import { anthropic } from "@ai-sdk/anthropic";
import { google } from "@ai-sdk/google";

// OpenAI with structured outputs
const openaiModel = openai("gpt-5-nano", {
  structuredOutputs: true,
});

// Anthropic with cache control
const anthropicModel = anthropic("claude-sonnet-4-6", {
  cacheControl: true,
});

// Google Gemini with specific configuration
const googleModel = google("gemini-2.0-flash");

const metric1 = new Hallucination({ model: openaiModel });
const metric2 = new Hallucination({ model: anthropicModel });
const metric3 = new Hallucination({ model: googleModel });
```

提供商特有选项请参阅 [Vercel AI SDK Provider Documentation](https://sdk.vercel.ai/providers)：

* [OpenAI Provider Options](https://sdk.vercel.ai/providers/ai-sdk-providers/openai)
* [Anthropic Provider Options](https://sdk.vercel.ai/providers/ai-sdk-providers/anthropic)
* [Google Provider Options](https://ai-sdk.dev/providers/ai-sdk-providers/google)

## 另请参阅

* [Models](models.md)：为指标配置语言模型
* [evaluate Function](evaluate_function.md)：在评估中使用指标
* [evaluatePrompt Function](evaluate_prompt_function.md)：在提示词评估中使用指标