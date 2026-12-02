> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 迁移到 Opik 2.0

Opik 2.0 以**项目**为核心组织一切。升级后创建的数据会自动归属到项目。在 Opik 1.x 上创建的数据——数据集、提示词、实验、优化、自动化规则和告警——需要六个后台任务来把每个条目分配到正确的项目。本页将引导你运行这些任务。

> **警告**
>
> **从带有现有数据的 Opik 1.x 升级？** 近期的 Opik 镜像只提供 Opik 2.0 界面，与你的现有实体无关。尚未分配到项目（没有 `project_id`）的 1.x 实体在你运行下面的迁移任务之前，不会显示在 2.0 界面中。

## 开始之前

1. **更新到最新的 Opik 镜像。** 全部六个迁移任务都随 2.0 版本发布。在启用任何开关之前，请确保你的 `opik-backend` 运行的是 2.0 镜像。
2. **创建数据库快照。** 每个任务都会写入 MySQL 或 ClickHouse。开始之前请备份两者——ClickHouse 参见[高级 ClickHouse 备份](backup.md)，MySQL 请使用 `mysqldump` 或你的 RDS 快照工具。
3. **确认部署状态健康。** `opik-backend` 容器应正常运行且没有反复重启，MySQL 和 ClickHouse 应处于基线负载。

## 任务的工作原理

每个任务在 `opik-backend` 内以 30 秒为周期运行。它们：

* **可以与线上流量同时运行** —— 不会产生用户可见的锁；用户可以全程继续工作。
* **可恢复** —— 运行中停止任务后重新启用，会从中断处继续。
* **可停止，但不可撤销** —— 已提交的写入会保留；没有回滚模式。

当一个条目的关联数据跨越多个项目时，它会被分配到**主项目**——即其运行记录引用最多的那个项目。如果完全无法确定项目（没有关联的运行记录，或原项目已被删除），则回退到工作区的**默认项目**，该项目在不存在时会按需创建。

## 执行顺序

> **警告**
>
> 请按下面的顺序运行任务。数据集、提示词和优化会从
> `experiments.project_id` 推断所属项目。如果在实验任务完成之前就启动它们，这些
> 条目会被静默路由到默认项目，且**不会重试**——即使实验稍后落到了正确项目，
> 它们也不会被重新评估。

| 步骤 | 任务                     | 依赖关系                     |
| ---- | ------------------------ | ------------------------------ |
| 1    | 实验                     | 无——最先运行                  |
| 2    | 数据集、提示词           | 步骤 1 完成后                 |
| 3    | 优化                     | 步骤 1 和 2 完成后            |
| 4    | 自动化规则、告警         | 独立——可在任意时间运行       |

## 步骤 1 — 实验

### 启用

#### Docker Compose

在你的 `deployment/docker-compose` 目录下的 `docker-compose.override.yml` 中添加：

```yaml wordWrap
services:
  backend:
    environment:
      - EXPERIMENT_PROJECT_MIGRATION_ENABLED=true
```

应用：

```bash wordWrap
docker compose -f deployment/docker-compose/docker-compose.yml up -d backend
```

#### Kubernetes / Helm

在你的 Helm values 文件中添加：

```yaml wordWrap
component:
  backend:
    env:
      EXPERIMENT_PROJECT_MIGRATION_ENABLED: "true"
```

应用：

```bash wordWrap
helm upgrade opik opik/opik -n opik -f values.yaml
```

### 观察完成状态

#### Docker Compose

```bash wordWrap
docker compose -f deployment/docker-compose/docker-compose.yml logs -f backend \
  | grep -i "experiment.*migration"
```

#### Kubernetes / Helm

```bash wordWrap
kubectl logs -n opik deployment/opik-backend -f | grep -i "experiment.*migration"
```

当下面这行日志连续多个周期出现时，任务就完成了：

```
No workspaces with eligible experiments found, consider disabling the job
```

### 停用

使用上面相同的方式设置 `EXPERIMENT_PROJECT_MIGRATION_ENABLED=false` 并应用。等完成信号稳定后再进入步骤 2。

## 步骤 2 — 数据集和提示词

在步骤 1 完成后同时启用两者。它们互不依赖，可以并行运行。

### Docker Compose

```yaml wordWrap
services:
  backend:
    environment:
      - DATASET_PROJECT_MIGRATION_ENABLED=true
      - PROMPT_PROJECT_MIGRATION_ENABLED=true
```

```bash wordWrap
docker compose -f deployment/docker-compose/docker-compose.yml up -d backend
```

### Kubernetes / Helm

```yaml wordWrap
component:
  backend:
    env:
      DATASET_PROJECT_MIGRATION_ENABLED: "true"
      PROMPT_PROJECT_MIGRATION_ENABLED: "true"
```

```bash wordWrap
helm upgrade opik opik/opik -n opik -f values.yaml
```

**完成信号：**

```
No workspaces with eligible datasets found, consider disabling the job
No workspaces with orphan prompts found, consider disabling the job
```

在各自的完成信号稳定后，分别停用对应的开关，然后进入步骤 3。

## 步骤 3 — 优化

仅在步骤 1 和步骤 2 都完成后启用。优化会同时从实验和数据集推断所属项目。

### Docker Compose

```yaml wordWrap
services:
  backend:
    environment:
      - OPTIMIZATION_PROJECT_MIGRATION_ENABLED=true
```

```bash wordWrap
docker compose -f deployment/docker-compose/docker-compose.yml up -d backend
```

### Kubernetes / Helm

```yaml wordWrap
component:
  backend:
    env:
      OPTIMIZATION_PROJECT_MIGRATION_ENABLED: "true"
```

```bash wordWrap
helm upgrade opik opik/opik -n opik -f values.yaml
```

**完成信号：**

```
No workspaces with eligible optimizations found, consider disabling the job
```

信号稳定后停用该开关。

## 步骤 4 — 自动化规则和告警

这些任务检查各自记录中已存储的项目引用，不依赖其他任务。可在任意时间运行——步骤 1 至 3 之前、期间或之后均可。

### Docker Compose

```yaml wordWrap
services:
  backend:
    environment:
      - AUTOMATION_RULE_PROJECT_MIGRATION_ENABLED=true
      - ALERT_PROJECT_MIGRATION_ENABLED=true
```

```bash wordWrap
docker compose -f deployment/docker-compose/docker-compose.yml up -d backend
```

### Kubernetes / Helm

```yaml wordWrap
component:
  backend:
    env:
      AUTOMATION_RULE_PROJECT_MIGRATION_ENABLED: "true"
      ALERT_PROJECT_MIGRATION_ENABLED: "true"
```

```bash wordWrap
helm upgrade opik opik/opik -n opik -f values.yaml
```

**完成信号：**

```
No workspaces with multi-project automation rules found, consider disabling the job
No workspaces with orphan alerts found, consider disabling the job
```

完成后分别停用对应的开关。

## 验证迁移

当全部六个任务都已报告完成信号并停用后，运行以下查询确认结果。

**ClickHouse — 无项目实验**（应为 0）：

```sql wordWrap
SELECT countIf(project_id = '') AS orphan_experiments
FROM experiments FINAL;
```

**MySQL — 无项目数据集**（应为 0）：

```sql wordWrap
SELECT COUNT(*) FROM datasets WHERE project_id IS NULL OR project_id = '';
```

**MySQL — 无项目提示词**（应为 0）：

```sql wordWrap
SELECT COUNT(*) FROM prompts WHERE project_id IS NULL;
```

**ClickHouse — 无项目优化**（应为 0）：

```sql wordWrap
SELECT countIf(project_id = '') AS orphan_optimizations
FROM optimizations FINAL;
```

**MySQL — 跨项目自动化规则**（应为 0）：

```sql wordWrap
SELECT COUNT(*) FROM (
  SELECT rule_id FROM automation_rule_projects
  GROUP BY workspace_id, rule_id HAVING COUNT(project_id) > 1
) t;
```

**MySQL — 无项目告警**（应为 0）：

```sql wordWrap
SELECT COUNT(*) FROM alerts WHERE project_id IS NULL;
```

## 故障排查

| 症状                                         | 可能原因                                                              | 处理方式                                                                                                                                              |
| -------------------------------------------- | --------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- |
| 日志中出现 `Could not acquire lock`          | 多副本部署时属正常现象——每个周期只有一个副本运行                      | 只要每个周期也出现 `success` 就无影响                                                                                                                 |
| 多个周期后没有进展                           | 开关没有生效                                                          | 验证：Docker：`docker compose exec backend env \| grep MIGRATION` · Kubernetes：`kubectl exec deploy/opik-backend -n opik -- env \| grep MIGRATION` |
| 条目意外落入默认项目                         | 依赖任务在其前置任务完成前就运行了                                    | 使用 [`opik migrate`](../observability/migrate_data.md) 重新安置它们                                                                                  |
| 运行期间 MySQL 或 ClickHouse 负载过高        | 每个工作区每周期处理的数量过多                                        | 联系 Opik 团队——批大小默认值可以调整                                                                                                                  |
| 任务日志中持续出现 `error` 结果              | 基础设施或连接问题                                                    | 立即停用该任务，在后端日志中找到堆栈信息，解决根本问题后再重新启用                                                                                    |

## 后续步骤

迁移完成后，更新你的 SDK，并在 API 调用中传入 `project_name`。完整的代码参考和示例见[升级到 Opik 2.0](../opik_v2_upgrade.md)。