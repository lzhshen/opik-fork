> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 数据、隐私与安全

Cost Intelligence 位于开发者编码智能体流量的通路上，因此想要一个关于「什么东西会离开这台机器」的精确答案是完全合理的。本页就是那个答案，逐字段给出。

简短版本：**只有计数、成本和结构化元数据会被上报。** 提示词与响应内容不会被收集，除非有人显式开启，而且组织可以阻止这种情况发生。

本页描述的是插件和 macOS 应用，在这两种形态中一切都在设备上计算完成。 [遥测导出](install/claude-code-telemetry.md) 路径的工作方式不同，下面 [它自己的一节](#遥测导出路径) 说明了差异。

## 收集了什么

下面每一节列出相关字段，并提供一个真实负载的可展开示例，示例中内容捕获处于 **关闭** 状态（默认值）。其中的取值仅作示意。

### 每次会话

| 字段                | 含义                                                      |
| ------------------- | --------------------------------------------------------- |
| 会话 ID             | 一次编码会话的标识符                                      |
| 工作目录            | 会话运行所在的路径                                        |
| 项目名称            | 解析出的项目标签                                          |
| 用户身份            | 邮箱、用户名、显示名称、组织                              |
| 计费归属            | 套餐、席位等级、计费模式                                  |
| Git 仓库            | 远端 URL、分支、提交 SHA                                  |
| 提交统计            | 每轮的变更文件数与行数。**不含 diff，不含文件名**        |

#### 查看示例会话负载

```json wordWrap
{
  "schema_version": 3,
  "harness": "claude_code",
  "session_id": "9f2c1e84-3b7a-4d21-9c05-71e4a8b6d033",
  "cwd": "/Users/dev/src/payments-api",
  "transcript_path": "/Users/dev/.claude/projects/payments-api/9f2c1e84.jsonl",
  "project": { "name": "payments-api", "source": "git_remote" },
  "identity": {
    "email": "dev@example.com",
    "username": "dev",
    "display_name": "Dev Example",
    "org_name": "Example Inc",
    "plan": "max",
    "seat_tier": "priority",
    "billing_mode": "subscription"
  },
  "repository": {
    "remote": "git@github.com:example/payments-api.git",
    "branch": "feature/idempotency-keys",
    "head_sha": "4c1b9a7e2f8d3a15b6c07e94d2af8b31c5e7d902",
    "dirty": true,
    "commits_in_trace": 1,
    "files_added": 2,
    "files_deleted": 0,
    "lines_added": 148,
    "lines_deleted": 23
  },
  "capture_content": false
}
```

注意提交增量只携带 **计数**。没有文件名，也没有 diff 内容。

### 每次调用

| 字段                | 含义                                                                                                                                  |
| ------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| 模型                | 处理该调用的模型                                                                                                                      |
| 请求 ID             | 提供商自己的请求标识符                                                                                                                |
| Token 计数          | 输入、输出、缓存创建、缓存读取，以及按层级的缓存拆分。**逐字读取自提供商的 usage 负载**，从不由估算得出                              |
| 服务层级            | 标准、批量或优先                                                                                                                      |
| 模型配置            | 强度级别、思考模式、Token 上限、上下文管理                                                                                            |
| 错误                | 状态码与重试次数。**不含错误正文**                                                                                                    |
| 调用结构            | 触发点、轮次与 Trace 标识符、父级链接                                                                                                 |

#### 查看示例调用负载

```json wordWrap
{
  "provider": "anthropic",
  "model": "claude-opus-5",
  "request_id": "req_011CSb4RtqK8vN3wXyZ7Lm2P",
  "trigger": "user_turn",
  "turn_key": "b91f7c3d5a2e08461fd7c9b8e05a3d2f",
  "trace_id": "0193f4c2-8a1e-7b3d-9f05-2c6e8a4b1d77",
  "usage": {
    "input_tokens": 412,
    "cache_creation_input_tokens": 2048,
    "cache_read_input_tokens": 31744,
    "output_tokens": 1893,
    "service_tier": "standard",
    "cache_creation": {
      "ephemeral_5m_input_tokens": 2048,
      "ephemeral_1h_input_tokens": 0
    }
  },
  "config": {
    "effort": "high",
    "thinking_type": "adaptive",
    "max_tokens": 32000
  },
  "total_chars": 138204
}
```

Token 计数直接读取自提供商自己的 `usage` 块，因此能与你的账单对上。

### 每个内容块

请求或响应中每个可分类区域对应一行。正是这一点让成本归属成为可能。

内容哈希替代了内容本身。两个具有相同哈希的块携带相同的字节，因此 Cost Intelligence 可以判断同一个系统提示词、技能或记忆文件在不同调用、不同用户之间反复出现——或者它的两份副本已经产生偏差——而不需要看到任何一个字符的正文。

| 字段                 | 含义                                                                       |
| -------------------- | -------------------------------------------------------------------------- |
| 位置                 | 该块在请求结构中的位置（线上坐标，不是文件路径）                           |
| 成本桶               | 属于 \~20 个类别中的哪一个                                                 |
| 大小                 | 字符数或字节数                                                             |
| 内容哈希             | 该块内容的单向哈希                                                         |
| 媒体类型             | 用于二进制块（图片、PDF）                                                  |
| 工具／资源名称       | 工具、MCP 服务器、技能或智能体的 **名称**。**不含参数或结果**              |
| 缓存状态             | 该块是缓存读取、缓存写入还是全新的                                         |
| 正文                 | **仅在显式启用内容捕获时出现**                                             |

#### 查看示例内容块

```json wordWrap
[
  {
    "path": "system[0]",
    "side": "input",
    "kind": "text",
    "category": "system_prompt",
    "sha256": "3f8a1c9e77b204d6",
    "chars": 8432,
    "cache_control": "1h",
    "cache_status": "read"
  },
  {
    "path": "tools[3]",
    "side": "input",
    "kind": "tool_schema",
    "category": "mcp_tools_active",
    "tool_server": "github",
    "tool_name": "create_issue",
    "sha256": "b1d47e0a92c5f386",
    "chars": 612,
    "cache_status": "read"
  },
  {
    "path": "messages[6].content[0]",
    "side": "input",
    "kind": "text",
    "category": "memory_files",
    "resource": "CLAUDE.md",
    "sha256": "77c2e5b8104af9d3",
    "chars": 1904,
    "cache_status": "read"
  },
  {
    "path": "messages[11].content[0]",
    "side": "input",
    "kind": "text",
    "category": "user_input",
    "sha256": "e904b71c3d8f26a5",
    "chars": 214,
    "cache_status": "fresh"
  },
  {
    "path": "response.content[0]",
    "side": "output",
    "kind": "thinking",
    "category": "thinking",
    "sha256": "5a3f8c11e7b90d42",
    "chars": 4120
  },
  {
    "path": "response.content[2]",
    "side": "output",
    "kind": "tool_use",
    "category": "builtin_tool_call",
    "tool_name": "Edit",
    "tool_use_id": "toolu_01A9bC3dEf5GhJ7k",
    "sha256": "c60b2d9741ea8f35",
    "chars": 806
  }
]
```

每个块都携带类别、大小和哈希。**没有任何块携带 `body` 字段**，因为内容捕获处于关闭状态。那个字段是提示词或响应文本唯一可能出现的地方。

> **注意**
>
> 正是块列表把一个 Token 总数变成成本拆分。上面的 `user_input` 块是 214 个字符，而系统提示词是 8,432 个字符、记忆文件是 1,904 个字符，这个比例正是大多数团队感到意外的。

### 从不收集

|                                        |                                                 |
| -------------------------------------- | ----------------------------------------------- |
| 提示词与响应文本                       | 除非显式启用内容捕获                            |
| 思考文本                               | 除非显式启用内容捕获                            |
| 工具参数与结果                         | 仅名称                                          |
| 源文件内容、diff、文件名               | 仅计数                                          |
| 编码智能体会话记录内容                 | 仅路径。该文件从不被读取                        |
| API 密钥与凭证                         | 在捕获时即被脱敏，早于任何写入                  |
| 请求与响应头                           | 不上报                                          |

## 内容捕获控制项

一个设置决定是否有任何提示词或响应文本离开设备。

|                     |                                                                                               |
| ------------------- | --------------------------------------------------------------------------------------------- |
| **默认**            | 关闭。无需任何配置即可获得私密姿态                                                             |
| **设置位置**        | `CIPX_CAPTURE_CONTENT`，通过受管设置或 MDM 下发                                                |
| **组织否决**        | 显式设为 `false` 即为硬性否决。任何个人用户都无法覆盖                                           |
| **可审计**          | 每次会话都会记录该决定，因此可以查询哪些会话（如果有）上报了内容                                |

> **警告**
>
> 如果你的组织没有固定该值，单个开发者可以自行选择加入。沉默不是否决。对于对知识产权敏感的机群，请显式将 `CIPX_CAPTURE_CONTENT` 设为 `false`，而不是留空。

## 遥测导出路径

使用 [遥测导出](install/claude-code-telemetry.md) 时，设备上没有任何程序计算拆分，因此 Claude Code 会把每次模型调用的请求与回复发送给 Opik，由 Opik 在服务端完成计算。

|                             | 插件与 macOS 应用                                       | 遥测导出                                                    |
| --------------------------- | ------------------------------------------------------- | ----------------------------------------------------------- |
| **离开设备的内容**          | 计数与结构。仅在开启内容捕获时才包含文本                | 每次调用的请求与回复，始终如此                              |
| **Opik 保留的内容**         | 所发送的内容                                            | 计数与结构。仅在开启内容捕获时才包含文本                    |
| **内容捕获开关**            | `CIPX_CAPTURE_CONTENT`                                  | `Cipx-Capture-Content` 请求头，除非设为 `true` 否则关闭     |
| **谁可以开启捕获**          | 开发者，除非组织将其固定为关闭                          | 下发设置的人                                                |
| **思考文本**                | 开启内容捕获时保留                                      | 从不由 Claude Code 发送                                     |

内容捕获关闭时，Opik 只读取每个请求一次以进行度量，并存储大小、哈希和标签。一个请求最多等待其回复 30 分钟，之后两者一起存储；在此期间 Opik 持有的仍然是这些大小、哈希和标签，而不是文本。

收集的字段就是上面列出的那些，区别在于：不收集工作目录、会话记录路径、git 分支、提交与提交统计，也不收集套餐使用状态。

## 策略同步在设备上写入什么

应用 [成本策略](roll-out-cost-policies.md) 时只写入 `~/.claude/settings.json` 和 `~/.codex/config.toml` 中的受管策略键；每个文件的其余部分属于开发者自己。无法解析的设置文件会保持原样，失败仅出现在本地日志和错误遥测中。

## 数据流向何处

| 目的地                         | 用途                                                                  | 控制方式                                                    |
| ------------------------------ | --------------------------------------------------------------------- | ----------------------------------------------------------- |
| 你的模型提供商或网关           | 原始 API 调用，逐字节原样转发                                         | 固有                                                        |
| 你的 Opik 工作区               | 上述各类负载                                                          | 自托管 Opik 可将此保留在你自己的基础设施内                  |
| 错误遥测                       | 崩溃与错误报告，含堆栈。不含请求或响应正文                            | 将 `CIPX_SENTRY` 设为 `off` 以禁用                          |
| 插件分发                       | 插件自动更新                                                          | 关闭市场自动更新                                            |

## 安全

**传输中。** 编码智能体仅通过回环接口与代理通信，因此该流量从不经过网络。代理自有的到模型提供商的 TLS 连接会执行完整证书校验，并通过 HTTPS 上报给 Opik。代理、管理员与查看器监听器拒绝绑定 `127.0.0.1` 以外的任何地址，并且会启动失败而不是绑定公网地址。

**凭证。** 授权请求头在捕获时即被掩码，早于任何写入磁盘。原始请求头原样转发到上游，因此代理对认证是透明的，从不重写调用方的凭证。

**磁盘上。** 本地暂存目录位于 `~/.opik-cipx/`，目录权限 `0700`、文件 `0600`。它是缓冲区而非归档，并受总磁盘上限和保留窗口约束，以先触发者为准。

> **警告**
>
> 内容捕获设置决定的是 **上报给 Opik 的内容**。它不决定本地缓冲区：完整的请求和响应字节无论如何都会写入本地暂存，因为流水线需要据此重新推导成本归属。这些数据从不离开本机、不可被全局读取、并按上述上限过期，但如果你的基线要求更短的窗口，请调低部署配置中的 `raw_retention_days` 和 `disk_cap_bytes`。

**TLS 拦截。** 推荐的插件部署方式（[受管设置](install/managed-settings.md) 与 [MDM](install/mdm.md)）**不会** 终止、解密或检查 TLS，也不安装任何证书。可选的 [macOS 应用](install/macos-app.md) 确实会在本地终止 TLS，它使用每台设备独立的证书颁发机构，其私钥由硬件支撑且不可导出，并限定于模型提供商的主机名。

## 合规与安全审查

如需正式审查，我们可以提供完整的 Cost Intelligence 数据安全与隐私文档，涵盖完整的字段清单、磁盘保留特性、完整的外发目的地列表、子处理方，以及当前的合规认证。

发送邮件至 [sales@comet.com](mailto:sales@comet.com)，我们会转交给相应团队。

## 后续步骤

[安装](install/overview.md)

通过 MDM、受管设置或 macOS 应用部署到你的机群。

[降低编码智能体支出](reduce-agent-spend.md)

把收集到的数据转化为更低的账单。