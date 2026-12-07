> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录对话

你可以将聊天对话记录到 Opik 平台，并跟踪用户与聊天机器人之间的完整对话。
线程可以将相关的 Trace 分组在一起，形成对话流，便于查看多轮交互并跟踪用户会话。

![](../../../_assets/images/c6b19a9bff5c-0189bce107bae729123cbce9cd0fa2abdb05b9b6d748c993dca780df5e097473.webp)

## 理解线程

Opik 中的线程是通过唯一 `thread_id` 分组在一起的一组 Trace 集合。这在以下场景中尤其有用：

* **多轮对话**：跟踪用户与 AI 助手之间的完整聊天会话
* **用户会话**：将单个用户会话中的所有交互分组
* **会话式智能体**：跟踪智能体交互与工具使用的流程
* **工作流跟踪**：监控跨越多次函数调用的复杂工作流

`thread_id` 是用户定义的标识符，必须在项目内唯一。具有相同 `thread_id` 的所有 Trace 会被分到同一组，并在 Opik 界面中显示为单个对话线程。

## 对话记录方式

你可以通过在使用低层 SDK、Python 装饰器或集成库时指定 `thread_id` 参数来记录聊天对话：

**`Typescript SDK`**

```typescript title="Typescript SDK" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik({
apiUrl: "https://www.comet.com/opik/api", // Only required if you are using Opik Cloud
apiKey: "your-api-key",
projectName: "your-project-name",
workspaceName: "your-workspace-name", // Optional
});

const threadId = "your-thread-id"; // any unique string per conversation

// Option A: set on trace creation
const trace = client.trace({
    name: "chat turn",
    input: { user: "Hi there" },
    output: { assistant: "Hello!" },
    threadId
});
```

**`Python decorators`**

```python title="Python decorators" language="python" wordWrap
import opik
from opik import opik_context

@opik.track
def chat_message(input):
    return "Opik is an Open Source GenAI platform"

chat_message("What is Opik ?", opik_args={"trace": {"thread_id": "f174a"}})

# Alternatively, using the opik_context module
@opik.track
def chat_message(input):
    thread_id = "f174a"
    opik_context.update_current_trace(
        thread_id=thread_id
    )
    return "Opik is an Open Source GenAI platform"

chat_message("What is Opik ?")
```

**`Python SDK`**

```python title="Python SDK" wordWrap
import opik

opik_client = opik.Opik()

thread_id = "55d84"

# Log a first message
trace = opik_client.trace(
    name="chat_conversation",
    input="What is Opik?",
    output="Opik is an Open Source GenAI platform",
    thread_id=thread_id
)
```

**`LangGraph integration`**

```python title="LangGraph integration" wordWrap
# LangGraph automatically uses its thread_id as Opik thread_id
from langgraph.graph import StateGraph
from opik.integrations.langchain import OpikTracer

# Create your LangGraph workflow
graph = StateGraph(...)
compiled_graph = graph.compile()

# Configure with thread_id for conversation tracking
thread_id = "user-conversation-789"
config = {
    "callbacks": [OpikTracer(project_name="langgraph-conversations")],
    "configurable": {"thread_id": thread_id}
}

# First turn in conversation
result1 = compiled_graph.invoke(
    {"messages": [{"role": "user", "content": "What is machine learning?"}]},
    config=config
)

# Follow-up turn in same conversation thread
result2 = compiled_graph.invoke(
    {"messages": [{"role": "user", "content": "Can you give me an example?"}]},
    config=config
)
```

**`ADK integration`**

```python title="ADK integration" wordWrap
# ADK automatically maps session_id to thread_id
from opik.integrations.adk import OpikTracer
from google.adk import sessions as adk_sessions, runners as adk_runners

# Create ADK session for conversation tracking
session_service = adk_sessions.InMemorySessionService()
session = session_service.create_session_sync(
    app_name="my_chatbot",
    user_id="user_123",
    session_id="conversation_456"  # This becomes the thread_id in Opik
)

opik_tracer = OpikTracer(project_name="adk-conversations")
runner = adk_runners.Runner(
    agent=your_agent,
    app_name="my_chatbot",
    session_service=session_service
)

# First message - automatically grouped by session_id
result1 = runner.run(
    user_id="user_123",
    session_id="conversation_456",
    new_message="What is machine learning?"
)

# Follow-up message - same conversation thread
result2 = runner.run(
    user_id="user_123",
    session_id="conversation_456",
    new_message="Can you give me an example?"
)
```

**`OpenAI Agents`**

```python title="OpenAI Agents" wordWrap
# Using trace context manager with group_id for threading
import uuid
from agents import trace

thread_id = str(uuid.uuid4())

# First conversation turn
with trace(workflow_name="Agent Conversation", group_id=thread_id):
    result1 = await Runner.run(agent, "What is machine learning?")
    print(result1.final_output)

# Follow-up turn in same conversation
with trace(workflow_name="Agent Conversation", group_id=thread_id):
    # Continue conversation with context
    new_input = result1.to_input_list() + [
        {"role": "user", "content": "Can you give me an example?"}
    ]
    result2 = await Runner.run(agent, new_input)
    print(result2.final_output)
```

> **注意**
>
> 每个 Trace 的 input 会显示为用户消息，output 则显示为 AI 助手
> 的回复。

## Thread ID 最佳实践

### 生成 Thread ID

请选择适合你的应用的 Thread ID 策略：

**`基于用户会话`**

```python title="User session based" wordWrap
import uuid
import opik

# Generate unique thread ID per user session
user_id = "user_12345"
session_start_time = "2024-01-15T10:30:00Z"
thread_id = f"{user_id}-{session_start_time}"

@opik.track
def process_user_message(message, user_id):
    return "Response to: " + message

process_user_message("What is Opik ?", opik_args={"trace": {"thread_id": thread_id}})
```

**`基于 UUID`**

```python title="UUID based" wordWrap
import uuid
import opik

# Generate random UUID for each conversation
thread_id = str(uuid.uuid4())  # e.g., "f47ac10b-58cc-4372-a567-0e02b2c3d479"

@opik.track
def start_conversation(initial_message):
    return f"Processing: {initial_message}"

start_conversation("What is Opik ?", opik_args={"trace": {"thread_id": thread_id}})
```

**`基于时间戳`**

```python title="Timestamp based" wordWrap
import time
import opik

# Use timestamp for time-based grouping
thread_id = f"conversation-{int(time.time())}"

@opik.track
def handle_conversation_turn(message):
    return f"Response to: {message}"

handle_conversation_turn("What is Opik ?", opik_args={"trace": {"thread_id": thread_id}})
```

### 各集成的线程处理方式

不同集成处理 Thread ID 的方式各不相同：

**`LangChain`**

```python title="LangChain" wordWrap
from opik.integrations.langchain import OpikTracer

# Set thread_id at tracer level - applies to all traces
opik_tracer = OpikTracer(
    project_name="my-chatbot",
    thread_id="conversation-123"
)

# Or pass dynamically via metadata
chain.invoke(
    {"input": "Hello"},
    config={
        "callbacks": [opik_tracer],
        "metadata": {"thread_id": "dynamic-conversation-456"}
    }
)
```

**`LangGraph`**

```python title="LangGraph" wordWrap
from opik.integrations.langchain import OpikTracer

# LangGraph automatically uses its thread_id as Opik thread_id
thread_id = "langgraph-conversation-789"
config = {
    "callbacks": [OpikTracer()],
    "configurable": {"thread_id": thread_id}
}

result = compiled_graph.invoke(input_data, config=config)
```

**`OpenAI Agents`**

```python title="OpenAI Agents" wordWrap
import uuid
from agents import trace

# Use trace context manager with group_id for threading
thread_id = str(uuid.uuid4())

with trace(workflow_name="Agent Conversation", group_id=thread_id):
    # All agent interactions within this context share the thread_id
    result1 = await Runner.run(agent, "First question")
    result2 = await Runner.run(agent, "Follow-up question")
```

**`GenAI`**

```python title="GenAI" wordWrap
from google import genai
from opik.integrations.genai import track_genai

client = genai.Client()
gemini_client = track_genai(client, project_name="opik_args demo")

response = gemini_client.models.generate_content(
    model="gemini-2.0-flash",
    contents="What is Opik?",
    opik_args={"trace": {"thread_id": "f174a"}}
)
```

**`OpenAI`**

```python title="OpenAI" wordWrap
import openai

from opik.integrations.openai import track_openai

client = openai.OpenAI()
wrapped_client = track_openai(
    openai_client=client,
    project_name="opik_args demo",
)
messages = [
    {"role": "system", "content": "You are a helpful assistant."},
    {"role": "user", "content": "What is Opik?"},
]

_ = wrapped_client.responses.create(
    model="gpt-4o-mini",
    input=messages,
    opik_args={"trace": {"thread_id": "f174a"}}
)
```

## 使用环境标记线程

线程的环境取自使用其 `thread_id` 记录的**第一个 Trace**。要标记线程，请在其 Trace 上设置
`environment`，与[标记任意 Trace](log_traces.md#记录到指定环境) 的方式相同。
你也可以设置 `OPIK_ENVIRONMENT`，为每个 Trace 应用默认环境。

**`Python 装饰器`**

```python title="Python decorators" language="python" wordWrap
import opik
from opik import opik_context

@opik.track(environment="production")
def chat_message(message, thread_id):
    opik_context.update_current_trace(thread_id=thread_id)
    return "Opik is an Open Source GenAI platform"

chat_message("What is Opik ?", thread_id="f174a")
```

**`Typescript SDK`**

```typescript title="Typescript SDK" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const trace = client.trace({
    name: "chat turn",
    input: { user: "Hi there" },
    output: { assistant: "Hello!" },
    threadId: "f174a",
    environment: "production",
});
```

> **注意**
>
> 线程环境在线程创建时设置一次。之后添加到该线程的 Trace 不会改变
> 它，因此请为对话中的每个 Trace 使用相同的环境。

随后你可以在 **Threads**（线程）标签页中按环境筛选线程，或在
`search_threads` 中使用 `environment` 字段：

```python wordWrap
threads = client.search_threads(
    project_name="my-chatbot",
    filter_string='environment = "production"'
)
```

## 查看对话

对话可以在项目级别通过 **Logs** 页面中的 **Threads**（线程）标签页查看。所有对话都会被跟踪，点击某个线程即可
查看完整对话。

线程视图支持 markdown，便于查看返回给用户的内容。如需进一步深入，你可以
点击回复下方的 **Trace** 链接，深入了解 AI 助手回复的生成过程；或点击 **Tool calls**（工具调用）查看其使用的工具。

点击点赞或点踩图标，可以快速为 AI 助手的回复评分。该反馈分数会被记录并关联到
相应的 Trace。切换到 Trace 视图后，你可以查看完整 Trace，并通过标注
功能添加更多反馈分数。

![](../../../_assets/images/5599c4ecb129-chat_conversations_actions.png)

## 为对话评分

你可以随时为线程赋予对话级别的反馈分数：打开线程并点击 **Annotate**（标注）。
线程是由跟踪智能体时创建的 Trace 聚合而成，或仅仅是由 `thread_id` 相互关联的 Trace。

![](../../../_assets/images/8f77e01032e3-chat_conversations_score.png)

在对话列表中，你可以看到每个线程关联的反馈分数。

![](../../../_assets/images/aa456e8fd5c5-ba3af78e9a79e61a1be1b4dbec4cf41ad6ec8bb682d9fbe4cb08987f6f4c2898.webp)

你还可以为线程添加标签和评论。这在审查过程中补充上下文或调查特定对话时很有用。

![](../../../_assets/images/94dd0d24bd59-chat_conversation_tags_comments.png)

### 线程在线评分规则冷却期

对于线程级别的在线评估规则（自动评分），Opik 会在线程最后一次活动之后等待一个「冷却期」
再运行规则。这让对话有时间稳定下来，再进行自动评估。

> **注意**
>
> 默认情况下，冷却期为 15 分钟。你可以通过设置
> `OPIK_TRACE_THREAD_TIMEOUT_TO_MARK_AS_INACTIVE` 环境变量来修改该值（如果使用的是 Opik 自托管版本）。
> 在云端，你可以在工作区级别通过「Thread online scoring rule cooldown period」修改此设置。

#### 向已有线程添加 Trace 时的行为

当新的 Trace 被添加到已有线程时，会发生以下情况：

* **保留已有反馈分数**：你添加的任何手动反馈分数或在线评估分数都会保持不变。
* **冷却计时器重新开始**：计时器从新 Trace 添加的时刻重置，确保在线评估在更新后的线程上等待完整冷却期后再评分。
* **在线评估重新运行**：冷却期结束后，线程级别的在线评分规则会再次自动评估完整对话。如果记录了与已有分数同名的分数，则更新该已有分数。

## 高级线程功能

### 筛选与搜索线程

你可以在 Opik 的多种功能中使用 `thread_id` 字段筛选线程：

#### 在数据导出中

导出数据时，你可以使用以下运算符按 `thread_id` 筛选：

* `=`（等于）、`!=`（不等于）
* `contains`、`not_contains`
* `starts_with`、`ends_with`
* `>`、`<`（字典序比较）

#### 在线程评估中

你可以使用线程评估功能评估整个对话线程。这尤其适用于：

* 对话质量评估
* 多轮连贯性评估
* 对完整交互进行用户满意度评分

### 线程管理

线程可以随时添加 Trace，并且无论是否仍在添加新 Trace，
你都可以为线程添加反馈分数、评论和标签。

### 以编程方式管理线程

你也可以使用 Opik SDK 以编程方式管理线程：

**`Python`**

```python title="Python" language="python" wordWrap
import opik

# Initialize client
client = opik.Opik()

# Search for threads by various criteria
threads = client.search_threads(
    project_name="my-chatbot",
    filter_string='id contains "user-session"'
)

# Get specific thread content
for thread in threads:
    print(f"Thread: {thread.id} ({thread.number_of_messages} messages)")
    print(f"First message: {thread.first_message}")
    print(f"Last message: {thread.last_message}")

# Add feedback scores to the threads
client.log_threads_feedback_scores(
    scores=[
        {
            "id": thread.id,
            "name": "conversation_quality",
            "value": 0.8,
            "reason": "Good multi-turn conversation flow",
            "project_name": "my-chatbot",
        }
        for thread in threads
    ]
)
```

## 下一步

为你的多轮智能体添加可观测性之后，不妨：

1. [运行离线多轮对话评估](../../evaluation/evaluate_threads.md)
2. [创建在线评估规则](../../production/online-evaluation/rules.md)，在生产环境中为多轮对话评分