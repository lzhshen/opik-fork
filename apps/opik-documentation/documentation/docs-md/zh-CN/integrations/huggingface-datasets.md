> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Hugging Face Datasets

> 从这里开始，将 Opik 与 Hugging Face Datasets 集成，实现端到端的 LLM 可观测性、单元测试和优化。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验是按项目划分的。创建数据集和运行实验时，请务必指定 `project_name`，以便它们关联到正确的项目。

[Hugging Face Datasets](https://huggingface.co/docs/datasets/) 是一个库，可方便地访问数千个用于机器学习和自然语言处理任务的数据集。

本指南介绍如何将 Opik 与 Hugging Face Datasets 集成，把数据集转换并导入 Opik，用于模型评估与优化。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=huggingface-datasets\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=huggingface-datasets\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要将 Hugging Face Datasets 与 Opik 配合使用，需要同时安装 `datasets` 和 `opik` 包：

```bash wordWrap
pip install opik datasets transformers pandas tqdm huggingface_hub
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Hugging Face

要访问 Hugging Face 上的私有数据集，你需要 Hugging Face token。可以在[这个页面](https://huggingface.co/settings/tokens)创建和管理 Hugging Face token。

可以将其设置为环境变量：

```bash wordWrap
export HUGGINGFACE_HUB_TOKEN="YOUR_TOKEN"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "HUGGINGFACE_HUB_TOKEN" not in os.environ:
    os.environ["HUGGINGFACE_HUB_TOKEN"] = getpass.getpass("Enter your Hugging Face token: ")

# Set project name for organization
os.environ["OPIK_PROJECT_NAME"] = "huggingface-datasets-integration-demo"
```

## HuggingFaceToOpikConverter

该集成提供工具类，用于将 Hugging Face 数据集转换为 Opik 格式：

```python wordWrap
from datasets import load_dataset, Dataset as HFDataset
from opik import Opik
from typing import Optional, Dict, Any, List
import json
from tqdm import tqdm
import warnings
import numpy as np
import pandas as pd

warnings.filterwarnings('ignore')

class HuggingFaceToOpikConverter:
    """Utility class to convert Hugging Face datasets to Opik format."""

    def __init__(self, opik_client: Opik):
        self.opik_client = opik_client

    def load_hf_dataset(
        self,
        dataset_name: str,
        split: Optional[str] = None,
        config: Optional[str] = None,
        subset_size: Optional[int] = None,
        **kwargs
    ) -> HFDataset:
        """
        Load a dataset from Hugging Face Hub.

        Args:
            dataset_name: Name of the dataset on HF Hub
            split: Specific split to load (train, validation, test)
            config: Configuration/subset of the dataset
            subset_size: Limit the number of samples
            **kwargs: Additional arguments for load_dataset

        Returns:
            Loaded Hugging Face dataset
        """
        print(f"📥 Loading dataset: {dataset_name}")
        if config:
            print(f"   Config: {config}")
        if split:
            print(f"   Split: {split}")

        # Load the dataset
        dataset = load_dataset(
            dataset_name,
            name=config,
            split=split,
            **kwargs
        )

        # Limit dataset size if specified
        if subset_size and len(dataset) > subset_size:
            dataset = dataset.select(range(subset_size))
            print(f"   Limited to {subset_size} samples")

        print(f"   ✅ Loaded {len(dataset)} samples")
        print(f"   Features: {list(dataset.features.keys())}")

        return dataset
```

## 基本用法

### 转换并上传数据集

以下示例展示如何将 Hugging Face 数据集转换为 Opik 格式并上传：

```python wordWrap
# Initialize the converter
opik_client = Opik()
converter = HuggingFaceToOpikConverter(opik_client)

# Load a dataset from Hugging Face
dataset = converter.load_hf_dataset(
    dataset_name="squad",
    split="validation",
    subset_size=100  # Limit for demo
)

# Convert to Opik format
opik_data = converter.convert_to_opik_format(
    dataset=dataset,
    input_columns=["question"],
    output_columns=["answers"],
    metadata_columns=["id", "title"],
    dataset_name="squad-qa-dataset",
    description="SQuAD question answering dataset converted from Hugging Face"
)

print(f"✅ Converted {len(opik_data)} items to Opik format!")
```

### 转换为 Opik 格式

转换器提供将 Hugging Face 数据集转换为 Opik 期望格式的方法：

```python wordWrap
def convert_to_opik_format(
    self,
    dataset: HFDataset,
    input_columns: List[str],
    output_columns: List[str],
    metadata_columns: Optional[List[str]] = None,
    dataset_name: str = "huggingface-dataset",
    description: str = "Dataset converted from Hugging Face"
) -> List[Dict[str, Any]]:
    """
    Convert a Hugging Face dataset to Opik format.

    Args:
        dataset: Hugging Face dataset
        input_columns: List of column names to use as input
        output_columns: List of column names to use as expected output
        metadata_columns: Optional list of columns to include as metadata
        dataset_name: Name for the Opik dataset
        description: Description for the Opik dataset

    Returns:
        List of Opik dataset items
    """
    opik_items = []

    for row in tqdm(dataset, desc="Converting to Opik format"):
        # Extract input data
        input_data = {}
        for col in input_columns:
            if col in dataset.features:
                input_data[col] = self._extract_field_value(row, col)

        # Extract expected output
        expected_output = {}
        for col in output_columns:
            if col in dataset.features:
                expected_output[col] = self._extract_field_value(row, col)

        # Extract metadata
        metadata = {}
        if metadata_columns:
            for col in metadata_columns:
                if col in dataset.features:
                    metadata[col] = self._extract_field_value(row, col)

        # Create Opik dataset item
        item = {
            "input": input_data,
            "expected_output": expected_output,
            "metadata": metadata
        }
        opik_items.append(item)

    return opik_items
```

## 与 @track 装饰器配合使用

使用 `@track` 装饰器，在处理已转换的数据集时创建完整的 trace：

```python wordWrap
from opik import track

@track
def evaluate_qa_model(dataset_item):
    """Evaluate a Q&A model using Hugging Face dataset."""
    question = dataset_item["input"]["question"]

    # Your model logic here (replace with actual model)
    if 'what' in question.lower():
        response = "This is a question asking for information."
    elif 'how' in question.lower():
        response = "This is a question asking for a process or method."
    else:
        response = "This is a general question that requires analysis."

    return {
        "question": question,
        "response": response,
        "expected": dataset_item["expected_output"],
        "metadata": dataset_item["metadata"]
    }

# Evaluate on your dataset
for item in opik_data[:5]:  # Evaluate first 5 items
    result = evaluate_qa_model(item)
    print(f"Question: {result['question'][:50]}...")
```

## 常用数据集示例

### SQuAD（问答）

```python wordWrap
# Load SQuAD dataset
squad_dataset = converter.load_hf_dataset(
    dataset_name="squad",
    split="validation",
    subset_size=50
)

# Convert to Opik format
squad_opik = converter.convert_to_opik_format(
    dataset=squad_dataset,
    input_columns=["question"],
    output_columns=["answers"],
    metadata_columns=["id", "title"],
    dataset_name="squad-qa-dataset",
    description="SQuAD question answering dataset"
)
```

### GLUE（通用语言理解）

```python wordWrap
# Load GLUE SST-2 dataset
sst2_dataset = converter.load_hf_dataset(
    dataset_name="glue",
    config_name="sst2",
    split="validation",
    subset_size=100
)

# Convert to Opik format
sst2_opik = converter.convert_to_opik_format(
    dataset=sst2_dataset,
    input_columns=["sentence"],
    output_columns=["label"],
    metadata_columns=["idx"],
    dataset_name="sst2-sentiment-dataset",
    description="SST-2 sentiment analysis dataset from GLUE"
)
```

### Common Crawl（文本分类）

```python wordWrap
# Load Common Crawl dataset
cc_dataset = converter.load_hf_dataset(
    dataset_name="common_crawl",
    subset_size=200
)

# Convert to Opik format
cc_opik = converter.convert_to_opik_format(
    dataset=cc_dataset,
    input_columns=["text"],
    output_columns=["language"],
    metadata_columns=["url", "timestamp"],
    dataset_name="common-crawl-dataset",
    description="Common Crawl text classification dataset"
)
```

## 查看结果

数据集转换并上传到 Opik 后，你可以在 Opik UI 中查看它们。每个数据集将包含：

* 来自指定列的输入数据
* 来自指定列的预期输出
* 来自其他列的元数据
* 来源信息（Hugging Face 数据集名称与 split）

## 反馈分数与评估

Hugging Face 数据集进入 Opik 后，你可以使用 Opik 的评估框架评估你的 LLM 应用：

```python wordWrap
from opik.evaluation import evaluate
from opik.evaluation.metrics import Hallucination

# Define your evaluation task
def evaluation_task(x):
    return {
        "message": x["input"]["question"],
        "output": x["response"],
        "reference": x["expected_output"]["answers"]
    }

# Create the Hallucination metric
hallucination_metric = Hallucination()

# Run the evaluation
evaluation_results = evaluate(
    experiment_name="huggingface-datasets-evaluation",
    dataset=squad_opik,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    project_name="my-project",
)
```

## 环境变量

请确保设置以下环境变量：

```bash wordWrap
# Hugging Face Configuration (optional, for private datasets)
export HUGGINGFACE_HUB_TOKEN="your-huggingface-token"

# Opik Configuration
export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```

## 故障排查

### 常见问题

1. **认证错误**：确保用于私有数据集的 Hugging Face token 正确
2. **找不到数据集**：确认数据集名称与配置正确
3. **内存问题**：使用 `subset_size` 参数限制大型数据集
4. **数据类型转换**：转换器可处理大多数数据类型，但复杂的嵌套结构可能需要自定义处理

### 获取帮助

* 查看 [Hugging Face Datasets 文档](https://huggingface.co/docs/datasets/) 了解数据集加载
* 查阅 [Hugging Face Hub 文档](https://huggingface.co/docs/hub/) 了解认证
* 数据集相关问题请联系 Hugging Face 支持
* 查看 Opik 文档了解追踪与评估功能

## 下一步

将 Hugging Face Datasets 与 Opik 集成后，你可以：

* 使用 Opik 的评估框架[评估你的 LLM 应用](../evaluation/overview.md)
* [创建数据集](../evaluation/advanced/manage_datasets.md)以测试和改进模型
* [设置反馈收集](../tracing/advanced/annotate_traces.md)以收集人工评估
* [监控性能](../tracing/concepts.md)，覆盖不同模型与配置