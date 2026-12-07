> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Agent Spec

> 从这里开始，将 Opik 集成到基于 Agent Spec 的应用中，实现端到端的可观测性、单元测试与优化。

[Open Agent Specification](https://github.com/oracle/agent-spec) 是一门可移植的配置语言，用于定义智能体系统（智能体、工具和结构化工作流）。

Agent Spec Tracing 是 Agent Spec 的扩展，它标准化了智能体和流程执行时发出 Trace 的方式。
这样就能更容易地在不同运行时和适配器之间分析发生了什么（LLM 调用、工具调用和中间步骤）。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agentspec\&utm_campaign=opik)
提供 Opik 平台的托管版本，[只需创建账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agentspec\&utm_campaign=opik) 并获取 API Key。

> 也可以在本地运行 Opik 平台，详情请参阅 [安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要将 Agent Spec 与 Opik 搭配使用，请安装 `opik` 和 `pyagentspec`：

```bash wordWrap
pip install -U opik pyagentspec opentelemetry-sdk opentelemetry-instrumentation
```

如果使用 LangGraph 适配器（如下方示例），还需安装 LangGraph 附加包：

```bash wordWrap
pip install -U "pyagentspec[langgraph]"
```

如果使用其他框架，可以按照 [安装说明](https://github.com/oracle/agent-spec#installation) 安装 `pyagentspec` 对应的附加包。

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。
详细的配置说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 LLM 提供方

要运行下面的示例，需要先配置 LLM 提供方的 API Key。此示例使用 OpenAI。
可以 [在这些页面中查找或创建 API Key](https://platform.openai.com/settings/organization/api-keys)：

可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或者以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 使用 Opik 追踪 Agent Spec 工作流

Opik 提供了 `AgentSpecInstrumentor`，用于将 Agent Spec Tracing 连接到 Opik。
将 Agent Spec 的运行时执行包在 instrumentor 上下文中，即可捕获 Trace。

```python wordWrap
import asyncio
import uuid

from pyagentspec.agent import Agent
from pyagentspec.llms import OpenAiConfig
from pyagentspec.property import FloatProperty
from pyagentspec.tools import ServerTool


def build_agentspec_agent() -> Agent:
    tools = [
        ServerTool(
            name="sum",
            description="Sum two numbers",
            inputs=[FloatProperty(title="a"), FloatProperty(title="b")],
            outputs=[FloatProperty(title="result")],
        ),
        ServerTool(
            name="subtract",
            description="Subtract two numbers",
            inputs=[FloatProperty(title="a"), FloatProperty(title="b")],
            outputs=[FloatProperty(title="result")],
        ),
    ]

    return Agent(
        name="calculator_agent",
        description="An agent that provides assistance with tool use.",
        llm_config=OpenAiConfig(name="openai-gpt-5-mini", model_id="gpt-5-mini"),
        system_prompt=(
            "You are a helpful calculator agent.\n"
            "Your duty is to compute the result of the given operation using tools, "
            "and to output the result.\n"
            "It's important that you reply with the result only.\n"
        ),
        tools=tools,
    )


async def main():
    from opik.integrations.agentspec import AgentSpecInstrumentor
    from pyagentspec.adapters.langgraph import AgentSpecLoader

    agent = build_agentspec_agent()
    tool_registry = {
        "sum": lambda a, b: a + b,
        "subtract": lambda a, b: a - b,
    }

    langgraph_agent = AgentSpecLoader(tool_registry=tool_registry).load_component(agent)

    # Each conversation turn gets its own Opik trace; thread_id groups them into a session.
    thread_id = str(uuid.uuid4())
    messages = []
    while True:
        user_input = input("USER  >>> ")
        if user_input.lower() in ["exit", "quit"]:
            break
        messages.append({"role": "user", "content": user_input})

        with AgentSpecInstrumentor().instrument_context(
            project_name="agentspec-demo",
            mask_sensitive_information=False,
            thread_id=thread_id,
        ):
            response = langgraph_agent.invoke(
                input={"messages": messages},
                config={"configurable": {"thread_id": "1"}},
            )

        agent_answer = response["messages"][-1].content.strip()
        print("AGENT >>>", agent_answer)
        messages.append({"role": "assistant", "content": agent_answer})


if __name__ == "__main__":
    asyncio.run(main())
```

> **提示**
>
> Agent Spec 的 Trace 通常包含提示词、工具输入/输出和消息。如果不想记录敏感信息，
> 请设置 `mask_sensitive_information=True`。

运行脚本并与智能体交互后，可以在 Opik 中查看 Trace 树，以调试工具使用、
LLM 生成和中间步骤。

## 后续改进

如果希望帮助我们改进此集成，只需在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。