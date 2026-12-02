> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 故障排查

> 自托管 Opik 部署常见问题的故障排查指南。

本指南涵盖自托管 Opik 部署的常见故障排查场景。

## 常见问题

### ClickHouse 迁移失败：缺少集群宏

#### 问题描述

Opik 要求 ClickHouse 配置集群宏，即使是单节点部署也是如此。Opik 迁移使用 `ON CLUSTER '{cluster}'` 子句，以确保 DDL 操作在集群的所有节点上一致执行。

如果 ClickHouse 实例中未配置 `{cluster}` 宏，迁移会失败并报以下错误：

```
Code: 139. DB::Exception: No macro 'cluster' in config.
```

**症状：**

* 后端启动失败或进入 CrashLoopBackOff 状态
* 后端日志中出现迁移错误
* 错误信息：`Code: 139. DB::Exception: No macro 'cluster' in config.`

#### 自动配置

**Opik Helm Chart 和 Docker Compose 部署会自动配置所需的集群宏。** 如果你使用 Opik 提供的部署配置，应该不会遇到此问题。

#### 需要手动配置

如果你运行的是自己的 ClickHouse 实例（未使用 Opik 的 Helm chart 或 Docker Compose），需要自行配置集群宏。

##### 1. 添加集群宏配置

在 ClickHouse 配置文件中添加 `{cluster}` 宏。位置取决于你的 ClickHouse 安装方式：

**对于标准 ClickHouse 安装：**

将宏添加到 `/etc/clickhouse-server/config.d/macros.xml`（或你对应的配置目录）：

```xml wordWrap
<clickhouse>
    <macros>
        <cluster>single_node_cluster</cluster>
        <shard>1</shard>
        <replica>clickhouse</replica>
    </macros>
</clickhouse>
```

> **Info**
>
> **注意**：对于单节点部署，`<cluster>` 可以使用任意值。`single_node_cluster` 只是示例。对于多节点集群，请使用与你的 `<remote_servers>` 配置匹配的实际集群名称。

##### 2. 重启 ClickHouse

添加配置后，重启 ClickHouse 使更改生效：

##### 3. 验证配置

你可以连接 ClickHouse 并运行以下命令来验证宏已配置：

```sql wordWrap
SELECT * FROM system.macros WHERE macro = 'cluster';
```

你应该能看到一行包含宏名称和值的结果。

##### 4. 重试迁移

重启 ClickHouse 后，重试后端部署或迁移。ClickHouse 就绪后，后端应会自动重试。

### 后端未就绪：`clickhouse-traces-topology` / `clickhouse-spans-topology`

#### 问题描述

后端拒绝就绪，`clickhouse-traces-topology` 或 `clickhouse-spans-topology` 健康检查报告不健康，并带有关于 `databaseAnalyticsDataModel.tracesDistributedWrapEnabled` 或 `databaseAnalyticsDataModel.spansDistributedWrapEnabled` 的信息。

**此检查失败是有意为之，而非缺陷。** 这意味着该设置与它所描述的 ClickHouse 中表（`traces` 或 `spans`）的实际形态不一致。在该状态下，删除这些行无法工作，因此后端会在启动时将自己移出轮转，而不是接受流量并在首次删除时失败。

这两个探测是独立的，且各自只读取自己的表，因为两次切换是分别实施的：一个安装完全可能对 traces 做了包装而未对 spans 做包装。哪个探测报红，就说明需要修改哪个设置。

**症状：**

* 就绪探测（`/health-check?name=all&type=ready`）返回 `503`；Pod 始终无法进入 Ready
* `GET /health-check?name=clickhouse-traces-topology`（或 `...=clickhouse-spans-topology`）报告 `"healthy": false`
* 后端日志：`A critical dependency is now unhealthy: name=clickhouse-traces-topology, type=READY`

> **Info**
>
> 对于 spans，该检查比症状所暗示的更为重要，因为 spans 没有自己的删除端点。每次 span 删除都来自别处——trace 删除后的级联，或数据保留清理——因此，一个未在就绪检查中捕获的 spans 不匹配，会表现为 trace 删除返回 500，或表现为后台保留任务静默地什么都没回收。

#### 原因

该设置告诉后端将针对其表的删除发送到哪里。它必须与表匹配：

| 设置                                                | 要求的引擎                                                     |
| --------------------------------------------------- | -------------------------------------------------------------- |
| `tracesDistributedWrapEnabled: false`（默认值）     | `traces` 为任意 MergeTree 系列引擎                             |
| `tracesDistributedWrapEnabled: true`                | `traces` 为 `Distributed`，且存在 `traces_local` 表            |
| `spansDistributedWrapEnabled: false`（默认值）      | `spans` 为任意 MergeTree 系列引擎                              |
| `spansDistributedWrapEnabled: true`                 | `spans` 为 `Distributed`，且存在 `spans_local` 表              |

「MergeTree 系列」指名称以 `MergeTree` 结尾的任意引擎——检查正是依据该后缀匹配，因为这是引擎可直接接受删除的标志。在标准安装中，两张表都是 `ReplicatedReplacingMergeTree`，符合要求；`MergeTree`、`ReplicatedMergeTree` 以及 ClickHouse Cloud 的 `SharedMergeTree` 也符合要求。

默认的自托管或开源安装中，两个设置均为 `false`，且表是迁移创建的 `ReplicatedReplacingMergeTree`，因此两个检查都会通过，无需任何操作。只有当某个设置被启用，或某张表被转换为 `Distributed` 包装却未启用对应设置时，检查才会失败。

#### 解决方案

从健康检查消息入手——它会同时指出设置名和它实际发现的引擎。就绪端点不携带该信息（`/health-check` 只返回结论），因此请从管理连接器读取，它监听 `SERVER_ADMIN_PORT`（默认 8081）。如果你以 `SERVER_ADMIN_ENABLED=false` 运行后端，该端口上没有任何监听：排查期间请将其改回 `true`（默认值）。

```bash wordWrap
# Kubernetes — the Helm chart's Service does not expose the admin port, so forward it.
# Substitute your namespace; every command below assumes the same one. The workload is named after
# the chart rather than the release, so it stays `opik-backend` unless you set `nameOverride`.
kubectl -n <namespace> port-forward deploy/opik-backend 8081:8081
curl -s localhost:8081/healthcheck | jq '.["clickhouse-spans-topology"], .["clickhouse-traces-topology"]'

# Docker Compose — published on the host only when you start with the override file
# (docker compose -f docker-compose.yaml -f docker-compose.override.yaml ...)
curl -s localhost:8081/healthcheck

# Docker Compose — otherwise, from inside the container
docker exec <backend-container> curl -s localhost:8081/healthcheck
```

然后使设置与表一致。

检查表实际是什么。将 `<database_name>` 替换为你的 `ANALYTICS_DB_DATABASE_NAME`——`opik` 只是默认值，查询错误的数据库会返回零行，看起来像是表不存在：

```sql wordWrap
SELECT name, engine FROM system.tables
WHERE database = '<database_name>'
  AND name IN ('traces', 'traces_local', 'spans', 'spans_local');
```

> **Info**
>
> `system.tables` 是节点本地的，健康检查同样如此：两者都只针对**服务该查询的那一个副本**作答。后端通过负载均衡服务访问 ClickHouse，因此如果故障是间歇性的——部分探测健康、部分不健康，Pod 反复抖动而不是全部持续未就绪——说明副本之间并不一致，问题不在标志上。请用下面的集群范围形式确认，并修复滞后的副本，而不是修改标志。

```sql wordWrap
-- Same lookup, every replica. Compare down each table separately: one table's engine must be
-- the same on every host. A table and its `_local` shard are expected to differ from each
-- other: after the wrap `traces` is `Distributed` and `traces_local` is a
-- `(Replicated)MergeTree`, which is the healthy shape, not a mismatch. So is `traces` being
-- wrapped while `spans` is not — the two cutovers are independent.
SELECT name, hostName() AS host, engine
FROM clusterAllReplicas('{cluster}', system.tables)
WHERE database = '<database_name>'
  AND name IN ('traces', 'traces_local', 'spans', 'spans_local')
ORDER BY name, host;
```

这里也要替换 `{cluster}`——你的集群宏，来自 `SELECT * FROM system.macros`；在单节点安装中，则去掉 `clusterAllReplicas(...)` 包装。如果**某一张表**的引擎在不同主机间不同，说明某个 `ON CLUSTER` DDL 尚未传播完成或在某台主机上失败——等待其稳定，或在那边重新运行。修改标志只会把故障转移到其他副本。

然后针对不同步的那张表，将标志设置为匹配：

* `traces` 为 MergeTree 系列引擎 → 设置 `databaseAnalyticsDataModel.tracesDistributedWrapEnabled: false`（Helm）或 `ANALYTICS_DB_DATA_MODEL_TRACES_DISTRIBUTED_WRAP_ENABLED=false`（Docker Compose 或纯环境变量），然后重启后端。
* `traces` 为 `Distributed` 且存在 `traces_local` → 将同一键设置为 `true` 并重启。
* `spans` 为 MergeTree 系列引擎 → 设置 `databaseAnalyticsDataModel.spansDistributedWrapEnabled: false`（Helm）或 `ANALYTICS_DB_DATA_MODEL_SPANS_DISTRIBUTED_WRAP_ENABLED=false`，然后重启后端。
* `spans` 为 `Distributed` 且存在 `spans_local` → 将同一键设置为 `true` 并重启。

> **Warning**
>
> **在 Helm 上，显式的 env 条目优先于 chart 值。** 仅当 `component.backend.env` 下尚未设置该键时，chart 才会从 `databaseAnalyticsDataModel.tracesDistributedWrapEnabled` / `databaseAnalyticsDataModel.spansDistributedWrapEnabled` 推导出 `ANALYTICS_DB_DATA_MODEL_TRACES_DISTRIBUTED_WRAP_ENABLED` / `ANALYTICS_DB_DATA_MODEL_SPANS_DISTRIBUTED_WRAP_ENABLED`——那里的显式条目优先级更高。因此，如果你修改了顶层值、重启后检查仍报告旧的预期，说明存在过时的覆盖：更新或删除 `component.backend.env` 下的该条目。用 `kubectl -n <namespace> get configmap opik-backend -o jsonpath='{.data.ANALYTICS_DB_DATA_MODEL_TRACES_DISTRIBUTED_WRAP_ENABLED}{"\n"}{.data.ANALYTICS_DB_DATA_MODEL_SPANS_DISTRIBUTED_WRAP_ENABLED}{"\n"}'` 确认后端实际接收到的内容——同时查看两个键（ConfigMap 也以 chart 命名）。

该检查在每次探测时都会重新评估，因此两侧一致后，就绪状态会自行恢复——除了为应用新设置而进行的重启之外，无需其他操作。

> **Warning**
>
> 不要通过移除该检查来绕过问题。该设置是删除路由到何处的唯一事实来源，而检查只是报告它观察到的内容——让两者保持不一致，意味着该实体的每次删除都会失败（一个方向是 `Code: 36` / `Code: 48`，另一个方向是 `Code: 60`）。

如果表根本不存在，检查会如实报告：分析迁移尚未运行。参见上文关于迁移的章节。

#### 如果你正在实施包装：过渡期是什么样子

实施 `Distributed` 包装意味着修改两件无法在同一瞬间落地的事情——设置（一次配置推送加滚动重启）和表（一条 DDL 语句）。预期会出现两者不一致的时间窗口，并预期该检查会报告出来。traces 和 spans 的行为相同：

* **该探测是关键的就绪依赖**，因此设置与所发现的表不一致的 Pod 永远不会变为 Ready。在滚动更新期间，这意味着**新** Pod 保持未就绪，Kubernetes 继续让**旧** Pod 提供服务。部署看起来卡住了；但流量不会中断。
* **该探测在每次探测时重新读取拓扑，但保留启动时的设置**，因此两种顺序的恢复方式不同：
  * **先改设置**（推荐）：Pod 已经重启过，因此在 DDL 落地后的一个探测周期内就会自行恢复。
  * **先执行 DDL**：现有 Pod 保留旧设置并保持未就绪，直到配置滚动更新将其重启。此时重启**就是**修复手段，而非变通做法。
* 无论哪种方式，窗口期都会自行显现，并会自行消除。请尽量缩短它，并在已声明的维护窗口内进行。

由于该探测每次只读取一个副本，部分传播的 `ON CLUSTER` DDL 会表现为 Pod 抖动，而不是整个集群未就绪。这在窗口期内是预期现象——使用上面的集群范围查询确认 DDL 已到达每个副本。

### 全新多副本安装迁移失败

#### 问题描述

在拥有 **2 个或更多副本**的 ClickHouse 集群上全新安装 Opik 时，分析迁移无法完成。后端始终无法启动（CrashLoopBackOff），迁移步骤失败并报如下错误：

```
Code: 60. DB::Exception: Could not find table: <table_name>. (UNKNOWN_TABLE)
Code: 81. DB::Exception: Database opik does not exist. (UNKNOWN_DATABASE)
```

*`opik` 是默认的分析数据库名（`ANALYTICS_DB_DATABASE_NAME`）；如果你覆盖过它，请替换为你自己的名称。*

**症状：**

* 仅发生在全新安装（无现有数据）；后端处于 CrashLoopBackOff
* 迁移错误指向某个副本上缺失的表或 `opik` 数据库
* 一个副本拥有 `opik` 数据库和表，而另一个副本几乎没有或完全没有

#### 原因

Opik 最早的分析迁移早于集群感知 DDL——它们不使用 `ON CLUSTER '{cluster}'`——因此只在一个副本上创建 `opik` 数据库和基础表。之后，集群感知的迁移会分发到每个副本，并在从未收到该基础 schema 的那个副本上失败。ClickHouse operator 只会在副本**加入**集群时（扩容）向其复制 schema，而不会在迁移期间复制。

#### 解决方案

分两个阶段安装高可用部署，以便在额外副本加入之前 schema 已存在：

安装（或重置为）`clickhouse.replicasCount: 1`。

等待 `opik-backend` 变为 `Ready`——所有迁移都在该单个副本上应用完成。

提高 `clickhouse.replicasCount`（例如设为 `2`）并升级。operator 会准备新副本，并将已完全迁移的 schema 复制给它。

> **Info**
>
> 单副本安装以及已迁移的多副本集群的升级不受影响。集群感知迁移使用 `ON CLUSTER '{cluster}'`，因此一旦基础 schema 存在于所有副本上，后续迁移会自动保持一致。

> **Warning**
>
> 如果一次全新的多副本尝试被拆除，被删除的表可能留下孤立的 `/clickhouse/tables/...` ZooKeeper 路径，导致重试时出现 `REPLICA_ALREADY_EXISTS`。由于全新安装没有需要保留的数据，恢复只需在重新运行前清除这些孤立路径——[ClickHouse Zookeeper Metadata Loss](#clickhouse-zookeeper-元数据丢失) 中完整的副本恢复重建用于恢复现有数据，此处并不需要。

### schema 完好但 Liquibase changelog 丢失

#### 问题描述

`opik` 的全部表都在，应用数据也完好，但 Liquibase changelog 表（`default.DATABASECHANGELOG`）为空或缺少行。此时新启动的 `opik-backend` 副本会把每个迁移都视为待执行，并针对已存在的表重放，失败并报如下错误：

```
Code: 15. DB::Exception: Cannot add column `created_by`: column with this name already exists. (DUPLICATE_COLUMN)
```

**症状：**

* 现有部署且有真实数据；schema 看起来完整
* 新副本或滚动更新失败并报 `Init:CrashLoopBackOff`，而已运行的副本继续提供服务
* 迁移错误表明对象**已存在**，而不是缺失
* `SELECT count() FROM default.DATABASECHANGELOG` 返回 0，或远少于迁移文件数量的行数

#### 原因

这通常发生在恢复了数据却未恢复记账信息的恢复操作之后——例如删除并重建卷时，从备份恢复了 `opik.*` 表，却没有恢复存放 changelog 的 `default` 数据库。

Liquibase 完全依据 changelog 表决定要运行什么。没有行时，它断定从未应用过任何内容，并从第一个 changeset 开始。针对已包含这些迁移的 schema 重放迁移并不安全：早期 changeset 会添加已存在的列，而后期 changeset 会将表转换为 `ReplicatedMergeTree` 并在它们之间移动分区。迁移无法通过编辑来使重放变得安全——一旦发布，changeset 即不可变，因为修改它会改变其 checksum，所有已迁移的部署届时都会拒绝启动。

因此修复方式是修复这份账本，而不是重新运行迁移。

#### 解决方案

重新基线化 changelog：将待执行的 changeset 记录为已应用，**而不实际执行它们**。Opik 在后端镜像中提供了用于此目的的脚本。

> **Warning**
>
> 仅在 schema 确实与 changelog 匹配时才这样做。重新基线化是在断言「到此处为止的一切都已应用」——如果某个迁移确实未运行，它会被标记为完成而永远不会再运行，使 schema 永久落后于一份声称已完成的账本。
>
> 「与 changelog 匹配」不只是表存在。继续之前，请确认以下全部条件：
>
> * 你正在使用的镜像版本与 schema 迁移到的版本一致。用**更新**的 jar 重新基线化，会将该版本额外的迁移标记为已应用却未执行。
>
> * 待执行列表中的每个 changeset 都对应一个已存在的对象——抽查最近的几个，而不仅是第一个。
>
> * 对于多副本集群上的 ClickHouse（`dbAnalytics`，默认），检查**每一个**副本，而不只是你连接的那个。部分恢复的副本在表层面上可能看起来完整，而其复制表却是陈旧的。`system.replicas` 只反映你连接的节点，因此请以集群范围查询：
>
>   ```sql wordWrap
>   -- Any replica that cannot accept writes is not settled.
>   SELECT hostName() AS host, database, table, is_readonly, absolute_delay
>   FROM clusterAllReplicas('{cluster}', system.replicas)
>   WHERE database = '<database_name>' AND is_readonly;
>
>   -- A stuck queue entry means replication is not merely behind, it is failing.
>   SELECT hostName() AS host, database, table, type, num_tries, last_exception
>   FROM clusterAllReplicas('{cluster}', system.replication_queue)
>   WHERE database = '<database_name>' AND num_tries > 10;
>   ```
>
>   替换 `{cluster}`（你的集群宏）和 `<database_name>`（你的 `ANALYTICS_DB_DATABASE_NAME`，默认为 `opik`）；在单节点安装中，去掉 `clusterAllReplicas(...)` 包装并直接查询 `system.replicas`。**两个查询都应返回零行。** 单独的 `absolute_delay` 非零是正常的复制滞后，并不构成停止的理由——重要的是没有副本处于只读状态，也没有队列条目在反复失败。
>
> * 对于 MySQL（`--database db`），没有可检查的复制视图——请改为确认待执行 changeset 所指的表和列已存在，且部署未被升级到你正在恢复的 schema 之上。
>
> 如果其中任何一项不确定，请停止，并从同版本的备份中恢复 changelog。`--yes` 跳过的是提示，而不是这些检查——仅可在已执行过这些检查的 runbook 中使用它。
>
> 对于 ClickHouse，脚本自身会强制执行上述检查的粗略版本：它统计分析数据库中的表数量，当 schema 显然未建立时（空数据库或几乎为空却对应完整的待执行列表）会拒绝，包括在 `--yes` 下。这能捕获最坏情况——对一个完全没有 schema 的数据库重新基线化——但无法判断上面更细的条件，例如陈旧的副本或更新的 jar。请将其视为兜底，而非检查清单的替代。

在 `opik-backend` 容器中获取 shell，位于其工作目录（`/opt/opik`）。

如果仍有副本在运行（通常情况——现有 Pod 继续提供服务，只有**新** Pod 失败），则 exec 进入它。如果**每个**副本都处于 `CrashLoopBackOff`，就没有可 exec 的目标；请改为从同一镜像启动一次性容器，以便 jar 与已部署的 schema 版本匹配。

在 Kubernetes 上：

```bash wordWrap
NS=<your namespace>

# Take the image from the failing deployment rather than using a floating tag —
# the recovery must run against the version the schema was migrated to.
IMAGE=$(kubectl get deploy opik-backend -n "$NS" \
  -o jsonpath='{.spec.template.spec.containers[0].image}')

# --image is required by kubectl even though the override also sets it, so both
# read from $IMAGE to keep them from drifting apart.
kubectl run opik-rebaseline --rm -it --restart=Never -n "$NS" \
  --image="$IMAGE" \
  --overrides="$(cat <<JSON
{"spec":{"containers":[{"name":"opik-rebaseline","image":"$IMAGE","command":["bash"],"stdin":true,"tty":true,
  "envFrom":[{"secretRef":{"name":"<your opik-backend secret>"}},{"configMapRef":{"name":"<your opik-backend configmap>"}}]}]}}
JSON
)"
```

在 Docker Compose 上：

```bash wordWrap
docker compose run --rm --entrypoint bash opik-backend
```

在 Compose 上，服务已经固定了其镜像，因此那里无需额外步骤。

> **Warning**
>
> `envFrom` 传递环境变量，但不传递文件。如果你的部署对 MySQL 或 ClickHouse 终止 TLS——任何设置
> `MYSQL_TRUSTSTORE_URL` / `MYSQL_CLIENTSTORE_URL` 的情况，或依赖 chart 的 `ca-cert-injection`
> init 容器——一次性 Pod 将在没有这些证书的情况下启动，并在到达重新基线化之前连接失败。请将现
> 有 spec 中的相关 `volumes`、`volumeMounts` 和 init 容器
> （`kubectl get deploy opik-backend -n "$NS" -o yaml`）一并复制到 overrides 中。Exec 进入幸存的
> 副本可完全避免此问题，因此只要有一个可用就优先这样做。

在不写入任何内容的情况下预览将要发生的变更：

```bash wordWrap
./rebaseline_db_changelog.sh --dry-run
```

这会打印待执行的 changeset。请确认它们对应数据库中已存在的 schema 对象。

重新基线化分析 changelog：

```bash wordWrap
./rebaseline_db_changelog.sh
```

脚本会再次显示待执行列表、请求确认、将 changeset 记录为已应用，并重新运行状态检查，以便你看到账本现在已干净。只写入 changelog 行——不执行任何 DDL，也不触碰任何数据。

重启失败的副本。它们现在会跳过已记录的 changeset，而不是重放。

在自动化 runbook 中传入 `--yes` 可跳过确认提示；schema 检查仍会运行，仍会中止。

`--database db` 会重新基线化 MySQL（state）changelog 而不是 ClickHouse（analytics）changelog。后端镜像中没有 MySQL 客户端，因此那里无法运行 schema 检查，脚本会拒绝执行，除非你添加 `--force-unverified`，该参数表示你已自行确认了 schema。同一标志会覆盖所有 ClickHouse 检查：无法连接服务器的探测，以及针对你已确认处于最新状态的 schema 报告表数量异常偏低的探测。只有在按上述检查清单逐一处理后才使用它——它把拒绝执行变回静默损坏的路径。

`--config` 同理。重新基线化通过你传入的配置文件连接，而 schema 检查读取 `ANALYTICS_DB_MIGRATIONS_*` 环境变量——这些只对随附的 `config.yml` 描述同一个数据库，后者正是从这些变量解析的。使用其他配置时，检查可能验证的是与被写入的数据库不同的数据库，因此脚本会拒绝执行，除非你添加 `--force-unverified`。

这些拒绝都不适用于 `--dry-run`，它只报告而不写入，因此无需验证：它在任一数据库上打印待执行的 changeset 后退出，且从不为统计表数量而访问 ClickHouse。这正是上述检查步骤在无法验证 schema 的 MySQL 上可行的原因。

如果你希望直接运行底层命令，以下是脚本驱动的 Dropwizard 迁移命令：

```bash wordWrap
java -jar opik-backend-$OPIK_VERSION.jar dbAnalytics status --verbose config.yml
java -jar opik-backend-$OPIK_VERSION.jar dbAnalytics fast-forward --all config.yml
```

> **Warning**
>
> 第二条命令是**无保护的写入**。单独运行它执行重新基线化，但没有脚本的任何防护：没有 schema 检查（因此它会乐于针对空数据库把每个迁移都标记为已应用）、没有确认提示、不重新检查在你阅读期间待执行集合是否发生变化，之后也不验证账本确实干净、schema 未被触碰。请优先使用脚本；仅在无法运行脚本时才使用这些命令，并先按上述检查清单逐一处理。

> **Info**
>
> `fast-forward --all` 即 Liquibase 的 `changelogSync`——它将每个待执行 changeset 标记为已应用而不执行。从**同版本**部署的备份恢复 changelog 也可行，但重新基线化无需备份，也避免了从不同 schema 版本导入账本的风险。

#### 预防

在 ClickHouse 备份中包含 `default` 数据库，而不仅是 `opik`。changelog 表很小，但缺少它的恢复会使部署无法启动新副本。

### ClickHouse Zookeeper 元数据丢失

#### 问题描述

如果 Zookeeper 丢失了 ClickHouse 表的元数据路径，你会在 ClickHouse 日志中看到协调异常，也可能在 opik-backend 服务日志中看到。这些错误表明 Zookeeper 找不到表元数据路径。

**症状：**

ClickHouse 日志中出现错误信息并传播到 opik-backend 服务：

```
Code: 999. Coordination::Exception: Coordination error: No node, path /clickhouse/tables/0/default/DATABASECHANGELOG/log. (KEEPER_EXCEPTION)
```

这表明 Zookeeper 已丢失一个或多个 ClickHouse 表的元数据路径。

#### 解决步骤

按照以下步骤在 Zookeeper 中恢复 ClickHouse 表元数据：

##### 1. 清理 Zookeeper 路径（如需要）

如果 Zookeeper 中仅部分表路径缺失，你需要手动删除现有路径。连接到 Zookeeper Pod 并使用 Zookeeper CLI：

```bash wordWrap
# Connect to Zookeeper pod
kubectl exec -it cometml-production-opik-zookeeper-0 -- zkCli.sh -server localhost:2181

# Delete all ClickHouse table paths
deleteall /clickhouse/tables
```

> **Warning**
>
> **警告**：此操作会移除 Zookeeper 中的所有表元数据。请谨慎操作。

##### 2. 重启 ClickHouse

重启 ClickHouse Pod，使其意识到 Zookeeper 已不再拥有元数据：

```bash wordWrap
kubectl rollout restart statefulset/chi-opik-clickhouse-cluster-0-0
```

##### 3. 恢复副本定义

连接到第一个 ClickHouse 副本，为每张表恢复副本定义：

```bash wordWrap
# Connect to the first ClickHouse replica
kubectl exec -it chi-opik-clickhouse-cluster-0-0-0 -- clickhouse-client
```

> **Warning**
>
> **重要**：Opik 的 schema 名通常是 `opik`，但可能因安装而异。继续之前，请在 ClickHouse 中运行 `SHOW DATABASES;` 并识别 Opik 数据库，以确认你的 schema 名。在所有后续命令中使用该数据库名。

为每张表运行 `SYSTEM RESTORE REPLICA` 命令：

```sql wordWrap
-- Restore system tables
SYSTEM RESTORE REPLICA default.DATABASECHANGELOG;
SYSTEM RESTORE REPLICA default.DATABASECHANGELOGLOCK;

-- Verify your Opik database name
SHOW DATABASES;

-- List all Opik tables (replace 'opik' with your actual schema name if different)
USE opik;
SHOW TABLES;

-- Restore each Opik table
SYSTEM RESTORE REPLICA opik.attachments;
SYSTEM RESTORE REPLICA opik.automation_rule_evaluator_logs;
SYSTEM RESTORE REPLICA opik.comments;
SYSTEM RESTORE REPLICA opik.dataset_items;
SYSTEM RESTORE REPLICA opik.experiment_items;
SYSTEM RESTORE REPLICA opik.experiments;
SYSTEM RESTORE REPLICA opik.feedback_scores;
SYSTEM RESTORE REPLICA opik.guardrails;
SYSTEM RESTORE REPLICA opik.optimizations;
SYSTEM RESTORE REPLICA opik.project_configurations;
SYSTEM RESTORE REPLICA opik.spans;
SYSTEM RESTORE REPLICA opik.traces;
SYSTEM RESTORE REPLICA opik.trace_threads;
SYSTEM RESTORE REPLICA opik.workspace_configurations;
```

> **Info**
>
> **注意**：确切的表列表可能因 Opik 版本而异。使用 `SHOW DATABASES;` 或 `\d` 命令列出数据库中的所有表，并逐一恢复。

##### 4. 再次重启 ClickHouse

再次重启 ClickHouse，以确保它：

* 重新建立与 Zookeeper 的连接
* 验证并同步新恢复的元数据
* 自动恢复正常的复制操作

```bash wordWrap
kubectl rollout restart statefulset/chi-opik-clickhouse-cluster-0-0
```
##### 5. 验证恢复情况

重启完成后，验证副本状态是否健康：

```sql wordWrap
-- Check table creation
SHOW CREATE TABLE opik.attachments;

-- Verify replica status
SELECT table, is_readonly, replica_is_active, zookeeper_exception
FROM system.replicas;
```

**预期结果：**

* `is_readonly = 0`（表可写入）
* `replica_is_active = 1`（副本处于活动状态）
* `zookeeper_exception = ''`（无异常）

你也可以从 Zookeeper 一侧进行验证：

```bash wordWrap
# Connect to Zookeeper CLI
kubectl exec -it cometml-production-opik-zookeeper-0 -- zkCli.sh -server localhost:2181

# List tables (example path - adjust for your database name)
ls /clickhouse/tables/0/<database_name>/<table_name>
```

### ClickHouse `TOO_MANY_PARTS` 错误与卡住的合并

#### 问题描述

在持续的高吞吐数据写入下，Span/Trace 批量插入可能开始返回 HTTP 500，同时 ClickHouse 拒绝接收新的 part：

```
Code: 252. DB::Exception: Too many parts (N) in table 'opik.spans'.
Merges are processing significantly slower than inserts:
While executing WaitForAsyncInsert. (TOO_MANY_PARTS)
```

调用 `POST /api/v1/private/spans/batch`（或 `/traces/batch`）的客户端会收到 500。该表的活动 part 数量已超过 ClickHouse 的 `parts_to_throw_insert` 阈值（默认 `3000`）且没有下降。

**症状：**

* Span/Trace 批量端点返回 500；opik-backend 日志中出现 `TOO_MANY_PARTS`（`Code: 252`）
* `spans` 和/或 `traces` 的活动 part 数量很高且仍在增长
* 若持续存在，opik-backend 的 ClickHouse 连接池可能被耗尽（`ConnectionRequestTimeoutException`），进一步放大影响

> **信息**
>
> 该异步插入行为适用于**所有**由 ClickHouse 支撑的写入 —— 包括单条创建/更新调用以及批量端点，也涵盖其他实体（反馈分数、数据集条目、实验等）—— 因为该设置位于连接上。Span 和 Trace（尤其是**批量**端点）产生的数据量远超其他，因此最先触及阈值；下文的调优适用于全局。

> **警告**
>
> 该错误有**两种截然不同的根因**，需要不同的修复方式。采取任何操作前务必先运行下文的诊断 —— 一种情况的恢复手段对另一种无效。

> **信息**
>
> 生产环境的 Opik 将 ClickHouse 作为复制集群运行，因此以下命令使用集群范围的形式并包含两个占位符：`{cluster}`（集群宏）和 `<database_name>`（分析 schema —— 默认 `opik`，通过 `ANALYTICS_DB_DATABASE_NAME` 设置）。运行前请替换为你自己的值 —— 可用 `SELECT * FROM system.macros` 和 `SHOW DATABASES` 找到它们。在单节点安装中，去掉 `clusterAllReplicas(...)` 包装（直接查询 `system.*` 表）以及 `ON CLUSTER '{cluster}'` 子句。

#### 先诊断

```sql wordWrap
-- Active parts per node and table: is the count high and growing?
SELECT hostName() AS host, table, count() AS active_parts
FROM clusterAllReplicas('{cluster}', system.parts)
WHERE active AND database = '<database_name>'
GROUP BY host, table ORDER BY active_parts DESC;

-- Is a merge stuck? Look for a queue entry with a rising num_tries and a repeating exception.
SELECT hostName() AS host, database, table, type, num_tries, new_part_name, last_exception
FROM clusterAllReplicas('{cluster}', system.replication_queue)
WHERE database = '<database_name>'
ORDER BY num_tries DESC;

-- How many merges are actually running per node vs. the pool size?
SELECT hostName() AS host, count() AS running_merges
FROM clusterAllReplicas('{cluster}', system.merges)
GROUP BY host;

-- Replica health (rules out the ZooKeeper-metadata-loss scenario below).
SELECT hostName() AS host, table, is_readonly, replica_is_active, zookeeper_exception
FROM clusterAllReplicas('{cluster}', system.replicas);
```

* **原因 A —— 碎片化（合并跟不上）。** 合并正常且快速完成，`running_merges` 处于健康水平，但 part 的创建速度快于合并速度。`system.replication_queue` 中没有卡住且 `num_tries` 很高的条目。这由高并发下的异步插入刷新频率导致。
* **原因 B —— 某个卡住的合并阻塞了队列。** `running_merges` 接近于零（尽管 `background_pool_size` 很大），且某个 `replication_queue` 条目有着很高并不断攀升的 `num_tries` 和重复出现的 `last_exception` —— 常见的是针对损坏/缺失源 part 文件的 `Code: 76 ... CANNOT_OPEN_FILE`。这个有毒条目会卡死调度器，使其他合并不再发生，part 也无法消减，与 CPU 或磁盘无关。

> **信息**
>
> 如果 `system.replicas` 显示 `Code: 999 / KEEPER_EXCEPTION / No node`，那是另一个问题 —— 请参阅 [ClickHouse Zookeeper 元数据丢失](#clickhouse-zookeeper-元数据丢失)。`SYSTEM RESTORE REPLICA` 用于该场景，**不会**清除卡住的合并。

#### 原因 A 的解决方案 —— 调整异步插入

Opik 在 **ClickHouse 连接** 上应用其异步插入设置（通过 `ANALYTICS_DB_QUERY_PARAMETERS` 中的 `custom_http_params`），因此这些设置对每次插入都生效。随附的默认值更偏向新鲜度而非批量化：

```
async_insert=1
wait_for_async_insert=1
async_insert_busy_timeout_min_ms=100
async_insert_busy_timeout_max_ms=250
async_insert_use_adaptive_busy_timeout=1
```

在 `async_insert=1` 下，每次服务端刷新都会成为一个新的 part。较短的 busy-timeout 窗口（100–250 ms）意味着频繁刷新，在高并发下会产生大量小 part，合并必须跟上。

> **警告**
>
> 由于 Opik 将 busy-timeout 设置固定在连接上，在 ClickHouse 的**服务端 profile 或用户设置**中调整 `async_insert_busy_timeout_*` **不会生效** —— 连接上的值优先。请改为通过 Opik 配置修改（见下文）。

为减少高吞吐部署中的碎片化，可通过以下 opik-backend 环境变量扩大刷新窗口（更少、更大的 part）：

```bash wordWrap
ANALYTICS_DB_ASYNC_INSERT_BUSY_TIMEOUT_MAX_MS=2000   # ceiling of the adaptive flush window (ms); e.g. 1000–3000
ANALYTICS_DB_ASYNC_INSERT_BUSY_TIMEOUT_MIN_MS=1000   # floor of the adaptive flush window (ms); keep below max
ANALYTICS_DB_ASYNC_INSERT_MAX_DATA_SIZE=52428800     # buffered bytes that force a flush; larger = fewer parts
```

> **信息**
>
> 这些环境变量在设置时生效 —— 它会覆盖你 `ANALYTICS_DB_QUERY_PARAMETERS` 链中的值，若链中缺失则被添加 —— 未设置时保持你的值不变。未设置时，busy-timeout 相关开关回退到随附链的默认值（100 / 250 ms），`async_insert_max_data_size` 则回退到你的 ClickHouse 服务端/用户 profile 值（Opik 不会固定它）。要修改其他任何连接设置，请覆盖整个 `ANALYTICS_DB_QUERY_PARAMETERS` 字符串，保留所有现有键并只调整你需要的部分。

扩大刷新窗口会牺牲少量写入延迟和缓冲区内存 —— 行最多在 `max_ms` 之后才可查询 —— 换取大幅减少的 part 数量，这对高吞吐的可观测性数据是划算的。在持续高负载下，刷新本身就由大小触发，因此额外延迟大多落在较空闲的时段。修改这些设置后，重启 opik-backend 并观察活动 part 数量和 `system.asynchronous_inserts`，在 1000–3000 ms 之间按需调节 `max_ms`。新的插入碎片会更少；已有积压仍需通过合并消化（一旦插入速率不再超过合并速率，就会消化完）。

> **警告**
>
> 由于写入是同步的（`wait_for_async_insert=1`），更高的 `max_ms` 也会提高批量端点及创建/更新端点的最坏响应时间。请确保客户端请求超时明显大于 `max_ms`：官方 Opik SDK 已使用较宽松的读取超时，因此典型值安全，但自定义或直接使用 HTTP 的客户端应检查并在必要时增大，以免调用方在成功插入返回之前就超时。

#### 原因 B 的解决方案 —— 解除卡住的合并

从侵入性最小到最大逐步操作：抬高阈值（步骤 1）和诊断（步骤 2–3）是非破坏性的；`DETACH`（步骤 4）可恢复但会影响数据；ZooKeeper 编辑（步骤 6）是最后的手段。请针对诊断标记的表执行命令 —— 将 `<table>` 替换为 `spans` 或 `traces`。

**立即恢复写入（可逆，无数据丢失）。** 临时提高抛出阈值，使插入在修复根因期间能够成功：

```sql wordWrap
ALTER TABLE <database_name>.<table> ON CLUSTER '{cluster}' MODIFY SETTING parts_to_throw_insert = 20000, parts_to_delay_insert = 20000;
```

在 Distributed 部署中，应针对底层各分片的 ReplacingMergeTree 表，而非 Distributed 代理表。这是安全、可逆的临时措施 —— 不会删除数据 —— 待积压消化后恢复默认值即可。

**确认副本健康**（`is_readonly = 0`、`replica_is_active = 1`、`zookeeper_exception = ''`）。若看到 Keeper 的 `No node` 错误，请转至 [ClickHouse Zookeeper 元数据丢失](#clickhouse-zookeeper-元数据丢失)。

**从 `system.replication_queue.last_exception` 的值中找出失败的合并及其损坏的源 part**（`CANNOT_OPEN_FILE` 消息会指出有问题的 part 目录）。

**尝试恢复损坏的源 part。** 若某个 part 在其他副本上仍然完好，`DETACH` 本地损坏的副本（绝不要 `DROP`）—— ClickHouse 随后会从健康副本重新获取好的副本，从而让被阻塞的合并完成。被分离的 part 会保留在表的 `detached/` 目录下。

```sql wordWrap
ALTER TABLE <database_name>.<table> DETACH PART 'all_1_100_5';
-- repeat for each corrupt part named in the exception
```

> **警告**
>
> 会影响数据的专家级操作 —— 请在具备 ClickHouse 专业知识的情况下执行。在 `ReplicatedMergeTree` 上，排队的合并条目按名称引用其源 part，因此 `DETACH` 本身**不会**移除该条目：只有当该 part 在其他位置完好且可重新获取时它才有帮助。如果该 part 在**所有**副本上均已损坏，就无处可重新获取 —— 条目会持续重试，你必须继续执行步骤 6 来清除它（同时移除该 part 也会删除其行，对可观测性数据而言是一个小的、有界的窗口）。始终使用 `DETACH`（可恢复），绝不要 `DROP`。

**重新检查队列。** 如果卡住的条目已消失且合并恢复，积压会自行消化。`SYSTEM RESTART REPLICA <database_name>.<table>` 可以帮助节点重新读取其队列。

**最后手段 —— 从 ZooKeeper 移除卡住的队列条目。** 当重新获取/`DETACH` 无法清除它时（步骤 4–5），直接移除这个有毒条目是可靠的修复方式 —— 但它很危险，因此只在完成 4–5 之后执行，最好有 ClickHouse 专业知识在手。在**每个**副本路径下删除特定的卡住的 `queue-XXXXXXXXXX` 节点，然后重启各副本：

```
/clickhouse/tables/<shard>/<database_name>/<table>/replicas/<replica>/queue/queue-XXXXXXXXXX
```

> **警告**
>
> 直接编辑 ZooKeeper 很危险，若删除了错误的节点可能破坏复制。只删除确切卡住的条目，且需在所有副本上执行，并尽可能优先采用上文的 `DETACH PART` 方式。

**验证恢复并回滚。** 观察活动 part 数量下降，然后恢复 `parts_to_throw_insert` / `parts_to_delay_insert` 的默认值。

> **信息**
>
> **无法清除卡住合并的操作：** 单独使用 `SYSTEM RESTART REPLICA`（它只会重置 `num_tries` 并重试同一条目）、`SYSTEM STOP/START MERGES`（条目在暂停后仍存在）以及 `KILL MUTATION`（合并不是 mutation）。请改用 `DETACH PART` 方式。

#### 预防

* **高吞吐写入：** 在扩大写入规模之前提高 `async_insert_busy_timeout_max_ms`（见上文原因 A），并监控 part 数量。
* **ClickHouse 大版本升级：** 在滚动升级复制表期间，副本可能短暂变为只读，这可能导致 part 文件不一致并调度一个稍后失败的合并。升级期间请暂停或限制写入，并在恢复写入**之前**确认所有副本健康（`system.replicas`）且 `system.replication_queue` 干净。
* **监控：** 针对每张表的集群范围活动 part 数量以及 `system.replication_queue` 中 `num_tries` 不断上升的条目设置告警，以便在卡住的合并演变为 `TOO_MANY_PARTS` 之前捕获它。

### 升级后 MinIO 无法启动：数据卷归 root 所有

> **信息**
>
> 本节适用于 **Docker Compose** 部署。Helm 与 Kubernetes 部署不受影响：Helm chart 一直以 `1001:1001`（并带 `fsGroup: 1001`）运行 MinIO，因此其 PVC 从未存放过归 root 所有的数据。

#### 问题描述

升级 Opik 后，MinIO 容器立即退出。其日志报告对 `/data` 的写入失败，并标注为可能的硬件故障：

```
Error: unable to rename (/data/.minio.sys/tmp -> /data/.minio.sys/tmp-old/...) file access denied, drive may be faulty, please investigate
FATAL Unable to initialize backend: Unable to write to the backend
```

磁盘并未故障，也没有数据丢失。

#### 原因

Opik 2.2.80 将 MinIO 迁移到以非 root 用户（`1001:1001`）运行的加固镜像。更早的版本以 root 运行 MinIO，因此由它们创建的 `minio-data` 卷归 root 所有，而非 root 进程无法写入。

从 Opik 2.2.101 起，Docker Compose 栈包含一个 `minio-init` 服务，它在 MinIO 启动前将卷的所有者改为 `1001:1001`，因此每次启动都会自动修复该卷。只会在 2.2.80 到 2.2.100 版本中看到此错误，或者在使用缺少该服务的自定义 compose 文件时遇到。

MinIO 自身的 `HINT` 建议执行 `sudo chown -R minio. <path>`，但此处不适用：它指定的是容器内路径，以及你的主机上并不存在的用户。

#### 解决方案

升级到 Opik 2.2.101 或更高版本并照常启动 —— `minio-init` 会修复该卷，MinIO 会在数据完好的情况下启动。

如果无法升级，请手动更改卷的所有者：

#### 停止栈

```bash wordWrap
./opik.sh --stop
```

在 Windows 上使用 `.\opik.ps1 --stop`。如果你用纯 `docker compose` 运行 Opik，请按你惯常的方式停止，例如 `docker compose -p <project> -f deployment/docker-compose/docker-compose.yaml down`。本页中的 `docker` 命令在所有平台上均相同。

#### 查找卷名

```bash wordWrap
docker volume ls --filter label=com.docker.compose.volume=minio-data --format '{{.Name}}\t{{.Label "com.docker.compose.project"}}'
```

这会列出每个 Opik MinIO 卷及其所属的 Compose 项目，无论栈是否正在运行。选择你所用栈对应的那个：`opik.sh` 将其项目命名为 `opik-<checkout directory>`，因此默认位于 `opik/` 的安装会得到 `opik-opik_minio-data`。下一步将其称为 `<volume>`。

#### 更改卷的所有者

```bash wordWrap
docker run --rm -v <volume>:/data alpine chown -R 1001:1001 /data
```

这只会更改所有权。卷中存储的任何内容都不会被修改或删除。

#### 再次启动 Opik

```bash wordWrap
./opik.sh
```

或在 Windows 上使用 `.\opik.ps1`，或使用与运行它时相同的 `docker compose -p <project> … up -d`。

> **警告**
>
> 不要为了绕过该错误而删除卷。删除 `minio-data` 会丢弃其中存储的所有附件，而 `./opik.sh --clean` 更进一步 —— 它会删除**所有** Opik 数据卷，包括 ClickHouse 和 MySQL。更改卷的所有者即可在不丢失数据的情况下解决问题。

## 诊断命令

### 连接 ClickHouse

直接连接 ClickHouse pod 进行诊断：

```bash wordWrap
# Connect to first replica
kubectl exec -it chi-opik-clickhouse-cluster-0-0-0 -- clickhouse-client

# Connect to second replica (if running multiple replicas)
kubectl exec -it chi-opik-clickhouse-cluster-0-1-0 -- clickhouse-client
```

### 连接 Zookeeper

直接连接 Zookeeper pod：

```bash wordWrap
# Connect to Zookeeper pod
kubectl exec -it cometml-production-opik-zookeeper-0 -- bash

# Run Zookeeper client commands
zkCli.sh -server localhost:2181
```

常用 Zookeeper 命令：

```bash wordWrap
# List tables in Zookeeper
kubectl exec -it cometml-production-opik-zookeeper-0 -- \
  zkCli.sh -server localhost:2181 ls /clickhouse/tables/0/opik

# Remove a specific table from Zookeeper
kubectl exec -it cometml-production-opik-zookeeper-0 -- \
  zkCli.sh -server localhost:2181 \
  deleteall /clickhouse/tables/0/opik/optimizations
```

## 预防与最佳实践

为避免 Zookeeper 元数据丢失问题：

1. **定期备份**：对 ClickHouse 数据实施定期备份。详情请参阅 [Advanced ClickHouse Backup](backup.md) 指南。

2. **监控**：为 Zookeeper 健康状况和 ClickHouse 副本状态设置监控。对 `system.replicas` 中的 `zookeeper_exception` 设置告警。

3. **资源分配**：确保 Zookeeper 拥有足够的资源（CPU、内存、磁盘）以可靠地维护元数据。

4. **持久化存储**：为 Zookeeper 使用持久卷，以防 pod 重启期间数据丢失。

5. **副本校验**：定期使用上文的诊断查询检查副本状态。

6. **升级前查看变更日志**：在升级部署之前，查看 [self-host 变更日志](changelog.md) 中的破坏性变更和关键变更。

7. **备份 Liquibase 账本**：在备份 `opik` 的同时，将 ClickHouse 的 `default` 数据库纳入备份。它存放 Liquibase 的 `DATABASECHANGELOG` 表 —— 迁移账本，与上文的 [self-host 变更日志](changelog.md) 页面无关；若在没有它的情况下恢复数据，部署将无法启动新的副本。请参阅 [Schema 完好但 Liquibase 变更日志丢失](#schema-完好但-liquibase-changelog-丢失)。

## 获取帮助

如果按照本指南操作后问题仍然存在：

1. 查看 [Opik GitHub Issues](https://github.com/comet-ml/opik/issues) 中是否有类似问题
2. 查看 ClickHouse 和 Zookeeper 日志以获取更多错误详情
3. 在 GitHub 上提交新 issue，并附上：
   * **Opik 版本**：
     * 后端版本（opik-backend）
     * 前端版本（opik-frontend）
     * Helm chart 版本（若通过 Helm 部署）
   * ClickHouse 版本
   * Zookeeper 版本
   * 所有服务的错误日志（ClickHouse、Zookeeper、opik-backend）
   * 复现该问题所采取的步骤