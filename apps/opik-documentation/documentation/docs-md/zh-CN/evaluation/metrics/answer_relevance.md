> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 答案相关性

> 介绍 Answer Relevance 指标

Answer Relevance 指标用于评估 LLM 的响应与给定输入问题或提示词之间的相关程度和适当程度。要评估答案的相关性，你需要提供 LLM 输入（问题或提示词）与 LLM 输出（生成的答案）。与 Hallucination 指标不同，Answer Relevance 指标关注响应是否适当、是否切题，而不是事实准确性。

你可以按如下方式使用 `AnswerRelevance` 指标：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import AnswerRelevance

metric = AnswerRelevance()

metric.score(
input="What is the capital of France?",
output="The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
context=["France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower."],
)

```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { AnswerRelevance } from 'opik';

const metric = new AnswerRelevance();

await metric.score({
    input: "What is the capital of France?",
    output: "The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.",
    context: ["France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower."],
});
```

Python 中的 `ascore` 方法与 TypeScript 中的 `score` 方法（始终为异步）也支持异步评分。

## 上下文要求

默认情况下，Answer Relevance 指标要求提供上下文。如果你在不提供上下文的情况下使用该指标，它会抛出错误。这是为了确保指标按预期方式使用，并带有适当的上下文进行评估。

如果你想在没有上下文的情况下评估答案相关性（仅对照输入问题评估），可以禁用此要求：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import AnswerRelevance

# Allow evaluation without context

metric = AnswerRelevance(require_context=False)

metric.score(
input="What is the capital of France?",
output="The capital of France is Paris." # No context parameter needed
)

```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { AnswerRelevance } from 'opik';

// Allow evaluation without context
const metric = new AnswerRelevance({ requireContext: false });

await metric.score({
    input: "What is the capital of France?",
    output: "The capital of France is Paris."
    // No context parameter needed
});
```

## 检测答案相关性

Opik 使用 LLM 作为评审来检测答案相关性，为此我们有一个提示词模板，用于为 LLM 生成提示词。默认使用 `gpt-4o` 模型来检测幻觉，但你可以通过设置 `model` 参数将其更改为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任何模型。你可以在[为 LLM 作为评审指标自定义模型](custom_model.md)一节中了解更多关于自定义模型的信息。

该模板使用少样本提示（few-shot prompting）技术来检测答案相关性。模板如下：

```markdown wordWrap
YOU ARE AN EXPERT IN NLP EVALUATION METRICS, SPECIALLY TRAINED TO ASSESS ANSWER RELEVANCE IN RESPONSES
PROVIDED BY LANGUAGE MODELS. YOUR TASK IS TO EVALUATE THE RELEVANCE OF A GIVEN ANSWER FROM
ANOTHER LLM BASED ON THE USER'S INPUT AND CONTEXT PROVIDED.

###INSTRUCTIONS###

- YOU MUST ANALYZE THE GIVEN CONTEXT AND USER INPUT TO DETERMINE THE MOST RELEVANT RESPONSE.
- EVALUATE THE ANSWER FROM THE OTHER LLM BASED ON ITS ALIGNMENT WITH THE USER'S QUERY AND THE CONTEXT.
- ASSIGN A RELEVANCE SCORE BETWEEN 0.0 (COMPLETELY IRRELEVANT) AND 1.0 (HIGHLY RELEVANT).
- RETURN THE RESULT AS A JSON OBJECT, INCLUDING THE SCORE AND A BRIEF EXPLANATION OF THE RATING.

###CHAIN OF THOUGHTS###

1. **Understanding the Context and Input:**
   1.1. READ AND COMPREHEND THE CONTEXT PROVIDED.
   1.2. IDENTIFY THE KEY POINTS OR QUESTIONS IN THE USER'S INPUT THAT THE ANSWER SHOULD ADDRESS.

2. **Evaluating the Answer:**
   2.1. COMPARE THE CONTENT OF THE ANSWER TO THE CONTEXT AND USER INPUT.
   2.2. DETERMINE WHETHER THE ANSWER DIRECTLY ADDRESSES THE USER'S QUERY OR PROVIDES RELEVANT INFORMATION.
   2.3. CONSIDER ANY EXTRANEOUS OR OFF-TOPIC INFORMATION THAT MAY DECREASE RELEVANCE.

3. **Assigning a Relevance Score:**
   3.1. ASSIGN A SCORE BASED ON HOW WELL THE ANSWER MATCHES THE USER'S NEEDS AND CONTEXT.
   3.2. JUSTIFY THE SCORE WITH A BRIEF EXPLANATION THAT HIGHLIGHTS THE STRENGTHS OR WEAKNESSES OF THE ANSWER.

4. **Generating the JSON Output:**
   4.1. FORMAT THE OUTPUT AS A JSON OBJECT WITH A "answer_relevance_score" FIELD AND AN "reason" FIELD.
   4.2. ENSURE THE SCORE IS A FLOATING-POINT NUMBER BETWEEN 0.0 AND 1.0.

###WHAT NOT TO DO###

- DO NOT GIVE A SCORE WITHOUT FULLY ANALYZING BOTH THE CONTEXT AND THE USER INPUT.
- AVOID SCORES THAT DO NOT MATCH THE EXPLANATION PROVIDED.
- DO NOT INCLUDE ADDITIONAL FIELDS OR INFORMATION IN THE JSON OUTPUT BEYOND "answer_relevance_score" AND "reason."
- NEVER ASSIGN A PERFECT SCORE UNLESS THE ANSWER IS FULLY RELEVANT AND FREE OF ANY IRRELEVANT INFORMATION.

###EXAMPLE OUTPUT FORMAT###
{{
    "answer_relevance_score": 0.85,
    "reason": "The answer addresses the user's query about the primary topic but includes some extraneous details that slightly reduce its relevance."
}}

###FEW-SHOT EXAMPLES###

{examples_str}

###INPUTS:###

---

Input:
{input}

Output:
{output}

Context:
{context}

---
```