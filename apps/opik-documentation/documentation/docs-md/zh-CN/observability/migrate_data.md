> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 迁移数据

`opik migrate` 把一个实体 —— 以及所有关联到它的数据 —— 从**同一工作区内**的一个项目移动到另一个项目。它会把该实体的完整版本历史及相关数据复制到目标项目。

它有两个子命令：

* **`opik migrate dataset`** —— 迁移一个数据集（或测试套件），包含其完整版本历史，以及关联到它的实验、Trace、Span、反馈分数、断言结果、评论和优化任务。
* **`opik migrate prompt`** —— 迁移一个提示词及其完整版本历史。

用它来归并实体，或把实体及其历史重新安置到另一个项目下。

> **注意**
>
> 这些命令在**单个工作区内的项目之间**移动数据。若要在彼此独立的 Opik 安装或环境之间移动数据，
> 请改用 [`opik export` / `opik import`](export_data.md#命令行工具)。

> **警告**
>
> 迁移会把**源重命名为** `<name>_v1`，并把原名称交给目标。请先用 `--dry-run` 预览，确认具体变更。

## 选项

`--workspace` 和 `--api-key` 标志放在 `opik migrate` 组上，位于子命令**之前**。其余选项由 `dataset` 和 `prompt` 共用。

| Flag                       | 默认值                                          | 说明                                                                                                         |
| -------------------------- | ----------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| `NAME`（参数）             | —                                               | 要迁移的源数据集或提示词的精确名称。                                                                         |
| `--to-project`             | —（**必填**）                                   | 目标项目。该项目必须已存在 —— 如不存在请先创建。                                                             |
| `--from-project`           | 整个工作区                                      | 可选提示，指定源所在的项目。省略则在整个工作区内搜索。                                                      |
| `--dry-run`                | `false`                                         | 预览将发生什么而不做任何变更。见[预览迁移](#预览迁移)。                                         |
| `--workspace`（组标志）    | `OPIK_WORKSPACE` → `~/.opik.config` → `default` | 操作所在的工作区。                                                                                           |
| `--api-key`（组标志）      | `OPIK_API_KEY` → `~/.opik.config`               | Opik API key。                                                                                               |

## 预览迁移

在任意迁移命令上加 `--dry-run` 即可看清它会做什么，**且不做任何变更** —— 不会重命名，也不会复制。命令会解析源，逐步打印即将执行的计划，然后退出。

```bash wordWrap
opik migrate dataset "MyDataset" --to-project="production" --dry-run
```

用预览确认源解析到了正确的实体、目标项目无误。计划看起来正确后，去掉 `--dry-run` 重新运行同一命令以执行。

## `opik migrate dataset`

```bash wordWrap
opik migrate dataset NAME --to-project=DESTINATION_PROJECT [OPTIONS]
```

`NAME` 是源数据集的精确名称。普通数据集和测试套件均受支持。执行前请[用 `--dry-run` 预览](#预览迁移)。

### 会复制哪些内容

| 实体                  | 会迁移的内容                                                                                       |
| --------------------- | -------------------------------------------------------------------------------------------------- |
| **数据集**            | 名称、描述、可见性、标签和类型（数据集或测试套件）。                                               |
| **版本历史**          | 按顺序的每一个版本，条目及其顺序与源一致。                                                         |
| **条目**              | 每个条目的数据、描述、标签、评估器、执行策略和来源。                                               |
| **实验**              | 名称、类型、评估方法、标签和元数据。                                                               |
| **Trace**             | 输入、输出、元数据、标签、时间信息、线程、错误和环境。                                             |
| **Span**              | 完整的 Span 树、输入输出、元数据、模型、提供商、用量、成本、标签和错误。                           |
| **反馈分数**          | Trace 和 Span 上的反馈分数。                                                                       |
| **断言结果**          | 针对测试套件。                                                                                     |
| **评论**              | Trace 和 Span 上的评论。                                                                           |
| **优化任务**          | 关联到该数据集的优化任务，其实验会在目标端重新建立关联。                                           |

### 运行时会发生什么

`--dry-run` 计划中会显示相同的步骤：

| # | 步骤         | 作用                                                     |
| - | ------------ | -------------------------------------------------------- |
| 1 | 重命名源     | 把源重命名为 `<name>_v1`，释放其原名称。                 |
| 2 | 创建目标     | 在 `--to-project` 下以原名称创建数据集。                 |
| 3 | 重放版本     | 按顺序把每个版本重放到目标。                             |
| 4 | 复制优化任务 | 重建关联到该数据集的优化任务。                           |
| 5 | 复制实验     | 重建实验及其 Trace 和 Span。                             |

### 不会复制的内容

* **实验上的提示词快照** —— 请用 `opik migrate prompt` 单独迁移提示词。
* **Trace 和 Span 上的附件** —— 图片、音频等文件不会被复制。
* **线程的标签、状态、反馈分数和评论** —— Trace 本身（包括其环境）会被迁移，但这些线程级字段暂不支持。

### 示例

```bash wordWrap
# Migrate a dataset (with its experiments, traces, and spans)
opik migrate dataset "MyDataset" --to-project="production"

# Preview without making any changes
opik migrate dataset "MyDataset" --to-project="production" --dry-run

# Tell it which project the source is in
opik migrate dataset "MyDataset" --to-project="production" --from-project="staging"
```

### 续跑中断的迁移

如果迁移被中断 —— 崩溃、连接断开，或进程被杀（例如超大数据集导致内存耗尽）—— 只需在同一台机器上重新运行完全相同的命令。它会续跑而不是从头开始：

* **已迁移的实验会被跳过。** 每完成一个实验就会记录检查点，因此重跑会从最后完成的实验继续。进度条会体现这一点 —— 一个已完成 \~53% 的迁移续跑时会从约 53% 开始，而不是 0%。
* **中途被中断的实验会被干净地重新迁移。** 目标端该实验的部分 Trace、Span 和实验记录会先被删除，因此重跑不会留下重复数据。

检查点本地存储在 `~/.opik/migrate-checkpoints/` 下，以工作区 + 目标项目 + 数据集名称作为键，因此无论从哪个目录运行都能续跑。迁移成功完成后会自动删除。续跑仅限运行迁移的那台机器 —— 换机器会重新开始。（检查点粒度是实验；没有更细的按 Trace 或按 Span 续跑。）

## `opik migrate prompt`

```bash wordWrap
opik migrate prompt NAME --to-project=DESTINATION_PROJECT [OPTIONS]
```

`NAME` 是源提示词的精确名称。该子命令只迁移提示词及其版本历史 —— 不会复制实验、Trace 或 Span。执行前请[用 `--dry-run` 预览](#预览迁移)。

### 会复制哪些内容

* **提示词** —— 名称、描述、标签和模板结构。
* **版本历史** —— 按从旧到新的每个版本，包含其模板、元数据、类型、变更描述和标签。
* **提交哈希** —— 每个版本的 commit hash 会保留，因此历史与源完全一致。

它会把源重命名为 `<name>_v1`，在 `--to-project` 下创建目标提示词，并重放每一个版本。

### 示例

```bash wordWrap
# Migrate a prompt and its full version history
opik migrate prompt "MyPrompt" --to-project="production"

# Preview without making any changes
opik migrate prompt "MyPrompt" --to-project="production" --dry-run
```

## 故障排查

* **名称已被占用** —— 重命名目标 `<name>_v1` 已存在。请重命名或删除冲突的实体后重跑：

  ```
  Cannot rename source to 'MyDataset_v1' — that name is already used by a dataset in project 'staging'. Rename or delete the conflicting dataset and re-run.
  ```