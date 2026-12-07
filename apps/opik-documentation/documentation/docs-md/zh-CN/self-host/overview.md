> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 概述

你可以通过 [Comet 托管云服务](https://comet.com) 使用 Opik，也可以在自己的基础设施上自托管 Opik。选择自托管 Opik 时，你可以使用包含 Trace、评估等在内的所有 Opik 功能，但不包含用户管理功能。

如果你选择自托管 Opik，可以在两种部署方式中选择：

1. [本地安装](local_deployment.md)：非常适合入门，但尚未达到生产可用标准。
2. [Kubernetes 安装](kubernetes.md)：可在 Kubernetes 集群上运行的生产级 Opik 平台。

## 快速开始

如果你想在本地试用 Opik，我们推荐使用本地安装脚本。假设你已安装 `git` 和 `docker`，只需一行命令即可开始：

### Linux / Mac

```bash wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder

cd opik

# Start the Opik platform

./opik.sh

```

### Windows

```powershell wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder
cd opik

# Start the Opik platform
powershell -ExecutionPolicy ByPass -c ".\opik.ps1"
```

此时 Opik 已可通过

[[http://localhost:5173](http://localhost:5173)](http://localhost:5173)

访问，并且你本地机器上记录的所有 Trace 都会写入这个本地 Opik 实例。为了让 Trace 和其他数据写入你的 Opik 实例，需要确保 Opik SDK 指向你刚启动的 Opik 服务器。你可以运行以下命令完成配置：

```bash wordWrap
# Configure the Python SDK to point to the local Opik platform
opik configure --use_local
```

或者设置 `OPIK_URL_OVERRIDE` 环境变量，Python 和 TypeScript SDK 都会读取它：

```bash wordWrap
export OPIK_URL_OVERRIDE=http://localhost:5173/api
```

如需进一步了解如何管理本地 Opik 部署，请参阅[本地部署指南](local_deployment.md)。

> **提示**
>
> **连接 AI 编码助手。** 开源版 Opik 部署使用本地的
> [Opik MCP server](../prompt_engineering/mcp-server.md)，通过 `uvx` 运行并指向你自己的实例，无需
> 浏览器登录。`opik mcp configure` 会为你的助手（Claude Code、Codex、Cursor
> 等）完成配置。

## SDK 版本兼容性

对于自托管部署，我们建议将 Opik 服务器和各个 SDK 保持在最新版本以获得最佳兼容性。Python SDK（`opik`）、TypeScript SDK（`opik`）和 Opik Agent Optimizer SDK（`opik-optimizer`）均设计为与最新的 Opik 服务器版本配合使用。较旧的 SDK 版本可能不支持较新的服务器功能，而较新的 SDK 版本可能要求服务器达到最低版本。有关特定版本的兼容性说明，请查阅[变更日志](https://www.comet.com/docs/opik/changelog)。

## 高级部署选项

如果你希望在 Kubernetes 集群上部署 Opik，建议按照我们的 [Kubernetes 部署指南](kubernetes.md)操作。

## Comet 托管部署

Opik 平台由 Comet 团队开发和维护。如果你在寻找托管部署方案，欢迎通过 [sales@comet.com](mailto:sales@comet.com) 联系 Comet 团队，或访问 [Comet 网站](https://comet.com)了解更多。