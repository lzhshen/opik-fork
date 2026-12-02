> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 在 ClickHouse 中查询 Trace 与 Span

ClickHouse 的 `traces` 与 `spans` 表各自有一次存储切换（cutover）。切换之后，该表不再为 `end_time`、`duration` 和 `ttft` 使用 `Nullable` 列。缺失值改以哨兵值存储，时间戳则以微秒精度存储。`spans` 的切换还改变了根 Span 的存储方式，以及用于标识 Span 行版本的列。

> **警告**
>
> **本页面仅在某张表的切换已在你的安装上运行后，才适用于该表。** 切换与某个 Opik 版本并无绑定关系：你安装的运维人员会按其 runbook 分别执行每一次切换，因此一张表可能已切换而另一张尚未切换。在切换之前，该表的列仍是 `Nullable`，通常的 `NULL` 写法依然正确。要查看各表当前状态，请检查列类型：
>
> ```sql wordWrap
> SELECT table, name, type FROM system.columns
> WHERE database = 'opik' AND table IN ('traces', 'spans') AND name IN ('end_time', 'duration', 'ttft')
> ORDER BY table, name
> ```
>
> `Nullable(...)` 表示该表的切换尚未运行。关于切换本身，请参见 [traces 切换 runbook](https://github.com/comet-ml/opik/blob/main/apps/opik-backend/data-migrations/traces-local-v2-cutover/README.md)、[spans 切换 runbook](https://github.com/comet-ml/opik/blob/main/apps/opik-backend/data-migrations/spans-local-v2-cutover/README.md) 以及[故障排查](../troubleshooting.md)中的 `clickhouse-traces-topology` / `clickhouse-spans-topology` 条目。

> **注意**
>
> REST API、SDK 和 Opik UI 不受影响：缺失值仍以 JSON `null` 返回，根 Span 的父级也是如此。本页面面向**直接用 SQL 查询分析数据库**的读者：仪表盘、BI 工具、notebook 或已保存的查询。

## 事件时间戳以微秒精度存储

在两张表上，`start_time`、`end_time` 和 `created_at` 均为 `DateTime64(6, 'UTC')`；此前为 `DateTime64(9)`。`last_updated_at` 原本已是 `DateTime64(6, 'UTC')`。内部的分区列 `id_at` 派生自 Trace 或 Span 的 id，仅保留整秒（`DateTime64(0, 'UTC')`）；不要将其用作事件时间。写入时，微秒之外的位数会被丢弃。没有任何 Opik SDK 会发送亚微秒时间戳，因此这仅在你自行发送带纳秒精度的 ISO-8601 时间戳时才有影响：它们返回时会被截断到微秒。

## 缺失值是哨兵值，而非 `NULL`

尚未结束、或没有 time-to-first-token 的 Trace 或 Span 会存储一个哨兵值。两张表的列与哨兵值完全相同：

| 列         | 缺失值存储为                          | 旧过滤条件         | 新过滤条件                      |
| ---------- | ------------------------------------- | ------------------ | ------------------------------- |
| `end_time` | epoch，`1970-01-01 00:00:00` UTC      | `end_time IS NULL` | `end_time = toDateTime64(0, 6)` |
| `duration` | `NaN`                                 | `duration IS NULL` | `isNaN(duration)`               |
| `ttft`     | `NaN`                                 | `ttft IS NULL`     | `isNaN(ttft)`                   |

对于「值存在」的判断，请使用 `end_time != toDateTime64(0, 6)` 和 `NOT isNaN(x)`。

`duration` 由两个时间戳计算得出，因此只要 `start_time` 或 `end_time` 任一为 epoch，它就是 `NaN`。要筛选有持续时间的 Trace 或 Span，请基于 `NOT isNaN(duration)` 过滤，而不是仅基于 `end_time`。

> **警告**
>
> **旧查询不会失败，而是返回错误结果。** 在这些列上，`IS NULL` 不匹配任何内容，`IS NOT NULL` 匹配所有内容，而 `coalesce(x, ...)` / `ifNull(x, ...)` 永远不会替换。请复查每一个使用这些写法的已保存查询。

### 用数字表示 epoch

请将 `end_time` 与 `toDateTime64(0, 6)` 比较，而不是与字符串 `toDateTime64('1970-01-01 00:00:00', 6)` 比较。ClickHouse 会按会话时区解析无时区字符串，因此在非 UTC 运行的服务器上，该字符串表示的是另一个时刻，什么都匹配不到。数字 `0` 在任何时区都是 epoch。

### 以 UTC 运行 ClickHouse

Opik 期望 ClickHouse 服务器的默认时区为 UTC。Helm chart（`conf.d/timezone.xml`）和 Docker Compose 配置会设置 `<timezone>UTC</timezone>`。如果你自行运行 ClickHouse，也请在那里设置，并用 `SELECT timezone()` 检查。在时区不为 UTC 的服务器上，Opik 会误读尚未结束的 Trace 与 Span：它们可能显示 1970 年的结束时间，或出现很大的负持续时间。

这只是一个默认值。你自己的查询仍可使用其他时区，通过 `SETTINGS session_timezone = '...'` 或类似 `toTimezone(start_time, 'Europe/Berlin')` 的时区参数。

## 根 Span 与 `parent_span_id`

在 `spans` 上，`parent_span_id` 为 `FixedString(36)`；此前为 `String`。根 Span 仍存储空值，但固定宽度会将其填充为 36 个零字节：

* `parent_span_id = ''` 与 `empty(parent_span_id)` 仍可选择根 Span，`parent_span_id != ''` 与 `notEmpty(parent_span_id)` 仍可选择子 Span。请使用这些写法。
* `length(parent_span_id)` 现在始终为 36，因此 `length(parent_span_id) = 0` 匹配不到任何内容，而 `length(parent_span_id) > 0` 匹配所有 Span。如果你更想保留 `length` 检查，请使用 `length(toString(parent_span_id))`，它对根 Span 仍为 0。
* 直接选择该列会返回根 Span 的填充内容，导出与 BI 工具会将其显示为 36 个 NUL 字符（JSON 中为 `\u0000`），而不是空值。请改为选择 `toString(parent_span_id)`，它会去掉填充。

## 去重 Span 版本

`spans` 是 `ReplacingMergeTree` 表：更新 Span 会写入其行的新版本，后台合并会为每个排序键仅保留最新版本。在合并运行之前，查询可能会看到某个 Span 的多个版本。要在查询时折叠它们，请对排序键使用 `FINAL` 或 `LIMIT 1 BY`。

切换之后，该键为 `(workspace_id, project_id, trace_id, id)`；`parent_span_id` 不再属于其中。请在这四个列上去重，保留最新版本：

```sql wordWrap
SELECT id, trace_id, name, start_time, end_time, duration
FROM opik.spans
WHERE workspace_id = '<workspace_id>' AND project_id = '<project_id>'
ORDER BY last_updated_at DESC
LIMIT 1 BY workspace_id, project_id, trace_id, id
```

切换之前，父级发生变化的 Span 即使在 `FINAL` 下也会为每个父级保留一个版本。切换之后，`FINAL` 会为每个 Span 返回单行。

## `spans` 上的其他列类型

`usage` 值为 `Int64`；此前为 `Int32`。`model`、`provider` 和 `total_estimated_cost_version` 为 `LowCardinality(String)`；此前为 `String`。查询结果不变，但请更新你将这些列导出到的任何带类型 schema。

## 对 `duration` 与 `ttft` 的聚合

ClickHouse 聚合会跳过 `NULL`，但对 `NaN` 的处理取决于具体函数。这适用于两张表：

| 聚合函数                                        | 对 `NaN` 的行为         | 应如何处理                                              |
| ----------------------------------------------- | ----------------------- | ------------------------------------------------------- |
| `quantile`、`quantiles`、`median`、`min`、`max` | 跳过 `NaN`              | 无需处理；结果不变                                      |
| `avg`、`sum`                                    | 结果为 `nan`            | 使用 `avgIf(x, NOT isNaN(x))` / `sumIf(x, NOT isNaN(x))` |
| `count(x)`                                      | 会统计 `NaN` 行         | 使用 `countIf(NOT isNaN(x))`                            |

例如，计算每天已完成 Trace 的平均持续时间。如果你更改过数据库名，请将 `opik` 替换为你的 `ANALYTICS_DB_DATABASE_NAME`：

```sql wordWrap
SELECT toDate(start_time) AS day,
       avgIf(duration, NOT isNaN(duration)) AS avg_duration_ms,
       countIf(NOT isNaN(duration))         AS finished_traces
FROM opik.traces
GROUP BY day
ORDER BY day
```

以及按模型和日期计算已完成 LLM Span 的平均持续时间：

```sql wordWrap
SELECT toDate(start_time) AS day,
       model,
       avgIf(duration, NOT isNaN(duration)) AS avg_duration_ms,
       countIf(NOT isNaN(duration))         AS finished_spans
FROM opik.spans
WHERE type = 'llm'
GROUP BY day, model
ORDER BY day, model
```

`If` 形式在仍是 `Nullable` 列的部署上同样正确，因为 `isNaN(NULL)` 为 `NULL`，那些行同样会被排除。以这种方式编写的查询在变更前后都可用。