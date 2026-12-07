> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 AWS Bedrock 可观测性

> 从这里开始，将 Opik 集成到基于 AWS Bedrock 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试和优化。

[AWS Bedrock](https://aws.amazon.com/bedrock/) 是一项全托管服务，可通过单一 API 访问来自 AI21 Labs、Anthropic、Cohere、Meta、Mistral AI、Stability AI 和 Amazon 等领先 AI 公司的高性能基础模型（FM）。

本指南说明如何将 Opik 与 Bedrock Python SDK 集成，同时支持 **Converse API** 和 **Invoke Model API**。通过使用 Opik 提供的 `track_bedrock` 方法，你可以轻松在 Opik 项目中跟踪和评估 Bedrock API 调用，因为 Opik 会自动记录输入提示词、所用模型、token 用量以及生成的响应。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=bedrock\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=bedrock\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要开始跟踪 Bedrock LLM 调用，你需要同时安装 `opik` 和 `boto3` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik boto3
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 Bedrock

要配置 Bedrock，你需要具备：

* 为 boto 配置好的 AWS 凭证，参见[以下文档页面了解如何设置](https://boto3.amazonaws.com/v1/documentation/api/latest/guide/credentials.html)。
* 对计划使用的模型的访问权限，参见[以下文档页面了解如何获取](https://docs.aws.amazon.com/bedrock/latest/userguide/model-access-modify.html)。

你可以在 [AWS Bedrock 控制台](https://us-east-1.console.aws.amazon.com/bedrock/home?region=us-east-1#/providers?model=meta.llama3-2-3b-instruct-v1:0)中申请模型访问权限。

准备好这些之后，就可以创建 boto3 客户端了：

```python wordWrap
import boto3

REGION = "us-east-1"
MODEL_ID = "us.meta.llama3-2-3b-instruct-v1:0"

bedrock_client = boto3.client(
    service_name="bedrock-runtime",
    region_name=REGION,
    # aws_access_key_id=ACCESS_KEY,
    # aws_secret_access_key=SECRET_KEY,
    # aws_session_token=SESSION_TOKEN,
)
```

## 记录 LLM 调用

Opik 同时支持两种 AWS Bedrock API：**Converse API**（统一接口）和 **Invoke Model API**（特定模型格式）。要将 LLM 调用记录到 Opik，请使用 `track_bedrock` 包装你的 boto3 客户端：

```python wordWrap
import os
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

bedrock_client = track_bedrock(bedrock_client)
```

> **提示**
>
> 尽管 Invoke Model API 为每个模型提供商使用不同的输入/输出格式，Opik 仍会自动处理所有受支持模型的格式检测和成本跟踪，从而在不同模型格式之间提供统一的可观测性。

### Converse API（统一接口）

Converse API 为所有受支持的模型提供统一接口：

```python wordWrap
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

PROMPT = "Why is it important to use a LLM Monitoring like CometML Opik tool that allows you to log traces and spans when working with LLM Models hosted on AWS Bedrock?"

response = bedrock_client.converse(
    modelId="us.meta.llama3-2-3b-instruct-v1:0",
    messages=[{"role": "user", "content": [{"text": PROMPT}]}],
    inferenceConfig={"temperature": 0.5, "maxTokens": 512, "topP": 0.9},
)
print("Response", response["output"]["message"]["content"][0]["text"])
```

![](../../_assets/images/a17afe361de7-64249339e22e90a60893ed735f569a1b5975eefb98d6b66e5691ee4d7eceda2b.webp)

### Invoke Model API（特定模型格式）

Invoke Model API 使用特定于模型的请求和响应格式。以下是不同提供商的示例：

#### Anthropic Claude

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Claude models use Anthropic's message format
request_body = {
    "anthropic_version": "bedrock-2023-05-31",
    "max_tokens": 1000,
    "temperature": 0.7,
    "messages": [
        {
            "role": "user",
            "content": "Explain the benefits of LLM observability"
        }
    ]
}

response = bedrock_client.invoke_model(
    modelId="us.anthropic.claude-sonnet-4-6",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

response_body = json.loads(response["body"].read())
print("Response:", response_body["content"][0]["text"])
```

#### Amazon Nova

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Nova models use Amazon's nested content format
request_body = {
    "messages": [
        {
            "role": "user",
            "content": [
                {
                    "text": "Explain the benefits of LLM observability"
                }
            ]
        }
    ],
    "inferenceConfig": {
        "max_new_tokens": 1000,
        "temperature": 0.7
    }
}

response = bedrock_client.invoke_model(
    modelId="us.amazon.nova-pro-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

response_body = json.loads(response["body"].read())
print("Response:", response_body["output"]["message"]["content"][0]["text"])
```

#### Meta Llama

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Llama models use prompt-based format with special tokens
request_body = {
    "prompt": "<|begin_of_text|><|start_header_id|>user<|end_header_id|>\n\nExplain the benefits of LLM observability<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n",
    "max_gen_len": 1000,
    "temperature": 0.7,
    "top_p": 0.9
}

response = bedrock_client.invoke_model(
    modelId="us.meta.llama3-1-8b-instruct-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

response_body = json.loads(response["body"].read())
print("Response:", response_body["generation"])
```

#### Mistral AI

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Mistral models use OpenAI-like message format
request_body = {
    "messages": [
        {
            "role": "user",
            "content": [
                {
                    "type": "text",
                    "text": "Explain the benefits of LLM observability"
                }
            ]
        }
    ],
    "max_tokens": 1000,
    "temperature": 0.7,
    "top_p": 0.9
}

response = bedrock_client.invoke_model(
    modelId="us.mistral.pixtral-large-2502-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

response_body = json.loads(response["body"].read())
print("Response:", response_body["choices"][0]["message"]["content"])
```

## 流式 API

两种 Bedrock API 都支持流式响应，这对实时应用很有用。Opik 会自动跟踪两种 API 的流式调用。

### Converse Stream API

`converse_stream` 方法通过统一接口提供流式传输：

```python wordWrap
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

def stream_conversation(
    bedrock_client,
    model_id,
    messages,
    system_prompts,
    inference_config,
):
    """
    Sends messages to a model and streams the response using Converse API.
    Args:
        bedrock_client: The Boto3 Bedrock runtime client.
        model_id (str): The model ID to use.
        messages (JSON) : The messages to send.
        system_prompts (JSON) : The system prompts to send.
        inference_config (JSON) : The inference configuration to use.

    Returns:
        Nothing.
    """
    response = bedrock_client.converse_stream(
        modelId=model_id,
        messages=messages,
        system=system_prompts,
        inferenceConfig=inference_config,
    )

    stream = response.get("stream")
    if stream:
        for event in stream:
            if "messageStart" in event:
                print(f"\nRole: {event['messageStart']['role']}")

            if "contentBlockDelta" in event:
                print(event["contentBlockDelta"]["delta"]["text"], end="")

            if "messageStop" in event:
                print(f"\nStop reason: {event['messageStop']['stopReason']}")

            if "metadata" in event:
                metadata = event["metadata"]
                if "usage" in metadata:
                    print("\nToken usage")
                    print(f"Input tokens: {metadata['usage']['inputTokens']}")
                    print(f"Output tokens: {metadata['usage']['outputTokens']}")
                    print(f"Total tokens: {metadata['usage']['totalTokens']}")

# Example usage
system_prompt = """You are an app that creates playlists for a radio station
  that plays rock and pop music. Only return song names and the artist."""

input_text = "Create a list of 3 pop songs."
messages = [{"role": "user", "content": [{"text": input_text}]}]
system_prompts = [{"text": system_prompt}]
inference_config = {"temperature": 0.5, "topP": 0.9}

stream_conversation(
    bedrock_client,
    "us.meta.llama3-2-3b-instruct-v1:0",
    messages,
    system_prompts,
    inference_config,
)
```

![](../../_assets/images/4c36b67f1658-0c06f61bf4224f9de6e5879afd6ec35c0a4f56e40271b5648941d9e9a83726df.webp)

### Invoke Model Stream API

`invoke_model_with_response_stream` 方法支持特定于模型格式的流式传输：

#### Anthropic Claude

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Claude streaming with Anthropic message format
request_body = {
    "anthropic_version": "bedrock-2023-05-31",
    "max_tokens": 1000,
    "temperature": 0.7,
    "messages": [
        {
            "role": "user",
            "content": "Tell me about the benefits of LLM observability"
        }
    ]
}

response = bedrock_client.invoke_model_with_response_stream(
    modelId="us.anthropic.claude-sonnet-4-6",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

# Simple streaming - just print the events
for event in response["body"]:
    chunk = json.loads(event["chunk"]["bytes"])
    print(chunk)
```

#### Amazon Nova

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Nova streaming with Amazon's nested content format
request_body = {
    "messages": [
        {
            "role": "user",
            "content": [
                {
                    "text": "Tell me about the benefits of LLM observability"
                }
            ]
        }
    ],
    "inferenceConfig": {
        "max_new_tokens": 1000,
        "temperature": 0.7
    }
}

response = bedrock_client.invoke_model_with_response_stream(
    modelId="us.amazon.nova-pro-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

# Simple streaming - just print the events
for event in response["body"]:
    chunk = json.loads(event["chunk"]["bytes"])
    print(chunk)
```

#### Meta Llama

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Llama streaming with prompt-based format and special tokens
request_body = {
    "prompt": "<|begin_of_text|><|start_header_id|>user<|end_header_id|>\n\nTell me about the benefits of LLM observability<|eot_id|><|start_header_id|>assistant<|end_header_id|>\n\n",
    "max_gen_len": 1000,
    "temperature": 0.7,
    "top_p": 0.9
}

response = bedrock_client.invoke_model_with_response_stream(
    modelId="us.meta.llama3-1-8b-instruct-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

# Simple streaming - just print the events
for event in response["body"]:
    chunk = json.loads(event["chunk"]["bytes"])
    print(chunk)
```

#### Mistral AI

```python wordWrap
import json
import os
import boto3
from opik.integrations.bedrock import track_bedrock

# Set project name via environment variable
os.environ["OPIK_PROJECT_NAME"] = "bedrock-integration-demo"

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client)

# Mistral streaming with OpenAI-like message format
request_body = {
    "messages": [
        {
            "role": "user",
            "content": [
                {
                    "type": "text",
                    "text": "Tell me about the benefits of LLM observability"
                }
            ]
        }
    ],
    "max_tokens": 1000,
    "temperature": 0.7,
    "top_p": 0.9
}

response = bedrock_client.invoke_model_with_response_stream(
    modelId="us.mistral.pixtral-large-2502-v1:0",
    body=json.dumps(request_body),
    contentType="application/json",
    accept="application/json"
)

# Simple streaming - just print the events
for event in response["body"]:
    chunk = json.loads(event["chunk"]["bytes"])
    print(chunk)
```

## 高级用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每一步的 Trace。如果在某个步骤中调用了 Bedrock，该 LLM 调用会关联到对应的步骤：

```python wordWrap
import boto3
from opik import track
from opik.integrations.bedrock import track_bedrock

# Initialize and track the Bedrock client
bedrock_client = boto3.client("bedrock-runtime", region_name="us-east-1")
bedrock_client = track_bedrock(bedrock_client, project_name="bedrock-integration-demo")

MODEL_ID = "us.anthropic.claude-sonnet-4-6"

@track
def generate_story(prompt):
    res = bedrock_client.converse(
        modelId=MODEL_ID, 
        messages=[{"role": "user", "content": [{"text": prompt}]}],
        inferenceConfig={"temperature": 0.7, "maxTokens": 1000}
    )
    return res["output"]["message"]["content"][0]["text"]

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    res = bedrock_client.converse(
        modelId=MODEL_ID, 
        messages=[{"role": "user", "content": [{"text": prompt}]}],
        inferenceConfig={"temperature": 0.7, "maxTokens": 500}
    )
    return res["output"]["message"]["content"][0]["text"]

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

现在可以在 UI 中查看该 Trace，其中层级化的 Span 展示了不同步骤之间的关系：

![](../../_assets/images/c14b86f824b9-479ef5a8412435555b6c9f2fcc7ad44e486f2a8c22ab4007991a66f63c12dc5a.webp)

## 成本跟踪

`track_bedrock` 包装器会自动跟踪所有受支持的 AWS Bedrock 模型的 token 用量和成本，无论你使用的是 Converse API 还是 Invoke Model API。

> **提示**
>
> 尽管通过 InvokeModel API 访问的模型（Anthropic、Amazon、Meta、Mistral）之间输入/输出格式不同，Opik 仍会自动检测响应格式，并为所有模型提取统一的成本和用量信息。因此，即使你无法使用统一的 Converse API，也仍然可以通过我们的集成获得主要的跟踪能力。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* Token 用量详情
* 基于 Bedrock 定价的每请求成本
* Trace 总成本

> **提示**
>
> 在[支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型和提供商的完整列表。