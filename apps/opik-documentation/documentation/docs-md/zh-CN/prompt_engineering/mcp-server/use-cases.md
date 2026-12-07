> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用场景

在助手[完成连接](../mcp-server.md)之后，以下这些是你值得向它提出的请求。按原文照抄任意提示词即可——你的助手会自行判断需要哪些工具和技能，并在缺失信息时向你询问。

> **提示**
>
> 从 **Instrument this project** 开始。它会跑通整个闭环——编写代码、运行代码、回读 Trace——所以只要它成功了，就说明一切已正确接好。

**快速跳转：**
[设置追踪](#设置追踪) ·
[调试 Trace](#调试特定-trace) ·
[查找你的数据](#查找你关注的数据) ·
[审阅项目](#审阅项目) ·
[分析实验](#分析实验结果) ·
[构建评估](#构建评估流水线) ·
[审阅与打分](#审阅与打分)

## 设置追踪

你的助手会识别语言与框架，添加装饰器或集成，配置好参数，然后运行应用并回读 Trace，以证明追踪已经生效。

**`Instrument this project, end to end`**

```text title="Instrument this project, end to end" wordWrap
Add Opik tracing to this project, then run it and show me the trace you created.
```

**`Trace one entry point`**

```text title="Trace one entry point" wordWrap
Add Opik tracing to the request handler in this file and mark it as the entry point.
```

**`Fix tracing that isn't working`**

```text title="Fix tracing that isn't working" wordWrap
My traces aren't showing up in Opik. Work out why and fix it.
```

## 调试特定 Trace

你的助手会读取完整的 Span 树、工具调用、错误和反馈分数，因此你无需再把截图粘贴到对话中。把 Opik UI 中的 Trace URL 交给它，或者让它自己找到这条 Trace。

**`Why did it fail?`**

```text title="Why did it fail?" wordWrap
Why did this trace fail? <paste the trace URL>
```

**`Health check`**

```text title="Health check" wordWrap
Is this trace healthy? Flag anything that looks wrong even if it didn't error.
```

**`Inspect the tool calls`**

```text title="Inspect the tool calls" wordWrap
Analyze the tool calls in this trace and identify if there are any issues.
```

**`Make it faster or cheaper`**

```text title="Make it faster or cheaper" wordWrap
How would you optimize this trace? Show me where the time and tokens go.
```

**`Fix it and prove it`**

```text title="Fix it and prove it" wordWrap
Fix the bug you just found, re-run the same input, and show me the new trace.
```

## 查找你关注的数据

你的助手可以按内容、状态、时长、token 用量、反馈分数或时间窗口来搜索和筛选 Trace、Span 与线程——因此它能一次性回答这些问题，而无需你在 UI 中逐页点击。

**`Search by content`**

```text title="Search by content" wordWrap
Find all the traces with inputs about refunds and summarise what users were asking.
```

**`Cluster what users ask`**

```text title="Cluster what users ask" wordWrap
What are the topics my users ask about the most? Group the last week of traces
by topic and rank them.
```

**`Find the outliers`**

```text title="Find the outliers" wordWrap
Show me the ten slowest traces this week, and the ten that used the most tokens.
```

**`Conversations that went wrong`**

```text title="Conversations that went wrong" wordWrap
Find threads where the user had to repeat themselves, and show me what went wrong.
```

## 审阅项目

请助手审视整个项目，而不只是单条 Trace——这在周一早晨、发版之前，或面对不是自己编写的代码库时尤其有用。

**`Anything worth attention?`**

```text title="Anything worth attention?" wordWrap
Analyze my traces and threads from the last 2 weeks. Are there items worth
attention? Is there anything we can improve?
```

**`Status report`**

```text title="Status report" wordWrap
Prepare a status report for project X with ranked action items.
```

**`Find and fix`**

```text title="Find and fix" wordWrap
Check my last traces, identify the issues, and fix them if you can.
```

> **注意**
>
> 如果你启用了 [Diagnostics](../../observability/diagnostics.md)，你的助手还可以直接处理其问题队列——*"show me the open Diagnostics issues and fix the one hitting the most traces"*。如果尚未启用，可以让你的助手为某个项目开启它，并运行第一次扫描。本页其余内容在未启用时同样可用。

## 分析实验结果

如果你已经在运行评估，你的助手可以读取结果并据此行动，而不是由你读表格再转述内容。

**`Read the results`**

```text title="Read the results" wordWrap
Analyze the results of my latest experiment. What didn't work well?
```

**`Catch regressions`**

```text title="Catch regressions" wordWrap
Are there any regressions compared with the previous experiment?
```

**`Ask for a fix`**

```text title="Ask for a fix" wordWrap
Tell me how to improve the score. Then implement it and run the evaluation again.
```

**`Hand it the whole loop`**

```text title="Hand it the whole loop" wordWrap
Implement the feature and run the evaluation. Fix any regressions. Iterate until
the evaluation passes.
```

## 构建评估流水线

真实 Trace 比凭空构造的用例更适合做测试用例，因为它们是你的应用实际收到的输入。

**`Start a suite`**

```text title="Start a suite" wordWrap
Create an Opik test suite for my agent, then run it and show me the scores.
```

**`Build it from what went wrong`**

```text title="Build it from what went wrong" wordWrap
Get the traces that didn't perform well — bad feedback scores or failing — and
create a test suite from them.
```

**`Cover a bug you just fixed`**

```text title="Cover a bug you just fixed" wordWrap
Add the trace that reproduced this bug to my test suite as a new case, then re-run
the suite.
```

**`Compare two prompt versions`**

```text title="Compare two prompt versions" wordWrap
Save the prompt in this file as a new version in Opik, run the suite against both
versions, and tell me which one wins.
```

## 审阅与打分

**`Score what you found`**

```text title="Score what you found" wordWrap
Score the three worst traces 0.2 with the reason you just gave me.
```

**`Leave notes for the team`**

```text title="Leave notes for the team" wordWrap
Add a comment to each of those traces explaining what to look at.
```

## 一次会话的样子

一个典型的排查闭环，使用 Claude Code：

> **你：** 为什么实验 "gpt-4o-rerank-v3" 在事实性上退化了？
>
> **Claude：** *（读取失败的 Trace）* 有三条 Trace 失败，因为重排器丢弃了系统消息。其余 12 条 Trace 分数都在 0.8 以上……
>
> **你：** 把最差的三条 Trace 打分为 0.2，理由写 "dropped system message"。
>
> **Claude：** *（写入分数）* 完成——已在 Trace `<id-1>`、`<id-2>`、`<id-3>` 上记录三个分数。

此后，你每次改动，助手都可以用真实 Trace 核对自己的工作。