> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Novita AI 的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 Novita AI 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

> **注意**
>
> 在 Opik 2.0 中，数据集与实验都是项目级的。在创建数据集和运行实验时，请务必指定 `project_name`，以便它们关联到正确的项目。

[Novita AI](https://novita.ai/) 是一个 AI 云平台，帮助开发者通过简单的 API 轻松部署 AI 模型，底层由经济可靠的 GPU 云基础设施支撑。它提供对多种模型的访问，包括 DeepSeek、Qwen、Llama 以及其他流行的 LLM。

本指南介绍如何通过 LiteLLM 将 Opik 与 Novita AI 集成。借助 Opik 提供的 LiteLLM 集成，你可以轻松在 Opik 项目中跟踪和评估 Novita AI API 调用，因为 Opik 会自动记录输入提示词、所使用的模型、token 用量以及生成的响应。

## 快速开始

### 配置 Opik

要开始使用，你需要配置 Opik 将 Trace 发送到你的 Comet 项目。可以通过设置 `OPIK_PROJECT_NAME` 环境变量来实现：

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

安装所需的软件包：

```bash wordWrap
pip install opik litellm
```

创建 LiteLLM 配置文件（例如 `litellm_config.yaml`）：

```yaml wordWrap
model_list:
  - model_name: deepseek-r1-turbo
    litellm_params:
      model: novita/deepseek/deepseek-r1-turbo
      api_key: os.environ/NOVITA_API_KEY
  - model_name: qwen-32b-fp8
    litellm_params:
      model: novita/qwen/qwen3-32b-fp8
      api_key: os.environ/NOVITA_API_KEY
  - model_name: llama-70b-instruct
    litellm_params:
      model: novita/meta-llama/llama-3.1-70b-instruct
      api_key: os.environ/NOVITA_API_KEY

litellm_settings:
  callbacks: ["opik"]
```

### 身份认证

将你的 Novita AI API Key 设置为环境变量：

```bash wordWrap
export NOVITA_API_KEY="your-novita-api-key"
```

你可以从 [Novita AI 仪表盘](https://novita.ai/settings) 获取 Novita AI API Key。

## 使用方法

### 使用 LiteLLM 代理服务器

启动 LiteLLM 代理服务器：

```bash wordWrap
litellm --config litellm_config.yaml
```

使用代理服务器发起请求：

```python wordWrap
import openai

client = openai.OpenAI(
    api_key="anything",  # can be anything
    base_url="http://0.0.0.0:4000"
)

response = client.chat.completions.create(
    model="deepseek-r1-turbo",
    messages=[
        {"role": "user", "content": "What are the advantages of using cloud-based AI platforms?"}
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

os.environ["NOVITA_API_KEY"] = "your-novita-api-key"

response = completion(
    model="novita/deepseek/deepseek-r1-turbo",
    messages=[
        {"role": "user", "content": "How can cloud AI platforms improve development efficiency?"}
    ]
)

print(response.choices[0].message.content)
```

## 支持的模型

Novita AI 提供来自领先提供商的丰富模型目录。其中一些常用模型包括：

* **DeepSeek 模型**：`deepseek-r1-turbo`、`deepseek-v3-turbo`、`deepseek-v3-0324`
* **Qwen 模型**：`qwen3-235b-a22b-fp8`、`qwen3-30b-a3b-fp8`、`qwen3-32b-fp8`
* **Llama 模型**：`llama-4-maverick-17b-128e-instruct-fp8`、`llama-3.3-70b-instruct`、`llama-3.1-70b-instruct`
* **Mistral 模型**：`mistral-nemo`
* **Google 模型**：`gemma-3-27b-it`

完整的可用模型列表，请访问 [Novita AI 模型目录](https://novita.ai/models/llm)。

## 高级功能

### 工具调用

Novita AI 在兼容模型上支持函数调用：

```python wordWrap
from litellm import completion

tools = [
    {
        "type": "function",
        "function": {
            "name": "get_current_weather",
            "description": "Get the current weather in a given location",
            "parameters": {
                "type": "object",
                "properties": {
                    "location": {
                        "type": "string",
                        "description": "The city and state, e.g. San Francisco, CA",
                    },
                    "unit": {"type": "string", "enum": ["celsius", "fahrenheit"]},
                },
                "required": ["location"],
            },
        },
    }
]

response = completion(
    model="novita/deepseek/deepseek-r1-turbo",
    messages=[{"role": "user", "content": "What's the weather like in Boston today?"}],
    tools=tools,
)
```

### JSON 模式

如需结构化输出，你可以启用 JSON 模式：

```python wordWrap
response = completion(
    model="novita/deepseek/deepseek-r1-turbo",
    messages=[
        {"role": "user", "content": "List 5 popular cookie recipes."}
    ],
    response_format={"type": "json_object"}
)
```

## 反馈分数与评估

当你的 Novita AI 调用被 Opik 记录后，你可以使用 Opik 的评估框架来评估你的 LLM 应用：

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
    experiment_name="novita-ai-evaluation",
    dataset=your_dataset,
    task=evaluation_task,
    scoring_metrics=[hallucination_metric],
    project_name="my-project",
)
```

## 环境变量

请务必设置以下环境变量：

```bash wordWrap
# Novita AI Configuration
export NOVITA_API_KEY="your-novita-api-key"

# Opik Configuration
export OPIK_PROJECT_NAME="your-project-name"
export OPIK_WORKSPACE="your-workspace-name"
```