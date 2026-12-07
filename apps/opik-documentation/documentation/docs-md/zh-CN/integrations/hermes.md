> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Hermes

> 安装并配置 opik-hermes 插件，将 LLM、工具和智能体的 trace 导出到 Opik。

[Hermes](https://github.com/NousResearch/hermes-agent) 可以通过插件包 [`opik-hermes`](https://github.com/comet-ml/opik-hermes) 将 trace 数据发送到 Opik。

该集成会采集：

* 每个智能体轮次对应一个根 Trace，按 Hermes 的 `session_id` 组织
* LLM Span（`type=llm`）：消息、助手输出、模型/提供商、token 用量与美元成本
* 工具 Span（`type=tool`）：工具参数与结果

## 前置条件

* 已安装 [Hermes](https://github.com/NousResearch/hermes-agent) 智能体框架。
* Opik 项目/工作区信息（用于云端或企业部署）。

## 配置

### 1. 安装插件

```bash wordWrap
pip install opik-hermes
```

安装该包即会自动向 Hermes 注册插件。

### 2. 启用插件

在 `~/.hermes/config.yaml` 的已启用插件中加入 `opik`：

```yaml wordWrap
plugins:
  enabled: [opik]
```

### 3. 配置 Opik 凭证

在 `~/.hermes/.env` 中设置 Opik 环境变量。

对于本地开源版 Opik 部署：

```bash wordWrap
OPIK_URL_OVERRIDE=http://localhost:5173/api
OPIK_PROJECT_NAME=hermes
```

对于 Comet 托管的 Opik：

```bash wordWrap
OPIK_API_KEY=your-api-key
OPIK_WORKSPACE=your-workspace
```

## 验证配置

运行一次 Hermes 对话会话，确认 trace 出现在所配置的 Opik 项目仪表盘中。

## 下一步

如需 OTEL 原生流水线，参见 [OpenTelemetry 集成](opentelemetry.md)。