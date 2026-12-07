> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 离线回退与消息重放

# 离线回退与消息重放

Opik Python SDK 内置离线回退机制，可在网络中断期间保护你的 Trace 数据。当 SDK 无法连接 Opik 服务器时，消息会自动持久化到本地 SQLite 数据库。连通性恢复后，所有已存储的消息会透明地重放到服务器，无需修改应用代码。

> **注意**
>
> 离线回退功能仅在 Python SDK 中可用，且默认启用，无需任何配置。

## 工作原理

该功能完全在后台运行，分为三个阶段：

**1. 检测** — 一个轻量级后台线程使用（`OpikConnectionMonitor`）定期 ping Opik 服务器上的 `/is-alive/ping` 端点。当 ping 失败，或发送消息遇到连接错误时，SDK 会将连接标记为不可用。

**2. 存储** — 连接不可用期间，每条新消息会立即写入本地 SQLite 数据库（位于系统临时目录），而不是通过网络发送。如果连接断开时有消息正在发送中，该消息会被重新标记为失败并加入同一存储。

**3. 重放** — 当 `OpikConnectionMonitor` 检测到服务器重新可达时，`ReplayManager` 线程会按可配置的批次读取所有已存储的消息，并将它们重新注入 SDK 的常规处理流水线。之后，这些消息会像其他任何消息一样被投递到服务器。

```
Application code
      │
      ▼
 Opik SDK client
      │
      ├─ Connection OK? ──Yes──▶ Send to REST API ──Success──▶ Done
      │                                           └─Failure──▶ Write to SQLite
      │
      └─ Connection down? ───▶ Write to SQLite as "failed"
                                       │
                                 ConnectionMonitor
                                 detects recovery
                                       │
                                       ▼
                                 ReplayManager reads
                                 failed messages in
                                 batches and resubmits
```

SDK 关闭时，SQLite 数据库会自动清理。服务器确认收到消息后，已投递的消息会立即从数据库中删除。

## 支持的消息类型

所有产生以下消息类型的 SDK 操作都受离线回退保护：

| 操作                                   | 存储的消息类型                                   |
| -------------------------------------- | ------------------------------------------------ |
| `client.trace()`                       | `CreateTraceMessage` / `CreateTraceBatchMessage` |
| `trace.update()`                       | `UpdateTraceMessage`                             |
| `trace.span()` / `client.span()`       | `CreateSpanMessage` / `CreateSpansBatchMessage`  |
| `span.update()`                        | `UpdateSpanMessage`                              |
| `client.log_traces_feedback_scores()`  | `AddTraceFeedbackScoresBatchMessage`             |
| `client.log_spans_feedback_scores()`   | `AddSpanFeedbackScoresBatchMessage`              |
| `client.log_threads_feedback_scores()` | `AddThreadsFeedbackScoresBatchMessage`           |
| 护栏评估                               | `GuardrailBatchMessage`                          |
| `experiment.insert()`                  | `CreateExperimentItemsBatchMessage`              |
| 文件附件                               | `CreateAttachmentMessage`                        |

## 配置

离线回退开箱即用，默认值合理。你可以通过环境变量或 `~/.opik.config` 文件调整其行为。

### 环境变量

在启动应用前设置这些变量：

```bash wordWrap
# How often (seconds) to ping the server to check connectivity (default: 10)
export OPIK_CONNECTION_MONITOR_PING_INTERVAL=10

# Timeout (seconds) for each connectivity ping (default: 5)
export OPIK_CONNECTION_MONITOR_CHECK_TIMEOUT=5

# Number of failed messages to replay in one batch after recovery (default: 50)
export OPIK_REPLAY_BATCH_SIZE=50

# Delay (seconds) between replay batches to control throughput (default: 0.5)
export OPIK_REPLAY_BATCH_REPLAY_DELAY=0.5

# How often (seconds) the replay manager thread checks connection state (default: 0.3)
export OPIK_REPLAY_TICK_INTERVAL=0.3
```

### 配置文件

将参数添加到 `~/.opik.config` 文件的 `[opik]` 节下：

```toml wordWrap
[opik]
url_override = https://www.comet.com/opik/api
api_key = <your-api-key>

# Offline fallback tuning
connection_monitor_ping_interval = 10
connection_monitor_check_timeout = 5
replay_batch_size = 50
replay_batch_replay_delay = 0.5
replay_tick_interval = 0.3
```

## 配置参考

| 参数                               | 环境变量                                | 默认值  | 说明                                                                                                                  |
| ---------------------------------- | --------------------------------------- | ------- | --------------------------------------------------------------------------------------------------------------------- |
| `connection_monitor_ping_interval` | `OPIK_CONNECTION_MONITOR_PING_INTERVAL` | `10`    | 两次服务器健康检查 ping 之间的秒数。较小的值能更快发现中断，代价是略多的网络流量。                                       |
| `connection_monitor_check_timeout` | `OPIK_CONNECTION_MONITOR_CHECK_TIMEOUT` | `5`     | 等待 ping 响应的秒数，超时后将服务器视为不可达。                                                                        |
| `replay_batch_size`                | `OPIK_REPLAY_BATCH_SIZE`                | `50`    | 单个批次中重放的已存储消息数量。在内存受限环境中可减小该值。                                                             |
| `replay_batch_replay_delay`        | `OPIK_REPLAY_BATCH_REPLAY_DELAY`        | `0.5`   | 重放批次之间的暂停秒数。增大该值可减轻恢复期间服务器的负载。                                                             |
| `replay_tick_interval`             | `OPIK_REPLAY_TICK_INTERVAL`             | `0.3`   | 重放管理器循环迭代之间的秒数。较小的值使 SDK 更快响应连接恢复。                                                          |

## 针对你的环境调优

### 高吞吐应用

如果应用每秒记录大量 Trace，中断期间可能会积累较大的积压。要在恢复后快速重放，可增大批次大小并缩短批次间延迟：

```bash wordWrap
export OPIK_REPLAY_BATCH_SIZE=200
export OPIK_REPLAY_BATCH_REPLAY_DELAY=0.1
```

### 内存受限环境

要限制重放期间从数据库读取消息所使用的内存量：

```bash wordWrap
export OPIK_REPLAY_BATCH_SIZE=10
export OPIK_REPLAY_BATCH_REPLAY_DELAY=1.0
```

### 缓慢或不稳定的网络

如果连接时断时续，可缩短 ping 间隔，使 SDK 在中断开始后更早停止尝试发送消息：

```bash wordWrap
export OPIK_CONNECTION_MONITOR_PING_INTERVAL=5
export OPIK_CONNECTION_MONITOR_CHECK_TIMEOUT=3
```

### 快速恢复检测

要最小化服务器重新可用与重放开始之间的延迟：

```bash wordWrap
export OPIK_CONNECTION_MONITOR_PING_INTERVAL=5
export OPIK_REPLAY_TICK_INTERVAL=0.1
```

## 恢复时间估算

连通性恢复后重放积压消息的近似时间为：

```
replay_time ≈ ceil(failed_messages / replay_batch_size) × replay_batch_replay_delay
```

**示例：** 500 条已存储消息，使用默认设置（`batch_size=50`、`delay=0.5 s`）：

```
ceil(500 / 50) × 0.5 = 10 × 0.5 = 5 seconds
```

## 优雅降级

如果本地 SQLite 数据库本身变得不可用（例如临时目录不可写），SDK 会记录一条警告并继续在无离线回退的情况下运行。后续任何中断期间 Trace 数据都会丢失，但应用不会崩溃。

> **警告**
>
> 确保运行 SDK 的进程对系统临时目录具有写权限。在大多数系统上，该目录是 `/tmp` 或 `tempfile.gettempdir()` 返回的路径。

## 故障排查

### 恢复后消息未重放

1. **验证连通性** — 运行 `opik healthcheck` 以确认 SDK 可以连接服务器。
2. **检查 ping 间隔** — SDK 最长可能需要 `connection_monitor_ping_interval` 秒才能检测到服务器恢复。默认值为 10 秒，因此请在服务器恢复后至少等待 10–15 秒，再断定重放没有发生。
3. **调用 `client.flush()`** — 显式刷新客户端会立即触发一次重放尝试，并等待所有待处理消息投递完成。

### 积压过大导致重放过慢

如上述高吞吐调优章节所示，增大 `OPIK_REPLAY_BATCH_SIZE` 并减小 `OPIK_REPLAY_BATCH_REPLAY_DELAY`。

### 日志中出现数据库错误

如果看到类似 `"Some network resiliency features were disabled"` 的日志消息，说明 SQLite 数据库无法初始化。请检查临时目录是否可写，以及磁盘空间是否充足。

### 启用调试日志

要查看详细的重放活动，请在导入 `opik` 之前启用调试日志：

```bash wordWrap
export OPIK_FILE_LOGGING_LEVEL=DEBUG
export OPIK_LOGGING_FILE=/tmp/opik-debug.log
```

然后检查 `/tmp/opik-debug.log` 中来自 `replay_manager` 和 `db_manager` 的条目。