> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Ollie 调试智能体

你的智能体返回了错误答案、忽略了给定的上下文，或耗时是应有时间的两倍。
Trace 就在 Opik 中——但仅靠追踪并不能告诉你*为什么*会发生，也不能告诉你
如何修复。这正是 [Ollie](../ollie.md) 的用武之地。

## Ollie 能访问什么

Ollie 不只是一个聊天机器人——它具备可作用于你的工作区和代码的工具。

* **读取和分析 Trace** —— Ollie 会读取完整 Span 树，包括输入、输出、延迟、token 数量和反馈分数。它可以深入单个 Span、并排比较 Trace，并在项目中搜索模式。
* **搜索你的工作区** —— Trace、线程、数据集、实验和提示词都可查询。Ollie 可以聚合数据、找出异常值，并呈现趋势，否则你需要手动查询才能发现。
* **读取和编辑你的代码** —— 当你用 [`opik connect`](agent_sandbox.md) 连接仓库后，Ollie 可以读取源文件并提出编辑建议。在你审查并逐一批准之前，磁盘上不会有任何改动。
* **运行你的智能体** —— 在 `opik connect` 激活时，Ollie 可以使用失败 Trace 中的输入重新运行智能体，以实时验证修复。新的 Trace 会自动流回 Opik。
* **管理测试套件** —— Ollie 可以把 Trace 作为测试用例添加到测试套件、定义断言、触发评估运行，并汇总通过/失败结果。
* **导航 Opik UI** —— Ollie 可以直接链接到它在对话中引用的 Trace、实验、数据集和提示词。

> **注意**
>
> 代码访问和智能体执行需要 [`opik connect`](agent_sandbox.md) 在
> 你的项目目录中运行。没有它，Ollie 仍可分析 Trace 并搜索工作区，
> 但无法读取源文件或重新运行智能体。

## debug-fix-verify 循环

改进智能体质量最快的方式是形成紧密循环：找到坏 Trace、理解它、修复它，
并确保它保持修复状态。Ollie 端到端处理这一流程。

### 找到失败的 Trace

从 Opik 仪表盘开始。按错误状态、低反馈分数或延迟
尖峰筛选 Trace，找出行为不符合预期的运行。

### 询问 Ollie 出了什么问题

从 Trace 视图打开 Ollie，描述看起来异常的地方。Ollie 会读取完整 Span 树——
每次 LLM 调用、工具调用和检索步骤——并定位根因。

![Ollie 分析 Trace 并定位根因](../../_assets/images/318813792a46-cc6e36d7e4c5c970af552a48767c8d9f24ea0559095b6899fe8f9d3c1c72ca8f.webp)

### 让 Ollie 修复代码

一旦 Ollie 知道 bug 所在，它会通过 `opik connect`
读取相关源文件并提出修改。你会看到 diff 并批准它——没有你的点击就不会发生任何事。

![Ollie 通过 diff 视图提出代码修复](../../_assets/images/037171ee6ef7-2692e7aa086d5961b10c3182c64eb4e1158550828b201e025c059da52dde6f87.webp)

### 用测试套件验证

让 Ollie 把原始 Trace 添加为回归测试用例，然后针对
更新后的智能体运行该套件。你会得到通过/失败摘要，以及一个在该 bug 再次出现时
能捕获它的测试。

![Ollie 运行测试套件并显示通过/失败结果](../../_assets/images/c7b148db29d6-5257da8decefa09cd73ff47ae9fdf21836e406355bc48a972099dbc230ab0417.webp)

每个循环都会让智能体更健壮。随着时间推移，你的测试套件会成为直接
由真实失败构建的全面回归防护。

## 示例提示词

当你用平实的语言描述问题时，Ollie 表现最好。以下是常见
调试场景的提示词：

### 调查失败

* *"为什么最终答案忽略了检索到的上下文？"*
* *"这个 Trace 中哪个 Span 导致了延迟尖峰？"*
* *"工具调用返回了空——出了什么问题？"*

### 比较 Trace

* *"把这个失败的 Trace 与同一查询最近一次成功的 Trace 进行比较"*
* *"找出本周所有工具调用超时的 Trace"*
* *"上一次成功运行与这次失败之间有什么变化？"*

### 构建测试覆盖

* *"把这个 Trace 加入我的 customer-support-qa 套件，断言为：响应必须引用所提供上下文中的具体步骤"*
* *"针对更新后的提示词运行 customer-support-qa 套件"*
* *"为什么这次运行中 5 个条目有 3 个失败？"*

### 了解你的工作区

* *"给我看看最近一次实验的数据集"*
* *"过去一周这个项目中 Trace 的平均延迟是多少？"*
* *"哪些提示词被最多的实验使用？"*

> **提示**
>
> **如果你使用 AI 编码助手构建，推荐这样做。** Ollie 从 Opik
> 仪表盘运行这个循环。要在代码实际所在的编辑器里运行同样的循环，
> 只需一条命令 `opik configure`，它会同时安装 [MCP 服务器](../prompt_engineering/mcp-server.md) 和 Opik 技能。
> 你的助手随后可以搜索 Trace、找到失败的那条、修改代码，并重新运行套件
> 以确认修复。
>
> 一个示例提示词：
>
> *"找出过去一天中智能体忽略所提供上下文的 Trace，分析它们的共同点，
> 修复它，并用我的测试套件验证。"*

## 后续步骤

* [Ollie 概述](../ollie.md) —— Ollie 能力和配置的完整介绍
* [Agent Playground](agent_sandbox.md) —— `opik connect` 如何发现并运行你的智能体
* [评估概述](../evaluation/overview.md) —— 构建 Ollie 为你填充的回归防护网