> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# MiniMax 的 Opik 可观测性

> 通过 OpenAI 兼容或 Anthropic 兼容 API，使用 Opik 追踪 MiniMax 模型调用。

MiniMax 为其语言模型提供了 OpenAI 兼容和 Anthropic 兼容的 API。Opik 可以通过包装对应的 Python SDK 客户端来追踪这两种协议。

## 安装依赖

安装 Opik 以及你将使用的协议对应的 SDK：

```bash wordWrap
pip install opik openai anthropic
```

为你的部署配置 Opik：

```bash wordWrap
opik configure
```

设置 MiniMax API key：

```bash wordWrap
export MINIMAX_API_KEY="<MINIMAX_API_KEY>"
```

## 选择端点

根据你的账号所在区域和 SDK 协议使用相应的端点：

| 区域 | OpenAI 兼容 base URL    | Anthropic 兼容 base URL        |
| ------ | ----------------------------- | ------------------------------------ |
| 全球 | `https://api.minimax.io/v1`   | `https://api.minimax.io/anthropic`   |
| 中国 | `https://api.minimaxi.com/v1` | `https://api.minimaxi.com/anthropic` |

你可以在 [MiniMax 全球文档](https://platform.minimax.io/docs) 或 [MiniMax 中国文档](https://platform.minimaxi.com/docs) 中找到更多 API 细节。

## 追踪 OpenAI 兼容调用

使用 `track_openai` 包装 OpenAI 客户端，并传入 MiniMax 的 base URL：

```python wordWrap
import os

from openai import OpenAI
from opik.integrations.openai import track_openai

client = OpenAI(
    api_key=os.environ["MINIMAX_API_KEY"],
    base_url="https://api.minimax.io/v1",
)
client = track_openai(client, project_name="minimax-demo")

response = client.chat.completions.create(
    model="MiniMax-M3",
    messages=[{"role": "user", "content": "Explain observability in one sentence."}],
)

print(response.choices[0].message.content)
```

如果你的账号属于中国区，请将 `base_url` 改为 `https://api.minimaxi.com/v1`。

## 追踪 Anthropic 兼容调用

使用 `track_anthropic` 包装 Anthropic 客户端，并传入 MiniMax 的 base URL：

```python wordWrap
import os

import anthropic
from opik.integrations.anthropic import track_anthropic

client = anthropic.Anthropic(
    api_key=os.environ["MINIMAX_API_KEY"],
    base_url="https://api.minimax.io/anthropic",
)
client = track_anthropic(client, project_name="minimax-demo")

response = client.messages.create(
    model="MiniMax-M3",
    max_tokens=512,
    messages=[{"role": "user", "content": "Explain observability in one sentence."}],
)

print(response.content[0].text)
```

如果你的账号属于中国区，请将 `base_url` 改为 `https://api.minimaxi.com/anthropic`。

## 模型标识符

使用你的 MiniMax 账号所提供的模型标识符。当前的文本模型标识符包括：

* `MiniMax-M3`
* `MiniMax-M2.7`

被包装的客户端会保留正常的 SDK 响应对象，同时 Opik 会记录请求、响应、token 用量和模型元数据。