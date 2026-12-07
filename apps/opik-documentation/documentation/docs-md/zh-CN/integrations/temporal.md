> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Temporal

> 配置 Temporal Python OpenTelemetry 追踪并导出到 Opik。

[Temporal](https://temporal.io/) Python SDK 通过 `TracingInterceptor` 与 OpenTelemetry 集成。

## 适用场景

如果你的 Temporal Python 客户端/worker 需要向 Opik 发送 Trace Span，请使用本指南。

## Opik OTLP 端点模式

完整的端点与请求头细节，请参阅 [Opik OpenTelemetry 概览](opentelemetry.md)。

### Opik Cloud

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=<your-workspace>,projectName=<your-project-name>'
```

必需请求头：`Authorization`、`Comet-Workspace`
可选请求头：`projectName`

### 企业版部署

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
可选请求头：`projectName`，以及启用认证时的认证请求头

## 示例（Temporal Python SDK 拦截器）

目的：
挂载 Temporal 的 OTEL 拦截器，使客户端和 worker 能够发出工作流/活动 Span。

适用条件：
你使用 Temporal Python SDK 并自行编写客户端/worker 的启动代码。

必需输入：

* Temporal 客户端与 worker 设置
* 在需要时向两条路径都挂载拦截器
* OTEL 端点/请求头环境变量

可选输入：

* 显式指定 resource/service-name 属性
* 基于 collector 的增强/采样

最小可用配置：

```python wordWrap
from temporalio.client import Client
from temporalio.worker import Worker
from temporalio.contrib.opentelemetry import TracingInterceptor

tracing_interceptor = TracingInterceptor()

# In async context:
# client = await Client.connect("localhost:7233", interceptors=[tracing_interceptor])
# worker = Worker(client, task_queue="my-task-queue", workflows=[...], activities=[...], interceptors=[tracing_interceptor])
```

## 验证

1. 使用 `TracingInterceptor` 启动 worker 和 client。
2. 执行一个至少包含一个活动的工作流。
3. 确认工作流/活动 Span 出现在预期的 Opik 项目中。

## 参考来源

* [Temporal Python SDK OpenTelemetry 支持](https://github.com/temporalio/sdk-python?tab=readme-ov-file#opentelemetry-support)
* [Opik OpenTelemetry 概览](opentelemetry.md)