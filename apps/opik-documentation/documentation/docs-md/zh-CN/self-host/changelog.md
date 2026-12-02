> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自托管变更日志

本页只列出影响自托管 Opik 部署的破坏性变更和关键变更。完整的产品更新列表见[产品变更日志](https://www.comet.com/docs/opik/changelog)。

> **提示**
>
> 如果你正从 Opik 1.x 升级到 Opik 2.x，请遵循 [Opik 2.0 迁移指南](v1_to_v2_migration.md)。

> **警告**
>
> **对直接 SQL 的向后不兼容变更：`traces` 和 `spans` 存储切换。** ClickHouse 的 `traces` 和 `spans` 表各有一次存储切换。它与 Opik 的某个 release 无关：只有当你的安装运维人员按 runbook 执行时，表才会改变。切换之后：
>
> * `end_time`、`duration` 和 `ttft` 存储的是 epoch 或 `NaN` 哨兵值，而不是 `NULL`。对它们使用 `IS NULL` 过滤不会匹配任何内容，而 `avg`、`sum` 和 `count(x)` 会将 `NaN` 值计入。
> * `start_time`、`end_time` 和 `created_at` 以微秒精度存储。
> * 在 `spans` 上，`parent_span_id` 为 `FixedString(36)`，因此即使是根 Span，`length(parent_span_id)` 也是 36，去重键不再包含它。
>
> 直接查询这些表的保存查询、仪表盘和 BI 工具不会报错；它们会返回错误结果。关于如何检查每张表以及需要修改什么，见 [在 ClickHouse 中查询 traces 和 spans](configure/querying-traces-and-spans.md)。REST API、SDK 和 Opik UI 不受影响。

## Release 2.4.0, 2026-11-30

### 向后不兼容变更

后端的 SSRF 防护现在在每条启动路径上都默认使用 `strict`，并且 Helm chart 不再为 Python 后端提供 Kubernetes token：

* `LLM_PROVIDER_DESTINATION_GUARD`、`LLM_PROVIDER_TOKEN_AUTH_DESTINATION_GUARD`、`LLM_PROVIDER_VIDEO_URL_DESTINATION_GUARD` 和 `WEBHOOK_DESTINATION_GUARD` 现在在 Helm chart 和 Docker Compose 中默认值为 `strict`（此前为 `relaxed`），`WEBHOOK_DESTINATION_GUARD` 对以任何其他方式启动的后端也是如此。当主机无法解析，或解析为私有、回环、链路本地或其他内部地址时，后端会拒绝 LLM 提供商 URL（Vertex AI 之外的所有提供商）、自定义提供商的 token URL、为 Gemini 和 Vertex AI 下载的媒体 URL，或告警 webhook URL。这包括你的 DNS 将某个公共提供商解析为私有地址的情况，例如通过私有 endpoint 访问 Azure OpenAI 或 Amazon Bedrock，以及通过 `host.docker.internal` 访问的本地模型服务。Token URL 还必须使用 `https`。
* `component.python-backend.automountServiceAccountToken` 现在默认值为 `false`，因此运行代码指标的 Pod 不再获得 Kubernetes API token。Python 后端从不调用 Kubernetes API，而 IRSA 之类的工作负载身份 token 使用独立卷，因此其他方面没有变化。

如果其中任何一项位于你的私有网络上（例如本地或内部的 Ollama 或 vLLM 服务器、LLM 网关、内部认证服务、内部文件服务器或内部 webhook 接收端），请将对应的防护改回 `relaxed`：在 Helm chart 的 `component.backend.env` 下，或在启动 Docker Compose 前导出，例如 `LLM_PROVIDER_DESTINATION_GUARD=relaxed ./opik.sh`。否则保存该提供商以及通过它的 Playground 调用都会失败，错误信息会指明该变量。使用它的在线评估规则会停止评分，其日志只显示错误类型。发往它的告警 webhook 不会被投递。私有主机上不带文件扩展名的视频 URL 仍会发送给模型，只是不带检测出的类型。详见 [AI providers](../administration/workspace-settings/ai_providers.md) 和 [Webhooks 与管理端口](configure/webhooks-and-admin-port.md)。

使用 `--reuse-values` 的 Helm 升级会保留上一个 chart 的默认值（`relaxed` 和 `true`），从旧 chart 的 `values.yaml` 复制的 values 文件也是如此。请显式设置这些值，或使用 `--reset-then-reuse-values` 升级。

## Release 2.3.5, 2026-11-26

### 安全变更

Python 后端容器现在仅在 `docker` 代码执行器策略下以特权模式运行，该策略的
容器内 Docker daemon 需要它。在默认的 `process` 策略下则以非特权方式运行。

* **Helm：** 无需更改。当 `component.python-backend.env.PYTHON_CODE_EXECUTOR_STRATEGY`
  为 `docker` 时，chart 会添加 `privileged: true`。如果你改为通过 `envFrom` 或 `secretRefs` 设置策略，请设置
  `component.python-backend.securityContext.privileged: true`。Python 后端容器现在还会以
  `RuntimeDefault` seccomp 配置文件运行；设置 `component.python-backend.securityContext.seccompProfile: null` 可去掉它。
* **Docker Compose：** 无需更改。`PYTHON_CODE_EXECUTOR_STRATEGY` 也会通过 Python 后端服务所继承的
  `python-backend-<strategy>.yaml` 文件设置特权模式。

Python 后端还会在启动时输出一条警告，指明所使用的策略及其取舍。

## Release 2.3.0, 2026-11-23

### 安全变更

运行代码指标的 Python 代码执行器现在默认对用户代码进行沙箱隔离：

* `PYTHON_CODE_EXECUTOR_PROCESS_NETWORK_ISOLATION`（`process` 策略，即默认值）现在默认值为 `true`。每个 worker 以非特权用户运行，环境最小化且无网络访问。
* `PYTHON_CODE_EXECUTOR_DOCKER_HARDENING`（`docker` 策略）现在默认值为 `true`。执行器容器运行时无 capabilities、根文件系统只读、`/tmp` 为小的 `noexec` 挂载，并设有进程数限制。

保持 python-backend 默认设置的 Docker Compose 和 Helm 部署无需更改：python-backend 以 root 运行，这是进程隔离所需要的。

在以下情况下，请将其中任一设置改回 `false`（在 Helm chart 的 `component.python-backend.env` 下，或作为 Docker Compose 的环境变量）：

* **python-backend 在 `process` 策略下以非 root 运行。** 此时无法应用隔离，因此不会有进程 worker 启动，所有代码指标评估都会失败。python-backend 日志会指明 `PYTHON_CODE_EXECUTOR_PROCESS_NETWORK_ISOLATION` 和失败的步骤。请将其设为 `false`。
* **在 `process` 策略下，代码指标会打开网络连接或读取环境变量。** 隔离的 worker 无法创建 socket，且只能看到最小化的环境，因此这类指标现在会失败。请将 `PYTHON_CODE_EXECUTOR_PROCESS_NETWORK_ISOLATION` 设为 `false`。
* **在 `docker` 策略下，代码指标会写入 `/tmp` 之外、向 `/tmp` 写入超过 16 MB，或启动超过 64 个进程或线程。** 请将 `PYTHON_CODE_EXECUTOR_DOCKER_HARDENING` 设为 `false`，或调高 `PYTHON_CODE_EXECUTOR_DOCKER_TMPFS_SIZE` 和 `PYTHON_CODE_EXECUTOR_DOCKER_PIDS_LIMIT`。

## Release 2.2.101, 2026-10-14

### 关键变更

**仅限 Docker Compose。** 自 2.2.80 起，MinIO 以非 root 用户（`1001:1001`）从加固镜像运行。由更早 release 创建的 `minio-data` 卷（其 MinIO 以 root 运行）对它不可写，MinIO 启动时会报 `file access denied, drive may be faulty` 并中止——磁盘本身没问题，也没有数据丢失。

Compose 栈现在包含一个 `minio-init` 服务，在 MinIO 启动前重新设置卷的属主，因此升级到此 release 会自动修复该问题。不要为了清除该错误而删除卷：其中保存着你的附件。如果无法升级，请参见[故障排查指南](troubleshooting.md)中的「MinIO Fails to Start After Upgrading: Root-Owned Data Volume」了解手动修复方法。

Helm 和 Kubernetes 部署不受影响：Helm chart 一直以 `1001:1001` 运行 MinIO，因此其 PVC 从未保存过 root 所有的数据。

## Release 2.0.3 (Opik 2.0), 2026-04-20

### 向后不兼容变更

Opik 2.0 围绕**项目**组织所有数据。在 Opik 1.x 上创建的数据——数据集、提示词、实验、优化、自动化规则和告警——在你运行将这些项目分配到各项目的后台迁移作业之前，不会显示在 Opik 2.0 UI 中。请遵循 [Opik 2.0 迁移指南](v1_to_v2_migration.md) 获取分步说明，包括必需的作业顺序和事先要进行的数据库备份。

## Release 1.7.15, 2025-05-05

### 关键变更

* 在使用 `opik.sh` 时更新了端口映射 - 这可能影响现有部署
* 修复了使用 Docker compose 部署时的持久化 - 现有部署需要重新配置

## Release 1.7.11, 2025-04-21

### 安全变更

* 更新 Dockerfile 以确保所有容器以非 root 用户运行 - 这是安全关键变更，需要重新创建容器

## Release 1.7.0, 2025-04-09

### 向后不兼容变更

在此 release 中，我们将 Clickhouse 表引擎迁移到其复制版本。迁移是自动进行的，我们预计不会有任何错误。但是，如果你遇到任何问题，请查看[本地部署故障排查部分](local_deployment.md#故障排查)，或随时在 [Opik 仓库](https://github.com/comet-ml/opik/issues)中提交 issue。

## Release 1.0.3, 2024-10-29

### 向后不兼容变更

数据集项的结构已改变，新增了动态字段。在 1.0.3 版本之前记录的数据集项仍会显示，但无法被搜索。
如果你希望将之前的数据集项迁移到新格式，请参阅[数据集项迁移说明](https://github.com/comet-ml/opik/blob/main/apps/opik-backend/data-migrations/1.0.3/README.md)以了解更多信息。

## Release 1.0.2, 2024-10-21

### 向后不兼容变更

* 更新数据集以支持更灵活的数据 schema - 此变更影响数据集项的结构，可能需要对现有的数据集插入代码进行更新。详见[数据集文档](../evaluation/advanced/manage_datasets.md)。
* `context` 字段在[幻觉指标](../evaluation/metrics/hallucination.md)中现在是可选的 - 这可能影响现有的评估配置

## Release 1.0.1, 2024-09-30

### 向后不兼容变更

* 改变了数据集项的插入行为 - 重复项现在会被静默忽略而不是被写入，这可能影响数据收集工作流。详见[数据集文档](../evaluation/advanced/manage_datasets.md)。

## Release 1.0.0, 2024-11-25

### 向后不兼容变更

* 更新 OpenAI 集成以通过 `beta.chat.completions.parse` 跟踪结构化输出调用 - 这可能影响现有的 OpenAI 集成代码。详见 [OpenAI 集成文档](../integrations/openai.md)。
* 修复了 `update_current_span` 和 `update_current_trace` 不支持更新 `output` 字段的问题 - 这可能影响现有的 Trace 更新代码。详见[追踪文档](../tracing/advanced/log_traces.md)。

## Release 1.0.0, 2025-03-17

### 向后不兼容变更

* 在 google.genai 调用中增加了对图片的支持 - 这可能影响现有的 Gemini 集成代码。详见 [Gemini 集成文档](../integrations/gemini.md)。
* [LangFlow 集成](https://github.com/langflow-ai/langflow/pull/6928) 已合并 - 这可能影响现有的 LangFlow 部署