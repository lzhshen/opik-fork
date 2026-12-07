> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估你的智能体

> **提示**
>
> 在 Opik 2.0 中，实验与评估套件都是项目范围的。创建数据集时请务必指定 `project_name`。在 Python SDK 中，`evaluate()` 会把它的 Trace 记录到数据集所属的项目。

评估你的 LLM 应用可以让你对其性能建立信心。本指南将带你走完评估 LLM 链或智能体等复杂应用的完整流程。

评估分为五个步骤：

1. 为你的 LLM 应用添加追踪
2. 定义评估任务
3. 选择你要在其上评估应用的数据集
4. 选择你要用来评估应用的指标
5. 创建并运行评估实验

## 运行离线评估

### 1.（可选）为你的 LLM 应用添加追踪

虽然不是必需的，但我们建议为你的 LLM 应用添加追踪。这样可以让你对每次评估运行拥有
完整的可见性。在下面的示例中，我们将结合使用
`track` 装饰器与 `track_openai` 函数来追踪该 LLM 应用。

**`Python`**

```python title="Python" language="python" wordWrap
from opik import track
from opik.integrations.openai import track_openai
import openai

openai_client = track_openai(openai.OpenAI())

# This method is the LLM application that you want to evaluate
# Typically this is not updated when creating evaluations
@track
def your_llm_application(input: str) -> str:
    response = openai_client.chat.completions.create(
        model="gpt-3.5-turbo",
        messages=[{"role": "user", "content": input}],
    )

    return response.choices[0].message.content
```

> **提示**
>
> 这里我们添加了 `track` 装饰器，使这次 Trace 及其所有嵌套
> 步骤都被记录到平台，以便进一步分析。

### 2. 定义评估任务

为 LLM 应用添加好埋点之后，我们就可以定义评估
任务了。评估任务以数据集条目作为输入，并需要返回一个
字典，其键要与你所使用指标所期望的参数相匹配。在
这个示例中，我们可以这样定义评估任务：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { EvaluationTask } from "opik";
import { OpenAI } from "openai";

// Define dataset item type
type DatasetItem = {
input: string;
expected: string;
};

const llmTask: EvaluationTask<DatasetItem> = async (datasetItem) => {
    const { input } = datasetItem;

    const openai = new OpenAI();
    const response = await openai.chat.completions.create({
        model: "gpt-4o",
        messages: [
            { role: "system", content: "You are a coding assistant" },
            { role: "user", content: input }
        ],
    });

    return { output: response.choices[0].message.content };

};

```

**`Python`**

```python title="Python" language="python" wordWrap
def evaluation_task(x):
    return {
        "output": your_llm_application(x['user_question'])
    }
```

> **警告**
>
> 如果返回的字典与指标所期望的参数不匹配，
> 你会得到不一致的评估结果。

### 3. 选择评估数据集

为了创建评估实验，你需要有一个包含
全部测试用例的数据集。

如果你已经创建了数据集，可以使用获取或创建数据集的方法来
取回它。

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik();
const dataset = await client.getOrCreateDataset<DatasetItem>("Example dataset", "Evaluation dataset", "my-project");

// Opik deduplicates items that are inserted into a dataset so we can insert them
// for multiple times
await dataset.insert([
    {
        input: "Hello, world!",
        expected: "Hello, world!"
    },
    {
        input: "What is the capital of France?",
        expected: "Paris"
    },
]);
```

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_or_create_dataset(name="Example dataset", project_name="my-project")

# Opik deduplicates items that are inserted into a dataset so we can insert them
# for multiple times
dataset.insert([
    {
        "input": "Hello, world!",
        "expected_output": "Hello, world!"
    },
    {
        "input": "What is the capital of France?",
        "expected_output": "Paris"
    },
])
```

### 4. 选择评估指标

Opik 提供了一组可供选择的内置评估指标。它们分为两大类：

1. 启发式指标：这类指标本质上是确定性的，例如 `equals` 或 `contains`
2. LLM 作为评审：这类指标使用 LLM 来评判输出的质量；通常用于检测 `hallucinations` 或 `context relevance`

在同一个评估实验中，你可以使用多个指标来评估你的应用：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { ExactMatch } from "opik";

const exact_match_metric = new ExactMatch();

```

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import Hallucination

hallucination_metric = Hallucination()
```

> **提示**
>
> 每个指标都期望数据为某种特定格式。你需要确保
> 在步骤 2 中定义的任务以正确的格式返回数据。

### 5. 运行评估

现在我们已经有了要评估的任务、要用于评估的数据集，以及
要用于评估的指标，可以运行评估了：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" maxLines=1000 wordWrap
import { EvaluationTask, Opik, ExactMatch, evaluate } from "opik";
import { OpenAI } from "openai";

// Define dataset item type
type DatasetItem = {
    input: string;
    expected: string;
};

// Define the evaluation task
const llmTask: EvaluationTask<DatasetItem> = async (datasetItem) => {
    const { input } = datasetItem;

    const openai = new OpenAI();
    const response = await openai.chat.completions.create({
        model: "gpt-4o",
        messages: [
            { role: "system", content: "You are a coding assistant" },
            { role: "user", content: input }
        ],
    });

    return { output: response.choices[0].message.content };
};

// Get or create the dataset - items are automatically deduplicated
const client = new Opik();
const dataset = await client.getOrCreateDataset<DatasetItem>("Example dataset", "Evaluation dataset", "my-project");
await dataset.insert([
    {
        input: "Hello, world!",
        expected: "Hello, world!"
    },
    {
        input: "What is the capital of France?",
        expected: "Paris"
    },
]);

// Define the metric
const exact_match_metric = new ExactMatch();

// Run the evaluation
const result = await evaluate({
    dataset,
    task: llmTask,
    scoringMetrics: [exact_match_metric],
    experimentName: "Example Evaluation",
    projectName: "my-project",
});
console.log(`Experiment ID: ${result.experimentId}`);
console.log(`Experiment Name: ${result.experimentName}`);
console.log(`Total test cases: ${result.testResults.length}`);
```

**`Python`**

```python title="Python" language="python" maxLines=1000 wordWrap
import opik
from opik import Opik, track
from opik.evaluation import evaluate
from opik.evaluation.metrics import Equals, Hallucination
from opik.integrations.openai import track_openai
import openai

opik.configure(project_name="my-project")

# Define the task to evaluate
openai_client = track_openai(openai.OpenAI())

MODEL = "gpt-3.5-turbo"

@track
def your_llm_application(input: str) -> str:
    response = openai_client.chat.completions.create(
        model=MODEL,
        messages=[{"role": "user", "content": input}],
    )
    return response.choices[0].message.content

# Define the evaluation task
def evaluation_task(x):
    return {
        "output": your_llm_application(x['input'])
    }

# Create a simple dataset
client = Opik()
dataset = client.get_or_create_dataset(name="Example dataset", project_name="my-project")
dataset.insert([
    {"input": "What is the capital of France?"},
    {"input": "What is the capital of Germany?"},
])

# Define the metrics
hallucination_metric = Hallucination()

evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    experiment_config={
        "model": MODEL
    }
)
```

> **提示**
>
> 你可以使用 `experiment_config` 参数来存储关于评估任务的信息。
> 我们通常看到团队会存储提示词模板、
> 所用模型以及评估应用时所用的模型参数等信息。

### 6. 分析评估结果

评估完成后，你会得到一个指向 Opik UI 的链接，可在其中分析
评估结果。除了能够深入查看每个测试用例外，你还
可以并排比较多个实验。

![](../../../_assets/images/cacd77cb9ea5-833f4e896032aba1ac575be36682b24522e4769b774f17ac864fb53d2f4bc2e6.webp)

> **提示**
>
> **如果你使用 AI 编程助手进行开发，推荐这样做。** 一条命令 —— `opik configure` ——
> 即可同时安装 [MCP 服务器](../../prompt_engineering/mcp-server.md) 与 Opik 技能，之后你的助手便可在
> 它自身的开发迭代之间运行评估、读回评分，并持续进行直到
> 分数不再提升。每次运行都会作为一个实验保存下来，可供并排比较。
>
> 示例提示词：
>
> *"用 Opik 在 qa-regression 数据集上评估我的智能体，然后改进提示词并
> 重新运行评估，直到幻觉分数不再提升。随进展向我展示每个实验的
> 分数。"*

## 高级用法

### 评分方法缺少参数

当你遇到 `opik.exceptions.ScoreMethodMissingArguments` 异常时，意味着数据集
条目与任务输出字典并未包含评分方法所期望的全部参数。
evaluate 函数的工作方式是合并数据集条目与任务输出字典，
再把结果传给评分方法。例如，如果数据集条目包含键
`user_question` 与 `context`，而评估任务返回的字典包含键 `output`，
那么评分方法将被这样调用：`scoring_method.score(user_question='...', context= '...', output= '...')`。
如果评分方法期望的是另一组参数，这就会成为问题。

你可以通过更新数据集条目或评估任务以返回缺失的
参数，或者使用 `evaluate` 函数的 `scoring_key_mapping` 参数来解决。在上面的示例中，
如果评分方法期望 `input` 作为参数，你可以将 `user_question` 键映射到
`input` 键，如下所示：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
evaluation = evaluate({
    dataset,
    task: evaluation_task,
    scoringMetrics: [hallucination_metric],
    scoringKeyMapping: {"input": "user_question"},
})
```

**`Python`**

```python title="Python" language="python" wordWrap
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    scoring_key_mapping={"input": "user_question"},
)
```

### 将提示词关联到实验

[Opik 提示词库](../../prompt_engineering/getting-started.md)可用于为你的提示词模板做版本管理。

创建实验时，你可以将该实验关联到某个特定的提示词版本：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik, evaluate, evaluatePrompt } from 'opik';
import { Hallucination } from 'opik';

const client = new Opik();

// Create a prompt
const prompt = await client.createPrompt({
    name: "My prompt",
    prompt: "Translate to French: {{input}}",
    projectName: "my-project",
});

// Link prompt to evaluation experiment
await evaluatePrompt({
    dataset: myDataset,
    messages: [
        { role: "user", content: "Translate to French: {{input}}" },
    ],
    model: "gpt-4o",
    scoringMetrics: [new Hallucination()],
    prompts: [prompt],
    projectName: "my-project",
});
```

**`Python`**

```python title="Python" language="python" wordWrap
import opik

# Create a prompt
prompt = opik.Prompt(
    name="My prompt",
    prompt="...",
    project_name="my-project",
)

# Run the evaluation
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    prompts=[prompt],
)
```

现在该实验将关联到该提示词，让你可以查看使用某个特定提示词的所有实验：

![](../../../_assets/images/1741530ea0e6-2ec626ffaef0fc02ab08b22f982ee12a67fbd5bea04f785cdd71626990cc08d5.webp)

### 将 Trace 记录到特定项目

在 Python SDK 中，评估产生的 Trace 会被记录到你评估所用数据集所属的项目。请在创建数据集时设置项目。`evaluate()` 的 `project_name` 参数已弃用：当数据集已有所属项目时它会被忽略（并给出警告），而通过 SDK 创建的每个数据集都有所属项目。

在 TypeScript SDK 中，请使用 `evaluate` 的 `projectName` 选项：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
const evaluation = await evaluate({
    dataset,
    task: evaluation_task,
    scoringMetrics: [hallucination_metric],
    projectName: "hallucination-detection",
})
```

**`Python`**

```python title="Python" language="python" wordWrap
dataset = client.get_or_create_dataset(
    name="Example dataset",
    project_name="hallucination-detection",
)

evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
)
```

### 评估数据集的子集

你可以使用 `nb_samples` 参数指定评估要使用的样本数量。当你只想评估数据集的一个子集时，这很有用。

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
const evaluation = await evaluate({
    dataset,
    task: evaluation_task,
    scoringMetrics: [hallucination_metric],
    nbSamples: 10,
})
```

**`Python`**

```python title="Python" language="python" wordWrap
evaluation = evaluate(
    experiment_name="My experiment",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    nb_samples=10,
)
```

### 评估数据集的筛选子集

你可以使用 `dataset_filter_string` 参数只评估数据集条目的一个子集。当你想要针对特定类别的数据运行实验，或测试特定场景时，这很有用：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation import evaluate

# Evaluate only items with specific tags
evaluation = evaluate(
    experiment_name="Production test cases",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    dataset_filter_string='tags contains "production"',
)

# Evaluate items matching multiple conditions
evaluation = evaluate(
    experiment_name="Hard finance questions",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    dataset_filter_string='data.category = "finance" AND data.difficulty = "hard"',
)

# Filter by date range
evaluation = evaluate(
    experiment_name="Recent test cases",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    dataset_filter_string='created_at >= "2024-06-01T00:00:00Z"',
)
```

该过滤器使用 Opik 查询语言（OQL）语法。有关过滤语法与支持的列的更多细节，参见 [过滤语法](manage_datasets.md#过滤语法)。

> **提示**
>
> 你可以将过滤与其他参数（如 `nb_samples`）结合使用，以从筛选后的子集中评估特定数量的条目。

### 对数据集进行采样

你可以使用 `dataset_sampler` 参数指定用于采样数据集的采样器实例。
当你想要以不同于默认采样策略（接受所有条目）的方式对数据集采样时，这很有用。

例如，你可以使用 `RandomDatasetSampler` 对数据集进行随机采样：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation import samplers

evaluation = evaluate(
    experiment_name="My experiment",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    dataset_sampler=samplers.RandomDatasetSampler(max_samples=10),
)
```

在上面的示例中，评估将从数据集中随机采样 10 个条目。

此外，你可以通过继承 `BaseDatasetSampler` 并重写 `sample` 方法来实现自己的数据集采样器。

**`Python`**

```python title="Python" language="python" wordWrap
import re
from typing import List

from opik.api_objects.dataset import dataset_item
from opik.evaluation import samplers

class MyDatasetSampler(samplers.BaseDatasetSampler):

    def __init__(self, filter_string: str, field_name: str) -> None:
        self.filter_regex = re.compile(filter_string)
        self.field_name = field_name

    def sample(self, dataset: List[dataset_item.DatasetItem]) -> List[dataset_item.DatasetItem]:
        # Sample items from the dataset that match the filter string in the 'field_name' field
        return [item for item in filter(lambda x: self.filter_regex.search(x[self.field_name]), dataset)]

# Example usage
evaluation = evaluate(
    experiment_name="My experiment",
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    dataset_sampler=MyDatasetSampler(filter_string="\\.*SUCCESS\\.*", field_name="output"),
)

```

当你想要实现自定义采样策略时，实现自己的数据集采样器会很有用。例如，
你可以实现一个按某种过滤条件对数据集采样的采样器，如上面的示例所示。

### 分析评估结果

`evaluate` 函数返回一个 `EvaluationResult` 对象，其中包含评估结果。
你可以通过调用每个指标的 `aggregate_evaluation_scores` 方法来创建聚合统计：

**`Python`**

```python title="Python" language="python" wordWrap
    evaluation = evaluate(
        experiment_name="My experiment",
        dataset=dataset,
        task=evaluation_task,
        scoring_metrics=[hallucination_metric],
    )

    # Retrieve and print the aggregated scores statistics (mean, min, max, std) per metric
    scores = evaluation.aggregate_evaluation_scores()
    for metric_name, statistics in scores.aggregated_scores.items():
        print(f"{metric_name}: {statistics}")

```

聚合统计有助于分析评估结果，例如可用于比较不同模型或同一模型不同版本的
性能。

### 计算实验级指标

除了逐条目的指标之外，你还可以计算在所有测试结果之上汇总的实验级聚合指标。这些实验分数会显示在 Opik UI 中，与反馈分数并列，并可用于对实验排序和过滤。

实验分数会在所有测试结果收集完成后计算。你需要定义实验分数函数，它接收 `TestResult` 对象列表并返回表示聚合指标的 `ScoreResult` 对象列表。

**`Python`**

```python title="Python" language="python" wordWrap
from typing import List
from opik.evaluation import evaluate, test_result
from opik.evaluation.metrics import Hallucination, score_result

# Define an experiment score function
def compute_hallucination_max(
    test_results: List[test_result.TestResult],
) -> List[score_result.ScoreResult]:
    """Compute the maximum hallucination score across all test results."""
    hallucination_scores = [
        result.score_results[0].value 
        for result in test_results 
        if result.score_results and len(result.score_results) > 0
    ]
    
    if not hallucination_scores:
        return []
    
    return [
        score_result.ScoreResult(
            name="hallucination_metric (max)",
            value=max(hallucination_scores),
            reason=f"Maximum hallucination score across {len(hallucination_scores)} test cases"
        )
    ]

# Run evaluation with experiment scores
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[Hallucination()],
    experiment_scoring_functions=[compute_hallucination_max],
    experiment_name="My experiment"
)

# Access experiment scores from the result
print(f"Experiment scores: {evaluation.experiment_scores}")
```

> **提示**
>
> 实验分数会与反馈分数一起显示在 Opik UI 的实验表中。它们可用于对实验排序和过滤，从而便于基于聚合指标比较实验。

你可以定义多个实验分数函数来计算不同的聚合指标：

**`Python`**

```python title="Python" language="python" wordWrap
from typing import List
from opik.evaluation import evaluate, test_result
from opik.evaluation.metrics import Equals, score_result

def compute_accuracy_stats(
    test_results: List[test_result.TestResult],
) -> List[score_result.ScoreResult]:
    """Compute accuracy statistics across all test results."""
    accuracy_scores = [
        result.score_results[0].value 
        for result in test_results 
        if result.score_results and len(result.score_results) > 0
    ]
    
    if not accuracy_scores:
        return []
    
    return [
        score_result.ScoreResult(
            name="accuracy (mean)",
            value=sum(accuracy_scores) / len(accuracy_scores),
            reason=f"Mean accuracy across {len(accuracy_scores)} test cases"
        ),
        score_result.ScoreResult(
            name="accuracy (min)",
            value=min(accuracy_scores),
            reason=f"Minimum accuracy across {len(accuracy_scores)} test cases"
        ),
        score_result.ScoreResult(
            name="accuracy (max)",
            value=max(accuracy_scores),
            reason=f"Maximum accuracy across {len(accuracy_scores)} test cases"
        ),
    ]

evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[Equals()],
    experiment_scoring_functions=[compute_accuracy_stats],
    experiment_name="My experiment"
)
```

> **警告**
>
> 实验分数函数会在评估完成后接收所有测试结果。请确保你的函数能妥善处理空测试结果或缺失分数值等边界情况。

### Python SDK

#### 使用异步评估任务

`evaluate` 函数不支持 `async` 评估任务，如果你传入
异步任务，会得到类似这样的错误：

```python wordWrap
Input should be a valid dictionary [type=dict_type, input_value='<coroutine object kyc_qu...ng_task at 0x3336d0a40>', input_type=str]
```

由于并不总能将所有 LLM 逻辑都改造为不依赖异步逻辑，
我们建议在评估任务中使用 `asyncio.run`：

```python wordWrap
import asyncio

async def your_llm_application(input: str) -> str:
    return "Hello, World"

def evaluation_task(x):
    # your_llm_application here is an async function
    result = asyncio.run(your_llm_application(x['input']))
    return {
        "output": result
    }
```

这应当能解决问题，并让你得以运行评估。

> **提示**
>
> 如果你在 Jupyter notebook 中运行，需要在 notebook 顶部添加以下代码行：
>
> ```python wordWrap
> import nest_asyncio
> nest_asyncio.apply()
> ```
>
> 否则你可能会遇到错误 `RuntimeError: asyncio.run() cannot be called from a running event loop`

> **警告**
>
> `evaluate` 函数在底层使用多线程来加速评估运行。同时使用
> `asyncio` 与多线程可能导致意外行为以及难以调试的错误。
>
> 如果你遇到任何问题，可以通过将 `task_threads` 设为 1 来禁用 SDK 中的多线程：
>
> ```python wordWrap
> evaluation = evaluate(
>     dataset=dataset,
>     task=evaluation_task,
>     scoring_metrics=[hallucination_metric],
>     task_threads=1
> )
> ```

#### 禁用多线程

为了更高效地评估数据集，Opik 使用多个后台线程来评估数据集。如果这造成了问题，你可以通过将 `task_threads` 与 `scoring_threads` 设为 `1` 来禁用它们，这会让 Opik 在主线程中运行所有计算。

#### 向 `evaluation_task` 传递额外参数

有时你的评估任务除了数据集条目（通常称为 `x`）之外还需要额外的上下文。例如，你可能想传入模型名、系统提示词或预先初始化的客户端。
由于 `evaluate` 会针对每个数据集条目以 `task(x)` 的形式调用任务，推荐的做法是创建一个包装函数（或使用 `functools.partial`），在其中闭包捕获这些额外参数。

使用包装函数：

```python wordWrap
# Extra dependencies you want to provide to the task
MODEL = "gpt-4o"
IMAGE_TYPE = "thumbnail"

def evaluation_task(x, model, image_type, client, prompt):
    full_response = client.get_answer(
        x["question"],
        x["image_paths"][image_type],
        prompt.format(),
        model=model,
    )
    response = full_response["response"]
    return {
        "response": response,
        "bbox": full_response.get("bounding_boxes"),
        "image_url": full_response.get("image_url"),
    }

def make_task(model, image_type, client, prompt):
    # Return a unary function that evaluate() can call as task(x)
    def _task(x):
        return evaluation_task(x, model, image_type, client, prompt)
    return _task

task = make_task(MODEL, IMAGE_TYPE, bot, system_prompt)

evaluation = evaluate(
    dataset=dataset,
    task=task,  # evaluate will call task(x) for each item
    scoring_metrics=[levenshteinratio_metric],
    scoring_key_mapping={
        "input": "question",
        "output": "response",
        "reference": "expected_answer",
    },
)
```

### 使用评分函数

除了使用内置指标之外，Opik 还允许你定义自定义评分函数来评估你的 LLM 应用。评分函数让你完全掌控输出如何被评估，并可针对你的具体用例量身定制。

你可以使用两种类型的评分函数：

1. **普通评分函数**：使用 `dataset_item` 与 `task_outputs` 参数
2. **任务 Span 评分函数**：使用 `task_span` 参数进行高级评估

#### 在评估中使用普通评分函数

普通评分函数接收数据集输入与任务输出，非常适合评估 LLM 应用的最终结果：

**`Python`**

```python title="Python" language="python" wordWrap
from typing import Dict, Any
from opik.evaluation.metrics import score_result

def custom_equals_scorer(
    dataset_item: Dict[str, Any],
    task_outputs: Dict[str, Any]
) -> score_result.ScoreResult:
    """
    Custom scoring function that compares expected output with actual output.

    Args:
        dataset_item: Data from the dataset item (includes expected outputs)
        task_outputs: Outputs from the evaluation task
    """
    expected = dataset_item.get("expected_output")
    actual = task_outputs.get("output")

    if expected == actual:
        score = 1.0
        reason = "Perfect match"
    else:
        score = 0.0
        reason = f"Mismatch: expected '{expected}', got '{actual}'"

    return score_result.ScoreResult(
        name="custom_equals_scorer",
        value=score,
        reason=reason
    )
```

你可以将自定义评分函数与内置指标一起使用：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import evaluate
from opik.evaluation.metrics import Hallucination

# Create dataset
dataset = opik_client.create_dataset("custom_evaluation_dataset", project_name="my-project")
dataset.insert([
    {
        "input": "What is the capital of France?",
        "expected_output": "Paris"
    },
    {
        "input": "What is 2 + 2?",
        "expected_output": "4"
    }
])

# Define evaluation task
def evaluation_task(item):
    # Your LLM application logic here
    return {"output": your_llm_application(item["input"])}

# Run evaluation with custom scoring functions
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_functions=[
        custom_equals_scorer
    ],
    scoring_metrics=[
        Hallucination()  # Mix with built-in metrics
    ],
    experiment_name="Custom Scoring Experiment"
)
```

#### 任务 Span 评分函数

任务 Span 评分函数提供对 LLM 任务详细执行信息的访问。这类函数接收一个 `task_span` 参数，其中包含关于任务执行的结构化数据，包括输入、输出、元数据以及嵌套操作。

任务 Span 函数在设计用于评估以下内容时尤其有用：

* LLM 应用的内部结构与行为
* 执行模式等性能特征
* 复杂工作流中中间步骤的质量
* 成本与用量优化机会
* 智能体轨迹分析

##### 创建任务 Span 评分函数

任务 Span 评分函数接收一个 `task_span` 参数，它是一个 [`SpanModel`](https://www.comet.com/docs/opik/python-sdk-reference/message_processing_emulation/SpanModel.html) 对象：
**`Python`**

```python title="Python" language="python" wordWrap
from typing import Any
from opik.evaluation.metrics import score_result
from opik.message_processing.emulation.models import SpanModel

def execution_time_scorer(
    task_span: SpanModel
) -> score_result.ScoreResult:
    """
    Scoring function that evaluates based on execution time.

    Args:
        task_span: Complete execution information including timing
    """
    if task_span.start_time and task_span.end_time:
        duration = (task_span.end_time - task_span.start_time).total_seconds()

        # Score based on execution speed
        if duration < 1.0:
            score = 1.0
            reason = f"Fast execution: {duration:.2f}s"
        elif duration < 5.0:
            score = 0.8
            reason = f"Acceptable execution time: {duration:.2f}s"
        else:
            score = 0.5
            reason = f"Slow execution: {duration:.2f}s"
    else:
        score = 0.0
        reason = "Cannot determine execution time"

    return score_result.ScoreResult(
        name="execution_time_scorer",
        value=score,
        reason=reason
    )

def task_name_scorer(
    task_span: SpanModel
) -> score_result.ScoreResult:
    """
    Scoring function that validates the task span name.
    """
    expected_name = "your_llm_application"  # Adjust to your function name

    score = 1.0 if task_span.name == expected_name else 0.0
    reason = f"Task name: '{task_span.name}'"

    return score_result.ScoreResult(
        name="task_name_scorer",
        value=score,
        reason=reason
    )
```

##### 组合评分函数

你还可以创建同时使用数据集输入/输出与任务 Span 信息的评分函数：

**`Python`**

```python title="Python" language="python" wordWrap
def comprehensive_scorer(
    dataset_item: Dict[str, Any],
    task_outputs: Dict[str, Any],
    task_span: SpanModel
) -> score_result.ScoreResult:
    """
    Comprehensive scoring function using all available information.

    Args:
        dataset_item: Dataset item data
        task_outputs: Task execution outputs
        task_span: Detailed execution information
    """
    # Check output correctness
    expected = dataset_item.get("expected_output")
    actual = task_outputs.get("output")
    correctness_score = 1.0 if expected == actual else 0.0

    # Check execution efficiency
    if task_span.start_time and task_span.end_time:
        duration = (task_span.end_time - task_span.start_time).total_seconds()
        efficiency_score = 1.0 if duration < 2.0 else 0.5
    else:
        efficiency_score = 0.0

    # Combined score (weighted average)
    final_score = (correctness_score * 0.7) + (efficiency_score * 0.3)

    return score_result.ScoreResult(
        name="comprehensive_scorer",
        value=final_score,
        reason=f"Correctness: {correctness_score}, Efficiency: {efficiency_score}"
    )
```

##### 在评估中使用任务 Span 评分函数

任务 Span 评分函数可与评估框架无缝协作：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import track

@track  # Enable span collection for task span metrics
def evaluation_task(item):
    return {"output": your_llm_application(item["input"])}

# Run evaluation with task span scoring functions
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,  # Must be decorated with @track
    scoring_functions=[
        execution_time_scorer,
        task_name_scorer,
        comprehensive_scorer  # Mix different types
    ],
    experiment_name="Task Span Evaluation"
)
```

> **提示**
>
> 使用任务 Span 评分函数时，Opik 会自动启用 Span 收集与分析。你无需做任何特殊配置——系统会检测带有 `task_span` 参数的函数并妥善处理。

> **警告**
>
> 任务 Span 评分函数可以访问详细的执行信息，包括输入、输出和元数据。请注意敏感数据，并确保你的函数妥善处理这些信息。

### 使用任务 Span 评估指标

Opik 支持可分析 LLM 任务详细执行信息的高级评估指标。这些指标接收 `task_span` 参数，其中包含任务执行的结构化数据，包括输入、输出、元数据和嵌套操作。

任务 Span 指标尤其适用于评估：

* LLM 应用的内部结构与行为
* 诸如执行模式之类的性能特征
* 复杂工作流中中间步骤的质量
* 成本与用量优化机会
* 智能体轨迹

#### 创建任务 Span 指标

要创建任务 Span 评估指标，请定义一个指标类，在其 `score` 方法中接收 `task_span` 参数。`task_span` 参数是一个 [`SpanModel`](https://www.comet.com/docs/opik/python-sdk-reference/message_processing_emulation/SpanModel.html) 对象，包含任务执行的详细信息：

**`Python`**

```python title="Python" language="python" wordWrap
from typing import Any, Optional
from opik.evaluation.metrics import BaseMetric, score_result
from opik.message_processing.emulation.models import SpanModel

class ExecutionTimeMetric(BaseMetric):
def score(self, task_span: SpanModel, \*\*ignored_kwargs: Any) -> score_result.ScoreResult: # Calculate execution duration
if task_span.start_time and task_span.end_time:
duration = (task_span.end_time - task_span.start_time).total_seconds()

            # Score based on execution speed
            if duration < 1.0:
                score = 1.0
                reason = f"Fast execution: {duration:.2f}s"
            elif duration < 5.0:
                score = 0.8
                reason = f"Acceptable execution time: {duration:.2f}s"
            else:
                score = 0.5
                reason = f"Slow execution: {duration:.2f}s"
        else:
            score = 0.0
            reason = "Cannot determine execution time"

        return score_result.ScoreResult(
            value=score,
            name=self.name,
            reason=reason
        )

```

#### 在评估中使用任务 Span 指标

任务 Span 指标可与常规评估指标一同使用，并会被评估引擎自动检测：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import evaluate
from opik.evaluation.metrics import Equals

# Create both regular and task span metrics
equals_metric = Equals()
timing_metric = ExecutionTimeMetric()

# Run evaluation with mixed metric types
evaluation = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[
        equals_metric,        # Regular metric
        timing_metric,        # Task span metric
    ],
    experiment_name="Comprehensive Evaluation"
)
```

> **提示**
>
> 使用任务 Span 指标时，Opik 会自动启用 Span 收集与分析。你无需做任何特殊配置——系统会检测带有 `task_span` 参数的指标并妥善处理。

#### 访问 Span 层级

任务 Span 可以包含表示子操作的嵌套 Span。你可以分析完整的执行层级结构。

以下是一个会产生嵌套 Span 的已跟踪函数示例：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import track
from opik.integrations.openai import track_openai
import openai

openai_client = track_openai(openai.OpenAI())

@track
def research_topic(topic: str) -> str:
"""Main research function that creates nested spans."""

    # This will create a nested span for gathering context
    context = gather_context(topic)

    # This will create another nested span for analysis
    analysis = analyze_information(context, topic)

    # Final span for generating summary
    summary = generate_summary(analysis, topic)

    return summary

@track
def gather_context(topic: str) -> str:
"""Gather background context - creates its own span."""
response = openai_client.chat.completions.create(
model="gpt-3.5-turbo",
messages=[{
"role": "user",
"content": f"Provide background context about: {topic}"
}]
)
return response.choices[0].message.content

@track
def analyze_information(context: str, topic: str) -> str:
"""Analyze the gathered information - creates its own span."""
response = openai_client.chat.completions.create(
model="gpt-3.5-turbo",
messages=[{
"role": "user",
"content": f"Analyze this context about {topic}: {context}"
}]
)
return response.choices[0].message.content

@track
def generate_summary(analysis: str, topic: str) -> str:
"""Generate final summary - creates its own span."""
response = openai_client.chat.completions.create(
model="gpt-3.5-turbo",
messages=[{
"role": "user",
"content": f"Create a summary for {topic} based on: {analysis}"
}]
)
return response.choices[0].message.content

```

调用 `research_topic("artificial intelligence")` 时，Opik 会创建一个 Span 层级结构：

**`Python`**

```python title="Python" language="python" wordWrap
SpanModel(id='0199f2c5-4097-7139-8e20-ce93d10ca3b0',
          start_time=datetime.datetime(2025, 10, 17, 15, 23, 57, 462154, tzinfo=TzInfo(UTC)),
          name='research_topic',
          input={'topic': 'artificial intelligence'},
          output={'output': 'In summary, artificial intelligence is a field in computer science that focuses on '
                            'creating machines or software that can replicate human intelligence. This includes tasks '
                            'like learning, problem-solving, decision-making, and natural language processing. Recent '
                            'advancements in AI technologies have enabled machines to perform complex tasks such as '
                            'image and speech recognition, autonomous driving, and medical diagnosis. Different '
                            'approaches to AI include symbolic AI and machine learning, with deep learning using '
                            "neural networks to mimic the human brain's structure. AI has applications across various "
                            'industries, but also raises concerns about privacy, bias, and job displacement. As AI '
                            'continues to progress, it will be crucial to address ethical and societal issues related '
                            'to its implementation.'},
          tags=None,
          metadata=None,
          type='general',
          usage=None,
          end_time=datetime.datetime(2025, 10, 17, 15, 24, 5, 196086, tzinfo=TzInfo(UTC)),
          project_name='Default Project',
          spans=[SpanModel(id='0199f2c5-4098-7c21-a23e-c361eb71b9de',
                           start_time=datetime.datetime(2025, 10, 17, 15, 23, 57, 462447, tzinfo=TzInfo(UTC)),
                           name='gather_context',
                           input={'topic': 'artificial intelligence'},
                           output={'output': 'Artificial intelligence (AI) is a branch of computer science that '
                                             'focuses on creating machines or software that can perform tasks that '
                                             'typically require human intelligence. This includes tasks such as '
                                             'learning, problem-solving, decision-making, and natural language '
                                             'processing. AI technologies have advanced rapidly in recent years, '
                                             'enabling machines to perform increasingly complex tasks such as image '
                                             'and speech recognition, autonomous driving, and medical diagnosis.\n'
                                             '\n'
                                             'There are several approaches to AI, including symbolic AI, which relies '
                                             'on rules and logic, and machine learning, which involves training '
                                             'algorithms on large amounts of data to make predictions or decisions. '
                                             'Deep learning is a subset of machine learning that involves neural '
                                             'networks with multiple layers, mimicking the structure of the human '
                                             'brain.\n'
                                             '\n'
                                             'AI has a wide range of applications across various industries, including '
                                             'healthcare, finance, education, transportation, and entertainment. It '
                                             'has the potential to revolutionize many aspects of everyday life, but '
                                             'also raises ethical and societal concerns about privacy, bias, and job '
                                             'displacement.\n'
                                             '\n'
                                             'Overall, artificial intelligence represents a rapidly evolving field '
                                             'with the potential to greatly impact society in the coming years.'},
                           tags=None,
                           metadata=None,
                           type='general',
                           usage=None,
                           end_time=datetime.datetime(2025, 10, 17, 15, 24, 0, 23394, tzinfo=TzInfo(UTC)),
                           project_name='Default Project',
                           spans=[SpanModel(id='0199f2c5-4099-7bef-994a-36d67f95b652',
                                            start_time=datetime.datetime(2025, 10, 17, 15, 23, 57, 462529, tzinfo=TzInfo(UTC)),
                                            name='chat_completion_create',
                                            input={'messages': [{'content': 'Provide background context about: '
                                                                            'artificial intelligence',
                                                                 'role': 'user'}]},
                                            output={'choices': [{'finish_reason': 'stop',
                                                                 'index': 0,
                                                                 'logprobs': None,
                                                                 'message': {'annotations': [],
                                                                             'audio': None,
                                                                             'content': 'Artificial intelligence (AI) '
                                                                                        'is a branch of computer '
                                                                                        'science that focuses on '
                                                                                        'creating machines or software '
                                                                                        'that can perform tasks that '
                                                                                        'typically require human '
                                                                                        'intelligence. This includes '
                                                                                        'tasks such as learning, '
                                                                                        'problem-solving, '
                                                                                        'decision-making, and natural '
                                                                                        'language processing. AI '
                                                                                        'technologies have advanced '
                                                                                        'rapidly in recent years, '
                                                                                        'enabling machines to perform '
                                                                                        'increasingly complex tasks '
                                                                                        'such as image and speech '
                                                                                        'recognition, autonomous '
                                                                                        'driving, and medical '
                                                                                        'diagnosis.\n'
                                                                                        '\n'
                                                                                        'There are several approaches '
                                                                                        'to AI, including symbolic AI, '
                                                                                        'which relies on rules and '
                                                                                        'logic, and machine learning, '
                                                                                        'which involves training '
                                                                                        'algorithms on large amounts '
                                                                                        'of data to make predictions '
                                                                                        'or decisions. Deep learning '
                                                                                        'is a subset of machine '
                                                                                        'learning that involves neural '
                                                                                        'networks with multiple '
                                                                                        'layers, mimicking the '
                                                                                        'structure of the human '
                                                                                        'brain.\n'
                                                                                        '\n'
                                                                                        'AI has a wide range of '
                                                                                        'applications across various '
                                                                                        'industries, including '
                                                                                        'healthcare, finance, '
                                                                                        'education, transportation, '
                                                                                        'and entertainment. It has the '
                                                                                        'potential to revolutionize '
                                                                                        'many aspects of everyday '
                                                                                        'life, but also raises ethical '
                                                                                        'and societal concerns about '
                                                                                        'privacy, bias, and job '
                                                                                        'displacement.\n'
                                                                                        '\n'
                                                                                        'Overall, artificial '
                                                                                        'intelligence represents a '
                                                                                        'rapidly evolving field with '
                                                                                        'the potential to greatly '
                                                                                        'impact society in the coming '
                                                                                        'years.',
                                                                             'function_call': None,
                                                                             'refusal': None,
                                                                             'role': 'assistant',
                                                                             'tool_calls': None}}]},
                                            tags=['openai'],
                                            metadata={'created': 1760714637,
                                                      'created_from': 'openai',
                                                      'id': 'chatcmpl-CRgb7Al2eepM3s2aalsXUwSYYhX4f',
                                                      'model': 'gpt-3.5-turbo-0125',
                                                      'object': 'chat.completion',
                                                      'service_tier': 'default',
                                                      'system_fingerprint': None,
                                                      'type': 'openai_chat',
                                                      'usage': {'completion_tokens': 212,
                                                                'completion_tokens_details': {'accepted_prediction_tokens': 0,
                                                                                              'audio_tokens': 0,
                                                                                              'reasoning_tokens': 0,
                                                                                              'rejected_prediction_tokens': 0},
                                                                'prompt_tokens': 14,
                                                                'prompt_tokens_details': {'audio_tokens': 0,
                                                                                          'cached_tokens': 0},
                                                                'total_tokens': 226}},
                                            type='llm',
                                            usage={'completion_tokens': 212,
                                                   'original_usage.completion_tokens': 212,
                                                   'original_usage.completion_tokens_details.accepted_prediction_tokens': 0,
                                                   'original_usage.completion_tokens_details.audio_tokens': 0,
                                                   'original_usage.completion_tokens_details.reasoning_tokens': 0,
                                                   'original_usage.completion_tokens_details.rejected_prediction_tokens': 0,
                                                   'original_usage.prompt_tokens': 14,
                                                   'original_usage.prompt_tokens_details.audio_tokens': 0,
                                                   'original_usage.prompt_tokens_details.cached_tokens': 0,
                                                   'original_usage.total_tokens': 226,
                                                   'prompt_tokens': 14,
                                                   'total_tokens': 226},
                                            end_time=datetime.datetime(2025, 10, 17, 15, 24, 0, 23173, tzinfo=TzInfo(UTC)),
                                            project_name='Default Project',
                                            spans=[],
                                            feedback_scores=[],
                                            model='gpt-3.5-turbo-0125',
                                            provider='openai',
                                            error_info=None,
                                            total_cost=None,
                                            last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 0, 23320, tzinfo=TzInfo(UTC)))],
                           feedback_scores=[],
                           model=None,
                           provider=None,
                           error_info=None,
                           total_cost=None,
                           last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 0, 23407, tzinfo=TzInfo(UTC))),
                 SpanModel(id='0199f2c5-4a97-75b4-8067-293062038a45',
                           start_time=datetime.datetime(2025, 10, 17, 15, 24, 0, 23674, tzinfo=TzInfo(UTC)),
                           name='analyze_information',
                           input={'context': 'Artificial intelligence (AI) is a branch of computer science that '
                                             'focuses on creating machines or software that can perform tasks that '
                                             'typically require human intelligence. This includes tasks such as '
                                             'learning, problem-solving, decision-making, and natural language '
                                             'processing. AI technologies have advanced rapidly in recent years, '
                                             'enabling machines to perform increasingly complex tasks such as image '
                                             'and speech recognition, autonomous driving, and medical diagnosis.\n'
                                             '\n'
                                             'There are several approaches to AI, including symbolic AI, which relies '
                                             'on rules and logic, and machine learning, which involves training '
                                             'algorithms on large amounts of data to make predictions or decisions. '
                                             'Deep learning is a subset of machine learning that involves neural '
                                             'networks with multiple layers, mimicking the structure of the human '
                                             'brain.\n'
                                             '\n'
                                             'AI has a wide range of applications across various industries, including '
                                             'healthcare, finance, education, transportation, and entertainment. It '
                                             'has the potential to revolutionize many aspects of everyday life, but '
                                             'also raises ethical and societal concerns about privacy, bias, and job '
                                             'displacement.\n'
                                             '\n'
                                             'Overall, artificial intelligence represents a rapidly evolving field '
                                             'with the potential to greatly impact society in the coming years.',
                                  'topic': 'artificial intelligence'},
                           output={'output': 'Artificial intelligence, as described in the context, is a field within '
                                             'computer science that aims to create machines or software that can mimic '
                                             'human intelligence. This includes tasks such as learning, '
                                             'problem-solving, decision-making, and natural language processing. AI '
                                             'technologies have seen significant advancements in recent years, '
                                             'allowing machines to perform complex tasks like image and speech '
                                             'recognition, autonomous driving, and medical diagnosis.\n'
                                             '\n'
                                             'There are different approaches to AI, including symbolic AI and machine '
                                             'learning. Machine learning, in particular, involves training algorithms '
                                             'on large datasets to make predictions or decisions. Deep learning, a '
                                             'subset of machine learning, uses neural networks with multiple layers to '
                                             "imitate the human brain's structure.\n"
                                             '\n'
                                             'AI has a wide range of applications in various industries, from '
                                             'healthcare to entertainment. It has the potential to revolutionize many '
                                             'aspects of daily life, but also raises concerns about privacy, bias, and '
                                             'job displacement.\n'
                                             '\n'
                                             'In conclusion, artificial intelligence is a rapidly evolving field that '
                                             'has the potential to significantly impact society in the future. As '
                                             'advancements continue, it will be important to address ethical and '
                                             'societal issues related to AI implementation.'},
                           tags=None,
                           metadata=None,
                           type='general',
                           usage=None,
                           end_time=datetime.datetime(2025, 10, 17, 15, 24, 2, 363253, tzinfo=TzInfo(UTC)),
                           project_name='Default Project',
                           spans=[SpanModel(id='0199f2c5-4a98-72b5-a152-fdbfacbc6785',
                                            start_time=datetime.datetime(2025, 10, 17, 15, 24, 0, 23909, tzinfo=TzInfo(UTC)),
                                            name='chat_completion_create',
                                            input={'messages': [{'content': 'Analyze this context about artificial '
                                                                            'intelligence: Artificial intelligence '
                                                                            '(AI) is a branch of computer science that '
                                                                            'focuses on creating machines or software '
                                                                            'that can perform tasks that typically '
                                                                            'require human intelligence. This includes '
                                                                            'tasks such as learning, problem-solving, '
                                                                            'decision-making, and natural language '
                                                                            'processing. AI technologies have advanced '
                                                                            'rapidly in recent years, enabling '
                                                                            'machines to perform increasingly complex '
                                                                            'tasks such as image and speech '
                                                                            'recognition, autonomous driving, and '
                                                                            'medical diagnosis.\n'
                                                                            '\n'
                                                                            'There are several approaches to AI, '
                                                                            'including symbolic AI, which relies on '
                                                                            'rules and logic, and machine learning, '
                                                                            'which involves training algorithms on '
                                                                            'large amounts of data to make predictions '
                                                                            'or decisions. Deep learning is a subset '
                                                                            'of machine learning that involves neural '
                                                                            'networks with multiple layers, mimicking '
                                                                            'the structure of the human brain.\n'
                                                                            '\n'
                                                                            'AI has a wide range of applications '
                                                                            'across various industries, including '
                                                                            'healthcare, finance, education, '
                                                                            'transportation, and entertainment. It has '
                                                                            'the potential to revolutionize many '
                                                                            'aspects of everyday life, but also raises '
                                                                            'ethical and societal concerns about '
                                                                            'privacy, bias, and job displacement.\n'
                                                                            '\n'
                                                                            'Overall, artificial intelligence '
                                                                            'represents a rapidly evolving field with '
                                                                            'the potential to greatly impact society '
                                                                            'in the coming years.',
                                                                 'role': 'user'}]},
                                            output={'choices': [{'finish_reason': 'stop',
                                                                 'index': 0,
                                                                 'logprobs': None,
                                                                 'message': {'annotations': [],
                                                                             'audio': None,
                                                                             'content': 'Artificial intelligence, as '
                                                                                        'described in the context, is '
                                                                                        'a field within computer '
                                                                                        'science that aims to create '
                                                                                        'machines or software that can '
                                                                                        'mimic human intelligence. '
                                                                                        'This includes tasks such as '
                                                                                        'learning, problem-solving, '
                                                                                        'decision-making, and natural '
                                                                                        'language processing. AI '
                                                                                        'technologies have seen '
                                                                                        'significant advancements in '
                                                                                        'recent years, allowing '
                                                                                        'machines to perform complex '
                                                                                        'tasks like image and speech '
                                                                                        'recognition, autonomous '
                                                                                        'driving, and medical '
                                                                                        'diagnosis.\n'
                                                                                        '\n'
                                                                                        'There are different '
                                                                                        'approaches to AI, including '
                                                                                        'symbolic AI and machine '
                                                                                        'learning. Machine learning, '
                                                                                        'in particular, involves '
                                                                                        'training algorithms on large '
                                                                                        'datasets to make predictions '
                                                                                        'or decisions. Deep learning, '
                                                                                        'a subset of machine learning, '
                                                                                        'uses neural networks with '
                                                                                        'multiple layers to imitate '
                                                                                        "the human brain's structure.\n"
                                                                                        '\n'
                                                                                        'AI has a wide range of '
                                                                                        'applications in various '
                                                                                        'industries, from healthcare '
                                                                                        'to entertainment. It has the '
                                                                                        'potential to revolutionize '
                                                                                        'many aspects of daily life, '
                                                                                        'but also raises concerns '
                                                                                        'about privacy, bias, and job '
                                                                                        'displacement.\n'
                                                                                        '\n'
                                                                                        'In conclusion, artificial '
                                                                                        'intelligence is a rapidly '
                                                                                        'evolving field that has the '
                                                                                        'potential to significantly '
                                                                                        'impact society in the future. '
                                                                                        'As advancements continue, it '
                                                                                        'will be important to address '
                                                                                        'ethical and societal issues '
                                                                                        'related to AI implementation.',
                                                                             'function_call': None,
                                                                             'refusal': None,
                                                                             'role': 'assistant',
                                                                             'tool_calls': None}}]},
                                            tags=['openai'],
                                            metadata={'created': 1760714640,
                                                      'created_from': 'openai',
                                                      'id': 'chatcmpl-CRgbA7W6uLjdALHSqIYBRtCzY50s8',
                                                      'model': 'gpt-3.5-turbo-0125',
                                                      'object': 'chat.completion',
                                                      'service_tier': 'default',
                                                      'system_fingerprint': None,
                                                      'type': 'openai_chat',
                                                      'usage': {'completion_tokens': 215,
                                                                'completion_tokens_details': {'accepted_prediction_tokens': 0,
                                                                                              'audio_tokens': 0,
                                                                                              'reasoning_tokens': 0,
                                                                                              'rejected_prediction_tokens': 0},
                                                                'prompt_tokens': 226,
                                                                'prompt_tokens_details': {'audio_tokens': 0,
                                                                                          'cached_tokens': 0},
                                                                'total_tokens': 441}},
                                            type='llm',
                                            usage={'completion_tokens': 215,
                                                   'original_usage.completion_tokens': 215,
                                                   'original_usage.completion_tokens_details.accepted_prediction_tokens': 0,
                                                   'original_usage.completion_tokens_details.audio_tokens': 0,
                                                   'original_usage.completion_tokens_details.reasoning_tokens': 0,
                                                   'original_usage.completion_tokens_details.rejected_prediction_tokens': 0,
                                                   'original_usage.prompt_tokens': 226,
                                                   'original_usage.prompt_tokens_details.audio_tokens': 0,
                                                   'original_usage.prompt_tokens_details.cached_tokens': 0,
                                                   'original_usage.total_tokens': 441,
                                                   'prompt_tokens': 226,
                                                   'total_tokens': 441},
                                            end_time=datetime.datetime(2025, 10, 17, 15, 24, 2, 363045, tzinfo=TzInfo(UTC)),
                                            project_name='Default Project',
                                            spans=[],
                                            feedback_scores=[],
                                            model='gpt-3.5-turbo-0125',
                                            provider='openai',
                                            error_info=None,
                                            total_cost=None,
                                            last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 2, 363184, tzinfo=TzInfo(UTC)))],
                           feedback_scores=[],
                           model=None,
                           provider=None,
                           error_info=None,
                           total_cost=None,
                           last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 2, 363270, tzinfo=TzInfo(UTC))),
                 SpanModel(id='0199f2c5-53bb-7110-8832-51d9fa92285d',
                           start_time=datetime.datetime(2025, 10, 17, 15, 24, 2, 363463, tzinfo=TzInfo(UTC)),
                           name='generate_summary',
                           input={'analysis': 'Artificial intelligence, as described in the context, is a field within '
                                              'computer science that aims to create machines or software that can '
                                              'mimic human intelligence. This includes tasks such as learning, '
                                              'problem-solving, decision-making, and natural language processing. AI '
                                              'technologies have seen significant advancements in recent years, '
                                              'allowing machines to perform complex tasks like image and speech '
                                              'recognition, autonomous driving, and medical diagnosis.\n'
                                              '\n'
                                              'There are different approaches to AI, including symbolic AI and machine '
                                              'learning. Machine learning, in particular, involves training algorithms '
                                              'on large datasets to make predictions or decisions. Deep learning, a '
                                              'subset of machine learning, uses neural networks with multiple layers '
                                              "to imitate the human brain's structure.\n"
                                              '\n'
                                              'AI has a wide range of applications in various industries, from '
                                              'healthcare to entertainment. It has the potential to revolutionize many '
                                              'aspects of daily life, but also raises concerns about privacy, bias, '
                                              'and job displacement.\n'
                                              '\n'
                                              'In conclusion, artificial intelligence is a rapidly evolving field that '
                                              'has the potential to significantly impact society in the future. As '
                                              'advancements continue, it will be important to address ethical and '
                                              'societal issues related to AI implementation.',
                                  'topic': 'artificial intelligence'},
                           output={'output': 'In summary, artificial intelligence is a field in computer science that '
                                             'focuses on creating machines or software that can replicate human '
                                             'intelligence. This includes tasks like learning, problem-solving, '
                                             'decision-making, and natural language processing. Recent advancements in '
                                             'AI technologies have enabled machines to perform complex tasks such as '
                                             'image and speech recognition, autonomous driving, and medical diagnosis. '
                                             'Different approaches to AI include symbolic AI and machine learning, '
                                             "with deep learning using neural networks to mimic the human brain's "
                                             'structure. AI has applications across various industries, but also '
                                             'raises concerns about privacy, bias, and job displacement. As AI '
                                             'continues to progress, it will be crucial to address ethical and '
                                             'societal issues related to its implementation.'},
                           tags=None,
                           metadata=None,
                           type='general',
                           usage=None,
                           end_time=datetime.datetime(2025, 10, 17, 15, 24, 5, 196015, tzinfo=TzInfo(UTC)),
                           project_name='Default Project',
                           spans=[SpanModel(id='0199f2c5-53bc-7609-889b-b8b1e6f8e3ca',
                                            start_time=datetime.datetime(2025, 10, 17, 15, 24, 2, 363735, tzinfo=TzInfo(UTC)),
                                            name='chat_completion_create',
                                            input={'messages': [{'content': 'Create a summary for artificial '
                                                                            'intelligence based on: Artificial '
                                                                            'intelligence, as described in the '
                                                                            'context, is a field within computer '
                                                                            'science that aims to create machines or '
                                                                            'software that can mimic human '
                                                                            'intelligence. This includes tasks such as '
                                                                            'learning, problem-solving, '
                                                                            'decision-making, and natural language '
                                                                            'processing. AI technologies have seen '
                                                                            'significant advancements in recent years, '
                                                                            'allowing machines to perform complex '
                                                                            'tasks like image and speech recognition, '
                                                                            'autonomous driving, and medical '
                                                                            'diagnosis.\n'
                                                                            '\n'
                                                                            'There are different approaches to AI, '
                                                                            'including symbolic AI and machine '
                                                                            'learning. Machine learning, in '
                                                                            'particular, involves training algorithms '
                                                                            'on large datasets to make predictions or '
                                                                            'decisions. Deep learning, a subset of '
                                                                            'machine learning, uses neural networks '
                                                                            'with multiple layers to imitate the human '
                                                                            "brain's structure.\n"
                                                                            '\n'
                                                                            'AI has a wide range of applications in '
                                                                            'various industries, from healthcare to '
                                                                            'entertainment. It has the potential to '
                                                                            'revolutionize many aspects of daily life, '
                                                                            'but also raises concerns about privacy, '
                                                                            'bias, and job displacement.\n'
                                                                            '\n'
                                                                            'In conclusion, artificial intelligence is '
                                                                            'a rapidly evolving field that has the '
                                                                            'potential to significantly impact society '
                                                                            'in the future. As advancements continue, '
                                                                            'it will be important to address ethical '
                                                                            'and societal issues related to AI '
                                                                            'implementation.',
                                                                 'role': 'user'}]},
                                            output={'choices': [{'finish_reason': 'stop',
                                                                 'index': 0,
                                                                 'logprobs': None,
                                                                 'message': {'annotations': [],
                                                                             'audio': None,
                                                                             'content': 'In summary, artificial '
                                                                                        'intelligence is a field in '
                                                                                        'computer science that focuses '
                                                                                        'on creating machines or '
                                                                                        'software that can replicate '
                                                                                        'human intelligence. This '
                                                                                        'includes tasks like learning, '
                                                                                        'problem-solving, '
                                                                                        'decision-making, and natural '
                                                                                        'language processing. Recent '
                                                                                        'advancements in AI '
                                                                                        'technologies have enabled '
                                                                                        'machines to perform complex '
                                                                                        'tasks such as image and '
                                                                                        'speech recognition, '
                                                                                        'autonomous driving, and '
                                                                                        'medical diagnosis. Different '
                                                                                        'approaches to AI include '
                                                                                        'symbolic AI and machine '
                                                                                        'learning, with deep learning '
                                                                                        'using neural networks to '
                                                                                        "mimic the human brain's "
                                                                                        'structure. AI has '
                                                                                        'applications across various '
                                                                                        'industries, but also raises '
                                                                                        'concerns about privacy, bias, '
                                                                                        'and job displacement. As AI '
                                                                                        'continues to progress, it '
                                                                                        'will be crucial to address '
                                                                                        'ethical and societal issues '
                                                                                        'related to its '
                                                                                        'implementation.',
                                                                             'function_call': None,
                                                                             'refusal': None,
                                                                             'role': 'assistant',
                                                                             'tool_calls': None}}]},
                                            tags=['openai'],
                                            metadata={'created': 1760714643,
                                                      'created_from': 'openai',
                                                      'id': 'chatcmpl-CRgbDujtWhm4gH1bHDPeZIbJ4ChiV',
                                                      'model': 'gpt-3.5-turbo-0125',
                                                      'object': 'chat.completion',
                                                      'service_tier': 'default',
                                                      'system_fingerprint': None,
                                                      'type': 'openai_chat',
                                                      'usage': {'completion_tokens': 133,
                                                                'completion_tokens_details': {'accepted_prediction_tokens': 0,
                                                                                              'audio_tokens': 0,
                                                                                              'reasoning_tokens': 0,
                                                                                              'rejected_prediction_tokens': 0},
                                                                'prompt_tokens': 230,
                                                                'prompt_tokens_details': {'audio_tokens': 0,
                                                                                          'cached_tokens': 0},
                                                                'total_tokens': 363}},
                                            type='llm',
                                            usage={'completion_tokens': 133,
                                                   'original_usage.completion_tokens': 133,
                                                   'original_usage.completion_tokens_details.accepted_prediction_tokens': 0,
                                                   'original_usage.completion_tokens_details.audio_tokens': 0,
                                                   'original_usage.completion_tokens_details.reasoning_tokens': 0,
                                                   'original_usage.completion_tokens_details.rejected_prediction_tokens': 0,
                                                   'original_usage.prompt_tokens': 230,
                                                   'original_usage.prompt_tokens_details.audio_tokens': 0,
                                                   'original_usage.prompt_tokens_details.cached_tokens': 0,
                                                   'original_usage.total_tokens': 363,
                                                   'prompt_tokens': 230,
                                                   'total_tokens': 363},
                                            end_time=datetime.datetime(2025, 10, 17, 15, 24, 5, 195846, tzinfo=TzInfo(UTC)),
                                            project_name='Default Project',
                                            spans=[],
                                            feedback_scores=[],
                                            model='gpt-3.5-turbo-0125',
                                            provider='openai',
                                            error_info=None,
                                            total_cost=None,
                                            last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 5, 195954, tzinfo=TzInfo(UTC)))],
                           feedback_scores=[],
                           model=None,
                           provider=None,
                           error_info=None,
                           total_cost=None,
                           last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 5, 196032, tzinfo=TzInfo(UTC)))],
          feedback_scores=[],
          model=None,
          provider=None,
          error_info=None,
          total_cost=None,
          last_updated_at=datetime.datetime(2025, 10, 17, 15, 24, 5, 196101, tzinfo=TzInfo(UTC)))
```

你可以随后使用任务 Span 指标分析这一完整的执行层级：

**`Python`**

```python title="Python" language="python" wordWrap
class HierarchyAnalysisMetric(BaseMetric):
    def _analyze_hierarchy_recursively(self, span: SpanModel, hierarchy_stats: dict = None) -> dict:
        """Recursively analyze span hierarchy across the entire span tree."""
        if hierarchy_stats is None:
            hierarchy_stats = {
                'total_spans': 0,
                'llm_spans': 0,
                'tool_spans': 0,
                'other_spans': 0,
                'max_depth': 0,
                'current_depth': 0,
                'llm_span_names': [],
                'tool_span_names': []
            }

        # Count current span
        hierarchy_stats['total_spans'] += 1
        hierarchy_stats['max_depth'] = max(hierarchy_stats['max_depth'], hierarchy_stats['current_depth'])

        # Categorize span types
        if span.type == "llm":
            hierarchy_stats['llm_spans'] += 1
            hierarchy_stats['llm_span_names'].append(span.name)
        elif span.type == "tool":
            hierarchy_stats['tool_spans'] += 1
            hierarchy_stats['tool_span_names'].append(span.name)
        else:
            hierarchy_stats['other_spans'] += 1

        # Recursively analyze nested spans with depth tracking
        for nested_span in span.spans:
            hierarchy_stats['current_depth'] += 1
            self._analyze_hierarchy_recursively(nested_span, hierarchy_stats)
            hierarchy_stats['current_depth'] -= 1

        return hierarchy_stats

    def score(self, task_span: SpanModel, **ignored_kwargs: Any) -> score_result.ScoreResult:
        # Analyze hierarchy across the entire span tree
        # Only for illustrative purposes.
        # Please adjust for your specific use case!
        hierarchy_stats = self._analyze_hierarchy_recursively(task_span)

        total_operations = hierarchy_stats['total_spans']
        llm_operations = hierarchy_stats['llm_spans']
        tool_operations = hierarchy_stats['tool_spans']
        max_depth = hierarchy_stats['max_depth']

        # Analyze the complexity and structure of the operation
        if llm_operations > 5:
            # Many LLM calls might indicate inefficient processing
            if tool_operations == 0:
                score = 0.4
                reason = f"Over-complex operation: {llm_operations} LLM calls with no tool usage (depth: {max_depth})"
            else:
                score = 0.6
                reason = f"Complex operation: {llm_operations} LLM calls, {tool_operations} tool calls (depth: {max_depth})"
        elif llm_operations == 0:
            # No reasoning might indicate a purely mechanical process
            score = 0.3 if tool_operations > 0 else 0.1
            reason = f"No reasoning detected: {tool_operations} tool calls only" if tool_operations > 0 else "No LLM or tool operations detected"
        else:
            # Balanced approach with reasonable LLM usage
            balance_ratio = min(llm_operations, tool_operations) / max(llm_operations, tool_operations) if tool_operations > 0 else 0.8
            depth_bonus = 1.0 if max_depth <= 3 else max(0.8, 1.0 - (max_depth - 3) * 0.05)

            score = min(1.0, 0.7 + balance_ratio * 0.2 + depth_bonus * 0.1)

            if tool_operations > 0:
                reason = f"Well-structured operation: {llm_operations} LLM calls, {tool_operations} tool calls across {total_operations} spans (depth: {max_depth})"
            else:
                reason = f"Reasoning-focused operation: {llm_operations} LLM calls across {total_operations} spans (depth: {max_depth})"

        return score_result.ScoreResult(
            value=score,
            name=self.name,
            reason=reason
        )

```

对于上面给出的 `SpanModel` 层级结构，`HierarchyAnalysisMetric` 指标给出的分数将是：

```

    Score: 0.96, Reason: Reasoning-focused operation: 3 LLM calls across 7 spans (depth: 2)

```

#### 在本地快速测试任务 Span 指标

你可以通过在本地记录 Span，无需运行完整评估即可验证任务 Span 指标。SDK 提供一个上下文管理器，用于捕获代码块中创建的所有 Span/Trace，并在内存中暴露它们：

**`Python`**

```python title="Python" language="python" wordWrap
import opik
from opik import track
from opik.evaluation.metrics import score_result
from opik.message_processing.emulation.models import SpanModel

# Example metric under test
class ExecutionTimeMetric:
    def __init__(self, name: str = "execution_time_metric"):
        self.name = name

    def score(self, task_span: SpanModel, **_):
        if task_span.start_time and task_span.end_time:
            duration = (task_span.end_time - task_span.start_time).total_seconds()
            value = 1.0 if duration < 2.0 else 0.5
            reason = f"Duration: {duration:.2f}s"
        else:
            value = 0.0
            reason = "Missing timing information"
        return score_result.ScoreResult(value=value, name=self.name, reason=reason)

@track
def my_tracked_function(question: str) -> str:
    # Your LLM/tool code here that produces spans
    return f"Answer to: {question}"

with opik.record_traces_locally() as storage:
    # Execute tracked code that creates spans
    _ = my_tracked_function("What is the capital of France?")

    # Access the in-memory span tree (flush is automatic before reading)
    span_trees = storage.span_trees
    assert len(span_trees) > 0, "No spans recorded"
    root_span = span_trees[0]

    # Evaluate your task span metric directly
    metric = ExecutionTimeMetric()
    result = metric.score(task_span=root_span)
    print(result)
```

> **警告**
>
> 本地记录不能嵌套。如果已有记录块处于活动状态，再进入另一个记录块将抛出错误。

#### 任务 Span 指标的最佳实践

1. **关注执行模式**：使用任务 Span 指标评估应用的执行过程，而不只是最终输出
2. **与常规指标组合**：将任务 Span 指标与传统的基于输出的指标混合使用，以获得全面的评估
3. **分析性能**：利用耗时、成本和用量信息获取优化洞察
4. **优雅处理缺失数据**：始终检查可选 Span 属性中的 None 值

> **警告**
>
> 任务 Span 指标可以访问详细的执行信息，包括输入、输出和元数据。请注意敏感数据，并确保你的指标妥善处理这些信息。

### 访问已记录的实验

你可以通过 `get experiment by name` 方法，从 SDK 访问记录到平台的所有实验：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik({
    apiKey: "your-api-key",
    apiUrl: "https://www.comet.com/opik/api",
    projectName: "your-project-name",
    workspaceName: "your-workspace-name",
});
const experiments = await client.getExperimentsByName("My experiment");

// Access the first experiment content
const items = await experiments[0].getItems();
console.log(items);
```

**`Python`**

```python title="Python" language="python" wordWrap
import opik

# Get the experiment
opik_client = opik.Opik()
experiments = opik_client.get_experiments_by_name("My experiment")

# Access the first experiment content
items = experiments[0].get_items()
print(items)
```

```
```