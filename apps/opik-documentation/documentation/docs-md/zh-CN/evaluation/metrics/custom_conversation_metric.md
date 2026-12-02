> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义对话指标

> 了解如何创建用于评估多轮对话的自定义指标

# 自定义对话（多轮）指标

对话指标评估的是多轮对话，而非单个输入-输出对。这类指标对评估聊天机器人、对话式智能体以及任何多轮对话系统尤为有用。

## 理解对话格式

对话线程指标使用标准化的对话格式：

```python wordWrap
from typing import List
from typing_extensions import Required, TypedDict

# Type definition
class ConversationDict(TypedDict, total=False):
    role: Required[str]
    content: Required[str]
    context: List[str]  # only for context-aware metrics, see below

Conversation = List[ConversationDict]

# Example conversation
conversation = [
    {"role": "user", "content": "Hello! Can you help me?"},
    {"role": "assistant", "content": "Hi there! I'd be happy to help. What do you need?"},
    {"role": "user", "content": "I need information about Python"},
    {"role": "assistant", "content": "Python is a versatile programming language..."},
]
```

### 访问检索到的上下文

智能体消息可以携带一个额外的 `context` 键，用于保存回答所依据的内容，例如 RAG 流水线检索到的文档。该字段由 [`evaluate_threads`](../evaluate_threads.md) 的 `trace_context_transform` 参数填充。不需要它的指标会直接忽略它 —— 但请显式地使用 `role` 和 `content` 构建提示词，而不是把消息字典转成字符串，这样你未预料到的键就永远不会出现在评审模型面前：

```python wordWrap
from typing import Any

from opik.evaluation.metrics import score_result
from opik.evaluation.metrics.conversation import conversation_thread_metric, types


class GroundedAnswersMetric(conversation_thread_metric.ConversationThreadMetric):
    def __init__(self, name: str = "grounded_answers_score"):
        super().__init__(name)

    def score(self, conversation: types.Conversation, **kwargs: Any):
        answers = [msg for msg in conversation if msg["role"] == "assistant"]
        grounded = [msg for msg in answers if msg.get("context")]
        return score_result.ScoreResult(
            name=self.name,
            value=len(grounded) / len(answers) if answers else 0.0,
            reason=f"{len(grounded)} of {len(answers)} answers had retrieved context",
        )
```

## 创建自定义对话指标

要创建自定义对话指标，请继承 [`ConversationThreadMetric`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/ConversationThreadMetric.html) 并实现 `score` 方法：

```python wordWrap
from typing import Any
from opik.evaluation.metrics import score_result
from opik.evaluation.metrics.conversation import (
    ConversationThreadMetric,
    types as conversation_types,
)


class ConversationLengthMetric(ConversationThreadMetric):
    """
    A simple metric that counts the number of conversation turns.
    """

    def __init__(self, name: str = "conversation_length_score"):
        super().__init__(name)

    def score(
        self, conversation: conversation_types.Conversation, **kwargs: Any
    ) -> score_result.ScoreResult:
        """
        Score based on conversation length.
        
        Args:
            conversation: List of conversation messages with 'role' and 'content'.
            **kwargs: Additional arguments (ignored).
        """
        # Count assistant responses (each represents one conversation turn)
        num_turns = sum(1 for msg in conversation if msg["role"] == "assistant")
        
        return score_result.ScoreResult(
            name=self.name,
            value=num_turns,
            reason=f"Conversation has {num_turns} turns"
        )
```

## 进阶示例：LLM 作为评审的对话指标

要进行更复杂的评估，可以使用 LLM 来评判对话质量。当你需要细致评估对话的帮助性、连贯性或语气等属性时，这种模式尤为有用。

下面是一个评估助手回复质量的示例：

### 第 1 步：定义输出结构

```python wordWrap
import pydantic

class ConversationQualityScore(pydantic.BaseModel):
    """Schema for LLM judge output."""
    score_value: float  # Score between 0.0 and 1.0
    reason: str  # Explanation for the score

    __hash__ = object.__hash__
```

### 第 2 步：创建评估提示词

```python wordWrap
def create_evaluation_prompt(conversation: list) -> str:
    """
    Create a prompt that asks the LLM to evaluate conversation quality.
    """
    return f"""Evaluate the quality of the assistant's responses in this conversation.
Consider the following criteria:
1. Helpfulness: Does the assistant provide useful, relevant information?
2. Clarity: Are the responses clear and easy to understand?
3. Consistency: Does the assistant maintain context across turns?
4. Professionalism: Is the tone appropriate and respectful?

Return a JSON object with:
- score_value: A number between 0.0 (poor) and 1.0 (excellent)
- reason: A brief explanation of your assessment

Conversation:
{conversation}

Your evaluation (JSON only):
"""
```

### 第 3 步：实现指标

```python wordWrap
import logging
from typing import Optional, Union, Any
import pydantic

from opik import exceptions
from opik.evaluation.metrics import score_result
from opik.evaluation.metrics.conversation import (
    ConversationThreadMetric,
    types as conversation_types,
)
from opik.evaluation.metrics.llm_judges import parsing_helpers
from opik.evaluation.models import base_model, models_factory

LOGGER = logging.getLogger(__name__)


class ConversationQualityMetric(ConversationThreadMetric):
    """
    An LLM-as-judge metric that evaluates conversation quality.

    Args:
        model: The LLM to use as a judge (e.g., "gpt-4", "claude-sonnet-4-6").
               If None, uses the default model.
        name: The name of this metric.
        track: Whether to track the metric in Opik.
        project_name: Optional project name for tracking.
    """

    def __init__(
        self,
        model: Optional[Union[str, base_model.OpikBaseModel]] = None,
        name: str = "conversation_quality_score",
        track: bool = True,
        project_name: Optional[str] = None,
    ):
        super().__init__(name=name, track=track, project_name=project_name)
        self._init_model(model)

    def _init_model(
        self, model: Optional[Union[str, base_model.OpikBaseModel]]
    ) -> None:
        """Initialize the LLM model for judging."""
        if isinstance(model, base_model.OpikBaseModel):
            self._model = model
        else:
            # Get model from factory (supports various providers via LiteLLM)
            self._model = models_factory.get(model_name=model)

    def score(
        self,
        conversation: conversation_types.Conversation,
        **kwargs: Any,
    ) -> score_result.ScoreResult:
        """
        Evaluate the conversation quality using an LLM judge.

        Args:
            conversation: List of conversation messages.
            **kwargs: Additional arguments (ignored).

        Returns:
            ScoreResult with value between 0.0 and 1.0.
        """
        try:
            # Create the evaluation prompt
            llm_query = create_evaluation_prompt(conversation)

            # Call the LLM with structured output
            model_output = self._model.generate_string(
                input=llm_query,
                response_format=ConversationQualityScore,
            )

            # Parse the LLM response
            score_data = self._parse_llm_output(model_output)

            # Ensure score is within valid range [0.0, 1.0]
            validated_score = max(0.0, min(1.0, score_data.score_value))

            return score_result.ScoreResult(
                name=self.name,
                value=validated_score,
                reason=score_data.reason,
            )

        except Exception as e:
            LOGGER.error(f"Failed to calculate conversation quality: {e}")
            raise exceptions.MetricComputationError(
                f"Failed to calculate conversation quality: {e}"
            ) from e

    def _parse_llm_output(self, model_output: str) -> ConversationQualityScore:
        """Parse and validate the LLM's output."""
        try:
            # Extract JSON from the model output
            dict_content = parsing_helpers.extract_json_content_or_raise(
                model_output
            )

            # Validate against schema
            return ConversationQualityScore.model_validate(dict_content)

        except pydantic.ValidationError as e:
            LOGGER.warning(
                f"Failed to parse LLM output: {model_output}, error: {e}",
                exc_info=True,
            )
            raise
```

### 第 4 步：使用该指标

```python wordWrap
from opik.evaluation import evaluate_threads

# Initialize the metric with your preferred judge model
quality_metric = ConversationQualityMetric(
    model="gpt-4o",  # or "claude-sonnet-4-6", etc.
    name="conversation_quality"
)

# Evaluate threads in your project
results = evaluate_threads(
    project_name="my_chatbot_project",
    eval_project_name="quality_evaluation",
    metrics=[quality_metric],
)
```

### LLM 作为评审指标的关键模式

构建 LLM 作为评审的指标时，请遵循以下最佳实践：

1. **结构化输出**：使用 Pydantic 模型确保 LLM 响应一致
2. **清晰的提示词**：向评审模型提供具体的评估标准
3. **错误处理**：将 LLM 调用包裹在 try-except 块中并记录日志
4. **模型灵活性**：允许用户指定首选的评审模型
5. **原因字段**：始终包含解释以保持透明度

## 使用自定义对话指标

你可以将自定义指标与 `evaluate_threads` 一起使用：

```python wordWrap
from opik.evaluation import evaluate_threads

# Initialize your metrics
conversation_length_metric = ConversationLengthMetric()
quality_metric = ConversationQualityMetric(model="gpt-4o")

# Evaluate threads in your project.
# `evaluate_threads` runs against every thread matched by `filter_string`;
# use the filter to scope to the threads you actually want to score.
results = evaluate_threads(
    project_name="my_chatbot_project",
    filter_string='thread_id contains "user-session"',
    eval_project_name="chatbot_evaluation",
    metrics=[conversation_length_metric, quality_metric],
    trace_input_transform=lambda x: x["input"],
    trace_output_transform=lambda x: x["output"],
)
```

有关评估对话线程的更多细节，请参阅 [Evaluate Threads 指南](../evaluate_threads.md)。

## 后续步骤

* 了解[内置对话指标](conversation_threads_metrics.md)
* 阅读 [Evaluate Threads 指南](../evaluate_threads.md)