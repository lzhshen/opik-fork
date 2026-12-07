> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Overview

> Describes all the built-in evaluation metrics provided by Opik

# Overview

Opik provides a set of built-in evaluation metrics that you can mix and match to evaluate LLM behaviour. These metrics are broken down into two main categories:

1. **Heuristic metrics** – deterministic checks that rely on rules, statistics, or classical NLP algorithms.
2. **LLM as a Judge metrics** – delegate scoring to an LLM so you can capture semantic, task-specific, or conversation-level quality signals.

Heuristic metrics are ideal when you need reproducible checks such as exact matching, regex validation, or similarity scores against a reference. LLM as a Judge metrics are useful when you want richer qualitative feedback (hallucination detection, helpfulness, summarisation quality, regulatory risk, etc.).

## Built-in metrics

### Heuristic metrics

| Metric             | Description                                                                 | Documentation                                                                  |
| ------------------ | --------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| BERTScore          | Contextual embedding similarity score                                       | [BERTScore](heuristic_metrics.md#bertscore)                   |
| ChrF               | Character n-gram F-score (chrF / chrF++)                                    | [ChrF](heuristic_metrics.md#chrf)                             |
| Contains           | Checks whether the output contains a specific substring                     | [Contains](heuristic_metrics.md#contains)                     |
| Corpus BLEU        | Computes corpus-level BLEU across multiple outputs                          | [CorpusBLEU](heuristic_metrics.md#bleu)                       |
| Equals             | Checks if the output exactly matches an expected string                     | [Equals](heuristic_metrics.md#equals)                         |
| GLEU               | Estimates grammatical fluency for candidate sentences                       | [GLEU](heuristic_metrics.md#gleu)                             |
| IsJson             | Validates that the output can be parsed as JSON                             | [IsJson](heuristic_metrics.md#isjson)                         |
| JSDivergence       | Jensen–Shannon similarity between token distributions                       | [JSDivergence](heuristic_metrics.md#jsdivergence)             |
| JSDistance         | Raw Jensen–Shannon divergence                                               | [JSDistance](heuristic_metrics.md#jsdistance)                 |
| KLDivergence       | Kullback–Leibler divergence with smoothing                                  | [KLDivergence](heuristic_metrics.md#kldivergence)             |
| Language Adherence | Verifies output language code                                               | [Language Adherence](heuristic_metrics.md#language-adherence) |
| Levenshtein        | Calculates the normalized Levenshtein distance between output and reference | [Levenshtein](heuristic_metrics.md#levenshteinratio)          |
| Readability        | Reports Flesch Reading Ease and FK grade                                    | [Readability](heuristic_metrics.md#readability)               |
| RegexMatch         | Checks if the output matches a specified regular expression pattern         | [RegexMatch](heuristic_metrics.md#regexmatch)                 |
| ROUGE              | Calculates ROUGE variants (rouge1/2/L/Lsum/W)                               | [ROUGE](heuristic_metrics.md#rouge)                           |
| Sentence BLEU      | Computes a BLEU score for a single output against one or more references    | [SentenceBLEU](heuristic_metrics.md#bleu)                     |
| Sentiment          | Scores sentiment using VADER                                                | [Sentiment](heuristic_metrics.md#sentiment)                   |
| Spearman Ranking   | Spearman's rank correlation                                                 | [Spearman Ranking](heuristic_metrics.md#spearman-ranking)     |
| Tone               | Flags tone issues such as shouting or negativity                            | [Tone](heuristic_metrics.md#tone)                             |

### Conversation heuristic metrics

| Metric              | Description                                                                     | Documentation                                                                                      |
| ------------------- | ------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| DegenerationC       | Detects repetition and degeneration patterns over a conversation                | [DegenerationC](conversation_threads_metrics.md#conversation-degeneration-metric) |
| Knowledge Retention | Checks whether the last assistant reply preserves user facts from earlier turns | [Knowledge Retention](conversation_threads_metrics.md#knowledge-retention-metric) |

### LLM as a Judge metrics

| Metric                          | Description                                                       | Documentation                                                              |
| ------------------------------- | ----------------------------------------------------------------- | -------------------------------------------------------------------------- |
| Agent Task Completion Judge     | Checks whether an agent fulfilled its assigned task               | [Agent Task Completion](agent_task_completion.md)         |
| Agent Tool Correctness Judge    | Evaluates whether an agent used tools correctly                   | [Agent Tool Correctness](agent_tool_correctness.md)       |
| Answer Relevance                | Checks whether the answer stays on-topic with the question        | [Answer Relevance](answer_relevance.md)                   |
| Compliance Risk Judge           | Identifies non-compliant or high-risk statements                  | [Compliance Risk](compliance_risk.md)                     |
| Context Precision               | Ensures the answer only uses relevant context                     | [Context Precision](context_precision.md)                 |
| Context Recall                  | Measures how well the answer recalls supporting context           | [Context Recall](context_recall.md)                       |
| Dialogue Helpfulness Judge      | Evaluates how helpful an assistant reply is in a dialogue         | [Dialogue Helpfulness](dialogue_helpfulness.md)           |
| G-Eval                          | Task-agnostic judge configurable with custom instructions         | [G-Eval](g_eval.md)                                       |
| Hallucination                   | Detects unsupported or hallucinated claims using an LLM judge     | [Hallucination](hallucination.md)                         |
| LLM Juries Judge                | Averages scores from multiple judge metrics for ensemble scoring  | [LLM Juries](llm_juries.md)                               |
| Meaning Match                   | Evaluates semantic equivalence between output and ground truth    | [Meaning Match](meaning_match.md)                         |
| Moderation                      | Flags safety or policy violations in assistant responses          | [Moderation](moderation.md)                               |
| Prompt Uncertainty Judge        | Detects ambiguity in prompts that may confuse LLMs                | [Prompt Diagnostics](prompt_diagnostics.md)               |
| QA Relevance Judge              | Determines whether an answer directly addresses the user question | [QA Relevance](g_eval.md#qa-relevance-judge)              |
| Structured Output Compliance    | Checks JSON or schema adherence for structured responses          | [Structured Output](structure_output_compliance.md)       |
| Summarization Coherence Judge   | Rates the structure and coherence of a summary                    | [Summarization Coherence](summarization_coherence.md)     |
| Summarization Consistency Judge | Checks if a summary stays faithful to the source                  | [Summarization Consistency](summarization_consistency.md) |
| Trajectory Accuracy             | Scores how closely agent trajectories follow expected steps       | [Trajectory Accuracy](trajectory_accuracy.md)             |
| Usefulness                      | Rates how useful the answer is to the user                        | [Usefulness](usefulness.md)                               |

### Conversation LLM as a Judge metrics

| Metric                       | Description                                                 | Documentation                                                                                              |
| ---------------------------- | ----------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| Conversational Coherence     | Evaluates coherence across sliding windows of a dialogue    | [Conversational Coherence](conversation_threads_metrics.md#conversationalcoherencemetric) |
| Session Completeness Quality | Checks whether user goals were satisfied during the session | [Session Completeness](conversation_threads_metrics.md#sessioncompletenessquality)        |
| User Frustration             | Estimates the likelihood a user was frustrated              | [User Frustration](conversation_threads_metrics.md#userfrustrationmetric)                 |

## Customizing LLM as a Judge metrics

By default, Opik uses GPT-5-nano from OpenAI as the LLM to evaluate the output of other LLMs. However, you can easily switch to another LLM provider by specifying a different `model` parameter.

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

For **Python**, this functionality is based on LiteLLM framework. You can find a full list of supported LLM providers and how to configure them in the [LiteLLM Providers](https://docs.litellm.ai/docs/providers) guide.

For **TypeScript**, the SDK integrates with the Vercel AI SDK. You can use model ID strings for simplicity or LanguageModel instances for advanced configuration. See the [Models documentation](../../reference/typescript-sdk/evaluation/models.md) for more details.