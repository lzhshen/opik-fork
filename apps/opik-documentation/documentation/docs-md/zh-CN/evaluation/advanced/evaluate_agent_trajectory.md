> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估智能体轨迹

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都归属于项目范围。创建数据集和运行实验时，请务必指定 `project_name`，以便它们关联到正确的项目。

评估智能体不只是检查最终输出。你需要评估**轨迹**——智能体为得出答案所采取的步骤，包括工具选择、推理链和中间决策。

智能体轨迹评估可以帮助你发现工具选择错误、识别低效的推理路径，并在智能体进入生产环境之前优化其行为。

![展示多个步骤和工具调用的智能体轨迹](../../../_assets/images/b27f4ef5fafb-ce147a4a4a011aa724350b7f75b5f0d5bf451d295449d82616b8bd64d1ae4113.webp)

## 前提条件

在评估智能体轨迹之前，你需要：

1. **已安装并配置 Opik SDK** —— 配置方法见 [快速入门](../../quickstart.md)
2. **已启用可观测性的智能体** —— 你的智能体必须已接入 Opik 追踪
3. **测试数据集** —— 包含预期智能体行为的样例

如果你的智能体尚未被追踪，请先参阅 [记录 Trace](../../tracing/advanced/log_traces.md) 添加可观测性。

### 安装 Opik SDK

要安装 Opik Python SDK，可以运行以下命令：

```bash wordWrap
pip install opik
```

然后运行以下命令配置 SDK：

```bash wordWrap
opik configure
```

该命令会提示你输入 API key 和工作区，如果你使用自托管，则会提示输入实例 URL。

### 为智能体添加可观测性

要评估智能体的轨迹，你需要为智能体添加追踪。这样我们才能捕获智能体的轨迹并对其评估。

**`LangChain`**

```python title="LangChain" language="python" {2,4,22} maxLines=25 wordWrap
from langchain.agents import create_agent
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()

def get_weather(city: str) -> str:
    """Get weather for a given city."""
    return f"It's always sunny in {city}!"

agent = create_agent(
    model="openai:gpt-4o",
    tools=[get_weather],
    system_prompt="You are a helpful assistant"
)

# Run the agent
agent.invoke(
    {"messages": [{
        "role": "user",
        "content": "what is the weather in sf"
    }]},
    config={"callbacks": [opik_tracer]}
)
```

**`OpenAI`**

```python title="OpenAI" language="python" {4,5,7,24,29} maxLines=25 wordWrap
import json
import openai

from opik import track
from opik.integrations.openai import track_openai

openai_client = track_openai(openai.OpenAI())

# Define tools
tools = [
    {
        "type": "function",
        "function": {
            "name": "get_weather",
            "description": "Get weather for a given city.",
            "parameters": {
                "type": "object",
                "properties": {"city": {"type": "string"}},
            }
        }
    }
]

@track(type="tool")
def get_weather(city: str) -> str:
    """Get weather for a given city."""
    return f"It's always sunny in {city}!"

@track
def agent_with_tools(user_input: str):
    messages = [{"role": "user", "content": user_input}]

    while True:
        response = openai_client.chat.completions.create(
            model="gpt-4o",
            messages=messages,
            tools=tools,
            tool_choice="auto"
        )

        if response.choices[0].finish_reason == "tool_calls":
            messages.append(response.choices[0].message)

            for tool_call in response.choices[0].message.tool_calls:    
                tool_name = tool_call.function.name
                tool_args = json.loads(tool_call.function.arguments)
                tool_result = get_weather(tool_args["city"])
                user_input = f"The weather in {tool_args['city']} is {tool_result}"

                messages.append({
                    "role": "tool",
                    "content": tool_result,
                    "tool_call_id": tool_call.id
                })
        else:
            break
        
    return messages
```

> **提示**
>
> 如果你使用 CrewAI、LangGraph 或 OpenAI Agents 等特定的智能体框架，请查看我们的 [集成](../../integrations/overview.md) 了解针对各框架的设置说明。

## 评估智能体的轨迹

要评估智能体的轨迹，我们需要创建数据集、定义评估指标，然后运行评估。

### 创建数据集

我们将创建一个数据集，包含一组用户问题以及智能体应当调用的预期工具：

```python wordWrap
from opik import Opik

client = Opik()
dataset = client.get_or_create_dataset(name="agent_tool_selection", project_name="my-project")
dataset.insert([
    {
        "input": "What is 25 * 17?",
        "expected_tool": []
    },
    {
        "input": "What is the weather in SF?",
        "expected_tool": ["get_weather"]
    },
    {
        "input": "What is the weather in NY?",
        "expected_tool": ["get_weather"]
    }
])
```

> **提示**
>
> 数据集条目的格式非常灵活，你可以在每个条目中包含任意字段。

### 定义评估指标

在这个任务中，我们将测量 `Strict Tool Adherence`，它衡量智能体是否按预期顺序调用预期工具。

该指标的关键在于使用了可选的 `task_span` 参数，所有自定义指标都支持该参数，可用于访问智能体的轨迹：

**`Strict Tool Adherence Metric`**

```python title="Strict Tool Adherence Metric" maxLines=1000 wordWrap
from opik.evaluation.metrics import BaseMetric, score_result
from opik.message_processing.emulation.models import SpanModel
from typing import List

class StrictToolAdherenceMetric(BaseMetric):
    def __init__(self, name: str = "strict_tool_adherence"):
        self.name = name

    def find_tools(self, task_span):
        """Find all tool spans in the SpanModel hierarchy."""
        tools_used = []
        
        def extract_tools_from_spans(spans):
            """Recursively extract tools from spans list."""
            for span in spans:
                # Check if this span is a tool
                if span.type == "tool" and span.name:
                    tools_used.append(span.name)
                
                # Recursively check nested spans
                if span.spans:
                    extract_tools_from_spans(span.spans)
        
        # Start the recursive search from the top level spans
        if task_span.spans:
            extract_tools_from_spans(task_span.spans)
        
        return tools_used

    def score(self, task_span: SpanModel,
              expected_tool: List[str], **kwargs):
        # Find tool calls in trajectory
        tool_used = self.find_tools(task_span)

        if tool_used == expected_tool:
            return score_result.ScoreResult(
                value=1.0,
                name=self.name,
                reason=f"Correct: used {tool_used}"
            )
        else:
            return score_result.ScoreResult(
                value=0.0,
                name=self.name,
                reason=f"Used {tool_used}, expected {expected_tool}"
            )
            
```

**`Tool Adherence Metric`**

```python title="Tool Adherence Metric" maxLines=1000 wordWrap
from opik.evaluation.metrics import BaseMetric, score_result
from opik.message_processing.emulation.models import SpanModel
from typing import List

class ToolAdherenceMetric(BaseMetric):
    def __init__(self, name: str = "tool_adherence"):
        self.name = name

    def find_tools(self, task_span):
        """Recursively find all tool spans in the SpanModel hierarchy."""
        tools_used = []
        
        def extract_tools_from_spans(spans):
            """Recursively extract tools from spans list."""
            for span in spans:
                # Check if this span is a tool
                if span.type == "tool" and span.name:
                    tools_used.append(span.name)
                
                # Recursively check nested spans
                if span.spans:
                    extract_tools_from_spans(span.spans)
        
        # Start the recursive search from the task_span's spans
        if task_span.spans:
            extract_tools_from_spans(task_span.spans)
        
        return tools_used

    def score(self, task_span: SpanModel,
              expected_tool: List[str], **kwargs):
        # Find tool calls in trajectory
        tool_used = self.find_tools(task_span)

        if set(tool_used) == set(expected_tool):
            return score_result.ScoreResult(
                value=1.0,
                name=self.name,
                reason=f"Correct: used {tool_used}"
            )
        else:
            return score_result.ScoreResult(
                value=0.0,
                name=self.name,
                reason=f"Used {tool_used}, expected {expected_tool}"
            )
```

### 运行评估

让我们定义评估任务，该任务将运行智能体并返回助手的回复：

**`LangChain`**

```python title="LangChain" maxLines=1000 wordWrap
def evaluation_task(dataset_item: dict) -> dict:
    res = agent.invoke(
        {"messages": [{
            "role": "user",
            "content": dataset_item["input"]
        }]},
        config={"callbacks": [opik_tracer]}
    )
    
    return {"output": res['messages'][-1].content}
```

**`OpenAI`**

```python title="OpenAI" maxLines=1000 wordWrap
def evaluation_task(dataset_item: dict) -> dict:
    res = agent_with_tools(dataset_item["input"])
    return {"output": messages[-1]['content']}
```

现在我们有了数据集和指标，可以运行评估了：

**`Running the evaluation`**

```python title="Running the evaluation" maxLines=1000 wordWrap
from opik.evaluation import evaluate

# Run the evaluation
experiment = evaluate(
    dataset=dataset,
    task=evaluation_task,
    scoring_metrics=[StrictToolAdherenceMetric()],
    project_name="my-project"
)
```

### 分析结果

Opik 实验仪表盘提供了一整套丰富的工具，帮助你分析轨迹评估的结果。

你可以在 Opik UI 中查看评估结果：

> **提示**
>
> 如果点击某个测试用例行，你可以通过 `Trace` 按钮查看智能体执行的完整轨迹。

## 后续步骤

现在你已经可以评估智能体轨迹了：

* 了解 [Task Span 指标](../metrics/task_span_metrics.md)，掌握高级轨迹分析模式
* 使用 [智能体优化](../../development/optimization-runs/overview.md) 优化你的智能体
* 使用 [生产监控](../../tracing/dashboards/production_monitoring.md) 监控生产环境中的智能体