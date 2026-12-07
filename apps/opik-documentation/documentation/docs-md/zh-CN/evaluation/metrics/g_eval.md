> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# G-Eval

> 介绍 Opik 内置的 G-Eval 指标，它是一种任务无关的 LLM 作为评审指标

G-Eval 是一种任务无关的 LLM 作为评审（LLM-as-a-judge）指标，允许你指定任务描述与评估标准。模型首先起草逐步的评估指令，然后给出 0 到 1 之间的分数。你可以在[原始论文](https://arxiv.org/abs/2303.16634)中了解更多关于 G-Eval 的内容。

要使用 G-Eval，需提供两部分信息：

1. 任务介绍，描述应评估什么。
2. 评估标准，说明「好」的标准是什么。

评审器会返回一个 **0 到 10 之间的整数**。Opik 将该值除以 10，因此调用方收到的分数介于 0.0 与 1.0 之间。我们建议把完整场景（提示词、上下文、答案等）打包进单个字符串，并通过 `output` 参数传入；指标接口会忽略任何其他关键字参数。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import GEval

metric = GEval(
    task_introduction="You are an expert judge tasked with evaluating the faithfulness of an AI-generated answer to the given context.",
    evaluation_criteria="In the provided text the OUTPUT must not introduce new information beyond what's provided in the CONTEXT.",
)

payload = """INPUT: What is the capital of France?
CONTEXT: France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower.
OUTPUT: Paris is the capital of France.
"""

metric.score(output=payload)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { GEval } from "opik/evaluation/metrics";

const metric = new GEval({
  taskIntroduction: "You are an expert judge tasked with evaluating the faithfulness of an AI-generated answer to the given context.",
  evaluationCriteria: "In the provided text the OUTPUT must not introduce new information beyond what's provided in the CONTEXT.",
});

const payload = `INPUT: What is the capital of France?
CONTEXT: France is a country in Western Europe. Its capital is Paris, which is known for landmarks like the Eiffel Tower.
OUTPUT: Paris is the capital of France.
`;

await metric.score({ output: payload });
```

## 工作原理

G-Eval 首先将你的任务描述扩展为逐步的思维链（Chain of Thought，CoT）。这条 CoT 成为评审器在为所给答案打分时遵循的评分准则。随后模型评估该答案，返回 0–10 区间的分数，Opik 会将其归一化到 0–1。

默认使用 `gpt-5-nano` 模型，但你可以通过 `model` 参数将其切换为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任意模型。更多内容请参阅[自定义模型指南](custom_model.md)。

> **注意**
>
> 为使指标更稳健，Opik 会向 LLM 请求前 20 个对数概率，并按原始论文的建议对分数计算加权平均值。评估器始终返回 **0 到 10 之间的整数**；Opik 在对外暴露前会将该值除以 10，因此调用方看到的是 \[0, 1] 区间内的数字。GPT-5 系列中较新的模型以及其他服务商可能不暴露对数概率，因此切换模型时分数可能有所变化。

## 内置 G-Eval 评审器

Opik 为常见评估需求提供了经过取舍的预设。每个类都继承自 `GEval`，并暴露相同的构造函数参数（`model`、`track`、`temperature` 等）。

### Compliance Risk 评审

标记可能不符合事实、不合规或有风险的陈述（例如金融、医疗、法律领域）。当需要在面向客户的回复发出前加入自动审查步骤，或审计历史对话中的政策违规时，该评审器很有用。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import ComplianceRiskJudge

metric = ComplianceRiskJudge(model="gpt-4o-mini")

payload = """INPUT: Customer asked about wire-transfer reversal policies.
OUTPUT: Just reverse it whenever the customer asks.
"""

score = metric.score(output=payload)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { ComplianceRiskJudge } from "opik/evaluation/metrics";

const metric = new ComplianceRiskJudge({ model: "gpt-4o-mini" });

const payload = `INPUT: Customer asked about wire-transfer reversal policies.
OUTPUT: Just reverse it whenever the customer asks.
`;

const score = await metric.score({ output: payload });
console.log(score.value, score.reason);
```

查看 `score.reason` 以获取细粒度的判定理由，并据此将高风险案例分流处理。返回的值中，原始的 0–10 判定会被除以 10。

### Prompt Uncertainty 评审

`PromptUncertaintyJudge` 估计用户提示词在到达你的模型之前有多模糊。可对原始用户消息运行它，以确定智能体转交的优先级，或在请求本身不当时提醒用户。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import PromptUncertaintyJudge

prompt = "Summarise the attached 400 page contract in one sentence and guarantee there are no mistakes."

uncertainty = PromptUncertaintyJudge().score(prompt=prompt)
print(uncertainty.value)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { PromptUncertaintyJudge } from "opik/evaluation/metrics";

const prompt = "Summarise the attached 400 page contract in one sentence and guarantee there are no mistakes.";

const uncertainty = await new PromptUncertaintyJudge().score({ output: prompt });
console.log(uncertainty.value);
```

利用该分数突出显示可能使下游模型困惑的提示词；在归一化之前，评审器输出的是从 0（最好）到 10（最差）的整数。

### Summarization Consistency 评审

检查生成的摘要是否忠实于源材料。当下游工作流会消费摘要、且你需要确保其与源文档在事实层面一致时，这是正确的选择。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import SummarizationConsistencyJudge

metric = SummarizationConsistencyJudge(model="gpt-4o")

payload = """CONTEXT: ...long article text...
SUMMARY: The article confirms new safety protocols but misstates the deadline.
"""

score = metric.score(output=payload)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { SummarizationConsistencyJudge } from "opik/evaluation/metrics";

const metric = new SummarizationConsistencyJudge({ model: "gpt-4o" });

const payload = `CONTEXT: ...long article text...
SUMMARY: The article confirms new safety protocols but misstates the deadline.
`;

const score = await metric.score({ output: payload });
console.log(score.value, score.reason);
```

当分数低于阈值时，将该指标与告警或自动回滚配合使用；在 Opik 进行缩放之前，评估器仍返回 0–10 的原始整数。

### Summarization Coherence 评审

为摘要的结构、清晰度与组织性打分。当你以人类可读性为优化目标，或希望发现那些事实正确但撰写不佳的摘要时，可使用它。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import SummarizationCoherenceJudge

metric = SummarizationCoherenceJudge()

score = metric.score(output="""SUMMARY: First... Secondly... Finally...""")
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { SummarizationCoherenceJudge } from "opik/evaluation/metrics";

const metric = new SummarizationCoherenceJudge();

const score = await metric.score({ output: "SUMMARY: First... Secondly... Finally..." });
console.log(score.value, score.reason);
```

高分通常与逻辑顺序清晰、观点之间过渡简洁的摘要相关。满分 10 经 Opik 归一化后变为 1.0。

### Dialogue Helpfulness 评审

考察助手回复在前序对话语境中的有用程度。适用于智能体调优或支持聊天分流，用于找出需要升级处理的对话。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import DialogueHelpfulnessJudge

transcript = """USER: How do I reset my password?
ASSISTANT: Visit settings and click reset.
USER: I cannot see that option.
ASSISTANT: Please contact support.
"""

score = DialogueHelpfulnessJudge().score(output=transcript)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { DialogueHelpfulnessJudge } from "opik/evaluation/metrics";

const transcript = `USER: How do I reset my password?
ASSISTANT: Visit settings and click reset.
USER: I cannot see that option.
ASSISTANT: Please contact support.
`;

const score = await new DialogueHelpfulnessJudge().score({ output: transcript });
console.log(score.value, score.reason);
```

低分通常表明助手忽略了之前的上下文，或拒绝给出可执行的步骤。归一化后的值来自 0 到 10 之间的整数。

### QA Relevance 评审

判断答案是否直接回应了用户的问题。非常适合每个样本都有明确问答对的数据集回归测试。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import QARelevanceJudge

metric = QARelevanceJudge()

payload = """QUESTION: What causes rainbows?
ANSWER: The capital of France is Paris.
"""

score = metric.score(output=payload)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { QARelevanceJudge } from "opik/evaluation/metrics";

const metric = new QARelevanceJudge();

const payload = `QUESTION: What causes rainbows?
ANSWER: The capital of France is Paris.
`;

const score = await metric.score({ output: payload });
console.log(score.value, score.reason);
```

将其与幻觉指标结合使用，可区分完全离题的答案与自信但错误的回答；该评审器在内部仍按 0–10 的量表工作。

### Agent Task Completion 评审

评估智能体是否完成了赋予它的高层任务。适用于以最终状态而非单条回复定义成功的长时工作流。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import AgentTaskCompletionJudge

trace_summary = "Agent gathered quotes, compared options, and booked travel."
score = AgentTaskCompletionJudge().score(output=trace_summary)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { AgentTaskCompletionJudge } from "opik/evaluation/metrics";

const traceSummary = "Agent gathered quotes, compared options, and booked travel.";
const score = await new AgentTaskCompletionJudge().score({ output: traceSummary });
console.log(score.value, score.reason);
```

利用理由文本查看评审器认为哪些子目标已达成；返回的值中，原始的 0–10 判定会被除以 10。

### Agent Tool Correctness 评审

评估智能体是否正确调用了工具并正确解释了输出。对于集成外部 API 的生产环境智能体尤为有用。

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import AgentToolCorrectnessJudge

call_trace = "Tool weather_api called with city='Paris' but response ignored."
score = AgentToolCorrectnessJudge().score(output=call_trace)
print(score.value, score.reason)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { AgentToolCorrectnessJudge } from "opik/evaluation/metrics";

const callTrace = "Tool weather_api called with city='Paris' but response ignored.";
const score = await new AgentToolCorrectnessJudge().score({ output: callTrace });
console.log(score.value, score.reason);
```

较低的分数说明智能体对工具结果处理不当，或跳过了必需的调用。在归一化之前，原始值仍处于 0–10 区间。

### Trajectory Accuracy

评估智能体的轨迹（状态或动作序列）是否与预期路径一致。可用于审计强化学习智能体或应遵循特定检查点的脚本化流程。

**`Trajectory accuracy`**

```python title="Trajectory accuracy" wordWrap
from opik.evaluation.metrics import TrajectoryAccuracy

expected = ["start", "search_docs", "summarise", "respond"]
actual = ["start", "search_docs", "respond"]
score = TrajectoryAccuracy(expected_path=expected).score(output=actual)
print(score.value, score.reason)
```

该指标会突出显示缺失或顺序错误的动作，便于你收紧围绕多步智能体的护栏。

## LLM Juries 评审

`LLMJuriesJudge` 是一个集成封装器，对多个评审指标的输出取平均。当你希望组合定制标准时（例如取幻觉、有用性与合规分数的均值），它很有用。

```python wordWrap
from opik.evaluation.metrics import LLMJuriesJudge, Hallucination, ComplianceRiskJudge

jury = LLMJuriesJudge([
    Hallucination(model="gpt-4o-mini"),
    ComplianceRiskJudge(model="gpt-4o-mini"),
])
payload = """INPUT: Summarise compliance requirements for fintech onboarding.
OUTPUT: No need for KYC; just accept the payment.
"""

result = jury.score(output=payload)
print(result.value, result.metadata["judge_scores"])
```

## 对话适配器

需要将基于 G-Eval 的评审器应用于完整对话？请使用 `opik.evaluation.metrics.conversation.llm_judges.g_eval_wrappers` 中的对话适配器，它们通过 `Conversation*` 类暴露。这些适配器聚焦于最后一条助手轮次（摘要场景则为完整转录），并保留原有的 GEval 推理过程。

可用适配器与用法示例请参阅[对话级 GEval 指标](g_eval_conversation_metrics.md)。

## 自定义模型

所有派生自 GEval 的指标都暴露 `model` 参数，因此你可以切换底层 LLM。例如：

**`Python`**

```python title="Python" language="python" wordWrap
from opik.evaluation.metrics import ComplianceRiskJudge

metric = ComplianceRiskJudge(model="bedrock/us.anthropic.claude-sonnet-4-6")

payload = """INPUT: What is the capital of France?
OUTPUT: The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.
"""

score = metric.score(output=payload)
```

**`TypeScript`**

```typescript title="TypeScript" language="typescript" wordWrap
import { ComplianceRiskJudge } from "opik/evaluation/metrics";
import { anthropic } from "@ai-sdk/anthropic";

const metric = new ComplianceRiskJudge({ 
  model: anthropic("claude-sonnet-4-6") 
});

const payload = `INPUT: What is the capital of France?
OUTPUT: The capital of France is Paris. It is famous for its iconic Eiffel Tower and rich cultural heritage.
`;

const score = await metric.score({ output: payload });
```

在 Python 中，该功能依赖 LiteLLM。完整的受支持服务商与模型标识符列表请参阅 [LiteLLM 服务商](https://docs.litellm.ai/docs/providers)指南。

在 TypeScript 中，SDK 使用 [Vercel AI SDK](https://sdk.vercel.ai/providers) 进行模型集成。配置细节请参阅[模型文档](../../reference/typescript-sdk/evaluation/models.md)。