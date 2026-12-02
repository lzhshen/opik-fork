> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 快速开始

> 安装 Agent Optimizer SDK，运行你的第一次优化，并在 10 分钟内检查结果。

**Opik Agent Optimizer 快速开始**为你提供从「hello world」到成功完成一次优化运行的最快路径。如果你已经走完主 [Opik 快速开始](../../quickstart.md)（追踪 + 评估），这里就是下一站——它在 `opik-optimizer` SDK 之上叠加能力，让你能够自动改进提示词与智能体。更偏好 UI 工作流？请改用 [Optimization Studio](optimization_studio.md)。

## 为什么使用 Opik Agent Optimizer？

* **生产级工作流** – 复用你已在 Opik 中拥有的数据集、指标与追踪。
* **多种策略** – 用一套 API 在 MetaPrompt、Hierarchical Reflective Prompt Optimizer (HRPO)、Evolutionary、GEPA 等之间切换。
* **深度分析** – 每轮试验都会记录到 Opik，让你可以检查提示词、工具调用与失败模式。

> **注意**
>
> 预计耗时：如果你已配置好 Python 和 Opik API key，**≤10 分钟**。

## 前置条件

* Python 3.10+
* Opik 账号
* 通过 LiteLLM 访问兼容 OpenAI 的 LLM（`OPENAI_API_KEY`、`ANTHROPIC_API_KEY` 等）

## 1. 安装并认证

```bash wordWrap
pip install --upgrade opik opik-optimizer
opik configure  # paste your API key
export OPIK_PROJECT_NAME="optimization-quickstart"
```

设置 `OPIK_PROJECT_NAME` 可确保所有 Trace、实验与优化运行都记录到同一个项目，而无需在每次 SDK 调用中传入 `project_name`。

## 2. 创建数据集与指标

```python wordWrap
import opik
from opik.evaluation.metrics import LevenshteinRatio

client = opik.Opik()
dataset = client.get_or_create_dataset(name="agent-opt-quickstart")
dataset.insert([
    {"question": "What is Opik?", "answer": "Opik is an LLM observability and optimization platform."},
    {"question": "How do I reduce hallucinations?", "answer": "Use evaluations and prompt optimization to enforce grounding."},
])

def answer_quality(item, output):
    metric = LevenshteinRatio()
    return metric.score(reference=item["answer"], output=output)
```

## 3. 运行优化器

```python wordWrap
from opik_optimizer import MetaPromptOptimizer, ChatPrompt

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a precise assistant."},
        {"role": "user", "content": "{question}"},
    ],
    model="openai/gpt-5-nano"  # The model your prompt runs on
)

optimizer = MetaPromptOptimizer(model="openai/gpt-5-nano")  # The model that improves your prompt
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=answer_quality,
    max_trials=3,
    n_samples=2,
)

result.display()
```

> **提示**
>
> **使用其他 LLM 提供商？** 优化器通过 LiteLLM 支持 OpenAI、Anthropic、Gemini、Azure、Ollama 以及 100 多个其他提供商。设置说明参见 [配置 LLM 提供商](optimization/configure_models.md)。

## 4. 检查结果

* 打开 [https://www.comet.com/opik](https://www.comet.com/opik)，或你的自托管 Opik URL。
* 在左侧导航中依次进入 **Development → Optimization runs**，然后选择你最新的运行。
* 查看优化进度图、试验表格以及每轮试验的 Trace，以判断是否上线新的提示词。

## 常见首次问题

### 提示词必须是 ChatPrompt 对象

从 `opik_optimizer` 导入 `ChatPrompt`，并在传给任何优化器之前包装你的 `messages` 列表。

### 认证失败

重新运行 `opik configure`，并确认账号具有 Agent Optimizer 访问权限。如果更换了机器，请复制 `~/.opik.config` 文件或重新输入 key。

### liteLLM 提供商错误

请确保运行脚本的同一个 shell 中已导出提供商 key（例如 `OPENAI_API_KEY`），并确认所选模型对该 key 已启用。

## 后续步骤

* 更偏好 notebook？启动 [Quickstart notebook](quickstart_notebook.md)。
* 深入了解 [定义数据集](optimization/define_datasets.md) 与 [定义指标](optimization/define_metrics.md)。
* 探索 [优化算法概览](algorithms/overview.md)，为你的工作负载挑选最佳策略。