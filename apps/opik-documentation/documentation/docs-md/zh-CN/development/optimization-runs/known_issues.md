> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 已知问题

> 使用当前依赖运行 Opik Optimizer 时出现的已知运行时问题。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都是项目级的。创建数据集和运行实验时请务必指定 `project_name`，以便它们关联到正确的项目。

## 已知问题

### 限流器错误（pyrate-limiter 4.x）

如果安装了 `pyrate-limiter` 4.x，你可能会看到 `TypeError: Limiter.__init__() got an unexpected keyword argument 'raise_when_fail'`。该版本移除了我们的优化器仍在传入的旧参数。

**变通方法**：将 `pyrate-limiter` 固定到 3.x 版本：

```bash wordWrap
pip install "pyrate-limiter>=3.0.0,<4.0.0"
```

**修复于**：`3.0.0`（2026-01-26）。升级 SDK 即可彻底移除该旧参数。

### tqdm / rich 进度错误（tqdm >= 4.71）

`convert_tqdm_to_rich.<locals>._tqdm_to_track() missing 1 required positional argument: 'iterable'` 源于 `tqdm` >= 4.71 改变了我们所依赖的包装器签名。

**变通方法**：将 `tqdm` 固定到 4.70.0：

```bash wordWrap
pip install tqdm==4.70.0
```

**修复于**：`3.0.0`（2026-01-26）。

### Pydantic 序列化警告

当 LiteLLM 序列化字段数少于 schema 的 `Message` 对象时会发出 `PydanticSerializationUnexpectedValue`（这是 LiteLLM/Pydantic v2 的上游变更）。由于载荷仍然有效，我们抑制了该警告。

**变通方法**：避开受影响的 LiteLLM 构建版本：

```bash wordWrap
pip install --upgrade "litellm<1.81.1"
```

**修复于**：`3.0.0`（2026-01-26）。

### litellm → OpenAI 连接错误（1.81.x）

`litellm.InternalServerError: OpenAIException - Connection error.` 在 LiteLLM `1.81.*` 上可复现。这些版本会破坏 Opik Optimizer 内部的 OpenAI 评估流程。

**变通方法**：

```bash wordWrap
pip install --upgrade "litellm<1.81.0"
```

**修复于**：`3.0.0`（2026-01-26）。

## 常见错误

### ValueError: Prompt must be a ChatPrompt object

当你向优化器的 `optimize_prompt()` 方法传入错误的类型时，会出现此错误。

**解决方案**：确保使用 `ChatPrompt` 类来定义提示词：

```python wordWrap
from opik_optimizer import ChatPrompt

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "Your system prompt here"},
        {"role": "user", "content": "Your user prompt with {variable}"},
    ],
    model="gpt-4",
)
```

### ValueError: Dataset must be a Dataset object

当传给优化器的数据集不是正确的 `Dataset` 对象时，会出现此错误。

**解决方案**：使用 `Dataset` 类创建数据集：

```python wordWrap
import opik

client = opik.Opik()
dataset = client.get_or_create_dataset(name="your-dataset-name", project_name="my-project")
dataset.insert(
    [
        {"input": "example 1", "output": "expected 1"},
        {"input": "example 2", "output": "expected 2"},
    ]
)
```

### ValueError: Metric must be a function

当指标参数不可调用或不具有正确的签名时，会出现此错误。

**解决方案**：确保你的指标是一个函数，它接收 `dataset_item` 和 `llm_output` 作为参数并返回 `ScoreResult`：

```python wordWrap
from opik.evaluation.metrics import ScoreResult

def my_metric(dataset_item, llm_output):
    # Your scoring logic here
    score = calculate_score(dataset_item, llm_output)
    return ScoreResult(
        name="my-metric",
        value=score,
        reason="Explanation for the score",
    )
```

### ValueError: Missing required key in prompt

当你的提示词模板包含与数据集字段不匹配的占位符（例如 `{variable}`）时，会出现此错误。

**解决方案**：确保提示词中的所有占位符都与数据集中的键匹配：

```python wordWrap
# Prompt with {question} placeholder
prompt = ChatPrompt(
    user="Answer: {question}",
    model="gpt-4",
)

# Dataset must have 'question' field
dataset = Dataset.from_list(
    [
        {"question": "What is AI?", "output": "..."},
    ]
)
```

### ImportError: gepa package is required for GepaOptimizer

当尝试使用 `GepaOptimizer` 但未安装所需的 `gepa` 包时，会出现此错误。

**解决方案**：安装 gepa 包：

```bash wordWrap
pip install gepa
```

### Exception: Make sure you have provider API key set

当你的环境中未配置 LLM 提供方的 API 密钥时，通常会出现此错误。

**解决方案**：为你的 LLM 提供方设置相应的环境变量：

```bash wordWrap
# For OpenAI
export OPENAI_API_KEY="your-api-key"

# For Anthropic
export ANTHROPIC_API_KEY="your-api-key"

# For other providers, check the LiteLLM documentation
```