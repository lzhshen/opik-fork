> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Hallucination 指标

> 介绍 Hallucination 指标

幻觉指标用于检查 LLM 响应中是否包含任何幻觉信息。为了检查幻觉，你需要提供 LLM 输入和 LLM 输出。如果提供了上下文，它也会被用于检查幻觉。

## 如何使用 Hallucination 指标

你可以按如下方式使用 `Hallucination` 指标：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import Hallucination

metric = Hallucination()

metric.score(
input="What is the capital of France?",
output="The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
)

```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Hallucination } from 'opik';

const metric = new Hallucination();

await metric.score({
    input: "What is the capital of France?",
    output: "The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
});
```

如果希望基于上下文检查幻觉，你也可以把上下文传给 `score` 方法：

**`Python`**

```python title="Python" language="python" wordWrap
metric.score(
    input="What is the capital of France?",
    output="The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
    context=["France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower."],
)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
await metric.score({
  input: "What is the capital of France?",
  output:
    "The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
  context: [
    "France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower.",
  ],
});
```

Python 中的 `ascore` 方法和 TypeScript 中的 `score` 方法（始终为异步）也支持异步评分。

> **提示**
>
> 幻觉分数为 `0` 或 `1`。分数为 `0` 表示未检测到幻觉，分数为 `1`
> 表示检测到幻觉。

## Hallucination 提示词

Opik 使用 LLM 作为评审来检测幻觉，为此我们使用一个提示词模板来生成给 LLM 的提示词。默认使用 `gpt-4o` 模型检测幻觉，但你可以通过设置 `model` 参数将其改为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任何模型。你可以在 [为 LLM 作为评审指标自定义模型](custom_model.md) 一节中了解有关自定义模型的更多信息。

该模板使用少样本（few-shot）提示技术来检测幻觉。模板如下：

```markdown wordWrap
You are an expert judge tasked with evaluating the faithfulness of an AI-generated answer to the given context. Analyze the provided INPUT, CONTEXT, and OUTPUT to determine if the OUTPUT contains any hallucinations or unfaithful information.

Guidelines:

1. The OUTPUT must not introduce new information beyond what's provided in the CONTEXT.
2. The OUTPUT must not contradict any information given in the CONTEXT.
3. The OUTPUT should not contradict well-established facts or general knowledge.
4. Ignore the INPUT when evaluating faithfulness; it's provided for context only.
5. Consider partial hallucinations where some information is correct but other parts are not.
6. Pay close attention to the subject of statements. Ensure that attributes, actions, or dates are correctly associated with the right entities (e.g., a person vs. a TV show they star in).
7. Be vigilant for subtle misattributions or conflations of information, even if the date or other details are correct.
8. Check that the OUTPUT doesn't oversimplify or generalize information in a way that changes its meaning or accuracy.

Analyze the text thoroughly and assign a hallucination score between 0 and 1, where:

- 0.0: The OUTPUT is entirely faithful to the CONTEXT
- 1.0: The OUTPUT is entirely unfaithful to the CONTEXT

{examples_str}

INPUT (for context only, not to be used for faithfulness evaluation):
{input}

CONTEXT:
{context}

OUTPUT:
{output}

It is crucial that you provide your answer in the following JSON format:
{{
    "score": <your score between 0.0 and 1.0>,
    "reason": ["reason 1", "reason 2"]
}}
Reasons amount is not restricted. Output must be JSON format only.
```