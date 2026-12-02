> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 导出数据

Opik 提供多种导出已记录数据的方式 —— 选择适合你工作流的一种。

## SDK

Python 和 TypeScript SDK 支持以编程方式搜索并导出 Trace、Span 和线程。

SDK 的搜索方法会把数据返回给你的代码，不会写入文件。如需保存数据，请自行将结果写入文件。如需把数据迁移到另一个 Opik 部署，请改用 [命令行工具](#命令行工具)。完整操作流程见 [迁移到 Opik Cloud](../self-host/migrate_to_cloud.md)。

### Trace

#### Python

```python wordWrap
import opik

client = opik.Opik()

# Export all traces
traces = client.search_traces(project_name="Default project", max_results=1000000)

# Export filtered traces
traces = client.search_traces(
  project_name="Default project",
  filter_string='input contains "Opik"'
)

# Convert to dict if needed
traces = [trace.dict() for trace in traces]
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Export all traces
const traces = await client.searchTraces({
  projectName: "Default project",
  maxResults: 1000000,
});

// Export filtered traces
const filtered = await client.searchTraces({
  projectName: "Default project",
  filterString: 'input contains "Opik"',
});
```

### Span

```python wordWrap
import opik

client = opik.Opik()

# Export spans by trace ID
spans = client.search_spans(
  project_name="Default project",
  trace_id="067092dc-e639-73ff-8000-e1c40172450f"
)

# Export filtered spans
spans = client.search_spans(
  project_name="Default project",
  filter_string='input contains "Opik"'
)
```

### 线程

```python wordWrap
import opik

client = opik.Opik()

# Export all threads
threads = client.search_threads(project_name="Default project", max_results=1000000)

# Export filtered threads
threads = client.search_threads(
  project_name="Default project",
  filter_string='number_of_messages >= 5'
)
```

### 使用 OQL 过滤

所有搜索方法都接受 `filter_string` / `filterString` 参数，使用 Opik 查询语言（OQL）：

```
"<COLUMN> <OPERATOR> <VALUE> [AND <COLUMN> <OPERATOR> <VALUE>]*"
```

* 字符串值必须用双引号包裹
* 多个条件可以用 `AND` 组合（不支持 OR）
* DateTime 字段需要 ISO 8601 格式（例如 `"2024-01-01T00:00:00Z"`）
* 嵌套字段使用点号表示法：`metadata.model`、`feedback_scores.accuracy`

常见过滤示例：

```python wordWrap
client.search_traces(filter_string='start_time >= "2024-01-01T00:00:00Z"')
client.search_traces(filter_string='usage.total_tokens > 1000')
client.search_traces(filter_string='metadata.model = "gpt-4o"')
client.search_traces(filter_string='feedback_scores.user_rating is_not_empty')
client.search_traces(filter_string='tags contains "production"')
```

每种实体类型支持的完整列清单见下文。

### 大规模导出

读操作按工作区限流。用于导出的搜索和列表端点 —— `search_traces` 和 `search_spans`（以及其底层的 `GET /traces` 和 `GET /spans` 端点）—— 上限为每个工作区每分钟 `30` 次请求。超过限制会返回 `429 Too Many Requests`，并带有 `RateLimit-Reset` 响应头说明需要等待多久。完整列表见 [限流常见问题](../faq.md#opik-cloud-有速率限制吗)。

这个额度很小，因此获取方式很关键：

* **批量获取，而不是逐条获取。** 单次 `search_spans` 调用在每个底层请求中最多流式返回 2,000 行，会自动分页，并在遇到 `429` 时退避重试，因此一次调用可以返回数千个 Span 而不会报错。避免为每个 Trace 发起一次请求。
* **在服务端过滤**：使用 `filter_string`（例如时间窗口），只传输你需要的数据。
* **控制并发。** 限流在工作区内共享，并行请求会争抢同一份额度，更早触发 `429`，却不会更快完成。

**`✅ Do: fetch in bulk, join on the client`**

```python title="✅ Do: fetch in bulk, join on the client" wordWrap
from collections import defaultdict

traces = client.search_traces(project_name="Default project", max_results=1000000)

# One call for all the spans, then group them by trace_id in memory.
spans = client.search_spans(project_name="Default project", max_results=1000000)
spans_by_trace = defaultdict(list)
for span in spans:
    spans_by_trace[str(span.trace_id)].append(span)
```

**`❌ Don't: one request per trace`**

```python title="❌ Don't: one request per trace" wordWrap
traces = client.search_traces(project_name="Default project", max_results=1000000)

# A request per trace: slow, and quickly hits the read rate limit.
spans_by_trace = {}
for trace in traces:
    spans_by_trace[trace.id] = client.search_spans(
        project_name="Default project", trace_id=trace.id
    )
```

## REST API

使用 [`/traces`](https://www.comet.com/docs/opik/reference/rest-api/traces/get-traces-by-project) 和 [`/spans`](https://www.comet.com/docs/opik/reference/rest-api/spans/get-spans-by-project) 端点导出数据。两个端点都支持分页。

> **警告**
>
> REST API 的 `filter` 参数灵活性有限，因为它最初是为配合 Opik UI 使用而设计的。
> 复杂查询请改用 SDK。这些端点同样受限于限流，且不会自行退避重试
> —— 大数据量导出请优先使用 SDK（见 [大规模导出](#大规模导出)），或者
> 自行实现对 `429` 的重试逻辑，并遵循 `RateLimit-Reset` 响应头。

## UI

在 Opik 仪表盘中选中要导出的 Trace 或 Span，然后在 **Actions** 下拉菜单中点击 **Export CSV**。

![](../../_assets/images/f99ae11edc16-883d4ca5d95c63f301c199eaea8131207eee82f9d1a50c90545bec035acac5c7.webp)

> **提示**
>
> UI 一次最多导出 100 个 Trace 或 Span。更大规模的导出请使用 SDK 或 CLI。

## 命令行工具

`opik export` 和 `opik import` 命令可以把某个项目的 Trace、Span、数据集、提示词和实验导出为本地 JSON 或 CSV 文件，并再导入回来 —— 适用于迁移、备份和跨环境同步。每个命令都作用于单个项目，项目名紧跟在 workspace 之后。

在磁盘上，文件夹和文件以 **ID** 命名：数据落在 `<path>/<workspace>/projects/<project_id>/` 下，包含一个 `project.json`（`{"id", "name"}`）以及以 ID 命名的条目文件（`dataset_<id>.json`、`prompt_<id>.json`、`experiment_<id>.json`、`trace_<id>.json`）。人类可读的名称作为数据存在文件内部 —— 这样路径中就不会出现 `/`、`:` 和空格。你在命令行上仍然传递项目和条目的**名称**；CLI 会为你解析名称与 ID 的对应关系。

### 导出

```bash wordWrap
opik export WORKSPACE PROJECT ITEM [NAME] [OPTIONS]
```

`ITEM` 可以是：`all`、`dataset`、`traces`、`experiment`、`prompt`

默认情况下，CLI 会把文件写入 `./opik_exports/`。使用 `--path` 指定其他文件夹。

> **注意**
>
> 在自托管部署中，工作区名称是 `default`。Opik UI 把这个工作区显示为 **Personal**，但 CLI 需要真实名称：`opik export default my-project all`。

```bash wordWrap
# Export everything in a project
opik export my-workspace my-project all

# Export the project's traces
opik export my-workspace my-project traces

# Export a specific dataset
opik export my-workspace my-project dataset "my-test-dataset"

# Export with a date filter
opik export my-workspace my-project traces \
  --filter 'created_at >= "2024-01-01T00:00:00Z"'

# Export as CSV for analysis
opik export my-workspace my-project traces --format csv --path ./csv_data
```

### 导入

```bash wordWrap
opik import WORKSPACE PROJECT ITEM [NAME] [OPTIONS]
```

`WORKSPACE` 是源工作区 —— 用于定位 `<path>/WORKSPACE/projects/` 下已导出的文件。使用 `--to-workspace` 写入另一个目标工作区。

```bash wordWrap
# Import a dataset
opik import my-workspace my-project dataset "my-dataset"

# Import the project's traces
opik import my-workspace my-project traces

# Preview what would be imported
opik import my-workspace my-project all --dry-run

# Import into a different destination project
opik import my-workspace my-project all --to-project my-restore

# Import into a different destination workspace
opik import src-workspace my-project all --to-workspace dest-workspace

# Import into a different workspace and project
opik import src-workspace my-project all --to-workspace dest-workspace --to-project new-project
```

项目名会与每个已导出的 `project.json` 中记录的 `name` 进行匹配。导入使用与导出相同的 `--path`（两者都解析 `<path>/<workspace>/projects/<id>/`），因此无需调整路径。使用 `--to-project <NAME>` 导入到另一个目标项目，或使用 `--to-workspace <NAME>` 导入到另一个工作区（源 `WORKSPACE` 参数仍用于在磁盘上定位文件）。

导入可以自动续跑 —— 如果中断，重新运行相同命令，它会借助本地 `migration_manifest.db` 从上次中断处继续。

#### 导入后的 Trace 和 Span ID

导入的 Trace 和 Span 会用**新的 ID** 创建。因此同一份导出可以重复导入，并且可以导入到任意项目或工作区，而不会与原始数据冲突 —— 在同一个 Opik 部署内 ID 应当是唯一的，而 Opik 的大量行为（包括聚合）都依赖这一点。

Trace 的其他内容不变。`start_time` 和 `end_time` 保留原值，Span 层级和反馈分数会重映射到新 ID 上，每条导入的 Trace 都会在元数据中以 `_import_id` 记录其来源 ID，方便你把导入的 Trace 映射回源 Trace。Trace 按源项目列出的顺序导入，因此目标端的 Trace 列表和线程视图会保持该顺序。

新 ID 还会在 UUIDv7 前缀中携带当前时间。这一点很重要，因为 Opik 会校验写入的 ID 所内嵌的时间戳是否落在当前时间附近的**写入窗口**内 —— 在 Opik Cloud 上默认是 24 小时 —— 这样才能保证存储层分区正确。在导入时生成新 ID，正是让任意时间导出的数据都能被导入的原因。

在大规模导入之前，有一个后果值得了解：按时间分桶的项目指标基于 ID 时间戳，因此导入的 Trace 会计入导入时刻，而不是它们最初运行的时刻。Trace 本身不受影响 —— `start_time` 仍保存原始时间，基于它的过滤或排序行为符合预期。

> **警告**
>
> 如果导入失败并出现类似下面的错误：
>
> ```
> status_code: 400, body: {'code': 400, 'message': 'Invalid UUID for id',
>  'details': "id with timestamp '2026-01-15T09:30:00.000Z' must be in the allowed
>  ingestion window of 'PT24H' around now, reason 'too_old'"}
> ```
>
> 说明你使用的是较旧的 SDK，它会用被导出 Trace 的原始时间戳推导新的 Trace ID。请检查版本并升级：
>
> ```bash wordWrap
> opik --version
> pip install --upgrade opik
> ```

### 在环境之间迁移

```bash wordWrap
# Step 1: Export from source (use source credentials)
# Writes to ./migration_data/my-workspace/projects/<project_id>/
OPIK_API_KEY=<source_key> OPIK_URL_OVERRIDE=https://source.opik.example.com \
  opik export my-workspace my-project all --path ./migration_data

# Step 2: Import to destination — same workspace (use destination credentials)
# Same --path as export — import resolves <path>/my-workspace/projects/<id>/.
OPIK_API_KEY=<dest_key> OPIK_URL_OVERRIDE=https://dest.opik.example.com \
  opik import my-workspace my-project all --path ./migration_data

# Step 2 (alternative): Import into a different destination workspace
# WORKSPACE (my-workspace) still locates the files; --to-workspace sets the API target.
OPIK_API_KEY=<dest_key> OPIK_URL_OVERRIDE=https://dest.opik.example.com \
  opik import my-workspace my-project all --path ./migration_data --to-workspace dest-workspace
```

所有选项和故障排查方法见 CLI 帮助（`opik export --help` / `opik import --help`）。