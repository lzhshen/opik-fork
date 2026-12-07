> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# OpenWebUI 的可观测性（配合 Opik）

> 从这里开始，将 Opik 集成到你的 OpenWebUI AI 应用中，实现端到端的 LLM 可观测性与监控。

[OpenWebUI](https://openwebui.com/) 是一个可离线运行的自托管 WebUI，支持多种 LLM 运行器，包括 Ollama 和兼容 OpenAI 的 API。OpenWebUI 是开源的，可以轻松部署在你自己的基础设施上。

Opik 为 OpenWebUI 提供开源的可观测性。通过 Pipelines 启用 Opik 集成后，你可以用 Opik 追踪应用数据，从而开发、监控和改进 OpenWebUI 的使用，包括：

* 应用 Trace
* 使用模式
* LLM 交互分析

## 如何将 Opik 与 OpenWebUI 集成

OpenWebUI 中的 Pipelines 是一个与 UI 无关的框架，用于 OpenAI API 插件。它可以注入插件来拦截、处理用户提示词并将其转发给最终的 LLM，从而增强对提示词处理的控制与定制能力。

要用 Opik 追踪应用数据，你可以使用 Opik filter pipeline，它可以对消息交互进行实时监控和分析。

## 设置 OpenWebUI

请确保 OpenWebUI 正在运行。为此，请参阅 [OpenWebUI 文档](https://docs.openwebui.com/)。

## 设置 Pipelines

使用 Docker 启动 Pipelines。使用以下命令启动 Pipelines：

```bash wordWrap
docker run -p 9099:9099 --add-host=host.docker.internal:host-gateway -v pipelines:/app/pipelines --name pipelines --restart always ghcr.io/open-webui/pipelines:main
```

## 将 OpenWebUI 与 Pipelines 连接

在 **Admin Panel > Settings** 中，创建并保存一个类型为 OpenAI API 的新连接，填写以下信息：

* **URL：** `http://localhost:9099/`（之前启动的 Docker 容器所处的位置）
* **Password：** `0p3n-w3bu!`（标准密码）

> **注意**
>
> 如果你的 Open WebUI 运行在 Docker 容器中，请将 API URL 中的 `localhost` 替换为 `host.docker.internal`。

![OpenWebUI 设置](../../_assets/images/950551183c5e-aff1db4a6aa538b388b175b3ced87482ce901d5f438a29a2de11b0b4585be81e.webp)

## 添加 Opik Filter Pipeline

接下来，进入 **Admin Panel > Settings > Pipelines**，添加 Opik Filter Pipeline。配置 pipeline 连接时，使用上一步中配置的相同 URL（`http://localhost:9099`，或者如果 OpenWebUI 在 Docker 中，则为 `http://host.docker.internal:9099`）。使用 *Install from GitHub URL* 选项并填写以下 URL 来安装 Opik Filter Pipeline：

```
https://github.com/open-webui/pipelines/blob/main/examples/filters/opik_filter_pipeline.py
```

接下来，在下方添加你的 Opik API 密钥。如果你还没有注册 Opik，可以在[这里](https://www.comet.com/signup?from=opik)创建账号来获取 API 密钥。

![OpenWebUI 添加 Opik Pipeline](../../_assets/images/943d2af1c114-c6d7a85fc268ca983eada68dac711711108fa585742f511cceaf15570be45257.webp)

### 配置选项

安装 pipeline 后，你可以在 **Pipelines Valves** 部分配置以下阀门：

* **Api Key**：你的 Opik API 密钥（必填）
* **Workspace**：你的 Opik 工作区名称（可选，默认为 "default"）
* **Project Name**：用于组织 Trace 的项目名称（可选）
* **Host**：你的 Opik 实例 URL（Opik Cloud 默认为 `https://www.comet.com/opik/api`）
* **Debug**：启用调试日志（可选）

### 捕获 Token 用量

要为模型捕获 token 用量数据，请进入 OpenWebUI 中的模型设置，并在 *Capabilities* 下勾选 **"Usage"** 复选框。

## 在 Opik 中查看你的 Trace

现在你可以与 OpenWebUI 应用交互，并在 Opik 中查看 Trace。

![Opik 中的 OpenWebUI 示例 Trace](../../_assets/images/1ff7b800dc6f-d1365cb1bdd0b78f2d4b371182857392461948b848dbfa4cc3af06aa130ddf34.webp)

## 了解更多

关于 OpenWebUI Pipelines 的完整指南，请访问 [Pipelines 仓库](https://github.com/open-webui/pipelines)。

要了解有关设置 OpenWebUI 的更多信息，请查看[官方文档](https://docs.openwebui.com/)。

## 反馈

如果你有任何反馈或需求，请创建 [GitHub Issue](https://github.com/comet-ml/opik/issues)。