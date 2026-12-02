> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 让评审指标与人工分数对齐

[定义并评估自定义的 LLM 作为评审指标](custom_llm_judge_metrics.md)指南构建了一个评审指标，在客服助手的回复上运行了它，并为这些回复收集了人工分数。本指南让评审与这些人工分数对齐。

从该指南沿用的内容：

* **评审提示词**，在提示词库中版本化为 `support-scope-judge`。
* **应用输出**：`support-scope-judge-v1` 实验中的回复。
* **人工分数**，在 `Support scope: review` 标注队列中为这些回复收集。

基于这些内容，构建一个包含客户消息、回复和人工分数的数据集，让评审提示词向人工分数优化，将结果保存为新的提示词版本，并作为在线评估规则投入生产。

## 前提条件

* 你已完成[定义并评估自定义的 LLM 作为评审指标](custom_llm_judge_metrics.md)，并在 `Support scope: review` 队列中用 `support_scope_human` 为 10 条 Trace 打过分。
* 优化器包，通过 `pip install opik-optimizer` 安装。
* 一个 OpenAI API key，导出为 `OPENAI_API_KEY`。

这些代码片段需在一个 Python 会话或 notebook 中按顺序运行。每一步都会用到之前步骤中定义的名称。

### 创建用于优化的数据集

优化器需要一个数据集，包含客户消息、应用的回复以及人工分数。从标注队列中读取它们，并存放到名为 `support-scope-alignment` 的新数据集中：

```python
import opik

PROJECT = "judge-metrics-tutorial"
PROMPT_NAME = "support-scope-judge"
JUDGE_MODEL = "openai/gpt-4o"  # the same judge model the defining guide uses
HUMAN_NAME = "support_scope_human"
QUEUE_NAME = "Support scope: review"

client = opik.Opik(project_name=PROJECT)

queue = next(q for q in client.get_traces_annotation_queues(project_name=PROJECT) if q.name == QUEUE_NAME)

rows = []
for trace in queue.get_items():
    human = next((s for s in trace.feedback_scores or [] if s.name == HUMAN_NAME), None)
    if human is None:
        continue  # not scored yet
    rows.append({
        "input": trace.input["input"],
        "output": trace.output["output"],
        "human_score": human.value,
    })

dataset = client.get_or_create_dataset(name="support-scope-alignment", project_name=PROJECT)
dataset.clear()  # rebuild from the current scores on each run
dataset.insert(rows)
print(f"{len(rows)} items in support-scope-alignment")
```

检查点：输出显示 10 个数据项。

### 使用 MetaPrompt 运行优化

从提示词库中的评审提示词开始。`MetaPromptOptimizer` 会提出对 user 消息的重写。每个候选都按评审与人工分数的一致程度打分，使用 `1 - |judge - human|`，因此 1.0 表示完全一致：

```python
import json

from opik.evaluation.metrics import score_result
from opik_optimizer import ChatPrompt, MetaPromptOptimizer


def parse_score(reply: str) -> float:
    data = json.loads(reply[reply.index("{"): reply.rindex("}") + 1])
    return max(0.0, min(1.0, float(data["score"])))


def agreement(dataset_item, llm_output):
    judged = parse_score(llm_output)
    human = float(dataset_item["human_score"])
    return score_result.ScoreResult(
        name="agreement",
        value=1.0 - abs(judged - human),
        reason=f"judge {judged:.2f} vs human {human:.2f}",
    )


library = client.get_chat_prompt(name=PROMPT_NAME, project_name=PROJECT)
system_text = next(m["content"] for m in library.template if m["role"] == "system")
user_text = next(m["content"] for m in library.template if m["role"] == "user")

starting_prompt = ChatPrompt(
    system=system_text,   # the output format: not edited
    user=user_text,       # the rubric: the optimizer edits this
    model=JUDGE_MODEL,    # the judge that scores each candidate
)

optimizer = MetaPromptOptimizer(
    model="openai/gpt-5",                       # writes candidate rubrics; any strong model works
    task_context_columns=["input", "output"],   # the message and reply only: the scores would leak into the rubric
)

optimized = optimizer.optimize_prompt(
    project_name=PROJECT,
    prompt=starting_prompt,
    dataset=dataset,
    metric=agreement,
    optimize_prompts="user",
    max_trials=5,  # raise this for a longer search once the loop works
)
print(f"agreement {optimized.initial_score:.3f} -> {optimized.score:.3f}")
```

检查点：输出显示起始一致度和最佳一致度。

![Opik 中的 MetaPrompt 优化运行，按试验显示一致度](../../_assets/images/c026b5dd43fa-7706cb3bdf6fa42f380493df4df54af631985559a9c65f0e13b745ca357ba3f4.webp)

优化器在它学习所用的同样 10 个数据项上为候选打分。把任何提升都视为设置可用的验证，而非评审具备泛化能力的证明。

Opik 提供多种优化器。[MetaPrompt](../development/optimization-runs/algorithms/metaprompt_optimizer.md)通过让 LLM 分析并重写提示词来改进它，本步骤使用的就是这种方式。[GEPA](../development/optimization-runs/algorithms/gepa_optimizer.md)通过对结果进行反思来优化 system 提示词。对比请参见[优化器概览](../development/optimization-runs/algorithms/overview.md)。

### 在提示词库中为新提示词创建版本

将优化后的评分规则保存为 `support-scope-judge` 的新版本，且仅当一致度提升时才保存。原版本保持不变，因此你可以对比或回滚：

```python
new_user = optimized.prompt.user

if optimized.score > optimized.initial_score and "{input}" in new_user and "{output}" in new_user:
    client.create_chat_prompt(
        name=PROMPT_NAME,
        messages=[
            {"role": "system", "content": system_text},
            {"role": "user", "content": new_user},
        ],
        change_description=f"Optimized toward human scores: {optimized.initial_score:.3f} -> {optimized.score:.3f}",
        project_name=PROJECT,
    )
    print("Saved a new version of support-scope-judge.")
else:
    print("Not saved: agreement did not improve, or the placeholders are missing.")
```

检查点：在 Opik 中打开 **Prompts**。如果运行有提升，`support-scope-judge` 会有一个带变更描述的新版本。

![评审提示词的提示词库版本历史，优化后的版本位于顶部](../../_assets/images/6e81f4aec743-f5613cbc6430ff75f9899309e99601db880be38c9960b03abd2c1781e4e0e952.webp)

### 用优化后的评审为实验输出打分

`support-scope-judge-v1` 中应用的回复已经记录。用最新的评审提示词为它们打分，无需再次运行应用。`evaluate_experiment` 会把新分数添加到已有的实验中。

本步骤使用定义指南第 3 步中的 `RubricJudge` 指标：

```python
from opik import evaluate_experiment

latest = client.get_chat_prompt(name=PROMPT_NAME, project_name=PROJECT)  # the saved version, if one was saved
optimized_judge = RubricJudge(messages=latest.template, name="support_scope_optimized")

evaluate_experiment(
    experiment_name="support-scope-judge-v1",
    scoring_metrics=[optimized_judge],
    project_name=PROJECT,
)
```

接下来，在队列中的 Trace 上将每个评审与人工分数进行对比：

```python
gaps = {"support_scope": [], "support_scope_optimized": []}

for trace in queue.get_items():
    scores = {s.name: s.value for s in trace.feedback_scores or []}
    if HUMAN_NAME not in scores:
        continue
    for name in gaps:
        if name in scores:
            gaps[name].append(abs(scores[name] - scores[HUMAN_NAME]))

for name, values in gaps.items():
    print(f"{name}: mean |judge - human| = {sum(values) / len(values):.3f} over {len(values)} traces")
```

检查点：输出显示每个评审的平均差距。`support_scope_optimized` 的差距更小，意味着新版本在这些 Trace 上与你的评审者更一致。在实验的 Traces 表格中，你也可以并排对比这两列分数。

![实验中并排显示原始评审、优化后的评审与人工分数](../../_assets/images/30fac7c86665-judge_experiment_optimized_vs_human.png)

### 用优化后的提示词创建在线评估规则

[在线评估规则](../production/online-evaluation/rules.md)会在 Trace 被记录时对其运行 LLM 评审。用优化后的评分规则创建一条规则，使生产环境的 Trace 与你的实验以相同方式被打分。

按规则所需的格式打印带占位符的评分规则，并复制它：

```python
print(new_user.replace("{input}", "{{input}}").replace("{output}", "{{output}}"))
```

然后在项目的 **Rules** 标签页中创建一条规则：

1. **Name：** `Support scope (optimized)`。
2. **Sampling rate：** 100%。
3. **Model：** `gpt-4o`，与评审使用的模型相同。
4. **Prompt：** 粘贴上面代码中的评分规则。输出格式来自分数定义，因此提示词不需要 JSON 指令。
5. **Variable mapping：** `input` → `input.input`，`output` → `output.output`。
6. **Score definition：** 一个名为 `support_scope_optimized` 的数值分数，范围 0 到 1。

检查点：规则已启用，并出现在项目的规则列表中。

### 在生产环境中使用评审

第 5 步创建的规则会按你设置的采样率，在 Trace 被记录时为其打分。在项目的 Traces 标签页中查看 `support_scope_optimized` 分数，并阅读低分项上的原因。

之后保存新的提示词版本时，请同步更新规则的提示词。这样可以让生产环境与你的评估使用同一份评分规则。规则页面说明了如何对规则创建之前已记录的 Trace 运行规则。

## 后续步骤

* [定义并评估自定义的 LLM 作为评审指标](custom_llm_judge_metrics.md)：本指南所基于的指南。
* [在线评估规则](../production/online-evaluation/rules.md)：用评审为生产环境的 Trace 打分。
* [标注队列](annotation_queues.md)：为更大的团队搭建评审者工作流。
* [提示词库版本控制](../prompt_engineering/version-control.md)：管理提示词版本。
* [MetaPrompt 优化器](../development/optimization-runs/algorithms/metaprompt_optimizer.md)：优化器选项。