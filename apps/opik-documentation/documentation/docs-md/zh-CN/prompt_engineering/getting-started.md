> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Prompt Library 快速开始

你的智能体依赖会频繁变化的提示词。Prompt Library 让你可以在代码库之外管理它们，
自动为每次变更建立版本，并把实际运行的版本与其 Trace 关联起来。

![显示版本化提示词的 Prompt Library 页面](../../_assets/images/675e64160723-58b75fbabe1f162e05e87ab9041465da51f2f3e0dc2b321179672fcd84dc5a20.webp)

## 将 Prompt Library 接入你的代码

### AI 集成

你可以使用 Opik 技能将现有智能体接入 Prompt Library：

### 安装 Opik 技能

```bash wordWrap
uvx opik mcp configure
```

它会安装 Opik 技能并连接 Opik MCP server。它需要 [`uv`](https://docs.astral.sh/uv/)。

该技能兼容所有编码智能体，包括 Claude Code、Codex、Cursor、OpenCode 等。

### 运行集成

技能安装完成后，你可以使用以下提示词与 Opik 集成：

```
Version my prompts in Opik using the /opik-instrument command.
```

### 手动集成

这分为两部分：你**创建**一个提示词，然后在运行时从
智能体内部**获取**它。

### 第 1 步 — 定义并推送你的第一个提示词

将提示词推送到 Opik。你只需执行一次（或在你想从代码中创建新版本时
执行）。

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

client.create_prompt(
    name="system_prompt",
    prompt="You are a helpful assistant specializing in {{domain}}.",
    project_name="my-agent",
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

await client.createPrompt({
  name: "system_prompt",
  prompt: "You are a helpful assistant specializing in {{domain}}.",
  projectName: "my-agent",
});
```

> **提示**
>
> 提示词以**项目为范围**。请始终传入 `project_name` / `projectName`，这样两个智能体才能各自独立地使用相同的提示词名称。

### 第 2 步 — 在运行时获取提示词

在智能体中使用 `get_prompt` / `getPrompt` 获取你想要的版本，并用
运行时值渲染它。

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

@opik.track(project_name="my-agent")
def run_agent(user_input: str):
    prompt = client.get_prompt(
        name="system_prompt",
        project_name="my-agent",
    )

    system_prompt = prompt.format(domain="customer support")

    response = call_llm(
        model="gpt-4o-mini",
        system_prompt=system_prompt,
        user_input=user_input,
    )
    return response
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik, track } from "opik";

const client = new Opik();

const runAgent = track(
  { name: "run_agent", projectName: "my-agent" },
  async (userInput: string) => {
    const prompt = await client.getPrompt({
      name: "system_prompt",
      projectName: "my-agent",
    });

    const systemPrompt = prompt?.format({ domain: "customer support" });

    const response = await callLlm({
      model: "gpt-4o-mini",
      systemPrompt,
      userInput,
    });
    return response;
  },
);
```

> **提示**
>
> 在受跟踪的函数内部（Python 的 `@opik.track`、TypeScript 的 `track()`）调用
> `get_prompt` / `getPrompt`，可让 Opik 自动将该提示词版本关联到 Trace。

## 选择版本

传入 `version` 或 `environment` 来控制返回哪个版本：

* **省略 `version`**（默认）：最近创建的版本。当你希望智能体自动获取新的提示词编辑时，这很有用。
* **`"v3"`**（或任何 `v<N>` 名称）：指定版本。当你希望提示词保持不变、不受更新的编辑影响时很有用，例如复现过去的运行或对比版本。
* **`environment="production"`**：部署到该环境的版本。在生产代码中很有用：你可以从 Opik UI 中选择智能体提供哪个版本，而无需修改代码。参见[环境](environments.md)。

**`Python`**

```python title="Python" wordWrap
# Fetch a specific version
v3 = client.get_prompt(name="system_prompt", version="v3", project_name="my-agent")

# Fetch the most recent version (omit `version`)
latest = client.get_prompt(name="system_prompt", project_name="my-agent")

# Fetch the version deployed to production
prod = client.get_prompt(name="system_prompt", environment="production", project_name="my-agent")
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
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

// Fetch the version deployed to production
const prod = await client.getPrompt({
  name: "system_prompt",
  environment: "production",
  projectName: "my-agent",
});
```

## 聊天提示词

对于包含 system、user 和 assistant 角色的多轮智能体，请使用 `create_chat_prompt` /
`createChatPrompt` 以及对应的 `get_chat_prompt` / `getChatPrompt`。更深入的对比、
多模态内容和模板引擎，参见
[文本与聊天提示词](prompt-types.md)。

**`Python`**

```python title="Python" wordWrap
client.create_chat_prompt(
    name="support_assistant",
    messages=[
        {"role": "system", "content": "You are a helpful support agent for {{company}}."},
        {"role": "user", "content": "{{user_query}}"},
    ],
    project_name="my-agent",
)

chat_prompt = client.get_chat_prompt(
    name="support_assistant",
    version="v3",
    project_name="my-agent",
)

messages = chat_prompt.format(
    variables={"company": "Acme", "user_query": "How do I reset my password?"},
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
await client.createChatPrompt({
  name: "support_assistant",
  messages: [
    { role: "system", content: "You are a helpful support agent for {{company}}." },
    { role: "user", content: "{{user_query}}" },
  ],
  projectName: "my-agent",
});

const chatPrompt = await client.getChatPrompt({
  name: "support_assistant",
  version: "v3",
  projectName: "my-agent",
});

const messages = chatPrompt?.format({
  company: "Acme",
  user_query: "How do I reset my password?",
});
```

> **提示**
>
> **如果你使用 AI 编码助手，推荐这样做。** 一条命令 —— `opik configure` ——
> 即可同时安装 [MCP server](mcp-server.md) 和 Opik 技能，随后你的助手便能在编辑提示词时
> 在此处为其建立版本，并衡量变更是否真的有帮助，而不是靠肉眼判断。
>
> 示例提示词：
>
> *"Rewrite this system prompt to cut hallucinations, save each attempt to the Opik prompt library,
> and evaluate every version against my dataset so we can see which one wins."*