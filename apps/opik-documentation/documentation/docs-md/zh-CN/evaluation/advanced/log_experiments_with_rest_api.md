> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 手动记录实验

> **注意**
>
> 在 Opik 2.0 中，数据集与实验都是项目级作用域。创建数据集和运行实验时，请务必指定 `project_name`，使它们关联到正确的项目。

评估 LLM 应用能让你对 LLM 应用的表现有信心。本指南将演示如何基于已经计算好的数据手动创建
实验。

> **提示**
>
> 本指南聚焦于记录预先计算好的评估结果。如果你想由 Opik 计算指标来运行评估，
> 请参考[评估你的智能体](evaluate_your_llm.md)指南。

该流程包含以下关键步骤：

1. 用测试用例创建数据集
2. 准备评估结果
3. 批量记录实验条目

## 1. 创建数据集

首先，你需要创建一个包含测试用例的数据集。该数据集将与
你的实验关联。

**`TypeScript`**

```typescript title="TypeScript" language="typescript" maxLines=1000 wordWrap
import { Opik } from "opik";

const client = new Opik({
  apiKey: "your-api-key",
  apiUrl: "https://www.comet.com/opik/api",
  projectName: "your-project-name",
  workspaceName: "your-workspace-name",
});
const dataset = await client.getOrCreateDataset("My dataset");

await dataset.insert([
  {
    user_question: "What is the capital of France?",
    expected_output: "Paris"
  },
  {
    user_question: "What is the capital of Japan?",
    expected_output: "Tokyo"
  },
  {
    user_question: "What is the capital of Brazil?",
    expected_output: "Brasília"
  }
]);
```

**`Python`**

```python title="Python" language="python" maxLines=1000 wordWrap
from opik import Opik
import opik

# Configure Opik
opik.configure()

# Create dataset items
dataset_items = [
    {
        "user_question": "What is the capital of France?",
        "expected_output": "Paris"
    },
    {
        "user_question": "What is the capital of Japan?",
        "expected_output": "Tokyo"
    },
    {
        "user_question": "What is the capital of Brazil?",
        "expected_output": "Brasília"
    }
]

# Get or create a dataset
client = Opik()
dataset = client.get_or_create_dataset(name="geography-questions", project_name="your-project-name")

# Add dataset items
dataset.insert(dataset_items)
```

**`REST API`**

```bash title="REST API" maxLines=1000 wordWrap
# First, create the dataset
curl -X POST 'https://www.comet.com/opik/api/v1/private/datasets' \
  -H 'Content-Type: application/json' \
  -H 'Comet-Workspace: <your-workspace-name>' \
  -H 'authorization: <your-api-key>' \
  -d '{
    "name": "geography-questions",
    "description": "Geography quiz dataset"
  }'

# Then add dataset items
curl -X POST 'https://www.comet.com/opik/api/v1/private/datasets/items' \
  -H 'Content-Type: application/json' \
  -H 'Comet-Workspace: <your-workspace-name>' \
  -H 'authorization: <your-api-key>' \
  -d '{
    "dataset_name": "geography-questions",
    "items": [
      {
        "user_question": "What is the capital of France?",
        "expected_output": "Paris"
      },
      {
        "user_question": "What is the capital of Japan?",
        "expected_output": "Tokyo"
      },
      {
        "user_question": "What is the capital of Brazil?",
        "expected_output": "Brasília"
      }
    ]
  }'
```

> **提示**
>
> 如果未提供数据集条目 ID，系统会自动生成。如果你确实自行提供了 ID，请确保其格式为
> UUID7。

## 2. 准备评估结果

用必要的字段组织你的评估结果。每个实验条目应包含：

* `dataset_item_id`：被评估的数据集条目的 ID
* `evaluate_task_result`：LLM 应用的输出
* `feedback_scores`：评估指标数组（可选）

**`TypeScript`**

```typescript title="TypeScript" language="typescript" maxLines=1000 wordWrap
const datasetItems = await dataset.getItems();

const mockResponses = {
  "What is the capital of France?": "The capital of France is Paris.",
  "What is the capital of Japan?": "Japan's capital is Tokyo.",
  "What is the capital of Brazil?": "The capital of Brazil is Rio de Janeiro."
}

// This would be replaced by your specific logic, the goal is simply to have an array of
// evaluation items with a dataset_item_id, evaluate_task_result and feedback_scores
const evaluationItems = datasetItems.map(item => {  
  const response = mockResponses[item.user_question] || "I don't know";
    return {
      dataset_item_id: item.id,
      evaluate_task_result: { prediction: response },
      feedback_scores: [{ name: "accuracy", value: response.includes(item.expected_output) ? 1.0 : 0.0, source: "sdk" }]
    }
});
```

**`Python`**

```python title="Python" language="python" maxLines=1000 wordWrap
# Get dataset items from the dataset object
dataset_items = list(dataset.get_items())

# Mock LLM responses for this example
# In a real scenario, you would call your actual LLM here
mock_responses = {
    "France": "The capital of France is Paris.",
    "Japan": "Japan's capital is Tokyo.",
    "Brazil": "The capital of Brazil is Rio de Janeiro."  # Incorrect
}

# Prepare evaluation results
evaluation_items = []

for item in dataset_items[:3]:  # Process first 3 items for this example
    # Determine which mock response to use
    question = item['user_question']
    response = "I don't know"

    for country, mock_response in mock_responses.items():
        if country.lower() in question.lower():
            response = mock_response
            break

    # Calculate accuracy (1.0 if expected answer is in response)
    accuracy = 1.0 if item['expected_output'].lower() in response.lower() else 0.0

    evaluation_items.append({
        "dataset_item_id": item['id'],
        "evaluate_task_result": {
            "prediction": response
        },
        "feedback_scores": [
            {
                "name": "accuracy",
                "value": accuracy,
                "source": "sdk"
            }
        ]
    })

print(f"Prepared {len(evaluation_items)} evaluation items")
```

**`REST API`**

```bash title="REST API" wordWrap
  {
    "experiment_name": "geography-bot-v1",
    "dataset_name": "geography-questions",
    "items": [
      {
        "dataset_item_id": "dataset-item-id-1",
        "evaluate_task_result": {
          "prediction": "The capital of France is Paris."
        },
        "feedback_scores": [
          {
            "name": "accuracy",
            "value": 1.0,
            "source": "sdk"
          }
        ]
      },
      {
        "dataset_item_id": "dataset-item-id-2",
        "evaluate_task_result": {
          "prediction": "Japan's capital is Tokyo."
        },
        "feedback_scores": [
          {
            "name": "accuracy",
            "value": 1.0,
            "source": "sdk"
          }
        ]
      },
      {
        "dataset_item_id": "dataset-item-id-3",
        "evaluate_task_result": {
          "prediction": "The capital of Brazil is Rio de Janeiro."
        },
        "feedback_scores": [
          {
            "name": "accuracy",
            "value": 0.0,
            "source": "sdk"
          }
        ]
      }
    ]
  }
```

## 3. 批量记录实验条目

使用批量端点可高效地一次记录多条评估结果。

> **注意**
>
> `project_name` 为实验、数据集以及自动创建的 Trace 设定项目。
> 提供该字段时会直接使用，若它与已有实验或数据集的项目冲突，请求将失败（409）。
> 省略时，项目由已有实验或数据集推导得出；若两者都不适用，则回退到已弃用的
> `Default Project`（响应会包含 `X-Opik-Deprecation` 头）。

**`TypeScript`**

```typescript title="TypeScript" language="typescript" maxLines=1000 wordWrap
import { Opik } from "opik";

const projectName = "your-project-name";
const client = new Opik({
  apiKey: "your-api-key",
  apiUrl: "https://www.comet.com/opik/api",
  projectName,
  workspaceName: "your-workspace-name",
});

const experimentName = "Bulk experiment upload";
const datasetName = "geography-questions";
const items = [
  {
    dataset_item_id: "dataset-item-id-1",
    evaluate_task_result: { prediction: "The capital of France is Paris." },
    feedback_scores: [{ name: "accuracy", value: 1.0, source: "sdk" }]
  }
];

await client.api.experiments.experimentItemsBulk({ experimentName, datasetName, projectName, items });
```

**`Python`**

```python title="Python" language="python" maxLines=1000 wordWrap
experiment_name = "Bulk experiment upload"
# Log experiment results using the bulk method
client.rest_client.experiments.experiment_items_bulk(
    experiment_name=experiment_name,
    dataset_name="geography-questions",
    project_name="your-project-name",
    items=[
        {
            "dataset_item_id": item["dataset_item_id"],
            "evaluate_task_result": item["evaluate_task_result"],
            "feedback_scores": [
                {**score, "source": "sdk"}
                for score in item["feedback_scores"]
            ]
        }
        for item in evaluation_items
    ]
)
```

**`REST API`**

```bash title="REST API" maxLines=1000 wordWrap
curl -X PUT 'https://www.comet.com/opik/api/v1/private/experiments/items/bulk' \
    -H 'Content-Type: application/json' \
    -H 'Comet-Workspace: <your-workspace-name>' \
    -H 'authorization: <your-api-key>' \
    -d '{
      "experiment_name": "geography-bot-v1",
      "dataset_name": "geography-questions",
      "project_name": "your-project-name",
      "items": [
        {
          "dataset_item_id": "dataset-item-id-1",
          "evaluate_task_result": {
            "prediction": "The capital of France is Paris."
          },
          "feedback_scores": [
            {
              "name": "accuracy",
              "value": 1.0,
              "source": "sdk"
            }
          ]
        },
        {
          "dataset_item_id": "dataset-item-id-2",
          "evaluate_task_result": {
            "prediction": "Japans capital is Tokyo."
          },
          "feedback_scores": [
            {
              "name": "accuracy",
              "value": 1.0,
              "source": "sdk"
            }
          ]
        }
      ]
    }'
```

> **警告**
>
> **请求大小限制**：允许的最大负载为 **4MB**。对于更大的提交，请将数据拆分为
> 更小的批次。

如果你想将数据拆分为更小的批次，只需在负载中加入 `experiment_id`，
这样实验条目就能添加到已有实验中。

下面是一个示例，将 `evaluation_items` 拆分为两个批次，两者都会添加到
同一个实验：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" maxLines=1000 wordWrap
import { generateId } from "opik";

const experimentId = generateId();
const experimentName = "Bulk experiment upload";
// Split evaluation_items into two batches
const mid = Math.floor(evaluationItems.length / 2);

const halves = [
  evaluationItems.slice(0, mid),
  evaluationItems.slice(mid)
];

for (const half of halves) {
  await client.restClient.experiments.experimentItemsBulk({
    experimentId: experimentId,
    experimentName: experimentName,
    datasetName: "geography-questions",
    projectName: "your-project-name",
    items: half.map(item => ({
      datasetItemId: item.datasetItemId,
      evaluateTaskResult: item.evaluateTaskResult,
      feedbackScores: item.feedbackScores.map(score => ({
        ...score,
        source: "sdk"
      }))
    }))
  });
}
```

**`Python`**

```python title="Python" language="python" maxLines=1000 wordWrap
experiment_id = str(uuid6.uuid7())
experiment_name = "Bulk experiment upload"
# Split evaluation_items into two batches
mid = len(evaluation_items) // 2

halves = [
    evaluation_items[:mid],
    evaluation_items[mid:]
]

for half in halves:
    client.rest_client.experiments.experiment_items_bulk(
        experiment_id=experiment_id,
        experiment_name=experiment_name,
        dataset_name="geography-questions",
        project_name="your-project-name",
        items=[
            {
                "dataset_item_id": item["dataset_item_id"],
                "evaluate_task_result": item["evaluate_task_result"],
                "feedback_scores": [
                    {**score, "source": "sdk"}
                    for score in item["feedback_scores"]
                ]
            }
            for item in half
        ]
    )
```

## 4. 分析结果

记录实验条目后，你可以在 Opik UI 中分析结果，甚至可以
将不同实验相互比较。

## 完整示例

下面是一个将上述所有步骤整合在一起的完整示例：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

const projectName = "your-project-name";
const datasetName = "geography-questions";

// Configure Opik
const client = new Opik({
apiKey: "your-api-key",
apiUrl: "https://www.comet.com/opik/api",
projectName,
workspaceName: "your-workspace-name",
});

// Step 1: Create dataset
const dataset = await client.getOrCreateDataset(datasetName);

const localDatasetItems = [
{
  user_question: "What is the capital of France?",
  expected_output: "Paris"
},
{
  user_question: "What is the capital of Japan?",
  expected_output: "Tokyo"
}
];

await dataset.insert(localDatasetItems);

// Step 2: Get dataset items and prepare evaluation results
const datasetItems = await dataset.getItems();

// Helper function to get dataset item ID
const getDatasetItem = (country: string) => {
return datasetItems.find(item =>
  item.user_question.toLowerCase().includes(country.toLowerCase())
);
};

// Prepare evaluation results
const evaluationItems = [
{
  dataset_item_id: getDatasetItem("France")?.id,
  evaluate_task_result: { prediction: "The capital of France is Paris." },
  feedback_scores: [{ name: "accuracy", value: 1.0 }]
},
{
  dataset_item_id: getDatasetItem("Japan")?.id,
  evaluate_task_result: { prediction: "Japan's capital is Tokyo." },
  feedback_scores: [{ name: "accuracy", value: 1.0 }]
}
];

// Step 3: Log experiment results
const experimentName = `geography-bot-${Math.random().toString(36).substr(2, 4)}`;
await client.api.experiments.experimentItemsBulk({
experimentName,
datasetName,
projectName,
items: evaluationItems.map(item => ({
  datasetItemId: item.dataset_item_id,
  evaluateTaskResult: item.evaluate_task_result,
  feedbackScores: item.feedback_scores.map(score => ({
    ...score,
    source: "sdk"
  }))
}))
});

console.log(`Experiment '${experimentName}' created successfully!`);
```

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik
import opik
import uuid

# Configure Opik
opik.configure()

dataset_name = "geography-questions"
project_name = "your-project-name"

# Step 1: Create dataset
client = Opik()
dataset = client.get_or_create_dataset(name=dataset_name, project_name=project_name)

dataset_items = [
    {
        "user_question": "What is the capital of France?",
        "expected_output": "Paris"
    },
    {
        "user_question": "What is the capital of Japan?",
        "expected_output": "Tokyo"
    }
]

dataset.insert(dataset_items)

# Step 2: Run your LLM application and collect results
# (In a real scenario, you would call your LLM here)

# Helper function to get dataset item ID
def get_dataset_item(country):
    items = dataset.get_items()
    for item in items:
        if country.lower() in item['user_question'].lower():
            return item
    return None

# Prepare evaluation results
evaluation_items = [
    {
        "dataset_item_id": get_dataset_item("France")['id'],
        "evaluate_task_result": {"prediction": "The capital of France is Paris."},
        "feedback_scores": [{"name": "accuracy", "value": 1.0}]
    },
    {
        "dataset_item_id": get_dataset_item("Japan")['id'],
        "evaluate_task_result": {"prediction": "Japan's capital is Tokyo."},
        "feedback_scores": [{"name": "accuracy", "value": 1.0}]
    }
]

# Step 3: Log experiment results
rest_client = client.rest_client
experiment_name = f"geography-bot-{str(uuid.uuid4())[0:4]}"
rest_client.experiments.experiment_items_bulk(
    experiment_name=experiment_name,
    dataset_name=dataset_name,
    project_name=project_name,
    items=[
        {
            "dataset_item_id": item["dataset_item_id"],
            "evaluate_task_result": item["evaluate_task_result"],
            "feedback_scores": [
                {**score, "source": "sdk"}
                for score in item["feedback_scores"]
            ]
        }
        for item in evaluation_items
    ]
)

print(f"Experiment '{experiment_name}' created successfully!")
```

**`REST API`**

```bash title="REST API" wordWrap
# Set environment variables
export OPIK_API_KEY="your_api_key"
export OPIK_WORKSPACE="your_workspace_name"
# Use http://localhost:5173/api/v1/private/... for local deployments

# Step 1: Create dataset
curl -X POST "https://www.comet.com/opik/api/v1/private/datasets" \
  -H "Content-Type: application/json" \
  -H "Comet-Workspace: ${OPIK_WORKSPACE}" \
  -H "authorization: ${OPIK_API_KEY}" \
  -d '{
    "name": "geography-questions",
    "description": "Geography quiz dataset"
  }'

# Step 2: Add dataset items
curl -X POST "https://www.comet.com/opik/api/v1/private/datasets/items" \
  -H "Content-Type: application/json" \
  -H "Comet-Workspace: ${OPIK_WORKSPACE}" \
  -H "authorization: ${OPIK_API_KEY}" \
  -d '{
    "dataset_name": "geography-questions",
    "items": [
      {
        "user_question": "What is the capital of France?",
        "expected_output": "Paris"
      },
      {
        "user_question": "What is the capital of Japan?",
        "expected_output": "Tokyo"
      }
    ]
  }'

# Step 3: Log experiment results
curl -X PUT "https://www.comet.com/opik/api/v1/private/experiments/items/bulk" \
  -H "Content-Type: application/json" \
  -H "Comet-Workspace: ${OPIK_WORKSPACE}" \
  -H "authorization: ${OPIK_API_KEY}" \
  -d '{
    "experiment_name": "geography-bot-v1",
    "dataset_name": "geography-questions",
    "project_name": "your-project-name",
    "items": [
      {
        "dataset_item_id": "dataset-item-id-1",
        "evaluate_task_result": {
          "prediction": "The capital of France is Paris."
        },
        "feedback_scores": [
          {
            "name": "accuracy",
            "value": 1.0,
            "source": "sdk"
          }
        ]
      },
      {
        "dataset_item_id": "dataset-item-id-2",
        "evaluate_task_result": {
          "prediction": "Japan'\''s capital is Tokyo."
        },
        "feedback_scores": [
          {
            "name": "accuracy",
            "value": 1.0,
            "source": "sdk"
          }
        ]
      }
    ]
  }'
```

## 高级用法

### 包含 Trace 与 Span

你可以在实验条目中附带完整的执行 Trace，以获得完整的可观测性。为此，
请为实验条目添加 `trace` 与 `spans` 字段：

```json wordWrap
[
  {
    "dataset_item_id": "your-dataset-item-id",
    "trace": {
      "name": "geography_query",
      "input": { "question": "What is the capital of France?" },
      "output": { "answer": "Paris" },
      "metadata": { "model": "gpt-3.5-turbo" },
      "start_time": "2024-01-01T00:00:00Z",
      "end_time": "2024-01-01T00:00:01Z"
    },
    "spans": [
      {
        "name": "llm_call",
        "type": "llm",
        "start_time": "2024-01-01T00:00:00Z",
        "end_time": "2024-01-01T00:00:01Z",
        "input": { "prompt": "What is the capital of France?" },
        "output": { "response": "Paris" }
      }
    ],
    "feedback_scores": [{ "name": "accuracy", "value": 1.0, "source": "sdk" }]
  }
]
```

> **警告**
>
> 重要：只能提供 `evaluate_task_result` 或 `trace` 之一，不能同时提供。

### Java 示例

面向 Java 开发者，下面演示如何用 Jackson 和 HttpClient 与 Opik 集成：

```java wordWrap
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ArrayNode;

public class OpikExperimentLogger {

    public static void main(String[] args) {
        ObjectMapper mapper = new ObjectMapper();

        String baseURI = System.getenv("OPIK_URL_OVERRIDE");
        String workspaceName = System.getenv("OPIK_WORKSPACE");
        String apiKey = System.getenv("OPIK_API_KEY");

        String datasetName = "geography-questions";
        String experimentName = "geography-bot-v1";

        try (var client = HttpClient.newHttpClient()) {
            // Stream dataset items
            var streamRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseURI).resolve("/v1/private/datasets/items/stream"))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/octet-stream")
                    .header("Authorization", apiKey)
                    .header("Comet-Workspace", workspaceName)
                    .POST(HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(Map.of("dataset_name", datasetName))
                    ))
                    .build();

            HttpResponse<InputStream> streamResponse = client.send(
                streamRequest,
                HttpResponse.BodyHandlers.ofInputStream()
            );

            List<JsonNode> experimentItems = new ArrayList<>();

            try (var reader = new BufferedReader(new InputStreamReader(streamResponse.body()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    JsonNode datasetItem = mapper.readTree(line);
                    String question = datasetItem.get("data").get("user_question").asText();
                    UUID datasetItemId = UUID.fromString(datasetItem.get("id").asText());

                    // Call your LLM application
                    JsonNode llmOutput = callYourLLM(question);

                    // Calculate metrics
                    List<JsonNode> scores = calculateMetrics(llmOutput);

                    // Build experiment item
                    ArrayNode scoresArray = JsonNodeFactory.instance.arrayNode().addAll(scores);
                    JsonNode experimentItem = JsonNodeFactory.instance.objectNode()
                            .put("dataset_item_id", datasetItemId.toString())
                            .setAll(Map.of(
                                "evaluate_task_result", llmOutput,
                                "feedback_scores", scoresArray
                            ));

                    experimentItems.add(experimentItem);
                }
            }

            // Send experiment results in bulk
            var bulkBody = JsonNodeFactory.instance.objectNode()
                    .put("dataset_name", datasetName)
                    .put("experiment_name", experimentName)
                    .setAll(Map.of("items",
                        JsonNodeFactory.instance.arrayNode().addAll(experimentItems)
                    ));

            var bulkRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseURI).resolve("/v1/private/experiments/items/bulk"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", apiKey)
                    .header("Comet-Workspace", workspaceName)
                    .PUT(HttpRequest.BodyPublishers.ofString(bulkBody.toString()))
                    .build();

            HttpResponse<String> bulkResponse = client.send(
                bulkRequest,
                HttpResponse.BodyHandlers.ofString()
            );

            if (bulkResponse.statusCode() == 204) {
                System.out.println("Experiment items successfully created.");
            } else {
                System.err.printf("Failed to create experiment items: %s %s",
                    bulkResponse.statusCode(), bulkResponse.body());
            }

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
```

### 在本地部署中使用 REST API

如果你在本地部署中使用 REST API，可以通过如下方式调用所有端点：

```bash wordWrap
# No authentication headers required for local deployments
curl -X PUT 'http://localhost:5173/api/v1/private/experiments/items/bulk' \
  -H 'Content-Type: application/json' \
  -d '{ ... }'
```

## 参考

* **端点**：`PUT /api/v1/private/experiments/items/bulk`
* **最大负载大小**：4MB
* **必需字段**：`experiment_name`、`dataset_name`、`items`（含 `dataset_item_id`）
* **SDK 参考**：[ExperimentsClient.experiment_items_bulk](https://www.comet.com/docs/opik/python-sdk-reference/rest_api/clients/experiments.html#opik.rest_api.experiments.client.ExperimentsClient.experiment_items_bulk)
* **REST API 参考**：[Experiments API](https://www.comet.com/docs/opik/reference/rest-api/experiments/experiment-items-bulk)