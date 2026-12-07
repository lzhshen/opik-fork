> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Quarkus LangChain4j 与 Opik 的可观测性

> 配置 Quarkus LangChain4j 的 OpenTelemetry 导出，将 Trace 发送到 Opik。

[Quarkus LangChain4j](https://docs.quarkiverse.io/quarkus-langchain4j/dev/index.html) 通过 `application.properties` 使用 Quarkus 的 OpenTelemetry 配置。

## 本指南的适用范围

如果你的应用是 Quarkus + LangChain4j，并且你希望 OTEL Trace 进入 Opik，请使用本指南。

## Opik OTLP 端点模式

完整的端点与请求头细节，请参见 [Opik OpenTelemetry 概览](opentelemetry.md)。

* Cloud 端点：`https://www.comet.com/opik/api/v1/private/otel`
* Enterprise 端点：`https://<comet-deployment-url>/opik/api/v1/private/otel`
* 自托管端点：`http://localhost:5173/api/v1/private/otel`

## 示例（`application.properties`）

意图：
将 Quarkus OTEL Trace 导出器配置为直接指向 Opik。

适用场景：
你正在使用 Quarkus 原生的 OTEL 导出器配置。

必填字段：

* `quarkus.otel.enabled=true`
* `quarkus.otel.traces.enabled=true`
* `quarkus.otel.exporter.otlp.traces.endpoint`
* `quarkus.otel.exporter.otlp.traces.protocol=http/protobuf`

推荐字段：

* `quarkus.langchain4j.tracing.include-prompt=true` 与 `quarkus.langchain4j.tracing.include-completion=true`：若未设置，LLM Span 会带有模型和 Token 用量，但没有输入或输出（两者默认均为 `false`）
* `quarkus.langchain4j.tracing.include-tool-arguments=true` 与 `quarkus.langchain4j.tracing.include-tool-result=true`，如果你的 AI 服务会调用工具

可选字段：

* `quarkus.otel.exporter.otlp.traces.headers`（强烈推荐设置 `projectName`）
* `quarkus.application.name`（用于 `service.name` 归属）

最小可用配置：

```properties wordWrap
quarkus.otel.enabled=true
quarkus.otel.traces.enabled=true
quarkus.otel.exporter.otlp.traces.endpoint=https://www.comet.com/opik/api/v1/private/otel
quarkus.otel.exporter.otlp.traces.protocol=http/protobuf
quarkus.otel.exporter.otlp.traces.headers=Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>

# Send prompt and completion text, not just model and token counts
quarkus.langchain4j.tracing.include-prompt=true
quarkus.langchain4j.tracing.include-completion=true
```

## 验证

1. 启用 OTEL 后启动你的 Quarkus 应用。
2. 触发一个由 LangChain4j 支撑的端点/操作。
3. 确认带有你所配置的 `service.name` 和项目请求头的 Span 到达 Opik。
4. 打开 `completion <model>` Span：它应显示模型、Token 用量、作为输入的提示词以及作为输出的模型响应。如果输入和输出为空，请检查上文的 `include-prompt` / `include-completion` 设置。

## 参考来源

* [Quarkus OpenTelemetry 指南](https://quarkus.io/guides/opentelemetry)
* [Quarkus LangChain4j 文档](https://docs.quarkiverse.io/quarkus-langchain4j/dev/index.html)
* [Opik OpenTelemetry 概览](opentelemetry.md)