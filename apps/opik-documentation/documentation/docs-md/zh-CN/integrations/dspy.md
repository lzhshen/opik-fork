> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# DSPy 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 DSPy 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[DSPy](https://dspy.ai/) 是一个用于对语言模型进行编程（而非提示）的框架。

本指南将展示如何将 Opik 与 DSPy 集成，使所有 DSPy 调用都以 Trace 的形式记录到 Opik 中。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=dspy\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=dspy\&utm_campaign=opik)并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，更多信息请参阅[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保你已安装 `opik` 和 `dspy`：

```bash wordWrap
pip install opik dspy
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关以下内容的详细说明，请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs 云版本 vs 企业版**设置
* **配置文件**与环境变量

### 配置 DSPy

要配置 DSPy，你需要拥有 LLM 服务提供方的 API 密钥。本示例中我们使用 OpenAI。你可以[在此页面查找或创建你的 OpenAI API Key](https://platform.openai.com/settings/organization/api-keys)。

你可以将其设置为环境变量：

```bash wordWrap
export OPENAI_API_KEY="YOUR_API_KEY"
```

或通过代码设置：

```python wordWrap
import os
import getpass

if "OPENAI_API_KEY" not in os.environ:
    os.environ["OPENAI_API_KEY"] = getpass.getpass("Enter your OpenAI API key: ")
```

## 记录 DSPy 调用

为了将 Trace 记录到 Opik，你需要设置 `opik` 回调：

```python wordWrap
import dspy
from opik.integrations.dspy.callback import OpikCallback

lm = dspy.LM("openai/gpt-4o-mini")

project_name = "DSPY"
opik_callback = OpikCallback(project_name=project_name, log_graph=True)

dspy.configure(lm=lm, callbacks=[opik_callback])

cot = dspy.ChainOfThought("question -> answer")
cot(question="What is the meaning of life?")
```

Trace 现已记录到 Opik 平台：

![](../../_assets/images/c93774c4952c-9e102d28b88ac9ea759ba05fb00b0e4ce50b1e0d9fffd37ec4b4d2218415a73c.webp)

如果在 `OpikCallback` 中将 `log_graph` 设置为 `True`，则每个模块的 graph 也会显示在 “Agent graph” 标签页中：

![](../../_assets/images/aeb55c3b3054-eb45869d2e7ea0a1884e7fdb582c359a54a872a24e6532b9591cb7700d09b073.webp)