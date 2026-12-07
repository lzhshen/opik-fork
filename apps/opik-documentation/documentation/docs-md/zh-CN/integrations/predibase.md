> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Predibase 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Predibase 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

Predibase 是一个用于微调和服务开源大语言模型（LLM）的平台，构建于开源项目 [LoRAX](https://loraexchange.ai/) 之上。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=predibase\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=predibase\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

## 跟踪 LLM 调用

Predibase 可用于服务开源 LLM，并作为模型提供商集成在 LangChain 中。我们将借助 Opik 与 LangChain 的集成来跟踪使用 Predibase 模型发起的 LLM 调用。

## 快速开始

### 安装

要使用 Opik 与 Predibase 的集成，你需要同时安装 `opik`、`predibase` 和 `langchain` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik predibase langchain
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关以下内容的详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 Predibase

你还需要将 `PREDIBASE_API_TOKEN` 环境变量设置为你的 Predibase API Token。可以将其设置为环境变量：

```bash wordWrap
export PREDIBASE_API_TOKEN=<your-predibase-api-token>
```

或者以编程方式设置：

```python wordWrap
import os
import getpass

if "PREDIBASE_API_TOKEN" not in os.environ:
    os.environ["PREDIBASE_API_TOKEN"] = getpass.getpass("Enter your Predibase API token: ")
```

## 记录 LLM 调用

为了将 LLM 调用记录到 Opik，你需要使用 LangChain 集成中的 `OpikTracer` 包装 Predibase 模型。使用包装后的模型发起调用时，所有调用都会记录到 Opik：

```python wordWrap
import os
from langchain_community.llms import Predibase
from opik.integrations.langchain import OpikTracer

os.environ["OPIK_PROJECT_NAME"] = "predibase-integration-demo"

# Create the Opik tracer
opik_tracer = OpikTracer(tags=["predibase", "langchain"])

# Create Predibase model
model = Predibase(
    model="mistral-7b",
    predibase_api_key=os.environ.get("PREDIBASE_API_TOKEN"),
)

# Test the model with Opik tracing
response = model.invoke(
    "Can you recommend me a nice dry wine?",
    config={
        "temperature": 0.5,
        "max_new_tokens": 1024,
        "callbacks": [opik_tracer]
    }
)
print(response)
```

除了将 OpikTracer 传给 invoke 方法，你也可以在创建 `Predibase` 对象时定义它：

```python wordWrap
model = Predibase(
    model="mistral-7b",
    predibase_api_key=os.environ.get("PREDIBASE_API_TOKEN"),
).with_config({"callbacks": [opik_tracer]})
```

> **提示**
>
> 你可以在 [LangChain 集成指南](langchain.md)中进一步了解 Opik 与 LangChain 的集成。

现在，该 Trace 已可在 Opik UI 中查看，以便进一步分析。

![](../../_assets/images/23a524bf4936-ccab9f577eec5557391a176904dea3323476d7a79067dfca32d37f39e018b393.webp)

## 高级用法

### SequentialChain 示例

现在，让我们创建一个更复杂的链并通过 Opik 跟踪运行它：

```python wordWrap
from langchain.chains import LLMChain, SimpleSequentialChain
from langchain_core.prompts import PromptTemplate

# Synopsis chain
template = """You are a playwright. Given the title of play, it is your job to write a synopsis for that title.

Title: {title}
Playwright: This is a synopsis for the above play:"""
prompt_template = PromptTemplate(input_variables=["title"], template=template)
synopsis_chain = LLMChain(llm=model, prompt=prompt_template)

# Review chain
template = """You are a play critic from the New York Times. Given the synopsis of play, it is your job to write a review for that play.

Play Synopsis:
{synopsis}
Review from a New York Times play critic of the above play:"""
prompt_template = PromptTemplate(input_variables=["synopsis"], template=template)
review_chain = LLMChain(llm=model, prompt=prompt_template)

# Overall chain
overall_chain = SimpleSequentialChain(
    chains=[synopsis_chain, review_chain], verbose=True
)

# Run the chain with Opik tracing
review = overall_chain.run("Tragedy at sunset on the beach", callbacks=[opik_tracer])
print(review)
```

### 访问已记录的 Trace

我们可以访问 Opik tracer 收集的 Trace ID：

```python wordWrap
traces = opik_tracer.created_traces()
print("Collected trace IDs:", [trace.id for trace in traces])

# Flush traces to ensure all data is logged
opik_tracer.flush()
```

### 微调 LLM 示例

最后，让我们使用微调模型并通过 Opik 跟踪：

**注意：** 要使用微调模型，你需要拥有该模型的访问权限以及正确的模型 ID。除非更新 `model` 和 `adapter_id`，否则下面代码将返回 `NotFoundError`。

```python wordWrap
fine_tuned_model = Predibase(
    model="my-base-LLM",
    predibase_api_key=os.environ.get("PREDIBASE_API_TOKEN"),
    predibase_sdk_version=None,
    adapter_id="my-finetuned-adapter-id",
    adapter_version=1,
    **{
        "api_token": os.environ.get("HUGGING_FACE_HUB_TOKEN"),
        "max_new_tokens": 5,
    },
)

# Configure the Opik tracer
fine_tuned_model = fine_tuned_model.with_config({"callbacks": [opik_tracer]})

# Invoke the fine-tuned model
response = fine_tuned_model.invoke(
    "Can you help categorize the following emails into positive, negative, and neutral?",
    **{"temperature": 0.5, "max_new_tokens": 1024},
)
print(response)

# Final flush to ensure all traces are logged
opik_tracer.flush()
```

## 跟踪微调训练任务

如果你使用 Predibase 微调 LLM，建议使用 Predibase 与 Comet Experiment Management 功能的集成。你可以在 Predibase 文档的 [Comet 集成指南](https://docs.predibase.com/integrations/comet)中了解如何配置。如果你已经使用某个 Experiment Tracking 平台，也值得确认它是否提供与 Predibase 的集成。