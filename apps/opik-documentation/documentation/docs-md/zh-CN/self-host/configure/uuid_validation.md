> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# UUIDv7 摄入校验

Opik 允许客户端为其创建的 Trace 或 Span 选择 `id`。该 `id` 必须是 UUIDv7，而其高 48 位中嵌入的时间戳正是 ClickHouse 用于将行放入分区的依据。UUIDv7 摄入校验在写入时对该时间戳加以约束，因此嵌入错误时间戳的客户端会显式失败，而不是悄悄劣化分区布局。

> **注意**
>
> 自托管部署中校验**默认关闭**——它是选择性开启的，启用是一个需要谨慎对待的步骤。Opik Cloud 由 Comet 托管，且已开启该校验。请先完成[启用之前](#启用之前)的步骤：该检查只会拒绝你自己客户端所选定的 id，因此关键在于其中哪些客户端嵌入了自己的时间戳。

## 为什么需要它

嵌入错误时间戳的客户端所做的不仅仅是为一行数据贴错标签。声称未来某一年份的 `id` 会落入保留策略永远无法触达的分区，而声称过去某一年份的 `id` 会落入已被保留策略清理掉的分区。无论哪种情况，分区布局都会在无声中劣化，且该行难以再次找到。

在摄入时约束时间戳，可将其变为针对违规写入的 **HTTP 400**，从而使有问题的客户端以请求失败的形式暴露，而不是在数月后才发现分区损坏。

## 校验内容

对客户端提供的 `id` 会运行两项独立的检查。

**版本检查。** `id` 必须是版本 7 的 UUID，否则写入会被拒绝，原因为 `reason: not_v7`。此检查始终开启，下文任何设置都不会影响它。

**时间窗口检查。** 这是可配置的部分，以两种形式生效：

* **双边界** —— 当 Trace 或 Span 使用调用方选定的 `id` 创建时。嵌入的时间戳若偏离窗口、进入过去（`too_old`）或未来（`too_far_future`），都会被拒绝。
* **仅未来边界** —— 当按 id 更新单个 Trace 或 Span 时，以及在任何引用既有 id 的地方：Span 的 `traceId` 和 `parentSpanId`，以及数据集条目、反馈分数、评论、附件和护栏所引用的 id。在这些路径上旧 id 是合法的——一个月前的 Trace 上出现迟到的 Span 属正常情况——因此只拒绝指向未来的时间。

### id 从何而来

这些检查位于后端的 service 层，因此各创建路径的覆盖方式相同：REST API、批量摄入端点以及 OpenTelemetry 端点。

如果你只发送 OTel，这一点值得了解：OpenTelemetry 端点不携带 Opik id，因此后端会自行派生 id——但它派生自**你 Span 的起始时间戳**，而非当前时间，以便 Trace 与其 Span 共享同一个参照点。因此，若某个 exporter 重放起始时间位于窗口之外的 Span，即使它自己从未设置 `id`，也会被拒绝。通过 OTel 回填历史 Trace 时，需要将窗口放宽到足以覆盖它们。

## 启用之前

### 如使用 LiteLLM Opik 集成，请先升级

在 [BerriAI/litellm#31294](https://github.com/BerriAI/litellm/pull/31294) 之前，LiteLLM 的原生 Opik 集成会发出窗口外的 id。如果你通过该集成向 Opik 发送 Trace，请在启用校验前将 LiteLLM 升级到 **`v1.94.0-rc.1` 或更新版本**。在较旧的 LiteLLM 上，一旦开启该检查，经由它的摄入就会开始返回 400。

### 检查你自己的埋点

如果你的代码向 Opik 传入显式的 `id`，请确认该值是基于当前时间构建的 UUIDv7。Opik SDK 会为你完成这件事；手工构造的 id、从归档中重放的 id，以及派生自其他系统标识符的 id，才是会失败的情况。

### 在不破坏的前提下找出违规者

先以[审计模式](#审计影子模式)开启校验。此时窗口外的 id 会被计数并记录日志，但仍会被摄入，因此你可以在任何东西开始失败之前识别出每一个有问题的客户端。

## 配置

| 环境变量                     | Helm 值（`databaseAnalytics.*`）   | 默认值  | 描述                                                                                                                     |
| ---------------------------- | ---------------------------------- | ------- | ------------------------------------------------------------------------------------------------------------------------ |
| `UUID_VALIDATION_ENABLED`    | `uuidV7ValidationEnabled`          | `false` | 时间窗口检查的主开关。为 `false` 时，摄入时不执行任何时间戳检查。                                                        |
| `UUID_VALIDATION_AUDIT_ONLY` | `uuidV7ValidationAuditOnly`        | `false` | 对窗口外的 id 进行计数与记录，而不是拒绝它们。仅在 `UUID_VALIDATION_ENABLED` 为 `true` 时生效。                          |
| `UUID_VALIDATION_WINDOW`     | `uuidV7ValidationWindow`           | `24h`   | 嵌入的时间戳可偏离当前时间的最大幅度，双向均适用。必须在 `12h` 与 `45d` 之间。                                           |

> **警告**
>
> 窗口值在**启动时校验，无论 `UUID_VALIDATION_ENABLED` 设为何值**。超出 `12h`–`45d` 的值会导致后端无法启动，即使校验已关闭——因此关闭检查并不能让超范围的窗口值变得可以安全保留。

前两项设置共同构成三种模式：

| `UUID_VALIDATION_ENABLED` | `UUID_VALIDATION_AUDIT_ONLY` | 生效模式                                                       |
| ------------------------- | ---------------------------- | -------------------------------------------------------------- |
| `false`                   | *（忽略）*                   | **禁用** —— 摄入时不执行时间戳检查。默认值。                   |
| `true`                    | `true`                       | **审计** —— 计数并记录日志，仍会摄入                           |
| `true`                    | `false`                      | **拒绝** —— HTTP 400                                           |

### Docker Compose

Compose 文件从环境变量读取这三项，因此在启动 Opik 前导出它们即可：

```bash wordWrap
export UUID_VALIDATION_ENABLED=true
export UUID_VALIDATION_AUDIT_ONLY=false
export UUID_VALIDATION_WINDOW=24h

./opik.sh
```

### Helm

```yaml wordWrap
databaseAnalytics:
  uuidV7ValidationEnabled: true
  uuidV7ValidationAuditOnly: false
  uuidV7ValidationWindow: 24h
```

## 审计（影子）模式

对于客户端不完全可控的部署，审计模式是引入校验的安全方式。窗口外的 id 会被计数并记录日志，但写入仍会通过：

```yaml wordWrap
databaseAnalytics:
  uuidV7ValidationEnabled: true
  uuidV7ValidationAuditOnly: true
```

每次检测都会以 `INFO` 级别记录日志，并带有固定、可搜索的前缀：

```
UUIDv7 audit: would-reject id, embedded timestamp '...' outside window '...', reason '...', resource '...', workspace '...'
```

一旦你关心的客户端不再产生新的检测记录，就将 `uuidV7ValidationAuditOnly` 改回 `false` 以开始强制执行。做此判断时应查询计数器的**速率**，而非其绝对值——见下文。

## 监控

两种模式都会增加 `opik.ingestion.uuid_v7.rejected` 计数器，因此一次查询即可覆盖整个推广过程：

| 标签           | 值                                                                                                                                                                                                                   |
| -------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mode`         | `audit`（已计数，仍会摄入）或 `reject`（HTTP 400）                                                                                                                                                                   |
| `reason`       | 两条路径上的 `too_old` 与 `too_far_future`。`not_v7` 只会在 `mode=reject` 时出现——版本检查是无条件的，且在窗口检查之前运行，因此永远不会进入审计路径。                                                             |
| `resource`     | 仅审计路径。id 校验失败的实体：`Trace`、`Span`、`Span trace`、`Span parent`，以及其他端点使用的引用 id 名称（`dataset_item trace`、`project`、`annotation queue` 等）。                                              |
| `workspace_id` | 仅审计路径。在不携带请求工作区的路径上为 `unknown`。                                                                                                                                                                |
| `http_route`   | 仅拒绝路径。匹配到的路由，例如 `/v1/private/traces/batch`。                                                                                                                                                          |

`opik.ingestion.uuid_v7.rejected` 是一个**累积、单调递增的计数器**：它只会增加，因此一旦有 id 失败，其值就永远不会回到零。请用区间增量或速率来把守推广决策——PromQL 中的 `increase(...[1h])` 或 `rate(...[5m])`，并带上你关心的标签——而不是用原始总量。

在从审计切换到拒绝之前，请观察一个完整的流量周期，而不只是最初几小时：只在夜间运行的客户端不会在一小时的采样中出现。

## 重新关闭

如果合法流量开始被拒绝，你有三个选项，按优先级排列：

1. **降级到审计模式** —— 保留信号，停止返回 400：
   ```yaml wordWrap
   databaseAnalytics:
     uuidV7ValidationAuditOnly: true
   ```
2. **放宽窗口** —— 如果被拒绝的 id 是合法的，但只是超出了 `24h`。可接受范围是 `12h`–`45d`：
   ```yaml wordWrap
   databaseAnalytics:
     uuidV7ValidationWindow: 48h
   ```
3. **完全关闭检查**：
   ```yaml wordWrap
   databaseAnalytics:
     uuidV7ValidationEnabled: false
   ```

这三项都在后端重启后生效。不会迁移任何内容，也不会重写任何数据，因此任何时候执行其中任何一项都是安全的——不过，在校验开启期间被拒绝的写入不会被恢复，客户端需要重新发送它们。

请注意，这些都不会关闭版本检查：非 UUIDv7 的 `id` 无论如何都会被拒绝。

## 后续步骤

* [自托管故障排查](../troubleshooting.md) —— 其他摄入与启动失败问题
* [自托管概览](../overview.md) —— 后端如何加载配置