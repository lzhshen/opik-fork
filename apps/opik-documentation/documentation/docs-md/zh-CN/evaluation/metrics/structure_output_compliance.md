> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

> Describes the StructuredOutputCompliance metric

`StructuredOutputCompliance` 指标用于校验给定的 LLM 输出是否为有效 JSON，并是否符合预期的 schema。你可以选择提供一个 Pydantic schema，以校验字段的结构与类型。

## 如何使用 StructuredOutputCompliance 指标

你可以按如下方式使用 `StructuredOutputCompliance` 指标：

```python wordWrap
from opik.evaluation.metrics import StructuredOutputCompliance
from pydantic import BaseModel, Field

class User(BaseModel):
    name: str = Field(description="The name of the user")
    age: int = Field(description="The age of the user")

metric = StructuredOutputCompliance()

# Example 1: Valid JSON, but not schema-compliant
metric.score(
    output='{"name": "John Doe"}',
    schema=User,
)

# Example 2: Valid JSON and schema-compliant
metric.score(
    output='{"name": "John Doe", "age": 30}',
    schema=User,
)

# Example 3: Invalid JSON
metric.score(
    output='{"name": "John Doe", "age": }',
)
```

也支持通过 `ascore` 方法进行异步评分。

> **提示**
>
> 如果输出符合要求，`StructuredOutputCompliance` 的分数为 `1`；否则为 `0`。

## 提示词模板

Opik 使用 LLM 作为评审（LLM-as-a-judge）来评估结构合规性。默认使用的模型是 `gpt-4o`，也可以改为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任何模型。

LLM 使用的提示词如下：

```markdown wordWrap
You are an expert in structured data validation. Your task is to determine whether the given OUTPUT complies with the expected STRUCTURE. The structure may be described as a JSON schema, a Pydantic model, or simply implied to be valid JSON.

Guidelines:

1. OUTPUT must be a valid JSON object (not just a string).
2. If a schema is provided, the OUTPUT must match the schema exactly in field names, types, and structure.
3. If no schema is provided, ensure the OUTPUT is a well-formed and parsable JSON.
4. Common formatting issues (missing quotes, incorrect brackets, etc.) should be flagged.
5. Partial compliance is considered non-compliant.
6. Respond only in the specified JSON format.

{examples_str}

EXPECTED STRUCTURE (optional):
{schema}

OUTPUT:
{output}

Respond in the following JSON format:
{{
    "score": true or false,  // true if output fully complies, false otherwise
    "reason": ["list of reasons for failure or confirmation"]
}}
```