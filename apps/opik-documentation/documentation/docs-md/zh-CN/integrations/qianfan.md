> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Qianfan 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Qianfan 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Baidu Qianfan](https://cloud.baidu.com/doc/qianfan/index.html) 提供兼容 OpenAI 的
API 端点，用于访问托管模型。本指南说明如何将 OpenAI SDK 与
Opik 配合使用，以追踪和评估 Qianfan 调用。

## 快速开始

首先，确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

你需要一个 Qianfan API Key 和一个兼容 OpenAI 的 Base URL。Qianfan
兼容 OpenAI 的 Base URL 为：

`https://api.baiduqianfan.ai/v1`

有关最新的配置步骤和模型列表，请参阅 [Qianfan 文档](https://intl.cloud.baidu.com/en/doc/qianfan/s/qm8qxemze-intl-en)。

## 追踪 Qianfan API 调用

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Initialize the OpenAI client with your Qianfan base URL
client = OpenAI(
    base_url="https://api.baiduqianfan.ai/v1",
    api_key="bce-v3/ALTAK-XXXXXXXX/XXXXXXXXXXXXXXXX",  # Qianfan bearer token
    default_headers={"appid": "app-xxxxxx"}  # Optional Qianfan appid
)
client = track_openai(client)

response = client.chat.completions.create(
    model="ernie-4.0-turbo-8k",  # Use a model name from Qianfan
    messages=[
        {"role": "user", "content": "Hello, world!"}
    ],
    temperature=0.7,
    max_tokens=100
)

print(response.choices[0].message.content)
```

## 高级用法

### 与 @track 装饰器配合使用

你可以将已追踪的客户端与 Opik 的 `@track` 装饰器结合使用，实现
端到端追踪：

```python wordWrap
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

client = OpenAI(
    base_url="https://api.baiduqianfan.ai/v1",
    api_key="bce-v3/ALTAK-XXXXXXXX/XXXXXXXXXXXXXXXX",  # Qianfan bearer token
    default_headers={"appid": "app-xxxxxx"}  # Optional Qianfan appid
)
client = track_openai(client)

@track
def summarize_report(text: str) -> str:
    response = client.chat.completions.create(
        model="ernie-4.0-turbo-8k",
        messages=[
            {"role": "user", "content": text}
        ]
    )

    return response.choices[0].message.content

summary = summarize_report("Summarize this report in 3 bullets.")
print(summary)
```

## 故障排查

### 常见问题

1. **认证错误**：确认你的 API Key 有效且有权访问 Qianfan
2. **模型未找到**：确认模型名称与 Qianfan 中可用的模型一致
3. **Base URL 问题**：确保使用的是 Qianfan 提供的兼容 OpenAI 的端点

### 获取帮助

* 查阅 [Qianfan 文档](https://cloud.baidu.com/doc/qianfan/index.html)
* 查看 Opik 追踪文档了解配置细节：[/tracing/advanced/sdk_configuration](../tracing/advanced/sdk_configuration.md)

## 后续步骤

将 Qianfan 与 Opik 集成后，你可以：

* [评估你的 LLM 应用](../evaluation/overview.md)
* [创建数据集](../evaluation/advanced/manage_datasets.md)
* [收集反馈](../tracing/advanced/annotate_traces.md)
* [监控 Trace](../tracing/concepts.md)

有关兼容 OpenAI 的 API 的更多信息，请参阅
[OpenAI 集成指南](openai.md)。