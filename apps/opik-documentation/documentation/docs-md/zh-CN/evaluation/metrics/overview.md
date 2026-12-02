> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 概览

> 介绍 Opik 提供的所有内置评估指标

# 概览

Opik 提供了一组内置评估指标，你可以自由组合使用它们来评估 LLM 的行为。这些指标分为两大类：

1. **启发式指标** – 依赖规则、统计或经典 NLP 算法的确定性检查。
2. **LLM 作为评审指标** – 将打分委托给 LLM，从而捕捉语义、任务特定或对话层面的质量信号。

当需要可复现的检查（例如精确匹配、正则校验或与参考文本的相似度分数）时，启发式指标是理想选择。当你想要更丰富的定性反馈（幻觉检测、有用性、摘要质量、合规风险等）时，LLM 作为评审指标更为合适。

## 内置指标

### 启发式指标

| 指标               | 描述                                                                        | 文档                                                                           |
| ------------------ | --------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| BERTScore          | 上下文嵌入相似度分数                                                        | [BERTScore](heuristic_metrics.md#bertscore)                   |
| ChrF               | 字符 n-gram F 分数（chrF / chrF++）                                         | [ChrF](heuristic_metrics.md#chrf)                             |
| Contains           | 检查输出是否包含特定子串                                                    | [Contains](heuristic_metrics.md#contains)                     |
| Corpus BLEU        | 计算多个输出上的语料级 BLEU                                                 | [CorpusBLEU](heuristic_metrics.md#bleu)                       |
| Equals             | 检查输出是否与期望字符串完全匹配                                            | [Equals](heuristic_metrics.md#equals)                         |
| GLEU               | 估计候选句子的语法流畅度                                                    | [GLEU](heuristic_metrics.md#gleu)                             |
| IsJson             | 校验输出能否被解析为 JSON                                                   | [IsJson](heuristic_metrics.md#isjson)                         |
| JSDivergence       | 词元分布之间的 Jensen–Shannon 相似度                                        | [JSDivergence](heuristic_metrics.md#jsdivergence)             |
| JSDistance         | 原始 Jensen–Shannon 散度                                                    | [JSDistance](heuristic_metrics.md#jsdistance)                 |
| KLDivergence       | 带平滑的 Kullback–Leibler 散度                                              | [KLDivergence](heuristic_metrics.md#kldivergence)             |
| Language Adherence | 校验输出语言代码                                                            | [Language Adherence](heuristic_metrics.md#language-adherence) |
| Levenshtein        | 计算输出与参考文本之间的归一化 Levenshtein 距离                             | [Levenshtein](heuristic_metrics.md#levenshteinratio)          |
| Readability        | 报告 Flesch Reading Ease 和 FK 年级                                         | [Readability](heuristic_metrics.md#readability)               |
| RegexMatch         | 检查输出是否匹配指定的正则表达式模式                                        | [RegexMatch](heuristic_metrics.md#regexmatch)                 |
| ROUGE              | 计算 ROUGE 变体（rouge1/2/L/Lsum/W）                                        | [ROUGE](heuristic_metrics.md#rouge)                           |
| Sentence BLEU      | 计算单个输出相对一个或多个参考文本的 BLEU 分数                              | [SentenceBLEU](heuristic_metrics.md#bleu)                     |
| Sentiment          | 使用 VADER 为情感打分                                                       | [Sentiment](heuristic_metrics.md#sentiment)                   |
| Spearman Ranking   | Spearman 秩相关                                                             | [Spearman Ranking](heuristic_metrics.md#spearman-ranking)     |
| Tone               | 标记语气问题，例如喊叫或负面情绪                                            | [Tone](heuristic_metrics.md#tone)                             |

### 对话启发式指标

| 指标                | 描述                                                                            | 文档                                                                                              |
| ------------------- | ------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| DegenerationC       | 检测对话中的重复与退化模式                                                      | [DegenerationC](conversation_threads_metrics.md#conversation-degeneration-指标) |
| Knowledge Retention | 检查最后一条助手回复是否保留了先前轮次中的用户事实                              | [Knowledge Retention](conversation_threads_metrics.md#knowledge-retention-指标) |

### LLM 作为评审指标

| 指标                            | 描述                                                              | 文档                                                                      |
| ------------------------------- | ----------------------------------------------------------------- | -------------------------------------------------------------------------- |
| Agent Task Completion Judge     | 检查智能体是否完成了分配给它的任务                                | [Agent Task Completion](agent_task_completion.md)         |
| Agent Tool Correctness Judge    | 评估智能体是否正确使用了工具                                      | [Agent Tool Correctness](agent_tool_correctness.md)       |
| Answer Relevance                | 检查答案是否与问题保持同一主题                                    | [Answer Relevance](answer_relevance.md)                   |
| Compliance Risk Judge           | 识别不合规或高风险的陈述                                          | [Compliance Risk](compliance_risk.md)                     |
| Context Precision               | 确保答案只使用相关上下文                                          | [Context Precision](context_precision.md)                 |
| Context Recall                  | 衡量答案对支撑上下文的召回程度                                    | [Context Recall](context_recall.md)                       |
| Dialogue Helpfulness Judge      | 评估助手回复在对话中的有用程度                                    | [Dialogue Helpfulness](dialogue_helpfulness.md)           |
| G-Eval                          | 可通过自定义指令配置的、任务无关的评审                            | [G-Eval](g_eval.md)                                       |
| Hallucination                   | 使用 LLM 评审检测缺乏依据或幻觉性的说法                           | [Hallucination](hallucination.md)                         |
| LLM Juries Judge                | 对多个评审指标的分数取平均以实现集成打分                          | [LLM Juries](llm_juries.md)                               |
| Meaning Match                   | 评估输出与标准答案之间的语义等价性                                | [Meaning Match](meaning_match.md)                         |
| Moderation                      | 标记助手回复中的安全或政策违规                                    | [Moderation](moderation.md)                               |
| Prompt Uncertainty Judge        | 检测提示词中可能使 LLM 困惑的歧义                                 | [Prompt Diagnostics](prompt_diagnostics.md)               |
| QA Relevance Judge              | 判断答案是否直接回答了用户的问题                                  | [QA Relevance](g_eval.md#qa-relevance-评审)              |
| Structured Output Compliance    | 检查结构化响应的 JSON 或 schema 遵循情况                          | [Structured Output](structure_output_compliance.md)       |
| Summarization Coherence Judge   | 评价摘要的结构与连贯性                                            | [Summarization Coherence](summarization_coherence.md)     |
| Summarization Consistency Judge | 检查摘要是否忠实于原文                                            | [Summarization Consistency](summarization_consistency.md) |
| Trajectory Accuracy             | 为智能体轨迹与期望步骤的接近程度打分                              | [Trajectory Accuracy](trajectory_accuracy.md)             |
| Usefulness                      | 评价答案对用户的有用程度                                          | [Usefulness](usefulness.md)                               |

### 对话 LLM 作为评审指标

| 指标                         | 描述                                                        | 文档                                                                                                      |
| ---------------------------- | ----------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| Conversational Coherence     | 评估对话滑动窗口内的连贯性                                  | [Conversational Coherence](conversation_threads_metrics.md#conversationalcoherencemetric) |
| Session Completeness Quality | 检查会话期间用户目标是否得到满足                            | [Session Completeness](conversation_threads_metrics.md#sessioncompletenessquality)        |
| User Frustration             | 估计用户感到沮丧的可能性                                    | [User Frustration](conversation_threads_metrics.md#userfrustrationmetric)                 |

## 自定义 LLM 作为评审指标

默认情况下，Opik 使用 OpenAI 的 GPT-5-nano 作为评估其他 LLM 输出的 LLM。不过，你可以通过指定不同的 `model` 参数轻松切换到其他 LLM 提供商。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import Hallucination

metric = Hallucination(model="bedrock/us.anthropic.claude-sonnet-4-6")

metric.score(
input="What is the capital of France?",
output="The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
)

```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Hallucination } from 'opik';
import { openai } from '@ai-sdk/openai';

// Using model ID string (simplest approach)
const metric1 = new Hallucination({ model: 'gpt-4o' });
const metric2 = new Hallucination({ model: 'claude-sonnet-4-6' });
const metric3 = new Hallucination({ model: 'gemini-2.0-flash' });

// With generation parameters (temperature, seed, maxTokens)
const metric4 = new Hallucination({
  model: 'gpt-4o',
  temperature: 0.3,
  seed: 42
});

// Using custom LanguageModel instance for provider-specific configuration
const customModel = openai('gpt-4o', {
  structuredOutputs: true
});
const metric5 = new Hallucination({ model: customModel });

// Score using the metric
await metric4.score({
    input: "What is the capital of France?",
    output: "The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
});
```

对于 **Python**，此功能基于 LiteLLM 框架。你可以在 [LiteLLM Providers](https://docs.litellm.ai/docs/providers) 指南中找到受支持 LLM 提供商的完整列表及其配置方式。

对于 **TypeScript**，SDK 与 Vercel AI SDK 集成。为简单起见，你可以使用模型 ID 字符串；如需高级配置，则使用 LanguageModel 实例。更多详情请参阅[模型文档](../../reference/typescript-sdk/evaluation/models.md)。