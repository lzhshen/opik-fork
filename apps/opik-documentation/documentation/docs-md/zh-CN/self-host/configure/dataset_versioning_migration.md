> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Dataset versioning migration

# 数据集版本迁移

从 Opik 版本 `1.9.92` 起，平台包含**自动迁移流程**，以支持增强的数据集版本能力。首次启动 Opik `1.9.92` 或更高版本时，该迁移会自动运行。

> **信息**
>
> **迁移耗时**：与典型的 Liquibase 迁移不同，数据迁移可能需要 **2-10 分钟**，取决于数据集大小。这是正常且符合预期的。

## 概述

数据集版本迁移是一个**由三部分组成的自动流程**：

### 1. Liquibase schema 迁移（自动）

在应用启动期间自动运行，将现有数据集迁移到 ClickHouse 中的新版本 schema。

### 2. MySQL 计数器迁移（自动，建议完成后禁用）

迁移 MySQL 中的数据集版本计数器。由 `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED` 控制（默认启用）。

**建议**：升级成功完成后，你可以**选择性地禁用此标志**，以防止迁移任务在后续重启时运行。然而这**并非必需**——首次成功运行后，迁移会自动检测到所有数据均已迁移，并变为空操作（不做任何事）：

```yaml wordWrap
# Disable after successful migration
DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED: false
```

### 3. 延迟迁移（可选的数据协调）

由 `DATASET_VERSIONING_MIGRATION_LAZY_ENABLED` 控制的可选安全机制（默认禁用）。

**何时启用**：仅在迁移期间的并发写入导致数据被遗漏时启用。它处理这种边缘情况：数据集在迁移过程本身期间被创建，因而未被 Liquibase 迁移处理。

**工作方式**：启用后，每次数据集 CRUD 操作都会检查该数据集是否已迁移。若未迁移，则在本次操作中自动迁移该数据集。这意味着你可以直接通过 UI 或 API 访问未迁移的数据集，它会即时被迁移。

**用法**：如果你知道某个特定数据集未被迁移，可临时启用此标志并访问该数据集。建议在所有数据集对齐（具有首个版本）后禁用此标志，但这**并非强制**——检查只针对被访问的数据集运行，因此对于已迁移的数据集会变为空操作（检查会发现它们已迁移，从而不做任何事）。

## 迁移期间的预期行为

### 版本 1.9.92+ 的首次启动

**预期时间线**：迁移通常需要 **2-10 分钟**，由于数据处理需求，比标准 Liquibase 迁移更长。

在此期间，你可能会在日志中看到类似的瞬时错误：

```
Causing: liquibase.exception.DatabaseException: ClickHouse exception, code: 159, host: clickhouse-opik-clickhouse, port: 8123; Read timed out [Failed SQL: (159) INSERT INTO opik_prod.dataset_item_versions
```

> **信息**
>
> **这些错误是预期且瞬时的。** 迁移过程完成后系统会自动恢复。无需人工干预。

### 迁移流程时间线

自动迁移按以下顺序进行：

1. **应用启动**（t=0s）
2. **Liquibase 迁移开始**（立即）
   * 迁移 ClickHouse 中的数据集 schema
   * 时长：2-10 分钟（取决于数据量）
3. **启动延迟**（默认：应用启动后 30 秒）
4. **MySQL 计数器迁移开始**（启动延迟之后）
   * 分批处理数据集版本
   * 更新 MySQL 中的 `items_total` 字段
5. **迁移完成**，无需停机，自动完成

## 配置选项

所有配置均通过环境变量完成。**默认值适用于大多数部署，无需更改。**

### MySQL 计数器迁移（建议完成后禁用）

控制 MySQL 数据集版本计数器迁移。**升级成功完成后应禁用此项。**

| 环境变量                                                      | 默认值  | 描述                                                     |
| ------------------------------------------------------------- | ------- | -------------------------------------------------------- |
| `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED`               | `true`  | 启动时启用 MySQL 计数器迁移。**升级成功后禁用。**        |
| `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_BATCH_SIZE`            | `100`   | 每批处理的数据集版本数                                   |
| `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_LOCK_TIMEOUT_SECONDS`  | `3600`  | 锁超时时间，单位为秒（1 小时）                           |
| `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_STARTUP_DELAY_SECONDS` | `30`    | 启动后开始迁移前的延迟时间                               |
| `DATASET_VERSION_ITEMS_TOTAL_MIGRATION_JOB_TIMEOUT_SECONDS`   | `3600`  | 整个迁移任务的最大时长（1 小时）                         |

### 延迟迁移（可选的数据协调）

控制对并发写入期间可能被遗漏的数据集进行可选的数据协调。**仅在你怀疑迁移期间数据被遗漏时启用。**

| 环境变量                                    | 默认值  | 描述                                                     |
| ------------------------------------------- | ------- | -------------------------------------------------------- |
| `DATASET_VERSIONING_MIGRATION_LAZY_ENABLED` | `false` | 启用延迟迁移以协调被遗漏的数据集（首次访问时迁移）       |

## 迁移后步骤

### 第 1 步：验证迁移完成

监控后端日志以确认成功完成：

```bash wordWrap
# Kubernetes
kubectl logs -n opik deployment/opik-backend -f | grep -i "migration"

# Docker Compose
docker-compose logs -f backend | grep -i "migration"
```

查找完成消息：

```
Dataset version items_total migration completed successfully
```

### 第 2 步：可选地禁用 MySQL 计数器迁移

看到完成消息后，你可以**选择性地禁用 MySQL 计数器迁移标志**。这并非必需，因为首次成功运行后迁移会自动变为空操作，但你也可以出于清晰考虑选择禁用它：

```yaml wordWrap
# Docker Compose
services:
  backend:
    environment:
      - DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED=false
```

```yaml wordWrap
# Kubernetes/Helm
component:
  backend:
    env:
      DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED: "false"
```

如选择禁用，请重启后端服务以应用更改。

### 第 3 步：验证数据完整性

迁移后，请验证：

1. 你的数据集可访问，且包含所有预期数据
2. 每个数据集都有首版本（版本 1），可在 UI 或 API 中看到

#### 额外的验证查询

你可以运行这些查询来验证迁移已成功完成：

**验证 ClickHouse 表之间的条目数一致：**

```sql wordWrap
-- Both queries should return the same count
SELECT count(distinct id) from dataset_items;
SELECT count(distinct id) from dataset_item_versions;
```

**验证所有 MySQL 数据集版本计数器均已更新：**

```sql wordWrap
-- Should return empty result set (0 rows)
-- Any rows returned indicate versions with incomplete items total migration
SELECT count(id)
FROM dataset_versions
WHERE items_total = -1;
```

**如需全面验证**，请参阅 [test_dataset_versioning_migration.sql](https://github.com/comet-ml/opik/blob/main/apps/opik-backend/src/main/resources/liquibase/test_dataset_versioning_migration.sql) 脚本，其中包含以下额外检查：

* 验证所有数据集都创建了版本 1
* 验证 'latest' 标签正确分配
* 检查数据集元数据完整性
* 确认 ClickHouse 数据一致性

## 故障排查与恢复

### 场景 1：迁移耗时超出预期

**症状：**

* 迁移运行超过 10 分钟
* 长时间后日志中无完成消息

**根本原因：**

* 数据集条目数量极大
* ClickHouse 或 MySQL 性能问题
* 资源限制（CPU、内存、磁盘 I/O）

**恢复步骤：**

1. **检查迁移是否仍在进行：**
   ```bash wordWrap
   # Monitor backend logs for progress
   kubectl logs -n opik deployment/opik-backend -f | grep -i "migration"
   ```

2. **如果迁移卡住，请增大超时时间：**
   ```yaml wordWrap
   # Extend timeouts for large deployments
   DATASET_VERSION_ITEMS_TOTAL_MIGRATION_LOCK_TIMEOUT_SECONDS: "7200"  # 2 hours
   DATASET_VERSION_ITEMS_TOTAL_MIGRATION_JOB_TIMEOUT_SECONDS: "7200"   # 2 hours
   ```

3. **检查数据库健康状态：**
   ```bash wordWrap
   # Verify ClickHouse is responsive
   kubectl exec -it chi-opik-clickhouse-cluster-0-0-0 -- clickhouse-client -q "SELECT 1"

   # Check MySQL connectivity
   kubectl exec -it mysql-pod -- mysql -u opik -p -e "SELECT 1"
   ```

4. **调整配置后重启后端服务：**
   ```bash wordWrap
   # Kubernetes
   kubectl rollout restart deployment/opik-backend -n opik

   # Docker Compose
   docker-compose restart backend
   ```

### 场景 2：迁移期间出现瞬时超时错误

**症状：**

```
liquibase.exception.DatabaseException: ClickHouse exception, code: 159
Read timed out
```

**正在发生什么：**

这些超时错误在迁移过程中是**预期且瞬时的**。它们出现的原因是：

* Liquibase 迁移正在向 ClickHouse 写入大量数据
* 数据迁移期间存在临时资源争用
* 2-10 分钟迁移窗口内的正常行为

**恢复步骤：**

> **成功**
>
> **只需等待迁移完成。** 这些错误是暂时的，系统会自动恢复。无需人工干预。

**如果错误持续超过 15-20 分钟：**

1. **在日志中检查迁移进度：**
   ```bash wordWrap
   # Kubernetes
   kubectl logs -n opik deployment/opik-backend -f | grep -i "migration"

   # Docker Compose
   docker-compose logs -f backend | grep -i "migration"
   ```

2. **验证 ClickHouse 有响应：**
   ```bash wordWrap
   # Check ClickHouse is healthy
   kubectl exec -it chi-opik-clickhouse-cluster-0-0-0 -- clickhouse-client -q "SELECT 1"
   ```

3. **如果 ClickHouse 无响应，请检查资源：**
   ```bash wordWrap
   # Check ClickHouse CPU and memory usage
   kubectl top pod -n opik | grep clickhouse
   ```

4. **仅在 ClickHouse 资源严重受限时，才考虑在迁移期间临时增加资源。**
   ```
   ```

### 场景 3：迁移后数据缺失

**症状：**

* 部分数据集未被迁移
* 用户报告数据不完整

**根本原因：**

* 迁移期间的并发写入
* 迁移任务在完成前被中断

**恢复步骤：**

1. **启用延迟迁移**以协调被遗漏的数据：

   ```yaml
   # Docker Compose
   services:
     backend:
       environment:
         - DATASET_VERSIONING_MIGRATION_LAZY_ENABLED=true
   ```

   ```yaml wordWrap
   # Kubernetes/Helm
   component:
     backend:
       env:
         DATASET_VERSIONING_MIGRATION_LAZY_ENABLED: "true"
   ```

2. **重启后端服务：**
   ```bash wordWrap
   # Kubernetes
   kubectl rollout restart deployment/opik-backend -n opik

   # Docker Compose
   docker-compose restart backend
   ```

3. **通过 UI 或 API 访问受影响的数据集**，以触发这些特定数据集的延迟迁移。

4. **监控日志**中的延迟迁移活动：
   ```bash wordWrap
   kubectl logs -n opik deployment/opik-backend -f | grep -i "lazy.*migration"
   ```

5. **协调完成后，禁用延迟迁移：**
   ```yaml wordWrap
   DATASET_VERSIONING_MIGRATION_LAZY_ENABLED: "false"
   ```

6. **重启后端**以应用更改。

### 场景 4：无法禁用迁移标志

**症状：**

* 禁用标志后迁移仍在运行
* 每次重启都出现完成消息

**根本原因：**

* 配置未正确应用
* 使用了错误的环境变量名
* 配置更改后未重启后端

**恢复步骤：**

1. **核对确切的环境变量名：**
   ```yaml wordWrap
   # Correct variable name
   DATASET_VERSION_ITEMS_TOTAL_MIGRATION_ENABLED: "false"
   ```

2. **检查配置是否已应用：**
   ```bash wordWrap
   # Kubernetes - check environment variables
   kubectl get pod -n opik -l app=opik-backend -o jsonpath='{.items[0].spec.containers[0].env[*]}'

   # Docker Compose - check container environment
   docker-compose exec backend env | grep DATASET_VERSION
   ```

3. **确保配置更改后已重启后端：**
   ```bash wordWrap
   # Kubernetes
   kubectl rollout restart deployment/opik-backend -n opik
   kubectl rollout status deployment/opik-backend -n opik

   # Docker Compose
   docker-compose restart backend
   ```

4. **监控日志以确认迁移被跳过：**

   ```bash wordWrap
   kubectl logs -n opik deployment/opik-backend -f | grep -i "migration"
   ```

   你应会看到表明迁移已禁用或被跳过的日志。

## 最佳实践

### 迁移前

1. **在升级到 1.9.92+ 版本前备份数据库**
   * 参见 [高级 ClickHouse 备份](../backup.md) 指南
   * 同时备份 MySQL 数据

2. **检查资源分配：**
   * 确保有足够的 CPU、内存和磁盘空间
   * 考虑 2-10 分钟的迁移窗口

3. **规划迁移窗口：**
   * 在低流量时段安排升级
   * 告知用户预计 2-10 分钟的迁移时间

### 迁移期间

1. **在首次启动期间主动监控日志**
2. **迁移进行中不要重启后端**
3. **如出现问题，验证数据库连通性**

### 迁移后

1. **验证完成**，检查日志中的成功消息
2. **可选地禁用 MySQL items_total 迁移标志**（非必需——首次运行后即变为空操作）
3. **验证数据完整性**，使用验证查询：
   * 比较 ClickHouse 表之间的条目数
   * 验证所有 MySQL 计数器已更新（没有 `items_total = -1`）
   * 通过 UI 和 API 测试数据集访问
4. **保持延迟迁移禁用**，除非需要数据协调

## 监控迁移进度

### 检查迁移状态

监控后端日志以跟踪迁移进度：

```bash wordWrap
# Kubernetes
kubectl logs -n opik deployment/opik-backend -f | grep -i "migration"

# Docker Compose
docker-compose logs -f backend | grep -i "migration"
```

### 预期的日志消息

迁移期间，你应会看到表明以下内容的日志：

```
Starting dataset versioning items_total migration...
Processing dataset versions batch...
Migration completed successfully, processed X dataset versions
Dataset version items_total migration completed successfully
```

## 其他资源

* [故障排查](../troubleshooting.md) - 通用故障排查指南
* [扩展 Opik](../scaling.md) - 性能优化指导
* [Kubernetes 部署](../kubernetes.md) - Helm chart 配置
* [高级 ClickHouse 备份](../backup.md) - 数据库备份流程