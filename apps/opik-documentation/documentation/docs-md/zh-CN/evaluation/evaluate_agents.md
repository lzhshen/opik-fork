> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估智能体的最佳实践

> **注意**
>
> 在 Opik 2.0 中，数据集与实验均以项目为范围。创建数据集和运行实验时请务必指定 `project_name`，以确保它们关联到正确的项目。

构建 AI 智能体不只是让它们能跑起来：而是要让它可靠、智能、可扩展。

当智能体进行推理、行动并与真实用户交互时，把它当作黑盒是不够的。

要交付生产级智能体，团队需要一条从开发到部署的清晰路径，其基础是**可观测性、测试与优化**。

本指南将带你走完智能体的生命周期，并展示 Opik 在每个阶段如何提供帮助。

## 1. 从可观测性开始

智能体开发的第一步是让它的行为透明可见。从第一天起，你就应当为智能体接入 Trace 日志——捕获输入、中间步骤、工具调用、输出与错误。

只需**两行代码**，你就能获得对其思考与行动方式的完整可见性。使用 Opik，你可以检查每一个步骤、理解发生了什么，并快速调试问题。

![为 AI 智能体添加追踪能力](../../_assets/images/06a076e75de9-6fe56a1494dae10486f9a67a1478d8de7fb0392852a73b7e913f4770eae4adc4.webp)

> **提示**
>
> 本指南使用一个基于 LangGraph 构建的 Python 智能体来演示追踪与评估。如果你使用的是 OpenAI Agents、CrewAI、Haystack 或 LlamaIndex 等其他
> 框架，可以查阅[集成概览](../integrations/overview.md)，了解如何在你的环境中开始追踪。

记录下第一批 Trace 后，Opik 会立即为你提供有价值的洞察，不仅关于智能体做了什么，还关于它表现如何。你可以浏览详细的 Trace 数据，查看智能体生成了多少 Trace 与 Span，跟踪 token 用量，并监控各次运行的响应延迟。

![展示 AI 智能体 Trace 数据、Span 与 token 用量的仪表盘](../../_assets/images/1318887c239a-0a8ee5c720cb6047852a5bbbf61ebbe8cd51ab3d6ca8d1d677242e294e64e888.webp)

对于与终端用户的每一次交互，你还可以了解智能体如何规划、如何选择工具，或如何基于用户输入、智能体图（agent graph）等信息构造答案。

![单个智能体 Trace 的详细可视化，包含步骤与工具交互](../../_assets/images/793c48b04543-668f263c92e664e734d98601ad2faf52d74ffe69b131a8aefaf2940625ddbd89.webp)

在开发阶段，获取所有这些信息对于调试、理解哪些行为符合预期、哪些不符合预期至关重要。

**错误检测**

能够立即访问所有返回错误的 Trace 同样至关重要，而 Opik 让这件事变得极其简单：

![多个智能体 Trace 的列表视图，并高亮显示错误检测结果](../../_assets/images/254f49788b9d-b914fea9c430c044a506f6235d625bd18f935dc41aa69ed4e27ada294215b5fc.webp)

对于捕获到的每一个错误与异常，你都能获得修复问题所需的全部细节：

![展开的错误报告，显示智能体失败的原因与上下文](../../_assets/images/4d528b66ddbd-2650b6e599a5850aca0e4b5e65c7e9c41bee42161f909f2ef5937d60effc938b.webp)

## 2. 评估智能体的端到端行为

一旦你对智能体的交互、记忆与工具使用有了完整可见性，并确认一切在技术层面运行正常，下一步合乎逻辑的做法就是开始检查响应的质量以及智能体所采取的行动。

**人类反馈**

最快、最简单的方式是提供人工反馈。每条 Trace 与每个 Span 都可以由人工（很可能就是你！）评为「正确」或「不正确」，这将为理解响应质量提供一个基线。

你可以在 Opik 中为每条 Trace 的分数提供人工反馈和评论，完成后即可将所有结果存入数据集，用于智能体后续的优化迭代。

![智能体 Trace 的人类反馈界面，包含分数与评论](../../_assets/images/61fb66446307-255bf67910dccf3d24270fb1d6b79b402548e9ff20a07dfb3bcf71bbddf8f7d9.webp)

**在线评估**

将答案简单标记为「正确」或「不正确」是有用的第一步，但通常远远不够。随着智能体愈发复杂，你会希望衡量它在更多细微维度上的表现。

这时在线评估就变得至关重要。

使用 Opik，你可以借助多种指标自动为 Trace 打分，例如答案相关性、幻觉检测、智能体审核、用户审核，甚至针对特定用例定制的自定义标准。这些评估会持续运行，无需人工审核即可为你提供关于智能体质量的结构化反馈。

> **提示**
>
> 想深入了解？请查阅[指标文档](metrics/overview.md)，探索 Opik 开箱即用的全部启发式指标与 LLM 作为评审的评估。

## 3. 评估智能体的各个步骤

在构建复杂智能体时，只评估最终输出是不够的。智能体会通过**一系列动作**进行推理——选择工具、调用函数、检索记忆并生成中间消息。

这些**步骤**中的每一个都可能在最终答案暴露问题之前很久就引入错误。

因此，**独立评估智能体的各个步骤**是一项核心最佳实践。

如果不做步骤级评估，你可能只会在失败影响最终用户响应之后才察觉问题，而且不知道究竟哪里出了错。
借助步骤评估，你可以在问题发生时及时发现，并准确定位智能体推理或架构中需要修复的部分。

### **应该评估哪些步骤？**

取决于你的智能体架构，你可能需要为以下内容打分：

| 步骤类型                 | 评估问题示例                                                      |
| ------------------------- | --------------------------------------------------------------------------------- |
| **工具调用**            | 智能体是否为任务选择了正确的工具？是否提供了正确的参数？ |
| **记忆检索**     | 检索到的记忆是否与查询相关？                                   |
| **计划**                 | 智能体是否生成了连贯、可执行的计划？                               |
| **中间消息** | 内部推理是否合乎逻辑且前后一致？                                 |

对于上述每一步，你都可以使用 Opik 的某个预定义指标，或创建适配自身需求的自定义指标。

## 4. 示例：使用 Opik 评估工具选择质量

在构建使用工具（如网络搜索、计算器、API……）的智能体时，了解**智能体选择和使用这些工具的水平**至关重要。

它们是否选中了正确的工具？是否正确地使用了工具？是否在浪费时间或犯错？

在 Opik 中衡量这一点最简单的方式是运行一次**自定义评估实验**。

### **我们将做什么**

本示例中，我们将使用 Opik SDK 创建一个**运行实验的脚本**，用于**衡量智能体选择工具的水平**。

运行实验时，Opik 将会：

* 在示例数据集中的每一项上执行智能体。
* 使用自定义指标评估每一次智能体交互。
* 将结果（分数与推理过程）记录到可浏览的仪表盘中。

这将为你提供智能体工具选择行为究竟有多好（或多差）的**清晰、数据驱动的视图**。

### **我们需要什么**

对于我们要运行的每一个实验，最需要创建的关键要素如下：

### 数据集

一组示例用户查询及期望的正确工具用法。

### 指标

一种自动判断智能体行为是否正确的方式（我们将创建一个自定义指标）。

### 评估任务

一个函数，告知 Opik 如何在每个数据集条目上运行你的智能体。

### 完整示例：工具选择评估脚本

完整示例如下：

```python wordWrap

import os
from opik import Opik
from opik.evaluation import evaluate
from agent import agent_executor
from langchain_core.messages import HumanMessage
from experiments.tool_selection_metric import ToolSelectionQuality

os.environ["OPIK_API_KEY"] = "YOUR_API_KEY"
os.environ["OPIK_WORKSPACE"] = "YOUR_WORKSPACE"

client = Opik()

# This is the dataset with the examples of good tool selection
dataset = client.get_dataset(name="Your_Dataset")

"""
Note: if you don't have a dataset yet, you can easily create it this way:
dataset = client.get_or_create_dataset(name="My_Dataset", project_name="my-project")

# Define the items
items = [
    {
        "input": "Find information about adding numbers.",
        "expected_output": "tavily_search_results_json"
    },
    {
        "input": "Multiply 7×6",
        "expected_output": "simple_math_tool"
    }
    [...]
]

# Insert the dataset items
dataset.insert(items)
"""

# This function defines how each item in the dataset will be evaluated.
# For each dataset item:
# - It sends the `input` as a message to the agent (`agent_executor`).
# - It captures the agent's actual tool calls from its outputs.
# - It packages the original input, the agent's outputs, the detected tool calls, and the expected tool calls.
# This structured output is what the evaluation platform will use to compare expected vs actual behavior using the custom metric(s) you define.

def evaluation_task(dataset_item):
    try:
        user_message_content = dataset_item["input"]
        expected_tool = dataset_item["expected_output"]

        # This is where you call your agent with the input message and get the real execution results.
        result = agent_executor.invoke({"messages": [HumanMessage(content=user_message_content)]})

        tool_calls = []

        # Here we extract the tool calls the agent actually made.
        # We loop through the agent's messages, check tool calls,
        # and for each tool call, we capture its metadata.
        for msg in result.get("messages", []):
            if hasattr(msg, "tool_calls") and msg.tool_calls:
                for tool_call in msg.tool_calls:
                    tool_calls.append({
                        "function_name": tool_call.get("name"),
                        "function_parameters": tool_call.get("args", {})
                    })

        return {
            "input": user_message_content,
            "output": result,
            "tool_calls": tool_calls,
            "expected_tool_calls": [{"function_name": expected_tool, "function_parameters": {}}]
        }

    except Exception as e:
        return {
            "input": dataset_item.get("input", {}),
            "output": "Error processing input.",
            "tool_calls": [],
            "expected_tool_calls": [{"function_name": "unknown", "function_parameters": {}}],
            "error": str(e)
        }

# This is the custom metric we have defined
metrics = [ToolSelectionQuality()]

# This function runs the full evaluation process.
# It loops over each dataset item and applies the `evaluation_task` function to generate outputs.
# It then applies the custom `ToolSelectionQuality` metric (or any provided metrics) to score each result.
# It logs the evaluation results to Opik under the specified experiment name ("AgentToolSelectionExperiment").
# This allows tracking, comparing, and analyzing your agent's tool selection quality over time in Opik.

eval_results = evaluate(
  experiment_name="AgentToolSelectionExperiment",
  dataset=dataset,
  task=evaluation_task,
  scoring_metrics=metrics,
  project_name="my-project"
)

```

自定义的工具选择指标如下：

```python wordWrap
from opik.evaluation.metrics import base_metric, score_result

class ToolSelectionQuality(base_metric.BaseMetric):
    def __init__(self, name: str = "tool_selection_quality"):
        self.name = name

    def score(self, tool_calls, expected_tool_calls, **kwargs):
        try:
            actual_tool = tool_calls[0]["function_name"]
            expected_tool = expected_tool_calls[0]["function_name"]

            if actual_tool == expected_tool:
                return score_result.ScoreResult(
                    name=self.name,
                    value=1,
                    reason=f"Correct tool selected: {actual_tool}"
                )
            else:
                return score_result.ScoreResult(
                    name=self.name,
                    value=0,
                    reason=f"Wrong tool. Expected {expected_tool}, got {actual_tool}"
                )
        except Exception as e:
            return score_result.ScoreResult(
                name=self.name,
                value=0,
                reason=f"Scoring error: {e}"
            )
```

运行该脚本后：

* 你会在 Opik 中看到**一个新的实验**。
* 每个条目都会有一个**工具选择分数**以及一个**原因**，解释它为何正确或错误。
* 随后你可以**分析结果**、**筛选出错误**，并为你的智能体**构建更好的训练数据**。

在改进智能体行为时，这种方法是**从凭直觉转向确凿证据**的可扩展方式。

![Opik 中的实验仪表盘](../../_assets/images/0f60faf0de52-dda2b388a7deca1e1b3b5473ffdc659df31298eda6215ffb49ee63cdcaa7c05b.webp)

### 接下来做什么？迭代、改进并比较

运行一次实验会为你提供一个**基线**：对智能体工具选择行为好（或差）程度的首次测量。

但真正的力量在于**利用这些结果改进智能体**，然后**重新运行实验**来衡量进展。

你可以这样使用这一工作流：

### 运行初始评估实验

查看智能体在哪些地方出现了工具选择错误。

### 在 Opik 中分析结果

查看最常见的错误，并阅读低分背后的推理。

### 对你的智能体做出改进

更新**系统提示词**以改进指令，优化**工具描述**，并
调整**工具名称或输入格式**使其更直观。

### 重新运行评估实验

使用同一数据集衡量你的改动对工具选择质量的影响。

### 比较结果

查看分数的提升，发现错误数量的下降，并识别新的模式或回归。

![在 Opik 中比较不同实验的结果](../../_assets/images/d18087f363d2-7d20f64d60d96bb1c9e464f8ab45d66ec4234dcf2d291164320c312c731d1206.webp)

### 重复该循环，直到达到质量要求

按需迭代任意次数，直到智能体达到你期望的性能水平。

而这只是一个模块！接下来你可以转向智能体的下一个组件

**你可以用如下指标评估各个模块：**

* **路由器（Router）**：工具选择与参数提取
* **工具（Tools）**：输出准确性、幻觉
* **规划器（Planner）**：计划长度、有效性、充分性
* **路径（Paths）**：循环、冗余步骤
* **反思（Reflection）**：输出质量、重试逻辑

## 5. 收官：下一步走向

构建出色的智能体是一段旅程，它不会止步于让智能体「跑起来」。
它关乎打造你可以信任、理解并持续改进的智能体。

在本指南中，你学会了如何让智能体行为可观测、如何评估输出与推理步骤，以及如何设计能带来真实、可衡量改进的实验。

但这只是开始。

接下来，你可能会想：

* 使用 **[Prompt Optimization](../development/optimization-runs/overview.md)** 优化提示词，以驱动更好的智能体行为。
* 使用 **[Production Monitoring](../tracing/dashboards/production_monitoring.md)** 在生产环境中监控智能体，实时捕获回归、错误与漂移。
* 添加 **[Guardrails](../guardrails/guardrails.md)** 以实现安全、内容安全与敏感数据泄漏防护，确保智能体即使在动态环境中也能负责任地行动。
* 把整个闭环交给你的 AI 编程助手，借助 **[MCP 服务器](../prompt_engineering/mcp-server.md)** ——它可以读取 Trace、修改代码，并在自身的迭代之间重新运行评估。

以上每一步都建立在你已经打好的基础之上：可观测性、评估与持续迭代。

将它们结合起来，你就能让智能体从早期原型走向强大、安全且可扩展的生产级系统。