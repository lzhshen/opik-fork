> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# ClickHouse 分层存储 TTL 与回填

> **Important:** 如果你正在使用或考虑 Opik 或 Comet 的企业版，请联系 [Sales@comet.com](mailto:Sales@comet.com) 获取企业版部署文档。

启用[冷层](clickhouse-cold-tier-migration.md)后，Opik Helm chart 可以自动把旧的 trace 数据从本地（热）磁盘迁移到 S3（冷）。它通过在每张表上设置 ClickHouse move TTL 实现：超过设定周数的数据会迁移到冷层。

这包含两部分：

* **TTL**，作用于新写入的数据。设置之后，ClickHouse 会在数据变旧时于后台将其迁移到冷层。
* **回填**，针对在 TTL 存在之前就已写入的数据。这些数据不携带 TTL 信息，因此在运行 `MATERIALIZE TTL` 之前 ClickHouse 永远不会迁移它们。chart 可以代你运行（需主动启用），你也可以手动运行。

## 设置 TTL

```yaml wordWrap
clickhouse:
  tieredStorage:
    enabled: true
    ttl:
      enabled: true
      tables:
        - name: traces_local
          moveAfterWeeks: 13
```

随后，一个 post-upgrade hook（或 ArgoCD `PostSync` hook）会针对每张列出的表执行以下操作：

1. 若该表尚未使用 `tiered_replicated` 存储策略，则为其挂载该策略。
2. 设置 TTL `id_at + INTERVAL <moveAfterWeeks> WEEK TO DISK 'cold'`，且不触碰已有数据。
3. 检查每个副本都具备该策略和该 TTL。

它是幂等的：当一切均已就位时不会做任何改动，因此每次升级都可安全执行。尚不存在的表会被跳过。

> **警告**
>
> Job 设置的 TTL 会**替换该表整个 TTL 子句**。只列出自身没有 TTL 的表，例如 `traces_local`。已经带有 TTL 的表（例如用于保留期的删除 TTL）会丢失原 TTL。

## 回填已有数据

回填会读取热磁盘上的数据并写入 S3。在大表上这意味着大量的磁盘 I/O、S3 流量和后台工作，因此**何时运行由你决定**。请在下面两种方式中选择一种。

### 方式 1：让 chart 运行（小型安装）

```yaml wordWrap
clickhouse:
  tieredStorage:
    ttl:
      enabled: true
      materialize:
        enabled: true
```

在下次升级时，设置 TTL 之后，hook 会针对每张表运行 `ALTER TABLE ... ON CLUSTER '{cluster}' MATERIALIZE TTL`，但仅在以下条件满足时：

* 该表的某些 part 在任意副本上尚未携带 TTL 信息，**且**
* 该表上当前没有正在运行的 `MATERIALIZE TTL`。

hook 只负责启动该操作；数据随后会在后台迁移。一旦所有 part 都携带了 TTL，后续升级和同步就什么都不做，因此**你可以让该开关保持开启**。如果某次运行被中断，下次升级会重新启动它。

### 方式 2：手动运行（大型安装）

保持 `materialize.enabled: false`，并在空闲时段运行：

```sql wordWrap
ALTER TABLE <db>.<table> ON CLUSTER '{cluster}' MATERIALIZE TTL
```

对 `ttl.tables` 中的每张表各运行一次，与 chart 的行为一致。`<db>` 是 Opik 的 ClickHouse 数据库（即后端环境变量中的 `ANALYTICS_DB_DATABASE_NAME`）。

在下面的查询中，`<table>` 是 `ttl.tables` 中的某张表（例如 `traces_local`），`<moveAfterWeeks>` 是其周数。

## 预期情况

* `MATERIALIZE TTL` 本身相当快。它会从每个 part 读取 TTL 使用的列（`id_at`），计算每个 part 的 TTL 时间并记录下来。chart 只设置会迁移数据的 TTL，因此不会删除或重写任何行，并且只读取表的一小部分。
* 数据迁移发生在其后。ClickHouse 的后台 mover 会把数据足够旧的每个 part 逐个复制到 S3（每个 mover 线程一次处理一个 part），然后从热磁盘上释放它。
* 耗时取决于旧数据量和 S3 吞吐。请先在较小的环境上运行并测量，再在大环境上运行。
* 查询全程持续可用。冷层数据通过本地缓存读取。

## 需要监控什么

进度（每个磁盘的大小，以及尚未携带预期 TTL 的 part，包括因早先 `moveAfterWeeks` 而带有不同 TTL 的 part）：

```sql wordWrap
SELECT disk_name, count() AS parts, formatReadableSize(sum(bytes_on_disk)) AS size,
       countIf(NOT has(move_ttl_info.expression, 'id_at + toIntervalWeek(<moveAfterWeeks>)')) AS without_expected_ttl
FROM system.parts
WHERE database = '<db>' AND table = '<table>' AND active
GROUP BY disk_name
```

`MATERIALIZE TTL` 的运行情况：

```sql wordWrap
SELECT mutation_id, command, create_time, is_done, parts_to_do, latest_fail_reason
FROM system.mutations
WHERE database = '<db>' AND table = '<table>' AND command LIKE '%MATERIALIZE TTL%'
ORDER BY create_time DESC LIMIT 5
```

进行中的迁移，以及最近一天完成的迁移（含失败）：

```sql wordWrap
SELECT table, part_name, target_disk_name, elapsed FROM system.moves WHERE database = '<db>';

SELECT count() AS moves, formatReadableSize(sum(size_in_bytes)) AS moved, countIf(error != 0) AS failed
FROM system.part_log
WHERE database = '<db>' AND table = '<table>' AND event_type = 'MovePart'
  AND event_time > now() - INTERVAL 1 DAY
```

mover 的繁忙程度：

```sql wordWrap
SELECT metric, value FROM system.metrics
WHERE metric IN ('BackgroundMovePoolTask', 'BackgroundMovePoolSize')
```

请在每个副本上运行这些查询：每个副本都会迁移自己的那份数据。

后端还可以导出按分区的 gauge，包括 `opik.clickhouse.partition.cold_bytes` 和 `opik.clickhouse.partition.ttl_move_due_parts`（已足够旧但仍留在热磁盘上的 part）。在后端环境中设置 `PARTITION_METRICS_ENABLED=true` 即可启用。请关注热磁盘的可用空间，以及 ClickHouse 日志中的 S3 错误。

## 风险与缓解

| 风险                                                          | 应对措施                                                                                                                                                                                                                                                                                                                    |
| ------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 迁移在用户活跃时段给磁盘、S3 或网络带来负载 | 使用 `SYSTEM STOP MOVES <db>.<table>` 暂停该表的迁移，之后再通过 `SYSTEM START MOVES <db>.<table>` 恢复。在空闲时段手动执行回填。                                                                                                                                                            |
| `MATERIALIZE TTL` 卡住，或需要停止它          | 在 `system.mutations` 中定位它（见上文），然后运行 `KILL MUTATION WHERE database = '<db>' AND table = '<table>' AND mutation_id = '<id>'`。已完成的 part 会保留其 TTL。                                                                                                                                                      |
| 迁移失败（S3 权限、网络）                          | `system.part_log` 会显示错误。失败的迁移会重试；数据会留在热磁盘上，直到迁移成功。请修复原因，例如冷桶的 IAM 访问权限。                                                                                                                                                       |
| 数据需要迁回热磁盘                         | 在每个副本上运行 `ALTER TABLE <db>.<table> MOVE PARTITION '<partition_id>' TO VOLUME 'default'`。这需要热磁盘上有足够空间容纳该数据。由于 TTL 仍然设置着，ClickHouse 会再次把它迁移到冷层，因此请先移除 TTL（`ALTER TABLE <db>.<table> ON CLUSTER '{cluster}' REMOVE TTL`）并设置 `ttl.enabled: false`。 |

## 配置参考

所有键都在 `clickhouse.tieredStorage.ttl` 下：

| 配置项                                      | 默认值                  | 说明                                                                        |
| ------------------------------------------ | ------------------------ | ---------------------------------------------------------------------------------- |
| `enabled`                                  | `false`                  | 运行 TTL hook。需要 `clickhouse.tieredStorage.enabled: true`。                  |
| `tables`                                   | `traces_local`、13 周 | 要放入冷层的表，每项包含 `name` 和 `moveAfterWeeks`。             |
| `materialize.enabled`                      | `false`                  | 同时用 `MATERIALIZE TTL` 回填已有数据（见上文）。必须为布尔值。 |
| `activeDeadlineSeconds`                    | `600`                    | Kubernetes 对该 hook Job 的硬性上限。                                               |
| `resources`, `nodeSelector`, `tolerations` | 空                    | 该 hook Job 的调度配置。                                                       |

## 需要帮助？

如果遇到问题，请查看[故障排查指南](troubleshooting.md)或联系支持。