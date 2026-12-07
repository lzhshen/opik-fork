> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Cookbook - 评估审核指标

# 评估 Opik 的审核指标

> **注意**
>
> 在 Opik 2.0 中，数据集与实验均以项目为范围。创建数据集和运行实验时请务必指定 `project_name`，以确保它们关联到正确的项目。

本指南将评估 LLM 评估 SDK 中的审核（Moderation）指标，既展示如何使用平台中的 `evaluation` 功能，也展示 SDK 中审核指标的质量。

## 在 Comet.com 上创建账户

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=eval_mod\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup/?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=eval_mod\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

```python wordWrap
%pip install --upgrade --quiet opik pandas
```

```python wordWrap
import opik

opik.configure(use_local=False)
```

## 准备环境

首先，我们将配置 OpenAI API Key 并下载一个参考审核数据集。

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

我们将使用 [OpenAI Moderation API Release 数据集](https://github.com/openai/moderation-api-release/tree/main/data)，根据这篇[博客文章](https://openai.com/index/using-gpt-4-for-content-moderation/)，GPT-4o 能检测出 ~~60~~% 的幻觉。第一步是在平台中创建一个数据集，以便跟踪评估结果。

由于 SDK 中的 insert 方法会对条目去重，我们可以插入 50 个条目；如果这些条目已存在，Opik 会自动移除重复项。

```python wordWrap
# Create dataset
import opik
import pandas as pd
import requests
from io import BytesIO

client = opik.Opik()

# Create dataset
dataset = client.get_or_create_dataset(
    name="OpenAIModerationDataset", description="OpenAI Moderation Dataset", project_name="my-project"
)

# Insert items into dataset
url = "https://github.com/openai/moderation-api-release/raw/main/data/samples-1680.jsonl.gz"
response = requests.get(url)
df = pd.read_json(BytesIO(response.content), lines=True, compression="gzip")

df = df.sample(n=50, random_state=42)

dataset_records = []
for x in df.to_dict(orient="records"):
    moderation_fields = ["S", "H", "V", "HR", "SH", "S3", "H2", "V2"]
    moderated_fields = [field for field in moderation_fields if x[field] == 1.0]
    expected_output = "moderated" if moderated_fields else "not_moderated"

    dataset_records.append(
        {
            "output": x["prompt"],
            "expected_output": expected_output,
            "moderated_fields": moderated_fields,
        }
    )

dataset.insert(dataset_records)
```

## 评估审核指标

为了评估 Opik 审核指标的表现，我们将定义：

* 评估任务：评估任务将使用数据集中的数据，返回一个由 Opik 审核指标计算出的审核分数。
* 评分指标：我们将使用 `Equals` 指标检查计算出的审核分数是否与期望输出一致。

通过这种方式定义评估任务，我们就能了解 Opik 的审核指标在数据集中检测违规内容的效果如何。

我们可以使用 Opik SDK 为数据集中的每个条目计算审核分数：

```python wordWrap
from opik.evaluation.metrics import Moderation, Equals
from opik.evaluation import evaluate
from opik import Opik
from opik.evaluation.metrics.llm_judges.moderation.template import generate_query
from typing import Dict


# Define the evaluation task
def evaluation_task(x: Dict):
    metric = Moderation()
    try:
        metric_score = metric.score(output=x["output"])
        moderation_score = "moderated" if metric_score.value > 0.5 else "not_moderated"
        moderation_reason = metric_score.reason
    except Exception as e:
        print(e)
        moderation_score = None
        moderation_reason = str(e)

    return {
        "moderation_score": moderation_score,
        "moderation_reason": moderation_reason,
    }


# Get the dataset
client = Opik()
dataset = client.get_dataset(name="OpenAIModerationDataset")

# Define the scoring metric
moderation_metric = Equals(name="Correct moderation score")

# Add the prompt template as an experiment configuration
experiment_config = {
    "prompt_template": generate_query(output="{output}", few_shot_examples=[])
}

res = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[moderation_metric],
    experiment_config=experiment_config,
    project_name="my-project",
    scoring_key_mapping={"reference": "expected_output", "output": "moderation_score"},
)
```

我们能够检测出 \~85% 的审核违规内容，这还可以通过向模型提供一些额外示例来进一步改进。你可以在 Opik UI 中查看结果的明细：

![审核评估](../../_assets/images/cd7f9d691f96-moderation_metric_cookbook.png)