> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik LLM Gateway 与 Opik 的可观测性

> 从这里开始，将 Opik LLM Gateway 集成到你的生成式 AI 应用中，以便用统一的 API 格式集中访问各 LLM 提供商。

Opik LLM Gateway 是一个轻量级代理服务器，可以使用 OpenAI 格式查询不同的 LLM API。它面向**开发与测试用途**设计，通过单一端点集中访问多个 LLM 提供商。

## 网关概述

LLM 网关是一个代理服务器，负责将请求转发到 LLM API 并返回响应。当你希望集中管理对 LLM 提供商的访问，或使用统一的请求与响应格式从单一端点查询多个 LLM 提供商时，它非常有用。

Opik LLM Gateway 支持 OpenAI 兼容的 API 格式，因此可以轻松集成到使用 OpenAI API 结构的现有应用中。

> **警告**
>
> Opik LLM Gateway 目前处于 beta 阶段，可能会有变化。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=opik-llm-gateway\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=opik-llm-gateway\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详见[安装指南](../self-host/overview.md)。

## 快速开始

### 配置 LLM 提供商凭证

要使用 Opik LLM Gateway，你需要先在 Opik UI 中配置 LLM 提供商凭证。配置完成后，即可使用 Opik 网关查询你的 LLM 提供商。

### 使用 Opik LLM Gateway

配置好 LLM 提供商凭证后，你就可以向 Opik LLM Gateway 端点发起请求：

#### Opik Cloud

```bash wordWrap
curl -L 'https://www.comet.com/opik/api/v1/private/chat/completions' \
-H 'Content-Type: application/json' \
-H 'Accept: text/event-stream' \
-H 'Comet-Workspace: <OPIK_WORKSPACE>' \
-H 'authorization: <OPIK_API_KEY>' \
-d '{
    "model": "<LLM_MODEL>",
    "messages": [
        {
            "role": "user",
            "content": "What is Opik ?"
        }
    ],
    "temperature": 1,
    "stream": false,
    "max_tokens": 10000
}'
```

#### Opik 自托管

```bash wordWrap
curl -L 'http://localhost:5173/api/v1/private/chat/completions' \
-H 'Content-Type: application/json' \
-H 'Accept: text/event-stream' \
-d '{
    "model": "<LLM_MODEL>",
    "messages": [
        {
            "role": "user",
            "content": "What is Opik ?"
        }
    ],
    "temperature": 1,
    "stream": false,
    "max_tokens": 10000
}'
```

### 请求参数

Opik LLM Gateway 接受请求体中的以下参数：

* **`model`**：LLM 模型标识符（在 Opik UI 中配置）
* **`messages`**：消息对象数组，包含 `role` 和 `content` 字段
* **`temperature`**：采样温度（0-2）
* **`stream`**：布尔值，用于启用流式响应
* **`max_tokens`**：生成的最大 token 数

### 响应格式

网关以 OpenAI 兼容格式返回响应，因此可以轻松集成到现有应用中。

## 后续改进

如果你对改进 Opik LLM Gateway 有建议，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告知我们。