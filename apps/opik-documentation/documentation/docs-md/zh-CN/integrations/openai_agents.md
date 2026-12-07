> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 OpenAI Agents

> 从这里开始，将 Opik 集成到基于 OpenAI Agents 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

OpenAI 发布了一个智能体框架，名为 [Agents](https://platform.openai.com/docs/guides/agents)。该框架与其他框架的不同之处在于，它提供了一组丰富的核心构建模块：

1. [模型](https://platform.openai.com/docs/guides/agents#models)：支持所有 OpenAI 模型
2. [工具](https://platform.openai.com/docs/guides/agents#tools)：与直接使用 OpenAI 模型时的函数调用功能类似
3. [知识与记忆](https://platform.openai.com/docs/guides/agents#knowledge-memory)：与 OpenAI 的向量存储和 Embeddings 无缝集成
4. [护栏](https://platform.openai.com/docs/guides/agents#guardrails)：与智能体执行**并行**运行 Guardrails 检查，从而在不拖慢整体智能体执行的情况下实现安全执行。

Opik 与 Agents 的集成只需一行代码，即可在我们的开源平台中分析和调试智能体的执行流程。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=openai\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=openai\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，请确保已安装 `opik` 和 `openai-agents` 两个包：

```bash wordWrap
pip install opik openai-agents
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 OpenAI Agents

要使用 OpenAI Agents，你需要配置 OpenAI API Key。你可以在[这些页面查找或创建 API Key](https://platform.openai.com/settings/organization/api-keys)：

可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或通过代码设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 启用向 Opik 记录日志

要启用向 Opik 的记录，只需在现有 OpenAI Agents 代码中添加以下两行代码：

```python wordWrap
import os
from agents import Agent, Runner
from agents import set_trace_processors
from opik.integrations.openai.agents import OpikTracingProcessor

# Set project name for better organization
os.environ["OPIK_PROJECT_NAME"] = "openai-agents-demo"

set_trace_processors(processors=[OpikTracingProcessor()])

agent = Agent(name="Assistant", instructions="You are a helpful assistant")

result = Runner.run_sync(agent, "Write a haiku about recursion in programming.")
print(result.final_output)
```

> **提示**
>
> Opik 集成会自动跟踪每次 LLM 调用的 token 用量与总体成本。你还可以查看整个智能体执行的汇总信息。

## 示例：使用函数工具的 Agents

![Opik 中的 OpenAI Agents Trace](../../_assets/images/ab37ced910f8-0c324127650fa39a023afb66cf583b9118f0e5c6a34aa32299d2a77864d20936.webp)

你可以创建带有自定义函数工具的智能体。`OpikTracingProcessor` 也会自动捕获所有工具调用：

```python wordWrap
from agents import Agent, Runner, function_tool, set_trace_processors
from opik.integrations.openai.agents import OpikTracingProcessor

set_trace_processors(processors=[OpikTracingProcessor()])

@function_tool
def calculate_average(numbers: list[float]) -> float:
    return sum(numbers) / len(numbers)

@function_tool  
def get_recommendation(topic: str, user_level: str) -> str:
    recommendations = {
        "python": {
            "beginner": "Start with Python.org's tutorial, then try Python Crash Course book. Practice with simple scripts and built-in functions.",
            "intermediate": "Explore frameworks like Flask/Django, learn about decorators, context managers, and dive into Python's data structures.",
            "advanced": "Study Python internals, contribute to open source, learn about metaclasses, and explore performance optimization."
        },
        "machine learning": {
            "beginner": "Start with Andrew Ng's Coursera course, learn basic statistics, and try scikit-learn with simple datasets.",
            "intermediate": "Dive into deep learning with TensorFlow/PyTorch, study different algorithms, and work on real projects.",
            "advanced": "Research latest papers, implement algorithms from scratch, and contribute to ML frameworks."
        }
    }
    
    topic_lower = topic.lower()
    level_lower = user_level.lower()
    
    if topic_lower in recommendations and level_lower in recommendations[topic_lower]:
        return recommendations[topic_lower][level_lower]
    else:
        return f"For {topic} at {user_level} level: Focus on fundamentals, practice regularly, and build projects to apply your knowledge."

def create_advanced_agent():
    """Create an advanced agent with tools and comprehensive instructions."""
    instructions = """
    You are an expert programming tutor and learning advisor. You have access to tools that help you:
    1. Calculate averages for performance metrics, grades, or other numerical data
    2. Provide personalized learning recommendations based on topics and user experience levels
    
    Your role:
    - Help users learn programming concepts effectively
    - Provide clear, beginner-friendly explanations when needed
    - Use your tools when appropriate to give concrete help
    - Offer structured learning paths and resources
    - Be encouraging and supportive
    
    When users ask about:
    - Programming languages: Use get_recommendation to provide tailored advice
    - Performance or scores: Use calculate_average if numbers are involved
    - Learning paths: Combine your knowledge with tool-based recommendations
    
    Always explain your reasoning and make your responses educational.
    """
    
    return Agent(
        name="AdvancedProgrammingTutor",
        instructions=instructions,
        model="gpt-4o-mini",
        tools=[calculate_average, get_recommendation]
    )

# Create and use the advanced agent
advanced_agent = create_advanced_agent()

# Example queries
queries = [
    "I'm new to Python programming. Can you tell me about it?",
    "I got these test scores: 85, 92, 78, 96, 88. What's my average and how am I doing?",
    "I know some Python basics but want to learn machine learning. What should I do next?",
]

for i, query in enumerate(queries, 1):
    print(f"\n📝 Query {i}: {query}")
    result = Runner.run_sync(advanced_agent, query)
    print(f"🤖 Response: {result.final_output}")
    print("=" * 80)
```

### 使用 `@track` 装饰器增加粒度

如果需要更清楚地了解工具函数内部发生了什么，可以使用 `@track` 装饰器跟踪工具执行过程中的特定步骤：

```python wordWrap
from agents import Agent, Runner, function_tool, set_trace_processors
from opik.integrations.openai.agents import OpikTracingProcessor
from opik import track

set_trace_processors(processors=[OpikTracingProcessor()])

@track(name="fetch_user_data")
def fetch_user_data(user_id: str) -> dict:
    # This step will be traced separately
    return {"user_id": user_id, "preferences": ["python", "ml"]}

@track(name="generate_recommendations")
def generate_recommendations(preferences: list) -> str:
    # This step will also be traced separately
    return f"Based on your interests in {', '.join(preferences)}, we recommend..."

@function_tool
def get_personalized_advice(user_id: str) -> str:
    """Get personalized learning advice for a user."""
    # Each tracked function call inside the tool will appear as a separate span
    user_data = fetch_user_data(user_id)
    recommendations = generate_recommendations(user_data["preferences"])
    return recommendations

agent = Agent(
    name="PersonalizedTutor",
    instructions="Help users with personalized learning advice.",
    model="gpt-4o-mini",
    tools=[get_personalized_advice]
)

result = Runner.run_sync(agent, "Give me learning advice for user_123")
print(result.final_output)
```

## 记录线程

当你使用 [OpenAI Agents Trace API](https://openai.github.io/openai-agents-python/running_agents/#conversationschat-threads) 通过 OpenAI Agents 运行多轮对话时，Opik 集成会自动将 Trace 的 group_id 用作线程 ID，因此你可以轻松地在 Opik 中查看对话。示例如下：

```python wordWrap
async def main():
    agent = Agent(name="Assistant", instructions="Reply very concisely.")

    thread_id = str(uuid.uuid4())

    with trace(workflow_name="Conversation", group_id=thread_id):
        # First turn
        result = await Runner.run(agent, "What city is the Golden Gate Bridge in?")
        print(result.final_output)
        # San Francisco

        # Second turn
        new_input = result.to_input_list() + [{"role": "user", "content": "What state is it in?"}]
        result = await Runner.run(agent, new_input)
        print(result.final_output)
        # California
```

## 后续改进

OpenAI Agents 仍是一个相对较新的框架，我们正在推进以下几项改进：

1. 作为 `Pretty Mode` 功能的一部分，改进 LLM 调用输入与输出的渲染
2. 改进 Span 的命名规范
3. 在 Trace 层级添加智能体执行的输入与输出

如果你希望我们做其他改进，欢迎在 [GitHub 仓库](https://github.com/comet-ml/opik/issues)提交 issue。