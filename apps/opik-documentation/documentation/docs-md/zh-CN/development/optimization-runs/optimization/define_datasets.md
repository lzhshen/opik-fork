> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 定义数据集

> 设计、版本化并验证用于优化运行的数据集。

> **注意**
>
> 在 Opik 2.0 中，数据集与实验是项目范围的。创建数据集和运行实验时请务必指定 `project_name`，以便它们关联到正确的项目。

优化器会基于存储在 Opik 中的数据集评估候选提示词。如果你是 Opik 数据集的新手，请从 [管理数据集](../../../evaluation/advanced/manage_datasets.md) 开始；本页重点介绍一些助你上手的实用技巧。

数据集是优化器 SDK 的关键组成部分，是运行并用优化器评估（打分）每个数据条目、从而获得更好结果的核心要素。没有数据集，就无法告诉优化器什么是好、什么是坏。

## 数据集 schema

每个条目都是一个 JSON 对象。必需的键取决于你的提示词模板；可选的键有助于分析。Schema 是可选的——只定义提示词或指标实际消费的字段即可。

| 字段                                   | 用途                                                       |
| -------------------------------------- | ---------------------------------------------------------- |
| `inputs`（例如 `question`、`context`） | 替换到 `ChatPrompt` 占位符中的值。                         |
| `answer` / `label`                     | 指标使用的标准答案。                                       |
| `metadata`                             | 用于标记场景、划分或难度的任意字典。                       |

## 创建或加载数据集

### 通过 SDK 创建

```python wordWrap
import opik

client = opik.Opik()
dataset = client.get_or_create_dataset(name="agent-opt-support", project_name="my-project")
dataset.insert([
    {"question": "Summarize Opik.", "answer": "Opik is an LLM observability platform."},
    {"question": "List two optimizer types.", "answer": "MetaPrompt and HRPO."},
])
```

### 从文件上传

* 准备一个 CSV 或 Parquet 文件，其列标题与你的提示词变量一致。
* 通过 Python（例如 pandas）加载该文件，并调用 `dataset.insert(...)` 或 [Dataset SDK](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/Dataset.html) 中的相关辅助方法。
* 如果你打算按场景筛选，请在 UI 中确认行内包含 `metadata`。

### 使用内置样本

优化器 SDK 提供可直接使用的数据集，方便快速实验：

```python wordWrap
from opik_optimizer import datasets
hotpot = datasets.hotpot(count=300)
tiny = datasets.tiny_test()
```

这些数据集位于 `sdks/opik_optimizer/src/opik_optimizer/datasets`，与 notebook 示例保持一致。大多数辅助方法接受常见的切片控制参数，例如：

* `split`（例如 `"train"`、`"validation"`）
* `count` 与 `start`（打乱后的切片大小 + 偏移量）
* `seed`（确定性打乱）
* `filter_by`（切片前先筛选行）
  有些辅助方法还暴露 `prefer_presets` 以覆盖数据集定义的预设。

## 筛选数据集行

使用 `filter_by` 在切片前选取行的子集。筛选支持：

* 精确匹配（`{"task_id": "e57337a4"}`）
* 成员判断（`{"type": {"bridge", "comparison"}}`）
* 可调用对象（`{"task_id": lambda value: value.startswith("e57")}`）

```python wordWrap
from opik_optimizer.datasets import arc_agi2, hotpot

dataset = arc_agi2(
    split="train",
    count=1,
    prefer_presets=False,
    filter_by={"task_id": "e57337a4"},
)

dataset = hotpot(
    split="validation",
    count=100,
    filter_by={"type": {"bridge", "comparison"}},
)
```

## 使用 Hugging Face 数据集

如果你已有 Hugging Face 数据集，可以将其导入 Opik 并与任意优化器一起使用：

```python wordWrap
from datasets import load_dataset
import opik

hf = load_dataset("your-org/your-dataset", split="train")
records = [
    {"question": row["question"], "answer": row["answer"]}
    for row in hf.select(range(200))
]

client = opik.Opik()
dataset = client.get_or_create_dataset("your-hf-train", project_name="my-project")
dataset.insert(records)
```

你也可以按照 `sdks/opik_optimizer/src/opik_optimizer/datasets` 中的模式（使用 `DatasetSpec` + `DatasetHandle`）用自定义辅助方法包装 Hugging Face 数据集，以获得与内置数据集相同的 `split`/`count`/`filter_by` 接口。

## 训练／验证划分

**过拟合** 指的是优化后的提示词在其训练样本上表现良好，却无法泛化到新的、未见过的数据。为防止这种情况，请把数据集划分为多个独立集合：

* **训练数据集**（70-80%）：供优化器生成提示词改进
* **验证数据集**（20-30%）：用于在优化过程中评估和排序候选提示词，帮助选出泛化性好的提示词
* **测试数据集**（可选，独立）：完全留出直到优化结束之后，用于衡量最终的真实世界性能

优化器使用训练集学习、使用验证集选择，从而确保最佳提示词在训练样本之外同样有效。

```python wordWrap
import opik

client = opik.Opik()

# Create training dataset (70-80% of your data)
training_dataset = client.get_or_create_dataset(name="agent-opt-train", project_name="my-project")
training_dataset.insert([
    {"question": "What is Opik?", "answer": "Opik is an LLM observability platform."},
    {"question": "List optimizer types.", "answer": "MetaPrompt, Evolutionary, etc."},
    # ... more training examples
])

# Create validation dataset (20-30% of your data)
validation_dataset = client.get_or_create_dataset(name="agent-opt-val", project_name="my-project")
validation_dataset.insert([
    {"question": "Explain Opik's purpose.", "answer": "Opik helps monitor LLMs."},
    {"question": "Name two optimizers.", "answer": "GEPA and Few-Shot Bayesian."},
    # ... more validation examples
])

# Use both during optimization
result = optimizer.optimize_prompt(
    prompt=my_prompt,
    dataset=training_dataset,
    validation_dataset=validation_dataset,
    metric=my_metric,
)
```

**划分建议：**

* 训练／验证划分通常采用 **70/30 或 80/20**
* 两个集合都要 **确保多样性**，以覆盖不同场景
* 在提示词开发期间 **保持验证数据未被使用**
* 两个集合 **使用相同的分布**，以确保评估有效

### 在留出数据上测试

优化完成后，在一个完全留出的测试数据集上评估最终提示词，确认它能泛化到生产场景：

```python wordWrap
from opik.evaluation import evaluate_prompt

# After optimization, test on unseen data
test_dataset = client.get_dataset(name="agent-opt-test")

test_results = evaluate_prompt(
    prompt=result.prompt,  # Best prompt from optimization
    dataset=test_dataset,
    scoring_metrics=[my_metric],
    task_threads=4,
    project_name="my-project",
)

print(f"Test score: {test_results.mean_scores}")
```

这个最终测试分数让你确信改进能迁移到真实使用中。

## 最佳实践

* 在一次优化运行期间 **保持数据集不可变**；如果需要添加行，请创建新的数据集版本。
* **使用验证数据集** 以避免过拟合——在训练集与验证集之间按 70/30 或 80/20 划分数据。
* 如果运行 RAG 风格的提示词，请 **记录上下文** 字段，以便失败分析能暴露缺失的段落。
* **通过 metadata 跟踪划分**（例如 `metadata["split"] = "eval"`），在独立数据集之外提供额外组织方式。
* **记录归属**：使用数据集描述说明每个集合由谁维护。
* **保持 schema 与提示词同步**——如果你的提示词期待 `{context}`，请确保每个数据集行都定义该键，或在优化器中提供默认值。

## 验证清单

* 在上传前后于 Opik 的 **Datasets** 标签页中确认行数（或在 Python 中运行 `len(dataset.get_items())`）。
* 在仪表盘的数据集查看器中抽查若干行。
* 如果行内包含多模态资源或工具负载，请在运行一次优化后确认它们出现在 Trace 树中。
* 先用少量行跑一次小批量优化，端到端验证一切正常。

## 后续步骤

用 [定义指标](define_metrics.md) 定义如何给结果打分，然后按照 [优化提示词](optimize_prompts.md) 启动实验。若需领域特定的评分，可为数据集扩展额外字段，并在 [自定义指标](../advanced/custom_metrics.md) 中引用它们。