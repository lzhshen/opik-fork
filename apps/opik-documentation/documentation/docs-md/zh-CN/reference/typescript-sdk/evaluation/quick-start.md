> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 快速开始

**只需 15 分钟**，即可学会使用 Opik 的 TypeScript SDK 评估你的 AI 模型。本指南将带你创建数据集、定义评估任务，并使用内置指标分析结果——开始基于数据对你的 AI 系统做出决策所需的全部内容。

> **提示**
>
> 在 Opik 2.0 中，数据集和实验的作用域为项目，而非工作区。请向 `getOrCreateDataset()` 和 `evaluate()` 传入 `projectName`，将它们关联到正确的项目。

## 完整可运行示例

💡 **复制、粘贴并运行** 以下完整示例，它会：

1. 为 AI 评估创建结构化数据集
2. 使用 OpenAI 的最新模型定义评估任务
3. 使用内置指标运行评估并分析结果

```typescript wordWrap
import { config } from "dotenv";
import { evaluate, EvaluationTask, Opik, ExactMatch } from "opik";
import OpenAI from "openai";

// Load environment variables from .env file
config();

// Initialize the OpenAI client
const client = new OpenAI();

// Create an Opik client
const opik = new Opik();

// define the type for DatasetItem
type DatasetItem = {
  input: string;
  expected_output: string;
  metadata: {
    category: string;
    difficulty: string;
    version: number;
  };
};

// Retrieve the existing dataset by name
const retrievedDataset = await opik.getOrCreateDataset<DatasetItem>(
  "testDataset",
  "Evaluation dataset",
  "my-project"
);

// Add items to a dataset
const itemsToAdd = [
  {
    input: "What is machine learning?",
    expected_output:
      "Machine learning is a type of artificial intelligence that enables systems to learn and improve from experience without being explicitly programmed.",
    metadata: { category: "AI basics", difficulty: "beginner", version: 1 },
  },
];
await retrievedDataset.insert(itemsToAdd);

// Define a task that takes a dataset item and returns a result
const llmTask: EvaluationTask<DatasetItem> = async (datasetItem) => {
  const { input } = datasetItem;

  const response = await client.responses.create({
    model: "gpt-5-nano",
    instructions: "You are a coding assistant that talks like a pirate",
    input,
  });

  return { output: response.output_text };
};

// Run evaluation
const result = await evaluate({
  dataset: retrievedDataset,
  task: llmTask,
  scoringMetrics: [new ExactMatch()],
  experimentName: "My First Evaluation",
  projectName: "my-project",

  // map the output of the task and dataset item data to the expected metric inputs
  scoringKeyMapping: {
    expected: "expected_output",
  },
});

console.log(`Experiment ID: ${result.experimentId}`);
console.log(`Experiment Name: ${result.experimentName}`);
console.log(`Total test cases: ${result.testResults.length}`);
```

## 分步详解

### 1. 设置环境

```typescript wordWrap
import { config } from "dotenv";
import { evaluate, EvaluationTask, Opik, ExactMatch } from "opik";
import OpenAI from "openai";

// Load environment variables from .env file
config();

// Initialize the OpenAI client
const client = new OpenAI();

// Create an Opik client
const opik = new Opik();
```

本节导入所需依赖并配置评估环境。`dotenv` 包会从 `.env` 文件安全地加载你的 API Key：

```
OPENAI_API_KEY=your_openai_api_key
OPIK_API_KEY=your_opik_api_key
OPIK_PROJECT_NAME=your_opik_project_name
OPIK_WORKSPACE=your_opik_workspace
```

### 2. 构建结构化评估数据集

```typescript wordWrap
// Create an Opik client
const opik = new Opik();

// define the type for DatasetItem
type DatasetItem = {
  input: string;
  expected_output: string;
  metadata: {
    category: string;
    difficulty: string;
    version: number;
  };
};

// Retrieve the existing dataset by name
const retrievedDataset = await opik.getOrCreateDataset<DatasetItem>(
  "testDataset",
  "Evaluation dataset",
  "my-project"
);

// Add items to a dataset
const itemsToAdd = [
  {
    input: "What is machine learning?",
    expected_output:
      "Machine learning is a type of artificial intelligence that enables systems to learn and improve from experience without being explicitly programmed.",
    metadata: { category: "AI basics", difficulty: "beginner", version: 1 },
  },
];
await retrievedDataset.insert(itemsToAdd);
```

本节创建具备完整 TypeScript 支持的评估数据集：

* **初始化客户端**：连接到 Opik 的评估平台
* **定义 schema**：为数据集条目使用 TypeScript 类型，获得完整的 IDE 自动补全
* **检索或创建**：使用 `getOrCreateDataset` 无缝处理已有或新建的数据集
* **添加评估条目**：用输入、期望输出以及丰富的元数据构建测试用例，便于筛选和分析

> 📌 **最佳实践**：为每个条目添加描述性元数据，以便在 Opik UI 中进行强大的筛选和分析。

### 3. 定义评估任务

```typescript wordWrap
// Define a task that takes a dataset item and returns a result
const llmTask: EvaluationTask<DatasetItem> = async (datasetItem) => {
  const { input } = datasetItem;

  const response = await client.responses.create({
    model: "gpt-5-nano", // Use any model you need to evaluate
    instructions: "You are a coding assistant that talks like a pirate",
    input,
  });

  return { output: response.output_text };
};
```

你的评估任务：

* **接收数据集条目**：自动处理数据集中的每个条目
* **与任意 API 集成**：适用于 OpenAI、Anthropic、你自己的模型或任何 API
* **返回结构化输出**：将结果打包为可直接用于评估的格式

### 4. 运行评估

```typescript wordWrap
// Run evaluation with a built-in ExactMatch metric
const result = await evaluate({
  dataset: retrievedDataset,
  task: llmTask,
  scoringMetrics: [new ExactMatch()], // Use multiple metrics for comprehensive evaluation
  experimentName: "My First Evaluation",
  projectName: "my-project",

  // map the output of the task and dataset item data to the expected metric inputs
  scoringKeyMapping: {
    expected: "expected_output",
  },
});

console.log(`Experiment URL: ${result.resultUrl}`); // Direct link to view results
```

这一次函数调用包含：

* 我们创建的数据集
* 我们定义的 LLM 任务
* 内置的 `ExactMatch` 指标，用于精确比较输出
* 实验的名称
* 用于连接数据集字段与指标输入的键映射

## 预期输出

运行这段代码后，你将得到一个包含以下内容的评估结果对象：

* `experimentId`：评估实验的唯一标识符
* `experimentName`：你提供的名称
* `testResults`：每个数据集条目的结果数组
  * `testCase`：包含输入数据和输出
  * `scoreResults`：来自每个指标的分数数组
* `resultUrl`：在 Opik 平台查看详细结果的链接

```typescript wordWrap
{
  "experimentId": "01975908-818f-765a-abv6-08d179c15610",
  "experimentName": "My First Evaluation",
  "testResults": [
    {
      "testCase": {
        "traceId": "01975908-82dc-73fd-862d-dd51152ddse1",
        "datasetItemId": "01975908-810c-7663-b7a3-e3ae94484ca9",
        "scoringInputs": {
          "input": "What is machine learning?",
          "metadata": {
            "category": "AI basics",
            "difficulty": "beginner",
            "version": 1
          },
          "expected_output": "Machine learning is a type of artificial intelligence that enables systems to learn and improve from experience without being explicitly programmed.",
          "id": "01975908-810c-7663-b7a3-e3ae43884ca9",
          "output": "Arrr, machine learnin' be a way for computers to learn from data, akin to teachin' a parrot new tricks! Instead of givin' exact instructions, ye feed the machine lots o' examples, and it figures out how to make decisions on its own. It be useful for predictin' things, findin' patterns, and even speakin' like a fine pirate! 🏴‍☠️",
          "expected": "Machine learning is a type of artificial intelligence that enables systems to learn and improve from experience without being explicitly programmed."
        },
        "taskOutput": {
          "output": "Arrr, machine learnin' be a way for computers to learn from data, akin to teachin' a parrot new tricks! Instead of givin' exact instructions, ye feed the machine lots o' examples, and it figures out how to make decisions on its own. It be useful for predictin' things, findin' patterns, and even speakin' like a fine pirate! 🏴‍☠️"
        }
      },
      "scoreResults": [
        {
          "name": "exact_match",
          "value": 0,
          "reason": "Exact match: No match"
        }
      ]
    }
  ],
  "resultUrl": "https://comet.com/opik/api/v1/session/redirect/experiments/?experiment_id=01975908-818f-765a-abv6-08d179c15610&dataset_id=01975908-810c-7663-b7a3-e3ae94484ca9&path=aHR0cHM6Ly9kZXYuY29tZXQuY29tL29dfWsvYXBp"
}
```

## 故障排查与最佳实践

### API Key 问题

```
Error: Unauthorized: Invalid API key
```

* 确认你已正确设置 `.env` 文件
* 验证你的 API Key 有效且具备正确的权限

### 指标输入映射

```
Error: Metric 'ExactMatch' is skipped, missing required arguments: expected. Available arguments: output.
```

* 检查你的 `scoringKeyMapping`，确保其正确映射到数据集结构
* 确认所有指标所需的输入都已通过任务输出或映射提供
* 该消息会记录为该指标失败分数的 `reason`（见下文），因此条目上的其他指标仍会被评分

### 指标评分失败

如果某个指标在处理条目时抛出异常（评审 API 错误、速率限制、缺少参数），`evaluate()` 会继续运行，并为该指标记录一个失败分数，而不是将其丢弃：

```json wordWrap
{
  "name": "hallucination_metric",
  "value": 0,
  "reason": "<error message>",
  "scoringFailed": true
}
```

* 失败分数会以 `value: 0` 出现在 `result.testResults[].scoreResults` 中。在自行计算聚合结果时，请按 `scoringFailed` 过滤。
* 失败分数不计入指标平均值，也不会记录到 Trace 上。
* 摘要会在平均值旁显示有多少个分数失败，例如 `hallucination_metric: 0.9000 (avg) - 3 failed`。如果某个指标的所有分数都失败，则显示 `None (avg)`。
* 如果任务本身抛出异常，该条目会得到一个名为 `__opik_task_error__` 的失败分数。它会被单独报告，不包含在指标行中。
* 在测试套件中，抛出异常的评估器会使该条目的运行失败。它不会作为断言结果发送到 Opik。