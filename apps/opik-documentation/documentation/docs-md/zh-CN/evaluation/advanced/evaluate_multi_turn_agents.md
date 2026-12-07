> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估多轮智能体

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都归属于项目范围。创建数据集和运行实验时，请务必指定 `project_name`，以便它们关联到正确的项目。

在处理聊天机器人或多轮智能体时，评估智能体在多个轮次中的行为可能很有挑战性，因为你不知道用户接下来会问什么。

为了解决这个问题，我们可以使用 LLM 来模拟用户——根据截至目前对话生成逼真的后续消息，并运行可配置的轮次数量。

得到这段对话后，我们可以使用 Opik 的评估功能为智能体的行为打分。

![](../../../_assets/images/3e33739cd219-453967543058ac6f912056e4032d05ef8756769af84ff14e23046557cb0ec05e.webp)

## 创建用户模拟器

要执行多轮评估，我们需要创建一个用户模拟器，它会根据之前的轮次生成用户的回复：

**`User simulator`**

```python title="User simulator" maxLines=1000 wordWrap
from opik.simulation import SimulatedUser

user_simulator = SimulatedUser(
    persona="You are a frustrated user who wants a refund",
    model="openai/gpt-4.1",
)

conversation_history = [
    {"role": "assistant", "content": "Hello, how can I help you today?"}
]

for turn in range(3):
    # Generate a user message based on the conversation so far
    user_message = user_simulator.generate_response(conversation_history)
    conversation_history.append({"role": "user", "content": user_message})
    print(f"User: {user_message}")

    # In practice, this would be your agent's response
    agent_response = f"Placeholder agent response for turn {turn + 1}"
    conversation_history.append({"role": "assistant", "content": agent_response})
    print(f"Assistant: {agent_response}\n")
```

现在有了模拟用户的方法，我们可以创建多个模拟，然后对其进行评估。

## 运行模拟

### 1. 创建场景列表

为了更方便地跟踪将要运行的场景，我们先创建一个包含用户人设的数据集：

**`Create dataset with user personas`**

```python title="Create dataset with user personas" maxLines=1000 wordWrap
import opik

opik_client = opik.Opik()
dataset = opik_client.get_or_create_dataset(name="Multi-turn evaluation", project_name="my-project")
dataset.insert([
    {"user_persona": "You are a frustrated user who wants a refund"},
    {"user_persona": "You are a user who is happy with your product and wants to buy more"},
    {"user_persona": "You are a user who is having trouble with your product and wants to get help"}
])
```

### 2. 创建智能体应用

`run_simulation` 函数要求 `app` 可调用对象满足以下约定：接收一个 `user_message` 字符串和一个 `thread_id` 关键字参数，并返回消息字典 `{"role": "assistant", "content": "..."}`。该应用需自行使用 `thread_id` 管理自己的对话历史。

下面是使用 LangChain 的示例：

**`Example agent app (LangChain)`**

```python title="Example agent app (LangChain)" maxLines=1000 wordWrap
from langchain.agents import create_agent
from opik.integrations.langchain import OpikTracer

opik_tracer = OpikTracer()

agent = create_agent(
    model="openai:gpt-4.1",
    tools=[],
    system_prompt="You are a helpful assistant",
)

agent_history = {}

def run_agent(user_message: str, *, thread_id: str, **kwargs) -> dict[str, str]:
    if thread_id not in agent_history:
        agent_history[thread_id] = []

    agent_history[thread_id].append({"role": "user", "content": user_message})
    messages = agent_history[thread_id]

    response = agent.invoke({"messages": messages}, config={"callbacks": [opik_tracer]})
    agent_history[thread_id] = response["messages"]

    return {"role": "assistant", "content": response["messages"][-1].content}
```

### 3. 运行模拟

现在我们已经有了包含用户人设的数据集，可以运行模拟了：

**`Run simulations`**

```python title="Run simulations" maxLines=1000 wordWrap
import opik
from opik.simulation import SimulatedUser, run_simulation

# Fetch the user personas
opik_client = opik.Opik()
dataset = opik_client.get_or_create_dataset(name="Multi-turn evaluation", project_name="my-project")

# Run the simulations
all_simulations = []
for item in dataset.get_items():
    user_persona = item["user_persona"]
    user_simulator = SimulatedUser(
        persona=user_persona,
        model="openai/gpt-4.1",
    )
    simulation = run_simulation(
        app=run_agent,
        user_simulator=user_simulator,
        max_turns=5,
    )

    all_simulations.append(simulation)
```

每个模拟结果都是一个字典，包含：

* `thread_id`：对话线程的唯一标识符
* `conversation_history`：消息字典列表（`{"role": "user"|"assistant", "content": "..."}`）

> **提示**
>
> `run_simulation` 函数通过构造消息列表来跟踪内部对话状态，其中 `run_agent` 函数的结果作为助手消息，`SimulatedUser` 的回复作为用户消息。
>
> 如果你需要更复杂的对话状态，可以直接使用 `SimulatedUser` 的 `generate_response` 方法创建线程。

模拟生成的线程会显示在 Opik 的线程 UI 中：

![](../../../_assets/images/3df35efeb106-84bba1379e5d7d68218a435e51bbc837085801bc69aa3ffdb6841eafd9d556c1.webp)

## 为线程打分

在评估多轮对话时，你可以使用 Opik 内置的对话指标之一，或[创建自定义指标](../metrics/custom_conversation_metric.md)。

如果你使用了 `run_simulation` 函数，你已经得到可以直接传给指标的对话消息列表；否则，你可以使用 `evaluate_threads` 函数：

**`Scoring simulations`**

```python title="Scoring simulations" maxLines=1000 wordWrap
import opik
from opik.evaluation.metrics import ConversationalCoherenceMetric, UserFrustrationMetric

opik_client = opik.Opik()

# Define the metrics you want to use
conversation_coherence_metric = ConversationalCoherenceMetric()
user_frustration_metric = UserFrustrationMetric()

for simulation in all_simulations:
    conversation = simulation["conversation_history"]

    coherence_score = conversation_coherence_metric.score(conversation)
    frustration_score = user_frustration_metric.score(conversation)

    opik_client.log_threads_feedback_scores(
        scores=[
            {
                "id": simulation["thread_id"],
                "name": "conversation_coherence",
                "value": coherence_score.value,
                "reason": coherence_score.reason
            },
            {
                "id": simulation["thread_id"],
                "name": "user_frustration",
                "value": frustration_score.value,
                "reason": frustration_score.reason
            }
        ]
    )
```

**`Using evaluate_threads`**

```python title="Using evaluate_threads" wordWrap
import opik
from opik.evaluation import evaluate_threads
from opik.evaluation.metrics import ConversationalCoherenceMetric, UserFrustrationMetric

opik_client = opik.Opik()

conversation_coherence_metric = ConversationalCoherenceMetric()
user_frustration_metric = UserFrustrationMetric()

results = evaluate_threads(
    project_name="multi_turn_evaluation",
    filter_string=f'thread_id = "<THREAD_ID>"',
    metrics=[conversation_coherence_metric, user_frustration_metric],
    trace_input_transform=lambda x: x["input"],
    trace_output_transform=lambda x: x["output"],
)
```

> **提示**
>
> 你可以在 [evaluate_threads 指南](../evaluate_threads.md) 中进一步了解 `evaluate_threads` 函数。

线程打分完成后，你可以在 Opik 的线程 UI 中查看结果：

![](../../../_assets/images/c8505e69284f-6b7603f6d8a51f6626f5337fb2e4af1e785fe6e2bffc86e1473d60b20de08ba0.webp)

## 后续步骤

* 进一步了解[对话指标](../metrics/conversation_threads_metrics.md)
* 进一步了解[自定义对话指标](../metrics/custom_conversation_metric.md)
* 进一步了解 [evaluate_threads](../evaluate_threads.md)
* 进一步了解[智能体轨迹评估](evaluate_agent_trajectory.md)