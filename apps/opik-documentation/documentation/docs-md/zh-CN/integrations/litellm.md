> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# LiteLLM 与 Opik 的可观测性

> 从这里开始将 Opik 集成到你的基于 LiteLLM 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[LiteLLM](https://github.com/BerriAI/litellm) 允许你使用 OpenAI 格式调用所有 LLM API \[Bedrock、Huggingface、VertexAI、TogetherAI、Azure、OpenAI、Groq 等]。使用 LiteLLM 主要有两种方式：

1. 使用 [LiteLLM Python SDK](https://docs.litellm.ai/docs/#litellm-python-sdk)
2. 使用 [LiteLLM 代理服务器（LLM Gateway）](https://docs.litellm.ai/docs/#litellm-proxy-server-llm-gateway)

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=litellm\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=litellm\&utm_campaign=opik)并获取你的 API 密钥。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

## 开始使用

### 安装

首先，确保你已安装 `opik` 与 `litellm` 这两个包：

```bash wordWrap
pip install opik litellm
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs 企业版**设置
* **配置文件**与环境变量

### 配置 LiteLLM

要使用 LiteLLM，你需要配置 LLM 提供方的 API 密钥。本示例中我们使用 OpenAI。你可以在[这些页面中查找或创建 API 密钥](https://platform.openai.com/settings/organization/api-keys)：

你可以将它们设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 在 LiteLLM Python SDK 中使用 Opik

### 记录 LLM 调用

为了将 LLM 调用记录到 Opik，你需要创建 OpikLogger 回调。OpikLogger 回调创建并添加到 LiteLLM 之后，你就可以像平常一样调用 LiteLLM：

```python wordWrap
from litellm.integrations.opik.opik import OpikLogger
import litellm
import os

# Set project name for better organization
os.environ["OPIK_PROJECT_NAME"] = "litellm-integration-demo"

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

response = litellm.completion(
    model="gpt-3.5-turbo",
    messages=[
        {"role": "user", "content": "Why is tracking and evaluation of LLMs important?"}
    ]
)

print(response.choices[0].message.content)
```

![](../../_assets/images/d61fc3826277-95d800eac37f174d23bfe6457448b5886f53a0c2c189f8e77c41fba2a8eb515c.webp)

### 在已追踪的函数中记录 LLM 调用

如果你在使用 `@track` 装饰器追踪的函数中调用 LiteLLM（见[此处](../tracing/advanced/log_traces.md#使用函数装饰器)），需要将 `current_span_data` 作为 metadata 传给 `litellm.completion` 调用：

```python wordWrap
from opik import track
from opik.opik_context import get_current_span_data
from litellm.integrations.opik.opik import OpikLogger
import litellm

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

@track
def streaming_function(input):
    messages = [{"role": "user", "content": input}]
    response = litellm.completion(
        model="gpt-3.5-turbo",
        messages=messages,
        metadata = {
            "opik": {
                "current_span_data": get_current_span_data(),
                "tags": ["streaming-test"],
            },
        }
    )
    return response

response = streaming_function("Why is tracking and evaluation of LLMs important?")
chunks = list(response)
```

## 在 LiteLLM 代理服务器中使用 Opik

> **Info**
>
> **Opik Agent Optimizer 与 LiteLLM**：除追踪之外，Opik Agent Optimizer SDK 还在其优化算法中借助 LiteLLM 提供全面的模型支持。这让你可以在提示词优化任务中使用各种 LLM（包括本地模型）。

### 配置 LiteLLM 代理服务器

要配置 Opik 日志记录，你需要更新 LiteLLM `config.yaml` 配置文件中的 `litellm_settings` 部分：

```yaml wordWrap
model_list:
  - model_name: gpt-4o
    litellm_params:
      model: gpt-4o
litellm_settings:
  success_callback: ["opik"]
```

现在你可以启动 LiteLLM 代理服务器，所有 LLM 调用都会被记录到 Opik：

```bash wordWrap
litellm --config config.yaml
```

### 使用 LiteLLM 代理服务器

现在每个发往 LiteLLM 代理服务器的 API 调用都会被记录到 Opik：

```bash wordWrap
curl -X POST http://localhost:4000/v1/chat/completions -H 'Authorization: Bearer sk-1234' -H "Content-Type: application/json" -d '{
    "model": "gpt-4o",
    "messages": [
        {
            "role": "user",
            "content": "Hello!"
        }
    ]
}'
```