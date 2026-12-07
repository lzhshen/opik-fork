> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 配置 LLM 提供方

> 了解如何配置 OpenAI、Anthropic、Gemini、Azure 和 Ollama 等不同的 LLM 提供方，以便与 Opik Agent Optimizer 配合使用。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都是项目级的。创建数据集和运行实验时请务必指定 `project_name`，以便它们关联到正确的项目。

Opik Agent Optimizer 底层使用 [LiteLLM](https://docs.litellm.ai/)，让你通过统一的接口访问 100+ 个 LLM 提供方。本指南介绍如何为 **ChatPrompt**（运行提示词的模型）和 **Optimizer**（改进提示词的模型）配置不同的提供方。

## 理解两种模型类型

使用 Opik Optimizer 时，需要配置两种不同的模型：

| 模型类型             | 用途                                                         | 建议                                        |
| -------------------- | --------------------------------------------------------------- | ----------------------------------------------------- |
| **ChatPrompt model** | 在评估期间执行提示词的模型           | 使用与生产应用相同的模型     |
| **Optimizer model**  | 分析失败并生成改进提示词的模型 | 为获得最佳效果，使用能力最强的模型 |

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

# ChatPrompt model - this is the model your prompt runs on
prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="gemini/gemini-2.0-flash"  # Your production model
)

# Optimizer model - this is the model that improves your prompt
optimizer = MetaPromptOptimizer(
    model="openai/gpt-4o"  # Use a powerful model for optimization
)
```

## LiteLLM 模型格式

所有模型都使用 LiteLLM 格式：`provider/model-name`

```python wordWrap
# Examples of the LiteLLM model format
model="openai/gpt-4o"                          # OpenAI
model="anthropic/claude-sonnet-4-6"            # Anthropic
model="gemini/gemini-2.0-flash"                # Google Gemini
model="azure/my-deployment-name"               # Azure OpenAI
model="ollama/llama3"                          # Ollama (local)
model="openrouter/google/gemini-2.0-flash"     # OpenRouter
```

## 提供方配置

### OpenAI

### OpenAI

**环境变量：**

```bash wordWrap
export OPENAI_API_KEY="sk-..."
```

**可用模型：**

* `openai/gpt-4o` - 能力最强的模型
* `openai/gpt-4o-mini` - 快速且具成本效益
* `openai/gpt-4-turbo` - 上一代模型
* `openai/o1` - 推理模型
* `openai/o3-mini` - 高效推理模型

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="openai/gpt-4o-mini"
)

optimizer = MetaPromptOptimizer(model="openai/gpt-4o")
```

#### Anthropic

### Anthropic (Claude)

**环境变量：**

```bash wordWrap
export ANTHROPIC_API_KEY="sk-ant-..."
```

**可用模型：**

* `anthropic/claude-sonnet-4-6` - 速度与能力的最佳平衡
* `anthropic/claude-opus-4-7` - 能力最强
* `anthropic/claude-haiku-4-5` - 速度最快

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="anthropic/claude-sonnet-4-6"
)

optimizer = MetaPromptOptimizer(model="anthropic/claude-sonnet-4-6")
```

#### Google Gemini

### Google Gemini

**环境变量：**

```bash wordWrap
export GOOGLE_API_KEY="..."
# or
export GEMINI_API_KEY="..."
```

> **提示**
>
> 从 [Google AI Studio](https://aistudio.google.com/apikey) 获取你的 API 密钥。

**可用模型：**

* `gemini/gemini-2.0-flash` - 最新的快速模型
* `gemini/gemini-1.5-pro` - 能力最强
* `gemini/gemini-1.5-flash` - 快速且高效
* `gemini/gemini-1.5-flash-8b` - 轻量级模型

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="gemini/gemini-2.0-flash"
)

optimizer = MetaPromptOptimizer(model="gemini/gemini-1.5-pro")
```

**完整的 Gemini 示例：**

```python wordWrap
import os
from opik_optimizer import ChatPrompt, MetaPromptOptimizer
from opik.evaluation.metrics import LevenshteinRatio
import opik

# Set your API key
os.environ["GOOGLE_API_KEY"] = "your-api-key-here"

# Initialize Opik client and create dataset
client = opik.Opik()
dataset = client.get_or_create_dataset(name="gemini-optimization-demo", project_name="my-project")
dataset.insert([
    {"question": "What is machine learning?", "answer": "Machine learning is a subset of AI that enables systems to learn from data."},
    {"question": "What is Python?", "answer": "Python is a high-level programming language known for its readability."},
])

# Define metric
def answer_quality(dataset_item, llm_output):
    metric = LevenshteinRatio()
    return metric.score(reference=dataset_item["answer"], output=llm_output)

# Configure prompt with Gemini
prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "Answer the question concisely."},
        {"role": "user", "content": "{question}"}
    ],
    model="gemini/gemini-2.0-flash"
)

# Configure optimizer (can use same or different provider)
optimizer = MetaPromptOptimizer(
    model="gemini/gemini-1.5-pro",
    n_threads=4
)

# Run optimization
result = optimizer.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=answer_quality,
    max_trials=5,
    n_samples=2
)

result.display()
```

#### Azure OpenAI

### Azure OpenAI

**环境变量：**

```bash wordWrap
export AZURE_API_KEY="..."
export AZURE_API_BASE="https://your-resource.openai.azure.com"
export AZURE_API_VERSION="2024-02-15-preview"
```

**模型格式：**

```python wordWrap
# Use your deployment name
model="azure/your-deployment-name"
```

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="azure/gpt-4o-deployment"  # Your Azure deployment name
)

optimizer = MetaPromptOptimizer(model="azure/gpt-4o-deployment")
```

#### Ollama (Local)

### Ollama (Local Models)

**设置：**

1. 从 [ollama.ai](https://ollama.ai) 安装 Ollama
2. 拉取模型：`ollama pull llama3`
3. Ollama 默认运行在 `http://localhost:11434`

**环境变量（可选）：**

```bash wordWrap
export OLLAMA_API_BASE="http://localhost:11434"
```

**可用模型：**

* `ollama/llama3` - Meta 的 Llama 3
* `ollama/mistral` - Mistral 7B
* `ollama/codellama` - 面向代码的 Llama
* `ollama/phi3` - Microsoft Phi-3

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="ollama/llama3"
)

# Note: Local models may be slower for optimization
optimizer = MetaPromptOptimizer(model="ollama/llama3")
```

#### OpenRouter

### OpenRouter

OpenRouter 通过单一 API 提供对多个提供方的访问。

**环境变量：**

```bash wordWrap
export OPENROUTER_API_KEY="sk-or-..."
```

**模型格式：**

```python wordWrap
# Format: openrouter/provider/model
model="openrouter/google/gemini-2.0-flash"
model="openrouter/anthropic/claude-sonnet-4.6"
model="openrouter/meta-llama/llama-3-70b-instruct"
```

**示例：**

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="openrouter/google/gemini-2.0-flash"
)

optimizer = MetaPromptOptimizer(model="openrouter/anthropic/claude-sonnet-4.6")
```

## 环境变量参考

| 提供方      | 环境变量                                   | 获取方式                                                           |
| ------------- | ------------------------------------------------------ | -------------------------------------------------------------------- |
| OpenAI        | `OPENAI_API_KEY`                                       | [platform.openai.com/api-keys](https://platform.openai.com/api-keys) |
| Anthropic     | `ANTHROPIC_API_KEY`                                    | [console.anthropic.com](https://console.anthropic.com/settings/keys) |
| Google Gemini | `GOOGLE_API_KEY` 或 `GEMINI_API_KEY`                   | [aistudio.google.com/apikey](https://aistudio.google.com/apikey)     |
| Azure OpenAI  | `AZURE_API_KEY`、`AZURE_API_BASE`、`AZURE_API_VERSION` | Azure 门户                                                         |
| OpenRouter    | `OPENROUTER_API_KEY`                                   | [openrouter.ai/keys](https://openrouter.ai/keys)                     |
| Ollama        | 无需配置（本地）                                  | [ollama.ai](https://ollama.ai)                                       |

## 模型参数

你可以传入额外参数来控制模型行为：

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

# Configure model parameters for the ChatPrompt
prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="openai/gpt-4o-mini",
    model_parameters={
        "temperature": 0.7,
        "max_tokens": 1000,
        "top_p": 0.9
    }
)

# Configure model parameters for the Optimizer
optimizer = MetaPromptOptimizer(
    model="openai/gpt-4o",
    model_parameters={
        "temperature": 0.1,  # Lower temperature for more consistent optimization
        "max_tokens": 4096
    }
)
```

## 混用提供方

你可以为 ChatPrompt 和 Optimizer 使用不同的提供方：

```python wordWrap
from opik_optimizer import ChatPrompt, MetaPromptOptimizer

# Use a cost-effective model for prompt evaluation
prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "{question}"}
    ],
    model="gemini/gemini-2.0-flash"  # Fast and affordable
)

# Use a powerful model for optimization reasoning
optimizer = MetaPromptOptimizer(
    model="openai/gpt-4o"  # Best reasoning capabilities
)
```

> **提示**
>
> **建议：** 即使你的生产应用使用较小的模型，也应为优化器使用能力较强的模型，例如 `gpt-4o` 或 `claude-sonnet-4-6`。优化器仅在开发期间运行，因此与所获得的质量提升相比，开销微乎其微。

## 故障排查

### AuthenticationError: Invalid API key

确保你的 API 密钥已在环境中正确设置：

```bash wordWrap
# Check if the key is set
echo $OPENAI_API_KEY

# Set it if missing
export OPENAI_API_KEY="sk-..."
```

### Model not found

确认模型名称遵循 LiteLLM 格式 `provider/model-name`：

```python wordWrap
# ✅ Correct
model="openai/gpt-4o"
model="gemini/gemini-2.0-flash"

# ❌ Incorrect
model="gpt-4o"  # Missing provider prefix
model="google/gemini-2.0-flash"  # Wrong provider name (use 'gemini')
```

### 限流错误

如果遇到限流，请尝试：

* 减少优化器中的 `n_threads`
* 使用限流阈值更高的模型
* 在 API 调用之间增加延迟

## 后续步骤

* 了解 [优化概念](concepts.md)
* 探索不同的 [优化算法](../algorithms/overview.md)
* 查看 [API Reference](../advanced/api_reference.md)

> **Info**
>
> 受支持的提供方与模型的完整列表，参见 [LiteLLM 文档](https://docs.litellm.ai/docs/providers)。