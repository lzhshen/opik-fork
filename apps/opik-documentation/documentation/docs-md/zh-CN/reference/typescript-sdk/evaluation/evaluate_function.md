> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Evaluate 函数

> **注意**
>
> 在 Opik 2.0 中，实验是项目范围的。调用 `evaluate()` 时请务必指定 `projectName`，以便结果与正确的项目关联。

`evaluate` 函数让你使用可自定义的指标，基于数据集对 LLM 任务运行全面的评估。

```typescript wordWrap
async function evaluate(options: EvaluateOptions): Promise<EvaluationResult>;
```

## 参数

该函数接受单个 `options` 参数，类型为 `EvaluateOptions`，包含以下属性：

| 参数                | 类型                        | 必填 | 描述                                                                                                                |
| ------------------- | --------------------------- | ---- | ------------------------------------------------------------------------------------------------------------------- |
| `dataset`           | `Dataset \| DatasetVersion` | 是   | 用于评估的数据集或数据集版本。使用 `DatasetVersion` 可将评估固定到特定快照以实现可复现。                            |
| `task`              | `EvaluationTask`            | 是   | 要执行的特定 LLM 任务                                                                                               |
| `scoringMetrics`    | `BaseMetric[]`              | 否   | 可选，用于评估模型性能的指标数组（例如准确率、F1 分数）                                                             |
| `experimentName`    | `string`                    | 否   | 可选，此评估实验的名称，用于跟踪和报告                                                                              |
| `projectName`       | `string`                    | 否   | 可选，用于将此实验关联到的项目标识                                                                                  |
| `experimentConfig`  | `Record<string, unknown>`   | 否   | 可选，实验的配置项，以键值对形式提供                                                                                |
| `nbSamples`         | `number`                    | 否   | 可选，要从数据集中评估的样本数量（若未指定则默认为全部）                                                            |
| `client`            | `OpikClient`                | 否   | 可选，用于跟踪的 Opik 客户端实例                                                                                    |
| `scoringKeyMapping` | `ScoringKeyMappingType`     | 否   | 可选，数据集键与评分指标输入之间的映射                                                                              |

## 返回

该函数返回一个 Promise，解析为 `EvaluationResult` 对象，包含：

* 所有已评估样本的聚合分数
* 各样本的单独结果
* 执行元数据

## 使用示例

```typescript wordWrap
import {
  evaluate,
  EvaluationTask,
  Opik,
  BaseMetric,
  EvaluationScoreResult,
  ExactMatch,
} from "opik";
import OpenAI from "openai";

// Initialize clients
const openai = new OpenAI();
const opik = new Opik();

// Define dataset item type
type DatasetItem = {
  input: string;
  expected_output: string;
  metadata: {
    category: string;
    difficulty: string;
    version: number;
  };
};

// Define LLM task
const llmTask: EvaluationTask<DatasetItem> = async (datasetItem) => {
  const { input } = datasetItem;

  const response = await openai.responses.create({
    model: "gpt-5-nano",
    instructions: "You are a coding assistant",
    input,
  });

  return { output: response.output_text };
};

async function runEvaluation() {
  // Get or create dataset
  const dataset = await opik.getOrCreateDataset<DatasetItem>("example-dataset", "Evaluation dataset", "my-project");

  // Run evaluation
  const result = await evaluate({
    dataset,
    task: llmTask,
    scoringMetrics: [new ExactMatch()],
    experimentName: "Example Evaluation",
    projectName: "my-project",

    // Map the output of the task and dataset item data to the expected metric inputs
    scoringKeyMapping: {
      expected: "expected_output",
    },
  });
}
```

### 评估指定版本

为了可复现的评估，请使用 `DatasetVersion` 而非 `Dataset`：

```typescript wordWrap
// Get a specific version for reproducible evaluation
const dataset = await opik.getOrCreateDataset<DatasetItem>("example-dataset", "Evaluation dataset", "my-project");
const v2 = await dataset.getVersionView("v2");

const result = await evaluate({
  dataset: v2,
  task: llmTask,
  scoringMetrics: [new ExactMatch()],
  experimentName: "Pinned to v2",
  projectName: "my-project",
});
// Experiment is linked to version v2, not latest
```

## 说明

* 该函数会自动在 Opik 中创建实验，以便跟踪和分析
* 若未提供 `client`，则使用全局 Opik 客户端实例
* 你可以提供类型参数，为数据集及任务的输入、输出正确标注类型
* 评估过程中的错误会被正确记录并重新抛出