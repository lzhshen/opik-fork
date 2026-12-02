> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Advanced clickhouse backup

# ClickHouse 备份指南

本指南介绍 Opik 的 Kubernetes 部署中适用于 ClickHouse 的两种备份方案：

1. **基于 SQL 的备份** - 使用 ClickHouse 原生的 `BACKUP` 命令配合 S3
2. **ClickHouse Backup Tool** - 使用专用的 `clickhouse-backup` 工具

## 概述

ClickHouse 备份对数据保护和灾难恢复至关重要。Opik 提供两种备份方式，各有优势：

* **基于 SQL 的备份**：简单，使用 ClickHouse 内置的备份功能
* **ClickHouse Backup Tool**：更高级，提供压缩和增量备份等额外功能

## 方案 1：基于 SQL 的备份（默认）

这是默认的备份方式，使用 ClickHouse 原生的 `BACKUP` 命令直接将备份写入 S3 兼容存储。

### 功能

* 使用 ClickHouse 内置的 `BACKUP ALL EXCEPT DATABASE system` 命令
* 直接上传至 S3，备份名称带时间戳
* 通过 CronJob 配置调度
* 同时支持 AWS S3 与 S3 兼容存储（如 MinIO）

### 配置

#### 基本设置

#### 使用 AWS S3 凭证

创建包含 S3 凭证的 Kubernetes secret：

```bash wordWrap
kubectl create secret generic clickhouse-backup-secret \
  --from-literal=access_key_id=YOUR_ACCESS_KEY \
  --from-literal=access_key_secret=YOUR_SECRET_KEY
```

然后配置备份：

```yaml wordWrap
clickhouse:
  backup:
    enabled: true
    bucketURL: "https://your-bucket.s3.region.amazonaws.com"
    secretName: "clickhouse-backup-secret"
    schedule: "0 0 * * *"
```

#### 使用 IAM 角色（AWS EKS）

对于 AWS EKS 集群，可以用 IAM 角色代替访问密钥：

```yaml wordWrap
clickhouse:
  serviceAccount:
    create: true
    name: "opik-clickhouse"
    annotations:
      eks.amazonaws.com/role-arn: "arn:aws:iam::ACCOUNT:role/clickhouse-backup-role"
  backup:
    enabled: true
    bucketURL: "https://your-bucket.s3.region.amazonaws.com"
    schedule: "0 0 * * *"
```

**必需的 IAM 策略：**

```json wordWrap
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "s3:*",
      "Resource": ["arn:aws:s3:::your-bucket", "arn:aws:s3:::your-bucket/*"]
    }
  ]
}
```

**信任关系策略：**

```json wordWrap
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": {
        "Federated": "arn:aws:iam::ACCOUNT:oidc-provider/oidc.eks.REGION.amazonaws.com/id/OIDCPROVIDERID"
      },
      "Action": "sts:AssumeRoleWithWebIdentity",
      "Condition": {
        "StringEquals": {
          "oidc.eks.REGION.amazonaws.com/id/OIDCPROVIDERID:sub": "system:serviceaccount:YOUR_NAMESPACE:opik-clickhouse",
          "oidc.eks.REGION.amazonaws.com/id/OIDCPROVIDERID:aud": "sts.amazonaws.com"
        }
      }
    }
  ]
}
```

#### 自定义备份命令

如有需要，可以自定义备份命令：

```yaml wordWrap
clickhouse:
  backup:
    enabled: true
    bucketURL: "https://your-bucket.s3.region.amazonaws.com"
    command:
      - /bin/bash
      - "-cx"
      - |-
        export backupname=backup$(date +'%Y%m%d%H%M')
        echo "BACKUP ALL EXCEPT DATABASE system TO S3('${CLICKHOUSE_BACKUP_BUCKET}/${backupname}/', '$ACCESS_KEY', '$SECRET_KEY');" > /tmp/backQuery.sql
        clickhouse-client -h clickhouse-opik-clickhouse --send_timeout 600000 --receive_timeout 600000 --port 9000 --queries-file=/tmp/backQuery.sql
```

### 备份流程

基于 SQL 的备份会：

1. 生成带时间戳的备份名称（格式：`backupYYYYMMDDHHMM`）
2. 执行 `BACKUP ALL EXCEPT DATABASE system TO S3(...)` 命令
3. 将除 `system` 数据库以外的所有数据库上传至 S3
4. 使用 ClickHouse 原生的备份格式

### 恢复流程

从基于 SQL 的备份恢复：

```bash wordWrap
# Connect to ClickHouse
kubectl exec -it deployment/clickhouse-opik-clickhouse -- clickhouse-client

# Restore from S3 backup
RESTORE ALL FROM S3('https://your-bucket.s3.region.amazonaws.com/backup202401011200/', 'ACCESS_KEY', 'SECRET_KEY');
```

## 方案 2：ClickHouse Backup Tool

ClickHouse Backup Tool 提供更高级的备份功能，包括压缩、增量备份和更好的恢复能力。

### 功能

* 支持压缩的高级备份管理
* 支持增量备份
* 备份操作的 REST API
* 更好的恢复能力
* 备份元数据与校验

### 配置

#### 启用备份服务器

```yaml wordWrap
clickhouse:
  backupServer:
    enabled: true
    image: "altinity/clickhouse-backup:2.7.4"
    port: 7171
    env:
      LOG_LEVEL: "info"
      ALLOW_EMPTY_BACKUPS: true
      API_LISTEN: "0.0.0.0:7171"
      API_CREATE_INTEGRATION_TABLES: true
```

#### 配置 S3 存储

为备份工具设置 S3 配置：

```yaml wordWrap
clickhouse:
  backupServer:
    enabled: true
    env:
      S3_BUCKET: "your-backup-bucket"
      S3_ACCESS_KEY: "your-access-key" # can be ignored when use role
      S3_SECRET_KEY: "your-secret-key"
      S3_REGION: "us-west-2"
      S3_ENDPOINT: "https://s3.us-west-2.amazonaws.com" # Optional: for S3-compatible storage
```

#### 使用 Kubernetes Secrets

使用 Kubernetes secrets 保存敏感数据：

（使用 IAM 角色时可以忽略）

```bash wordWrap
kubectl create secret generic clickhouse-backup-tool-secret \
  --from-literal=S3_ACCESS_KEY=YOUR_ACCESS_KEY \
  --from-literal=S3_SECRET_KEY=YOUR_SECRET_KEY
```

```yaml wordWrap
clickhouse:
  backupServer:
    enabled: true
    env:
      S3_BUCKET: "your-backup-bucket"
      S3_REGION: "us-west-2"
    envFrom:
      - secretRef:
          name: "clickhouse-backup-tool-secret"
```

### 使用备份工具

#### 创建备份

```bash wordWrap
# Port-forward to access the backup server
kubectl port-forward svc/chi-opik-clickhouse-cluster-0-0 7171:7171

# Create a backup
curl -X POST "http://localhost:7171/backup/create?name=backup-$(date +%Y%m%d-%H%M%S)"

# List available backups
curl "http://localhost:7171/backup/list"
```

#### 上传备份至 S3

```bash wordWrap
# Upload backup to S3
curl -X POST "http://localhost:7171/backup/upload/backup-20240101-120000"
```

#### 下载与恢复

```bash wordWrap
# Download backup from S3
curl -X POST "http://localhost:7171/backup/download/backup-20240101-120000"

# Restore backup
curl -X POST "http://localhost:7171/backup/restore/backup-20240101-120000"
```

### 使用 CronJob 自动备份

可以创建自定义 CronJob 来自动执行备份工具：

```yaml wordWrap
apiVersion: batch/v1
kind: CronJob
metadata:
  name: clickhouse-backup-tool-job
spec:
  schedule: "0 2 * * *" # Daily at 2 AM
  jobTemplate:
    spec:
      template:
        spec:
          containers:
            - name: backup-tool
              image: altinity/clickhouse-backup:2.7.4
              command:
                - /bin/bash
                - -c
                - |
                  BACKUP_NAME="backup-$(date +%Y%m%d-%H%M%S)"
                  curl -X POST "http://clickhouse-opik-clickhouse:7171/backup/create?name=$BACKUP_NAME"
                  sleep 30
                  curl -X POST "http://clickhouse-opik-clickhouse:7171/backup/upload/$BACKUP_NAME"
          restartPolicy: OnFailure
```

### 使用 Kubernetes Job 自动恢复

Opik Helm chart 提供一个 Kubernetes Job 来执行完整的恢复流程：它会根据备份是否已在本地磁盘上选择
`restore` 或 `restore_remote`，通过备份服务器 API 启动恢复，并轮询直到完成。

> **警告**
>
> 备份服务器必须在恢复**之前**启用，且备份必须已经存在，并且是由**备份服务器**创建的——而不是方案 1 中基于 SQL 的备份。
>
> 恢复会**替换数据**。`clickhouse-backup` 会先删除并重建备份中包含的每张表（设置了 `RESTORE_SCHEMA_ON_CLUSTER` 时使用 `ON CLUSTER`），然后再恢复，因此你无需自行删除数据库或表。不属于该备份的表保持原样。
>
> 有一个例外：如果通过配置文件设置了 `restore_schema_on_cluster`，而 `RESTORE_SCHEMA_ON_CLUSTER` 环境变量为空，`clickhouse-backup` 会拒绝删除仍有数据的表，恢复随之中止。请将其设置为环境变量，如下面的 values 示例所示。
>
> 该 Job 不会重试（`backoffLimit: 0`），并受 `activeDeadlineSeconds` 限制——默认 24 小时。对于大型恢复请调高该值，否则 Kubernetes 会在恢复过程中终止 Job。

#### 查找备份名称

`backupName` 是必填项，且必须与备份服务器已知的名称匹配：

```bash wordWrap
kubectl port-forward -n <namespace> svc/chi-opik-clickhouse-cluster-0-0 7171:7171

# Backups in S3
curl -s "http://localhost:7171/backup/list/remote"

# Backups already on local disk
curl -s "http://localhost:7171/backup/list/local"
```

请使用 `name` 字段，而不是 S3 前缀。当 `S3_PATH: shard-{shard}` 时，存储在
`s3://your-bucket/shard-0/2026-07-28/` 的备份，其名称为 `2026-07-28`。

本节使用的服务、Pod 和端口为 chart 默认值，与 Job 计算出的 `RESTORE_SERVICE` 一致。如果你设置了
`nameOverride`、不同的分片/副本布局，或 `clickhouse.backupServer.service.name` / `.port`，请替换为你自己的值——可以用
`kubectl get pods,svc -n <namespace> -l clickhouse.altinity.com/chi` 列出它们。端口在设置了
`clickhouse.backupServer.service.port` 时使用该值，否则使用 `clickhouse.backupServer.port`
（默认为 `7171`）。

#### 渲染 Job 清单

备份服务器必须已经在 release 中运行。下面的命令**只**渲染 Job，因此 `backupServer` 下的任何内容都不会通过它进入集群——如果服务器尚未启用，请先用 `helm upgrade` 部署：

```yaml wordWrap
# part of your release values
clickhouse:
  backupServer:
    enabled: true
    # S3 settings the backup server needs for restore_remote (downloads from S3)
    env:
      REMOTE_STORAGE: s3
      S3_BUCKET: YOURBUCKET
      S3_PATH: YOURPATH
      RESTORE_SCHEMA_ON_CLUSTER: cluster  # so the schema is restored on every replica
```

然后，将仅在渲染时需要的恢复设置放到单独的 values 文件中：

```yaml wordWrap
# restore-values.yaml
clickhouse:
  backup:
    restore:
      createJob: true
      backupName: "2026-07-28"          # from step 1
      activeDeadlineSeconds: 604800     # 7 days; default is 24h
      image: "amazon/aws-cli:2.27.49"   # any image with bash and curl
```

只渲染恢复 Job。先传入你现有的 values 文件，使 Job 继承与 ClickHouse Pod 相同的
service account、node selector 和 tolerations：

```bash wordWrap
helm template opik opik/opik \
  -f your-values.yaml -f restore-values.yaml \
  --show-only templates/clickhouse_restore_job.yaml > clickhouse-restore-job.yaml
```

`helm template` 不会把 namespace 写入清单，因此要么在 Job 的 metadata 中添加 `namespace:`，要么在应用时传入 `-n`。

#### 创建 Job

```bash wordWrap
kubectl apply -f clickhouse-restore-job.yaml -n <namespace>
```

Job 的名称是 `<opik.name>-clickhouse-restore`——除非你设置了 `nameOverride`，否则是
`opik-clickhouse-restore`，并且始终可以在刚渲染的清单中通过 `metadata.name` 读取。在本节及下一步的命令中使用该名称。它按 release 固定，因此再次恢复前请先删除之前的 Job：

```bash wordWrap
kubectl delete job opik-clickhouse-restore -n <namespace>
```

重复应用是安全的：如果该备份已经恢复过，Job 会退出而不会再次恢复；如果恢复仍在进行——例如其 Pod 被重新调度后——它会接续该恢复，而不是启动第二个。

#### 监控恢复进度

```bash wordWrap
kubectl get job opik-clickhouse-restore -n <namespace>

kubectl logs -f job/opik-clickhouse-restore -n <namespace>
```

该 Job 每 15 分钟轮询一次，因此两次检查之间日志保持安静——大型 `restore_remote` 会运行数小时。它会输出最终状态，并在恢复失败时使 Job 失败。

#### 长时间恢复期间检查进度

Job 自身的日志只报告 `in progress`。要查看实际进度，请按成本递增的顺序使用以下方法。

按表的进度，来自备份服务器的日志：

```bash wordWrap
kubectl logs chi-opik-clickhouse-cluster-0-0-0 -c clickhouse-backup -n <namespace> \
  | grep download_data | tail -5
```

每行表示一张已完成的表：`progress=9/44 size=457.38GiB table=opik_prod.spans`。注意
`9/44` 是表在**列表中的位置**，而不是已完成表的数量——请统计你见过的不同位置，否则当大多数表已完成时分母看起来会停滞。

当前状态与开始时间：

```bash wordWrap
kubectl exec chi-opik-clickhouse-cluster-0-0-0 -c clickhouse-backup -n <namespace> \
  -- curl -s localhost:7171/backup/actions | tail -3
```

已写入磁盘的字节数与备份自身大小对比：

```bash wordWrap
# how much is on the data volume now
kubectl exec chi-opik-clickhouse-cluster-0-0-0 -c clickhouse-backup -n <namespace> \
  -- df -h /var/lib/clickhouse

# the size the finished restore should reach (data_size)
kubectl exec chi-opik-clickhouse-cluster-0-0-0 -c clickhouse-backup -n <namespace> \
  -- curl -s localhost:7171/backup/list/remote
```

相隔几分钟的两次 `df` 读数可以给出粗略的吞吐量与预计剩余时间，但应将其视为粗略的容量检查而非恢复进度：`df` 报告整个卷的用量，因此合并操作、系统表以及其他写入都会落在同一差值中，总量可能在恢复完成前就超过备份的 `data_size`。上文按表的 `download_data` 行才是权威信号。无论哪种方式，都请优先使用 `df` 而不是对备份目录执行 `du -sb`：`du` 会遍历数 TB 目录树中的每个文件，给恢复已在高负载运行的卷带来显著的额外 I/O。

> **注意**
>
> `/backup/actions` 历史保存在内存中。如果备份服务器容器自恢复开始后重启过，该历史为空，因此它只是实时进度工具——事后没有本地记录。如果你采集指标，ClickHouse PVC 的 `kubelet_volume_stats_used_bytes` 是持久化的等效指标，且无需 `exec`。

> **注意**
>
> 在 release values 中设置 `createJob: true` 也可以——`helm upgrade` 随后会创建相同的 Job。如果这样做，请之后将其改回 `false`，否则下一次 `helm upgrade` 会重新创建 Job 并再次恢复。"已恢复"检查读取备份服务器的内存操作历史，因此它无法在备份服务器重启后保留。

## 对比

| 功能             | 基于 SQL 的备份 | ClickHouse Backup Tool |
| ---------------- | --------------- | ---------------------- |
| **配置复杂度**   | 简单            | 中等                   |
| **压缩**         | 否              | 是                     |
| **增量备份**     | 否              | 是                     |
| **备份校验**     | 基础            | 高级                   |
| **REST API**     | 否              | 是                     |
| **恢复灵活性**   | 基础            | 高级                   |
| **资源占用**     | 低              | 中等                   |
| **S3 兼容性**    | 原生            | 原生                   |

## 最佳实践

### 通用建议

1. **测试恢复**：定期测试备份恢复流程
2. **监控备份作业**：为备份作业失败设置监控
3. **保留策略**：实施备份保留策略
4. **跨区域**：考虑跨区域备份复制以实现灾难恢复

### 安全

1. **访问控制**：尽可能使用 IAM 角色代替访问密钥
2. **加密**：为备份存储启用 S3 服务端加密
3. **网络安全**：在可用时使用 VPC endpoint 访问 S3

### 性能

1. **调度**：在低流量时段运行备份
2. **资源限制**：为备份作业设置合适的资源限制
3. **存储类别**：使用合适的 S3 存储类别以优化成本

## 故障排查

### 常见问题

#### 备份作业失败

```bash wordWrap
# Check backup job logs
kubectl logs -l app=clickhouse-backup

# Check CronJob status
kubectl get cronjobs
kubectl describe cronjob clickhouse-backup
```

#### S3 访问问题

```bash wordWrap
# Test S3 connectivity
kubectl exec -it deployment/clickhouse-opik-clickhouse -- \
  clickhouse-client --query "SELECT * FROM system.disks WHERE name='s3'"
```

#### 备份工具 API 问题

```bash wordWrap
# Check backup server logs
kubectl logs -l app=clickhouse-backup-server

# Test API connectivity
kubectl port-forward svc/clickhouse-opik-clickhouse 7171:7171
curl "http://localhost:7171/backup/list"
```

### 监控

为备份操作设置监控：

```yaml wordWrap
# Example Prometheus alerts
- alert: ClickHouseBackupFailed
  expr: increase(kube_job_status_failed{job_name=~".*clickhouse-backup.*"}[5m]) > 0
  for: 0m
  labels:
    severity: warning
  annotations:
    summary: "ClickHouse backup job failed"
    description: "ClickHouse backup job {{ $labels.job_name }} has failed"
```

## 在备份方式之间迁移

### 从基于 SQL 的备份迁移到 ClickHouse Backup Tool

1. 启用备份服务器：

   ```yaml wordWrap
   clickhouse:
     backupServer:
       enabled: true
   ```

2. 使用该工具创建初始备份

3. 禁用基于 SQL 的备份：
   ```yaml wordWrap
   clickhouse:
     backup:
       enabled: false
   ```

### 从 ClickHouse Backup Tool 迁移到基于 SQL 的备份

1. 禁用备份服务器：

   ```yaml wordWrap
   clickhouse:
     backupServer:
       enabled: false
   ```

2. 启用基于 SQL 的备份：
   ```yaml wordWrap
   clickhouse:
     backup:
       enabled: true
   ```

## 支持

如需 ClickHouse 备份的更多帮助：

* [ClickHouse Backup Documentation](https://github.com/Altinity/clickhouse-backup)
* [ClickHouse Backup and Restore](https://clickhouse.com/docs/concepts/features/backup-restore/overview)
* [Opik Community Support](https://github.com/comet-ml/opik/issues)