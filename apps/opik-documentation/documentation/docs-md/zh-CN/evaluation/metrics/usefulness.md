> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Usefulness

> 说明 Usefulness 指标

# Usefulness

usefulness 指标用于评估 LLM 响应在给定输入下的有用程度。它使用语言模型评估有用性，并给出 0.0 到 1.0 之间的分数，数值越高表示越有用。除分数外，它还会详细说明该分数的评定理由。

## 如何使用 Usefulness 指标

可以按如下方式使用 `Usefulness` 指标：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import Usefulness

metric = Usefulness()

result = metric.score(
input="How can I optimize the performance of my Python web application?",
output="To optimize your Python web application's performance, focus on these key areas:\n1. Database optimization: Use connection pooling, index frequently queried fields, and cache common queries\n2. Caching strategy: Implement Redis or Memcached for session data and frequently accessed content\n3. Asynchronous operations: Use async/await for I/O-bound operations to handle more concurrent requests\n4. Code profiling: Use tools like cProfile to identify bottlenecks in your application\n5. Load balancing: Distribute traffic across multiple server instances for better scalability",
)

print(result.value) # A float between 0.0 and 1.0
print(result.reason) # Explanation for the score

```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Usefulness } from 'opik';

const metric = new Usefulness();

const result = await metric.score({
    input: "How can I optimize the performance of my Python web application?",
    output: "To optimize your Python web application's performance, focus on these key areas:\n1. Database optimization: Use connection pooling, index frequently queried fields, and cache common queries\n2. Caching strategy: Implement Redis or Memcached for session data and frequently accessed content\n3. Asynchronous operations: Use async/await for I/O-bound operations to handle more concurrent requests\n4. Code profiling: Use tools like cProfile to identify bottlenecks in your application\n5. Load balancing: Distribute traffic across multiple server instances for better scalability",
});

console.log(result.value);  // A float between 0.0 and 1.0
console.log(result.reason);  // Explanation for the score
```

Python 中的 `ascore` 方法与 TypeScript 中的 `score` 方法（始终为异步）同样支持异步评分。

## 理解分数

usefulness 分数范围为 0.0 到 1.0：

* 越接近 1.0 的分数表示响应高度有用，以相关且准确的信息直接回应输入查询
* 越接近 0.0 的分数表示响应用处较小，可能偏离主题、不完整，或未能有效回应输入查询

每个分数都附带详细说明（`result.reason`），帮助你理解该分数为何被给出。

## Usefulness 提示词

Opik 使用 LLM 作为评审来评估有用性，为此我们提供了提示词模板，用于生成发送给 LLM 的提示词。默认使用 `gpt-4o` 模型评估响应，你可以通过设置 `model` 参数将其改为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任何模型。关于自定义模型的更多内容，参见 [为 LLM 作为评审指标自定义模型](custom_model.md) 一节。

模板如下：

```
You are an impartial judge tasked with evaluating the quality and usefulness of AI-generated responses.

Your evaluation should consider the following key factors:
- Helpfulness: How well does it solve the user's problem?
- Relevance: How well does it address the specific question?
- Accuracy: Is the information correct and reliable?
- Depth: Does it provide sufficient detail and explanation?
- Creativity: Does it offer innovative or insightful perspectives when appropriate?
- Level of detail: Is the amount of detail appropriate for the question?

###EVALUATION PROCESS###

1. **ANALYZE** the user's question and the AI's response carefully
2. **EVALUATE** how well the response meets each of the criteria above
3. **CONSIDER** the overall effectiveness and usefulness of the response
4. **PROVIDE** a clear, objective explanation for your evaluation
5. **SCORE** the response on a scale from 0.0 to 1.0:
   - 1.0: Exceptional response that excels in all criteria
   - 0.8: Excellent response with minor room for improvement
   - 0.6: Good response that adequately addresses the question
   - 0.4: Fair response with significant room for improvement
   - 0.2: Poor response that barely addresses the question
   - 0.0: Completely inadequate or irrelevant response

###OUTPUT FORMAT###

Your evaluation must be provided as a JSON object with exactly two fields:
- "score": A float between 0.0 and 1.0
- "reason": A brief, objective explanation justifying your score based on the criteria above

Now, please evaluate the following:

User Question: {input}
AI Response: {output}

Provide your evaluation in the specified JSON format.
```