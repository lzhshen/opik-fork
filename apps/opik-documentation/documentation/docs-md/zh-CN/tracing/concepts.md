> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 追踪核心概念

> 了解 Opik 追踪系统的核心概念，包括 Trace、Span 和线程，以及它们如何协同工作，为你的 LLM 应用提供全面的可观测性。

> **提示**
>
> 准备好开始记录了吗？前往 [记录 Trace](advanced/log_traces.md) 或 [记录智能体](advanced/log_agent_graphs.md)。

Opik 的追踪系统让你完整掌握 LLM 应用或智能体正在做的事情——每一次调用、每一个步骤、每一个中间结果。你需要理解三个构建块：

1. **Trace**：与 LLM 或智能体单次交互的完整执行路径
2. **Span**：Trace 中的单个操作或步骤
3. **线程**：一组相关 Trace 的集合，构成对话或多轮工作流

## Trace

**Trace** 表示与 LLM 或智能体单次交互的完整执行路径。可以把它理解为一次请求-响应周期内发生的一切的详细记录——输入、输出、耗时、token 用量以及所有中间步骤。

### 关键特征

* **唯一标识**：每个 Trace 都有唯一标识符，用于跟踪和引用
* **完整上下文**：理解交互过程中发生了什么所需的全部信息
* **耗时信息**：交互何时开始、何时结束，以及每个部分耗时多久
* **输入/输出数据**：发送给 LLM 的确切提示词以及收到的响应
* **元数据**：使用的模型、temperature 设置、自定义标签等

### 常见用途

* **调试**：当 LLM 产生意外输出时，检查 Trace 以了解哪里出了问题
* **性能分析**：通过分析 Trace 耗时定位慢操作
* **成本跟踪**：监控每次交互的 token 用量和成本
* **质量保证**：审查 Trace 以确保行为符合预期

## Span

**Span** 表示 Trace 中的单个操作或步骤。Trace 展示完整图景，而 Span 将其拆解为可度量的组成部分。Span 具有层级结构——可以包含其他 Span，在 Trace 内形成树状结构。

### 关键特征

* **层级结构**：Span 可以包含子 Span，在 Trace 内形成树
* **具体操作**：每个 Span 代表一个明确动作——一次 API 调用、一个函数、一次数据转换
* **精确耗时**：每个操作的开始和结束时间
* **自定义属性**：针对该操作的附加元数据

### 常见 Span 类型

* **LLM 调用**：对语言模型的单次请求
* **函数调用**：智能体内的工具或函数调用
* **数据处理**：数据的转换或操作
* **外部 API 调用**：对第三方服务的请求

### Span 层级示例

```
Trace: "Customer Support Chat"
├── Span: "Parse User Intent"
├── Span: "Query Knowledge Base"
│   ├── Span: "Search Vector Database"
│   └── Span: "Rank Results"
├── Span: "Generate Response"
│   ├── Span: "LLM Call: GPT-4"
│   └── Span: "Post-process Response"
└── Span: "Log Interaction"
```

## 线程

**线程**是一组相关 Trace 的集合，构成连贯的对话或多轮工作流。对于上下文会跨多次交互演进的聊天应用和智能体，线程至关重要。

### 关键特征

* **对话上下文**：维持多轮交互的流程
* **Trace 分组**：将相关 Trace 组织在单个线程标识符之下
* **时间顺序**：线程内的 Trace 按时间排序
* **跨 Trace 分析**：支持分析相关交互之间的模式

### 何时使用线程

* **聊天应用**：将一次对话中的所有消息分组
* **多步工作流**：跟踪跨越多次 LLM 调用的复杂过程
* **用户会话**：组织单个用户会话中的所有交互
* **智能体对话**：跟踪智能体与用户之间的完整交互

线程通过在 Trace 上设置 `thread_id` 来创建：

```python wordWrap
import opik

client = opik.Opik()
client.trace(
    name="chat-turn-1",
    thread_id="user-session-abc123",
    input={"message": "Hello"},
    output={"response": "Hi! How can I help?"},
)
```

## 最佳实践

### 定义清晰的 Trace 边界

Trace 应代表一次完整的用户交互或业务操作——而不是单个函数调用，也不是整个会话。

### 使用有意义的 Span 名称

描述性的 Span 名称能大幅降低调试难度。按 Span 的功能命名：`search_vector_db`、`call_gpt4`、`rank_results`。

### 为对话使用线程 ID

为同一对话或会话中的所有 Trace 分配一致的 `thread_id`。这对聊天应用尤为重要。

### 添加相关元数据

包含对分析有用的自定义属性——用户 ID、会话上下文、模型版本、实验名称。

### 谨慎处理敏感数据

避免在 Trace 中记录个人可识别信息（PII）或敏感业务数据。使用 Opik 的数据过滤能力保护敏感信息。

## 后续步骤

* [记录 Trace](advanced/log_traces.md) — 在应用中采集 Trace
* [记录智能体图](advanced/log_agent_graphs.md) — 用完整 Span 树追踪基于智能体的应用
* [标注 Trace](advanced/annotate_traces.md) — 为 Trace 添加分数和反馈
* [成本跟踪](advanced/cost_tracking.md) — 监控 token 用量和成本