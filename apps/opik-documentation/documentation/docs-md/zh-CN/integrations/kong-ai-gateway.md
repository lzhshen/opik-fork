> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Kong AI Gateway

> 从这里开始将 Kong AI Gateway 与 Opik 集成，获得具备企业级特性的生产就绪 LLM 网关能力。

[Kong](https://docs.konghq.com/gateway/latest/) 是一个流行的开源 API 网关，提供 AI Gateway。

## 网关概览

Kong AI Gateway 提供了管理 LLM API 访问的企业级特性，包括：

* **认证机制**：为你的 LLM 端点提供安全的访问控制
* **负载均衡**：在多个 LLM 提供商之间分配流量
* **缓存**：降低成本并提升响应速度
* **限流**：控制 API 使用量并防止滥用
* **高级监控**：跟踪用量、性能和成本

你可以在[这里](https://docs.konghq.com/gateway/latest/ai-gateway/)了解更多关于 Kong AI Gateway 的信息。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=kong-ai-gateway\&utm_campaign=opik) 提供 Opik 平台的托管版本。[只需创建一个账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=kong-ai-gateway\&utm_campaign=opik) 并获取你的 API Key。

> 你也可以在本地运行 Opik 平台，详情见[安装指南](../self-host/overview.md)。

## 快速开始

### 安装 Opik Kong 插件

我们开发了一个 Kong 插件，可以将 Kong 服务器上的所有 LLM 调用记录到 Opik 平台。该插件面向企业客户提供，请联系我们的支持团队获取访问权限。

### 配置 Opik Kong 插件

插件安装完成后，你可以通过运行以下命令启用它：

```bash wordWrap
curl -is -X POST http://localhost:8001/services/{serviceName|Id}/plugins \
  --header "accept: application/json" \
  --header "Content-Type: application/json" \
  --data '
  {
    "name": "opik-log",
    "config": {
      "opik_api_key": "<Replace with your Opik API key>",
      "opik_workspace": "<Replace with your Opik workspace>"
    }
  }'
```

### 配置参数

Opik Kong 插件接受以下配置参数：

* **`opik_api_key`**：你的 Opik API Key（必填）
* **`opik_workspace`**：你的 Opik 工作区名称（可选）

### 在 Opik 中查看 Trace

配置完成后，你就能在 Opik 仪表盘中查看所有 LLM 调用：

![](../../_assets/images/ae8baa5c0e3c-c689113616504e07b0097154be15bd2144769b01afbd4632c268251191b0530c.webp)

## 企业级支持

如需了解关于 Opik Kong 插件的更多信息，请联系我们的支持团队。

## 后续改进

如果你对 Kong AI Gateway 集成有改进建议，请在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 告诉我们。