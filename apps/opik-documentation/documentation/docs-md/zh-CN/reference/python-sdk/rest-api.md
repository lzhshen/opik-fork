> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# REST API 客户端

Opik Python SDK 内置完整的 REST API 客户端，可直接访问 Opik 平台的全部功能。该低级客户端通过 `rest_client` 属性提供，适用于高级操作、自定义集成，以及高级 SDK 未提供所需功能的场景。

> **警告**
>
> REST 客户端不保证与未来 SDK 版本向后兼容。虽然它提供了访问当前 REST API 的便捷方式，但 Opik 的 REST API 契约可能发生变化，因此不建议重度依赖其 API。

## 访问 REST 客户端

任何 Opik 实例都可以访问 REST 客户端：

```python wordWrap
import opik

# Initialize Opik client
client = opik.Opik()

# Access the REST API client
rest_client = client.rest_client

# Now you can use any of the available client methods
traces = rest_client.traces.search_traces(project_name="my-project")
```

## 可用客户端

REST API 按功能划分为多个客户端模块：

### 核心资源

* **`traces`** - 管理 Trace 及其生命周期
* **`spans`** - 管理 Trace 中的 Span
* **`datasets`** - 管理数据集与数据集条目
* **`experiments`** - 管理实验与结果
* **`projects`** - 管理项目与项目设置

### 反馈与评估

* **`feedback_definitions`** - 定义反馈分数类型
* **`automation_rule_evaluators`** - 设置自动化评估规则
* **`optimizations`** - 运行优化实验

### 内容与资源

* **`prompts`** - 管理提示词模板与版本
* **`attachments`** - 处理 Trace 与 Span 的文件附件

### 系统与配置

* **`check`** - 系统健康与访问校验
* **`workspaces`** - 工作区管理
* **`llm_provider_key`** - LLM 提供商的 API 密钥管理
* **`service_toggles`** - 功能开关管理
* **`system_usage`** - 用量指标与监控

### 集成

* **`chat_completions`** - 对话补全端点
* **`open_telemetry_ingestion`** - OpenTelemetry 数据接入
* **`guardrails`** - 内容校验与安全检查

## 常见用法

### 操作 Trace

```python wordWrap
# Get a specific trace by ID
trace = client.rest_client.traces.get_trace_by_id("trace-id")

# Search traces with advanced filters
traces = client.rest_client.traces.search_traces(
    project_name="my-project",
    filters=[{
        "field": "name",
        "operator": "contains",
        "value": "important"
    }],
    max_results=100
)

# Add feedback to a trace
client.rest_client.traces.add_trace_feedback_score(
    id="trace-id",
    name="accuracy",
    value=0.95,
    source="manual"
)
```

### 管理数据集

```python wordWrap
# List all datasets with pagination
datasets = client.rest_client.datasets.find_datasets(
    page=0,
    size=20
)

# Create a new dataset
dataset = client.rest_client.datasets.create_dataset(
    name="evaluation-dataset",
    description="Dataset for model evaluation",
    project_name="my-project"
)

# Add items to the dataset
items = [
    {
        "input": {"question": "What is machine learning?"},
        "expected_output": {"answer": "A subset of AI..."}
    }
]
client.rest_client.datasets.create_or_update_dataset_items(
    dataset_id=dataset.id,
    items=items
)
```

### 运行实验

```python wordWrap
# Create an experiment linked to a dataset
experiment = client.rest_client.experiments.create_experiment(
    name="model-comparison",
    dataset_name="evaluation-dataset"
)

# Add experiment results
client.rest_client.experiments.create_experiment_items(
    experiment_id=experiment.id,
    items=[{
        "dataset_item_id": "item-id",
        "trace_id": "trace-id",
        "output": {"prediction": "model output"},
        "feedback_scores": [
            {"name": "accuracy", "value": 0.8}
        ]
    }]
)
```

## 响应类型与分页

大多数列表操作返回结构一致的分页响应：

```python wordWrap
# Example paginated response
response = client.rest_client.datasets.find_datasets(page=0, size=10)

# Access the response data
datasets = response.content    # List of dataset objects
total_count = response.total   # Total number of items
current_page = response.page   # Current page number
page_size = response.size      # Items per page
```

## 错误处理

REST API 针对不同错误情况抛出特定异常：

```python wordWrap
from opik.rest_api.core.api_error import ApiError

try:
    trace = client.rest_client.traces.get_trace_by_id("invalid-id")
except ApiError as e:
    if e.status_code == 404:
        print("Trace not found")
    elif e.status_code == 403:
        print("Access denied")
    else:
        print(f"API error: {e.status_code} - {e.body}")
```

## 何时使用 REST API

在以下场景中可考虑使用 REST API 客户端：

* **高级过滤**：使用多个过滤器进行复杂搜索
* **批量操作**：高效处理大量数据
* **自定义集成**：构建与外部系统集成的工具
* **原始数据访问**：针对特定用例直接操作 API 响应
* **未支持的操作**：访问高级 SDK 未提供的功能

## 完整 API 参考

如需所有 REST API 方法、参数与响应类型的完整文档，请参阅完整的 [REST API 参考](https://www.comet.com/docs/opik/python-sdk-reference/rest_api/overview.html)。

参考文档包括：

* **[概览与快速开始](https://www.comet.com/docs/opik/python-sdk-reference/rest_api/overview.html)** - 详细用法与示例
* **[API 客户端](https://www.comet.com/docs/opik/python-sdk-reference/rest_api/clients/index.html)** - 所有客户端的完整方法参考
* **[数据类型](https://www.comet.com/docs/opik/python-sdk-reference/rest_api/objects.html)** - 响应模型与数据结构

## 最佳实践

1. **优先使用高级 SDK**：先尝试主要 SDK API，再考虑 REST 客户端
2. **处理分页**：为列表操作始终实现正确的分页
3. **错误处理**：为网络与 API 错误实现健壮的错误处理
4. **速率限制**：批量操作时注意 API 速率限制
5. **版本兼容性**：升级 SDK 版本时进行充分测试