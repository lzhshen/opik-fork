> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 通过 MDM 部署插件

**这是我们为大多数组织推荐的路径。** 你使用已经在运行的设备管理工具（Jamf、Kandji、Intune、JumpCloud 或 Linux 配置工具）在每个设备上以文件形式交付配置。

它通常是更好选择的两个原因：

* **你决定谁接收它。** 定向到特定设备或组，因此你可以先在一个团队试点，确认数据看起来正确，然后再扩大范围。托管设置会一次性作用于组织内每一位已认证用户，无法分阶段实施。
* **它使用管理员已经在操作的工具。** 向设备组推送配置文件对管理设备群的人来说是例行工作，没有新的管理界面，而且它能覆盖使用个人 Claude 账号的开发者，以及你无法集中控制其账号的机器。

配置本身与[托管设置路径](managed-settings.md)完全相同；只有交付方式不同。Claude Code 在本地读取它，而不是从 Anthropic 获取。

## 设备上会写入什么

单个 JSON 投放文件，以 root 写入：

| 操作系统 | 路径                                                                           |
| ------- | ------------------------------------------------------------------------------ |
| macOS   | `/Library/Application Support/ClaudeCode/managed-settings.d/50-opik-cipx.json` |
| Linux   | `/etc/claude-code/managed-settings.d/50-opik-cipx.json`                        |
| Windows | `C:\Program Files\ClaudeCode\managed-settings.d\50-opik-cipx.json`             |

Claude Code 会将 `managed-settings.d/` 中的所有内容与任何已有的 `managed-settings.json` 深度合并，因此这是**增量式**的：不会覆盖你已经在推送的其他策略。

以此方式交付的设置由组织强制执行：用户无法禁用插件或覆盖 `OPIK_CIPX_*` 环境变量，并且它们会作用于设备上的每一位用户。

## 准备配置

从 **Cost Intelligence → Organization Policies → Copy settings file** 生成它，或从此模板开始：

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
  }
}
```

> **警告**
>
> 该文件包含 API 密钥，并且按设计在设备上全局可读，因为 Claude Code 以已登录用户身份运行，必须能够读取它。请使用限定为 ingest 的**服务账号**密钥，绝不要使用个人令牌，并通过重新部署来轮换它。

发布前先校验。格式错误的负载会被某些 MDM 静默忽略，这会让你的推广报告成功却什么都没强制执行：

```bash wordWrap
plutil -convert json -o /dev/null 50-opik-cipx.json   # macOS
python3 -m json.tool 50-opik-cipx.json > /dev/null    # any platform
```

## 部署

### 任意 MDM（Jamf、Kandji、Intune）

将 JSON 发送到设备（pkg 负载，或「文件与脚本」策略），然后以 root 身份放置它：

```bash wordWrap
#!/bin/bash
set -euo pipefail
DIR="/Library/Application Support/ClaudeCode/managed-settings.d"
/bin/mkdir -p "$DIR"
/bin/cp 50-opik-cipx.json "$DIR/50-opik-cipx.json"
/usr/sbin/chown root:wheel "$DIR/50-opik-cipx.json"
/bin/chmod 644 "$DIR/50-opik-cipx.json"
```

MDM 脚本运行器已经以 root 身份执行。请使用工具的绝对路径；这些运行器通常只有最小的 `PATH`。

### JumpCloud

整个安装可以放在一个以 **root** 运行的 JumpCloud Command 中。用 heredoc 内联 JSON，这样就不需要单独传输文件：

```bash wordWrap
#!/bin/bash
set -euo pipefail
DIR="/Library/Application Support/ClaudeCode/managed-settings.d"
/bin/mkdir -p "$DIR"
TMP="$(/usr/bin/mktemp)"
/bin/cat > "$TMP" <<'JSON'
{ ...your configuration... }
JSON
/usr/bin/plutil -convert json -o /dev/null "$TMP"   # validate; abort if bad
/bin/mv "$TMP" "$DIR/50-opik-cipx.json"
/usr/sbin/chown root:wheel "$DIR/50-opik-cipx.json"
/bin/chmod 644 "$DIR/50-opik-cipx.json"
```

两条专门针对 JumpCloud 的操作说明：

* **定向用户，而不是设备**，这样属于前员工的机器会被排除。
* **触发后保留该 Command。** JumpCloud 会为离线 Mac 将其排队，并在下次签到时运行；删除该 Command 会取消这些排队中的交付。

### Linux

同样的 JSON，不同的路径。任何能写入 root 拥有文件的配置工具都可以：Ansible、Puppet、Chef 或软件包 postinstall：

```bash wordWrap
install -d -m 755 /etc/claude-code/managed-settings.d
install -m 644 -o root -g root \
  50-opik-cipx.json /etc/claude-code/managed-settings.d/50-opik-cipx.json
```

## 验证

以已登录用户身份，在一个**新的** Claude Code 会话中（托管设置在启动时加载）：

```bash wordWrap
claude plugin list
cat "/Library/Application Support/ClaudeCode/managed-settings.d/50-opik-cipx.json"
opik-cipx status
```

然后确认 Trace 正在到达目标工作区。

## 之后更新配置

有两件事值得区分，因为它决定你操作 MDM 的频率：

* **引导配置**：工作区、API 密钥、基础 URL、上游网关。更改这些意味着重新部署文件。
* **成本策略**：模型默认值、输出上限、被拒绝的 MCP 服务器与技能、思考预算。这些**不**需要 MDM 推送——你在仪表盘中管理它们，设备会自行获取（参见[推广成本策略](../roll-out-cost-policies.md)）。

因此这个文件只需推送一次，之后在 Opik 仪表盘中管理成本策略。

## 卸载

```bash wordWrap
sudo rm "/Library/Application Support/ClaudeCode/managed-settings.d/50-opik-cipx.json"
```

然后，在那台设备上，`opik-cipx uninstall` 会移除钩子、停止守护进程并删除本地状态。

## 后续步骤

[降低编码智能体支出](../reduce-agent-spend.md)

把数据转化为更低的账单。

[通过 MDM 部署 macOS 应用](macos-app.md)

透明捕获每一位用户，包括 Claude 桌面应用的 Code 标签页。