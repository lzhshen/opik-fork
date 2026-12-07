> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Microsoft Agent Framework（.NET）

> 从这里开始，将 Opik 集成到基于 Microsoft Agent Framework 的 .NET 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

[Microsoft Agent Framework](https://learn.microsoft.com/en-us/agent-framework/overview/) 是一个全面的多语言框架，用于构建、编排与部署 AI 智能体以及多智能体工作流，同时支持 Python 与 .NET 实现。

该框架提供了从简单对话智能体到基于图编排的复杂多智能体工作流所需的全部能力，内置 OpenTelemetry 集成以支持分布式追踪与监控，并提供灵活的中间件系统来处理请求/响应。

## 账号设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agent-framework-dotnet\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需注册账号](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=agent-framework-dotnet\&utm_campaign=opik)即可获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

![Microsoft Agent Framework .NET 追踪](../../_assets/images/23759399ca5e-48921ee0bf44fa9697977842de4f72fe8cf1f64fc1295f5103ce323cdfb884e0.webp)

## 快速开始

要将 Microsoft Agent Framework .NET 集成与 Opik 配合使用，你需要安装 Agent Framework 以及所需的 OpenTelemetry 包：

```bash wordWrap
# Agent Framework (2 packages)
dotnet add package Microsoft.Agents.AI --prerelease
dotnet add package Microsoft.Extensions.AI.OpenAI --prerelease

# Hosting (1 package)
dotnet add package Microsoft.Extensions.Hosting

# OpenTelemetry (3 packages)
dotnet add package OpenTelemetry.Exporter.OpenTelemetryProtocol
dotnet add package OpenTelemetry.Extensions.Hosting
dotnet add package OpenTelemetry.Instrumentation.Http
```

还需要配置 OpenAI API key：

```bash wordWrap
export OPENAI_API_KEY=<your-openai-api-key>
```

此外，需要设置以下环境变量，以配置 OpenTelemetry 将数据发送到 Opik：

### Opik Cloud

如果你使用 Opik Cloud，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel/v1/traces
export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,Comet-Workspace=default"
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
```

> **提示**
>
> 若要将 trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>"
> ```
>
> 如果希望将数据记录到其他工作区，也可以把 `Comet-Workspace` 参数修改为
> 其他值。

### 企业版部署

如果你使用 Opik 企业版部署，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel/v1/traces
export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,Comet-Workspace=default"
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
```

> **提示**
>
> 若要将 trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS="Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>"
> ```
>
> 如果希望将数据记录到其他工作区，也可以把 `Comet-Workspace` 参数修改为
> 其他值。

### 自托管实例

如果你自托管 Opik，需要设置以下环境变量：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel/v1/traces
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
```

> **提示**
>
> 若要将 trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS="projectName=<your-project-name>"
> ```

## 将 Opik 与 Microsoft Agent Framework（.NET）配合使用

Microsoft Agent Framework 内置 OpenTelemetry 插桩。你需要配置 OpenTelemetry SDK 使用 HTTP/Protobuf 协议并导出到 Opik。以下是一个完整示例：

```csharp wordWrap
using Microsoft.Agents.AI;
using Microsoft.Extensions.AI;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using OpenAI;
using OpenTelemetry;
using OpenTelemetry.Resources;
using OpenTelemetry.Trace;

#pragma warning disable OPENAI001

const string SourceName = "AgentFramework";

// Create host with OpenTelemetry configuration
var builder = Host.CreateApplicationBuilder(args);

// Configure OpenTelemetry
builder.Services.AddOpenTelemetry()
    .ConfigureResource(resource => resource
        .AddService(serviceName: "agent-framework-demo", serviceVersion: "1.0.0"))
    .WithTracing(tracing => tracing
        .AddSource(SourceName)                      // Our custom spans
        .AddSource("*Microsoft.Extensions.AI")      // Chat client telemetry
        .AddSource("*Microsoft.Extensions.Agents*") // Agent telemetry
        .AddHttpClientInstrumentation()             // HTTP calls
        .AddOtlpExporter());                        // Reads OTEL_EXPORTER_OTLP_* env vars automatically

var host = builder.Build();
await host.StartAsync();

// Create instrumented chat client
// Note: OpenAI SDK requires explicit API key, but you can read from env var
var apiKey = Environment.GetEnvironmentVariable("OPENAI_API_KEY") 
    ?? throw new InvalidOperationException("OPENAI_API_KEY environment variable is required");

using var instrumentedChatClient = new OpenAIClient(apiKey)
    .GetChatClient("gpt-4o-mini")
    .AsIChatClient()                    // Convert to Microsoft.Extensions.AI.IChatClient
    .AsBuilder()
    .UseOpenTelemetry(                  // Enable telemetry on chat client
        sourceName: SourceName,
        configure: (cfg) => cfg.EnableSensitiveData = true)
    .Build();

// Create instrumented agent
var agent = new ChatClientAgent(
    instrumentedChatClient,
    name: "Assistant",
    instructions: "You are a helpful assistant.")
    .AsBuilder()
    .UseOpenTelemetry(SourceName)       // Enable telemetry on agent
    .Build();

// Run agent - telemetry is automatic!
Console.WriteLine(await agent.RunAsync("Write a haiku about AI agents."));

// Ensure traces are flushed
var tracerProvider = host.Services.GetService<TracerProvider>();
tracerProvider?.ForceFlush();
await Task.Delay(2000);

await host.StopAsync();
```

> **注意**
>
> **重要**：.NET OpenTelemetry SDK 需要显式设置 `OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf`，才能使用基于 Protocol Buffers 的 HTTP 协议。如果不设置，它默认使用 gRPC，而 Opik 的端点不支持 gRPC。
>
> 你也可以通过编程方式配置：
>
> ```csharp wordWrap
> .AddOtlpExporter(options =>
> {
>     options.Protocol = OtlpExportProtocol.HttpProtobuf;
> })
> ```

该框架会自动：

* 为智能体执行创建 trace
* 记录输入提示词与输出
* 追踪 token 用量与性能指标
* 捕获任何错误或异常

## 进一步改进

如果你希望我们改进该集成，请在 [Github](https://github.com/comet-ml/opik/issues) 上提交新的功能请求。

## 参考

有关 Microsoft Agent Framework OpenTelemetry 集成的更多信息，参见：

* [Agent Framework 可观测性](https://learn.microsoft.com/en-us/agent-framework/agents/observability)
* [OpenTelemetry .NET 文档](https://opentelemetry.io/docs/languages/net/)