> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 对话指标

> 介绍与对话线程评分相关的指标

对话指标可用于对 Opik 通过多个 Trace 收集的对话线程质量进行评分。当你需要分析助手在多轮交互中的表现时，它们也适用于源自 Opik 之外的对话。

Opik 提供两大类对话指标：

1. **对话级启发式指标** —— 检查对话记录本身的轻量分析（例如知识保留或退化）。当你只有生产对话、没有黄金参考答案时使用它们。
2. **LLM 作为评审的对话指标** —— 调用 LLM 对对话质量、用户目标完成情况或最新助手回复中的风险进行推理。

## 对话级启发式指标

| Metric                         | Description                                                                    |
| ------------------------------ | ------------------------------------------------------------------------------ |
| KnowledgeRetentionMetric       | 检查最后的助手回复是否保留了用户早先提供的事实。 |
| ConversationDegenerationMetric | 检测整段对话中的重复与退化模式。          |

### Knowledge Retention 指标

`KnowledgeRetentionMetric` 作用于一段对话，比较最后一条助手消息在多大程度上保留了用户早先注入的事实。这对于应当遵守指令或保持重要约束的智能体护栏很有用。

```python wordWrap
from opik.evaluation.metrics import KnowledgeRetentionMetric

metric = KnowledgeRetentionMetric(turns_to_consider=5)
score = metric.score(conversation=my_thread)
print(score.value, score.reason)
```

### Conversation Degeneration 指标

`ConversationDegenerationMetric` 检测整段对话中的重复短语、缺乏变化或低熵回复。它是防止模型陷入循环或中断对话的轻量护栏。

每个助手轮次都会得到 `0.0` 到 `1.0` 之间的分数，由四个等权信号构成：重复的 n-gram、与上一条回复的重叠、已知的兜底短语以及较低的词汇多样性。指标值是各轮次中的最高分，逐轮明细位于 `metadata["per_turn"]` 中。没有词语的回复（例如 `"..."` 或只有空白字符）会按单词回复评分，并标记为 `is_wordless: 1.0`。在将下一条回复与上一条比较时会跳过该回复，因此由填充内容中断的循环仍能被检测到。

```python wordWrap
from opik.evaluation.metrics import ConversationDegenerationMetric

metric = ConversationDegenerationMetric()
score = metric.score(conversation=my_thread)
```

## LLM 作为评审的对话指标

| Metric                                     | Description                                                               |
| ------------------------------------------ | ------------------------------------------------------------------------- |
| ConversationalCoherenceMetric              | 评估对话滑动窗口内的连贯性与相关性。 |
| SessionCompletenessQuality                 | 检查用户的高层目标是否得到满足。                |
| UserFrustrationMetric                      | 估计用户在整个交互过程中的沮丧程度。             |
| ConversationComplianceRiskMetric           | 将 Compliance Risk 评审器应用于最后一条助手回复。         |
| ConversationDialogueHelpfulnessMetric      | 评价最终助手回复的有用程度。                           |
| ConversationQARelevanceMetric              | 检查最终回答是否回应了用户的请求。             |
| ConversationSummarizationConsistencyMetric | 评价对话摘要与对话记录的忠实程度。          |
| ConversationSummarizationCoherenceMetric   | 评价对话摘要的结构与流畅性。                  |
| ConversationPromptPerplexityMetric         | 在对话层面估计提示词的难度。                    |
| ConversationPromptUncertaintyMetric        | 标记线程评估中的歧义提示词。                          |

这些指标基于使用 LLM 评估用户与助手之间对话轮次的思想。Opik 提供了提示词模板，为你封装对话记录、评判标准与评估步骤。默认使用 `gpt-5-nano` 模型评估回复，但你可以通过设置 `model` 参数切换到任何 LiteLLM 支持的后端。你可以在[为 LLM 作为评审的指标自定义模型](custom_model.md)指南中了解更多。

> **提示**
>
> 上面列出的基于 GEval 的对话适配器位于
> `opik.evaluation.metrics.conversation.llm_judges.g_eval_wrappers` 模块中。它们接受与其底层评审器相同的关键字参数（例如 `model`、`temperature`）。更深入的演练请参阅
> [对话级 GEval 指标](g_eval_conversation_metrics.md)。

> **提示**
>
> 需要在对话中计算 BLEU、ROUGE 或 METEOR 等基于参考的分数？
> 自行组合 `ConversationThreadMetric`，并直接复用单轮启发式指标
> （`SentenceBLEU`、`ROUGE`、`METEOR`）。

### ConversationalCoherenceMetric

`ConversationalCoherenceMetric` 评估对话的逻辑流畅性。它构建轮次的滑动窗口，并请 LLM 评价最后一条助手消息是否连贯且相关。它返回 0.0 到 1.0 之间的分数，并可选择返回详细原因。

**`对话连贯性示例`**

```python title="Conversational coherence example" wordWrap
from opik.evaluation.metrics import ConversationalCoherenceMetric

conversation = [
    {
        "role": "user",
        "content": "I need to book a flight to New York and find a hotel.",
    },
    {
        "role": "assistant",
        "content": "I can help you with that. For flights to New York, what dates are you looking to travel?",
    },
    {
        "role": "user",
        "content": "Next weekend, from Friday to Sunday.",
    },
    {
        "role": "assistant",
        "content": "Great! I recommend checking airlines like Delta, United, or JetBlue for flights to New York next weekend. For hotels, what's your budget range and preferred location in New York?",
    },
    {
        "role": "user",
        "content": "Around $200 per night, preferably in Manhattan.",
    },
    {
        "role": "assistant",
        "content": "For Manhattan hotels around $200/night, you might want to look at options like Hotel Beacon, Pod 51, or CitizenM Times Square. These are well-rated options in that price range. Would you like more specific recommendations for any of these?",
    },
]

metric = ConversationalCoherenceMetric(model="gpt-5-nano", window_size=8, include_reason=True)
result = metric.score(conversation)
print(result.value)
print(result.reason)
```

### SessionCompletenessQuality

`SessionCompletenessQuality` 衡量一段对话是否满足了用户的顶层目标。该指标请 LLM 从线程中提取意图、判断完成情况并汇总结果。

**`会话完整性示例`**

```python title="Session completeness example" wordWrap
from opik.evaluation.metrics import SessionCompletenessQuality

conversation = [
    {
        "role": "user",
        "content": "I need to book a flight to New York and find a hotel.",
    },
    {
        "role": "assistant",
        "content": "I can help you with that. For flights to New York, what dates are you looking to travel?",
    },
    {
        "role": "user",
        "content": "Next weekend, from Friday to Sunday.",
    },
    {
        "role": "assistant",
        "content": "Great! I recommend checking airlines like Delta, United, or JetBlue for flights to New York next weekend. For hotels, what's your budget range and preferred location in New York?",
    },
    {
        "role": "user",
        "content": "Around $200 per night, preferably in Manhattan.",
    },
    {
        "role": "assistant",
        "content": "For Manhattan hotels around $200/night, you might want to look at options like Hotel Beacon, Pod 51, or CitizenM Times Square. These are well-rated options in that price range. Would you like more specific recommendations for any of these?",
    },
]

metric = SessionCompletenessQuality(model="gpt-5-nano")
result = metric.score(conversation)
print(result.value)
print(result.reason)
```

### UserFrustrationMetric

`UserFrustrationMetric` 估计用户感到沮丧的可能性（例如因为重复或请求被忽略）。它借助 LLM 扫描对话窗口，并报告 0.0（不沮丧）到 1.0（非常沮丧）之间的值。

**`用户沮丧示例`**

```python title="User frustration example" wordWrap
from opik.evaluation.metrics import UserFrustrationMetric

conversation = [
    {
        "role": "user",
        "content": "How do I center a div using CSS?",
    },
    {
        "role": "assistant",
        "content": "There are many ways to center elements in CSS.",
    },
    {
        "role": "user",
        "content": "Okay... can you show me one?",
    },
    {
        "role": "assistant",
        "content": "Sure. It depends on the context — are you centering horizontally, vertically, or both?",
    },
    {
        "role": "user",
        "content": "Both. Just give me a basic example.",
    },
    {
        "role": "assistant",
        "content": "Alright. You can use flexbox, grid, or margin auto. All of them work well.",
    },
    {
        "role": "user",
        "content": "Could you please just write the code?",
    },
    {
        "role": "assistant",
        "content": "Here’s one way: set the container to display:flex and then add justify-content and align-items so the child centers both ways.",
    },
    {
        "role": "user",
        "content": "But this doesn’t even center anything! This is incomplete.",
    },
    {
        "role": "assistant",
        "content": "You're right. You also need `justify-content` and `align-items`.",
    },
]

metric = UserFrustrationMetric(include_reason=True, model="gpt-5-nano")
result = metric.score(conversation)
print(result.value)
print(result.reason)
```

### 使用检索到的上下文

`ConversationalCoherenceMetric` 是**上下文感知**的。当某条智能体消息携带生成它时所用的文档时，这些文档会显示在该消息旁边供评审器查看，因此它能看到每个回答以及智能体撰写该回答时可用的材料。指标衡量的内容不变——每个轮次仍按回答是否与前序轮次相关来评判。可以通过 [`evaluate_threads`](../evaluate_threads.md) 的 `trace_context_transform` 参数填充这些文档，或在 `context` 键下直接将它们附加到智能体消息上：

**`上下文感知连贯性示例`**

```python title="Context-aware coherence example" wordWrap
from opik.evaluation.metrics import ConversationalCoherenceMetric

conversation = [
    {
        "role": "user",
        "content": "What is the fee for going overdrawn?",
    },
    {
        "role": "assistant",
        "content": "It is 5% of the overdrawn amount, charged monthly.",
        "context": ["The overdraft fee is 5% of the overdrawn amount, charged monthly."],
    },
]

metric = ConversationalCoherenceMetric(model="gpt-5-nano")
result = metric.score(conversation)
print(result.value)
```

如果一个窗口内没有任何消息携带文档，则使用原始提示词进行评估，因此不带上下文的对话得分与之前完全一致。

> **注意**
>
> 这些文档用于辅助相关性判断；它们不会与回答进行事实核对。如果你需要知道回答是否得到其文档的*支持*，请使用
> [`Hallucination`](hallucination.md) 对底层 Trace 评分，或编写一个读取 `context` 键的
> [自定义对话指标](custom_conversation_metric.md)。

## 后续步骤

* 进一步了解[对话线程评估](../evaluate_threads.md)
* 学习如何创建[自定义对话指标](custom_conversation_metric.md)