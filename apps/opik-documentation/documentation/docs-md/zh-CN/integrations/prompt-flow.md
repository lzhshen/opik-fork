> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Prompt Flow 与 Opik 的可观测性

> 使用与 Opik 部署模式兼容的 OpenTelemetry 端点设置配置 Prompt Flow 跟踪。

[Prompt Flow](https://microsoft.github.io/promptflow/) 通过 Prompt Flow API 提供跟踪能力，并使用 OpenTelemetry 导出设置发送出站遥测数据。

## 本指南适用场景

当你的 Prompt Flow 项目已使用 Prompt Flow 跟踪，并且希望将其遥测数据导出到 Opik 时，适用本指南。

## Opik OTLP 端点模式

有关端点与请求头的完整细节，请参阅 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需的请求头：`Authorization`、`Comet-Workspace`
可选的请求头：`projectName`

### Enterprise 部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需的请求头：`Authorization`、`Comet-Workspace`
可选的请求头：`projectName`

### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

默认不要求请求头
可选的请求头：`projectName`，以及启用后的认证请求头

## 示例（Prompt Flow 跟踪 API）

用途：
启用 Prompt Flow 跟踪，并通过已配置的 OTLP 端点导出遥测数据。

适用范围：
你使用 Prompt Flow 原生跟踪 API，并希望通过 OTEL 设置导出这些 Trace。

必需输入：

* 在代码中启用 Prompt Flow 跟踪
* 针对你的 Opik 模式设置 OTEL 端点/请求头环境变量

可选输入：

* 服务/资源元数据
* 额外的 OTel collector 路由或数据增强

最小可用配置：

```python wordWrap
from promptflow.tracing import start_trace

start_trace()

# Run prompt flow pipeline as usual.
```

## 验证

1. 启用 `start_trace()` 运行一个 flow。
2. 确认遥测导出请求发送到了你配置的 OTLP 端点。
3. 确认 Trace 记录出现在预期的 Opik 项目中。

## 参考来源

* [Prompt Flow 跟踪文档](https://microsoft.github.io/promptflow/how-to-guides/tracing/index.html)
* [Opik OpenTelemetry 概览](opentelemetry.md)