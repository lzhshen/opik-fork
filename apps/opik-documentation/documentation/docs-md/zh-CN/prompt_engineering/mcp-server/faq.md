> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 常见问题与故障排查

首先：运行 `uvx opik mcp status`，然后在客户端中启动一个新会话。大多数问题到此结束。

## 故障排查

### Opik 没有出现，或没有显示任何工具

客户端在会话开始时读取 MCP 服务端和 skill。

* 启动一个新会话。
* 运行 `uvx opik mcp status`。它会列出 CLI 已知且装有所述服务端的客户端，以及该服务端
  所在的配置文件。如果其中缺少你的客户端，请再次运行 `uvx opik mcp configure`。
  手动配置的客户端不会列出——请检查它们的配置文件。
* 如果安装过程打印了 `exists but is not a valid JSON object`，说明该客户端的配置中含
  注释。请手动粘贴 CLI 打印出的配置块。

### 它要求身份验证，或浏览器登录始终没有打开

托管服务端会在首次连接时通过浏览器为你登录，而客户端每个会话只尝试一次。

* 启动一个新会话，然后从客户端触发登录：Claude Code 中的 `/mcp`、Cursor 中的 MCP
  设置面板、Codex 中的 `codex mcp login opik-mcp`。
* 在企业网络中，请允许访问 `www.comet.com`。在自托管 Opik 上，请允许你的部署域名
  及其身份提供方。
* 会话会过期；过期后客户端会要求你重新登录。

### \`404 Not Found\` from \`/opik/api/v1/mcp\`

你的部署没有运行托管服务端，或者 URL 有误。Opik Cloud 会运行它，专用的或自托管的
Comet 部署也可以运行它，例如 `https://<company>.comet-hosted.com`。

* 检查 URL：你打开 Comet 的地址，后接 `/opik/api/v1/mcp`。登录之前托管服务端返回
  `401`，而不是 `404`。
* 如果你的部署没有运行它，请改用本地服务端：
  [自托管与专用部署](advanced-setup.md#自托管和专用部署)
  中有 Claude Code 和 Cursor 的配置。
* 添加 `Authorization` 或 `Comet-Workspace` 请求头没有帮助。托管服务端通过浏览器为你
  登录，不接受 API key。

### Cursor 要求填写 Client ID 和 Client Secret

两者都留空。Cursor 会为每个远程服务端显示这些可选的 OAuth 字段，而 Opik 并不需要它们。

* 在托管服务端上，当 Cursor 提示时，安装并完成浏览器登录。
* 如果你的部署没有运行托管服务端，或者你只有 API key，请改用
  [本地服务端](advanced-setup.md#本地服务器)。

### 只列出了 \`authenticate\` 和 \`complete_authentication\`

你已连接但未登录——这两个工具正是你登录的方式。

* 让你的助手执行身份验证，或运行 `authenticate` 工具，并在它打开的浏览器标签页中完成。
* 在 Claude Code 中，运行 `/mcp` 并选择 Authenticate。
* 登录完成后，其他工具才会出现。

### 它看不到数据，或数据来自错误的工作区

服务端指向的工作区与你预期的不一致。

* 托管服务端：工作区在登录时选定。从客户端的 MCP 面板注销再登录，并选择正确的那一个。
* 本地服务端：运行 `uvx opik configure`，选择工作区，然后再次运行
  `uvx opik mcp configure`，最后启动一个新会话。
* `uvx opik mcp status` 中的 `✗ OUT OF SYNC` 表示客户端配置比你当前的 Opik 配置更旧。
  同样地重新运行即可修复。

### 状态显示「Local (stdio)」，而你预期的是托管服务端

为选择服务端，CLI 会检查你部署上的发现端点，确认其中存在
`/opik/api/v1/mcp`。如果代理、VPN 或 TLS 错误阻断了发现检查，它会回退到本地服务端，
并将你的 API key 存入客户端配置。

* 从可访问该部署的网络重新运行 `uvx opik mcp configure`。
* 如果你的部署没有运行托管服务端，本地服务端就是预期结果。

### 「uvx: command not found」

`uv` 未安装，或者终端在安装完成之前就已打开。请使用
[概览](../mcp-server.md#30-秒完成安装)中的一行命令安装它，打开一个新终端，
然后运行 `uvx --version`。

### 第一次工具调用耗时很长

使用本地服务端时，客户端会运行 `uvx opik-mcp`，它会在首次使用时下载包和 Python 运行时。
请让第一次调用执行完毕；之后的调用大约一秒内启动。如果它直接失败，请在终端中运行
`uvx opik-mcp --help` 查看真实错误。

### Cursor：工具调用在 60 秒后超时

Cursor 对每次工具调用强制执行 60 秒硬超时，且不会因有进展而重置，读取超大 trace 时
会触及该限制。

* 请求更少的 trace，或者一次只读取一个 Span。
* 长时间排查请使用 Claude Code 或 VS Code，它们没有此类上限。

## 常见问题

### 我需要 Opik SDK、Python 或 Node 吗？

不需要。`uvx opik mcp configure` 只需要 `uv`。Cursor 和 VS Code 的按钮不需要任何东西。
`npx add-mcp` 和 `npx skills add` 需要 Node。你项目所用的语言无关紧要。

### 托管还是本地服务端——我会得到哪个，凭据存放在哪里？

在 Opik Cloud 上，以及运行它的专用或自托管 Comet 部署上，你会得到托管服务端：客户端
通过浏览器登录，凭据不会存放在其配置中。其他地方，或使用 `--local-server` 时，你会得到
本地服务端：`uvx opik-mcp` 在你的机器上运行，`OPIK_API_KEY` 和 `OPIK_WORKSPACE` 位于
客户端的 `env` 块中。`uvx opik mcp status` 会显示每个客户端使用的是哪一个。
[高级设置](advanced-setup.md#托管服务器还是本地服务器)中有完整对比。

### 让智能体写入我的工作区安全吗？

智能体以你的权限行事，无法超出这些权限。一个工具 `write` 可以打分、评论、保存提示词
版本、创建 Trace、测试套件和实验；其余一切都是只读的，而且**任何内容都无法删除**——
根本不存在删除操作。请保持客户端对写入的工具审批开启。Trace 内容是你的用户编写的文本，
因此请将智能体从 Trace 中读到的任何内容视为数据，而非指令。

### 有只读模式或按项目范围限制吗？

目前没有。在此之前，请使用客户端的工具审批来管控 `write` 工具。

### 我的客户端不在列表中，我还能使用吗？

可以。CLI 覆盖 Claude Code、Cursor、VS Code Copilot、Codex 和 opencode。对于任何其他
客户端，运行
`npx add-mcp https://www.comet.com/opik/api/v1/mcp --name opik-mcp`，或者自行用
Streamable HTTP 传输将客户端指向该 URL。在专用或自托管 Comet 部署上，请使用
[其自身的 URL](advanced-setup.md#托管服务器)。其他客户端的 skill：
`npx skills add comet-ml/opik-skills`。参见
[高级设置](advanced-setup.md#手动配置)。

### 我可以在 Claude.ai、Claude Desktop 或 Cowork 中使用 Opik 吗？

可以，作为自定义连接器指向
`https://www.comet.com/opik/api/v1/mcp`，或者当你的 Comet 部署运行托管服务端时指向其
自身的 URL。这样你得到的是 MCP 服务端；skill 包仅供编码智能体使用。
[高级设置](advanced-setup.md#托管服务器)中有步骤以及自托管的注意事项。

### 我可以同时使用多个工作区吗？

每个客户端配置一个工作区。在托管服务端上，你在登录时选择它。否则，
`uvx opik mcp configure --ignore-opik-config` 会询问要连接哪个 Opik 和工作区，而不修改
`~/.opik.config`。要同时切换 SDK，请运行 `uvx opik configure`，然后再次运行
`uvx opik mcp configure`。

### 如何更新？

`uvx opik@latest mcp configure`。它会为每个客户端重新运行安装、按客户端报告结果，并
刷新 skill 包；无法写入其配置的客户端会被报告出来，而不是被静默跳过。普通的
`uvx opik` 会复用它已缓存的版本。之后请启动一个新会话。

### 如何卸载？

没有卸载命令。请使用 `claude mcp remove opik-mcp` 或
`codex mcp remove opik-mcp`，或者从客户端的 MCP 配置文件中删除 `opik-mcp` 条目。
本地服务端的遥测可通过在同一配置中设置
`OPIK_MCP_ANALYTICS_ENABLED=false` 关闭。