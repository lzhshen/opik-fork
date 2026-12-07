> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Ollie

借助 **Ollie** 与 `opik connect`，Opik 成为你真正修复问题的地方。Opik 不再只是用来观察智能体行为的工具。你可以针对任意 Trace 提问，让 Ollie 阅读你的代码、编辑文件、重新运行智能体，并用测试套件验证修复结果——全程无需离开浏览器。

![](../_assets/images/e8428d855197-1d4a44055acb6ac2a29483a6c04a5cbee1cf77c43f6e01928e55796d1c9e0b98.webp)

## 认识 Ollie

Ollie 是内置于 Opik 的对话式 AI 助手。它伴随你记录的每一条 Trace、数据集、实验和提示词——当你用 `opik connect` 将本地项目与 Opik 配对后，Ollie 还能读取你的源文件、运行你的智能体并提出代码修改建议。一个助手，完整上下文：一边是你的数据，一边是你的代码。

## Ollie 能做什么

### 调查任意 Trace

Ollie 读取完整的 Span 树，定位根本原因，并将失败的运行与成功的运行进行对比。问它*“为什么最终答案忽略了上下文？”*，你会得到有依据的答案，而不是猜测。

### 连接你的代码

用 `opik connect` 将本地项目配对后，Ollie 便能读取你的源文件、提出修改建议（需经你批准），并在应用修改的情况下重新运行你的智能体。

### 闭环验证

每一次修复都会转化为一个测试。Ollie 可以将失败的 Trace 加入测试套件，然后针对更新后的智能体运行该套件，以确认回归问题已消失。

### 贯穿整个工作区

Trace、线程、数据集、实验、提示词——Ollie 在一次对话中即可查询全部内容。无需切换标签页，无需手动拼接。

## 从调试到改进

真正的工作流——也是 Ollie 存在的理由——是从*“看起来有问题”*到*“已修复且不会再回归”*的完整闭环。以下是它在 Opik 中的呈现方式：

### 发现失败的 Trace

从每次调试的起点开始：一条看起来有问题的 Trace。按错误状态、低反馈分数或延迟突增进行筛选。

### 询问 Ollie 出了什么问题

从 Trace 视图打开 Ollie。描述异常之处——*“模型忽略了检索到的上下文”*、*“工具调用返回为空”*——Ollie 会遍历 Span 树查找原因。

![](../_assets/images/318813792a46-cc6e36d7e4c5c970af552a48767c8d9f24ea0559095b6899fe8f9d3c1c72ca8f.webp)

### 让 Ollie 阅读你的代码

一旦 Ollie 定位到 bug 所在位置，它会请求读取相关源文件。在你机器上运行 `opik connect` 后，它便能安全访问项目中的文件——并向你展示它正在查看的确切内容。

### 批准修复

Ollie 提出修改建议。你查看 diff、批准后，文件便会在你的机器上更新。没有你的点击，什么都不会发生。

![](../_assets/images/037171ee6ef7-2692e7aa086d5961b10c3182c64eb4e1158550828b201e025c059da52dde6f87.webp)

### 从 Opik 重新运行智能体

在本地应用修复后，Ollie 通过 `opik connect` 使用原始失败 Trace 的相同输入重新运行你的智能体。新的 Trace 会实时回流到 Opik。

### 用测试套件验证

让 Ollie 将原始 Trace 作为回归用例加入测试套件，然后针对更新后的智能体运行该套件。你会得到通过/失败汇总——以及一个能在 bug 复发时捕获它的测试。

![](../_assets/images/c7b148db29d6-5257da8decefa09cd73ff47ae9fdf21836e406355bc48a972099dbc230ab0417.webp)

## 开始使用 Ollie

### 在智能体目录中运行 `opik connect`

在智能体项目的根目录下运行：

```bash wordWrap
opik connect --project <project-name>
```

就这样。`opik connect` 会将你的本地项目与 Opik 配对，其余事情交给 Ollie——发现入口点、运行智能体并提出代码修改建议。

### 与 Ollie 对话

在 Opik UI 的任意位置打开 Ollie 开始提问。Trace、代码、重新运行、评估——从这里开始，一切都在同一次对话中完成。

> **提示**
>
> `opik connect` 为可选启用，且作用域仅限于启动它的那次会话。Ollie
> 只能读取和编辑你所连接项目中的文件，并且每次写操作都需要你明确批准。

## 后续步骤

[使用 Ollie 调试智能体](observability/debug_agents.md)

调试-修复-验证闭环的实战指南，包含示例提示词。

[智能体 Playground](observability/agent_sandbox.md)

关于 `opik connect` 的一切——它如何发现并运行你的智能体。

[测试套件](evaluation/overview.md)

构建 Ollie 将为你填充的回归防护网。

[MCP 服务器](prompt_engineering/mcp-server.md)

在你自己的编辑器中实现同样的闭环：将 AI 编码助手连接到 Opik。