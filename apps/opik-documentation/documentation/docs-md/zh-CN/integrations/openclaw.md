> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 OpenClaw

> 安装并配置 OpenClaw 社区插件，将 LLM、工具和智能体的 Trace 导出到 Opik。

[OpenClaw](https://github.com/openclaw/openclaw) 可以通过社区插件包 `@opik/opik-openclaw` 将 Trace 数据发送到 Opik。

该集成会捕获：

* LLM Span（`llm_input`、`llm_output`）
* 工具 Span（`before_tool_call`、`after_tool_call`）
* 智能体级别的运行元数据（`agent_end`、用量/成本诊断信息）

## 前置条件

* [OpenClaw](https://github.com/openclaw/openclaw) `2026.3.2` 或更新版本。
* Opik 项目/工作区信息（用于 Cloud 或 Enterprise 部署）。

## 配置

### 1. 安装插件

```bash wordWrap
openclaw plugins install @opik/opik-openclaw
```

### 2. 配置插件

```bash wordWrap
openclaw opik configure
```

该命令会校验 Opik URL、校验 API Key 访问权限（如需要）、启用插件，并写入插件作用域的配置。

### 3. 检查状态并重启 OpenClaw 网关

```bash wordWrap
openclaw opik status
openclaw gateway restart
```

## 进阶配置（手动 JSON）

仅当你需要显式提交到仓库或模板化的插件配置时才使用此方式。
最新的插件专属选项请参阅 [opik-openclaw](https://github.com/comet-ml/opik-openclaw)。

将以下内容添加到 OpenClaw 配置中：

```json wordWrap
{
  "plugins": {
    "entries": {
      "opik": {
        "enabled": true,
        "config": {
          "enabled": true,
          "apiUrl": "https://www.comet.com/opik/api",
          "apiKey": "your-api-key",
          "projectName": "openclaw",
          "workspaceName": "default",
          "tags": ["openclaw"]
        }
      }
    }
  }
}
```

同时也支持通过环境变量回退：

* `OPIK_API_KEY`
* `OPIK_URL_OVERRIDE`
* `OPIK_PROJECT_NAME`
* `OPIK_WORKSPACE`

## 验证配置

### 1. 检查插件状态

```bash wordWrap
openclaw opik status
```

### 2. 发送消息并在 Opik 中验证 Trace

通过 OpenClaw 发送一条消息，并确认 Trace 出现在已配置的 Opik 项目仪表盘中。

## 已知限制

部分 OpenClaw 内嵌执行路径目前会在没有 `sessionKey` 的情况下发出 `after_tool_call`。插件会使用尽力而为的回退策略（唯一活跃 Trace 或最近的活跃会话），当多个会话并发运行时可能导致工具 Span 关联错误。

## 下一步

如需 OTEL 原生流水线，请参阅 [OpenTelemetry 集成](opentelemetry.md)。