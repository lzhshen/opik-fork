> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Cookbook - 评估幻觉指标

# 评估 Opik 的幻觉指标

> **注意**
>
> 在 Opik 2.0 中，数据集与实验均以项目为范围。创建数据集和运行实验时请务必指定 `project_name`，以确保它们关联到正确的项目。

本指南将评估 LLM 评估 SDK 中的幻觉（Hallucination）指标，既展示如何使用平台中的 `evaluation` 功能，也展示 SDK 中幻觉指标的质量。

## 在 Comet.com 上创建账户

[Comet](https://www.comet.com/site/?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=eval_hall\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=eval_hall\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

```python wordWrap
%pip install opik pyarrow pandas fsspec huggingface_hub --upgrade --quiet
```

```python wordWrap
import opik

opik.configure(use_local=False)
```

## 准备环境

首先，我们将配置 OpenAI API Key 并创建一个新的 Opik 数据集

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

我们将使用 [HaluEval 数据集](https://huggingface.co/datasets/pminervini/HaluEval?library=pandas)，根据这篇[论文](https://arxiv.org/pdf/2305.11747)，ChatGPT 能检测出 86.2% 的幻觉。第一步是在平台中创建一个数据集，以便跟踪评估结果。

由于 SDK 中的 insert 方法会对条目去重，我们可以插入 50 个条目；如果这些条目已存在，Opik 会自动移除重复项。

```python wordWrap
# Create dataset
import opik
import pandas as pd

client = opik.Opik()

# Create dataset
dataset = client.get_or_create_dataset(name="HaluEval", description="HaluEval dataset", project_name="my-project")

# Insert items into dataset
df = pd.read_parquet(
    "hf://datasets/pminervini/HaluEval/general/data-00000-of-00001.parquet"
)
df = df.sample(n=50, random_state=42)

dataset_records = [
    {
        "input": x["user_query"],
        "llm_output": x["chatgpt_response"],
        "expected_hallucination_label": x["hallucination"],
    }
    for x in df.to_dict(orient="records")
]

dataset.insert(dataset_records)
```

## 评估幻觉指标

为了评估 Opik 幻觉指标的表现，我们将定义：

* 评估任务：评估任务将使用数据集中的数据，返回一个由 Opik 幻觉指标计算出的幻觉分数。
* 评分指标：我们将使用 `Equals` 指标检查计算出的幻觉分数是否与期望输出一致。

通过这种方式定义评估任务，我们就能了解 Opik 的幻觉指标在数据集中检测幻觉的效果如何。

```python wordWrap
from opik.evaluation.metrics import Hallucination, Equals
from opik.evaluation import evaluate
from opik import Opik
from opik.evaluation.metrics.llm_judges.hallucination.template import generate_query
from typing import Dict


# Define the evaluation task
def evaluation_task(x: Dict):
    metric = Hallucination()
    try:
        metric_score = metric.score(input=x["input"], output=x["llm_output"])
        hallucination_score = metric_score.value
        hallucination_reason = metric_score.reason
    except Exception as e:
        print(e)
        hallucination_score = None
        hallucination_reason = str(e)

    return {
        "hallucination_score": "yes" if hallucination_score == 1 else "no",
        "hallucination_reason": hallucination_reason,
    }


# Get the dataset
client = Opik()
dataset = client.get_dataset(name="HaluEval")

# Define the scoring metric
check_hallucinated_metric = Equals(name="Correct hallucination score")

# Add the prompt template as an experiment configuration
experiment_config = {
    "prompt_template": generate_query(
        input="{input}", context="{context}", output="{output}", few_shot_examples=[]
    )
}

res = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[check_hallucinated_metric],
    experiment_config=experiment_config,
    project_name="my-project",
    scoring_key_mapping={
        "reference": "expected_hallucination_label",
        "output": "hallucination_score",
    },
)
```

可以看到，幻觉指标能够检测出数据集中 \~80% 的幻觉，我们也能看到那些未被检测出幻觉的具体条目。

![幻觉评估](../../_assets/images/586d02530adc-hallucination_metric_cookbook.png)