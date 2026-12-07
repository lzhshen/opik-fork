> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# ClickHouse 冷层迁移

> **Important:** 如果你正在使用或考虑 Opik 或 Comet 的企业版，请联系 [Sales@comet.com](mailto:Sales@comet.com) 获取企业版部署文档。

Opik 的 ClickHouse 可以使用分层存储策略：热数据放在本地磁盘，冷数据放在 S3，并由本地读穿透缓存作为前置。启用冷层时，Helm chart 会运行一个迁移 Job，使这一转换安全且自动完成。这在运行**多个 ClickHouse 副本**的集群上最为重要，否则启用冷层可能会让某个副本卡住数分钟。

> **注意**
>
> 本页介绍如何在已有的多副本集群上启用冷层。关于一般性地运行多个 ClickHouse 副本——包括全新 HA 部署所需的两阶段安装——请参阅 [扩展 Opik](scaling.md#副本策略)。

## 为什么需要这一机制

启用冷层会生成一个新的 ClickHouse `storage.xml`，其中引用了缓存路径（默认为 `/var/cache/clickhouse_s3`）。在多副本集群上，ClickHouse operator 可能在重建该 Pod 的 StatefulSet 以添加缓存卷和挂载**之前**，就把新配置推送到该 Pod。此时 Pod 启动会失败：

```
mkdir /var/cache/clickhouse_s3: Permission denied
```

Pod 会进入 `CrashLoopBackOff`，并在 operator 重建 StatefulSet 后自行恢复——但这种被动恢复每个副本大约需要 7 分钟。迁移 Job 将这一恢复过程自动化，使冷层启用能快速完成，无需人工干预。

## 升级说明

要启用冷层，请设置 `clickhouse.tieredStorage.enabled: true`，并在 `clickhouse.tieredStorage` 下提供冷桶配置：

```yaml wordWrap
clickhouse:
  tieredStorage:
    enabled: true
    cold:
      s3:
        endpoint: "https://<bucket>.s3.<region>.amazonaws.com"
        region: "<region>"
```

只要启用冷层，迁移 Job 就会自动运行。它由以下配置控制：

```yaml wordWrap
clickhouse:
  tieredStorage:
    coldTierMigration:
      enabled: true
```

> **注意**
>
> `coldTierMigration.enabled` 默认为 `true`，因此升级一个**已经**将 `clickhouse.tieredStorage.enabled` 设为 `true` 的 release 时，会在下次升级时自动激活该 Job，无需你做任何操作。它只在冷层启用时才会实际执行工作，并且当每个副本都已具备缓存卷时属于空操作——因此跨版本升级时可以放心保持开启，不过它会给 release 增加一个 post-upgrade hook。由于它只会重启 operator（绝不会删除 ClickHouse StatefulSet、Pod 或数据），对已有 release 是安全的。若要退出迁移但**不**关闭冷层：
>
> ```yaml wordWrap
> clickhouse:
>   tieredStorage:
>     coldTierMigration:
>       enabled: false
> ```

> **警告**
>
> 迁移 Job 的作用域限定在 release 所在的命名空间，因此它**与 `altinity-clickhouse-operator.namespaceOverride` 不兼容**——在冷层开启（且 `coldTierMigration.enabled` 默认为 `true`）的情况下，若两者同时设置，chart 会在渲染阶段直接失败。请移除 `namespaceOverride`，或设置 `coldTierMigration.enabled: false` 并手动恢复。
>
> 这一点同样适用于 **`altinity-clickhouse-operator.nameOverride` / `fullnameOverride`**：该 Job 通过默认的 `app.kubernetes.io/name` 定位 operator，因此重命名过的子 chart 会导致重启被静默跳过。此时 chart 会在渲染阶段直接失败——请移除该 override，或设置 `coldTierMigration.enabled: false`。

### 迁移如何工作

迁移以 post-upgrade hook（或 ArgoCD `PostSync` hook）方式运行，并且**保留数据**。它通过重启 ClickHouse operator 来恢复集群——绝不会删除 ClickHouse StatefulSet、Pod 或数据：

#### 检测

检查是否还有 ClickHouse StatefulSet 缺少冷层缓存卷。若没有，Job 会作为空操作退出——仅处于滚动过程中的副本不算缺失，因此对已完成迁移的 release 进行常规升级不会重启 operator。

#### 重启 operator

重启 altinity ClickHouse operator 的 Deployment（`kubectl rollout restart`）。新的 operator 会从头重新 reconcile。不会删除任何 Pod。

#### 带缓存卷重建

在第一次 reconcile 时，新的 operator 会**连同**缓存卷一起重建每个 ClickHouse StatefulSet——受影响的 Pod 会重新挂载并恢复。

#### 等待就绪

等待直到每个 ClickHouse Pod 都处于 `Ready` 状态，且没有 StatefulSet 缺少缓存卷。

该 Job 本身只重启 operator——它绝不会删除 ClickHouse StatefulSet、Pod 或 PersistentVolumeClaim。恢复速度远快于 \~7 分钟/副本的被动自愈，尽管 operator 自身对受影响 StatefulSet 的重建仍可能短暂重启卡住的 Pod。

### 配置参考

所有键都在 `clickhouse.tieredStorage.coldTierMigration` 下：

| 配置项                                                             | 默认值                  | 说明                                                                                                                                                                                                   |
| ------------------------------------------------------------------ | ----------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `clickhouse.tieredStorage.coldTierMigration.enabled`               | `true`                  | 启用冷层时运行迁移。设为 `false` 可在不禁用冷层的情况下退出迁移。                                                                                                      |
| `clickhouse.tieredStorage.coldTierMigration.image`                 | `alpine/kubectl:1.35.0` | 迁移 Job 使用的镜像。                                                                                                                                                                              |
| `clickhouse.tieredStorage.coldTierMigration.pollTimeoutSeconds`    | `1200`                  | 本次运行的总时间预算（重启 operator，然后等待所有副本 Ready）。                                                                                                                             |
| `clickhouse.tieredStorage.coldTierMigration.activeDeadlineSeconds` | `1320`                  | Kubernetes 对该 Job 的硬性上限。必须大于 `pollTimeoutSeconds`。                                                                                                                                    |
| `clickhouse.tieredStorage.coldTierMigration.serviceAccountName`    | `""`                    | 使用外部管理的 ServiceAccount，而不是 chart 创建的那个。设置后，该账号必须已具备对 `statefulsets` 和 `pods` 的 `get/list/watch` 权限，以及对 operator Deployment 的 `get/patch` 权限。 |

> **警告**
>
> 迁移用的 ServiceAccount 仅被授予对 operator Deployment 的 `get`/`patch` 权限（通过 `resourceNames` 限定），外加对 StatefulSet 和 Pod 的只读访问。它无法删除任何 Pod。
>
> 注意 Role 和 RoleBinding 使用 `before-hook-creation`，因此当你之后设置 `coldTierMigration.enabled: false` 时它们**不会**被移除——它们会一直保留在集群上，直到手动删除。保持 `serviceAccountName` 为空以使用 chart 创建的、Job 作用域的账号；若自行提供，请使用专用的 ServiceAccount 而非共享账号，因为任何其他使用该账号的组件都会继承此 Role。

## 单副本集群

在单副本集群上，启用冷层会带来短暂的干扰，并会在约 6–7 分钟内自行恢复。迁移 Job 仍会运行，并以相同方式恢复该副本（重启 operator，使其带缓存卷重建 StatefulSet），通常比等待被动自愈更快。两种情况都无需操作。如果该副本已具备缓存卷，Job 就是空操作。

## 需要帮助？

如果在启用冷层时遇到问题，请查看[故障排查指南](troubleshooting.md)或联系支持。