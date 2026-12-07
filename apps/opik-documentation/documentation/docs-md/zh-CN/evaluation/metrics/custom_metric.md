> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义指标

> 说明如何创建自己的指标，以便在 Opik 的评估平台中使用

# 自定义指标

Opik 允许你定义自己的自定义指标，当你需要的指标尚未开箱即用时，这一点尤为重要。

## 何时创建自定义指标

在以下情况下，定义自己的指标尤为相关：

* 你有特定领域的目标
* 标准指标无法捕捉你需要的细微差别
* 你希望与业务 KPI 对齐
* 你正在试验新的评估方法

如果你想编写 LLM 作为评审的指标，可以使用 [G-Eval 指标](g_eval.md)，或从头创建自己的指标。

## 编写自己的自定义指标

要定义自定义指标，需要继承 `BaseMetric` 类并实现 `score` 方法以及可选的 `ascore` 方法：

```python wordWrap
from typing import Any

from opik.evaluation.metrics import base_metric, score_result
from opik.message_processing.emulation.models import SpanModel


class MyCustomMetric(base_metric.BaseMetric):
    def __init__(self, name: str):
        super().__init__(name)

    def score(self, input: str, output: str, task_span: SpanModel, **ignored_kwargs: Any) -> score_result.ScoreResult:
        # Add your logic here
        
        return score_result.ScoreResult(
            value=0,
            name=self.name,
            reason="Optional reason for the score"
        )
```

score 方法可以访问以下参数：

1. 扁平化的数据集项：如果你的数据集项格式为 `{"input": "...", "expected_output": "..."}`，
   score 方法将接收 `input` 和 `expected_output` 参数。
2. 任务输出：如果你的任务输出格式为 `{"output": "..."}`，score 方法将接收
   一个 `output` 参数。
3. 任务 Span：如果你定义了名为 `task_span` 的参数，我们会将完整的评估任务
   Trace 传递给你的 score 方法。如果你不需要访问轨迹数据，建议不要
   定义 `task_span` 参数。

`score` 方法应返回一个 `ScoreResult` 对象。`ascore` 方法是可选的，可用于
在需要时进行异步计算。

> **提示**
>
> 你也可以在自定义指标中返回一个 `ScoreResult` 对象列表。当你希望
> 为给定的输入-输出对返回多个分数时，这会很有用。

现在你可以使用自定义指标为 LLM 输出打分：

```python wordWrap
metric = MyCustomMetric()

metric.score(input="What is the capital of France?", output="Paris")
```

此外，该指标现在可以在 `evaluate` 函数中使用，具体说明见：[评估 LLM](../advanced/evaluate_your_llm.md)。

### 示例：在自定义指标中访问轨迹数据

你可以使用 `task_span` 参数在自定义指标中访问轨迹数据。

```python wordWrap
from opik.evaluation.metrics import base_metric, score_result
from opik.message_processing.emulation.models import SpanModel

class MyCustomMetric(base_metric.BaseMetric):
    def __init__(self, name: str):
        super().__init__(name)

    def score(self, task_span: SpanModel, **ignored_kwargs: Any) -> score_result.ScoreResult:
        # Add your logic here

        return score_result.ScoreResult(
            value=0,
            name=self.name,
            reason="Optional reason for the score"
        )
```

> **提示**
>
> 为了访问完整的轨迹数据，请确保你的评估任务已与 Opik 的追踪功能集成。
> 你可以在 [评估智能体轨迹](../advanced/evaluate_agent_trajectory.md) 指南中
> 进一步了解如何评估智能体轨迹。

### 示例：使用 OpenAI 模型创建指标

你可以通过创建一个继承 `BaseMetric` 类并实现 `score` 方法的类来实现自己的自定义指标。

```python wordWrap
import json
from typing import Any

from openai import OpenAI
from opik.evaluation.metrics import base_metric, score_result


class LLMJudgeMetric(base_metric.BaseMetric):
    def __init__(self, name: str = "Factuality check", model_name: str = "gpt-4o"):
        super().__init__(name)
        self.llm_client = OpenAI()
        self.model_name = model_name
        self.prompt_template = """
        You are an impartial judge evaluating the following claim for factual accuracy.
        Analyze it carefully and provide a binary score: true if the claim is accurate,
        false if it is inaccurate or contains errors. The format of your response
        should be a JSON object with no additional text or backticks.

        The format of your response should be a JSON object with no additional text or backticks that follows the format:
        {{
            "score": <true or false>
        }}

        Claim to evaluate: {output}

        Response:
        """

    def score(self, output: str, **ignored_kwargs: Any) -> score_result.ScoreResult:
        """
        Score the output of an LLM.

        Args:
            output: The output of an LLM to score.
            **ignored_kwargs: Any additional keyword arguments. This is important so that the metric can be used in the `evaluate` function.
        """
        # Construct the prompt based on the output of the LLM
        prompt = self.prompt_template.format(output=output)

        # Generate and parse the response from the LLM
        response = self.llm_client.chat.completions.create(
            model=self.model_name,
            messages=[{"role": "user", "content": prompt}]
        )
        response_dict = json.loads(response.choices[0].message.content)

        # Parse the response and convert to integer for logging
        response_score = (
            response_dict["score"]
            if isinstance(response_dict["score"], bool)
            else str(response_dict["score"]).strip().lower() == "true"
        )

        return score_result.ScoreResult(
            name=self.name,
            value=response_score
        )
```

然后你可以使用该指标为 LLM 输出打分：

```python wordWrap
metric = LLMJudgeMetric()

metric.score(output="Paris is the capital of France")
```

在这个示例中，我们使用 OpenAI Python 客户端调用 LLM。你不必使用 OpenAI Python 客户端，可以将上面的代码示例改为使用任何你有权限访问的 LLM 客户端。

### 示例：添加对多个 LLM 提供商的支持

为了支持广泛的 LLM 提供商，我们建议使用 `litellm` 库来调用你的 LLM。这样你无需维护自定义 LLM 客户端，即可支持数百个模型。

Opik 提供了一个 `LitellmChatModel` 类，它封装了 `litellm` 库，可用于你的自定义指标：

```python wordWrap
import json
from typing import Any

from opik.evaluation.metrics import base_metric, score_result
from opik.evaluation import models


class LLMJudgeMetric(base_metric.BaseMetric):
    def __init__(self, name: str = "Factuality check", model_name: str = "gpt-4o"):
        super().__init__(name)

        self.llm_client = models.LiteLLMChatModel(model_name=model_name)

        self.prompt_template = """
        You are an impartial judge evaluating the following claim for factual accuracy. Analyze it carefully
        and respond with a number between 0 and 1: 1 if completely accurate, 0.5 if mixed accuracy, or 0 if inaccurate.
        Then provide one brief sentence explaining your ruling.

        The format of the your response should be a JSON object with no additional text or backticks that follows the format:
        {{
            "score": <score between 0 and 1>,
            "reason": "<reason for the score>"
        }}

        Claim to evaluate: {output}

        Response:
        """

    def score(self, output: str, **ignored_kwargs: Any) -> score_result.ScoreResult:
        """
        Score the output of an LLM.

        Args:
            output: The output of an LLM to score.
            **ignored_kwargs: Any additional keyword arguments. This is important so that the metric can be used in the `evaluate` function.
        """
        # Construct the prompt based on the output of the LLM
        prompt = self.prompt_template.format(output=output)

        # Generate and parse the response from the LLM
        response = self.llm_client.generate_string(input=prompt)

        response_dict = json.loads(response)

        return score_result.ScoreResult(
            name=self.name,
            value=response_dict["score"],
            reason=response_dict["reason"]
        )
```

然后你可以使用该指标为 LLM 输出打分：

```python wordWrap
metric = LLMJudgeMetric()

metric.score(output="Paris is the capital of France")
```

### 示例：创建返回多个分数的指标

你可以实现一个返回多个分数的指标，在评估中使用时，这些分数会在 UI 中显示为单独的列。

为此，请将你的 `score` 方法设置为返回一个 `ScoreResult` 对象列表。

```python wordWrap
from typing import Any, List

from opik.evaluation.metrics import base_metric, score_result

class MultiScoreCustomMetric(base_metric.BaseMetric):
    def __init__(self, name: str):
        super().__init__(name)

    def score(self, input: str, output: str, **ignored_kwargs: Any) -> List[score_result.ScoreResult]:
        # Add your logic here

        return [score_result.ScoreResult(
            value=0,
            name=self.name,
            reason="Optional reason for the score"
        ),
        score_result.ScoreResult(
            value=1,
            name=f"{self.name}-2",
            reason="Optional reason for the score"
        )]
```

### 示例：强制结构化输出

在上面的示例中，我们要求 LLM 以 JSON 对象响应。然而由于这不是强制性的，LLM 有可能返回非结构化的响应。为了避免这种情况，你可以使用 `litellm` 库强制结构化输出。这将使我们的自定义指标更健壮，且更不易失败。

为此，我们在 `LLMJudgeBinaryResult` 类中定义期望从 LLM 获得的响应格式，并将其传递给 LiteLLM 客户端：

```python wordWrap
import json
from pydantic import BaseModel
from typing import Any

from opik.evaluation.metrics import base_metric, score_result
from opik.evaluation import models

class LLMJudgeBinaryResult(BaseModel):
    score: bool
    reason: str

class LLMJudgeMetric(base_metric.BaseMetric):
    def __init__(self, name: str = "Factuality check", model_name: str = "gpt-4o"):
        super().__init__(name)
        self.llm_client = models.LiteLLMChatModel(model_name=model_name)
        self.prompt_template = """
        You are an impartial judge evaluating the following claim for factual accuracy. Analyze it carefully and provide a binary score: true if the claim is accurate, false if it is inaccurate or contains errors. Then provide one brief sentence explaining your ruling.

         The format of the your response should be a json with no backticks that returns:

        {{
            "score": <true or false>,
            "reason": "<reason for the score>"
        }}

        Claim to evaluate: {output}

        Response:
        """

    def score(self, output: str, **ignored_kwargs: Any) -> score_result.ScoreResult:
        """
        Score the output of an LLM.

        Args:
            output: The output of an LLM to score.
            **ignored_kwargs: Any additional keyword arguments. This is important so that the metric can be used in the `evaluate` function.
        """
        # Construct the prompt based on the output of the LLM
        prompt = self.prompt_template.format(output=output)

        # Generate and parse the response from the LLM
        response = self.llm_client.generate_string(input=prompt, response_format=LLMJudgeBinaryResult)
        response_dict = json.loads(response)

        return score_result.ScoreResult(
            name=self.name,
            value=response_dict["score"],
            reason=response_dict["reason"]
        )
```

与上一个示例类似，然后你可以使用该指标为 LLM 输出打分：

```python wordWrap
metric = LLMJudgeMetric()

metric.score(output="Paris is the capital of France")
```

## 使用 G-Eval 创建自定义指标

[G-eval](g_eval.md) 允许你为指标指定一组标准，它将使用思维链（Chain of Thought）提示技术创建一些评估步骤并返回一个分数。
你可以在[此处](g_eval.md)进一步了解这个进阶指标。

要使用 G-Eval，你需要指定任务介绍和评估标准：

```python wordWrap
from opik.evaluation.metrics import GEval

metric = GEval(
    task_introduction="You are an expert judge tasked with evaluating the faithfulness of an AI-generated answer to the given context.",
    evaluation_criteria="""
        The OUTPUT must not introduce new information beyond what's provided in the CONTEXT.
        The OUTPUT must not contradict any information given in the CONTEXT.

        Return only a score between 0 and 1.
    """,
)
```

## 自定义对话指标

要评估多轮对话和对话系统，你需要专门的对话指标。这类指标评估整个对话线程，而非单个输入-输出对。

请参阅[自定义对话指标指南](custom_conversation_metric.md)，了解如何创建自定义对话指标。

## 在生产环境中使用自定义指标

自定义指标并不局限于离线评估。一旦自定义指标为你的生产 Trace 打分，你就可以在 Opik 仪表盘中监控它，并像 Opik 内置指标一样为其设置[告警](../../production/alerts/alerts.md)。告警按反馈分数*名称*设置阈值，任何记录到项目中的分数都符合条件 —— Opik 不关心是哪个系统产生的分数。

有两种方法可以将指标的分数写入生产 Trace。

### 将其作为在线评估规则运行

自定义 LLM 作为评审指标和自定义 Python 代码指标可以自动针对生产 Trace 和线程运行。每个指标都会以你为规则指定名称写入一个反馈分数。参见[在线评估规则](../../production/online-evaluation/rules.md)。

### 在自有流水线中打分并推送结果

将你的指标代码放在任何你方便的位置 —— 你的应用、计划的定时任务、你的 CI —— 并自行将分数附加到 Trace、Span 或线程上：

```python wordWrap
metric = MyCustomMetric()
result = metric.score(input=..., output=...)

client.log_traces_feedback_scores(
    [{"id": trace_id, "name": "policy_compliance", "value": result.value, "reason": result.reason}]
)
```

`log_spans_feedback_scores` 和 `log_threads_feedback_scores` 对 Span 和线程执行相同操作，`opik_context.update_current_trace(feedback_scores=[...])` 可在被追踪的函数内内联使用。在其他语言中，请使用 `PUT /v1/private/traces/feedback-scores` REST 端点。

当你希望完全控制指标逻辑、所使用的模型（如果有）及其成本时，请使用此路径。

### 对分数设置告警

当分数开始流入后，使用 **Trace feedback score threshold** 触发器（对话级指标使用 **Thread feedback score threshold**）创建告警，并在 **Feedback Score Name** 下选择你的指标名称。

> **注意**
>
> 只有当至少一个具有该名称的分数被记录到项目后，该分数名称才会出现在 **Feedback Score Name** 下拉列表中。如果你刚刚定义了自定义指标，请先记录一个分数再创建告警。

需要注意两点：

* **分数必须附加到 Trace、Span 或线程上。** 作为实验一部分纯离线计算的指标（通过 `evaluate()`）无法设置阈值 —— 与实验相关的唯一告警事件是 `experiment:finished`，它仅报告完成状态，不携带阈值。
* **将告警的时间窗口设置得比你的打分频率更宽。** 告警比较窗口内的*平均*分数，不包含任何分数的窗口会被跳过而不会触发。一个每晚批量打分的任务搭配一小时窗口将很少触发。

## 后续步骤

创建自定义指标只是为你的 LLM 应用构建全面评估系统的开始。在本指南中，你学习了如何使用不同的方法创建自定义指标，从简单的指标到复杂的 LLM 作为评审实现，包括用于多轮对话评估的专门对话线程指标。

接下来，你可以：

* **评估你的 LLM 应用**，遵循[评估你的 LLM 应用](../advanced/evaluate_your_llm.md)指南
* **评估对话线程**，使用 [Evaluate Threads 指南](../evaluate_threads.md)
* **探索内置指标**，参见[指标概览](overview.md)
* **在生产环境中为自定义指标设置告警**，使用[反馈分数告警](../../production/alerts/alerts.md#基于自定义指标告警)