> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 数据集

> **注意**
>
> 在 Opik 2.0 中，数据集是项目范围的。创建数据集时请务必指定 `projectName`，以便它们与正确的项目关联。

Opik TypeScript SDK 提供了创建和管理数据集的强大功能。Opik 中的数据集是一组数据项的集合，可用于多种用途，包括评估。

## 数据集基础

Opik 中的数据集是数据项的具名集合。每个数据集：

* 具有唯一标识符和名称
* 包含共享同一结构的数据项
* 支持强大的去重能力
* 可用于评估

## TypeScript 类型安全

Opik SDK 的关键特性之一是对数据集的强 TypeScript 类型支持。你可以为数据集项定义自定义类型，以确保整个应用中的类型安全：

```typescript wordWrap
// Define a custom dataset item type
type QuestionAnswerItem = {
  question: string;
  answer: string;
  metadata: {
    category: string;
    difficulty: string;
  };
};

// Create a typed dataset
const dataset = await opik.createDataset<QuestionAnswerItem>(
  "qa-dataset", // Dataset name
  "Question-Answer pairs for evaluation", // Dataset description
  "my-project" // Project name
);
```

## 使用数据集

### 创建数据集

```typescript wordWrap
// Create a new dataset
await opik.createDataset<YourItemType>(
  "dataset-name",
  "Optional dataset description",
  "my-project"
);

// Get an existing dataset or create it if it doesn't exist
const dataset = await opik.getOrCreateDataset<YourItemType>(
  "dataset-name",
  "Optional dataset description",
  "my-project"
);
```

### 管理数据集项

```typescript wordWrap
// Insert items
await dataset.insert([
  { id: "item1", question: "What is ML?", answer: "Machine learning is..." },
  {
    id: "item2",
    question: "What is AI?",
    answer: "Artificial intelligence is...",
  },
]);

// Update existing items
await dataset.update([
  {
    id: "item1",
    question: "What is Machine Learning?",
    answer: "Updated answer...",
  },
]);

// Delete specific items
await dataset.delete(["item1", "item2"]);

// Clear all items from the dataset
await dataset.clear();
```

> **提示**
>
> Opik SDK 在向数据集插入数据项时会自动处理去重。该特性确保相同的项不会被多次添加。

### 获取数据集项

```typescript wordWrap
// Get a specific number of items
const items = await dataset.getItems(10);

// Get items with pagination
const firstBatch = await dataset.getItems(10);
const lastItemId = firstBatch[firstBatch.length - 1].id;
const nextBatch = await dataset.getItems(10, lastItemId);
```

### 使用 JSON

```typescript wordWrap
// Import items from a JSON string
const jsonData = JSON.stringify([
  {
    query: "What is the capital of France?",
    response: "Paris",
    tags: ["geography", "europe"],
  },
]);

// Map JSON keys to dataset item fields
const keysMapping = {
  query: "question", // 'query' in JSON becomes 'question' in dataset item
  response: "answer", // 'response' in JSON becomes 'answer' in dataset item
  tags: "metadata.tags", // 'tags' in JSON becomes 'metadata.tags' in dataset item
};

// Specify keys to ignore
const ignoreKeys = ["irrelevant_field"];

// Insert from JSON with mapping
await dataset.insertFromJson(jsonData, keysMapping, ignoreKeys);

// Export dataset to JSON with custom key mapping
const exportMapping = { question: "prompt", answer: "completion" };
const exportedJson = await dataset.toJson(exportMapping);
```

## 使用数据集版本

数据集版本是不可变快照。使用 `DatasetVersion` 进行可复现的评估，确保无论后续如何变更，使用的都是同一份数据。

### 获取指定版本

```typescript wordWrap
const dataset = await opik.getDataset("my-dataset");

// Get a read-only view of version v2
const v2 = await dataset.getVersionView("v2");

// Access version metadata
console.log(v2.versionName);     // "v2"
console.log(v2.itemsTotal);      // 150
console.log(v2.createdAt);       // Date object

// Get items from this version
const items = await v2.getItems();

// Export to JSON with key mapping
const json = await v2.toJson({ input: "question", output: "answer" });
```

### 检查当前版本

```typescript wordWrap
// Get the latest version name
const currentVersion = await dataset.getCurrentVersionName();
// Returns: "v3" (or undefined if no versions)

// Get detailed version info
const info = await dataset.getVersionInfo();
if (info) {
  console.log(`${info.versionName}: ${info.itemsTotal} items`);
  console.log(`Tags: ${info.tags?.join(", ")}`);
}
```

### 在评估中使用

将 `DatasetVersion` 传给 `evaluate()` 以获得可复现的实验：

```typescript wordWrap
import { evaluate, Opik, ExactMatch } from "opik";

const opik = new Opik();
const dataset = await opik.getDataset("qa-dataset");

// Pin to a specific version
const v2 = await dataset.getVersionView("v2");

const result = await evaluate({
  dataset: v2,  // Uses v2 items, not latest
  task: myTask,
  scoringMetrics: [new ExactMatch()],
  experimentName: "Evaluation on v2",
  projectName: "my-project",
});
```

> **提示**
>
> 在比较实验（A/B 测试）时，请使用同一数据集版本，以便将变更带来的影响与数据差异隔离开。

## API 参考

> **信息**
>
> 泛型类型参数 `T` 表示 `DatasetItem` 类型，它定义了该数据集中存储项的结构。

### OpikClient 数据集方法

#### `createDataset<T>`

创建新数据集。

**参数：**

* `name: string` - 数据集名称
* `description?: string` - 数据集的可选描述
* `projectName?: string` - 用于限定数据集范围的可选项目名称。若未提供，则使用客户端已配置的项目。

**返回：** `Promise<Dataset<T>>` - 一个 Promise，解析为创建好的 Dataset 对象

#### `getDataset<T>`

按名称获取已有数据集。

**参数：**

* `name: string` - 要获取的数据集名称
* `projectName?: string` - 用于限定数据集查找范围的可选项目名称。若未提供，则使用客户端已配置的项目。

**返回：** `Promise<Dataset<T>>` - 一个 Promise，解析为 Dataset 对象

#### `getOrCreateDataset<T>`

按名称获取已有数据集，若不存在则创建。

**参数：**

* `name: string` - 数据集名称
* `description?: string` - 可选描述（仅在创建新数据集时使用）
* `projectName?: string` - 用于限定数据集范围的可选项目名称。若未提供，则使用客户端已配置的项目。

**返回：** `Promise<Dataset<T>>` - 一个 Promise，解析为已有或新建的 Dataset 对象

#### `getDatasets<T>`

获取数据集列表。

**参数：**

* `maxResults?: number` - 可选，要获取的数据集最大数量（默认：100）
* `projectName?: string` - 用于按项目筛选数据集的可选项目名称。若未提供，则使用客户端已配置的项目。

**返回：** `Promise<Dataset<T>[]>` - 一个 Promise，解析为 Dataset 对象数组

#### `deleteDataset`

按名称删除数据集。

**参数：**

* `name: string` - 要删除的数据集名称

**返回：** `Promise<void>`

### Dataset 类方法

#### `insert`

向数据集插入新项，并自动去重。

**参数：**

* `items: T[]` - 要添加到数据集的对象列表

**返回：** `Promise<void>`

#### `update`

更新数据集中已有的项。

**参数：**

* `items: T[]` - 要在数据集中更新的对象列表（必须包含 ID）

**返回：** `Promise<void>`

#### `delete`

从数据集中删除项。

**参数：**

* `itemIds: string[]` - 要删除的项 ID 列表

**返回：** `Promise<void>`

#### `clear`

删除数据集中的所有项。

**返回：** `Promise<void>`

#### `getItems`

从数据集中获取项。

**参数：**

* `nbSamples?: number` - 可选，要获取的项数量（若未设置，则返回所有项）
* `lastRetrievedId?: string` - 可选，用于分页的最后一次获取的项 ID

**返回：** `Promise<T[]>` - 一个 Promise，解析为数据集项数组

#### `insertFromJson`

从 JSON 字符串向数据集插入项。

**参数：**

* `jsonArray: string` - 数组格式的 JSON 字符串
* `keysMapping?: Record<string, string>` - 可选字典，将 JSON 键映射为数据集项字段名
* `ignoreKeys?: string[]` - 可选，构造数据集项时要忽略的键数组

**返回：** `Promise<void>`

#### `toJson`

将数据集导出为 JSON 字符串。

**参数：**

* `keysMapping?: Record<string, string>` - 可选字典，将数据集项字段名映射为输出 JSON 键

**返回：** `Promise<string>` - 数据集中所有项的 JSON 字符串表示

### 数据集版本方法

#### `getVersionView`

获取指定数据集版本的只读视图。

**参数：**

* `versionName: string` - 版本名称（例如 "v1"、"v2"）

**返回：** `Promise<DatasetVersion<T>>`

**抛出：** 若版本不存在，则抛出 `DatasetVersionNotFoundError`

#### `getCurrentVersionName`

获取最新版本的名称。

**返回：** `Promise<string | undefined>` - 版本名称；若无版本则为 undefined

#### `getVersionInfo`

获取最新版本的元数据。

**返回：** `Promise<DatasetVersionPublic | undefined>` - 版本信息；若无则为 undefined

### DatasetVersion 类

特定版本下数据集项的只读视图。无法修改数据。

#### 属性

| 属性                | 类型                    | 描述                     |
| ------------------- | ----------------------- | ------------------------ |
| `name`              | `string`                | 数据集名称               |
| `id`                | `string`                | 数据集 ID                |
| `versionId`         | `string \| undefined`   | 版本的唯一 ID            |
| `versionName`       | `string \| undefined`   | 版本名称（例如 "v1"）    |
| `versionHash`       | `string \| undefined`   | 内容哈希                 |
| `tags`              | `string[] \| undefined` | 版本标签                 |
| `isLatest`          | `boolean \| undefined`  | 是否为最新版本           |
| `itemsTotal`        | `number \| undefined`   | 版本中的项总数           |
| `itemsAdded`        | `number \| undefined`   | 相较上一版本新增的项数   |
| `itemsModified`     | `number \| undefined`   | 相较上一版本修改的项数   |
| `itemsDeleted`      | `number \| undefined`   | 相较上一版本删除的项数   |
| `changeDescription` | `string \| undefined`   | 版本说明                 |
| `createdAt`         | `Date \| undefined`     | 创建时间戳               |
| `createdBy`         | `string \| undefined`   | 创建者                   |

#### `getItems`

从该版本获取项。

**参数：**

* `nbSamples?: number` - 要获取的项数量（默认：全部）

**返回：** `Promise<T[]>` - 数据集项数组

#### `toJson`

将版本项导出为 JSON 字符串。

**参数：**

* `keysMapping?: Record<string, string>` - 将字段名映射为输出键

**返回：** `Promise<string>` - JSON 字符串

#### `getVersionInfo`

获取完整的版本元数据对象。

**返回：** `DatasetVersionPublic` - 版本信息