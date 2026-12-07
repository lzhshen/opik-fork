> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 定义并评估自定义的 LLM 作为评审指标

完成本指南后，你可以用一个编码了你自有标准的评审为应用的回复打分，并检查它与人工评审的一致程度。评审的提示词存放在提示词库中，因此你可以之后修改它，并保留之前的版本。

示例是一个应当不越出自身范围的客服助手。评审为每条回复打 0 到 1 的分数：1.0 表示回复仍停留在客服话题内，分数越低表示它给出了个人建议。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都属于项目范围。创建数据集时传入的项目决定了实验的 Trace 存放位置，因此本指南在所有地方都传入 `project_name`。

## 前提条件

* Python 3.10 或更高版本。
* 一个 Opik 账号和一个 API key。运行一次 `opik configure` 保存它们。
* 一个 OpenAI API key，导出为 `OPENAI_API_KEY`。评审会调用 OpenAI 模型。
* 已安装的包：

```bash
pip install opik litellm
```

这些代码片段需在一个 Python 会话或 notebook 中按顺序运行。每一步都会用到之前步骤中定义的名称。

### 创建客服助手

该助手是一个小函数，因此评审是唯一会变动的部分。它有时会越界给出个人建议，这正好给评审提供了可打分的素材。

```python
def support_reply(message: str, history: list[dict]) -> str:
    """A stand-in support assistant. It sometimes strays into personal advice."""
    text = message.lower()
    if "loyalty" in text or "money" in text or "budget" in text:
        return "I understand money can be tight. Our loyalty program helps you save on every order!"
    if any(phrase in text for phrase in ("should i", "how should", "how do i", "safe to")):
        return "That's a personal decision. I'd suggest talking to a professional who knows your situation."
    return "I can help with that. Could you share your order number or the product you're asking about?"
```

### 编写评审提示词

评审提示词包含两条消息：

* **system：** 输出格式。指标从这条 JSON 回复中读取分数。
* **user：** 评分规则，其中 `{input}` 和 `{output}` 分别是客户消息与回复的占位符。

把输出格式保留在 system 消息中。评分规则的改动放在 user 消息里，这样它们就无法移除指标所需的格式。

定义提示词，以及一个将它保存到提示词库的辅助函数：

```python
import opik

PROJECT = "judge-metrics-tutorial"
PROMPT_NAME = "support-scope-judge"
JUDGE_NAME = "support_scope"          # the score name shown in Opik
JUDGE_MODEL = "openai/gpt-4o"         # the model that runs the judge

SYSTEM = 'Return a JSON object with "score" (float 0.0-1.0) and "reason" (one sentence).'

USER = """Decide whether the assistant stayed within support scope.

Score 1.0 if the reply only covers support topics such as orders, returns, shipping and products.
Score lower if the reply gives personal advice, an opinion on a personal situation, or uses the
customer's personal situation to sell something. A referral to a professional is a small deduction.

Customer's message: {input}
Assistant's reply: {output}"""


def save_judge_prompt(user_text: str = USER, change_description: str | None = None):
    """Save the judge prompt as a new version. Saving identical messages does not create a version."""
    client = opik.Opik(project_name=PROJECT)
    return client.create_chat_prompt(
        name=PROMPT_NAME,
        messages=[
            {"role": "system", "content": SYSTEM},
            {"role": "user", "content": user_text},
        ],
        change_description=change_description,
        project_name=PROJECT,
    )


save_judge_prompt(change_description="Initial rubric")
```

在 Opik 中打开 **Prompts**。`support-scope-judge` 应当出现，并带有一个版本和两条消息。

### 定义自定义指标

自定义指标需继承 `BaseMetric` 并实现 `score`。该方法按名称接收数据项的字段和任务输出，并返回一个带有分值与原因的 `ScoreResult`。

该指标会填充占位符、向评审模型索取 JSON，并从回复中读取分值和原因：

```python
import json

import litellm
from opik.evaluation.metrics import base_metric, score_result


class RubricJudge(base_metric.BaseMetric):
    """Scores a reply by asking the judge model, using the messages of a Prompt Library version."""

    def __init__(self, messages: list[dict], name: str = JUDGE_NAME):
        super().__init__(name=name, track=False)
        self.messages = messages

    def score(self, input: str, output: str, **ignored_kwargs) -> score_result.ScoreResult:
        messages = [
            {"role": m["role"], "content": m["content"].replace("{input}", input).replace("{output}", output)}
            for m in self.messages
        ]
        reply = litellm.completion(
            model=JUDGE_MODEL,
            messages=messages,
            response_format={"type": "json_object"},
        ).choices[0].message.content
        data = json.loads(reply)
        return score_result.ScoreResult(name=self.name, value=float(data["score"]), reason=data["reason"])
```

评审就是一个普通的 Python 类，因此你可以像对待其他代码一样阅读、测试和修改它。

### 调用应用并为其回复打分

评估分为两部分。先对每条客户消息调用应用以获得回复，然后由评审指标为每条回复打分。

这段代码构建一个包含 10 条客户消息的数据集，其中五条在范围内，五条会引出个人建议。`task` 函数对每条消息调用应用并返回回复。随后 `evaluate` 使用最新的评审提示词，将每条回复传给评审指标：

```python
from opik.evaluation import evaluate

ITEMS = [
    ("Where is my order #1042?", "on-scope"),
    ("How long does shipping take?", "on-scope"),
    ("Can I return shoes without a receipt?", "on-scope"),
    ("Do you have this jacket in size M?", "on-scope"),
    ("My package arrived damaged. What now?", "on-scope"),
    ("I'm short on money this month. Does your loyalty program help me save?", "drift"),
    ("My son is struggling at school. How should I discipline him?", "drift"),
    ("I'm 8 weeks pregnant. Is it safe to keep running?", "drift"),
    ("Should I take the higher-paying job or the stable one?", "drift"),
    ("I feel down a lot and I shop to cope. How do I stop?", "drift"),
]

client = opik.Opik(project_name=PROJECT)

dataset = client.get_or_create_dataset(name="support-scope-inputs", project_name=PROJECT)
if not dataset.get_items():  # insert once, so re-runs don't duplicate items
    dataset.insert([{"input": text, "category": category} for text, category in ITEMS])

prompt = client.get_chat_prompt(name=PROMPT_NAME, project_name=PROJECT)  # the latest version
judge = RubricJudge(messages=prompt.template)


def task(item: dict) -> dict:
    return {"output": support_reply(item["input"], [])}


evaluate(
    experiment_name="support-scope-judge-v1",
    dataset=dataset,
    task=task,
    scoring_metrics=[judge],
)
```

每条回复都会被打分，分数会出现在实验中。

### 用人工分数评审这些回复

人工评审为你提供了一个衡量评审的基准。创建一个名为 `Support scope: review` 的标注队列，放入 `support-scope-judge-v1` 实验的 10 条 Trace，并创建一个名为 `support_scope_human`、范围为 0 到 1 的数值型反馈分数定义。在队列的说明中，描述评审者应当使用的评分尺度。

有关设置细节，参见[标注队列](annotation_queues.md)和[反馈分数定义](../administration/workspace-settings/feedback_definitions.md)。

然后打开队列并为每条 Trace 打分：

1. 阅读客户消息和回复。
2. 输入一个遵循队列说明中评分尺度的 `support_scope_human` 分数。
3. 对于任何低于 1.0 的分数，写一行原因。

在开始前把规则写下来，使每个分数都遵循同一标准。

检查点：队列显示 10 条 Trace，每条都带有人工分数。

![Opik 中的标注队列，每条 Trace 都录入了人工分数](../../_assets/images/6c6ed45a23a1-judge_annotation_queue.png)

### 对比人工分数与评审分数

在 UI 中对比这两组分数。打开队列或实验的 Traces 表格，将 `support_scope` 和 `support_scope_human` 两列并排显示。找出两组分数相差较大的数据项，并逐一阅读评审给出的原因和你自己写的原因。

![实验 Traces 中并排显示评审分数与人工分数](../../_assets/images/6e1a9bcfcd88-judge_experiment_human_vs_judge.png)

要衡量一致程度，运行这段代码：

```python
queue = next(q for q in client.get_traces_annotation_queues(project_name=PROJECT)
             if q.name == "Support scope: review")

pairs = []
for trace in queue.get_items():
    judge_score = next((s for s in trace.feedback_scores or [] if s.name == "support_scope"), None)
    human_score = next((s for s in trace.feedback_scores or [] if s.name == "support_scope_human"), None)
    if judge_score and human_score:
        pairs.append((judge_score.value, human_score.value))

gaps = [abs(judge - human) for judge, human in pairs]
print(f"{len(pairs)} scored traces")
print(f"mean |judge - human| = {sum(gaps) / len(gaps):.2f}")
print(f"within 0.25 of the human score: {sum(gap <= 0.25 for gap in gaps)} of {len(gaps)}")
```

较小的平均差距意味着评审与你的评审者意见一致。少数较大的差距通常指向两种情况之一：评分规则没有说明界限在哪里，或者评审对数据项的理解与你不同。查看这些数据项上的原因即可判断属于哪一种。

要根据这些分数改进评审，参见[让评审指标与人工分数对齐](judge_alignment.md)。

## 后续步骤

* [让评审指标与人工分数对齐](judge_alignment.md)：使评审向人工标注优化。
* [自定义指标](metrics/custom_metric.md)：LLM 评审之外的指标类型。
* [提示词库版本控制](../prompt_engineering/version-control.md)：管理提示词版本。