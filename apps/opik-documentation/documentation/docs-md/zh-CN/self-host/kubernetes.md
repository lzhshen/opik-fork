> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Kubernetes 部署

> **重要：** 如果你正在使用或考虑使用 Opik 或 Comet 的企业版，请联系 [Sales@comet.com](mailto:Sales@comet.com) 获取企业版部署文档。

对于生产部署，我们建议使用我们的 Kubernetes Helm chart。该 chart 高度可配置，并已在 Comet 的托管云服务中经过充分验证。

# 前置条件

要在 Kubernetes 集群上安装 Opik，你需要安装以下工具：

* [Helm](https://helm.sh/)
* [kubectl](https://kubernetes.io/docs/tasks/tools/)
* 可选：[kubectx](https://github.com/ahmetb/kubectx) 与 [kubens](https://github.com/ahmetb/kubectx)，用于在 Kubernetes 集群和命名空间之间切换。

# 安装

你可以使用 Opik 团队维护的 helm chart，通过以下命令安装 Opik：

添加 Opik Helm 仓库

```bash wordWrap
helm repo add opik https://comet-ml.github.io/opik/
helm repo update
```

你可以将 VERSION 设置为特定的 Opik 版本，或保留为 'latest'

```bash wordWrap
VERSION=latest
helm upgrade --install opik -n opik --create-namespace opik/opik \
    --set component.backend.image.tag=$VERSION \
    --set component.python-backend.image.tag=$VERSION \
    --set component.python-backend.env.PYTHON_CODE_EXECUTOR_IMAGE_TAG="$VERSION" \
    --set component.frontend.image.tag=$VERSION
```

> **提示**
>
> 我们建议你始终安装最新版本的 Opik helm chart。你可以通过运行以下命令列出可用的 chart
> 版本：
>
> ```bash wordWrap
> helm search repo opik/opik --versions
> ```

你可以将任何需要的服务端口转发到本地机器：

```bash wordWrap
kubectl port-forward -n opik svc/opik-frontend 5173
```

Opik 将在 `http://localhost:5173` 上可用。

# 配置

你可以在 [helm chart 文档](https://comet-ml.github.io/opik/) 中找到完整的配置选项列表。

# 高级部署选项

## 配置外部访问

### 为 opik-frontend 配置 ingress

```yaml wordWrap
component:
    frontend:
      ingress:
        enabled: true
        ingressClassName: <your ingress class>
        annotations:
            <your annotations>
        hosts:
            - host: opik.example.com
              paths:
                - path: /
                  port: 5173
                  pathType: Prefix
        # For TLS configuration (optional)
        tls:
            enabled: true
            hosts:  # Optional - defaults to hosts from rules if not specified
                - opik.example.com
            secretName: <your-tls-secret>  # Optional - omit if using cert-manager or similar
```

### 为 clickhouse 配置 LoadBalancer 服务

```yaml wordWrap
clickhouse:
  service:
    serviceTemplate: clickhouse-cluster-svc-lb-template
    annotations: <your clickhouse LB service annotations>
```

## 配置 Python 代码执行

默认情况下，Helm chart 使用 `process` 策略，在 Python 后端容器内运行自定义 Python 评估器和
Optimization Studio 代码指标。如果你不完全信任的用户可以创建评估器或运行优化，
请切换到 `docker` 策略，该策略会在隔离的、非 root 且无网络访问的容器中运行每个评估。
差异请参见 [Python 代码执行](architecture.md#python-代码执行)。

```yaml
component:
  python-backend:
    env:
      PYTHON_CODE_EXECUTOR_STRATEGY: "docker"
      PYTHON_CODE_EXECUTOR_ALLOW_NETWORK: "false" # keep "false" so evaluation containers have no network access
```

使用该策略时，chart 会以特权模式运行 Python 后端容器，这是其 Docker 守护进程所需的。
默认的 `process` 策略则以非特权模式运行。

要停止 Python 在线评估规则运行，请在后端设置全部三个开关。每个开关对应不同的
规则范围（Trace、线程和 Span）：

```yaml
component:
  backend:
    env:
      TOGGLE_PYTHON_EVALUATOR_ENABLED: "false"
      TOGGLE_TRACE_THREAD_PYTHON_EVALUATOR_ENABLED: "false"
      TOGGLE_SPAN_USER_DEFINED_METRIC_PYTHON_ENABLED: "false"
```

这些开关不影响 Optimization Studio 代码指标，后者始终通过所配置的执行
策略运行。

## 配置 Clickhouse 备份

[Clickhouse 备份](backup.md)

## 配置 Clickhouse 副本

> **警告**
>
> **重要限制：**\
> 你必须在启用 ClickHouse 副本*之前*让 Opik 处于运行状态。\
> 在 Opik 运行之前尝试设置副本可能导致错误或配置不当。

```yaml wordWrap
clickhouse:
  replicasCount: 2
```

## 配置额外的 ClickHouse 用户和 profile

> **警告**
>
> `clickhouse.additionalProfiles` 是一个列表，而 Helm 会整体替换列表而不是合并
> 它们。因此声明你自己的列表会丢弃 chart 的 `default` profile 条目，除非你重复它，
> 这会静默移除 Distributed 插入队列设置。下面的示例保留了它。
>
> `prefer_localhost_replica` 位于同一个 `default` 条目中，因此也会因列表替换而被丢弃。
> 请保留整个条目，而不仅仅是批量设置。

你可以创建带有自定义设置 profile 的只读 ClickHouse 用户。

### 使用内联密码

```yaml wordWrap
clickhouse:
  additionalProfiles:
    # Keep this `default` entry. Helm replaces lists rather than merging them, so a values file
    # that declares its own `additionalProfiles` drops the chart's default one — taking the
    # Distributed insert-queue settings with it, silently.
    - name: default
      settings:
        distributed_background_insert_batch: 1
        distributed_background_insert_split_batch_on_failure: 1
        prefer_localhost_replica: 0
    - name: readonly_profile
      settings:
        readonly: 1
        max_execution_time: 60
        max_memory_usage: 10000000000
        max_rows_to_read: 20000000
        max_concurrent_queries_for_user: 2
  additionalUsers:
    - username: myuser
      password: my_secure_password
      profile: readonly_profile
```

### 使用 Kubernetes secret

当 `adminUser.useSecret.enabled: true` 时，用户密码从 Kubernetes secret 读取。默认情况下，它使用 admin secret（`adminUser.secretname`）以及键 `<username>_pass`：

```yaml wordWrap
clickhouse:
  adminUser:
    useSecret:
      enabled: true
    secretname: clickhouse-admin-pass
  additionalProfiles:
    # Keep this `default` entry. Helm replaces lists rather than merging them, so a values file
    # that declares its own `additionalProfiles` drops the chart's default one — taking the
    # Distributed insert-queue settings with it, silently.
    - name: default
      settings:
        distributed_background_insert_batch: 1
        distributed_background_insert_split_batch_on_failure: 1
        prefer_localhost_replica: 0
    - name: readonly_profile
      settings:
        readonly: 1
        max_execution_time: 60
        max_memory_usage: 10000000000
        max_rows_to_read: 20000000
        max_concurrent_queries_for_user: 2
  additionalUsers:
    - username: myuser
      profile: readonly_profile
      # password read from secret "clickhouse-admin-pass", key "myuser_pass"
    - username: anotheruser
      profile: readonly_profile
      secretname: my-custom-secret  # override secret name
      password_key: custom_key      # override key name
```

## 为 Opik 使用 S3 bucket

该 chart 默认部署 MinIO 并为后端配置它（`S3_URL` 指向集群内的 MinIO，`IS_MINIO` 保持为 `true`）。要使用 S3，你还必须设置 `minio.enabled: false`，否则即使设置了 `S3_BUCKET`，后端也不会针对 S3 进行配置。

### 使用 AWS key 和 secret key

```yaml wordWrap
minio:
  enabled: false

component:
  backend:
    env:
      S3_BUCKET: <your_bucket_name>
      S3_REGION: <aws_region>
      AWS_ACCESS_KEY_ID: <your AWS Key>
      AWS_SECRET_ACCESS_KEY: <your AWS Secret>
```

## 使用 IAM Role

如果你的 IAM role 已为 k8s 节点配置，那么你唯一需要做的就是为 opik-backend 设置：

```yaml wordWrap
minio:
  enabled: false

component:
  backend:
    env:
      S3_BUCKET: <your_bucket_name>
      S3_REGION: <aws_region> 
```

如果你的 role 应由 opik-backend serviceAccount 使用，你还需要额外设置：

```yaml wordWrap
component:
  backend:
    serviceAccount:
      enabled: true
      annotations:
        eks.amazonaws.com/role-arn: <your IAM Role arn>
```

## 配置 ClickHouse force-merge（LWD 回收）

被删除的 Trace 和 Span 由轻量删除标记屏蔽，只有在 ClickHouse 合并相应 part 时才会被物理移除。
ClickHouse 可以对已停止接收写入的 part 强制执行该合并。chart 默认不启用此功能。

> **警告**
>
> chart 版本 2.2.78 到引入 `clickhouse.forceMerge` 之前的版本默认启用了 force-merge。从这些版本
> 升级会移除相关设置并重启 ClickHouse 一次；请设置 `clickhouse.forceMerge.enabled: true` 以保留
> 它们。如果 ClickHouse 正在处理大量积压合并，请等待其完成后再升级：重启会使进行中的
> 合并重新开始。

要启用它：

```yaml wordWrap
clickhouse:
  forceMerge:
    enabled: true
```

随后 chart 会根据 `clickhouse.forceMerge` 的值渲染 `conf.d/merge_tree.xml`（最小 part 年龄、合并大小
上限和线程池限流）；每一项的含义请参见 chart README。不要同时在
`clickhouse.configuration.files` 下设置 `conf.d/merge_tree.xml`：两者同时存在时 chart 会拒绝渲染。

在首次 rollout 时，所有早于 `minAgeSeconds` 的 part 会同时变为可合并。在大型安装中，这
可能会占满后台合并线程池数小时，而线程池占满期间变更（删除）无法开始。在启用
之前，请检查旧 part 中有多少数据。请在每个副本上运行此查询，因为每个副本都会合并自己的
副本；如果你更改了数据库名称，请替换 `opik`：

```sql wordWrap
SELECT database, table, count() AS parts, formatReadableSize(sum(bytes_on_disk)) AS size
FROM system.parts
WHERE active AND database = 'opik' AND modification_time < now() - INTERVAL 7 DAY
GROUP BY database, table
ORDER BY sum(bytes_on_disk) DESC;
```

## 使用外部 Clickhouse 安装

从 Opik chart 1.4.2 版本开始支持

使用外部 Clickhouse 的配置片段：

```yaml wordWrap
component:
    backend:
      ...
      waitForClickhouse:
        clickhouse:
          host: <YOUR CLICKHOUSE HOST>
          port: 8123
          protocol: http
      env:
        ANALYTICS_DB_MIGRATIONS_URL: "jdbc:clickhouse://<YOUR CLICKHOUSE HOST>:8123"
        ANALYTICS_DB_HOST: "<YOUR CLICKHOUSE HOST>"
        ANALYTICS_DB_DATABASE_NAME: "opik"
        ANALYTICS_DB_MIGRATIONS_USER: "opik"
        ANALYTICS_DB_USERNAME: "opik"
        ANALYTICS_DB_MIGRATIONS_PASS: "xxx"
        ANALYTICS_DB_PASS: "xxx"
    ...
clickhouse:
    enabled: false
```

密码可以放在 secret 中管理，然后你需要按如下方式配置

```yaml wordWrap
component:
    backend:
      ...
      envFrom:
        - configMapRef:
            name: opik-backend
        - secretRef:
            name: <your secret name>
      env:
        ANALYTICS_DB_MIGRATIONS_URL: "jdbc:clickhouse://<YOUR CLICKHOUSE HOST>:8123"
        ANALYTICS_DB_HOST: "<YOUR CLICKHOUSE HOST>"
        ANALYTICS_DB_DATABASE_NAME: "opik"
        ANALYTICS_DB_MIGRATIONS_USER: "opik"
        ANALYTICS_DB_USERNAME: "opik"
...
clickhouse:
    enabled: false
```

# 删除你的安装

在使用 helm 删除 opik 安装之前，请确保移除 clickhouse 资源上的 finalizer：

```bash wordWrap
kubectl patch -n opik chi opik-clickhouse --type json --patch='[ { "op": "remove", "path": "/metadata/finalizers" } ]'
```

然后卸载 opik：

```bash wordWrap
helm uninstall opik -n opik
```

# 版本兼容性

确保你的 Python SDK 版本与 Kubernetes 部署版本匹配以避免兼容性问题，这一点很重要。

## 检查你当前的版本

### 检查 Opik UI 版本

你可以通过点击右上角的用户菜单，在 UI 中查看当前的 Opik 部署版本。

### 检查 Python SDK 版本

你可以通过运行以下命令查看已安装的 Python SDK 版本：

```bash wordWrap
pip show opik
```

## 确保版本兼容

确保两个版本匹配。如果它们不匹配：

1. **更新你的 Python SDK**：运行 `pip install --upgrade opik==<VERSION>`，其中 `<VERSION>` 与你的 Kubernetes 部署匹配
2. **更新你的 Kubernetes 部署**：将 helm 安装命令中的 VERSION 变量更新为与你的 Python SDK 版本匹配

# 故障排查

如果你在运行 helm 时遇到类似以下错误（消息中的 ClickHouse 版本取决于你的安装）：

```bash wordWrap
ERROR: Exception Primary Reason:  Code: 225. DB::Exception: Can't create replicated table without ZooKeeper. (NO_ZOOKEEPER) (version 24.3.5.47.altinitystable (altinity build))
```

请确保你使用的是默认运行 zookeeper 的最新 Opik helm chart 版本