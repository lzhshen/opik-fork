> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 迁移到 Opik Cloud

使用 `opik export` 和 `opik import` 命令将数据从自托管的 Opik 部署复制到 Opik Cloud。export 会把每个项目写入本地 JSON 文件。import 读取这些文件并把它们发送到你的 Opik Cloud 工作区。

> **注意**
>
> 请使用 CLI 完成此次迁移，而不是 SDK 的搜索方法。`searchTraces` 和 `search_traces` 之类的方法只会把数据返回给你的代码。它们不会写入文件，也没有任何 SDK 方法能把数据导回去。

## 开始之前

你需要：

* 机器上已安装 `opik` CLI。它随 Python SDK 一起提供：`pip install --upgrade opik`。
* 自托管 Opik API 的 URL。对于本地安装，这是 `http://localhost:5173/api`。
* 一个 Opik Cloud API key 以及你的 Opik Cloud 工作区名称。关于在哪里找到它们，请参阅 [SDK 配置](../tracing/advanced/sdk_configuration.md)。
* 你要迁移的项目名称。每条命令迁移一个项目。

### 工作区名称

自托管部署只有一个工作区，其名称为 `default`。Opik UI 将该工作区显示为 **Personal**，但 CLI 需要真实的名称 `default`。

你的 Opik Cloud 工作区名称不同。导入时将它作为 `--to-workspace` 的值。

## 迁移项目

### 从自托管部署导出项目

让 CLI 指向你的自托管 API，并导出项目中的全部内容：

```bash wordWrap
OPIK_URL_OVERRIDE=http://localhost:5173/api \
  opik export default "my-project" all --path ./opik_exports
```

该命令会把数据写入 `./opik_exports/default/projects/<project_id>/`。如果没有设置 `--path`，CLI 会使用 `./opik_exports`。

### 预览导入

让 CLI 指向 Opik Cloud，并用 `--dry-run` 运行导入。第一个参数仍为 `default`，因为 CLI 用它来在磁盘上定位导出的文件：

```bash wordWrap
OPIK_URL_OVERRIDE=https://www.comet.com/opik/api \
OPIK_API_KEY=<your-api-key> \
  opik import default "my-project" all --path ./opik_exports \
  --to-workspace <your-cloud-workspace> --dry-run
```

确认计划中列出的是你预期的数据集、提示词、实验和 trace。

### 将项目导入 Opik Cloud

去掉 `--dry-run` 运行同一条命令：

```bash wordWrap
OPIK_URL_OVERRIDE=https://www.comet.com/opik/api \
OPIK_API_KEY=<your-api-key> \
  opik import default "my-project" all --path ./opik_exports \
  --to-workspace <your-cloud-workspace>
```

如果导入在完成前中断，请再次运行同一条命令。CLI 会从中断处继续，且不会创建重复数据。

### 在 Opik Cloud 中检查数据

在 Opik Cloud 中打开你的工作区，确认该项目显示了你的 trace、数据集、提示词和实验。

对每个要迁移的项目重复这些步骤。若要在 Opik Cloud 中给项目起不同的名称，请在导入命令中添加 `--to-project <new-name>`。

## CLI 会迁移哪些内容

`all` 项会迁移该项目的数据集、提示词、实验、trace 和 span。反馈分数和 span 层级关系会附着在其 trace 上。

CLI 不会迁移其他项目配置，例如在线评估规则、仪表盘和告警。请在 Opik Cloud 中重新创建它们。

### 导入的 trace 会获得新 ID

Opik Cloud 会为每个导入的 trace 和 span 分配新的 ID。原始 ID 保存在 trace 元数据中，字段为 `_import_id`。每个 trace 的 `start_time` 和 `end_time` 保持不变。

项目指标图表使用 trace ID 中的时间。因此，这些图表会把导入的 trace 计入导入时刻，而不是它们实际运行的时刻。更多信息请参阅[导入的 trace 和 span ID](../observability/export_data.md#导入后的-trace-和-span-id)。

## 将新 trace 发送到 Opik Cloud

迁移完成后，修改应用的配置，使新 trace 发送到 Opik Cloud：

```bash wordWrap
opik configure
```

你也可以设置 `OPIK_URL_OVERRIDE`、`OPIK_API_KEY` 和 `OPIK_WORKSPACE` 环境变量。关于所有选项，请参阅 [SDK 配置](../tracing/advanced/sdk_configuration.md)。

## 下一步

* [导出数据](../observability/export_data.md)：所有 `opik export` 和 `opik import` 选项。
* [SDK 配置](../tracing/advanced/sdk_configuration.md)：将你的应用连接到 Opik Cloud。