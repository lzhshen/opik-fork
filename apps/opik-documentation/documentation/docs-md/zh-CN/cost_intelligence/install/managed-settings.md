> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 通过托管设置部署插件

Claude Code 的**服务器托管设置**让你从 Anthropic 管理控制台向组织内每一位已认证用户交付配置，无需 MDM，也无需逐设备操作，并且它会跟随用户到其登录的任何机器。

这是实现可工作推广最快的路径。代价是它**没有定向能力**：你一保存，配置就会作用于组织内每一位已认证用户，因此无法先在一个团队中试点。

> **注意**
>
> 需要 **Claude for Teams 或 Enterprise**。
>
> 如果你想分阶段推广（先一个团队，再扩大），请改用 [MDM](mdm.md)。那是我们的一般建议，也是当你的开发者使用个人 Claude 账号，或你需要覆盖账号不受你控制的机器时应采用的路径。

## 生成配置

你在这里交付的托管设置就是**引导配置**：它们注册插件并让它指向你的 Opik 工作区。这是部署一次的产物——你不会再为改变支出行为而编辑它。

你的[成本策略](../roll-out-cost-policies.md)不在此文件中。插件运行后，策略会../../../cost_intellig../../../cost_intelligence/install/macos-app.md/mdm.md备——无论使用托管设置、[MDM](mdm.md) 还是 [macOS 应用](macos-app.md)安装，方式都相同。你只为引导配置选择安装方式；策略交付在两种方式下完全一致，由仪表盘实时管理。

从下一步的模板开始，或者在数据开始流动之前，从 Cost Intelligence 的 **Home** 页面获取预填好的引导片段（用工作区范围的密钥替换 API 密钥占位符）。

## 在管理控制台中应用

### 打开托管设置编辑器

在 [Claude.ai](https://claude.ai) 中，前往 **Admin Settings → Claude Code → Managed settings**。

### 粘贴你的配置

粘贴来自 Cost Intelligence 的引导片段，或从此模板开始：

```json wordWrap
{
  "extraKnownMarketplaces": {
    "opik-enterprise": {
      "source": { "source": "github", "repo": "comet-ml/cost-intelligence-proxy" },
      "autoUpdate": true
    }
  },
  "enabledPlugins": {
    "opik-cipx@opik-enterprise": true
  },
  "env": {
    "OPIK_CIPX_BASE_URL": "https://www.comet.com/opik/api",
    "OPIK_CIPX_WORKSPACE": "your-org-cc-workspace",
    "OPIK_CIPX_API_KEY": "<workspace-scoped API key>",
    "OPIK_CIPX_PROJECT": "claude-code"
  },
  "forceRemoteSettingsRefresh": true
}
```

### 保存

客户端会在下次启动时获取配置，对于已经在运行的会话，则会在每小时一次的轮询中获取。

## 各部分的作用

| 键                           | 作用                                                                                                              |
| ---------------------------- | ----------------------------------------------------------------------------------------------------------------- |
| `extraKnownMarketplaces`     | 注册 Comet 插件市场。`autoUpdate: true` 让插件保持最新，无需管理员再次操作。                                      |
| `enabledPlugins`             | 为每位用户强制启用插件。对用户显示为 **managed**，无法禁用。                                                      |
| `OPIK_CIPX_BASE_URL`         | Trace 发往的 Opik 安装。                                                                                           |
| `OPIK_CIPX_WORKSPACE`        | 目标工作区。让设备群流量与开发者的个人 Opik 项目隔离。                                                             |
| `OPIK_CIPX_API_KEY`          | 工作区范围的服务账号密钥。                                                                                         |
| `OPIK_CIPX_PROJECT`          | Trace 落入的 Opik 项目。                                                                                           |
| `forceRemoteSettingsRefresh` | 让客户端及时重新读取设置，而不是等待缓存过期。                                                                     |

> **警告**
>
> 请使用限定为 ingest 的**服务账号** API 密钥，绝不要使用个人令牌。托管设置可被每台设备上的 Claude Code 进程读取，因此从你保存的那一刻起，就应把该密钥视为已分发。通过更新此配置来轮换它。

## 开发者机器上会发生什么

他们无需做任何事。在下次启动 Claude Code 时：

1. 插件安装并注册一个 `SessionStart` 钩子。
2. 该钩子运行 `opik-cipx sync`，它是幂等的：安装一个操作系统守护程序（macOS 上为 launchd，Linux 上为 systemd），使守护进程在崩溃后重启；如果守护进程未运行则启动它；并通过在 `~/.claude/settings.json` 中设置 `ANTHROPIC_BASE_URL` 让 Claude Code 指向本地代理。
3. 捕获开始。此后每个会话都会被自动纳入。
4. 守护进程还会应用你组织的[成本策略](../roll-out-cost-policies.md)——Claude Code 与 Codex 都适用，无需逐次推送。

代理只绑定环回地址，Claude Code 以明文 HTTP 与之通信，因此不安装证书，也不拦截 TLS。

> **提示**
>
> 钩子能容忍二进制缺失：如果安装有任何不完整之处，它会打印提示并让会话继续。Cost Intelligence 的设计目标是从不成为开发者无法工作的原因。

## 验证

在开发者机器上，于一个**新的** Claude Code 会话中：

```bash wordWrap
claude plugin list        # opik-cipx@opik-enterprise -> enabled / managed
opik-cipx status          # daemon up, config resolved, spans shipped
```

然后确认 Trace 正在落入目标 Opik 工作区。这才是真正证明推广成功的检查。

## 使用你自己的网关

如果你的流量经过企业 LLM 网关、LiteLLM 或 AWS Bedrock access gateway，而不是直接发往提供商，请添加其源：

```json wordWrap
{
  "env": {
    "OPIK_CIPX_UPSTREAM_BASE_URL": "https://gateway.internal.example.com"
  }
}
```

网关必须暴露 Anthropic Messages API。由于网关以自己的账号计费，会话会按 API 定价上报，且没有订阅计划，用户身份来自环境通道而不是 OAuth 配置文件。如果你的设备群上 git 和操作系统身份不可靠，请同时设置 `OPIK_CIPX_USER_EMAIL` 和 `OPIK_CIPX_USERNAME`。

## 后续步骤

[降低编码智能体支出](../reduce-agent-spend.md)

既然数据已经在流动，找出并减少浪费。

[通过 MDM 安装](mdm.md)

覆盖那些 Claude 账号不受你集中管理的机器。