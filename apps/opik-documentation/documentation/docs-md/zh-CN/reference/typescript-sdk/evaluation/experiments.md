> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 实验

> **注意**
>
> 在 Opik 2.0 中，实验的作用域为项目。运行实验时请务必指定 `projectName`，以便实验关联到正确的项目。

Opik 中的实验让你可以把 Trace（执行数据）与数据集条目关联起来，为评估和对比打下基础。实验让你能够跟踪、分析并对比 LLM 应用在不同版本、模型或配置下的表现。

## 什么是实验？

Opik 中的实验会把 Trace（LLM 执行记录）与数据集条目连接起来，建立一种支撑结构化评估与分析的关联。这种连接让你能够：

* 在同一数据集上对比不同的 LLM 实现
* 使用多种指标评估模型表现
* 跟踪随时间的改进或退化
* 分析不同版本上的反馈分数

## 创建与管理实验

TypeScript SDK 通过 `OpikClient` 类提供了多种创建和管理实验的方法。

### 获取实验

```typescript wordWrap
// Get all experiments with a specific name
const experiments = await opik.getExperimentsByName("my-experiment");

// Get a single experiment by name (first match if multiple exist)
const experiment = await opik.getExperiment("my-experiment");

// Get all experiments associated with a dataset
const datasetExperiments = await opik.getDatasetExperiments("my-dataset", 100); // Optional maxResults parameter (default: 100)
```

### 更新实验

```typescript wordWrap
// Update experiment name
await opik.updateExperiment("experiment-id", {
  name: "Updated Experiment Name"
});

// Update experiment configuration
await opik.updateExperiment("experiment-id", {
  experimentConfig: {
    model: "gpt-5",
    temperature: 0.7,
    promptTemplate: "Answer the following question: {question}"
  }
});

// Update both name and configuration
await opik.updateExperiment("experiment-id", {
  name: "Updated Experiment Name",
  experimentConfig: {
    model: "gpt-5",
    temperature: 0.7
  }
});
```

### 删除实验

```typescript wordWrap
// Delete an experiment by ID
await opik.deleteExperiment("experiment-id");
```

## 使用实验条目

实验条目是把数据集条目与 Trace 连接起来的核心组件。这些连接让你能够分析 LLM 应用在特定输入上的表现。

### 创建实验条目

```typescript wordWrap
import { ExperimentItemReferences } from "opik";

// Get an existing experiment
const experiment = await opik.getExperiment("my-experiment");

// Create references between dataset items and traces
const experimentItems = [
  new ExperimentItemReferences({
    datasetItemId: "dataset-item-1",
    traceId: "trace-id-1",
  }),
  new ExperimentItemReferences({
    datasetItemId: "dataset-item-2",
    traceId: "trace-id-2",
  }),
];

// Insert the experiment items
await experiment.insert(experimentItems);
```

### 检索实验条目

```typescript wordWrap
// Get all items in an experiment
const allItems = await experiment.getItems();

// Get a limited number of items
const limitedItems = await experiment.getItems({ maxResults: 50 });

// Get items with truncated data (improves performance for large datasets)
const truncatedItems = await experiment.getItems({ truncate: true });
```

## 实验 URL

获取在 Opik Web 界面中查看该实验的 URL：

```typescript wordWrap
const url = await experiment.getUrl();
console.log(`View experiment at: ${url}`);
```

## 数据结构

### Experiment

表示 Opik 中把 Trace 与数据集条目连接起来的实验：

```typescript wordWrap
class Experiment {
  readonly id: string; // Unique identifier of the experiment
  readonly name?: string; // Optional name of the experiment
  readonly datasetName: string; // Name of the dataset associated with the experiment

  // Creates new experiment items by linking traces with dataset items
  insert(experimentItemReferences: ExperimentItemReferences[]): Promise<void>;

  // Retrieves experiment items with options for pagination and data truncation
  getItems(options?: {
    maxResults?: number; // Maximum number of items to retrieve
    truncate?: boolean; // Whether to truncate large data fields
  }): Promise<ExperimentItemContent[]>;

  // Gets the URL to view the experiment in the Opik web interface
  getUrl(): Promise<string>;
}
```

### ExperimentItemReferences

把数据集条目连接到 Trace 的引用：

```typescript wordWrap
interface ExperimentItemReferences {
  readonly datasetItemId: string; // ID of the dataset item
  readonly traceId: string; // ID of the trace
}
```

### ExperimentItemContent

实验条目的内容，包含评估数据与反馈分数：

```typescript wordWrap
interface ExperimentItemContent {
  readonly id?: string; // Experiment item ID
  readonly datasetItemId: string; // Dataset item ID
  readonly traceId: string; // Trace ID
  readonly datasetItemData?: JsonListStringCompare; // Dataset item data
  readonly evaluationTaskOutput?: JsonListStringCompare; // Evaluation task output
  readonly feedbackScores: FeedbackScore[]; // Feedback scores for the item
}
```

### FeedbackScore

表示实验条目的反馈分数：

```typescript wordWrap
interface FeedbackScore {
  categoryName: string; // Category of the feedback
  name: string; // Name of the feedback metric
  reason?: string; // Optional reason for the score
  value: number; // Score value
  source: string; // Source of the feedback
}
```