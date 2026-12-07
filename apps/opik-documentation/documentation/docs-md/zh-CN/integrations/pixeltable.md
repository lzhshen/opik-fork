> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Pixeltable 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到你的 Pixeltable 应用中，实现对表操作、UDF 与 LLM 调用的端到端可观测性。

[Pixeltable](https://github.com/pixeltable/pixeltable) 是面向多模态 AI 应用的声明式数据基础设施。数据模型请参阅 [Pixeltable 文档](https://docs.pixeltable.com)。

每个表操作对应一个 Trace。当 `span_level` 设为 `debug` 时，该 Trace 会为每一行和每次 UDF 调用各包含一个 Span，并且 OpenInference LLM Span 会嵌套在发起调用的 UDF 之下。

## 快速开始

要在 Opik 中使用 Pixeltable 集成，请安装 Pixeltable 的 OpenTelemetry extra、OpenAI SDK 以及 OpenInference OpenAI instrumentor。Pixeltable 需要 Python 3.11 或更高版本。

```bash wordWrap
pip install 'pixeltable[otel]' openai openinference-instrumentation-openai
```

`pixeltable[otel]` extra 会安装 `opentelemetry-instrumentation-pixeltable`（PyPI 上为 0.1.0），以及 `init()` 所需的 OpenTelemetry SDK 和 OTLP 导出器。

## 环境配置

根据你的 Opik 部署方式配置环境变量。当你未设置 `endpoint` 和 `headers` 时，`init()` 会读取 `OTEL_EXPORTER_OTLP_ENDPOINT` 和 `OTEL_EXPORTER_OTLP_HEADERS`。也可以像下面的示例那样，改为向 `init()` 传入 `endpoint` 和 `headers`。

> **警告**
>
> 请在代码中把 Opik 的端点与请求头交给导出器。不要为 Opik 使用 `OTEL_EXPORTER_OTLP_ENDPOINT` 和
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量：进程内所有 OTLP 导出器都会读取它们，所以其他后端也会拿到
> Opik 端点以及你的 Opik API key。

> **注意**
>
> `init()` 默认使用 OTLP/HTTP 导出器，并在端点后追加 `/v1/traces`。请传入 Opik 的基础 URL。如果 URL 已以 `/v1/traces` 结尾，则不会再次追加该路径。

### Opik Cloud

如果你使用 Opik Cloud，可以设置以下环境变量：

```bash wordWrap
export OPIK_API_KEY='<your-api-key>'
export OPIK_WORKSPACE='default'
export OTEL_EXPORTER_OTLP_ENDPOINT=https://www.comet.com/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你希望将数据记录到其他工作区，也可以把
> `Comet-Workspace` 参数改为其他值。

### 企业版部署

如果你使用 Opik 企业版部署，可以设置以下环境变量：

```bash wordWrap
export OPIK_API_KEY='<your-api-key>'
export OPIK_WORKSPACE='default'
export OTEL_EXPORTER_OTLP_ENDPOINT=https://<comet-deployment-url>/opik/api/v1/private/otel
export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default'
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在
> `OTEL_EXPORTER_OTLP_HEADERS` 环境变量中添加
> `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='Authorization=<your-api-key>,Comet-Workspace=default,projectName=<your-project-name>'
> ```
>
> 如果你希望将数据记录到其他工作区，也可以把
> `Comet-Workspace` 参数改为其他值。

### 自托管实例

如果你自托管 Opik，可以设置以下环境变量。无需授权请求头：

```bash wordWrap
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:5173/api/v1/private/otel
```

> **提示**
>
> 要将 Trace 记录到特定项目，可以在 `OTEL_EXPORTER_OTLP_HEADERS`
> 环境变量中添加 `projectName` 参数：
>
> ```bash wordWrap
> export OTEL_EXPORTER_OTLP_HEADERS='projectName=<your-project-name>'
> ```

> **警告**
>
> `Authorization` 请求头就是原始的 Opik API key。不要添加 `Bearer ` 前缀。

## 将 Opik 与 Pixeltable 配合使用

在第一个 Pixeltable 操作之前调用一次 `init()`。`span_level='debug'` 会添加逐行与逐 UDF 的 Span。默认的 `'info'` 会保留操作 Span 及其 catalog、store 和 SQL Span，并省略行与 UDF 的 Span。请在 `init()` 之后再对 OpenAI 埋点，这样它的 Span 会使用 Pixeltable 配置的 tracer provider，并嵌套在 UDF Span 之下。

Opik 的 OTLP 端点接受 Trace。请传入 `metrics=False`，避免 `init()` 同时导出指标。

在运行脚本之前设置 `OPENAI_API_KEY`。OpenAI UDF 运行时，Pixeltable 会读取该变量。按上文所示导出 `OPIK_API_KEY` 和 `OPIK_WORKSPACE`。脚本会把 `OPIK_API_KEY` 作为 `Authorization` 发送，把 `OPIK_WORKSPACE` 作为 `Comet-Workspace` 发送。

**`pixeltable_opik.py`**

```python title="pixeltable_opik.py" wordWrap
import os

import opentelemetry.instrumentation.pixeltable as pxt_otel
import pixeltable as pxt
from openinference.instrumentation.openai import OpenAIInstrumentor
from opentelemetry import trace
from pixeltable.functions.openai import chat_completions

pxt_otel.init(
    endpoint='https://www.comet.com/opik/api/v1/private/otel',
    headers=(
        f"Authorization={os.environ['OPIK_API_KEY']},"
        f"Comet-Workspace={os.environ['OPIK_WORKSPACE']},"
        'projectName=pixeltable-demo'
    ),
    service_name='pixeltable-app',
    span_level='debug',
    metrics=False,
)
OpenAIInstrumentor().instrument()

pxt.create_dir('opik_demo', if_exists='replace_force')
prompts = pxt.create_table(
    'opik_demo.prompts',
    {'prompt': pxt.String},
    if_exists='replace_force',
)
prompts.add_computed_column(
    response=chat_completions(
        messages=[{'role': 'user', 'content': prompts.prompt}],
        model='gpt-4o-mini',
    )
)
prompts.insert([{'prompt': 'Name one fact about Paris.'}])

trace.get_tracer_provider().force_flush()
```

`init()` 会安装批处理 Span 处理器。对于生命周期较短的脚本，`force_flush()` 会在退出前导出队列中的 Span。

对于自托管的 Opik 服务器，使用相同的脚本，改为本地基础 URL 且不带授权请求头：

```python wordWrap
pxt_otel.init(
    endpoint='http://localhost:5173/api/v1/private/otel',
    service_name='pixeltable-app',
    span_level='debug',
    metrics=False,
)
```

要在该服务器上选择项目，请传入 `headers='projectName=<your-project-name>'`。如果你已在上文小节中导出这些变量，则省略 `endpoint` 和 `headers`，`init()` 会从环境中读取它们。

## 追踪的内容

使用此配置后，Pixeltable 会导出：

* **表操作**：每个操作一个 Trace，根 Span 形如 `pixeltable.insert` 或 `pixeltable.add_computed_column`
* **行与 UDF**（`span_level='debug'`）：每行一个 `pixeltable.row` Span，其中为每次 UDF 调用嵌套一个 `pixeltable.udf.<name>` Span
* **LLM 调用**：OpenInference OpenAI Span 嵌套在调用该模型的 UDF 之下

Span 名称与树的其他部分记录在 [Pixeltable 可观测性指南](https://docs.pixeltable.com/platform/observability)中。

## 后续改进

如果你对改进 Pixeltable 集成有任何问题或建议，请在我们的 GitHub 仓库中[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。