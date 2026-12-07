> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 工具优化（MCP 与函数调用）

> 了解如何针对使用 MCP（Model Context Protocol）工具与函数调用能力的提示词进行优化，适用于所有受支持的优化器。

工具优化是一项专门功能，可用于优化使用外部工具与 Model Context Protocol（MCP）的提示词。除 `FewShotBayesianOptimizer`、`ParameterOptimizer` 和 `GepaOptimizer` **之外**，所有优化器都支持该能力。

## 什么是工具优化？

工具优化将传统提示词优化扩展到了包含以下内容的提示词：

* **MCP 工具** - 用于外部集成的 Model Context Protocol 工具
* **工具 Schema** - 结构化的工具定义与参数
* **多步骤工作流** - 涉及多个工具的复杂智能体工作流

工具优化**不会**改变工具名称或 Schema。它更新的是：

* 工具**描述**
* 工具**参数描述**

> **注意**
>
> **重要区别：** 许多优化器（包括 GEPA、MetaPrompt 等）可以优化**使用工具的智能体**——
> 这意味着优化的是那些可访问函数调用或外部工具的智能体的提示词。然而，**真正的工具优化**
> （即优化工具描述与参数描述）是一项独立能力，可在受支持的优化器中通过 `optimize_tools=True` 启用。

> **注意**
>
> **工具优化为何重要：**
>
> 传统提示词优化聚焦于文本提示词，但现代 AI 应用往往需要：
>
> * 与外部 API 和服务集成
> * 通过函数调用进行结构化数据处理
> * 借助工具使用完成复杂的多步骤推理
> * 基于上下文动态选择工具 工具优化可确保这些复杂提示词
>   能够像简单文本提示词一样得到改进。

## 支持的工具类型

### 1. 智能体函数调用（并非真正的工具优化）

许多优化器可以优化**使用函数调用的智能体**，但这与真正的工具优化不同。以下是 GEPA 优化器的一个示例：

```python wordWrap
from opik_optimizer import GepaOptimizer, ChatPrompt

# GEPA example: optimizing an agent with function calling
prompt = ChatPrompt(
    system="You are a helpful assistant. Use the search_wikipedia tool when needed.",
    user="{question}",
    tools=[
        {
            "type": "function",
            "function": {
                "name": "search_wikipedia",
                "description": "This function searches Wikipedia abstracts.",
                "parameters": {
                    "type": "object",
                    "properties": {
                        "query": {
                            "type": "string",
                            "description": "The term or phrase to search for."
                        }
                    },
                    "required": ["query"]
                }
            }
        }
    ],
    function_map={
        "search_wikipedia": lambda query: search_wikipedia(query, use_api=True)
    }
)

# GEPA optimizes the agent's prompt, not the tools themselves
optimizer = GepaOptimizer(model="gpt-5-nano")
result = optimizer.optimize_prompt(prompt=prompt, dataset=dataset, metric=metric)
```

> **注意**
>
> 这是**智能体优化**（优化使用工具的智能体的提示词），而不是**工具优化**（优化
> 工具本身）。

### 2. MCP（Model Context Protocol）工具

**真正的工具优化**适用于受支持优化器中的 MCP 工具和函数调用工具。MCP 工具为外部集成提供标准化接口：

```python wordWrap
# MCP tool optimization example
# See scripts/litellm_metaprompt_context7_remote_example.py for a working example

from opik_optimizer import MetaPromptOptimizer

# MCP tools are configured as OpenAI-style entries (local or remote)
optimizer = MetaPromptOptimizer(model="gpt-5-nano")

# Any supported optimizer works here (e.g., HRPO, Evolutionary, MetaPrompt).
```

> **注意**
>
> MCP 工具优化：
>
> * 除 FewShotBayesianOptimizer、ParameterOptimizer 和 GepaOptimizer **之外**，所有优化器均支持
> * 可运行示例见 `scripts/litellm_metaprompt_context7_remote_example.py`

## 工具优化如何工作

受支持的优化器通过专门的优化流程处理支持工具的提示词：

### 1. 工具感知分析

优化器分析：

* **工具 Schema** - 理解可用的函数及其参数
* **工具使用模式** - 提示词中工具的典型调用方式
* **工具依赖关系** - 不同工具之间的关联
* **上下文需求** - 工具有效运行所需的信息

### 2. 提示词与工具集成的优化

优化器可以改进：

* **工具选择逻辑** - 更明确地说明何时使用哪个工具
* **参数格式化** - 更清晰地指导如何构造工具输入
* **错误处理** - 处理工具失败或边界情况的说明
* **工具链式调用** - 优化多步骤工具工作流

### 3. 上下文增强

工具优化还会改进：

* **输入校验** - 校验工具输入的更佳提示词
* **输出处理** - 处理工具输出的说明
* **回退策略** - 工具不可用时的替代方案

## 示例：优化研究助手

下面来看工具优化如何作用于一个使用多个工具的研究助手：

```python wordWrap
from opik_optimizer import MetaPromptOptimizer, ChatPrompt
from opik.evaluation.metrics import LevenshteinRatio

# Define a research assistant prompt with tools
research_prompt = ChatPrompt(
    messages=[
        {
            "role": "system",
            "content": """You are a research assistant. When given a research question:
1. Search for relevant information using the search tool
2. Analyze the results using the analysis tool
3. Provide a comprehensive answer based on your findings

Always cite your sources and be thorough in your research."""
        },
        {
            "role": "user",
            "content": "{research_question}"
        }
    ],
    tools=[
        {
            "type": "function",
            "function": {
                "name": "search_academic_database",
                "description": "Search academic papers and research",
                "parameters": {
                    "type": "object",
                    "properties": {
                        "query": {"type": "string"},
                        "year_range": {"type": "string"},
                        "max_results": {"type": "integer"}
                    }
                }
            }
        },
        {
            "type": "function",
            "function": {
                "name": "analyze_text",
                "description": "Analyze and summarize text content",
                "parameters": {
                    "type": "object",
                    "properties": {
                        "text": {"type": "string"},
                        "analysis_type": {"type": "string"}
                    }
                }
            }
        }
    ]
)

# Initialize the optimizer
optimizer = MetaPromptOptimizer(
    model="openai/gpt-5-nano"
)

# Define evaluation metric
def research_quality_metric(dataset_item, llm_output):
    return LevenshteinRatio().score(
        reference=dataset_item['expected_answer'],
        output=llm_output
    )

# Run optimization
result = optimizer.optimize_prompt(
    prompt=research_prompt,
    dataset=research_dataset,
    metric=research_quality_metric,
    n_samples=100,
    max_trials=5
)

print("Optimized prompt with tools:")
print(result.prompt)
```

## 工具优化最佳实践

### 1. 工具 Schema 设计

* **清晰的描述** - 为每个工具提供详细描述
* **完整的参数** - 包含所有必要参数及其类型
* **使用示例** - 在有助于理解时于工具描述中加入示例
* **错误处理** - 定义预期的错误情况与响应

### 2. 提示词结构

* **工具介绍** - 向模型清楚说明可用的工具
* **使用准则** - 给出何时以及如何使用工具的具体说明
* **输出格式** - 明确应如何处理工具输出
* **回退说明** - 定义工具失败时的处理方式

### 3. 评估考量

* **工具使用指标** - 不仅衡量最终输出质量，也衡量工具使用效果
* **多步骤评估** - 评估基于工具的工作流中的每个步骤
* **错误率跟踪** - 监控工具失败率与恢复策略
* **上下文保持** - 确保在多次工具调用间保持重要上下文

## 限制与注意事项

### 当前限制

* **优化器覆盖范围** - `FewShotBayesianOptimizer` 或 `ParameterOptimizer` 不支持工具优化
* **工具复杂度** - 极为复杂的工具工作流可能需要手动优化
* **工具可用性** - 优化假定评估期间工具可用
* **Schema 变更** - 工具 Schema 的修改可能需要重新优化

### 性能考量

* **评估成本** - 支持工具的提示词在评估时需要更多 LLM 调用
* **工具延迟** - 外部工具调用可能拖慢优化速度
* **资源占用** - 复杂的工具工作流可能需要大量计算资源

## 未来路线图

工具优化是活跃的开发领域。计划中的改进包括：

* **工具专用指标** - 针对工具使用的专门评估指标
* **自动化工具发现** - 自动检测并优化工具使用模式
* **工具性能优化** - 不仅优化提示词，也优化工具使用效率

## 快速上手

要开始优化支持工具的提示词：

1. **选择受支持的优化器** - 除 FewShotBayesianOptimizer 和 ParameterOptimizer 之外的任意优化器
2. **定义你的工具** - 创建带完整描述的清晰工具 Schema
3. **组织提示词** - 包含清晰的使用工具说明
4. **准备评估数据** - 确保数据集包含工具使用场景
5. **运行优化** - 使用标准优化流程处理支持工具的提示词

> **信息**
>
> **需要帮助？**
>
> 如有关于工具优化的问题，请在
> [GitHub](https://github.com/comet-ml/opik/issues) 上提出，或查阅
> [MetaPrompt 优化器文档](metaprompt_optimizer.md) 了解详细配置选项。

## 参考资料

* [MetaPrompt 优化器文档](metaprompt_optimizer.md)
* [优化工具（MCP）](../optimization/optimize_tools.md)
* [Model Context Protocol 规范](https://modelcontextprotocol.io/)