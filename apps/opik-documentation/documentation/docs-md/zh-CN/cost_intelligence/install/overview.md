> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 安装概览

Cost Intelligence 以 Claude Code 插件的形式交付，在每台开发者机器上运行一个本地代理。推广它意味着做两件事：启用插件，以及让它指向你的 Opik 工作区。

不需要在服务器上安装任何东西，在任何受支持的路径中都没有针对单个开发者的手工步骤。

另外两条路径可以替代插件：macOS 应用无需插件即可在设备上捕获流量，遥测导出则什么都不安装。

## 选择推广路径

[MDM](mdm.md)

**推荐。** 用你已经在运行的工具（Jamf、Kandji、Intune、JumpCloud）推送配置，并精确选择哪些设备或组接收它，因此你可以先试点、再分阶段推广。

[托管设置](managed-settings.md)

**最简单。** 在 Claude 管理控制台中粘贴一次 JSON，但它会一次性作用于组织内**每一位**已认证用户。

[macOS 应用](macos-app.md)

通过系统扩展实现透明捕获。覆盖每一位用户，包括在 Claude 桌面应用 Code 标签页中工作的人。
当无法在开发者机器上安装任何东西时，Claude Code 可以改为向 Opik 发送自己的遥测。这条路径只需要设置，且收集的数据更少：参见[遥测导出（无需安装）](claude-code-telemetry.md)。
哪一种更合适：
|                            | MDM                                    | 托管设置                            | macOS 应用                                    |
| -------------------------- | -------------------------------------- | ----------------------------------- | --------------------------------------------- |
| **所需条件**               | 任意 MDM / 配置工具                    | Claude for Teams 或 Enterprise      | MDM + macOS                                   |
| **平台**                   | macOS、Linux、Windows                  | macOS、Linux、Windows               | 仅 macOS                                      |
| **谁接收它**               | 你指定的任意设备或组                   | 组织内每一位已认证用户              | 指定的设备                                    |
| **分阶段 / 试点推广**      | 是                                     | 否，一次性作用于所有用户            | 是                                            |
| **是否需要智能体配置**     | 是（已为你交付）                       | 是（已为你交付）                    | 无需交付——证书信任在设备上设置                |
| **是否拦截 TLS**           | 否                                     | 否                                  | 是，本地拦截                                  |
| **用户能否禁用它**         | 否，强制执行                           | 否，强制执行                        | 否，强制执行                                  |
| **工作量**                 | 低                                     | 最低                                | 最高                                          |
> **提示**
>
> **我们建议大多数组织使用 MDM。** 它使用管理员日常已经在运行的设备工具，并让你决定*谁*接收推广：先从一个团队开始，确认数据按预期到达，然后再扩大范围。托管设置没有定向能力：你一保存，它就会作用于组织内每一位已认证用户，这让试点变得不可能，而一次错误就是全组织范围的。
>
> 当你拥有 Claude for Teams 或 Enterprise、想要尽可能快的路径、并且乐意一次性为所有人启用时，或者当你的开发者机器完全没有集中管理时，请选择**托管设置**。插件捕获的是 Claude Code **CLI**，而不是 Claude 桌面应用；当你希望覆盖每一位用户（包括在 Claude 桌面应用 Code 标签页中工作的人）时，请改用 **macOS 应用**。

## 先在自己的机器上试用

在向整个设备群推送之前，先在自己的机器上安装它。这只需要一分钟，能证明你的工作区凭据确实可用，也为你提供一个已知良好的参照，以便之后设备群推广看起来不对时进行比对。

在 Claude Code 内：

```
/plugin marketplace add comet-ml/cost-intelligence-proxy
/plugin install opik-cipx@opik-enterprise
```

使用下面[配置参考](#配置参考)中的值，在 `~/.opik-cipx/config.toml` 中让它指向你的工作区，然后重启 Claude Code。会话钩子会启动守护进程，并让智能体经由它路由。

运行一次短会话，然后检查发生了什么：

```bash wordWrap
opik-cipx status   # daemon state, effective config, spans shipped
opik-cipx logs     # tail the daemon log
opik-cipx viewer   # local UI: every capture, and where each byte was attributed
```

> **提示**
>
> `opik-cipx viewer` 是回答「它是否捕获了我预期的内容？」最快的方式。它会在你自己的机器上渲染每个捕获的请求，用成本桶为每个区域着色，并且这一切发生在任何数据发出之前。如果仪表盘中的数字看起来不对，这里也是首先要查看的地方。

最后，确认 Trace 已到达你的 Opik 工作区。一旦你看到它成功工作过一次，设备群推广就是同样的配置，只是通过不同机制交付。

## 你需要准备什么

开始任何路径之前：

### 一个用于编码智能体数据的 Opik 工作区

使用专用工作区而不是共享工作区。这样能让设备群范围的智能体流量与单个开发者自己的 Opik 项目隔离。

### 一个工作区范围的 API 密钥

创建**服务账号**密钥并限定为 ingest，而不是个人令牌。在每条推广路径中，该密钥在开发者设备上可读，因此它除写入 Trace 外不应携带任何权限。通过重新部署配置来轮换它。

### 你的 Opik 基础 URL

Opik Cloud 使用 `https://www.comet.com/opik/api`，自托管则使用你自己的源。

> **提示**
>
> **你不必自己拼装这些内容。** 发送邮件至 [sales@comet.com](mailto:sales@comet.com)，说明你要采用的推广路径，我们会回传适用于你工作区的确切配置片段，已填写完毕并可直接粘贴到你的管理控制台或 MDM。这是让首个试点跑起来最快的方式，也能消除最常见的推广错误来源。

## 配置参考

每条路径都设置同样的四个值；只是交付机制不同。

| 变量                  | 用途                                 |
| --------------------- | ------------------------------------ |
| `OPIK_CIPX_BASE_URL`  | 将 Trace 发送到的 Opik 安装          |
| `OPIK_CIPX_WORKSPACE` | 目标工作区                           |
| `OPIK_CIPX_API_KEY`   | 工作区范围的服务账号密钥             |
| `OPIK_CIPX_PROJECT`   | Trace 落入的 Opik 项目               |

可选：

| 变量                          | 用途                                                                                                                       |
| ----------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| `OPIK_CIPX_UPSTREAM_BASE_URL` | 将流量发送到你自己的网关，而不是直接发往提供商（企业 LLM 网关、LiteLLM、Bedrock access gateway）                          |
| `CIPX_CAPTURE_CONTENT`        | 内容捕获。默认关闭；显式设为 `false` 可阻止任何用户启用它                                                                  |
| `CIPX_SENTRY`                 | 设为 `off` 可禁用错误遥测                                                                                                  |

## 收集的数据

只上报计数、成本和结构性元数据。除非显式启用内容捕获，否则**不会**收集提示词和响应内容，并且组织可以将其固定为关闭，使任何单个用户都无法开启。

[数据、隐私与安全](../data-privacy-security.md)

完整的逐字段清单、示例负载、内容捕获控制、数据去向，以及它在传输中和磁盘上如何受到保护。

## 验证推广

在一台目标设备上，于一个新的 Claude Code 会话中：

```bash wordWrap
opik-cipx status          # daemon state, effective config, spans shipped
claude plugin list        # opik-cipx@opik-enterprise -> enabled / managed
```

然后确认 Trace 正在到达目标 Opik 工作区。最后这项检查才是关键：如果工作区凭据没有落地，一台设备看起来可能已完全安装，却什么都没在发送。