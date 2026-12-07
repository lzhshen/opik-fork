> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 环境

环境（例如 `production` 或 `staging`）指向提示词的某一个版本。你的代码按环境获取提示词，而每个环境提供哪个版本，由你在 Opik UI 或 SDK 中选择。要发布新版本或回滚到旧版本，只需把它部署到环境中。无需修改或重新部署代码。

## 环境的工作方式

* **环境属于工作区。** 你只需创建一次，即可用于每个项目中的每个提示词。Trace、Span 和线程使用同一份环境列表。
* **一个环境对每个提示词只指向一个版本。** 当你把某个版本部署到 `production` 时，之前占用 `production` 的版本会失去它。
* **一个版本可以持有多个环境。** 例如，`v4` 可以同时服务于 `staging` 和 `development`。
* **新版本不会继承环境。** 当你保存 `v5` 时，`production` 仍指向你上次部署的版本。等 `v5` 就绪后再部署它。

## 管理环境

要查看和编辑工作区的环境，请在侧边栏选择 **Configuration**，然后打开 **Environments** 标签页。

![工作区 Configuration 页面的 Environments 标签页](../../_assets/images/5d51c5e58c84-aacc45e847789411f1fcf7c7c64b93804a38a2a0d0ed75f8c60e60343656d604.webp)

创建一个环境：

1. 点击 **Create environment**。
2. 输入由字母、数字、短横线或下划线组成的 **Name**。该名称在工作区内必须唯一。
3. 可选地添加 **Description** 并选择一种颜色。
4. 点击 **Create environment**。

使用行菜单可以对环境执行 **Edit**、**Clone** 或 **Delete**。`production`、`staging` 和 `development` 环境始终使用各自的默认颜色。

你也可以从代码中管理环境：

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

client.create_environment(name="staging", description="Pre-release checks")
environments = client.get_environments()
client.delete_environment("staging")
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

await client.createEnvironment("staging", { description: "Pre-release checks" });
const environments = await client.getEnvironments();
await client.deleteEnvironment("staging");
```

## 部署版本

### Opik UI

1. 在 **Prompt library** 中打开该提示词。
2. 在 **Version history** 中选择版本。
3. 点击 **Deploy to** 并选择一个环境。

该菜单会在版本已持有的环境旁显示勾选标记。对于其他环境，它会显示这些环境当前指向的版本，例如 **Currently v3**。选择带勾选标记的环境可将该版本从其中移除，或点击 **Remove from all** 将该版本从其所有环境中移除。

![提示词版本上的 Deploy to 菜单，production 当前为 v3](../../_assets/images/5b1b0fc54bde-e041b5d71592ad085b827bc016b66e2ef2eebd5059159cf84191a6b95788e610.webp)

**Version history** 中每个版本旁都会显示环境徽标，因此你可以一眼看出每个环境提供的是哪个版本。

### Python SDK

调用 `set_prompt_environments`，传入该版本应持有的完整环境列表：

```python wordWrap
import opik

client = opik.Opik()

# Deploy v4 to staging
client.set_prompt_environments(
    "travel-assistant-system",
    ["staging"],
    version="v4",
    project_name="travel-assistant",
)
```

该列表会替换版本的环境：未出现在列表中的环境将被移除。传入 `[]` 可移除全部环境。若省略 `version`，SDK 会更新最新版本。每个环境都必须已在工作区中存在。

### TypeScript SDK

调用 `setPromptEnvironments`，传入该版本应持有的完整环境列表：

```ts wordWrap
import { Opik } from "opik";

const client = new Opik();

// Deploy v4 to staging
await client.setPromptEnvironments({
  promptName: "travel-assistant-system",
  environments: ["staging"],
  version: "v4",
  projectName: "travel-assistant",
});
```

该列表会替换版本的环境：未出现在列表中的环境将被移除。传入 `[]` 可移除全部环境。若省略 `version`，SDK 会更新最新版本。每个环境都必须已在工作区中存在。

## 按环境获取提示词

传入 `environment`，即可获取该环境所指向的版本：

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

prompt = client.get_prompt(
    name="travel-assistant-system",
    environment="production",
    project_name="travel-assistant",
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.getPrompt({
  name: "travel-assistant-system",
  environment: "production",
  projectName: "travel-assistant",
});
```

`get_chat_prompt` 和 `getChatPrompt` 同样接受 `environment`。不能同时使用 `environment` 与 `version`。如果提示词没有任何版本持有该环境，SDK 在 Python 中返回 `None`，在 TypeScript 中返回 `null`。

> **注意**
>
> SDK 会将获取到的提示词缓存 300 秒，因此正在运行的智能体最多可能需要五分钟才能获取新的
> 部署。设置 `OPIK_PROMPT_CACHE_TTL_SECONDS` 可更改缓存时长，或在 Python 中向
> `get_prompt` 传入 `no_cache=True` 跳过缓存。

## 提升版本

使用环境的典型发布流程：

1. 从 UI 或 SDK 保存新版本，例如 `v4`。
2. 将 `v4` 部署到 `staging` 并在那里测试。你也可以对它运行[实验](../evaluation/overview.md)，与生产环境中的版本进行对比。
3. 将 `v4` 部署到 `production`。获取 `production` 的智能体会在下次获取时加载 `v4`。
4. 如需回滚，将之前的版本再次部署到 `production`。

## 分离开发、预发布和生产环境

为每个智能体保留一个项目，并为每个阶段使用一个环境，而不是为每个阶段单独建立项目或
工作区。这样生产与开发的 Trace 会并存，智能体的提示词都放在同一个 Prompt Library 中，
你还可以用过滤器对比各阶段。

### 每个部署只设置一次阶段

在智能体运行的地方设置 `OPIK_ENVIRONMENT`：例如在你的机器上设为
`development`，在预发布容器中设为 `staging`，在生产容器中设为
`production`。同时将 `OPIK_PROJECT_NAME` 设为智能体所属的项目（下例中为
`travel-assistant`），这样它的 Trace 会与其提示词放在一起。SDK 记录的每个 Trace 和 Span
都会带有该环境，除非你的代码传入了自己的 `environment`。参见
[记录到特定环境](../tracing/advanced/log_traces.md#记录到指定环境)。

### 获取同一阶段的提示词

`OPIK_ENVIRONMENT` 只标记 Trace，并不决定
`get_prompt` 返回哪个提示词版本。请将其值作为 `environment` 传入：

**`Python`**

```python title="Python" wordWrap
import os
import opik

client = opik.Opik()

prompt = client.get_prompt(
    name="travel-assistant-system",
    environment=os.environ.get("OPIK_ENVIRONMENT", "development"),
    project_name="travel-assistant",
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.getPrompt({
  name: "travel-assistant-system",
  environment: process.env.OPIK_ENVIRONMENT ?? "development",
  projectName: "travel-assistant",
});
```

### 按阶段过滤

使用 **Logs** 页面上的环境选择器可一次查看一个阶段，
包括未带环境记录的 Trace。在 SDK 中，使用
`filter_string='environment = "production"'` 过滤搜索。

### 逐阶段提升

将新的提示词版本部署到 `staging`，检查它的 Trace 和
实验，然后将其部署到 `production`，如[提升版本](#提升版本)所述。

> **注意**
>
> 环境没有独立的权限：任何能在工作区中编辑提示词的人都能
> 将版本部署到任何环境，任何能看到项目的人都能看到每个阶段的 Trace。
> 如果生产数据需要比开发数据更少的人可见，或必须存放在
> 不同区域，请为生产环境使用单独的工作区。

## 后续步骤

* [版本控制](version-control.md)：创建并对比版本。
* [快速开始](getting-started.md)：从智能体代码中获取提示词。
* [记录 Trace](../tracing/advanced/log_traces.md)：记录带环境的 Trace，使用同一份环境列表。