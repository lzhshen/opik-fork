> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 采样控制

> 使用 n_samples、n_samples_minibatch 与 n 参数，在成本与稳定性、探索性之间权衡。

优化提示词时，有两层相互独立的采样控制：

* **数据集子采样**：选择评估哪些数据集行（`n_samples`、`n_samples_minibatch`、`n_samples_strategy`）。
* **模型采样**：为每一行请求多个补全（`model_parameters` 中的 `n`）。

两者结合使用，可在成本、稳定性和探索性之间取得平衡。

> **信息**
>
> 自 Opik Optimizer `v3.0.0+` 起可用。

## 数据集子采样（n_samples）

`n_samples` 限制每次试验评估多少数据集行。它作用于**评估数据集**（若提供了
`validation_dataset` 则作用于它，否则为 `dataset`）。

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    n_samples=50,
)
```

说明：

* `n_samples` 接受整数、小数浮点数、百分比字符串（例如 `"10%"`），或特殊值 `"all"`、`"full"`、`None`。
* 若 `n_samples` 大于评估数据集大小，优化器会退回到完整数据集并记录一条警告。

## 确定性（deterministic）子采样（n_samples_strategy）

`n_samples_strategy` 控制当设置了 `n_samples` 时*如何*选择数据集行。默认策略为
`"random_sorted"`，它的行为是：

1. 对数据集条目的 ID 排序。
2. 使用优化器种子与评估阶段进行确定性打乱。
3. 取前 `n_samples` 个 ID。

如果你的数据集条目不含 ID，优化器会退回到数据集原始顺序。

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    n_samples=50,
    n_samples_strategy="random_sorted",
)
```

> **信息**
>
> 目前仅支持 `"random_sorted"`。传入其他策略会抛出 `ValueError`。

## 小批量采样（n_samples_minibatch）

某些优化器会运行*内层循环*评估（例如 HRPO 与 GEPA）。使用 `n_samples_minibatch` 可以限制
这些内层评估的规模，而不缩减外层评估的规模。

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    n_samples=200,
    n_samples_minibatch=25,
)
```

若未设置 `n_samples_minibatch`，其默认值等于 `n_samples`。

## 显式条目选择（dataset_item_ids）

若需要完全确定性的评估，可以向 `evaluate_prompt` 传入显式的数据集条目 ID 列表。
这会绕过采样策略，并且与 `n_samples` **互斥**。

```python wordWrap
score = optimizer.evaluate_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    dataset_item_ids=["item-1", "item-2", "item-3"],
)
```

> **信息**
>
> 启用 debug 日志时，评估日志会包含采样模式与解析后的数据集大小。

## 每个样本的多次补全（n 参数）

单样本评估可能带有噪声。`n` 参数让你可以**为每个样本生成多个候选输出**
并选出最佳的一个，从而引入多样性并降低评估方差。

### 工作原理

当你在提示词的 `model_parameters` 中设置 `n > 1` 时，优化器会：

1. 在一次 API 调用中向 LLM 请求 N 个补全（pass\@N）
2. 用你的指标对每个候选输出打分
3. 选出最佳候选（`best_by_metric` 策略）
4. 把所有分数与选择信息记录到 Opik Trace

在本身就每轮生成多个提示词变体的优化器中，`n` 按每次评估生效，
因此候选评估总量会按 `prompts_per_round * n` 放大。

对于执行生成代码的任务（例如 ARC-AGI 或工具驱动的智能体），这意味着
每个提示词会产出多个候选程序，它们被分别执行和打分，
然后用最佳候选来生成优化反馈。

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

### 配置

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

### 使用场景

#### 降低评估方差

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

#### Pass\@k 风格优化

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

#### 处理随机性任务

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