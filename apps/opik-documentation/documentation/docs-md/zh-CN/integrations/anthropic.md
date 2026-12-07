> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Anthropic 的 Opik 可观测性

> 从这里开始，将 Opik 集成到基于 Anthropic 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Anthropic](https://www.anthropic.com/) 是一家 AI 安全与研究公司，致力于构建可靠、可解释且可引导的 AI 系统。

本指南介绍如何将 Opik 与 Anthropic Python SDK 集成。通过使用 opik 提供的 `track_anthropic` 方法，你可以轻松地在 Opik 项目中跟踪和评估 Anthropic API 调用，因为 Opik 会自动记录输入提示词、所使用的模型、token 用量以及生成的响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=anthropic\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=anthropic\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

要开始跟踪你的 Anthropic LLM 调用，需要同时安装 `opik` 和 `anthropic` 包。可以使用 pip 安装：

```bash wordWrap
pip install opik anthropic
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明请参阅 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 部署
* **配置文件**与环境变量

### 配置 Anthropic

要配置 Anthropic，你需要设置 Anthropic API Key。你可以在[此页面查找或创建 Anthropic API Key](https://console.anthropic.com/settings/keys)。

可以将其设置为环境变量：

```bash wordWrap
export ANTHROPIC_API_KEY="YOUR_API_KEY"
```

或通过代码设置：

```python wordWrap
import os
import getpass

if "ANTHROPIC_API_KEY" not in os.environ:
    os.environ["ANTHROPIC_API_KEY"] = getpass.getpass("Enter your Anthropic API key: ")
```

## 记录 LLM 调用

为了将 LLM 调用记录到 Opik，你需要使用 `track_anthropic` 包装 anthropic 客户端。使用该包装后的客户端发起调用时，所有调用都会被记录到 Opik：

```python wordWrap
import anthropic
from opik.integrations.anthropic import track_anthropic

anthropic_client = anthropic.Anthropic()
anthropic_client = track_anthropic(anthropic_client, project_name="anthropic-integration-demo")

PROMPT = "Why is it important to use a LLM Monitoring like CometML Opik tool that allows you to log traces and spans when working with Anthropic LLM Models?"

response = anthropic_client.messages.create(
    model="claude-sonnet-4-6",
    max_tokens=1024,
    messages=[
        {"role": "user", "content": PROMPT}
    ]
)
print("Response", response.content[0].text)
```

![](../../_assets/images/35008961d54a-ad159be2c4053785fb838c1e468aaa40c58ae0c84ebe0bcf1b98c3539a29719b.webp)

## 高级用法

### 与 `@track` 装饰器配合使用

如果你的 LLM 流水线包含多个步骤，可以使用 `@track` 装饰器为每个步骤记录 Trace。如果 Anthropic 在其中一个步骤中被调用，该 LLM 调用会关联到相应的步骤：

```python wordWrap
import anthropic
from opik import track
from opik.integrations.anthropic import track_anthropic

os.environ["OPIK_PROJECT_NAME"] = "anthropic-integration-demo"

anthropic_client = anthropic.Anthropic()
anthropic_client = track_anthropic(anthropic_client)

@track
def generate_story(prompt):
    res = anthropic_client.messages.create(
        model="claude-sonnet-4-6",
        max_tokens=1024,
        messages=[{"role": "user", "content": prompt}],
    )
    return res.content[0].text

@track
def generate_topic():
    prompt = "Generate a topic for a story about Opik."
    res = anthropic_client.messages.create(
        model="claude-sonnet-4-6",
        max_tokens=1024,
        messages=[{"role": "user", "content": prompt}],
    )
    return res.content[0].text

@track
def generate_opik_story():
    topic = generate_topic()
    story = generate_story(topic)
    return story

# Execute the multi-step pipeline
generate_opik_story()
```

现在可以在 UI 中查看该 Trace，层级化的 Span 展示了不同步骤之间的关系：

![](../../_assets/images/3f2566aea23e-d3d091ba2b09aea4e720165620ac4dffa3820a57dfefb6d1ee07c4f60eaf6641.webp)

## 成本跟踪

`track_anthropic` 包装器会自动跟踪所有受支持的 Anthropic 模型的 token 用量与成本。

成本信息会被自动捕获并显示在 Opik UI 中，包括：

* token 用量明细
* 基于 Anthropic 定价的单次请求成本
* Trace 总成本

> **提示**
>
> 在[受支持的模型](../tracing/advanced/cost_tracking.md)页面查看受支持模型与服务商的完整列表。