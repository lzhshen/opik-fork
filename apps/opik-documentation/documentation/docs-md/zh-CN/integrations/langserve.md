> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# LangServe 与 Opik 的可观测性

> 配置 LangServe 宿主级的 OpenTelemetry 导出到 Opik，并明确适用范围与最小化设置指引。

[LangServe](https://github.com/langchain-ai/langserve) 并未定义独立的 OpenTelemetry 引导流程。埋点是在宿主应用/运行时层面配置的（通常是 FastAPI + LangChain 组件）。

## 本指南的适用范围

当你的 LangServe 路由运行在 Python Web 应用中，并且你希望将请求级与框架级 Span 发送到 Opik 时，请使用本指南。

## Opik OTLP 端点模式

完整的端点/请求头细节，请参阅 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需请求头：`Authorization`、`Comet-Workspace`
可选请求头：`projectName`

### 企业部署

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需请求头：`Authorization`、`Comet-Workspace`
可选请求头：`projectName`

### 自托管实例

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
```

必需请求头：默认无
可选请求头：`projectName`，若启用了认证则还需认证请求头

## LangServe 的 OTEL 配置模式

意图：
在 LangServe 宿主边界配置遥测，以便导出请求级与框架级 Span。

适用范围：
LangServe 挂载在你可控的应用中（例如 FastAPI）。

必需输入：

* 已启用宿主运行时埋点
* OTLP 端点
* 适配你部署模式的 OTLP 请求头

可选输入：

* 显式的 `service.name`
* 额外的框架或库埋点器
* 路由级过滤/采样

最小有效配置：

* 设置 `OTEL_EXPORTER_OTLP_ENDPOINT`
* 设置 `OTEL_EXPORTER_OTLP_HEADERS`
* 为你的宿主应用与 LangChain 技术栈启用埋点

使用以下规范化的宿主/运行时设置：

* [OpenTelemetry FastAPI 埋点](https://opentelemetry-python-contrib.readthedocs.io/en/latest/instrumentation/fastapi/fastapi.html)
* [Opik LangChain 集成指南](langchain.md)

## 验证

1. 通过某个 LangServe 端点发送一个请求。
2. 确认你的宿主应用发出了根 HTTP/服务端 Span。
3. 确认下游 LangChain/LangServe 相关的 Span 已导出并可在 Opik 中看到。

## 来源参考

* [LangServe 仓库](https://github.com/langchain-ai/langserve)
* [OpenTelemetry FastAPI 埋点](https://opentelemetry-python-contrib.readthedocs.io/en/latest/instrumentation/fastapi/fastapi.html)
* [Opik LangChain 集成指南](langchain.md)
* [Opik OpenTelemetry 概览](opentelemetry.md)