> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 本地部署

> **重要：** 如果你正在使用或考虑使用 Opik 或 Comet 的企业版，请联系 [Sales@comet.com](mailto:Sales@comet.com) 获取企业版部署文档。

要在本地运行 Opik，我们建议使用 [Docker Compose](https://docs.docker.com/compose/)。它易于设置，可让你在几分钟内上手，**但**不适用于生产部署。如果你希望在生产环境中运行 Opik，我们建议使用我们的 [Kubernetes Helm chart](kubernetes.md)。

在运行安装之前，请确保已安装 Docker 和 Docker Compose：

* [Docker](https://docs.docker.com/get-docker/)
* [Docker Compose](https://docs.docker.com/compose/install/)

> **注意**
>
> 如果你使用 Mac 或 Windows，`docker` 和 `docker compose` 都已包含在 [Docker Desktop](https://docs.docker.com/desktop/) 安装包中。

## 安装

要安装 Opik，你需要克隆 Opik 仓库并运行以下命令：

### Linux / Mac

```bash wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder

cd opik

# Start the Opik platform

./opik.sh

```

现在可以通过 [http://localhost:5173](http://localhost:5173) 访问 Opik

### Windows

```powershell wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder
cd opik

# Start the Opik platform
powershell -ExecutionPolicy ByPass -c ".\opik.ps1"
```

现在可以通过 [http://localhost:5173](http://localhost:5173) 访问 Opik

> **提示**
>
> 要在本地 Opik 实例中使用 Opik Python SDK，你需要运行：
>
> ```bash wordWrap
> pip install opik
>
> opik configure --use_local
> ```
>
> 或在 python 中：
>
> ```python wordWrap
> import opik
>
> opik.configure(use_local=True)
> ```
>
> 这会创建 `~/.opik.config` 文件，用于存储本地 Opik 实例的 URL。

记录到 Opik 平台的所有数据都将存储在 `~/opik` 目录中，这意味着你可以在不丢失任何数据的情况下启动和停止 Opik 平台。

### 安装脚本选项

`opik.sh` 和 `opik.ps1` 脚本支持以下选项：

| 选项           | 说明                                                                                     |
| -------------- | ---------------------------------------------------------------------------------------- |
| `--infra`      | 仅启动基础设施服务（MySQL、Redis、ClickHouse、ZooKeeper、MinIO 等）                      |
| `--backend`    | 启动基础设施和后端服务                                                                   |
| `--guardrails` | 启用护栏，可与其他启动选项组合使用                                                       |
| `--build`      | 启动前从源码构建容器                                                                     |
| `--verify`     | 检查所有容器是否健康                                                                     |
| `--stop`       | 停止所有容器                                                                             |
| `--clean`      | 停止所有容器并移除所有 Opik 数据卷                                                       |
| `--help`       | 显示所有可用选项                                                                         |

> **警告**
>
> `--clean` 选项会移除所有 Opik 数据卷。Opik 平台中存储的所有数据都将丢失且无法
> 恢复。

运行 `./opik.sh --help`（在 Windows 上为 `powershell -ExecutionPolicy ByPass -c ".\opik.ps1 --help"`）以查看完整的选项列表。

## 停止 Opik 平台

你可以通过运行以下命令停止 Opik 服务器：

### Linux / Mac

```bash wordWrap
# Ensure you are running this command for the root of the Opik repository you cloned
./opik.sh --stop
```

### Windows

```powershell wordWrap
# Ensure you are running this command for the root of the Opik repository you cloned
powershell -ExecutionPolicy ByPass -c ".\opik.ps1 --stop"
```

**注意：** 你可以安全地停止 Opik 平台而不会丢失任何数据。

## 升级和重启 Opik 平台

要升级或重启 Opik 平台，你只需再次运行 `opik` 脚本：

### Linux / Mac

```bash wordWrap
# Ensure you are running this command for the root of the Opik repository you cloned
./opik.sh
```

### Windows

```powershell wordWrap
# Ensure you are running this command for the root of the Opik repository you cloned
powershell -ExecutionPolicy ByPass -c ".\opik.ps1"
```

> **提示**
>
> 由于 Docker Compose 部署使用挂载卷，升级 Opik 时你的数据***不会***丢失。
> 你也可以安全地启动和停止 Opik 平台而不会丢失任何数据。

## 高级配置 - Docker compose

直接使用 Docker Compose 而不是 `opik.sh` 或 `opik.ps1`
脚本，可以为你提供一些额外的选项。

### 使用 Docker Compose 启动 Opik

除了使用 `opik.sh` 或 `opik.ps1` 脚本，你也可以直接使用服务 profile 运行
`docker compose` 命令：

```bash wordWrap
# Navigate to the opik/deployment/docker-compose directory
cd opik/deployment/docker-compose

# Start full Opik platform (equivalent to ./opik.sh)
docker compose --profile opik up --detach

# Start only infrastructure services (equivalent to ./opik.sh --infra)
docker compose up --detach

# Start infrastructure + backend services (equivalent to ./opik.sh --backend)
docker compose --profile backend up --detach
```

### 卸载 Opik

要移除 Opik，你可以使用脚本或手动移除容器和卷：

```bash wordWrap
# Using the script (recommended)
./opik.sh --stop

# Or manually remove containers and volumes
cd deployment/docker-compose
docker compose --profile opik down --volumes
```

> **警告**
>
> 移除卷将删除 Opik 平台中存储的所有数据，且无法恢复。除非你确定不再需要 Opik 平台中
> 存储的任何数据，否则我们不建议使用此选项。

### 运行特定版本的 Opik

你可以通过设置 `OPIK_VERSION` 环境变量来运行特定版本的
Opik：

```bash wordWrap
OPIK_VERSION=latest ./opik.sh
```

要在同一 shell 中的多个命令之间保持该版本，请先导出它：

```bash wordWrap
export OPIK_VERSION=latest

./opik.sh
```

### 从源码构建 Opik 平台

你还可以使用提供的脚本从源码构建 Opik 平台：

```bash wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik directory
cd opik

# Build the Opik platform from source
./opik.sh --build
```

这将构建前端和后端 Docker 镜像并启动 Opik 平台。

## 故障排查

如果你在运行 `docker compose` 时遇到此错误

```bash wordWrap
java.lang.Throwable: Code: 139. DB::Exception: No macro 'shard' in config while processing substitutions in '/clickhouse/tables/{shard}/opik/automation_rule_evaluator_logs' at '20' or macro is not supported here. (NO_ELEMENTS_IN_CONFIG) (version 24.3.6.48 (official build))
```

请确保你从 `deployment/docker-compose` 文件夹获取了最新的文件