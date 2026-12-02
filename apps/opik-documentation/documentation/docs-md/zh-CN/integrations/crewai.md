> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 为 CrewAI 提供可观测性

> 从这里开始，将 Opik 集成到基于 CrewAI 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

[CrewAI](https://www.crewai.com/) 是一个前沿框架，用于编排自主 AI 智能体。

> CrewAI 让你能够创建 AI 团队，其中每个智能体都有特定的角色、工具与目标，协同完成复杂任务。

> 可以把它想象为组建你的梦之队——每位成员（智能体）都带来独特的技能与专长，无缝协作以实现你的目标。

Opik 与 CrewAI 集成，为所有 CrewAI 活动记录 Trace，包括经典的 Crew/Agent/Task 流水线以及新的 CrewAI Flows API。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=crewai\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=crewai\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

![](../../_assets/images/7ea686dca3b3-680fb3609d55753beba3987d69a234ea5be2aa2857be150e7af0c59750ed2e7b.webp)

## 开始使用

### 安装

首先，确保你已安装 `opik` 与 `crewai`：

```bash wordWrap
pip install opik crewai crewai-tools
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 CrewAI

要配置 CrewAI，你需要有 LLM 提供商的 API key。本例中使用 OpenAI。你可以[在此页面查找或创建你的 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

可以将其设为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 记录 CrewAI 调用

要记录 CrewAI 流水线运行，可以使用 [`track_crewai`](https://www.comet.com/docs/opik/python-sdk-reference/integrations/crewai/track_crewai.html) 函数。它会将每次 CrewAI 调用记录到 Opik，包括你的智能体发起的 LLM 调用。

> **提示**
>
> **CrewAI v1.0.0+ 需要 `crew` 参数**：为确保在 CrewAI v1.0.0 及更高版本中正确记录 LLM 调用，必须将你的 Crew 实例传给 `track_crewai(crew=your_crew)`。这是必需的，因为 CrewAI v1.0.0+ 改变了内部处理 LLM 提供商的方式。
>
> 对于 CrewAI v0.x，`crew` 参数是可选的，因为 LLM 跟踪通过 LiteLLM 委托实现。

### 创建 CrewAI 项目

第一步是创建我们的项目。我们将使用 CrewAI 文档中的示例：

```python wordWrap
from crewai import Agent, Crew, Task, Process

class YourCrewName:
    def agent_one(self) -> Agent:
        return Agent(
            role="Data Analyst",
            goal="Analyze data trends in the market",
            backstory="An experienced data analyst with a background in economics",
            verbose=True,
        )

    def agent_two(self) -> Agent:
        return Agent(
            role="Market Researcher",
            goal="Gather information on market dynamics",
            backstory="A diligent researcher with a keen eye for detail",
            verbose=True,
        )

    def task_one(self) -> Task:
        return Task(
            name="Collect Data Task",
            description="Collect recent market data and identify trends.",
            expected_output="A report summarizing key trends in the market.",
            agent=self.agent_one(),
        )

    def task_two(self) -> Task:
        return Task(
            name="Market Research Task",
            description="Research factors affecting market dynamics.",
            expected_output="An analysis of factors influencing the market.",
            agent=self.agent_two(),
        )

    def crew(self) -> Crew:
        return Crew(
            agents=[self.agent_one(), self.agent_two()],
            tasks=[self.task_one(), self.task_two()],
            process=Process.sequential,
            verbose=True,
        )
```

### 使用 Opik 跟踪运行

现在可以导入 Opik 的跟踪器并运行我们的 `crew`。**对于 CrewAI v1.0.0+，请将 crew 实例传给 `track_crewai`**，以确保 LLM 调用被记录：

```python wordWrap
from opik.integrations.crewai import track_crewai

# Create the crew
my_crew = YourCrewName().crew()

track_crewai(project_name="crewai-integration-demo", crew=my_crew)

# Run the crew
result = my_crew.kickoff()

print(result)
```

现在每次运行都会记录到 Opik 平台，包括所有智能体活动与 LLM 调用。

## 记录 CrewAI Flows

Opik 同样支持 CrewAI Flows API。当你通过 `track_crewai` 启用跟踪时，Opik 会自动：

* 将 `Flow.kickoff()` 与 `Flow.kickoff_async()` 作为根 Span/Trace 跟踪，包含输入与输出
* 将被 `@start` 与 `@listen` 装饰的 flow 步骤方法作为嵌套 Span 跟踪
* 捕获这些步骤中任何 LLM 调用（通过 LiteLLM）及其 token 用量
* Flow 方法与其他 Opik 集成（如 OpenAI、Anthropic、LangChain）以及 `@opik.track` 装饰器兼容。在 flow 步骤内创建的任何 Span 都会正确挂载到该 flow 的 Span 树中。

示例：

```python wordWrap
import litellm
from crewai.flow.flow import Flow, start, listen
from opik.integrations.crewai import track_crewai

track_crewai(project_name="crewai-integration-demo")

class ExampleFlow(Flow):
    model = "gpt-4o-mini"

    @start()
    def generate_city(self):
        response = litellm.completion(
            model=self.model,
            messages=[{"role": "user", "content": "Return the name of a random city."}],
        )
        return response["choices"][0]["message"]["content"]

    @listen(generate_city)
    def generate_fun_fact(self, random_city):
        response = litellm.completion(
            model=self.model,
            messages=[{"role": "user", "content": f"Tell me a fun fact about {random_city}"}],
        )
        return response["choices"][0]["message"]["content"]

flow = ExampleFlow()
result = flow.kickoff()
```

## 成本跟踪

`track_crewai` 集成会自动跟踪 CrewAI 智能体执行期间所使用的所有受支持 LLM 模型的 token 用量与成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* Token 用量详情
* 基于模型定价的每次请求成本
* Trace 总成本

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型与提供商的完整列表。

## 使用 `thread_id` 将 Trace 分组为对话线程

Opik 中的线程是通过唯一 `thread_id` 分组的一组 Trace 集合。

`thread_id` 可以作为参数传给 CrewAI crew，用于将所有 Trace 归入单个线程。

```python wordWrap
from crewai import Agent, Crew, Task, Process
from opik.integrations.crewai import track_crewai

# Define your crew (using the example from above)
my_crew = YourCrewName().crew()

# Enable tracking with the crew instance (required for v1.0.0+)
track_crewai(project_name="crewai-integration-demo", crew=my_crew)

# Pass thread_id via opik_args
args_dict = {
    "trace": {
        "thread_id": "conversation-2",
    },
}

result = my_crew.kickoff(opik_args=args_dict)
```

更多关于记录聊天对话的信息参见[记录对话](../tracing/advanced/log_chat_conversations.md)章节。