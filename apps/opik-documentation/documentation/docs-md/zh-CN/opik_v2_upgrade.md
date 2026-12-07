> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 升级到 Opik 2.0

Opik 2.0 围绕**项目**重新组织了产品。现在一个项目对应一个智能体或应用，是与它相关的一切内容的家。下面说明有哪些变化、今后如何使用 SDK、已有数据被移动到了哪里，以及当数据没有落到你想要的位置时如何迁移。

> **注意**
>
> 如果你是从 Opik 2.0 开始的，则无需做任何事——项目就是默认设置。本指南面向从 Opik 1.x 升级的用户。完整的新功能列表见
> [2.0 发布说明](https://www.comet.com/docs/opik/changelog)。

## 变化：项目承载一切

在 Opik 1.x 中，Trace 和线程存放在项目内，但**数据集、提示词、实验、优化、自动化规则、告警和仪表盘是工作区级的**。在 2.0 中，一个项目对应一个智能体或应用，并划定其全部工作的范围。

以下实体现在**限定在项目范围内**：

* 数据集与测试套件
* 实验与优化
* 提示词
* 自动化规则 —— 在 1.x 中一条规则可以针对多个项目；在 2.0 中一条规则限定在单个项目内
* 告警
* 仪表盘 —— 工作区级仪表盘仍可通过专门的视图使用

你还会获得工作区级的项目选择器、覆盖整个应用的项目范围导航、统一的 Logs 页面（线程、Trace 和 Span 集中在一处），以及重新设计的 Trace 视图。最终效果是围绕单个智能体聚焦查看与之相关的全部内容。完整情况见 [2.0 发布说明](https://www.comet.com/docs/opik/changelog)。

## 现在如何工作

升级到 Opik SDK **2.0 或更高版本**：

### Python

```bash wordWrap
pip install --upgrade "opik>=2.0.0"
```

### TypeScript

```bash wordWrap
npm install opik@latest
```

主要变化是**把项目传给所调用的方法**。数据集、测试套件、提示词和实验 API 都接受 `project_name`（TypeScript 中为 `projectName`）。省略它时，Opik 会使用 `OPIK_PROJECT_NAME` 环境变量或你的配置中的项目，回退到 `Default Project`。

> **提示**
>
> 现在运行 `opik configure` 也会提示你选择一个项目——它会建议你最近使用的项目，并把你的选择作为
> `project_name` 存入 `~/.opik.config`，因此只有在需要覆盖该默认值时，才需要在调用中传入 `project_name`。

下面的所有代码片段都假定已有一个客户端：

### Python

```python wordWrap
import opik

client = opik.Opik()
```

### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();
```

### 数据集

#### Python

```python wordWrap
client.create_dataset(name="qa-pairs", project_name="my-agent")
client.get_dataset(name="qa-pairs", project_name="my-agent")
client.get_or_create_dataset(name="qa-pairs", project_name="my-agent")
client.get_datasets(project_name="my-agent")
client.delete_dataset(name="qa-pairs", project_name="my-agent")
client.get_dataset_experiments(dataset_name="qa-pairs", project_name="my-agent")
```

#### TypeScript

```typescript wordWrap
await client.createDataset("qa-pairs", "QA pairs", "my-agent");
await client.getDataset("qa-pairs", "my-agent");
await client.getOrCreateDataset("qa-pairs", "QA pairs", "my-agent");
await client.getDatasets(100, "my-agent");
await client.deleteDataset("qa-pairs", "my-agent");
await client.getDatasetExperiments("qa-pairs", 100, "my-agent");
```

### 测试套件

#### Python

```python wordWrap
client.create_test_suite(name="qa-suite", project_name="my-agent")
client.get_test_suite(name="qa-suite", project_name="my-agent")
client.get_or_create_test_suite(name="qa-suite", project_name="my-agent")
client.get_test_suites(project_name="my-agent")
client.delete_test_suite(name="qa-suite", project_name="my-agent")
client.get_test_suite_experiments(name="qa-suite", project_name="my-agent")
```

#### TypeScript

```typescript wordWrap
await client.createTestSuite({ name: "qa-suite", projectName: "my-agent" });
await client.getTestSuite("qa-suite", "my-agent");
await client.getOrCreateTestSuite({ name: "qa-suite", projectName: "my-agent" });
await client.getTestSuites(1000, "my-agent");
await client.deleteTestSuite("qa-suite", "my-agent");
await client.getTestSuiteExperiments("qa-suite", 100, "my-agent");
```

### 提示词

#### Python

```python wordWrap
client.create_prompt(name="assistant", prompt="Answer: {{question}}", project_name="my-agent")
client.create_chat_prompt(
    name="assistant-chat",
    messages=[{"role": "user", "content": "{{question}}"}],
    project_name="my-agent",
)
client.get_prompt(name="assistant", project_name="my-agent")
client.get_chat_prompt(name="assistant-chat", project_name="my-agent")
client.get_prompt_history(name="assistant", project_name="my-agent")
client.get_chat_prompt_history(name="assistant-chat", project_name="my-agent")
client.get_all_prompts(name="assistant", project_name="my-agent")
client.search_prompts(project_name="my-agent")
```

#### TypeScript

```typescript wordWrap
await client.createPrompt({
  name: "assistant",
  prompt: "Answer: {{question}}",
  projectName: "my-agent",
});
await client.createChatPrompt({
  name: "assistant-chat",
  messages: [{ role: "user", content: "{{question}}" }],
  projectName: "my-agent",
});
await client.getPrompt({ name: "assistant", projectName: "my-agent" });
await client.getChatPrompt({ name: "assistant-chat", projectName: "my-agent" });
```

### 实验

一个实验——以及**它产生的每个 Trace、Span 和反馈分数**——始终落在**它所运行的数据集所在的同一个项目**中。你不需要单独为实验划定范围：把数据集放入你想要的项目，它的每次运行都会跟随。无论你调用 `opik.evaluate(...)` 还是直接创建实验，都是如此。

#### Python

```python wordWrap
# project_name must be the dataset's project — the experiment and its data land there
client.create_experiment(dataset_name="qa-pairs", name="run-1", project_name="my-agent")
client.get_experiment_by_name(name="run-1", project_name="my-agent")
client.get_experiments_by_name(name="run-1", project_name="my-agent")
```

#### TypeScript

```typescript wordWrap
await client.createExperiment({
  datasetName: "qa-pairs",
  name: "run-1",
  projectName: "my-agent", // the dataset's project
});
await client.getExperiment("run-1", "my-agent");
await client.getExperimentsByName("run-1", "my-agent");
```

## 已有数据的落点

当你的工作区升级到 2.0 时，你的工作区级 1.x 数据——数据集、提示词、实验和优化——会**被移入项目**。

每一项都会被放入 Opik 根据使用它的运行所推断出的项目。当没有可推断的依据时（没有关联的运行，或原项目已被删除），该项会被放入你的 **`Default Project`**。

因此，如果你在预期的位置看不到某个数据集、提示词或实验，请检查其 Trace 和实验所属的项目——并检查 **`Default Project`**。

> **注意**
>
> **Opik Cloud（由 Comet 托管）：** 迁移会自动运行——无需手动启动。
> 一旦工作区中被阻塞的工作区级（孤立）数据迁移到项目中，该工作区就会升级到 2.0。

> **注意**
>
> 在**自托管安装**上，迁移需要在你的 `opik-backend` 部署上启用六个后台作业。分步说明见[自托管迁移指南](self-host/v1_to_v2_migration.md)。

## 将数据移动到其他项目

如果某些内容落在了你不想要的项目中，可以用 [`opik migrate`](observability/migrate_data.md) CLI 移动它。它会把数据集（连同其实验、Trace 和 Span）或提示词（连同其完整版本历史）迁移到另一个项目。

```bash wordWrap
# Move a dataset that landed in Default Project into your agent's project
opik migrate dataset "qa-pairs" --to-project="my-agent"
```

先用 `--dry-run` 预览任何移动。完整指南——复制哪些内容、各选项以及故障排查——见[迁移数据](observability/migrate_data.md)。