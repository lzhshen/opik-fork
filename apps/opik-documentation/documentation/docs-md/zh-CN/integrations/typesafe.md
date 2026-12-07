> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 TypeSafe AI（Python）

> 从这里开始，将 Opik 集成到基于 TypeSafe AI 的应用，实现 System One（Jev）决策的端到端可观测性。

[TypeSafe AI](https://typesafe.ai/) 提供诸如 Jev 的 System One 模型：它们不生成文本，而是针对一段状态回答带类型的问题（是/否、选择、评分），并返回可供软件直接据此行动的校准概率。

本指南说明如何将 Opik 与 TypeSafe AI Python SDK（`typesafe-sdk`）集成。通过使用 Opik 提供的 `track_typesafe` 方法，你可以轻松在 Opik 项目中追踪和评估 TypeSafe AI 调用，因为 Opik 会自动记录你所提的问题、使用的模型、token 用量以及返回的答案。

> **信息**
>
> TypeSafe AI 目前处于早期访问阶段。此集成面向 `typesafe-sdk` 0.7.0 或更新版本。

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=typesafe\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=typesafe\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情参见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装

首先，确保你已安装 `opik` 和 `typesafe-sdk` 两个包：

```bash wordWrap
pip install opik "typesafe-sdk>=0.7.0,<1"
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。有关详细说明，请参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 TypeSafe AI

要配置 TypeSafe AI，你需要有 TypeSafe AI API key。你可以在 [TypeSafe AI 控制台](https://console.typesafe.ai/)创建。

你可以将其设置为环境变量：

```bash wordWrap
export TYPESAFE_API_KEY="YOUR_API_KEY"
```

或以编程方式设置：

```python wordWrap
import os
import getpass

if "TYPESAFE_API_KEY" not in os.environ:
    os.environ["TYPESAFE_API_KEY"] = getpass.getpass("Enter your TypeSafe AI API key: ")
```

## 记录 TypeSafe AI 调用

要将 TypeSafe AI 调用记录到 Opik，请用 `track_typesafe` 包装 TypeSafe 客户端。使用被包装客户端的全部调用都会记录到 Opik。如果调用发生在由 `@track` 装饰的函数内，则它会作为该函数 Trace 的一部分被记录，这样你就能在请求该决策的步骤上下文中查看它：

```python wordWrap
import os
from typesafe_sdk import Choice, Noul, Score, TypeSafeClient
from opik import track
from opik.integrations.typesafe import track_typesafe

os.environ["OPIK_PROJECT_NAME"] = "typesafe-integration-demo"

client = track_typesafe(TypeSafeClient())


@track
def triage_ticket(ticket: str) -> dict:
    response = client.system_one(
        state={"document": ticket},
        questions={
            "category": Choice(
                instructions="What is this ticket about?",
                criteria={"billing": None, "technical": None, "other": None},
            ),
            "is_urgent": Noul(instructions="The message conveys urgency"),
            "frustration": Score(
                instructions="How frustrated is the customer?",
                criteria=["calm", "annoyed", "furious"],
            ),
        },
    )
    return {
        "category": response.choices["category"].choice,
        "is_urgent": response.nouls["is_urgent"].noul > 0.5,
        "frustration": response.scores["frustration"].score,
    }


print(triage_ticket("I was charged twice. Please fix this ASAP."))
```

现在可以在 Opik UI 中查看该 Trace，其中 TypeSafe AI 调用嵌套在 `triage_ticket` 步骤下。自定义请求头永远不会被记录，因此凭据不会出现在你的 Trace 中。

`track_typesafe` 对异步客户端的工作方式相同：

```python wordWrap
import asyncio
from typesafe_sdk import AsyncTypeSafeClient, Noul
from opik.integrations.typesafe import track_typesafe


async def main():
    async with track_typesafe(AsyncTypeSafeClient()) as client:
        response = await client.system_one(
            state="I was charged twice. Please help.",
            questions={"billing": Noul(instructions="Is this about billing?")},
        )
        print(response.nouls["billing"].noul)


asyncio.run(main())
```

## 追踪纯 HTTP 请求

如果你直接调用 TypeSafe AI REST API 而不使用 `typesafe-sdk`，仍然可以把调用记录到 Opik。将请求包装在由 `@track(type="llm")` 装饰的函数中，并在返回之前使用 `opik_context.update_current_span` 记录用量、提供商和模型：

```python wordWrap
import os
import requests
from opik import opik_context, track

os.environ["OPIK_PROJECT_NAME"] = "typesafe-integration-demo"

TYPESAFE_API_URL = "https://api.typesafe.ai/v1/systemone"


@track(type="llm", name="system_one")
def system_one(state: str, questions: dict, model: str = "jev-latest") -> dict:
    response = requests.post(
        TYPESAFE_API_URL,
        headers={"Authorization": f"Bearer {os.environ['TYPESAFE_API_KEY']}"},
        json={"state": state, "model": model, "questions": questions},
        timeout=10,
    )
    response.raise_for_status()
    body = response.json()

    usage = body.get("usage", {})
    opik_context.update_current_span(
        provider="typesafe",
        model=body.get("model", model),
        usage={
            "prompt_tokens": usage.get("input_tokens", 0),
            "completion_tokens": usage.get("output_tokens", 0),
            "total_tokens": usage.get("input_tokens", 0) + usage.get("output_tokens", 0),
        },
    )
    return body["answers"]


answers = system_one(
    state="I was charged twice. Please help.",
    questions={"billing": {"type": "noul", "instructions": "Is this about billing?"}},
)
print(answers["billing"]["noul"])
```

随后该调用在 Opik 中的显示方式与通过 `track_typesafe` 发起的调用相同。

## 成本追踪

`track_typesafe` 集成会根据模型和提供商，自动为每个被追踪的调用记录 token 用量和预估成本。TypeSafe AI 仅对输入 token 计费，因此预估成本反映每次 `system_one` 调用的输入 token。

成本信息会自动采集并显示在 Opik UI 中，包括：

* **每个 Trace 的成本**
* **总成本**，在项目层级汇总

## 支持的方法

`track_typesafe` 会记录对以下方法的调用：

* `TypeSafeClient.system_one()`
* `AsyncTypeSafeClient.system_one()`