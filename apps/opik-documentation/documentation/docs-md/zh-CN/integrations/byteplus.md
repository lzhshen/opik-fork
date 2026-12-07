> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 实现 BytePlus 可观测性

> 从这里开始，将 Opik 集成到基于 BytePlus 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试和优化。

[BytePlus](https://www.byteplus.com/) 是字节跳动的 AI 原生企业平台，提供 ModelArk——一套全面的平台即服务（PaaS）解决方案，用于部署和使用强大的大语言模型。它提供对 SkyLark 模型、DeepSeek V3.1、Kimi-K2 及其他前沿 AI 模型的访问，具备企业级安全性和可扩展性。

本指南说明如何使用 OpenAI SDK 将 Opik 与 BytePlus 集成。BytePlus 提供与 OpenAI 兼容的 API endpoint，使你可以使用标准 OpenAI 客户端调用 BytePlus 模型。

## 快速开始

首先，确保已安装 `opik` 和 `openai` 两个包：

```bash wordWrap
pip install opik openai
```

你还需要一个 BytePlus API key。关于如何为模型服务创建 BytePlus API key，请参阅[此处](https://docs.byteplus.com/en/docs/ModelArk/1399008)。

## 跟踪 BytePlus API 调用

```python wordWrap
from opik.integrations.openai import track_openai
from openai import OpenAI

# Initialize the OpenAI client with BytePlus base URL
client = OpenAI(
    base_url="https://ark.ap-southeast.bytepluses.com/api/v3",
    api_key="YOUR_BYTEPLUS_API_KEY"
)
client = track_openai(client)

response = client.chat.completions.create(
    model="kimi-k2-250711",  # You can use any model available on BytePlus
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

你可以将被跟踪的客户端与 Opik 的 `@track` 装饰器组合使用，实现全面的跟踪：

```python wordWrap
from opik import track
from opik.integrations.openai import track_openai
from openai import OpenAI

client = OpenAI(
    base_url="https://ark.ap-southeast.bytepluses.com/api/v3",
    api_key="YOUR_BYTEPLUS_API_KEY"
)
client = track_openai(client)

@track
def analyze_data_with_ai(query: str):
    """Analyze data using BytePlus AI models."""

    response = client.chat.completions.create(
        model="kimi-k2-250711",
        messages=[
            {"role": "user", "content": query}
        ]
    )

    return response.choices[0].message.content

# Call the tracked function
result = analyze_data_with_ai("Analyze this business data...")
```

## 故障排查

### 常见问题

1. **认证错误**：确保 API key 正确且具备所需权限
2. **模型未找到**：确认模型名称在 BytePlus 上可用
3. **限流**：BytePlus 可能有速率限制；请实现适当的重试逻辑
4. **Base URL 问题**：确保 base URL 适用于你的 BytePlus 部署

### 获取帮助

* 查看 [BytePlus API 文档](https://docs.byteplus.com/en/docs/ModelArk/) 了解详细错误码
* API 相关问题请联系 BytePlus 支持团队
* 查看 Opik 文档了解跟踪和评估功能

## 后续步骤

将 BytePlus 与 Opik 集成后，你可以：

* 使用 Opik 的评估框架[评估你的 LLM 应用](../evaluation/overview.md)
* [创建数据集](../evaluation/advanced/manage_datasets.md)以测试和改进模型
* [设置反馈收集](../tracing/advanced/annotate_traces.md)以收集人工评估
* [监控性能](../tracing/concepts.md)，覆盖不同模型和配置

有关将 Opik 与 OpenAI 兼容 API 配合使用的更多信息，请参阅 [OpenAI 集成指南](openai.md)。