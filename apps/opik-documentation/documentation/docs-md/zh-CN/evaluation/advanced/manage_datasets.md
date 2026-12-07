> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 管理数据集

> **注意**
>
> 在 Opik 2.0 中，数据集是项目范围的。创建数据集时请务必指定 `project_name`，以便它们关联到正确的项目。

数据集可用于跟踪你想用来评估 LLM 的测试用例。每个数据集由一个可包含任意键值对的字典构成。入门时，我们建议设置一个 `input` 字段和一个可选的 `expected_output` 字段，例如。这些数据集可以通过以下方式创建：

* Python SDK：你可以使用 Python SDK 创建数据集并向其中添加条目。
* TypeScript SDK：你可以使用 TypeScript SDK 创建数据集并向其中添加条目。
* Traces 表格：你可以将已有的已记录 Trace（例如来自生产应用的 Trace）添加到数据集。
* Opik UI：你可以手动创建数据集并向其中添加条目。

数据集创建完成后，你就可以在其上运行实验。每个实验都会使用评估指标，基于数据集中的测试用例评估一个 LLM 应用，并将结果回报到该数据集。

## 通过 UI 创建数据集

创建数据集最简单、最快捷的方式是直接在 Opik UI 中操作。
当你需要从 CSV 文件快速搭建数据集且不想编写任何代码时，这是理想的做法。

步骤：

1. 在 Opik UI 中导航到 **Evaluation > Datasets**。
2. 点击 **Create new dataset**。
3. 在弹出的模态框中：
   * 提供名称和一个可选描述
   * 可选地，上传包含你数据的 CSV 文件
4. 点击 **Create dataset**。

![](../../../_assets/images/71fb6d832297-4676fe7d51059dc510b015c4e6a494a39fceb7394d15173632faea95de7bff76.webp)

如果你需要创建超过 1,000 行的数据集，[可以使用 SDK](#使用-sdk-创建数据集)。

> **提示**
>
> 通过 UI 创建数据集存在一些限制：
>
> * 通过 UI 上传的文件大小限制为 1,000 行。
> * 不支持 CSV 本身中的嵌套 JSON 结构。
>
> 对于需要丰富元数据、复杂 schema 或程序化控制的数据集，请改用 SDK（见下一节）。

> **注意**
>
> 使用 CSV 文件创建数据集时，会创建数据集的第一版（v1）。
> 之后的所有修改都会自动创建新版本。

## 理解数据集版本

Opik 中的数据集版本会为你的数据创建**不可变快照**。每次修改数据集——无论是添加、编辑还是删除条目——都会自动创建一个新版本。这确保了完整的可复现性，提供所有变更的审计记录，并允许轻松回滚到任意先前状态。

每个数据集版本包含：

* **版本名称**：自动生成的顺序名称（v1、v2、v3 等）
* **变更说明**：描述变更内容的可选备注
* **标签**：用于对版本分类的标签（例如 `production`、`baseline`）
* **条目统计**：新增、修改和删除的条目数量
* **时间戳与作者**：版本的创建时间和创建者

版本一旦创建，其数据就无法更改——任何修改都会改为创建一个新版本。恢复先前版本同样会创建一个使用相同数据的*新*版本，从而保留你完整的版本时间线。

> **注意**
>
> 特殊的 `latest` 标签始终指向最新版本。
> 在不指定版本的情况下运行实验时，默认使用 `latest`。

## 使用草稿模式（UI）

在 Opik UI 中修改数据集时，所有修改都会先进入**草稿状态**。这为你提供了一个暂存区，可在将变更提交为新版本之前进行检查。草稿仅对你可见，来自「Expand with AI」的 AI 生成样本也会先进入草稿等待检查。

当数据集存在未保存的草稿变更时，数据集名称旁会出现橙色的 **"Draft"** 标签，工具栏中会显示 **Save changes** / **Discard changes** 按钮。条目会显示彩色边框：绿色表示新增条目，琥珀色表示已修改条目。

![](../../../_assets/images/1ace586eae8a-27a8ac8ccf3ed750a6488efefc2c04a928713b213f1b2e1ec5124847ca7968c4.webp)

### 保存或丢弃变更

要将草稿提交为新版本：

1. 点击工具栏中的 **Save changes**
2. 输入描述变更内容的**版本备注**
3. 可选地添加**标签**以对该版本分类
4. 点击 **Save**

![](../../../_assets/images/386f90902b02-28cc5a161d0fe6b2d652d2fedb4e323d00102275fd570b9e54aa1b58d458e7b7.webp)

要放弃草稿，请点击 **Discard changes** 并确认。如果你在存在未保存变更时尝试离开页面，Opik 会显示警告，以防止意外丢失工作。

> **提示**
>
> 使用草稿模式可将相关变更合并为一个记录完善的版本。

## 版本历史

要查看数据集变更的完整时间线，请导航到你的数据集并点击 **Version history** 标签页。表格会显示每个版本的名称、变更摘要（新增/修改/删除的条目）、版本备注、标签、条目数量和创建时间戳。

![](../../../_assets/images/bc2e3f267355-52f8d0087c5341889adb67be721e07c57604f0cf9adaa67b4941e8d7a709a95b.webp)

在此视图中，你可以：

* **查看条目**：点击某个版本行并选择 **View items**，查看该时间点的确切数据
* **恢复**：点击 **⋮** 菜单并选择 **Restore this version**，用该数据创建一个新版本
* **编辑元数据**：点击 **⋮** 菜单并选择 **Edit**，更新版本备注或标签（数据本身仍保持不可变）

> **注意**
>
> 恢复版本会创建一个使用相同数据的**新**版本。
> 历史记录不会丢失或被覆盖。

### 从 SDK 管理数据集和版本标签

`Dataset` 对象暴露了 `get_tags()` 用于读取当前标签，但尚未提供专用的设置方法。若要以程序方式写入标签——例如驱动 `env:prod` / `env:stage` 的晋级流程——请使用 Opik 客户端暴露的 REST 客户端。

根据你想把标签作用到哪个层级，有两种标签入口：

* **数据集级标签**作用于整个数据集，并跨版本保留。使用 `update_dataset`——这会**替换**现有标签列表。
* **版本级标签**作用于特定数据集版本。使用 `update_dataset_version`——这是**追加式**的（它会添加到该版本已有的标签中）。

```python {pytest_codeblocks_skip=true} wordWrap
import opik

client = opik.Opik()
dataset = client.get_or_create_dataset(name="my-eval", project_name="my-project")

# Read current dataset-level tags
print(dataset.get_tags())

# Set dataset-level tags (replaces the existing list)
client.rest_client.datasets.update_dataset(
    id=dataset.id,
    name=dataset.name,
    tags=["env:prod"],
)

# Add tags to a specific version (additive)
client.rest_client.datasets.update_dataset_version(
    id=dataset.id,
    version_hash=dataset.version_hash,
    tags_to_add=["env:prod"],
)
```

> **注意**
>
> `client.rest_client` 是公共 REST API 的一层轻量封装。底层端点是稳定的，但 Python 封装本身不保证跨 SDK 版本向后兼容。一等公民的 `Dataset.set_tags()` / `Dataset.add_version_tags()` 辅助方法已在路线图中——此代码片段是当前受支持的过渡方案。

之后你可以通过 `tags contains` 运算符，使用 [`get_items(filter_string=...)`](#以程序方式过滤数据集) 按这些标签过滤数据集条目。

## 将 Trace 添加到数据集

构建评估数据集最强大的方式之一，就是把生产 Trace 转换为数据集条目。这让你能够利用 LLM 应用在真实世界中的交互来创建评估用的测试用例。

### 通过 UI 添加 Trace

要从 Opik UI 将 Trace 添加到数据集：

1. 导航到 Traces 页面
2. 选择一个或多个要添加到数据集的 Trace
3. 点击工具栏中的 **Add to dataset** 按钮
4. 在出现的对话框中：
   * 选择已有数据集或创建一个新数据集
   * 选择要包含哪些 Trace 元数据：
     * **Nested spans**：包含 Trace 中的所有子 Span
     * **Tags**：包含 Trace 标签
     * **Feedback scores**：包含附加到 Trace 的所有反馈分数
     * **Comments**：包含添加到 Trace 的评论
     * **Usage metrics**：包含 token 用量和成本信息
     * **Metadata**：包含自定义元数据字段
5. 点击数据集名称以添加选中的 Trace

![将 Trace 添加到数据集的模态框](../../../_assets/images/1b3988e94e37-3dde53f377293d0aeccbe5d5fa6ef19c4da929c0eba5c2e7b1822e2d21d56a6e.webp)

> **提示**
>
> 默认情况下，所有元数据选项均已启用。你可以取消勾选任何不需要的选项。Trace 的输入和输出始终会被包含。

### 会添加到数据集的内容

当你将 Trace 添加到数据集时，会创建以下结构：

* **input**：Trace 的输入数据
* **expected_output**：Trace 的输出数据（为评估目的存储为 `expected_output`）
* **spans**（可选）：嵌套 Span 数组，包含它们的输入、输出和元数据
* **tags**（可选）：与 Trace 关联的标签数组
* **feedback_scores**（可选）：反馈分数数组，包含名称、值和来源
* **comments**（可选）：评论数组，包含文本和 ID
* **usage**（可选）：token 用量和成本信息
* **metadata**（可选）：自定义元数据字段

这种丰富的结构让你能够：

* 通过包含嵌套 Span 来评估复杂的多步骤工作流
* 基于标签和元数据进行过滤和分析
* 将已有反馈分数用作评估的真值
* 通过评论和标注保留上下文

## 使用 SDK 创建数据集

> **提示**
>
> 在 Opik 2.0 中，数据集是项目范围的。请指定 `project_name`，以便将数据集关联到正确的项目。

你可以使用 `get_or_create_dataset` 方法创建数据集并向其中记录条目：

**`TypeScript SDK`**

```typescript title="TypeScript SDK" language="typescript" wordWrap
import { Opik } from "opik";

// Create a dataset
const client = new Opik();
const dataset = await client.getOrCreateDataset("My dataset", "Evaluation dataset", "my-project");
```

**`Python SDK`**

```python title="Python SDK" language="python" wordWrap
from opik import Opik

# Create a dataset
client = Opik()
dataset = client.get_or_create_dataset(name="My dataset", project_name="my-project")
```

如果给定名称的数据集已存在，则返回已有数据集。

### 插入条目

#### 插入字典条目

你可以使用 `insert` 方法向数据集插入条目：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";
const client = new Opik();
const dataset = await client.getOrCreateDataset("My dataset", "Evaluation dataset", "my-project");

dataset.insert([
  { user_question: "Hello, world!", expected_output: { assistant_answer: "Hello, world!" } },
  { user_question: "What is the capital of France?", expected_output: { assistant_answer: "Paris" } },
]);
```

**`Python`**

```python title="Python" language="python" wordWrap
import opik

# Get or create a dataset
client = opik.Opik()
dataset = client.get_or_create_dataset(name="My dataset", project_name="my-project")

# Add dataset items to it
dataset.insert([
    {"user_question": "Hello, world!", "expected_output": {"assistant_answer": "Hello, world!"}},
    {"user_question": "What is the capital of France?", "expected_output": {"assistant_answer": "Paris"}},
])
```

> **提示**
>
> 使用 Python SDK 时，Opik 会自动对插入数据集的条目去重。这意味着你可以多次插入同一条目，而不会在数据集中产生重复。结合 `get or create
>   dataset` 方法，你可以以「即发即忘」的方式使用 SDK 管理数据集。它可以通过 `deduplication=False` 关闭，参见[关闭去重](#关闭去重)。

#### 关闭去重

去重需要 Python SDK 先下载数据集已有的条目一次，以便将它们的
内容哈希与你正在插入的条目进行比较。在大型数据集上，这次下载会主导插入耗时。如果你
已经确定条目是唯一的——例如填充全新的数据集，或者自己生成 id
时——传入 `deduplication=False` 即可完全跳过这部分工作：不会下载任何内容，不会计算哈希，
你传入的每个条目都会按原样发送。

**`Python`**

```python title="Python" language="python" wordWrap
dataset.insert(items, deduplication=False)
```

该标志在 Python SDK 中所有写入条目的方法上都可用——`insert`、`update`、`insert_from_json`、
`insert_from_pandas` 和 `read_jsonl_from_file`——以及对应的 `TestSuite` 方法。关闭
去重后，两次插入相同内容会产生两个独立的数据集条目。

> **注意**
>
> 使用 SDK 插入条目时，会自动创建一个新的数据集版本。
> 如果在单次 `insert()` 调用中分多批插入条目，它们会被归入同一个版本。
> Python SDK 默认使用 8 个工作线程上传这些批次；可使用 `num_threads=1` 改为
> 顺序上传。参见[调整 SDK 吞吐量](#调整-sdk-吞吐量)。并行上传需要较新的
> Opik 后端——在较旧的后端上 SDK 会回退到顺序上传并记录一条警告。

条目插入完成后，你可以在 Opik UI 中查看它们：

![](../../../_assets/images/2e8dfff16d70-5533ca8603ece41e5a62ef6a89e1b4e9eb788a46ca5f650ab4d76d8076272845.webp)

#### 从 JSONL 文件插入条目

你也可以从 JSONL 文件插入条目：

**`Python`**

```python title="Python" language="python" wordWrap
import opik

client = opik.Opik()
dataset = client.get_or_create_dataset(name="My dataset", project_name="my-project")

dataset.read_jsonl_from_file("path/to/file.jsonl")

```

#### 从 Pandas DataFrame 插入条目

你也可以从 Pandas DataFrame 插入条目：

**`Python`**

```python title="Python" language="python" wordWrap
import opik

client = opik.Opik()
dataset = client.get_or_create_dataset(name="My dataset", project_name="my-project")

dataset.insert_from_pandas(dataframe=df)

# You can also specify an optional keys_mapping parameter
dataset.insert_from_pandas(dataframe=df, keys_mapping={"Expected output": "expected_output"})
```

### 删除条目

你可以使用 `delete` 方法删除数据集中的条目：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

// Get or create a dataset
client = new Opik();
dataset = await client.getDataset("My dataset")

await dataset.delete(["123", "456"])

// Or to delete all items
await dataset.clear()
```

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

# Get or create a dataset
client = Opik()
dataset = client.get_dataset(name="My dataset")

dataset.delete(items_ids=["123", "456"])

# Or to delete all items
dataset.clear()
```

> **注意**
>
> 删除条目会创建数据集的新版本。被删除的条目仍可通过版本历史
> 在先前版本中访问，确保你永远不会永久丢失数据。

## 从 Opik 下载数据集

你可以使用 `get_dataset` 方法从 Opik 下载数据集：

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik();
const dataset = await client.getDataset("My dataset");

const items = await dataset.getItems();
console.log(items);
```

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="My dataset")

# Get items as list of DatasetItem objects
items = dataset.get_items()

# Convert to a Pandas DataFrame
dataset.to_pandas()

# Convert to a JSON array
dataset.to_json()
```

### 更快地下载大型数据集

数据集条目按页获取，这些页会并发下载。默认使用
8 个线程；传入 `num_threads` 可使用更多或更少的线程读取（参见[调整 SDK 吞吐量](#调整-sdk-吞吐量)）：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="My dataset")

# The whole dataset as one list, downloaded over 16 threads
items = dataset.get_items(num_threads=16)
```

线程数从不改变结果，只改变结果到达的速度。

`get_items()` 以单个列表返回整个数据集，因此该调用要等到每个
条目都下载完毕且完整结果驻留内存后才会返回。`stream_items()` 则改为按块读取
相同的条目，每块在到达时即刻产出。当你希望在下载完成前就开始
处理，或数据集大到无法一次性全部驻留内存时，请使用它：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="My dataset")

# One chunk at a time, instead of the whole dataset at once
for chunk in dataset.stream_items(chunk_size=5000):
    process(chunk)  # a list of dicts, exactly as get_items() returns them
```

各块按数据集顺序到达；只有最后一块可能短于 `chunk_size`。两个方法
都接受相同的 `filter_string`，以及用于仅读取前 N 个条目的 `nb_samples`：

**`Python`**

```python title="Python" language="python" wordWrap
for chunk in dataset.stream_items(
    filter_string='data.category = "geography"',
    nb_samples=10_000,
):
    process(chunk)
```

`nb_samples` 必须是正整数——省略它或传入 `None` 表示读取全部。传入 `0`
或负数会抛出 `ValueError`，而不会被当作限制值处理。

> **注意**
>
> `chunk_size` 控制每次请求获取多少个条目。它默认为 2000，这也是
> 最大值——更大的值会抛出 `ValueError`，从而保证峰值内存有界。获取一个
> 块无论大小都有固定开销，因此调低它会拖慢整个读取过程；
> 仅在单个条目很大时才调低它，因为同一时间最多会有 `2 * num_threads` 个块
> 驻留内存。

## 调整 SDK 吞吐量

Python SDK 在线程池中传输数据集和实验条目。这些
路径默认全部使用 **8 个线程**，这也是我们进行基准测试并推荐用于
客户规模数据集的取值——你应该根本不需要传入 `num_threads`：

| Operation        | Call                                            | Default |
| ---------------- | ----------------------------------------------- | ------- |
| Dataset read     | `dataset.get_items()`, `dataset.stream_items()` | 8       |
| Dataset write    | `dataset.insert()`                              | 8       |
| Experiment write | `experiment.batch_upload_items()`               | 8       |

如果你确实想修改，这些方法都接受 `num_threads` 参数：

**`Python`**

```python title="Python" language="python" wordWrap
items = dataset.get_items(num_threads=4)       # read more gently
dataset.insert(items, num_threads=16)          # more concurrency, if the client has CPU headroom
experiment.batch_upload_items(records, num_threads=1)  # upload sequentially
```

**调高它**的时机是客户端空闲等待网络时——高延迟链路上的大文件上传
是常见场景。不要期望太高：在一次 119,903 条目的上传中，我们测得 16 线程
略*慢于* 8 线程，因为 SDK 早在线程数成为瓶颈之前，就已饱和一个 CPU 核心来序列化和压缩
负载。超过 8 之后，额外工作线程大多只会增加调度开销。

**调低它**的时机是：你与其他作业共享速率限制、客户端机器较小，或
单个条目大到内存变得重要时。在数据集路径上，`num_threads`
既限制并发度也限制内存：一次读取最多持有 `2 * num_threads` 个块，一次上传最多持有
`2 * num_threads` 个请求体，无论数据集多大。`experiment.batch_upload_items()`
并非如此——它会预先构建所有批次并全部排队，因此其峰值内存
随条目总数增长，调低 `num_threads` 无法抑制。如果实验上传大到无法
驻留内存，请将记录拆分到多次调用中。

`num_threads=1` 会让操作完全串行，这是唯一能保证
批次按顺序到达的设置。

> **注意**
>
> `num_threads` 必须是正整数。数据集读取和实验上传将其上限设为 32，因为
> SDK 的 HTTP 客户端只池化有限数量的连接，额外的线程会排在后面等待
> 而非提升速度。线程数从不改变成功操作的结果，
> 只改变其到达速度。但它确实会改变*失败*后留下的状态——见下文。

> **注意**
>
> `update()`、`insert_from_json()`、`insert_from_pandas()` 和 `read_jsonl_from_file()` 都通过
> `insert()` 上传，因此它们获得相同的 8 线程默认值——但它们本身不接受 `num_threads`
> 参数，传入会抛出 `TypeError`。当你需要调整这些上传中的某一个时，
> 请转换为条目并直接调用 `insert()`。

> **警告**
>
> 上传失败时，工作线程数决定了哪些内容已经写入，而两条写入路径
> 有所不同。使用 `num_threads=1` 时两者都能干净地停止：失败批次之后的任何内容都不会发送。
>
> 在并行模式下，`dataset.insert()` 仍会**发送它已排队的全部内容**——调用会排空
> 正在执行的作业并等待它，然后才重新抛出异常，因此异常是在那些
> 批次落地之后才浮出的，而非之前。`experiment.batch_upload_items()` 恰恰相反：尚未
> 开始的批次被丢弃，已运行的批次也不会被等待，因此失败批次之后的少数几个批次
> 可能落地也可能没有。
>
> 两条路径都不会回滚已成功的内容。当你需要让失败
> 停在可预测的位置时，请使用 `num_threads=1`。

> **警告**
>
> 并行数据集上传还需要 2.2.8 或更新版本的 Opik 后端。在较旧的后端上，
> SDK 会回退到顺序上传并记录一条警告，无论你传入什么 `num_threads`。

## 以程序方式过滤数据集

你可以在 `get_items()` 方法上使用 `filter_string` 参数来过滤数据集条目，或在
使用 `evaluate_prompt()` 运行评估时进行过滤。这让你能够处理数据的特定子集。

### 基础过滤

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="my_dataset")

# Get filtered items
failed_items = dataset.get_items(filter_string='tags contains "failed"')

```

### 过滤语法

过滤字符串使用 Opik Query Language (OQL) 语法。支持的列包括：

| Column            | Type       | Description                                                    |
| ----------------- | ---------- | -------------------------------------------------------------- |
| `id`              | String     | 数据集条目的唯一标识符                                         |
| `source`          | String     | 数据集条目的来源                                               |
| `trace_id`        | String     | 关联的 Trace ID                                                |
| `span_id`         | String     | 关联的 Span ID                                                 |
| `data`            | Dictionary | 嵌套字段使用点号表示法（例如 `data.category`）                 |
| `tags`            | List       | 使用 "contains" 运算符（例如 `tags contains "test"`）          |
| `created_at`      | DateTime   | ISO 8601 格式（例如 `created_at >= "2024-01-01T00:00:00Z"`）   |
| `last_updated_at` | DateTime   | ISO 8601 格式                                                  |
| `created_by`      | String     | 创建该条目的用户                                               |
| `last_updated_by` | String     | 最后更新该条目的用户                                           |

### 过滤示例

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="my_dataset")

# Filter by tag
failed_items = dataset.get_items(filter_string='tags contains "failed"')

# Filter by data field
finance_items = dataset.get_items(filter_string='data.category = "finance"')

# Filter by date
recent_items = dataset.get_items(
    filter_string='created_at >= "2024-06-01T00:00:00Z"'
)

# Multiple conditions
filtered_items = dataset.get_items(
    filter_string='tags contains "production" AND data.difficulty = "hard"'
)
```

## 使用数据集版本运行实验

运行实验时，Opik 会自动将其关联到所使用的特定数据集版本。这确保了完整的可复现性——你始终可以确切知道任何实验使用了哪些数据。

### 自动版本关联

每个实验都会记录它使用了哪个数据集版本：

* 从 UI 或 SDK 运行且未指定版本时，使用 `latest` 版本
* 实验结果页面会显示关联的数据集版本
* 你可以点击版本查看被评估的确切数据

这种关联是永久的。即使你之后修改了数据集，你的实验结果仍会链接到当时使用的原始版本。

### 在 Playground 中选择特定版本

从 Playground 运行实验时：

1. 打开 Playground 并配置你的提示词
2. 在数据集选择器中选择你的数据集
3. 会出现一个嵌套下拉菜单，显示可用版本
4. 选择你想使用的特定版本，或选择 `latest` 使用最新版本

![](../../../_assets/images/880b9dbb328d-cfcb780469cce1f7999db80b0cd4b8467af4ef3585d2eafa49f0150629c57b4d.webp)

> **提示**
>
> 在比较实验或运行 A/B 测试时，请使用相同的数据集版本，
> 以隔离你变更的效果。这能确保结果差异
> 来自你的提示词或模型变更，而非数据变化。

### 在 SDK 中选择特定版本

以程序方式运行实验时，你可以通过向 `evaluate()` 传递 `DatasetVersion` 对象
来指定使用哪个数据集版本：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik
from opik.evaluation import evaluate

client = Opik()
dataset = client.get_dataset(name="My dataset")

# Run experiment on the latest version (default behavior)
result = evaluate(
    experiment_name="baseline-experiment",
    dataset=dataset,
    task=my_task_function,
    scoring_metrics=[my_metric],
)

# Run experiment on a specific version
v1_view = dataset.get_version_view("v1")
result = evaluate(
    experiment_name="v1-experiment",
    dataset=v1_view,  # Pass the DatasetVersion object
    task=my_task_function,
    scoring_metrics=[my_metric],
)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik, evaluate } from "opik";

const client = new Opik();
const dataset = await client.getDataset("My dataset");

// Run experiment on the latest version (default)
const result = await evaluate({
  experimentName: "baseline-experiment",
  dataset: dataset,
  task: myTaskFunction,
  scoringMetrics: [myMetric],
  projectName: "my-project",
});

// Run experiment on a specific version
const v2 = await dataset.getVersionView("v2");
const pinnedResult = await evaluate({
  experimentName: "pinned-experiment",
  dataset: v2,
  task: myTaskFunction,
  scoringMetrics: [myMetric],
  projectName: "my-project",
});
```

### 以程序方式处理数据集版本

SDK 提供了检查和操作数据集版本的方法：

**`Python`**

```python title="Python" language="python" wordWrap
from opik import Opik

client = Opik()
dataset = client.get_dataset(name="My dataset")

# Get the current (latest) version name
current_version = dataset.get_current_version_name()
print(f"Current version: {current_version}")  # e.g., "v3"

# Get detailed version info (returns DatasetVersionPublic)
version_info = dataset.get_version_info()
print(f"Version ID: {version_info.id}")
print(f"Version name: {version_info.version_name}")
print(f"Items total: {version_info.items_total}")
print(f"Created at: {version_info.created_at}")

# Get a read-only view of a specific version
v1_view = dataset.get_version_view("v1")

# Access version metadata
print(f"Version: {v1_view.version_name}")
print(f"Items in v1: {v1_view.items_total}")
print(f"Items added: {v1_view.items_added}")
print(f"Items modified: {v1_view.items_modified}")
print(f"Items deleted: {v1_view.items_deleted}")

# Get items from a specific version
v1_items = v1_view.get_items()

# Export version data
v1_df = v1_view.to_pandas()
v1_json = v1_view.to_json()
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik();
const dataset = await client.getDataset("My dataset");

// Get the current (latest) version name
const currentVersion = await dataset.getCurrentVersionName();
console.log(`Current version: ${currentVersion}`); // e.g., "v3"

// Get detailed version info (returns DatasetVersionPublic)
const versionInfo = await dataset.getVersionInfo();
console.log(`Version ID: ${versionInfo?.id}`);
console.log(`Version name: ${versionInfo?.versionName}`);
console.log(`Items total: ${versionInfo?.itemsTotal}`);
console.log(`Created at: ${versionInfo?.createdAt}`);

// Get a read-only view of a specific version
const v1View = await dataset.getVersionView("v1");

// Access version metadata
console.log(`Version: ${v1View.versionName}`);
console.log(`Items in v1: ${v1View.itemsTotal}`);
console.log(`Items added: ${v1View.itemsAdded}`);
console.log(`Items modified: ${v1View.itemsModified}`);
console.log(`Items deleted: ${v1View.itemsDeleted}`);

// Get items from a specific version
const v1Items = await v1View.getItems();

// Export version data as JSON
const v1Json = await v1View.toJson();
```

> **注意**
>
> `DatasetVersion` 是只读视图。你无法通过 `DatasetVersion` 对象插入、更新或删除
> 条目。所有变更都必须通过 `Dataset` 对象完成。

## 使用 AI 扩展数据集

数据集扩展让你可以使用 AI，基于已有数据集生成额外的合成样本。当你数据集较小、希望创建更多样化的测试用例以提升评估覆盖度时，这尤其有用。

AI 会分析你现有数据中的模式，并生成遵循相似结构同时引入变化的新样本。这有助于你：

* **增加数据集规模**，以获得更全面的评估
* **创建边界用例**和你可能未曾考虑的变化
* **提升模型鲁棒性**，通过针对多样化输入的测试
* **扩展评估**，无需手动创建数据

### 如何扩展数据集

要使用 AI 扩展数据集：

1. **导航到你的数据集**（在 Opik UI 中：Evaluation > Datasets > \[Your Dataset]）
2. **点击数据集视图中的 "Expand with AI" 按钮**
3. **配置扩展设置**：
   * **Model**：选择用于生成的 LLM 模型（支持 GPT-4、GPT-5、Claude 及其他模型）
   * **Sample Count**：指定要生成多少个新样本（1-100）
   * **Preserve Fields**：选择原始数据中哪些字段保持不变
   * **Variation Instructions**：提供关于如何变化数据的具体指导（例如 "Create variations that test edge cases" 或 "Generate examples with different complexity levels"）
   * **Custom Prompt**：可选地提供自定义提示词模板，替代自动生成的模板
4. **开始扩展** - AI 会分析你的数据并生成新样本
5. **检查结果** - 生成的样本会添加到你的**草稿**中。你可以在保存创建新版本前检查、编辑或移除它们

![](../../../_assets/images/2952947d5644-2d6d780ffc17285e39bc00c0797a1fc2cbbdf851cee270b7f569ebe5c2e9bc1a.webp)

### 配置选项

**Sample Count**：先从一个较小的数量（10-20）开始，在生成更大的批次前检查质量。

**Preserve Fields**：用于在某些字段中保持一致，同时允许其他字段变化。例如，保留 `category` 字段不变，而变化 `input` 和 `expected_output`。

**Variation Instructions**：提供具体指导，例如：

* "Create variations with different difficulty levels"
* "Generate edge cases and error scenarios"
* "Add examples with different input formats"
* "Include multilingual variations"

### 最佳实践

* **从小规模开始**：先生成 10-20 个样本以评估质量，然后再扩大规模
* **检查生成内容**：始终检查 AI 生成样本的准确性和相关性
* **使用变化指令**：清晰地说明你想要的变化类型
* **保留关键字段**：使用字段保留来维持重要的分类或元数据
* **迭代与优化**：使用自定义提示词选项针对你的具体需求微调生成

> **提示**
>
> 当你的原始数据集中至少有 5-10 个高质量示例时，数据集扩展效果最佳。AI 使用
> 这些示例来理解模式，并生成相似但有所变化的内容。

## 管理数据集条目标签

标签是组织、分类和过滤数据集条目的强大方式。你可以使用标签来：

* **对测试用例分类**（按类型、难度或领域，例如 `edge-case`、`production`、`multilingual`）
* **跟踪数据来源**（条目来自何处，例如 `user-feedback`、`synthetic`、`real-world`）
* **标记检查状态**（在数据集整理过程中，例如 `needs-review`、`validated`、`archived`）
* **过滤以进行评估**，针对你数据的特定子集运行实验
* **组织工作流**，为不同阶段或团队标记条目

每个数据集条目可以拥有多个标签。

### 为数据集条目添加标签

#### 为单个条目添加标签

要为单个数据集条目添加标签：

1. **导航到你的数据集**（在 Opik UI 中：Evaluation > Datasets > \[Your Dataset]）
2. **点击任意数据集条目**以打开详情面板
3. **在 Tags 区域**，点击 **"+" 按钮**
4. **输入标签名称**并按 Enter
5. 标签会立即添加并保存

你可以在详情面板中点击任意标签旁的 **"×" 图标**来移除标签。

#### 为多个条目添加标签（批量操作）

要一次性为多个数据集条目添加同一标签：

1. **导航到你的数据集**（在 Opik UI 中）
2. **选择多个条目**，点击每个条目旁的复选框
3. **点击工具栏中的 "Add tags" 按钮**（选中条目时可见）
4. **在出现的对话框中输入标签名称**
5. **点击 "Add tag"**，将该标签应用到所有选中条目

当你需要对一组相关测试用例分类，或标记来自同一数据源的条目时，这尤其有用。

> **提示**
>
> 标签区分大小写，支持字母数字字符、连字符和下划线。请为标签选择一致的命名约定，以便过滤更轻松。

### 按标签过滤数据集条目

为数据集条目打上标签后，你可以过滤它们以处理特定子集：

1. **导航到你的数据集**（在 Opik UI 中）
2. **点击搜索栏旁的 "Filters" 按钮**
3. **在 Column 下拉菜单中选择 "Tags"**
4. **选择 "contains" 作为运算符**
5. **输入**你想用于过滤的**标签名称**
6. **关闭对话框**以应用过滤器

数据集条目表格会更新，仅显示匹配你过滤条件的条目。你可以：

* **查看已过滤条目**，聚焦于特定类别
* **在已过滤子集上运行实验**，通过使用过滤后的视图
* **导出已过滤数据**，用于特定测试用例分组
* **与其他过滤器组合**，构建复杂查询

过滤器会保存在 URL 中，因此你可以为数据集的特定过滤视图添加书签或分享。

## 批量操作

Opik 支持批量操作，以高效管理大型数据集。这些操作帮助你一次性处理多个条目，无需繁琐地逐个选择。

### 全选功能

当处理跨多页的数据集时：

1. **选择当前页的条目**，使用表格表头中的复选框
2. 会出现一个横幅，提供**"全选条目"**（跨所有页面）的选项
3. 点击以选择所有匹配当前过滤条件的条目

![](../../../_assets/images/885083b36b52-c42b2ffedb2797cbfcdbee35bb7116da0fb3e8614fe4cca66e1e10093537b47a.webp)

这也适用于过滤视图——如果你应用了过滤器，「全选」只会选择匹配该过滤器的条目。

### 可用的批量操作

选中条目后，工具栏会显示可用操作：

* **Add tags**：为所有选中条目应用一个或多个标签
* **Delete**：移除选中条目（创建一个移除条目后的新版本）
* **Export**：将选中条目下载为 CSV 或 JSON

### 处理指示器

对于大型批量操作：

* 加载指示器显示「Your dataset is still processing...」
* 操作在后台运行——你可以继续浏览
* 处理完成后会出现成功消息

> **提示**
>
> 对于非常大的数据集，批量操作会分批处理。处理期间 UI 保持
> 可响应，长时间运行的操作会显示进度指示器。

> **提示**
>
> **如果你使用 AI 编码助手开发，推荐这样做。** 手动拼装数据集是设置评估过程中
> 最慢的部分。一条命令——`opik configure`——会同时安装
> [MCP server](../../prompt_engineering/mcp-server.md) 和 Opik 技能，随后你的助手就能创建数据集并
> 为你填充内容——从头编写最初的用例，或者，如果你已经在记录 Trace，
> 从得分较差的 Trace 中提取。
>
> 示例提示词：
>
> *"Build an Opik dataset from the traces scored below 0.7 on answer relevance, fill in the expected
> answers, then evaluate my agent against it."*