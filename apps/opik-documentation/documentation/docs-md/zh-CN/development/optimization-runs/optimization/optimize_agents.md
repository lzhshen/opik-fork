> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化智能体

> 将 Agent Optimizer 接入智能体框架。

Opik Agent Optimizer 既能优化简单提示词，也能优化复杂的智能体工作流。大多数情况下，你可以直接使用 `ChatPrompt` 优化提示词。当需要多提示词工作流、智能体编排或自定义执行逻辑时，可使用 `OptimizableAgent` 创建自定义智能体类。

## 何时使用 OptimizableAgent 与 ChatPrompt

**直接使用 `ChatPrompt`**（默认方式）：

* 单提示词优化——优化单个提示词模板
* 最常见的使用场景
* 无需自定义执行逻辑

**在以下情况使用 `OptimizableAgent`**：

* 多提示词工作流——按顺序编排多个提示词
* 智能体框架集成——接入 ADK、LangGraph、CrewAI 等
* 自定义执行逻辑——特殊工具处理、异步工作流等

优化器与两种方式都能无缝协作。优化期间，优化器会反复调用你智能体的 `invoke_agent()` 方法，传入不同的候选提示词进行评估。

## 单提示词优化

对于大多数优化任务，你可以直接使用 `ChatPrompt`，无需创建自定义智能体。优化器在底层使用基于 LiteLLM 的默认智能体。

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer
from opik.evaluation.metrics import LevenshteinRatio
from opik_optimizer.datasets import hotpot

dataset = hotpot(count=300)

def levenshtein_ratio(dataset_item, llm_output):
    return LevenshteinRatio().score(
        reference=dataset_item["answer"], 
        output=llm_output
    )

prompt = ChatPrompt(
    system="You are a helpful assistant.",
    user="{question}",
    model="openai/gpt-4o-mini"
)

optimizer = MetaPromptOptimizer(model="openai/gpt-4o")
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=levenshtein_ratio,
    max_trials=5,
    n_samples=50
)

result.display()
```

### 用于框架集成的自定义智能体

在与特定智能体框架（Google ADK、LangGraph、CrewAI 等）集成时，你需要创建自定义的 `OptimizableAgent` 子类。这样优化器就能适配你框架的执行模型。

以下是 Google ADK 的示例：

```python wordWrap
from typing import Any, TYPE_CHECKING
from opik_optimizer import OptimizableAgent

if TYPE_CHECKING:
    from opik_optimizer.api_objects import chat_prompt

class ADKAgent(OptimizableAgent):
    project_name = "adk-agent"

    def invoke_agent(
        self,
        prompts: dict[str, chat_prompt.ChatPrompt],
        dataset_item: dict[str, Any],
        allow_tool_use: bool = False,
        seed: int | None = None,
    ) -> str:
        # Single-prompt agents extract the prompt from the dict
        if len(prompts) > 1:
            raise ValueError("ADKAgent only supports single-prompt optimization.")
        
        prompt = list(prompts.values())[0]
        messages = prompt.get_messages(dataset_item)
        
        # Your framework-specific execution logic here
        # ... create ADK agent, run it, return response ...
        
        return response
```

要点：

* 从 `prompts` 字典中取出单个提示词：`prompt = list(prompts.values())[0]`
* 获取格式化后的消息：`messages = prompt.get_messages(dataset_item)`
* 使用你的框架执行并返回响应字符串

> **提示**
>
> 可运行的框架集成示例见 `sdks/opik_optimizer/scripts/llm_frameworks/`（ADK、LangGraph、CrewAI 等）。每个脚本既是文档，也是回归测试。

## 多提示词优化

对于多步智能体工作流，你**必须**使用 `OptimizableAgent`，因为 `ChatPrompt` 只能处理单个提示词。多提示词优化允许你优化在流水线中协同工作的多个提示词。

### 何时使用多提示词优化

* 顺序推理工作流（分析 → 回答）
* 多跳检索流水线
* 包含多个步骤的智能体编排
* 任何某个提示词的输出会输入到另一个提示词的工作流

### 实现多提示词智能体

以下是一个简单的两步工作流示例，先分析输入，再据此生成回答：

```python wordWrap
from typing import Any
from opik_optimizer import ChatPrompt, OptimizableAgent
from openai import OpenAI

class AnalyzeRespondAgent(OptimizableAgent):
    """Two-step agent: analyze input, then respond based on analysis."""
    
    def __init__(self, model: str = "gpt-4o-mini"):
        super().__init__()
        self.model = model
        self.client = OpenAI()

    def invoke_agent(
        self,
        prompts: dict[str, ChatPrompt],
        dataset_item: dict[str, Any],
        allow_tool_use: bool = False,
        seed: int | None = None,
    ) -> str:
        # Step 1: Analyze the input
        analyze_prompt = prompts["analyze"]
        analyze_messages = analyze_prompt.get_messages(dataset_item)
        
        analyze_response = self.client.chat.completions.create(
            model=self.model,
            messages=analyze_messages,
            seed=seed,
        )
        analysis = analyze_response.choices[0].message.content

        # Step 2: Generate response based on analysis
        respond_prompt = prompts["respond"]
        # Pass analysis result to the respond prompt
        respond_context = {**dataset_item, "analysis": analysis}
        respond_messages = respond_prompt.get_messages(respond_context)
        
        respond_response = self.client.chat.completions.create(
            model=self.model,
            messages=respond_messages,
            seed=seed,
        )
        
        return respond_response.choices[0].message.content
```

### 使用多提示词智能体

优化时，传入提示词字典而不是单个提示词：

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer
from opik.evaluation.metrics import LevenshteinRatio

# Define both prompts in the workflow
prompts = {
    "analyze": ChatPrompt(
        system="You are an analysis assistant. Extract key information from the input.",
        user="{text}",
        model="gpt-4o-mini"
    ),
    "respond": ChatPrompt(
        system="You are a response assistant. Generate a helpful response based on the analysis.",
        user="Analysis: {analysis}\n\nOriginal question: {text}",
        model="gpt-4o-mini"
    ),
}

optimizer = MetaPromptOptimizer(model="openai/gpt-4o")
result = optimizer.optimize_prompt(
    prompt=prompts,  # Pass dict of prompts
    agent=AnalyzeRespondAgent(),  # Pass an instance of your custom agent
    dataset=dataset,
    metric=levenshtein_ratio,
    max_trials=5,
    n_samples=50
)

result.display()
```

优化器会优化字典中的所有提示词，尝试不同组合以提升表现。

> **注意**
>
> 提示词字典的键（如 "analyze" 和 "respond"）用于标识要优化哪个提示词。优化器可以优化全部提示词，也可以根据 `optimize_prompts` 参数只优化其中一部分。

## 关键实现细节

### invoke_agent() 方法签名

所有 `OptimizableAgent` 子类都必须实现 `invoke_agent()`：

```python wordWrap
def invoke_agent(
    self,
    prompts: dict[str, ChatPrompt],
    dataset_item: dict[str, Any],
    allow_tool_use: bool = False,
    seed: int | None = None,
) -> str:
    # Your implementation here
    return response_string
```

**参数：**

* `prompts`：将提示词名称映射到 `ChatPrompt` 对象的字典
* `dataset_item`：用于格式化提示词消息的数据集行
* `allow_tool_use`：是否允许执行工具（用于工具调用类提示词）
* `seed`：可选随机种子，用于结果复现

**返回：** 一个字符串输出，将由你的指标函数评分。

### 从提示词中提取消息

使用 `ChatPrompt.get_messages()` 结合数据集值格式化提示词：

```python wordWrap
messages = prompt.get_messages(dataset_item)
# Returns list of message dicts: [{"role": "system", "content": "..."}, ...]
```

对于多提示词工作流，在调用 `get_messages()` 时可传入额外上下文：

```python wordWrap
# Pass intermediate results to subsequent prompts
context = {**dataset_item, "intermediate_result": some_value}
messages = prompt.get_messages(context)
```

### 最佳实践

* **错误处理**：执行失败时返回有意义的错误信息
* **模型参数**：为保持一致，遵循 `prompt.model` 和 `prompt.model_kwargs`
* **可复现性**：调用 LLM 时使用 `seed` 参数
* **Opik 追踪**：基类会自动处理追踪，但你可以通过 `self.trace_metadata` 添加自定义元数据

## 完整示例

### 使用 ChatPrompt 的单提示词（默认）

```python wordWrap
from opik_optimizer import ChatPrompt, EvolutionaryOptimizer
from opik_optimizer.datasets import hotpot
from opik.evaluation.metrics import LevenshteinRatio

dataset = hotpot(count=300)

def metric(dataset_item, llm_output):
    return LevenshteinRatio().score(
        reference=dataset_item["answer"], 
        output=llm_output
    )

prompt = ChatPrompt(
    system="You are a helpful assistant.",
    user="{question}",
    model="openai/gpt-4o-mini"
)

optimizer = EvolutionaryOptimizer(
    model="openai/gpt-4o-mini",
    population_size=5,
    num_generations=3
)

result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    n_samples=50
)

result.display()
```

### 多提示词工作流

```python wordWrap
from typing import Any
from opik_optimizer import ChatPrompt, OptimizableAgent, HRPO
from opik.evaluation.metrics import LevenshteinRatio
from opik_optimizer.datasets import hotpot
from openai import OpenAI

class TwoStepAgent(OptimizableAgent):
    def __init__(self, model: str = "gpt-4o-mini"):
        super().__init__()
        self.model = model
        self.client = OpenAI()

    def invoke_agent(
        self,
        prompts: dict[str, ChatPrompt],
        dataset_item: dict[str, Any],
        allow_tool_use: bool = False,
        seed: int | None = None,
    ) -> str:
        # First step
        step1_prompt = prompts["step1"]
        step1_messages = step1_prompt.get_messages(dataset_item)
        step1_response = self.client.chat.completions.create(
            model=self.model,
            messages=step1_messages,
            seed=seed,
        )
        step1_result = step1_response.choices[0].message.content

        # Second step uses result from first step
        step2_prompt = prompts["step2"]
        step2_context = {**dataset_item, "step1_result": step1_result}
        step2_messages = step2_prompt.get_messages(step2_context)
        step2_response = self.client.chat.completions.create(
            model=self.model,
            messages=step2_messages,
            seed=seed,
        )
        
        return step2_response.choices[0].message.content

# Define multi-prompt workflow
prompts = {
    "step1": ChatPrompt(
        system="Analyze the question and identify key information.",
        user="{question}",
        model="gpt-4o-mini"
    ),
    "step2": ChatPrompt(
        system="Answer the question based on the analysis.",
        user="Question: {question}\n\nAnalysis: {step1_result}",
        model="gpt-4o-mini"
    ),
}

dataset = hotpot(count=300)

def metric(dataset_item, llm_output):
    return LevenshteinRatio().score(
        reference=dataset_item["answer"], 
        output=llm_output
    )

optimizer = HRPO(
    model="openai/gpt-4o-mini",
    n_threads=2,
    max_parallel_batches=3
)

result = optimizer.optimize_prompt(
    prompt=prompts,
    agent=TwoStepAgent(),
    dataset=dataset,
    metric=metric,
    max_trials=5,
    n_samples=50
)

result.display()
```

> **信息**
>
> 进阶的多提示词示例见 `sdks/opik_optimizer/benchmarks/agents/hotpot_multihop_agent.py`，其中实现了一个包含 Wikipedia 搜索的复杂多跳检索流水线。

## 后续步骤

* 浏览[优化算法](../algorithms/overview.md)以选择合适的优化器
* 了解[定义数据集](define_datasets.md)与[指标](define_metrics.md)
* 查看 `sdks/opik_optimizer/scripts/llm_frameworks/` 中的框架特定示例