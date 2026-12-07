> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 的 Guardrails AI 校验跟踪

> 从这里开始将 Opik 集成到基于 Guardrails AI 的生成式 AI 应用中，实现校验跟踪、合规监控与护栏评估。

[Guardrails AI](https://github.com/guardrails-ai/guardrails) 是一个用于校验输入和输出的框架

本指南将使用一个简单示例，把护栏校验步骤作为 Trace 记录到 Opik，并为它们添加校验结果标签。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=guardrails-ai\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=guardrails-ai\&utm_campaign=opik) 并获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

## 入门

### 安装

首先，确保已安装 `opik` 和 `guardrails-ai`：

```bash wordWrap
pip install opik guardrails-ai
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Guardrails AI

要使用 Guardrails AI，你需要配置 OpenAI API Key。如果你使用其他提供商，可将其替换为所需的 API Key。你可以[在此页面查找或创建 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

你可以将其设置为环境变量：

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

我们还需要从 Guardrails Hub 安装礼貌性检查：

```bash wordWrap
guardrails hub install hub://guardrails/politeness_check
```

## 记录校验 Trace

要将 Trace 记录到 Opik，你需要使用 `track_guardrails` 函数跟踪 Guard 对象。

```python wordWrap
from guardrails import Guard, OnFailAction
from guardrails.hub import PolitenessCheck

from opik.integrations.guardrails import track_guardrails

politeness_check = PolitenessCheck(
    llm_callable="gpt-3.5-turbo", on_fail=OnFailAction.NOOP
)

guard: Guard = Guard()
if hasattr(guard, "use_many"):
    guard = guard.use_many(politeness_check)
else:
    guard = guard.use(politeness_check)
guard = track_guardrails(guard, project_name="guardrails-integration-example")

guard.validate(
    "Would you be so kind to pass me a cup of tea?",
)
guard.validate(
    "Shut your mouth up and give me the tea.",
)
```

现在每次校验都会作为 Trace 记录到 Opik

该 Trace 现在可以在 Opik 平台中查看：

![](../../_assets/images/d3ecd2ba5197-f6f1c15ce4580b67bc3cbc507c8d249493d055b8e0243026f325d8ed92f7945f.webp)