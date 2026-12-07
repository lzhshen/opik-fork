> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估线程

当你使用支持 LLM 智能体的框架运行多轮对话时，Opik 集成会
自动使用适合各框架的参数，将相关的 Trace 归组为对话线程。

本指南将带你了解如何在 Opik 中使用
Python SDK 的 `evaluate_threads` 函数来评估和优化对话线程。

> **注意**
>
> 完整的 API 参考文档，请参阅 [`evaluate_threads` API reference](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/evaluate_threads.html)。

## 使用 Python SDK

Python SDK 提供了一种简单高效的方式，使用
`evaluate_threads` 函数来评估和优化对话线程。该函数允许你指定过滤字符串以选择要评估的特定线程、
指定要应用到每个线程的指标列表，并返回一个包含评估结果和反馈分数的
`ThreadsEvaluationResult` 对象。

最重要的是，该函数**会自动将反馈分数上传到 Opik 中你的 Trace！**
因此，评估完成后，你还可以[在 UI 中查看结果](#使用-opik-ui-查看结果)。

要运行线程评估，你可以使用以下代码：

```python wordWrap
from opik.evaluation import evaluate_threads
from opik.evaluation.metrics import ConversationalCoherenceMetric, UserFrustrationMetric

# Initialize the evaluation metrics
conversation_coherence_metric = ConversationalCoherenceMetric()
user_frustration_metric = UserFrustrationMetric()

# Run the threads evaluation
results = evaluate_threads(
    project_name="ai_team",
    filter_string='id = "0197ad2a"',
    eval_project_name="ai_team_evaluation",
    metrics=[
        conversation_coherence_metric,
        user_frustration_metric,
    ],
    trace_input_transform=lambda x: x["input"],
    trace_output_transform=lambda x: x["output"],
)
```

> **提示**
>
> 想要创建自定义的对话指标？请查看[自定义对话指标指南](metrics/custom_conversation_metric.md)，了解如何构建用于评估多轮对话的专用指标。

### 理解转换参数

线程由多个 Trace 组成，每个 Trace 都有输入和输出。实际上，这些通常包含用户消息和智能体响应。然而，Trace 的输入和输出很少只是简单的字符串——它们通常是复杂的数据结构，其确切格式取决于你所使用的智能体框架。

为了处理这种复杂性，你需要提供 `trace_input_transform` 和 `trace_output_transform` 函数。这些是**关键参数**，用于告诉 Opik 如何从框架特定的 Trace 结构中提取实际的消息内容。

#### 为什么需要转换函数

不同的智能体框架对 Trace 数据的组织方式各不相同：

* **LangChain** 可能将消息存储为 `{"messages": [{"content": "..."}]}`
* **CrewAI** 可能使用 `{"task": {"description": "..."}}`
* **自定义实现** 可以是你定义的任何结构

如果没有转换函数，Opik 就不知道在 Trace 数据中的何处查找实际的用户问题和智能体响应。

#### 转换函数如何工作

借助这些函数，Opik 评估引擎会将你选择用于评估的线程转换为所有 Opik 线程评估指标所期望的标准格式：

```json wordWrap
[
    {
        "role": "user",
        "content": "input string from trace 1"
    },
    {
        "role": "assistant",
        "content": "output string from trace 1"
    },
    {
        "role": "user",
        "content": "input string from trace 2"
    },
    {
        "role": "assistant",
        "content": "output string from trace 2"
    }
]
```

**示例：**

如果你的 Trace 输入具有以下结构：

```json wordWrap
{
    "content": {
        "user_question": "Tell me about your service?"
    },
    "metadata": {...}
}
```

那么你的 `trace_input_transform` 应该是：

```python wordWrap
lambda x: x["content"]["user_question"]
```

> **提示**
>
> 因为 Trace 格式不一致而不想处理转换？试试基于 LLM 的转换，语言模型很擅长这个！。

#### 评估带检索上下文的 RAG 智能体

相关性（relevance）和忠实性（faithfulness）指标需要知道智能体的回答基于什么内容。如果你的智能体
会检索文档，请传入第三个转换函数 `trace_context_transform` 来提取它们：

```python wordWrap
from opik.evaluation import evaluate_threads
from opik.evaluation.metrics import ConversationalCoherenceMetric

results = evaluate_threads(
    project_name="rag_chatbot",
    filter_string='id = "0197ad2a"',
    eval_project_name="rag_chatbot_evaluation",
    metrics=[ConversationalCoherenceMetric()],
    trace_input_transform=lambda x: x["input"],
    trace_output_transform=lambda x: x["output"],
    trace_context_transform=lambda trace: trace.metadata["retrieved_docs"],
)
```

与其他两个转换函数不同（它们接收 `trace.input` 和 `trace.output`），`trace_context_transform`
接收的是**整个 Trace 对象**，因为检索到的文档可以记录在任何位置——在
`trace.metadata`、`trace.output` 或 `trace.input` 中。它应返回字符串列表，或者对没有上下文的轮次
返回 `None`。

提取到的上下文会附加到同一 Trace 产生的智能体消息上：

```json wordWrap
[
    {
        "role": "user",
        "content": "input string from trace 1"
    },
    {
        "role": "assistant",
        "content": "output string from trace 1",
        "context": ["document retrieved for trace 1"]
    }
]
```

> **注意**
>
> `ConversationalCoherenceMetric` 能感知上下文：检索到的文档会作为背景展示给其评审，
> 因此它能做出更明智的相关性判断——它所衡量的内容并未改变。不需要上下文的指标会忽略它，
> 并且内置提示词会显式渲染 `role` 和 `content`，所以添加上下文转换不会改变它们的分数。如果你编写
> 自己的上下文感知指标，请在该指标上设置相应属性——请参阅[自定义对话指标指南](metrics/custom_conversation_metric.md)。

#### 使用过滤字符串

`evaluate_threads` 函数接受一个过滤字符串作为参数。该字符串用于选择应被评估的线程。例如，如果你只想评估具有特定 ID 的线程，可以使用以下过滤字符串：

```python wordWrap
filter_string='id = "0197ad2a"'
```

你可以使用 `AND` 运算符组合多个过滤字符串。例如，如果你只想评估具有特定 ID 且创建于某个日期之后的线程，可以使用以下过滤字符串：

```python wordWrap
filter_string='id = "0197ad2a" AND start_time > "2024-01-01T00:00:00Z"'
```

**支持的过滤字段与运算符**

`evaluate_threads` 函数使用 Opik 查询语言（OQL）在 `filter_string` 中支持以下过滤字段。
所有字段和运算符与 `search_traces` 和 `search_spans` 支持的相同，但 `comments` 除外，`search_spans` 不支持它：

| 字段                      | 类型       | 运算符                                                                      |
| ------------------------- | ---------- | --------------------------------------------------------------------------- |
| `id`                      | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `name`                    | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `created_by`              | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `thread_id`               | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `type`                    | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `model`                   | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `provider`                | String     | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `status`                  | String     | `=`, `contains`, `not_contains`                                             |
| `start_time`              | DateTime   | `=`, `>`, `<`, `>=`, `<=`                                                   |
| `end_time`                | DateTime   | `=`, `>`, `<`, `>=`, `<=`                                                   |
| `input`                   | String     | `=`, `contains`, `not_contains`                                             |
| `output`                  | String     | `=`, `contains`, `not_contains`                                             |
| `metadata`                | Dictionary | `=`, `contains`, `>`, `<`                                                   |
| `feedback_scores`         | Numeric    | `=`, `>`, `<`, `>=`, `<=`, `is_empty`, `is_not_empty`                       |
| `tags`                    | List       | `contains`                                                                  |
| `comments`                | Comments   | `is_empty`, `is_not_empty`                                                  |
| `usage.total_tokens`      | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |
| `usage.prompt_tokens`     | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |
| `usage.completion_tokens` | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |
| `duration`                | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |
| `number_of_messages`      | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |
| `total_estimated_cost`    | Numeric    | `=`, `!=`, `>`, `<`, `>=`, `<=`                                             |

**规则：**

* 字符串值必须用双引号包裹
* DateTime 字段要求 ISO 8601 格式（例如 "2024-01-01T00:00:00Z"）
* 嵌套对象使用点号表示法：`metadata.model`、`feedback_scores.accuracy`
* 多个条件可以使用 `AND` 组合（不支持 OR）

`feedback_scores` 字段是一个字典，其键是指标名称，值是指标数值。
你可以使用它根据反馈分数过滤线程。例如，如果你只想评估具有特定用户挫败感分数的线程，可以使用以下过滤字符串：

```python wordWrap
filter_string='feedback_scores.user_frustration_score >= 0.5'
```

其中 `user_frustration_score` 是用户挫败感指标的名称，`0.5` 是用于过滤的阈值。

> **提示**
>
> **最佳实践**：如果你使用 SDK 进行线程评估，可以通过设置带过滤条件的定时 cron 任务来实现自动化，定期为特定 Trace 生成反馈分数。

## 使用 Opik UI 查看结果

评估完成后，你可以在 Opik UI 中查看评估结果。
你不仅能看到分值的数值，还能看到这些数值背后的 LLM 评审推理过程！

![](../../_assets/images/c8505e69284f-6b7603f6d8a51f6626f5337fb2e4af1e785fe6e2bffc86e1473d60b20de08ba0.webp)

> **注意**
>
> **SDK 评估与手动反馈：**
>
> * 使用 SDK 的 `evaluate_threads` 函数时，只会评估标记为 "inactive"（在冷却期之后）的线程。这确保你评分的对话是完整的。
> * 你可以随时通过 UI 或 API 手动为任何线程添加反馈分数，无论其状态如何。
> * 对于线程级在线评估规则（自动评分），Opik 会在最后一次活动之后等待一段可配置的 "cooldown period"，然后运行规则。

## 线程的多值反馈分数

**基于团队的线程评估**使多个评估者能够独立地为对话线程评分，从而更可靠地评估多轮对话的质量。

**线程评估的主要优势：**

* **对话复杂度评分** —— 多个评审者可以在对话轮次中评估不同方面，如连贯性、用户满意度和目标完成情况
* **减少评估偏差** —— 通过团队共识缓解个人在判断对话质量时的主观性
* **线程特定指标** —— 团队可以协作评估对话特有的方面，如挫败感程度、话题漂移和问题解决成功率

这种协作方法对对话线程尤其有价值，因为对话质量、上下文保持和用户体验评估往往需要多位专家的视角。

## 后续步骤

关于可用于为对话线程评分的指标的更多细节，请参阅
[对话指标](metrics/conversation_threads_metrics.md)页面。

你还可以定义自定义指标来评估对话线程，包括
LLM-as-a-Judge（LLM-J）推理指标，如下文所述：
[自定义对话指标指南](metrics/custom_conversation_metric.md)。