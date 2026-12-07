> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Agent Playground

Agent Playground 让你在本地机器上运行智能体，同时与 Opik 保持连接。每次智能体执行都会被完整追踪
——你能获得 LLM 调用、延迟、token 用量和完整执行图，全部都能在 Opik UI 中看到。

除了运行智能体，Playground 还允许你编辑智能体从
[提示词库](../prompt_engineering/overview.md)加载的提示词，而无需改动代码。当
你对结果满意后，把这次编辑保存为新的提示词版本，供智能体使用。

## 快速开始

### 将智能体标记为入口点

把智能体的主函数标记为入口点。Opik 会自动识别该函数
签名，并把它注册为可运行的智能体。在入口点内部从提示词库
加载提示词，这样你就能在 Playground 中编辑它们。

**`Python`**

```python title="Python" wordWrap
import threading

import opik

client = opik.Opik()

# Create the prompt in the Prompt Library if it does not exist yet
if client.get_chat_prompt("my-agent-prompt", project_name="my-agent") is None:
    client.create_chat_prompt(
        name="my-agent-prompt",
        messages=[
            {"role": "system", "content": "You are a helpful assistant."},
            {"role": "user", "content": "{{query}}"},
        ],
        project_name="my-agent",
    )

@opik.track(entrypoint=True, project_name="my-agent")
def my_agent(query: str, max_results: int = 5) -> str:
    prompt = client.get_chat_prompt("my-agent-prompt", project_name="my-agent")
    messages = prompt.format(variables={"query": query})
    # Your agent logic here
    return result

if __name__ == "__main__":
    # Keep the process alive so the runner can pick up jobs
    threading.Event().wait()
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik, track } from "opik";

const client = new Opik();

async function createPromptIfMissing() {
  const existing = await client.getChatPrompt({
    name: "my-agent-prompt",
    projectName: "my-agent",
  });
  if (!existing) {
    await client.createChatPrompt({
      name: "my-agent-prompt",
      messages: [
        { role: "system", content: "You are a helpful assistant." },
        { role: "user", content: "{{query}}" },
      ],
      projectName: "my-agent",
    });
  }
}

// Create the prompt in the Prompt Library if it does not exist yet
const promptReady = createPromptIfMissing();

const myAgent = track(
  {
    entrypoint: true,
    name: "my-agent",
    params: [
      { name: "query", type: "string" },
      { name: "maxResults", type: "number" },
    ],
  },
  async (query: string, maxResults: number = 5): Promise<string> => {
    await promptReady;
    const prompt = await client.getChatPrompt({
      name: "my-agent-prompt",
      projectName: "my-agent",
    });
    const messages = prompt!.format({ query });
    // Your agent logic here
    return result;
  }
);
```

参数类型会在 UI 中显示为输入字段。在 Python 中它们从类型提示推断；
在 TypeScript 中，需通过 `params` 选项显式提供。

示例仅在提示词库中不存在该提示词时才创建它。如果你重启
智能体，代码不会替换你从 Playground 保存的提示词版本。

进程必须保持运行，runner 才能领取任务。如果你的智能体并非由
Web 框架（例如 FastAPI、Flask、Express 或 Fastify）提供服务，请像 Python 示例中那样
阻塞主线程。

Playground 会把每个输入作为在 UI 中键入的值发送，因此入口点参数必须
使用简单类型：

* **Python：** `str`、`int`、`float`、`bool`，或上述之一的 `Optional`。带类型的
  集合（如 `list[str]` 或 `dict[str, int]`）会显示文本框，你的函数
  将收到 JSON 文本字符串，请在函数内部解析。裸 `list` 或 `dict`
  行为相同，但还会记录
  [故障排查](#could-not-resolve-type-for-parameters警告)中描述的警告。
* **TypeScript：** `string`、`number` 或 `boolean`。类型为 `object` 的参数会显示
  JSON 字段，你的函数收到的是 JSON 字符串。

Playground 输入无法承载运行时对象，例如 LangChain 链、LLM 客户端或
追踪器。如果某个参数是这些类型，SDK 会记录警告，该参数
收到的是 UI 中的文本，因此智能体使用它时会失败。请在
代码中（模块级或入口点内部）创建这些对象，并让它们不出现在入口点
参数中。若要复用接收此类对象的函数，请添加一个接收
简单输入并调用它的轻量入口点：

**`Python`**

```python title="Python" wordWrap
chain = build_chain()  # created once, at module level

def run_chain(chain, question: str) -> str:
    return chain.invoke({"question": question})

@opik.track(entrypoint=True, project_name="my-agent")
def my_agent(question: str) -> str:
    return run_chain(chain, question)
```

### 启动 Playground

**`Python`**

```bash title="Python" wordWrap
opik endpoint --project my-agent -- python3 my_agent.py
```

**`TypeScript`**

```bash title="TypeScript" wordWrap
opik endpoint --project my-agent -- npx tsx my_agent.ts
```

CLI 会校验入口点是否存在，打开基于浏览器的配对流程，注册
你的智能体，并开始轮询任务。

> **提示**
>
> `opik` CLI 以 Python 包形式分发。使用 `pip install opik` 安装
> ——即使你的智能体用 TypeScript 编写，这一步也是必需的。

### 与智能体对话

连接成功后，Agent Playground 页面会显示 **Connected** 徽标，并在 **Test input** 面板中为
智能体的每个参数显示一个输入字段。填写输入并点击
**Run**（或按 **Shift+Enter**）。智能体在你的机器上本地执行，其
输出会显示在 **Result** 面板中。点击 **View trace** 打开该次运行的完整 Trace。

### 迭代提示词

**Test input** 旁的 **Prompts** 面板会显示项目提示词库中的
每个提示词。编辑提示词的消息，或从提示词名称旁的版本选择器
中选择其他版本。你无需离开 Playground 或修改代码。

编辑不会立即保存：提示词会显示 **Unsaved changes**。再次点击 **Run**，
智能体便会在该次运行中使用编辑后的提示词，因此你能立即看到影响。尝试
不同的措辞并对比多次运行的结果。满意后，点击
**Unsaved changes** 旁的保存图标，把编辑保存为新的提示词版本。之后
在 Playground 中的运行会使用已保存的版本。

> **注意**
>
> SDK 会缓存提示词。如果你的智能体在另一个进程中运行，该进程最长需要
> 一个缓存生命周期才能加载新版本。缓存生命周期默认为 300 秒。
> 设置 `OPIK_PROMPT_CACHE_TTL_SECONDS` 可以修改它。

## Playground 中发生了什么

![Agent Playground 在一次使用未保存提示词编辑的运行后，显示 Test input、Prompts 和 Result 面板](../../_assets/images/3ee1a63da437-1f2899c8ecbf0af6bb78832312fb8773fddd2138fb4691f6532b5d9638ed3eb6.webp)

Playground 中的每次运行都会生成完整 Trace —— 每次 LLM 调用、工具调用和子步骤都会被
捕获为 Span，包含输入、输出、延迟和 token 成本。运行进行中时，
点击 **Result** 面板中的 **View trajectory live** 可以观看 Trace 逐步构建。智能体
打印的输出会发送到运行 `opik endpoint` 的终端。

Playground 通过心跳监控你的 runner，并在其断开连接时自动更新状态。
启用 `--watch` 后，文件变更会被检测到，你的智能体会被
重新注册，而无需重启进程。对于 CI 或编程式场景，使用 `--headless` 可
完全跳过浏览器配对流程。

## 故障排查

### 「No entrypoint found」错误

确保在 Python 中至少有一个函数用 `@opik.track(entrypoint=True)` 装饰，或在
TypeScript 中使用 `track({ entrypoint: true }, fn)`。入口点必须能从
当前工作目录被发现。

### 「Could not resolve type for parameter(s)」警告

一个或多个入口点参数使用了 Playground 无法从 UI 填充的类型。
把它们改为受支持的类型。对于链或 LLM 客户端这类运行时对象，
请在代码中创建该对象并添加一个轻量入口点，如
[将智能体标记为入口点](#将智能体标记为入口点)所示。在 TypeScript 中，
SDK 也会为 `object` 参数记录该警告，这些参数仍可作为 JSON 字段工作。

### 配对超时

浏览器配对会话在 5 分钟后过期。重新运行命令以生成新
会话。确保 Opik 环境变量设置正确。配置细节见
[可观测性快速开始](getting-started.md)。

### Runner 断开连接

Opik 使用心跳监控来检测断开连接。如果 UI 中你的 runner 显示为已断开，
请检查进程是否仍在本地运行，以及网络连接是否
稳定。

## 常见问题

### opik connect 和 opik endpoint 有什么区别？

它们的用途不同：

* **`opik connect`** 启动一个轻量桥接守护进程，让 [Ollie](../ollie.md)
  能够远程访问你的仓库。随后 Ollie 可以读取源文件、提议代码
  更改并重新运行智能体——全部在 Opik UI 中完成。它本身不运行智能体进程。

* **`opik endpoint`** 运行你的智能体进程并将其连接到 Agent Playground。你可以
  从 UI 提交输入，查看带完整 Trace 的结果，并迭代
  [提示词库](../prompt_engineering/overview.md)，而无需修改代码。

你可以同时使用两者：用 `opik endpoint` 在 Playground 中运行和测试智能体，
用 `opik connect` 让 Ollie 检查和编辑你的代码。

## 后续步骤

* [Ollie](../ollie.md) —— 配合 `opik connect` 使用 Ollie 来调试和改进智能体代码
* [使用 Ollie 调试智能体](debug_agents.md) —— debug-fix-verify 工作流
* [可观测性快速开始](getting-started.md) —— 配置你的 Opik 环境