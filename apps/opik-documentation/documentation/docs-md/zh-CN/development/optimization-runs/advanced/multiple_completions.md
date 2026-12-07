> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 多次补全（n 参数）

> 了解如何使用 n 参数，在每次评估中生成多个候选输出，通过 best-of-k 选择降低方差并提升优化效果。

优化提示词时，单样本评估可能带有噪声——一个不错的提示词可能因为 LLM 的随机性而在某次试验中表现不佳。`n` 参数让你可以**在每次评估中生成多个候选输出**并选出最佳的一个，从而引入多样性并降低评估方差。

> **信息**
>
> 自 Opik Optimizer `v3.0.0+` 起可用。

## 工作原理

当你在提示词的 `model_parameters` 中设置 `n > 1` 时，优化器会为每次评估请求 N 个补全，对每个候选打分，选出最佳者，并把所有分数记录到 Trace 中。关于 `n` 参数工作方式的完整说明见 [采样控制](n_samples.md#每个样本的多次补全n-参数)。

```mermaid
sequenceDiagram
    participant P as ChatPrompt
    participant L as LLM
    participant E as Evaluator
    participant T as Opik Trace

    P->>L: Request with n=3
    L-->>P: [choice_0, choice_1, choice_2]

    P->>E: Score each candidate
    Note over E: choice_0 → 0.7
    Note over E: choice_1 → 0.9 (best)
    Note over E: choice_2 → 0.6

    E-->>P: Select choice_1
    E->>T: Log scores & chosen_index
```

## 配置

在 `ChatPrompt.model_parameters` 中设置 `n` 参数：

```python wordWrap
from opik_optimizer import ChatPrompt

# Generate 3 candidates per evaluation, select best
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "Answer: {question}"},
    ],
    model_parameters={
        "n": 3,  # Generate 3 completions per call
        "temperature": 0.7,  # Higher temp = more variety between candidates
    },
)
```

> **信息**
>
> 更高的 `temperature` 值会增大 N 个候选之间的差异。在 `n > 1` 时可以考虑使用 `temperature: 0.7-1.0`，以最大化多样性。

> **信息**
>
> 低层辅助函数 `call_model` 与 `call_model_async` 默认只返回一个响应，
> 除非你传入 `return_all=True`。优化器在内部处理 `n`，
> 因此只有直接调用这些辅助函数时才需要 `return_all`。

## 使用场景

### 降低评估方差

单样本评估带有噪声。使用 `n=3` 时，优化器会对每个候选打分并采用最佳结果，使优化对随机性导致的失败更加稳健。

```python wordWrap
# Before: Single sample - noisy evaluation
prompt = ChatPrompt(model="gpt-4o-mini", messages=[...])
# Score might be 0.6 or 0.9 depending on luck

# After: Best-of-3 - more stable evaluation
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[...],
    model_parameters={"n": 3, "temperature": 0.8},
)
# Score reflects best achievable output
```

### Pass\@k 风格优化

受代码生成基准（pass\@k）启发，这种方式衡量的是提示词*能否*产生正确输出，而不只是它*通常*能否产生。

```python wordWrap
# Optimize for "can this prompt ever get it right?"
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[...],
    model_parameters={"n": 5},  # pass@5 style
)
```

适用于以下情况：

* 正确性比一致性更重要
* 推理时会使用多数投票或 best-of-k
* 任务方差较大（创意写作、复杂推理）

### 处理随机性任务

有些任务天然存在多个有效答案。使用 `n > 1` 可以帮助优化器找到能够生成*任意*有效答案的提示词。

```python wordWrap
# Creative task: multiple valid outputs
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[
        {"role": "user", "content": "Write a haiku about {topic}"},
    ],
    model_parameters={"n": 3, "temperature": 1.0},
)
```

## 选择策略

目前优化器支持以下选择策略：

* `best_by_metric`（默认）：用指标对每个候选打分并选出最佳者。
* `first`：选取第一个候选（快速、确定，但忽略打分）。
* `concat`：把所有候选拼接到一个输出字符串中。
* `random`：随机选取一个候选（若提供 seed 则使用种子）。
* `max_logprob`：选取平均 token logprob 最高的候选（需要提供商支持；必须在模型 kwargs 中启用 logprobs）。

在 `model_parameters` 中使用 `selection_policy` 键即可覆盖。优化器
通过共享的候选选择工具路由这些策略，从而保证各优化器行为一致：

```python wordWrap
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[...],
    model_parameters={
        "n": 3,
        "selection_policy": "first",
    },
)
```

对于 `max_logprob`，需要在模型 kwargs 中启用 logprobs（各提供商支持情况不同）：

```python wordWrap
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[...],
    model_parameters={
        "n": 3,
        "selection_policy": "max_logprob",
        "logprobs": True,
        "top_logprobs": 1,
    },
)
```

当 `selection_policy=best_by_metric` 时，优化器会：

1. 用你的指标函数独立地对每个候选打分
2. 选取得分最高的候选作为最终输出
3. 把所有分数和被选中的索引记录到 Trace 元数据中

```python wordWrap
# What happens internally:
candidates = ["output_1", "output_2", "output_3"]
scores = [metric(item, c) for c in candidates]  # [0.7, 0.9, 0.6]
best_idx = argmax(scores)  # 1
final_output = candidates[best_idx]  # "output_2"
```

Trace 元数据包含：

* `n_requested`：请求的补全数量
* `candidates_scored`：已评估的候选数量
* `candidate_scores`：所有分数列表（仅 best_by_metric）
* `candidate_logprobs`：logprob 分数列表（仅 max_logprob）
* `chosen_index`：被选中候选的索引

## 成本考量

> **警告**
>
> 使用 `n > 1` 会按比例增加 API 成本。当 `n=3` 时，每次评估调用的补全 token 成本约为 3 倍。

| n 值 | 相对成本 | 方差降低 |
| ------- | ------------- | ------------------ |
| 1       | 1x            | 基线           |
| 3       | \~3x          | 显著        |
| 5       | \~5x          | 高               |
| 10      | \~10x         | 很高          |

**建议：**

* 大多数场景从 `n=3` 开始
* 仅对高方差任务使用 `n=5-10`
* 选择 N 时考虑整体优化预算

## 限制

### 工具调用会强制 n=1

当 `allow_tool_use=True` 且定义了工具时，优化器会强制 `n=1`。这是因为工具调用需要维护一条连贯的消息线程，与多个独立补全不兼容。

```python wordWrap
# Tool-calling prompt - n will be forced to 1
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[...],
    tools=[...],
    model_parameters={"n": 3},  # Ignored when tools are used
)
```

### 部分优化器会忽略 n

期望单一结构化响应的提示词合成步骤（例如 few-shot 与参数优化器）会忽略 `n`，以避免返回多个互相冲突的模板。

### 并非所有提供商都支持 n

部分 LLM 提供商不支持 `n` 参数。请查阅提供商的文档。LiteLLM 会自动丢弃不支持的参数。

## 完整示例

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer
from opik.evaluation.metrics import LevenshteinRatio

# Create prompt with n=3 for variety
prompt = ChatPrompt(
    model="gpt-4o-mini",
    messages=[
        {"role": "system", "content": "Extract the key entities from the text."},
        {"role": "user", "content": "{text}"},
    ],
    model_parameters={
        "n": 3,  # Generate 3 candidates
        "temperature": 0.7,  # Moderate variety
    },
)

# Define metric
def extraction_accuracy(dataset_item, llm_output):
    expected = dataset_item["expected_entities"]
    return LevenshteinRatio().score(expected, llm_output)

# Optimize - each trial evaluates 3 candidates, picks best
optimizer = MetaPromptOptimizer(model="gpt-4o")
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=my_dataset,
    metric=extraction_accuracy,
)

print(f"Best prompt score: {result.score}")
```

## 相关

* [优化提示词](../optimization/optimize_prompts.md) - 核心优化指南
* [定义指标](../optimization/define_metrics.md) - 创建自定义指标
* [自定义指标](custom_metrics.md) - 高级指标模式
* [API 参考](api_reference.md) - 完整参数文档