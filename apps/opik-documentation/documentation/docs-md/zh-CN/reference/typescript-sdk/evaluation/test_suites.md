> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 测试套件

> **注意**
>
> 测试套件以项目为作用域。创建测试套件时请指定 `projectName`，以确保其关联到正确的项目。

测试套件是为你的 LLM 应用预先配置的回归测试。它们可验证提示词变更、模型更新或代码修改不会破坏现有功能——把真实生产故障固化为可复用的测试用例。

一个测试套件由以下部分组成：

* **条目（Items）** —— 输入数据集（以及它们所需的任何上下文），每个条目可选择带有条目级断言与执行策略覆盖
* **全局断言** —— 应用于每个条目的自然语言检查（由 LLM 评审执行）
* **执行策略** —— 每个条目运行多少次，以及其中多少次运行必须通过

关于通过 Ollie、UI 或 SDK 构建测试套件的完整讲解，请参阅[构建评估套件](../../../evaluation/building_evaluation_suites.md)。本页是 SDK 的 API 参考。

## 创建与管理测试套件

TypeScript SDK 通过 `OpikClient` 类提供了多个创建与管理测试套件的方法。

```typescript wordWrap
import { Opik } from "opik";

const opik = new Opik();

// Create a new test suite with suite-level assertions
const suite = await opik.createTestSuite({
  name: "customer-support-qa",
  description: "Regression tests for the support agent",
  projectName: "my-project",
  globalAssertions: [
    "The response is grounded in the provided documentation context",
    "The response directly addresses the user's question",
  ],
  globalExecutionPolicy: { runsPerItem: 2, passThreshold: 2 },
});

// Get an existing test suite, or create it if it doesn't exist
const suite2 = await opik.getOrCreateTestSuite({
  name: "customer-support-qa",
  projectName: "my-project",
});

// Get an existing test suite by name
const existing = await opik.getTestSuite("customer-support-qa", "my-project");

// List test suites
const suites = await opik.getTestSuites(100, "my-project");

// Delete a test suite
await opik.deleteTestSuite("customer-support-qa", "my-project");
```

> **提示**
>
> 测试套件由一个评估类型的数据集支撑——`createTestSuite`/`getTestSuite` 等与 `createDataset`/`getDataset` 相互独立，不会解析通过数据集 API 创建的套件，反之亦然。

## 使用测试套件条目

```typescript wordWrap
// Insert items — item-level assertions/execution policy are optional
// and add to (not replace) the suite-level ones
await suite.insert([
  {
    data: { question: "How do I reset my password?" },
  },
  {
    data: { question: "Can I use this with Kubernetes?" },
    assertions: ["The response does NOT claim Kubernetes is supported"],
    executionPolicy: { runsPerItem: 3, passThreshold: 2 },
  },
]);

// Update existing items (each item must include an `id`)
await suite.update([
  { id: "item-1", assertions: ["The response is under 3 sentences"] },
]);

// Retrieve items, with item-level and suite-level policy merged
const items = await suite.getItems();

// Retrieve items with the raw, unmerged stored payload — evaluators as
// EvaluatorItemWrite[] rather than decoded assertion strings, and the
// item-level executionPolicy only (not merged with the suite default)
const rawItems = await suite.getRawItems();

// Delete specific items
await suite.delete(["item-1", "item-2"]);

// Delete all items in the suite
await suite.clear();
```

### 更新单个条目的断言或执行策略

```typescript wordWrap
await suite.updateItemAssertions("item-1", [
  "The response cites a specific step from the provided context",
]);

await suite.updateItemExecutionPolicy("item-1", {
  runsPerItem: 5,
  passThreshold: 4,
});

// Or update both at once
await suite.updateItem("item-1", {
  assertions: ["The response is polite"],
  executionPolicy: { runsPerItem: 3, passThreshold: 2 },
});
```

## 执行策略

执行策略控制每个条目运行多少次，以及其中多少次运行必须通过——这对于处理 LLM 输出的非确定性很有用。

* 如果某个**运行（run）**的所有断言都通过，则该运行通过
* 如果某个**条目（item）**满足 `runsPassed >= passThreshold`，则该条目通过
* 套件的**通过率（pass rate）**是已通过条目数与条目总数的比值

```typescript wordWrap
// Read the suite-level defaults
const assertions = await suite.getGlobalAssertions();
const policy = await suite.getGlobalExecutionPolicy();

// Update suite-level assertions and/or execution policy
await suite.updateTestSettings({
  globalAssertions: [
    "The response is grounded in the provided context",
    "The response is concise",
  ],
  globalExecutionPolicy: { runsPerItem: 5, passThreshold: 3 },
});
```

## 运行测试套件

`runTests` 是执行测试套件的主要入口：它会针对每个条目运行你的 task，使用套件配置的断言为结果打分，并返回通过/失败结果。

```typescript wordWrap
import { runTests } from "opik";

const result = await runTests({
  testSuite: suite,
  task: async (item) => ({
    input: item,
    output: await myLLM(item.question),
  }),
});

console.log(result.allItemsPassed, result.passRate);
```

> **注意**
>
> `input` 应只包含智能体在生成响应时实际接收到的数据。LLM 评审使用 `input` 和 `output` 来评估断言——如果在 `input` 中包含期望答案之类的字段，评审可能会利用它们通过本应失败的断言。

每次运行都会在 Opik 中创建一个单独的实验，因此你可以在仪表盘中针对同一套件比较多次运行（例如两个提示词版本）。`evaluateTestSuite` 是 `runTests` 所构建的底层函数，当你需要原始的 `EvaluationResult` 而非套件形态的 `TestSuiteResult` 时很有用。

## 测试套件版本

与数据集一样，测试套件也是带版本的。通用版本模型请参阅[数据集](datasets.md)——`TestSuite` 上提供了相同的 `DatasetVersion` 风格的方法：

```typescript wordWrap
const currentVersion = await suite.getCurrentVersionName();
const versionInfo = await suite.getVersionInfo();
const v2 = await suite.getVersionView("v2");
```

## API 参考

### OpikClient 测试套件方法

#### `createTestSuite`

创建一个新的测试套件。

**参数：**

* `options: CreateTestSuiteOptions` - `{ name, description?, globalAssertions?, globalExecutionPolicy?, tags?, projectName? }`

**返回：** `Promise<TestSuite>` - 创建出的测试套件

#### `getTestSuite`

按名称获取已有的测试套件。

**参数：**

* `name: string` - 要获取的测试套件名称
* `projectName?: string` - 可选的 project 名称，用于限定查找范围。未提供时使用客户端配置的 project。

**返回：** `Promise<TestSuite>`

**抛出：** 若测试套件不存在则抛出 `DatasetNotFoundError`

#### `getOrCreateTestSuite`

按名称获取已有的测试套件，若不存在则创建。

**参数：**

* `options: CreateTestSuiteOptions` - 与 `createTestSuite` 形状相同

**返回：** `Promise<TestSuite>` - 已存在或新创建的测试套件

#### `deleteTestSuite`

按名称删除测试套件。

**参数：**

* `name: string` - 要删除的测试套件名称
* `projectName?: string` - 可选的 project 名称，用于限定查找范围。未提供时使用客户端配置的 project。

**返回：** `Promise<void>`

#### `getTestSuites`

返回指定上限内的所有测试套件。

**参数：**

* `maxResults?: number` - 返回的测试套件最大数量（默认：1000）
* `projectName?: string` - 可选的 project 名称，用于过滤。未提供时使用客户端配置的 project。

**返回：** `Promise<TestSuite[]>`

#### `getTestSuiteExperiments`

获取与某个测试套件关联的所有实验。

**参数：**

* `name: string` - 测试套件名称
* `maxResults?: number` - 返回的实验最大数量（默认：100）
* `projectName?: string` - 可选的 project 名称，用于限定套件查找范围。未提供时使用客户端配置的 project。

**返回：** `Promise<TestSuiteExperiment[]>` - 每个条目携带由后端填充的套件专用断言聚合数据（`passRate`、`passedCount`、`totalCount`、`assertionScores`）

**抛出：** 若测试套件不存在则抛出 `DatasetNotFoundError`

### TestSuite 类方法

#### `insert`

向测试套件中插入新条目。

**参数：**

* `items: TestSuiteItem[]` - `{ data, assertions?, description?, executionPolicy? }[]`

**返回：** `Promise<void>`

#### `update`

更新已有条目。每个条目必须包含 `id`。

**参数：**

* `items: UpdateTestSuiteItem[]` - `{ id, data?, assertions?, description?, executionPolicy? }[]`

**返回：** `Promise<void>`

**抛出：** 若任一条目缺少 `id` 则抛出 `Error`

#### `getItems`

获取条目，其中条目级断言已解码，条目级执行策略已与套件级默认值合并。

**参数：**

* `nbSamples?: number` - 最多获取的条目数（默认：全部）
* `lastRetrievedId?: string` - 用于分页的不透明游标

**返回：** `Promise<Array<{ id, data, description?, assertions, executionPolicy }>>`

#### `getRawItems`

获取条目，存储的负载原样保留——`evaluators` 为原始 `EvaluatorItemWrite[]`（不会解码为断言字符串），`executionPolicy` 仅为条目级值（不与套件默认值合并）。当你需要按原样检查或转发已存储配置时使用此方法。

**参数：**

* `nbSamples?: number` - 最多获取的条目数（默认：全部）
* `lastRetrievedId?: string` - 用于分页的不透明游标

**返回：** `Promise<RawTestSuiteItem[]>`

#### `delete`

从测试套件中删除条目。

**参数：**

* `itemIds: string[]` - 要删除的条目 ID 列表

**返回：** `Promise<void>`

#### `clear`

删除测试套件中的所有条目。

**返回：** `Promise<void>`

#### `getGlobalAssertions`

**返回：** `Promise<string[]>` - 套件级断言

#### `getGlobalExecutionPolicy`

**返回：** `Promise<Required<ExecutionPolicy>>` - 套件级执行策略（`{ runsPerItem, passThreshold }`）

#### `updateTestSettings`

更新套件级断言和/或执行策略。省略的字段保留其当前值。

**参数：**

* `options: UpdateTestSuiteOptions` - `{ globalAssertions?, globalExecutionPolicy? }` —— 至少提供其一

**返回：** `Promise<void>`

#### `updateItem`

更新单个条目的断言和/或执行策略。

**参数：**

* `itemId: string`
* `options: { assertions?: string[]; executionPolicy?: ExecutionPolicy }` - 至少提供其一

**返回：** `Promise<void>`

#### `updateItemAssertions`

`updateItem(itemId, { assertions })` 的简写。

**参数：**

* `itemId: string`
* `assertions: string[]`

**返回：** `Promise<void>`

#### `updateItemExecutionPolicy`

`updateItem(itemId, { executionPolicy })` 的简写。

**参数：**

* `itemId: string`
* `executionPolicy: ExecutionPolicy`

**返回：** `Promise<void>`

#### `getTags`

**返回：** `Promise<string[]>`

#### `getItemsCount`

**返回：** `Promise<number | undefined>`

#### `getCurrentVersionName`

**返回：** `Promise<string | undefined>` - 最新版本名称（例如 `"v1"`），若不存在版本则为 `undefined`

#### `getVersionInfo`

**返回：** `Promise<DatasetVersionPublic | undefined>`

#### `getVersionView`

**参数：**

* `versionName: string` - 例如 `"v1"`、`"v2"`

**返回：** `Promise<DatasetVersion>`

**抛出：** 若版本不存在则抛出 `DatasetVersionNotFoundError`

### `runTests`

运行测试套件的主要入口。

```typescript wordWrap
async function runTests(options: RunTestsOptions): Promise<TestSuiteResult>;
```

| Parameter          | Type                      | Required | Description                                                                 |
| ------------------ | ------------------------- | -------- | --------------------------------------------------------------------------- |
| `testSuite`        | `TestSuite`               | Yes      | 要运行的测试套件                                                            |
| `task`             | `EvaluationTask`          | Yes      | 接收每个条目的数据，必须返回 `{ input, output }`                            |
| `experimentName`   | `string`                  | No       | 为本次运行所创建实验的可选名称                                              |
| `projectName`      | `string`                  | No       | 可选，将实验关联到的 project（默认使用套件所属 project）                    |
| `experimentConfig` | `Record<string, unknown>` | No       | 可选，存储在实验上的配置                                                    |
| `prompts`          | `Prompt[]`                | No       | 可选，与实验关联的提示词                                                    |
| `experimentTags`   | `string[]`                | No       | 可选，与实验关联的标签                                                      |
| `model`            | `string`                  | No       | 可选，为 LLM 评审评估器覆盖模型名称                                         |
| `taskThreads`      | `number`                  | No       | 并发执行 task 的数量（默认：16，与 Python SDK 一致）                        |
| `nbSamples`        | `number`                  | No       | 限制参与评估的条目数量（默认：全部）                                        |

**返回：** `Promise<TestSuiteResult>`

### `evaluateTestSuite`

`runTests` 所构建的底层函数。它使用套件数据集版本元数据中存储的评估器与执行策略来运行测试套件，并返回原始的 `EvaluationResult`，而非套件形态的 `TestSuiteResult`。

```typescript wordWrap
async function evaluateTestSuite(
  options: EvaluateTestSuiteOptions
): Promise<EvaluationResult>;
```

**参数：** 与 [`evaluate`](evaluate_function.md) 形状相同，另加 `dataset`（即套件的数据集）。

**返回：** `Promise<EvaluationResult>`

## 数据结构

### TestSuiteResult

运行测试套件的结果。由 `runTests` 返回。

```typescript wordWrap
class TestSuiteResult {
  readonly allItemsPassed: boolean;
  readonly itemsPassed: number;
  readonly itemsTotal: number;
  readonly passRate: number | undefined;
  readonly itemResults: Map<string, ItemResult>;
  readonly experimentId: string;
  readonly experimentName?: string;
  readonly experimentUrl?: string;
  readonly suiteName?: string;
  readonly totalTime?: number;

  // Converts the result to a plain report object (camelCase keys), grouping
  // test results by trial and including per-item pass/fail and assertion detail
  toReportDict(): Record<string, unknown>;

  // Alias for toReportDict()
  toDict(): Record<string, unknown>;
}
```

### ItemResult

单个测试套件条目的结果，在 `TestSuiteResult.itemResults` 中以 `datasetItemId` 为键。

```typescript wordWrap
type ItemResult = {
  datasetItemId: string;
  passed: boolean;
  // Whether this item had at least one assertion evaluated across any of its runs
  hasAssertions: boolean;
  runsPassed: number;
  runsTotal: number;
  // Configured runsPerItem from the execution policy
  configuredRunsPerItem: number;
  passThreshold: number;
  testResults: EvaluationTestResult[];
};
```

### TestSuiteExperiment

表示针对测试套件运行的一次实验。它继承 `Experiment`（见[实验](experiments.md)），并附加了后端仅为测试套件实验填充的断言聚合统计（对普通数据集实验为 `undefined`）。

```typescript wordWrap
class TestSuiteExperiment extends Experiment {
  readonly passRate?: number;
  readonly passedCount?: number;
  readonly totalCount?: number;
  readonly assertionScores?: AssertionScoreAveragePublic[];
}
```

### CreateTestSuiteOptions

```typescript wordWrap
interface CreateTestSuiteOptions {
  name: string;
  description?: string;
  globalAssertions?: string[];
  globalExecutionPolicy?: ExecutionPolicy;
  tags?: string[];
  projectName?: string;
}
```

### ExecutionPolicy

```typescript wordWrap
interface ExecutionPolicy {
  runsPerItem?: number;
  passThreshold?: number;
}
```