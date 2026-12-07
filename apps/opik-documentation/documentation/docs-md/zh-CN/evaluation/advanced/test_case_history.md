> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 获取测试用例的历史记录

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都按项目隔离。获取数据集或测试套件时请传入 `project_name`，
> 以便它在正确的项目中解析。

要查看某个测试用例随时间变化的表现，可以从运行过它的每个实验中获取结果。Opik 会在服务端读取这些结果，
因此你无需自行列出实验，也无需下载整个实验再自行筛选。每个结果都会标明来自哪个实验，这样你就可以在自己的
仪表盘中绘制测试用例的分数变化。

## 跨所有实验查看单个数据集条目

获取数据集，然后传入条目的 id。对于运行过该条目的每个实验，你都会得到一个结果，覆盖该数据集的所有版本。

**`Python`**

```python title="Python"
import opik

client = opik.Opik()
dataset = client.get_dataset("support-eval", project_name="my-project")

results = dataset.get_item_experiment_results(
    item_id="01a20c8b-6f0c-7649-9945-393585ae103c",
)

for result in results:
    scores = {score["name"]: score["value"] for score in result.feedback_scores}
    print(result.experiment_id, scores)
```

条目 id 即 `dataset.get_items()` 返回的每个条目的 `id`。数据集条目在被编辑后会保留其 id，
因此结果涵盖该条目的每个版本。

## 跨所有实验查看单个测试套件条目

测试套件有相同的方法，参数也相同。当测试套件对每个条目运行多次时
（`runs_per_item` 大于 1），你会得到每次运行一个结果，每个结果都有自己的 Trace 和断言结果。

**`Python`**

```python title="Python"
suite = client.get_test_suite("refund-policy-tests", project_name="my-project")

results = suite.get_item_experiment_results(
    item_id="01a20cbd-39a1-7154-b6cf-8b20a01920dd",
)

for result in results:
    passed = [assertion["passed"] for assertion in result.assertion_results]
    print(result.experiment_id, passed)
```

## 缩小到特定数据集版本

不传 `dataset_versions` 时，结果涵盖该条目的每个版本，包括它在被编辑之前的运行。
若只想比较针对特定版本运行的实验，请传入版本的哈希或标签：

**`Python`**

```python title="Python"
results = dataset.get_item_experiment_results(
    item_id="01a20c8b-6f0c-7649-9945-393585ae103c",
    dataset_versions=["b888a6df", "baseline"],
)
```

不存在的版本会抛出 `opik.exceptions.DatasetVersionNotFound`。`v3` 这类版本名
目前尚不被接受；请使用版本的哈希或标签。测试套件对其版本也接受相同的 `dataset_versions` 参数。

## 用实验名标注结果

结果携带实验的 id。若要用实验名标注，请先查询一次实验：

**`Python`**

```python title="Python"
experiment_names = {
    experiment.id: experiment.name
    for experiment in client.get_dataset_experiments(
        dataset_name="support-eval", project_name="my-project"
    )
}

for result in results:
    print(experiment_names.get(result.experiment_id), result.feedback_scores)
```

测试套件请使用 `get_test_suite_experiments(name=...)`。实验的创建日期可从
`experiment.get_experiment_data().created_at` 获取。

## 一次查看多个测试用例

若要在一次调用中读取一部分测试用例，例如某个团队标签对应的所有条目，请使用实验客户端，
并针对数据集条目附带过滤条件。它返回相同的结果对象，按条目分组：

**`Python`**

```python title="Python"
results = client.get_experiments_client().find_experiment_items_for_dataset(
    dataset_name="support-eval",
    filter_string='tags contains "team-search"',
    project_name="my-project",
)
```

`tags` 匹配条目自身的标签，这些标签可在 Opik UI 中或通过 REST 客户端设置。传给
`dataset.insert()` 的 `"tags"` 键会作为普通数据字段存储，而不是条目标签。若要从代码中为条目打标签：

**`Python`**

```python title="Python"
from opik.rest_api.types.dataset_item_update import DatasetItemUpdate

client.rest_client.datasets.batch_update_dataset_items(
    ids=["01a20c8b-6f0c-7649-9945-393585ae103c", "01a20c8b-6f0d-7a2e-8c41-2b7f9e0d1a55"],
    update=DatasetItemUpdate(tags_to_add=["team-search"]),
    merge_tags=True,
)
```

打标签会创建新的数据集版本，过滤器会按所读取实验中最新的版本匹配每个条目。在最后一个实验之后添加的标签
暂时什么都匹配不到；一旦有实验在打过标签的版本上运行，该条目更早的结果也会匹配。

过滤器接受数据集条目字段：`id`、`data`、`full_data`、`source`、`trace_id`、`span_id`、`tags`、
`created_at`、`last_updated_at`、`created_by` 和 `last_updated_by`。其他字段（例如反馈分数）会在发送任何请求前
抛出 `ValueError`。此调用同样接受 `dataset_versions`。

## 每个结果包含的内容

| Field                    | Description                                                                      |
| ------------------------ | -------------------------------------------------------------------------------- |
| `experiment_id`          | 产生此结果的实验                                                                 |
| `id`                     | 实验条目 id                                                                      |
| `dataset_item_id`        | 数据集或测试套件条目，在每个结果中都相同                                         |
| `trace_id`               | 评估任务产生的 Trace                                                             |
| `dataset_item_data`      | 条目的字段，取所读取实验中最新的版本                                             |
| `evaluation_task_output` | 被评估应用返回的内容                                                             |
| `feedback_scores`        | 结果上的分数，每项包含 `name`、`value` 和可选的 `reason`                         |
| `assertion_results`      | 断言结果，适用于测试套件和其他定义了断言的实验                                   |

要查看某个实验在后续编辑之前实际使用的输入，请通过 `trace_id` 获取其 Trace。

## 限制

* 不包括 Optimizer 的 trial、mini-batch 和 mutation 实验；只包含常规实验。
* `max_results` 默认为 1,000。结果按实验逐个读取，因此在 `max_results` 处停止的读取可能完全错过后面的实验。
  发生这种情况时 SDK 会记录一条警告；请调高 `max_results` 或缩小读取范围。

## 后续步骤

* [导出实验结果](export_experiment_results.md)：将单个实验的完整结果集导出为 CSV。
* [构建测试套件](../building_evaluation_suites.md)：创建测试套件并运行它们。
* [管理数据集](manage_datasets.md)：数据集条目、版本和标签。