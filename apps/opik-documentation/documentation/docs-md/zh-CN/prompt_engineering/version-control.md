> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 版本控制

对提示词库中提示词的每次修改都会创建一个新的不可变版本，按
`v1`、`v2`、`v3`、…… 顺序编号。版本一旦创建便无法修改 —— 你始终拥有
完整的审计记录。

你可以从 Opik UI 或通过 SDK 用代码创建新版本。

## 创建新版本

### Opik UI

要从 Opik 平台创建新版本：

1. 前往项目的 **Prompt Library**
2. 打开要编辑的提示词
3. 点击 **Edit** 并更新模板
4. 点击 **Create new version**

新版本立即可用。

### Python SDK

用相同的 `name` 和更新后的模板再次调用 `create_prompt`（或 `create_chat_prompt`）
—— SDK 会自动创建下一个顺序版本：

```python wordWrap
import opik

client = opik.Opik()

# v1
client.create_prompt(
    name="system_prompt",
    prompt="You are a helpful assistant.",
    project_name="my-agent",
)

# v2
client.create_prompt(
    name="system_prompt",
    prompt="You are a coding assistant specializing in {{language}}.",
    project_name="my-agent",
)
```

如果模板与最新版本完全相同，则不会创建新版本。

### TypeScript SDK

用相同的 `name` 和更新后的模板再次调用 `createPrompt`（或 `createChatPrompt`）
—— SDK 会自动创建下一个顺序版本：

```ts wordWrap
import { Opik } from "opik";

const client = new Opik();

// v1
await client.createPrompt({
  name: "system_prompt",
  prompt: "You are a helpful assistant.",
  projectName: "my-agent",
});

// v2
await client.createPrompt({
  name: "system_prompt",
  prompt: "You are a coding assistant specializing in {{language}}.",
  projectName: "my-agent",
});
```

如果模板与最新版本完全相同，则不会创建新版本。

> **提示**
>
> 新版本不会改变你的环境。如果你的智能体按环境获取提示词，请在就绪后把新版本
> 部署到该环境。请参阅[环境](environments.md)。

## 获取指定版本

传入 `version` 参数以获取指定版本，或省略它以获取最新版本：

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

# Fetch a specific version
v3 = client.get_prompt(name="system_prompt", version="v3", project_name="my-agent")

# Fetch the most recent version (omit `version`)
latest = client.get_prompt(name="system_prompt", project_name="my-agent")
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

// Fetch a specific version
const v3 = await client.getPrompt({
  name: "system_prompt",
  version: "v3",
  projectName: "my-agent",
});

// Fetch the most recent version (omit `version`)
const latest = await client.getPrompt({
  name: "system_prompt",
  projectName: "my-agent",
});
```

## 比较版本

你可以在 Opik UI 中并排比较任意两个版本，以准确查看变更内容。这在
将智能体指向新版本之前审阅变更时很有用。

![版本比较视图，展示两个版本之间提示词变更的差异](../../_assets/images/675e64160723-58b75fbabe1f162e05e87ab9041465da51f2f3e0dc2b321179672fcd84dc5a20.webp)