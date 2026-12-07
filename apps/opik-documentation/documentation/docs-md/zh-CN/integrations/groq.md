> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 的 Groq 可观测性

> 从这里开始将 Opik 集成到基于 Groq 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Groq](https://groq.com/) 是快速 AI 推理服务。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=groq\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=groq\&utm_campaign=opik) 并获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

## 入门

### 安装

要开始跟踪你的 Groq LLM 调用，可以使用我们的 [LiteLLM 集成](litellm.md)。你需要同时安装 `opik` 和 `litellm` 包，可通过 pip 安装：

```bash wordWrap
pip install opik litellm
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

> **信息**
>
> 如果你无法在 Groq 上使用我们的 LiteLLM 集成，请[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)

### 配置 Groq

要配置 Groq，你需要拥有 Groq API Key。你可以在[此页面](https://console.groq.com/keys)创建和管理 Groq API Key。

你可以将其设置为环境变量：

```bash wordWrap
export GROQ_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "GROQ_API_KEY" not in os.environ:
    os.environ["GROQ_API_KEY"] = getpass.getpass("Enter your Groq API key: ")
```

## 记录 LLM 调用

要将 LLM 调用记录到 Opik，你需要创建 OpikLogger 回调。创建 OpikLogger 回调并将其添加到 LiteLLM 后，你就可以像平常一样调用 LiteLLM：

```python wordWrap
from litellm.integrations.opik.opik import OpikLogger
import litellm
import os

os.environ["OPIK_PROJECT_NAME"] = "groq-integration-demo"

opik_logger = OpikLogger()
litellm.callbacks = [opik_logger]

prompt = """
Write a short two sentence story about Opik.
"""

response = litellm.completion(
    model="groq/llama3-8b-8192",
    messages=[{"role": "user", "content": prompt}]
)

print(response.choices[0].message.content)
```

![](../../_assets/images/ab461f297870-36cf783df62d57c471089e3a3fe10edbbab2946d2180f69638f1310b69726b03.webp)

## 高级用法

### 与 `@track` 装饰器配合使用

如果你在通过 [`@track`](../tracing/advanced/log_traces.md#使用函数装饰器) 装饰器跟踪的函数中使用 LiteLLM，需要将 `current_span_data` 作为 metadata 传给 `litellm.completion` 调用：

```python wordWrap
from opik import track
from opik.opik_context import get_current_span_data
import litellm

@track
def generate_story(prompt):
    response = litellm.completion(
        model="groq/llama3-8b-8192",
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
        model="groq/llama3-8b-8192",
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

![](../../_assets/images/779bb366e76c-2ed6dd72ea6dcbc6e620cb05b2df0ebb77c1ba0bacee398e1d3b2cd5d562ee6c.webp)