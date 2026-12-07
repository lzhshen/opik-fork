> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 导出实验结果

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都是项目级的。按名称查找实验时请传入 `project_name`，以便它在正确的项目中解析。

实验对比页面导出的是你当前正在查看的内容：选中行则导出这些行，不选中任何行则导出整个筛选后的结果集。该文件在你的浏览器中生成，因此上限为 2,000 行。

超过该上限时，使用 SDK 导出。它通过 API 读取结果集，因此没有实际的大小限制，并且下面的脚本生成与对比页面相同的列。

## 将实验导出为 CSV

以每个数据集条目为一行，包含数据集字段、被评估的输出，以及每个反馈分数各占一列——这正是对比页面导出的结构。

**`Python`**

```python title="Python" wordWrap
import csv

import opik

client = opik.Opik()
experiment = client.get_experiments_by_name(
    name="my-experiment",
    project_name="my-project",
)[0]

rows = []
for item in experiment.get_items(max_results=100_000):
    row = {f"dataset.{key}": value for key, value in (item.dataset_item_data or {}).items()}
    row["output"] = item.evaluation_task_output

    for score in item.feedback_scores:
        row[f"feedback_scores.{score['name']}"] = score["value"]

    rows.append(row)

# Columns are data-driven - dataset fields and score names vary per item - so collect them from the rows.
columns = sorted({key for row in rows for key in row})

with open("experiment-results.csv", "w", newline="", encoding="utf-8") as file:
    writer = csv.DictWriter(file, fieldnames=columns)
    writer.writeheader()
    writer.writerows(rows)
```

如果你有实验的 id——例如从它的 URL 中获得——`client.get_experiment_by_id("<id>")` 会直接获取该实验，并且不需要项目名称，因为 id 已经能标识它。`get_experiments_by_name` 返回所有名称包含所传字符串的实验，这也是上面的示例取第一个结果的原因。

## 每个条目包含的内容

| 字段                     | 描述                                                                                   |
| ------------------------ | -------------------------------------------------------------------------------------- |
| `id`                     | 实验条目的 id                                                                          |
| `experiment_id`          | 该条目所属的实验                                                                       |
| `dataset_item_id`        | 该结果所属的数据集条目，在同一数据集上的各实验之间保持稳定                             |
| `trace_id`               | 评估任务产生的 Trace                                                                   |
| `dataset_item_data`      | 数据集条目的字段，以字典形式表示                                                       |
| `evaluation_task_output` | 被评估的应用返回的内容                                                                 |
| `feedback_scores`        | 该条目上的分数，每个分数包含 `name`、`value` 和可选的 `reason`                         |
| `assertion_results`      | 断言结果，当实验定义了断言时存在                                                       |

与对比页面相比，有两处差异值得了解。此处的分数原因可通过 `score["reason"]` 获取，而页面会将其导出为单独的 `feedback_scores.<name>_reason` 列——如果需要，可以用同样的方式添加。时长、token 用量和预估成本不属于实验条目：它们属于 Trace，因此需要时请按 `trace_id` 获取 Trace。

`max_results` 默认为 10,000，因此对于更大的实验请调高该值。返回值不会被截断，且整个结果集会一次性保存在内存中，所以对于非常大的实验，值得通过筛选数据集分片导出。

若要跨所有实验跟踪某个数据集条目，而不是导出单个实验，请参阅[获取测试用例的历史记录](test_case_history.md)。