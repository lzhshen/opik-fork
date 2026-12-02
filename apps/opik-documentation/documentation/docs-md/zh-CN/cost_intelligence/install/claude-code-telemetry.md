> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 遥测导出（无需安装）

这条路径不安装任何东西。Claude Code 可以导出自己的遥测，配合下面的设置，它会将遥测直接发送到 Opik。你只需交付一块设置，方式与你交付任何其他 Claude Code 托管设置相同。

当你无法在开发者机器上安装[插件](mdm.md)或 [macOS 应用](macos-app.md)，或者希望在 macOS、Linux 和 Windows 上采用相同推广方式时，请选择它。

它只覆盖 Claude Code，且收集的数据比其他路径更少。在做出选择之前，请先阅读[这条路径不做什么](#这条路径不做什么)。

## 工作原理

每次模型调用开始时和结束时，Claude Code 都会向 Opik 发送一个事件。这两个事件携带请求和回复。Opik 在服务器端据此计算出成本明细，并将结果存储在你的 AI Spend 工作区中。

> **警告**
>
> 在这条路径上，每次模型调用的请求和回复都会发送到 Opik，以便计算明细。在内容捕获关闭（这是默认值）的情况下，Opik 保留计数并丢弃文本。在插件和 macOS 应用上，明细在设备上计算，除非内容捕获开启，否则不会有任何提示词或响应文本离开设备。

## 开始之前

确认你已具备：

* **访问组织中 AI Spend 工作区**的权限（在 Opik 中），以创建注册令牌。
* **一种交付 Claude Code 托管设置的方式**：你的 MDM，或 Claude 管理控制台。
* **每位用户的工作邮箱**，如果你的开发者不使用 claude.ai 账号登录 Claude Code。参见[用量记在谁名下](#用量记在谁名下)。

## 设置步骤

### 创建注册令牌

在 Opik 中打开你的 AI Spend 工作区，前往 **Enrollment tokens**，然后选择 **Create token**。立即复制该令牌：它以 `opik_cipx_et_` 开头，而该对话框是唯一一次完整显示它的地方。

一个令牌服务于整个设备群。用它发送的用量会落入创建该令牌的工作区。

### 准备设置

从此模板开始。替换令牌，如果你自托管 Opik，还要替换地址：

```json wordWrap
{
  "env": {
    "CLAUDE_CODE_ENABLE_TELEMETRY": "1",
    "OTEL_LOGS_EXPORTER": "otlp",
    "OTEL_EXPORTER_OTLP_PROTOCOL": "http/json",
    "OTEL_EXPORTER_OTLP_ENDPOINT": "https://www.comet.com/opik/api/v1/private/ai-spend/otel/claude-code",
    "OTEL_EXPORTER_OTLP_HEADERS": "Authorization=<enrollment token>",
    "OTEL_LOG_RAW_API_BODIES": "1",
    "CLAUDE_CODE_OTEL_CONTENT_MAX_LENGTH": "100000000",
    "OTEL_METRICS_INCLUDE_REPOSITORY": "1",
    "OTEL_METRICS_INCLUDE_VERSION": "1",
    "OTEL_METRICS_INCLUDE_ENTRYPOINT": "1",
    "CLAUDE_CODE_TETHER_LIVE": "0"
  }
}
```

每一行都是必需的。[设置详解](#设置详解)说明了每一项的作用。

> **警告**
>
> 该文件包含注册令牌，并且设备的每位用户都可读，因为 Claude Code 以已登录用户身份运行，必须能够读取它。该令牌只能将用量发送到你的工作区，无法读回任何内容。

### 交付它

完全按照交付插件设置的方式来交付该文件。两种方式与插件相同，相关页面中有命令：

* **使用你的 MDM**，作为投放文件放在你已经在推送的任何托管设置旁边。遵循[通过 MDM 部署插件](mdm.md#设备上会写入什么)，并沿用该页面的文件名 `50-opik-cipx.json`。在已经拥有插件设置的设备上，新文件会替换它们，因此设备不会同时通过两条路径上报。这样你可以选择哪些设备接收它，从而先从一个团队开始。
* **在 Claude 管理控制台中**，作为托管设置。遵循[通过托管设置部署插件](managed-settings.md#在管理控制台中应用)。这会一次性作用于组织内每一位已登录用户。

Claude Code 在启动时读取托管设置，因此已经在运行的会话会在下次打开时获取它们。

### 验证

让一位用户在新的 Claude Code 会话中运行一个提示词。然后在 Opik 中打开你的 AI Spend 工作区的 **Devices**。每位用户会在那里出现一次，并显示其用量最近到达的时间。

列表中缺失的用户尚未发送任何内容。Claude Code 不会向用户报告上传失败，因此这个页面才是关键检查。

## 用量记在谁名下

Opik 需要每位用户的工作邮箱。它按以下顺序取第一个找到的：

1. **`Cipx-User-Email` 请求头**，当你设置它时。将其添加到 headers 行，并让你的 MDM 为每台设备填入地址：

   ```json wordWrap
   "OTEL_EXPORTER_OTLP_HEADERS": "Authorization=<enrollment token>,Cipx-User-Email=<work email>"
   ```

2. **Claude Code 自行上报的邮箱。** Claude Code 会上报其用户登录所用 claude.ai 账号的地址。

如果两者都不存在，Opik 会拒绝上传。当 Claude Code 与 API 密钥、Amazon Bedrock 或 Google Vertex AI 一起使用时，它不上报邮箱，因此这些设备需要该请求头。

当你希望用量无论开发者使用什么账号登录都记在你目录中的地址名下时，请设置该请求头。管理控制台将同一个文件应用于所有用户，因此无法为每位用户设置不同地址；请改用你的 MDM 来实现这一点。

## 内容捕获

默认情况下，Opik 不保留这条路径的任何提示词或响应文本。若要保留，请在 headers 行中添加 `Cipx-Capture-Content=true`：

```json wordWrap
"OTEL_EXPORTER_OTLP_HEADERS": "Authorization=<enrollment token>,Cipx-Capture-Content=true"
```

该设置作用于接收该文件的设备，因此你可以为一个组开启。Claude Code 从不在遥测中包含思考文本，因此即使开启捕获也不会保留它。

## 替换注册令牌

在这条路径上，Claude Code 每次上传都会发送注册令牌。这使得替换它不同于 macOS 应用：

1. 创建新令牌。
2. 使用新令牌再次交付设置。
3. 在 **Enrollment tokens** 页面观察旧令牌的设备数。随着用户使用新设置打开 Claude Code，该数字会下降。当部分用户此后尚未打开 Claude Code 时，它不会降到零，而且它还会统计使用同一令牌注册 macOS 应用的 Mac。
4. 一旦你预期活跃的用户都已迁移，就停用旧令牌。

> **警告**
>
> 停用令牌会立即停止所有仍在发送该令牌的用户的用量。运行 macOS 应用的 Mac 不受影响，因为它们只使用注册令牌一次。

要停止某位用户的用量，请在 **Devices** 页面撤销该用户。用户被撤销期间发送的用量不会被保留。

## 这条路径不做什么

|                                          | 插件与 macOS 应用                        | 遥测导出                                        |
| ---------------------------------------- | ---------------------------------------- | ----------------------------------------------- |
| **覆盖的编码智能体**                     | Claude Code、Codex、Cursor               | 仅 Claude Code                                  |
| **成本策略**                             | 从仪表盘应用到设备                       | 不应用。设备上没有任何东西会获取它们            |
| **明细在哪里计算**                       | 在设备上                                 | 在 Opik 中，根据上传的请求和回复计算            |
| **Git 分支、提交与变更计数**             | 收集                                     | 不收集。只有仓库地址                            |
| **套餐用量状态**                         | 收集                                     | 不收集                                          |
| **设备离线期间的用量**                   | 保留在设备上并在稍后发送                 | 丢失                                            |

在设备上只运行一条路径，不要同时运行两条。同时拥有插件或 macOS 应用以及这些设置的设备，会把每次调用上报两次。

## 设置详解

| 设置                                                              | 作用                                                                                                                                               |
| ----------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| `CLAUDE_CODE_ENABLE_TELEMETRY`                                    | 开启 Claude Code 的遥测。                                                                                                                          |
| `OTEL_LOGS_EXPORTER`, `OTEL_EXPORTER_OTLP_PROTOCOL`               | 通过 HTTP 发送事件。                                                                                                                               |
| `OTEL_EXPORTER_OTLP_ENDPOINT`                                     | 发送位置：你的 Opik 地址后接 `/v1/private/ai-spend/otel/claude-code`。                                                                             |
| `OTEL_EXPORTER_OTLP_HEADERS`                                      | 注册令牌，以及可选的邮箱和内容捕获开关，用逗号分隔。                                                                                              |
| `OTEL_LOG_RAW_API_BODIES`                                         | 包含每次模型调用的请求和回复。没有它就没有可供拆分成本的内容。                                                                                    |
| `CLAUDE_CODE_OTEL_CONTENT_MAX_LENGTH`                             | 阻止 Claude Code 截断长请求。使用默认值时，大多数请求会不完整地到达，无法读取。                                                                   |
| `OTEL_METRICS_INCLUDE_REPOSITORY`                                 | 添加仓库地址。                                                                                                                                     |
| `OTEL_METRICS_INCLUDE_VERSION`, `OTEL_METRICS_INCLUDE_ENTRYPOINT` | 添加 Claude Code 版本，以及会话是否为交互式。                                                                                                      |
| `CLAUDE_CODE_TETHER_LIVE`                                         | 让 Claude Code 完整发送每个请求。没有它，每次请求的大部分内容都会从遥测中缺失，其成本会显示为未归属。                                            |

## 移除

移除设置文件，或管理控制台中的托管设置。Claude Code 会在下次启动时停止发送遥测。设备上没有其他需要清理的内容。

## 后续步骤

[数据、隐私与安全](../data-privacy-security.md)

每条路径收集什么，以及什么内容永远不会被保留。

[降低编码智能体支出](../reduce-agent-spend.md)

把数据转化为更低的账单。