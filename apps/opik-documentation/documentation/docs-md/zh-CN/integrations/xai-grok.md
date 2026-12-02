> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 xAI Grok 可观测性

> 从这里开始，把 Opik 集成到你基于 xAI Grok 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

> **注意**
>
> 在 Opik 2.0 中，数据集和实验都按项目划分作用域。创建数据集和运行实验时，请务必指定 `project_name`，以便它们关联到正确的项目。

[xAI](https://x.ai/) 是由 Elon Musk 创立的 AI 公司，开发了 Grok 系列大语言模型。Grok 模型被设计为可访问实时信息，并以真实性、能力和造福人类为构建重点。

本指南说明如何通过 LiteLLM 将 Opik 与 xAI Grok 集成。借助 Opik 提供的 LiteLLM 集成，你可以轻松在 Opik 项目中跟踪和评估 xAI API 调用，因为 Opik 会自动记录输入的提示词、使用的模型、Token 用量以及生成的响应。

## 入门

### 配置 Opik

要开始使用，你需要配置 Opik 以将 Trace 发送到你的 Comet 项目。可以通过设置 `OPIK_PROJECT_NAME` 环境变量来实现：

```bash wordWrap
export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```

你也可以调用 `opik.configure` 方法：

```python wordWrap
import opik

opik.configure(
    project_name="your-project-name",
    workspace="your-workspace-name",
)
```

### 配置 LiteLLM

安装所需的包：

```bash wordWrap
pip install opik litellm
```

创建 LiteLLM 配置文件（例如 `litellm_config.yaml`）：

```yaml wordWrap
model_list:
  - model_name: grok-beta
    litellm_params:
      model: xai/grok-beta
      api_key: os.environ/XAI_API_KEY
  - model_name: grok-vision-beta
    litellm_params:
      model: xai/grok-vision-beta
      api_key: os.environ/XAI_API_KEY

litellm_settings:
  callbacks: ["opik"]
```

### 认证

将你的 xAI API Key 设置为环境变量：

```bash wordWrap
export XAI_API_KEY="your-xai-api-key"
```

你可以在 [xAI Console](https://console.x.ai/) 获取 xAI API Key。

## 用法

### 使用 LiteLLM 代理服务器

启动 LiteLLM 代理服务器：

```bash wordWrap
litellm --config litellm_config.yaml
```

使用该代理服务器发起请求：

```python wordWrap
import openai

client = openai.OpenAI(
    api_key="anything",  # can be anything
    base_url="http://0.0.0.0:4000"
)

response = client.chat.completions.create(
    model="grok-beta",
    messages=[
        {"role": "user", "content": "What are the latest developments in AI technology?"}
    ]
)

print(response.choices[0].message.content)
```

### 直接集成

你也可以在 Python 代码中直接使用 LiteLLM：

```python wordWrap
import os
from litellm import completion

# Configure Opik
import opik
opik.configure()

# Configure LiteLLM for Opik
from litellm.integrations.opik.opik import OpikLogger
import litellm

litellm.callbacks = ["opik"]

os.environ["XAI_API_KEY"] = "your-xai-api-key"

response = completion(
    model="xai/grok-beta",
    messages=[
        {"role": "user", "content": "What is the current state of renewable energy adoption worldwide?"}
    ]
)

print(response.choices[0].message.content)
```

## 支持的模型

xAI 提供多个 Grok 模型变体：

* **Grok Beta**：`grok-beta` - 主要的对话式 AI 模型，可访问实时信息
* **Grok Vision Beta**：`grok-vision-beta` - 多模态模型，能够处理文本和图像
* **Grok Mini**：`grok-mini` - 更小、更快的变体，针对更简单的任务进行优化

要获取最新的可用模型列表，请访问 [xAI API 文档](https://docs.x.ai/)。

## 实时信息访问

Grok 的关键特性之一是可以访问实时信息。这使它在回答有关时事的问题时特别有用：

```python wordWrap
response = completion(
    model="xai/grok-beta",
    messages=[
        {"role": "user", "content": "What are the latest news headlines today?"}
    ]
)

print(response.choices[0].message.content)
```

## 视觉能力

Grok Vision Beta 可以同时处理文本和图像：

```python wordWrap
from litellm import completion

response = completion(
    model="xai/grok-vision-beta",
    messages=[
        {
            "role": "user",
            "content": [
                {"type": "text", "text": "What do you see in this image?"},
                {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64,..."}}
            ]
        }
    ]
)

print(response.choices[0].message.content)
```

## 函数调用

Grok 模型支持函数调用以增强能力：

```python wordWrap
tools = [
    {
        "type": "function",
        "function": {
            "name": "get_current_time",
            "description": "Get the current time in a specific timezone",
            "parameters": {
                "type": "object",
                "properties": {
                    "timezone": {
                        "type": "string",
                        "description": "The timezone to get the time for",
                    }
                },
                "required": ["timezone"],
            },
        },
    }
]

response = completion(
    model="xai/grok-beta",
    messages=[{"role": "user", "content": "What time is it in Tokyo right now?"}],
    tools=tools,
)
```

## 高级功能

### 温度与创造性控制

控制 Grok 响应的创造性：

```python wordWrap
# More creative responses
response = completion(
    model="xai/grok-beta",
    messages=[{"role": "user", "content": "Write a creative story about space exploration"}],
    temperature=0.9,
    max_tokens=1000
)

# More factual responses
response = completion(
    model="xai/grok-beta",
    messages=[{"role": "user", "content": "Explain quantum computing"}],
    temperature=0.1,
    max_tokens=500
)
```

### 使用系统消息控制行为

使用系统消息引导 Grok 的行为：

```python wordWrap
response = completion(
    model="xai/grok-beta",
    messages=[
        {"role": "system", "content": "You are a helpful scientific advisor. Provide accurate, evidence-based information."},
        {"role": "user", "content": "What are the current challenges in fusion energy research?"}
    ]
)
```

## 反馈分数与评估

一旦你的 xAI 调用被 Opik 记录，就可以使用 Opik 的评估框架评估你的 LLM 应用：

```python wordWrap
from opik.evaluation import evaluate
from opik.evaluation.metrics import Hallucination

# Define your evaluation task
def evaluation_task(x):
    return {
        "message": x["message"],
        "output": x["output"],
        "reference": x["reference"]
    }

# Create the Hallucination metric
hallucination_metric = Hallucination()

# Run the evaluation
evaluation_results = evaluate(
    experiment_name="xai-grok-evaluation",
    dataset=your_dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    project_name="my-project",
)
```

## 环境变量

请确保设置以下环境变量：

```bash wordWrap
# xAI Configuration
export XAI_API_KEY="your-xai-api-key"

# Opik Configuration
export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```