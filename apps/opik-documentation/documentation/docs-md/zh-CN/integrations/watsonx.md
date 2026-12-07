> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 IBM watsonx 可观测性

> 从这里开始，把 Opik 集成到你基于 IBM watsonx 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[watsonx](https://www.ibm.com/products/watsonx-ai) 是面向 AI 构建者的新一代企业级工作室，用于训练、验证、调优和部署 AI 模型。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=watsonx\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=watsonx\&utm_campaign=opik)并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 入门

### 安装

要开始跟踪你的 watsonx LLM 调用，可以使用我们的 [LiteLLM 集成](litellm.md)。你需要同时安装 `opik` 和 `litellm` 这两个包。可以使用 pip 安装：

```bash wordWrap
pip install opik litellm
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)了解以下方面的详细说明：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

> **信息**
>
> 如果你无法在 watsonx 上使用我们的 LiteLLM 集成，请[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)

### 配置 watsonx

要配置 watsonx，你需要具备：

* 端点 URL：该参数的文档见[这里](https://cloud.ibm.com/apidocs/watsonx-ai#endpoint-url)
* Watsonx API Key：该参数的文档见[这里](https://cloud.ibm.com/docs/iam?topic=iam-userapikey)
* Watsonx Token：该参数的文档见[这里](https://cloud.ibm.com/docs/iam?topic=iam-iamtoken_from_apikey#iamtoken_from_apikey)
* （可选）Watsonx Project ID：可在项目的 Manage 部分找到。

准备好这些信息后，可以将它们设置为环境变量：

```python wordWrap
import os

os.environ["WATSONX_URL"] = ""  # (required) Base URL of your WatsonX instance
# (required) either one of the following:
os.environ["WATSONX_API_KEY"] = ""  # IBM cloud API key
os.environ["WATSONX_TOKEN"] = ""  # IAM auth token
# optional - can also be passed as params to completion() or embedding()
# os.environ["WATSONX_PROJECT_ID"] = "" # Project ID of your WatsonX instance
# os.environ["WATSONX_DEPLOYMENT_SPACE_ID"] = "" # ID of your deployment space to use deployed models
```

## 记录 LLM 调用

要将 LLM 调用记录到 Opik，你需要创建 OpikLogger 回调。创建 OpikLogger 回调并添加到 LiteLLM 之后，你就可以像往常一样调用 LiteLLM：

```python wordWrap
from litellm.integrations.opik.opik import OpikLogger
import litellm
import os

os.environ["OPIK_PROJECT_NAME"] = "watsonx-integration-demo"

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

prompt = """
Write a short two sentence story about Opik.
"""

response = litellm.completion(
    model="watsonx/ibm/granite-13b-chat-v2",
    messages=[{"role": "user", "content": prompt}]
)

print(response.choices[0].message.content)
```

![](../../_assets/images/127189dd7b6f-875de23ff61211be1c0c4d45bcba72a762edcf86a2f1e5fa96ef30b41d44596b.webp)

## 高级用法

### 配合 `@track` 装饰器使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器记录每个步骤的 Trace。如果在其中某个步骤中调用了 WatsonX，该 LLM 调用会关联到对应的步骤：

```python wordWrap
from opik import track
from opik.opik_context import get_current_span_data
import litellm

@track
def generate_story(prompt):
    response = litellm.completion(
        model="watsonx/ibm/granite-13b-chat-v2",
        messages=[{"role": "user", "content": prompt}],
        metadata={
            "opik": {
                "current_span_data": get_current_span_data(),
            },
        },
    )
    return response.choices[0].message.content

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    response = litellm.completion(
        model="watsonx/ibm/granite-13b-chat-v2",
        messages=[{"role": "user", "content": prompt}],
        metadata={
            "opik": {
                "current_span_data": get_current_span_data(),
            },
        },
    )
    return response.choices[0].message.content

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

![](../../_assets/images/7c571ab41b2a-4daa48d1d37cc8d7943a3aba8995d6dbb958d1b561d33e3ee91b49994180e921.webp)