> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 生产监控

Opik 从设计之初就支持海量 Trace，因此是监控生产环境 LLM 应用的理想工具。

打开一个项目并在侧边栏选择 **Dashboards**，即可查看反馈分数、Trace 数量、延迟与成本随时间的变化。内置的 **Project overview** 仪表盘通过单指标卡片与时间序列图表提供一眼可见的健康检查。更多信息参见[仪表盘](dashboards.md)。

![项目内置的 Project overview 仪表盘](../../../_assets/images/ca4c611a501a-97b762e62ad9b58ae158b2e4d1ee0bcc6e529bd288505b1563d11ff04c523e51.webp)

除了查看分数随时间的变化，你还可以在 Trace 表格中查看项目中所有 Trace 的平均反馈分数。

## 记录反馈分数

要监控 LLM 应用的性能，你可以使用 [Python SDK 与 UI](../advanced/annotate_traces.md) 记录反馈分数。

### 定义在线评估指标

你可以在 Opik 平台中定义 LLM 作为评审的指标，自动为全部或部分生产 Trace 打分。关于如何定义 LLM 作为评审的指标，请参见[在线评估](../../production/online-evaluation/rules.md)章节。

规则定义后，Opik 会为该项目的所有 Trace 打分，并让你随时间跟踪这些反馈分数。

> **提示**
>
> 除了允许你定义 LLM 作为评审的指标，Opik 很快还会允许你定义 Python 指标，让你对反馈分数拥有更强的控制。

### 在写入 Trace 的同时手动记录反馈分数

可以在写入 Trace 的同时记录反馈分数：

```python wordWrap
from opik import track, opik_context

@track
def llm_chain(input_text):
    # LLM chain code
    # ...

    # Update the trace
    opik_context.update_current_trace(
        feedback_scores=[
            {"name": "user_feedback", "value": 1.0, "reason": "The response was helpful and accurate."}
        ]
    )
```

### 使用反馈分数更新 Trace

你也可以在 Trace 写入之后更新其反馈分数。为此，我们先用搜索 API 获取所有 Trace，然后为要标注的 Trace 更新反馈分数。

#### 使用搜索 API 获取 Trace

可以使用 [`Opik.search_traces`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.search_traces) 方法获取所有要标注的 Trace。

```python wordWrap
import opik

opik_client = opik.Opik()

traces = opik_client.search_traces(
    project_name="Default Project"
)
```

> **提示**
>
> `search_traces` 方法允许你基于任意 Trace 属性获取 Trace。

#### 更新反馈分数

获取到要标注的 Trace 后，可以使用 [`Opik.log_traces_feedback_scores`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.log_traces_feedback_scores) 方法更新反馈分数。

```python wordWrap
for trace in traces:
    opik_client.log_traces_feedback_scores(
        scores=[
            {
                "id": trace.id,
                "name": "user_feedback",
                "value": 1.0,
                "reason": "The response was helpful and accurate.",
                "project_name": "Default Project"
            }
        ],
    )
```

现在你可以在 Opik 仪表盘中看到这些反馈分数，并跟踪其随时间的变化。

### 更新 Trace 内容

#### 获取 Trace 内容

可以使用 [`Opik.get_trace_content(id: str)`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.get_trace_content) 按 id 查找 Trace，以查看其内容。Trace id 可通过 [`Opik.search_traces()`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.search_traces) 方法获取，也可在 Projects > 'My-project' 视图的 ID 列中查看。

```python wordWrap
from opik import Opik

TRACE_ID = 'EXAMPLE-ID' # UUIDv7 Identifier

opik_client = Opik()
trace_content = opik_client.get_trace_content(id = TRACE_ID)
```

这会返回一个 [`TracePublic`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/TracePublic.html#opik.rest_api.types.trace_public.TracePublic) 对象，即一个包含所找到 Trace 全部数据的 pydantic 模型对象。

#### 按 ID 更新 Trace

你可以先使用 [`opik.Opik.trace()`](https://www.comet.com/docs/opik/python-sdk-reference/Opik.html#opik.Opik.trace) 重新实例化 Trace，然后使用 [`Trace.update()`](https://www.comet.com/docs/opik/python-sdk-reference/Objects/Trace.html#opik.api_objects.trace.Trace.update) 更新任意 Trace 属性。如何获取 Trace id 请参见上一节。

```python wordWrap
from opik import Opik

TRACE_ID = 'EXAMPLE-ID' # UUIDv7 Identifier

opik_client = Opik()
trace = opik_client.trace(id = TRACE_ID)
trace.update(output = updated_output)
```

可作参数使用的 Trace 属性如下：

* end_time：Trace 的结束时间。
* metadata：与 Trace 关联的额外元数据。
* input：Trace 的输入数据。
* output：Trace 的输出数据。
* tags：与 Trace 关联的标签列表。
* error_info：包含错误信息的字典（通常在 Trace 函数失败时使用）。
* thread_id：用于将多个 Trace 分组成一个线程。标识符由用户定义，且必须在项目内唯一。