> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 平台架构

Opik 的架构由多个各司其职的服务组成，包括：

* **Java 后端服务**：Java 25 + Dropwizard——REST API、认证、业务逻辑和数据库迁移。
* **Python 后端服务**：Flask + Gunicorn——评估器执行、沙箱化代码执行和优化工作流。
* **前端应用**：TypeScript + React SPA，由 Nginx 提供，Nginx 同时将 API 请求反向代理至后端。
* **SDK**：Python 与 TypeScript 客户端，它们对遥测数据进行批量处理，并通过 REST/HTTP 发送到后端。
* **数据存储**：
  * ClickHouse 用于大规模分析数据（Trace、Span、实验、反馈分数）。
    * 使用 Zookeeper 进行集群协调。
    * 在 Kubernetes 中由 Altinity ClickHouse Operator 管理。
  * MySQL 用于事务数据（项目、数据集、提示词、工作区）。
  * Redis 用于缓存、限流、分布式锁和流（在线评估、实验聚合、作业队列）。
  * MinIO（S3 兼容）用于对象存储（附件、产物、文件上传）。

![架构图](../../_assets/images/8f025818f8ad-cb471e2aecad40b5fe617e0aa27f3f7005552c75ad8f6994bfda2cf4fad92832.webp)

## Java 后端服务

Opik 的主后端使用 Java 25 LTS 和 Dropwizard，构建为提供核心功能公共 API 端点的 RESTful Web 服务。
完整的 API 文档见[此处](../reference/rest-api/overview.md)。

主要职责：

* **REST API**：暴露 Trace、Span、实验、数据集、提示词、反馈分数等端点。
* **认证与授权**：工作区范围内的权限，支持 API key 和基于会话的认证。
* **数据库管理**：连接 ClickHouse（通过 R2DBC 响应式驱动）用于分析，MySQL（通过 JDBI）用于事务状态，Redis（通过 Redisson）用于缓存与流，MinIO 用于文件存储。
* **事件处理**：带虚拟线程的内存事件总线（Guava AsyncEventBus），以及用于分布式异步工作流（如在线评分和实验聚合）的 Redis Streams。
* **Schema 迁移**：基于 Liquibase 的迁移，同时适用于 MySQL 和 ClickHouse，在启动时自动运行。
* **LLM 代理**：集成多个 LLM 提供商（OpenAI、Anthropic、Google Gemini 等），用于 Playground 和 LLM 作为评审的评估器。

在可观测性方面，Opik 使用 OpenTelemetry，因为它厂商中立，且在多种语言和框架中都有广泛支持。它提供了一种统一、一致的方式从所有服务和应用中采集遥测数据。

*你可以在 GitHub 的 [`apps/opik-backend`](https://github.com/comet-ml/opik/tree/main/apps/opik-backend) 文件夹中找到完整的后端代码库。*

## Python 后端服务

Opik 包含一个 Python 后端服务（Flask + Gunicorn），负责需要 Python 执行的工作负载：

* **评估器**：执行自定义 Python 评估代码，根据配置的执行策略在服务内的 worker 进程中或隔离容器中运行（见 [Python 代码执行](#python-代码执行)）。
* **Optimization Studio**：运行基于 LLM 的优化和提示词工程工作流，支持并发作业管理。
* **后台作业**：使用 Redis Queue（RQ）进行异步作业处理，包括评估运行和优化任务。

Java 后端调用 Python 后端执行评估器，两个服务共享 Redis 进行作业协调。

*你可以在 GitHub 的 [`apps/opik-python-backend`](https://github.com/comet-ml/opik/tree/main/apps/opik-python-backend) 文件夹中找到完整的 Python 后端代码库。*

### Python 代码执行

自定义 Python 评估器和 Optimization Studio 的代码指标会运行你 Opik 实例的用户所编写的代码。Python 后端的
`PYTHON_CODE_EXECUTOR_STRATEGY` 设置控制代码在哪里运行：

| 策略                                                                      | 代码运行位置                                                                                                                                                                                                                                                                                                                                                          | 适用场景                                                                                                            |
| ----------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| `process`（Helm chart 和 Docker Compose 中的默认值）                      | 在 Python 后端容器内的 worker 进程中。代码以与 Python 后端服务相同的用户、环境变量和网络访问权限运行。                                                                                                                                                                                                                                                                           | 本地或单用户部署，即所有能创建评估器的用户都是可信的。                                 |
| `docker`（未设置策略时 `opik-python-backend` 镜像的默认值） | 每次评估在独立容器中运行，容器基于 `opik-sandbox-executor-python` 镜像启动。容器以非 root 用户运行，除非 `PYTHON_CODE_EXECUTOR_ALLOW_NETWORK` 为 `true`，否则无网络访问，并有内存限制（`PYTHON_CODE_EXECUTOR_MEM_LIMIT`）。CPU 默认是相对份额；设置 `PYTHON_CODE_EXECUTOR_CPU_LIMIT` 可获得硬性 CPU 限制。 | 由不应访问 Python 后端环境、凭证或网络的用户共享的任何部署。 |

> **警告**
>
> `process` 策略不是安全边界。如果你的实例可被你并不完全信任的用户访问，
> 请使用 `docker` 策略。关闭 Python 评估器（见
> [配置 Python 代码执行](kubernetes.md#配置-python-代码执行)）并不覆盖 Optimization
> Studio 的代码指标，因此它不能替代 `docker` 策略。

`docker` 策略从 Python 后端内部启动容器，因此 Python 后端容器必须以特权模式运行
（Docker-in-Docker）。`process` 策略以非特权方式运行。当 `component.python-backend.env` 中的
`PYTHON_CODE_EXECUTOR_STRATEGY` 为 `docker` 时，Helm chart 会添加特权模式；如果策略来自 `envFrom` 或
`secretRefs`，请自行设置 `component.python-backend.securityContext.privileged: true`。Docker Compose 也会根据
`PYTHON_CODE_EXECUTOR_STRATEGY` 进行设置。
Helm chart 还会以 `RuntimeDefault` seccomp 配置文件运行 Python 后端容器，而 Docker Compose 本就对每个容器应用该配置。

对于 `process` 策略，`PYTHON_CODE_EXECUTOR_PROCESS_NETWORK_ISOLATION`（默认开启）会增加加固：每个评估器
worker 以非特权用户运行，环境最小化且无法打开网络连接。它接受 `true`
或 `false`（空值表示 `true`），其他任何值都会导致启动失败。代码仍共享 Python 后端
容器，因此对于不可信用户，这不能替代 `docker` 策略。

关于如何更改策略，见 [Kubernetes 部署](kubernetes.md#配置-python-代码执行)。

## 前端应用

Opik 的前端是用 Vite 构建、由 Nginx 提供服务的 TypeScript + React 单页应用。Nginx
服务器承担两个角色：

* **静态文件服务**：提供构建后的 React SPA，采用 SPA 式路由（回退到 `index.html`）。
* **API 反向代理**：通过去掉 `/api` 前缀并将请求代理到 8080 端口，把 `/api/*` 请求路由到 Java 后端。这包括对流式端点的 WebSocket 升级支持。

前端使用 TanStack Router 进行基于文件的路由，TanStack React Query 管理服务器状态，Zustand 管理客户端状态。

*你可以在 GitHub 的 [`apps/opik-frontend`](https://github.com/comet-ml/opik/tree/main/apps/opik-frontend) 文件夹中找到完整的前端代码库。*

## SDK

Opik 提供 Python 和 TypeScript 的 SDK。两个 SDK 都实现了异步批处理以优化网络
效率——它们累积单个 Trace 和 Span 操作，并以批量请求发送到后端的
批量端点（`POST /v1/private/traces/batch`、`POST /v1/private/spans/batch` 等）。

|                 | Python SDK                                                      | TypeScript SDK                                         |
| --------------- | --------------------------------------------------------------- | ------------------------------------------------------ |
| **HTTP 客户端** | httpx                                                           | fetch API                                              |
| **批处理**      | 消息队列 + 批管理器，批次内存上限（50MB）                       | 基于防抖的批次队列（默认 300ms / 100 条）              |
| **重试**        | 指数退避（0.5s–10s）                                            | 默认 2 次重试                                          |

*你可以在 GitHub 的 [`sdks/python`](https://github.com/comet-ml/opik/tree/main/sdks/python) 中找到 Python SDK 的代码库，
在 [`sdks/typescript`](https://github.com/comet-ml/opik/tree/main/sdks/typescript) 中找到 TypeScript SDK 的代码库。*

## ClickHouse

ClickHouse 是面向列的 OLAP 数据库，针对大数据集的快速分析进行了优化。Opik 将 ClickHouse
用于需要近实时写入和分析查询的数据：

* Trace 与 Span（LLM 调用记录）
* 反馈分数与评估
* 实验项与结果
* 数据集项

后端通过 HTTP（8123 端口）使用响应式 R2DBC 驱动连接 ClickHouse，实现非阻塞查询。为高吞吐写入启用了异步插入，并支持可配置的批处理和去重。

在 Kubernetes 部署中，ClickHouse 由 [Altinity ClickHouse Operator](https://github.com/Altinity/clickhouse-operator) 管理，它负责集群的供应、扩缩容和监控。Zookeeper 为副本同步提供分布式协调。

![ClickHouse Schema](../../_assets/images/7eb3ebfef9aa-daa107dffe29c8e91af446c7d198f6c3f1b1b816c51dab65cda3d56889d73d4e.webp)*Liquibase 自动化 schema 管理&#x20;*

## MySQL

Opik 使用 MySQL 对数据量较小但关键的数据进行符合 ACID 的事务存储：

* 工作区与用户管理
* 项目元数据
* 数据集与提示词定义（带版本管理）
* 反馈定义
* 自动化规则与告警配置

后端通过 JDBC 连接并使用连接池，支持在云部署中使用带 IAM 认证的 AWS RDS。

![MySQL Schema](../../_assets/images/9974069ceec9-4b9656355a9206eab665a4427b17b907dcfb15ccc4f4d4d0aafaef973d17c9ab.webp)*Liquibase 自动化 schema 管理&#x20;*

## Redis

Redis 在 Opik 的架构中承担多种角色：

* **分布式缓存**：对会话、API key 解析和频繁访问数据进行高速查询。
* **分布式锁**：在后端副本之间协调对共享资源的安全访问（可配置 TTL）。
* **限流**：令牌桶限流，按用户和工作区限制吞吐量。
* **流**：Redis Streams 驱动异步工作流：
  * *在线评估*：消费者组处理 LLM 作为评审的评分和 Python 评估器结果，并支持自动消息认领以实现容错。
  * *实验聚合*：在分布式后端实例间防抖地重算实验指标。
* **作业队列**：Redis Queue（RQ）在 Java 后端和 Python 后端之间协调评估器执行和优化任务的后台作业。

## MinIO（S3 兼容存储）

Opik 使用 MinIO 作为 S3 兼容对象存储，存放不属于关系型或分析数据库的二进制数据：

* Trace 附件（日志、截图等）
* 数据集文件上传（CSV 导入）
* 实验产物
* 自定义评估代码

在生产部署中，MinIO 可以替换为任何 S3 兼容存储服务（例如 AWS S3、Google Cloud Storage）。

## 可观测性

Opik 构建在开源基础设施之上（MySQL、Redis、ClickHouse、Kubernetes），因此可以很容易地集成 Grafana 和 Prometheus 等流行的可观测性栈：

* **OpenTelemetry**：三个应用服务（Java 后端、Python 后端和前端 Nginx）都支持 OpenTelemetry 插桩。可以选择部署 OpenTelemetry Collector 来聚合 Trace 和指标，并将其转发到 Jaeger、Grafana 或任何 OTLP 兼容后端。
* **ClickHouse Operator**：提供实时性能监控，并向 Grafana/Prometheus 导出指标。
* **标准监控**：MySQL、Redis 和 Kubernetes 都有成熟的监控方案，可使用 Prometheus exporter 和 Grafana 仪表盘。