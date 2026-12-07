> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义模型

> 介绍如何为 Opik 内置的 LLM 作为评审指标使用自定义模型

Opik 提供了一组 LLM 作为评审（LLM as a Judge）指标，这些指标被设计为与模型无关，可与任意 LLM 配合使用。为实现这一点，Opik 使用 [LiteLLM 库](https://github.com/BerriAI/litellm) 来抽象 LLM 调用。

默认情况下，Opik 会使用 `gpt-5-nano` 模型。不过，你可以在初始化指标时把 `model` 参数设置为 [LiteLLM](https://docs.litellm.ai/docs/providers) 支持的任意模型来改变这一点：

```python wordWrap
from opik.evaluation.metrics import Hallucination

hallucination_metric = Hallucination(
    model="gpt-4o-mini"
)
```

## 使用 LiteLLM 支持的模型

为了使用 LiteLLM 支持的许多模型，你还需要传入额外参数。为此，你可以使用 [LiteLLMChatModel](https://www.comet.com/docs/opik/python-sdk-reference/Objects/LiteLLMChatModel.html) 类，并将它传给指标：

```python wordWrap
from opik.evaluation.metrics import Hallucination
from opik.evaluation import models

model = models.LiteLLMChatModel(
    model_name="<model_name>"
)

hallucination_metric = Hallucination(
    model=model
)
```

## 使用兼容 OpenAI 的服务商

许多 LLM 服务商（例如 SiliconFlow、Together AI、Groq 等）提供的 API 与 OpenAI API 格式兼容。你可以通过 LiteLLM 的 [`openai/` 服务商前缀](https://docs.litellm.ai/docs/providers/openai_compatible) 并设置相应的环境变量，在 Opik 的 LLM 作为评审指标中使用这些服务商。

当你的服务商已经支持 OpenAI API 格式时，这比[创建自定义模型类](#创建自定义模型类)更简单。

将 `OPENAI_API_KEY` 设置为服务商的 API key，将 `OPENAI_BASE_URL` 设置为服务商的 API 端点，然后在指定模型名称时使用 `openai/` 前缀：

```python wordWrap
import os
from opik.evaluation.metrics import Hallucination

# Configure the OpenAI-compatible provider
os.environ["OPENAI_API_KEY"] = "your-provider-api-key"
os.environ["OPENAI_BASE_URL"] = "https://api.your-provider.com/v1"

# Use the openai/ prefix with the provider's model name
hallucination_metric = Hallucination(
    model="openai/your-model-name"
)

score = hallucination_metric.score(
    input="What is the capital of France?",
    output="The capital of France is Paris, a city known for its iconic Eiffel Tower.",
    context=["Paris is the capital and most populous city of France."]
)
print(f"Hallucination score: {score.value}")
```

`openai/` 前缀告诉 LiteLLM 使用配置的 base URL 以兼容 OpenAI 的 API 格式发起调用。这种方法适用于任何接受 `model` 参数的指标，包括 `Hallucination`、`Moderation`、`AnswerRelevance` 等。

完整的受支持服务商列表与配置选项，请参阅 [LiteLLM OpenAI 兼容服务商文档](https://docs.litellm.ai/docs/providers/openai_compatible)。

## 创建自定义模型类

Opik 的 LLM 作为评审指标，例如 [`Hallucination`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html)，被设计为可与多种语言模型协同工作。虽然 Opik 通过 LiteLLM 开箱即用地支持许多模型，但你仍可通过创建自定义模型类来集成任意 LLM。这需要继承 [`opik.evaluation.models.OpikBaseModel`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/OpikBaseModel.html#opik.evaluation.models.OpikBaseModel) 并实现其必需的方法。

### [`OpikBaseModel`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/OpikBaseModel.html#opik.evaluation.models.OpikBaseModel) 接口

[`OpikBaseModel`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/OpikBaseModel.html#opik.evaluation.models.OpikBaseModel) 是一个抽象基类，定义了 Opik 指标与 LLM 交互所使用的接口。要创建兼容的自定义模型，你必须实现以下方法：

1. `__init__(self, model_name: str)`：
   使用给定的模型名称初始化基础模型。
2. `generate_string(self, input: str, **kwargs: Any) -> str`：
   从模型生成字符串输出的简化接口。
3. `generate_provider_response(self, **kwargs: Any) -> Any`：
   生成服务商特定的响应。可用于对接底层模型服务商（例如 OpenAI、Anthropic）并获取原始输出。

### 为类 OpenAI API 实现自定义模型

以下是一个自定义模型类的示例，它与暴露 OpenAI 兼容 API 端点的 LLM 服务交互。

```python wordWrap
import requests
from typing import Any

from opik.evaluation.models import OpikBaseModel

class CustomOpenAICompatibleModel(OpikBaseModel):
    def __init__(self, model_name: str, api_key: str, base_url: str):
        super().__init__(model_name)
        self.api_key = api_key
        self.base_url = base_url # e.g., "https://api.openai.com/v1/chat/completions"
        self.headers = {
            "Authorization": f"Bearer {self.api_key}",
            "Content-Type": "application/json"
        }

    def generate_string(self, input: str, **kwargs: Any) -> str:
        """
        This method is used as part of LLM as a Judge metrics to take a string prompt, pass it to
        the model as a user message and return the model's response as a string.
        """
        conversation = [
            {
                "content": input,
                "role": "user",
            },
        ]

        provider_response = self.generate_provider_response(messages=conversation, **kwargs)
        return provider_response["choices"][0]["message"]["content"]

    def generate_provider_response(self, messages: list[dict[str, Any]], **kwargs: Any) -> Any:
        """
        This method is used as part of LLM as a Judge metrics to take a list of AI messages, pass it to
        the model and return the full model response.
        """
        payload = {
            "model": self.model_name,
            "messages": messages,
        }

        response = requests.post(self.base_url, headers=self.headers, json=payload)

        response.raise_for_status()
        return response.json()
```

**实现时的关键注意事项：**

* **API 端点与 Payload**：如果你的 LLM 服务商的要求与通用的 OpenAI 结构不同，请调整 `base_url` 和 JSON payload 以匹配其要求。
* **模型名称**：传给 `__init__` 的 `model_name` 会在 API 调用中作为 `model` 参数使用。请确保它与你的 LLM 服务上可用的模型匹配。

### 在 [`Hallucination`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html) 指标中使用自定义模型

为了使用你的自定义模型配合 [`Hallucination`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html) 指标运行评估，
你首先需要实例化 `CustomOpenAICompatibleModel` 类，并将它传给 [`Hallucination`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html) 类。
随后即可通过调用 [`Hallucination.score()`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html)\` 方法启动评估。

```python wordWrap
from opik.evaluation.metrics import Hallucination

# Ensure these are set securely, e.g., via environment variables
API_KEY = os.getenv("MY_CUSTOM_LLM_API_KEY")
BASE_URL = "YOUR_LLM_CHAT_COMPLETIONS_ENDPOINT" # e.g., "https://api.openai.com/v1/chat/completions"
MODEL_NAME = "your-model-name" # e.g., "gpt-3.5-turbo"

# Initialize your custom model
my_custom_model = CustomOpenAICompatibleModel(
    model_name=MODEL_NAME,
    api_key=API_KEY,
    base_url=BASE_URL
)

# Initialize the Hallucination metric with the custom model
hallucination_metric = Hallucination(
    model=my_custom_model
)

# Example usage:
evaluation = hallucination_metric.score(
    input="What is the capital of Mars?",
    output="The capital of Mars is Ares City, a bustling metropolis.",
    context=["Mars is a planet in our solar system. It does not currently have any established cities or a designated capital."]
)
print(f"Hallucination Score: {evaluation.value}") # Expected: 1.0 (hallucination detected)
print(f"Reason: {evaluation.reason}")
```

**实现时的关键注意事项：**

* **ScoreResult 输出**：[`Hallucination.score()`](https://www.comet.com/docs/opik/python-sdk-reference/evaluation/metrics/Hallucination.html) 返回一个 ScoreResult 对象，其中包含指标名称（`name`）、分数值（`value`）、可选的解释（`reason`）、元数据（`metadata`）以及失败标记（`scoring_failed`）。

## TypeScript：使用 Vercel AI SDK 模型

TypeScript SDK 与 Vercel AI SDK 无缝集成，允许你在 Opik 的评估指标中直接使用语言模型。有关受支持的服务商、生成参数与高级设置等完整的模型配置信息，请参阅 [模型参考](../../reference/typescript-sdk/evaluation/models.md)。

### 使用 OpikBaseModel 创建自定义模型

对于不受支持的 LLM 服务商，请实现 `OpikBaseModel` 接口：

```typescript wordWrap
import { OpikBaseModel, OpikMessage } from "opik/evaluation/models";

class CustomProviderModel extends OpikBaseModel {
  private apiKey: string;
  private baseUrl: string;

  constructor(modelName: string, apiKey: string, baseUrl: string) {
    super(modelName);
    this.apiKey = apiKey;
    this.baseUrl = baseUrl;
  }

  async generateString(input: string): Promise<string> {
    // Convert string input to message format
    const messages: OpikMessage[] = [
      {
        role: "user",
        content: input,
      },
    ];

    // Call provider API
    const response = await this.generateProviderResponse(messages);

    // Extract text from response
    return response.choices[0].message.content;
  }

  async generateProviderResponse(messages: OpikMessage[]): Promise<unknown> {
    // Make API call to your custom provider
    const response = await fetch(`${this.baseUrl}/chat/completions`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${this.apiKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        model: this.modelName,
        messages: messages,
      }),
    });

    if (!response.ok) {
      throw new Error(`API request failed: ${response.statusText}`);
    }

    return response.json();
  }
}
```

### 使用自定义模型

实现完成后，即可像使用其他模型一样使用你的自定义模型：

```typescript wordWrap
import { Hallucination } from "opik";
import { evaluatePrompt } from "opik";

// Initialize custom model
const customModel = new CustomProviderModel(
  "custom-model-v1",
  process.env.CUSTOM_API_KEY!,
  "https://api.custom-provider.com"
);

// Use with metrics
const metric = new Hallucination({ model: customModel });

const score = await metric.score({
  input: "What is the capital of Mars?",
  output: "The capital of Mars is Ares City, a bustling metropolis.",
  context: [
    "Mars is a planet in our solar system. It does not currently have any established cities or a designated capital.",
  ],
});

console.log(`Hallucination Score: ${score.value}`); // Expected: 1.0 (hallucination detected)
console.log(`Reason: ${score.reason}`);

// Use with evaluatePrompt
await evaluatePrompt({
  dataset,
  messages: [{ role: "user", content: "{{input}}" }],
  model: customModel,
  scoringMetrics: [metric],
});
```

### 最佳实践

实现自定义模型时：

1. **实现两个必需方法**：确保你的自定义模型同时实现了 `generateString()` 和 `generateProviderResponse()` 方法
2. **妥善处理错误**：将 API 调用包裹在 try-catch 块中，并提供有意义的错误消息
3. **安全配置 API key**：将 API key 存放在环境变量中，绝不要硬编码

有关标准模型用法与配置，请参阅 [模型参考](../../reference/typescript-sdk/evaluation/models.md)。