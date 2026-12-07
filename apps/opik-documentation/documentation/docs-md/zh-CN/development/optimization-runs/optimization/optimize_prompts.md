> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化提示词

> 选择正确的优化器，运行实验，交付更好的提示词。

当你需要改进提示词（单轮或智能体式）并希望获得可重复的流程而不是手动微调时，请使用本操作手册。

## 1. 建立基线

* 记录当前提示词，并使用生产指标为其打分。
* 至少录入 10 条具有代表性的数据集行，以便优化器能够泛化。
* 记录延迟与 token 成本——优化不应让它们意外退化。

## 2. 选择优化器

| 场景                 | 推荐的优化器                                                              |
| -------------------- | ------------------------------------------------------------------------- |
| 通用提示词文案修改   | [MetaPrompt](../algorithms/metaprompt_optimizer.md)              |
| 复杂失败分析         | [HRPO](../algorithms/hierarchical_adaptive_optimizer.md)         |
| 需要多样化候选       | [Evolutionary](../algorithms/evolutionary_optimizer.md)          |
| 少样本密集型提示词   | [Few-Shot Bayesian](../algorithms/fewshot_bayesian_optimizer.md) |
| 调优采样参数         | [Parameter optimizer](../algorithms/parameter_optimizer.md)      |

## 3. 配置运行

```python wordWrap
from opik_optimizer import HRPO

optimizer = HRPO(
    model="openai/gpt-4o",
    max_parallel_batches=4,
    seed=42,
)
result = optimizer.optimize_prompt(
    prompt=my_prompt,
    dataset=my_dataset,
    metric=answer_quality,
    max_trials=5,
    n_samples=50,
    project_name="support-bot-optimization",
)
```

* 向 `optimize_prompt()` 传入 `project_name`，即可按团队或计划对运行分组。它不是优化器构造函数的参数。
* 以 `max_trials` = 3–5 起步。确认指标可靠后再增加。
* 在早期探索阶段用 `n_samples` 限制成本；在提升提示词之前，请在完整数据集上重新运行。
* 对于带内循环评估的优化器（HRPO、GEPA），设置 `n_samples_minibatch` 让这些步骤保持轻量。
* 使用 `n_samples_strategy` 让子采样保持确定性（默认：`"random_sorted"`）。

### 优化工具（MCP）

工具优化现在单独成文。当你想改进 MCP 工具描述而不改动提示词文本时使用它。

* [优化工具（MCP）](optimize_tools.md)

### 定位提示词中的特定片段（高级）

如果你需要比角色更细的控制（例如只优化某条 assistant 消息），可使用 `prompt_segments` 按片段 ID 提取并更新各个部分。

意图/触发：当你需要把变更限制在确切的消息片段上时，使用片段级更新。

* 必需参数：`prompt`、`dataset`、`metric`
* 可选参数：片段更新参数（传给 `prompt_segments.apply_segment_updates` 的 `updates`）
* 最小有效载荷：`optimizer.optimize_prompt(prompt=updated_prompt, dataset=my_dataset, metric=answer_quality)`

```python wordWrap
from opik_optimizer.utils import prompt_segments

segments = prompt_segments.extract_prompt_segments(my_prompt)
for segment in segments:
    print(segment.segment_id, segment.role)

# Update only message:1 (second message)
updates = {"message:1": "User question: {user_query}"}
updated_prompt = prompt_segments.apply_segment_updates(my_prompt, updates)

# Use the updated prompt in optimization (the original prompt is unchanged)
result = optimizer.optimize_prompt(
    prompt=updated_prompt,
    dataset=my_dataset,
    metric=answer_quality,
)
```

### 同时优化多个提示词

你可以传入一个 `ChatPrompt` 对象字典来优化协同的提示词包（例如多智能体设置，或必须保持同步的 system/user 提示词对）。每个键为一个提示词命名，并在整个优化过程中保留。

```python wordWrap
from opik_optimizer import MetaPromptOptimizer, ChatPrompt

prompts = {
    "researcher": ChatPrompt(
        name="researcher",
        messages=[
            {"role": "system", "content": "Gather facts and cite sources."},
            {"role": "user", "content": "{question}"},
        ],
    ),
    "synthesizer": ChatPrompt(
        name="synthesizer",
        messages=[
            {"role": "system", "content": "Summarize findings clearly."},
            {"role": "user", "content": "{question}"},
        ],
    ),
}

optimizer = MetaPromptOptimizer(model="openai/gpt-4o-mini", prompts_per_round=2)
result = optimizer.optimize_prompt(
    prompt=prompts,
    dataset=my_dataset,
    metric=answer_quality,
    max_trials=3,
)
```

`result.prompt` 返回一个以相同名称作为键的字典，因此你可以一并更新每个智能体的提示词。

## 4. 评估结果

* 对比 `result.score` 与 `result.initial_score`，确认有实质改进。
* 查看 `history` 属性了解回归原因。
* 使用 [Dashboard 结果](dashboard_results.md) 可视化每一轮试验的表现。

## 5. 安全上线

### 导出提示词

`result.prompt` 返回表现最好的 `ChatPrompt`。将其序列化为 JSON 并提交到你的仓库。

### 自动化回归测试

使用更小的数据集把优化器运行接入 CI，让后续的提示词修改有护栏。

### 生产环境监控

用 Opik 追踪新的提示词，确认实际表现与实验结果一致。

## 相关指南

* [Optimization Studio](../optimization_studio.md)
* [定义数据集](define_datasets.md)
* [定义指标](define_metrics.md)
* [串联优化器](../advanced/chaining_optimizers.md)
* [避免过拟合](define_datasets.md#训练验证划分) – 通过使用独立的验证数据集，防止提示词死记训练数据