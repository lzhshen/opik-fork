> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录智能体图

智能体图是可视化智能体流程的好方法，也能简化调试。

![](../../../_assets/images/da3bbf05ed43-fe85b7f2855f7e02aa74fdccae736d557b71806abc45560e8b9dcffcf9c478b7.webp)

Opik 支持为以下框架记录智能体图：

1. LangGraph
2. Google Agent Development Kit（ADK）
3. 手动跟踪

## LangGraph

你可以通过在
[OpikTracer](https://www.comet.com/docs/opik/python-sdk-reference/integrations/langchain/OpikTracer.html) 回调中指定 `graph` 参数来记录智能体执行图：

```python wordWrap
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer(graph=app.get_graph(xray=True))
```

Opik 会在 Opik 仪表盘中记录智能体图定义，你可以点击 Trace 侧边栏中的 `Show Agent Graph` 来查看。

## Google Agent Development Kit（ADK）

对于 Google ADK，Opik 会自动生成智能体工作流的可视化表示，无需任何额外配置。只需按照 [ADK 集成配置指南](../../integrations/adk.md#配置-google-adk)集成 Opik 的 OpikTracer 回调，你的智能体图就会被自动捕获并可视化。

图中会自动显示：

* 智能体层级与关系
* 顺序执行流程
* 并行处理分支
* 工具连接与依赖
* 循环结构与迭代

例如，一个基础的天气与时间智能体会显示其包含所有智能体步骤、LLM 调用和工具调用的执行流程：

![](../../../_assets/images/82894a0cf877-b60f4a7e77a1d76194a3f93513c0b1f75a62e2bb110665a19a22c7e0582ee770.webp)

对于更复杂的多智能体架构，自动图可视化会更有价值，可以清晰呈现嵌套的智能体层级和复杂的执行模式。

## 手动跟踪

你也可以手动记录智能体图定义，方法是把智能体图定义以 mermaid 图定义的形式记录到 Trace 的 metadata 中：

```python wordWrap
import opik
from opik import opik_context

@opik.track
def chat_agent(input: str):
  # Update the current trace with the agent graph definition
  opik_context.update_current_trace(
    metadata={
      "_opik_graph_definition": {
        "format": "mermaid",
            "data": "graph TD; U[User]-->A[Agent]; A-->L[LLM]; L-->A; A-->R[Answer];"
      }
    }
  )
  return "Hello, how can I help you today?"

chat_agent("Hi there!")
```

Opik 会在 Opik 仪表盘中记录智能体图定义，你可以点击 Trace 侧边栏中的 `Show Agent Graph` 来查看。

## 后续步骤

不妨查看：

* [Opik 的 50+ 集成](../../integrations/overview.md)
* [记录 Trace](log_traces.md)
* [评估智能体](../../evaluation/evaluate_agents.md)