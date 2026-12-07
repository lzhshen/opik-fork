> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 恢复被中断的评估

> **注意**
>
> `evaluate_resume` 是 Python SDK 的一项功能，适用于用
> `opik.evaluate(...)` 创建的实验。

一次耗时较长的评估可能被中断：Ctrl-C、OOM、指标抛出异常、网络抖动。
`opik.evaluate_resume(experiment_id, ...)` 会从原始 `evaluate(...)`
停止的地方继续——只重放未完成的运行，保留已完成的运行。

## 快速开始

**`Python`**

```python title="Python" language="python" wordWrap
import opik
from opik.evaluation.metrics import Equals

def my_task(item):
    return {"output": call_my_model(item["input"])}

result = opik.evaluate_resume(
    experiment_id="<id of the experiment to resume>",
    task=my_task,
    scoring_metrics=[Equals()],
)
```

返回的 `EvaluationResult` 覆盖**整个**实验，而不只是本次调用执行的运行。
你不需要传入 `dataset`、`nb_samples` 或 `experiment_name`——恢复时会从实验中读回这些信息。

## 恢复功能做了什么

* **保留每个已完成的运行。** 输出和反馈分数按原样保留；不会为它们重新调用任务。
* **只重放未完成的运行。** 任务失败、评分失败、从未触达的条目，以及 `trial_count > 1` 的条目中缺失的运行，都会重放。
* **返回一个合并后的结果。** `EvaluationResult.test_results` 同时覆盖保留下来的运行和新重放的运行。

## 何时 `evaluate_resume` 不是合适的工具

* **你想用新指标给已有实验重新评分。** 请使用
  [`opik.evaluate_experiment(...)`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/evaluate_experiment.html)
  ——它对已存在的运行评分，而不重新运行任务。
* **你想给实验添加更多条目。** 恢复只会遍历原始评估看到过的条目。请针对更大的数据集启动新的 `evaluate()`。
* **你在两次调用之间修改了 `task` 实现或指标。** 提供与最初相同的 `task` 和 `scoring_metrics` 是调用方的责任。
  恢复会为缺失的运行调用你的新 `task` 并运行你的新指标；已完成的运行保留其原始输出和反馈分数。如果该修改
  应影响每一次运行，请启动新的 `evaluate()`。

## 前置条件

要调用 `evaluate_resume`，实验必须由以下方式创建：

* 支持恢复的 Python SDK 版本。
* 针对**带版本的数据集**的 `evaluate(...)` 调用。

任一条件不满足时，`evaluate_resume` 会抛出
`opik.exceptions.ExperimentNotResumable`。

如果原始 `evaluate(...)` 使用了自定义 `dataset_sampler` 或显式的
`dataset_item_ids`，恢复还需要一个写在实验 id 旁边的本地检查点。请在与运行原始调用相同的机器上运行恢复——否则
会抛出 `opik.exceptions.LocalCheckpointMissing`。不使用 sampler 或显式 id 的评估**不**需要在同一台机器上运行。