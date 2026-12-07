> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 的 MCP server

你的编码助手已经在编写代码。将它连接到 Opik，它还能
看到代码在运行时的行为：读取 Trace、找出失败的 Trace、
为它们打分，并基于真实数据而不是你对数据的描述来修复代码。

> **注意**
>
> 如果编码智能体要为某个用户安装它：请先运行 `uvx opik-mcp@latest --help`
> 并按照其中的步骤操作。

## 30 秒完成安装

一键为 Cursor 或 VS Code 配置 Opik Cloud，或复制一段提示词用于任何
其他编码智能体：

[![](../../_assets/images/5f7cbe921630-cursor.svg)Cursor](cursor:////anysphere.cursor-deeplink/mcp/install?name=opik-mcp\&config=eyJ1cmwiOiJodHRwczovL3d3dy5jb21ldC5jb20vb3Bpay9hcGkvdjEvbWNwIn0= "Open Cursor and add the Opik MCP server (Cursor Pro or higher; MCP is not available on the Hobby plan)")

[![](../../_assets/images/eafbf3610625-vscode.svg)VS Code](https://insiders.vscode.dev/redirect/mcp/install?name=opik-mcp\&config=%7B%22type%22%3A%22http%22%2C%22url%22%3A%22https%3A%2F%2Fwww.comet.com%2Fopik%2Fapi%2Fv1%2Fmcp%22%7D "Open VS Code and add the Opik MCP server")

[安装提示词](mcp-server.md "复制一段安装提示词。粘贴到任何编码智能体中。")

> **注意**
>
> Cursor 和 VS Code 按钮连接的是 Opik Cloud。在专用或
> 自托管 Comet 部署（例如 `https://<company>.comet-hosted.com`）上，请改为运行
> 下面的命令：当该部署提供托管服务器时，它会使用你的部署所托管的服务器，
> 否则使用本地服务器。要手动编写配置，参见
> [自托管与专用部署](mcp-server/advanced-setup.md#自托管和专用部署)。

或运行一条命令：它会将你的助手连接到你的 Trace，并教它如何
在一开始就创建 Trace。它需要 [`uv`](https://docs.astral.sh/uv/)，无需
Opik SDK：

### 运行配置命令

```bash wordWrap
uvx opik mcp configure
```

### 如果没有 uv，请先安装

**`macOS / Linux`**

```bash title="macOS / Linux" wordWrap
curl -LsSf https://astral.sh/uv/install.sh | sh
```

**`Windows`**

```powershell title="Windows" wordWrap
powershell -ExecutionPolicy ByPass -c "irm https://astral.sh/uv/install.ps1 | iex"
```

它会检测你的 AI 客户端（Claude Code、Cursor、VS Code Copilot、Codex、
opencode），为你的 Opik 部署选择合适的服务器，完成配置，
安装 Opik 技能包，并检查刚写入的配置是否可用。

### 与你的智能体一起试用

助手的配置在启动时读取，所以在尝试任何操作之前，请**开启一个新会话**。
如果你的客户端要求登录，请在浏览器中完成，然后让你的助手确认连接：

**`检查是否可用`**

```text title="Check it worked" wordWrap
List my Opik projects.
```

想自己编写配置，或 CLI 没有检测到你的客户端？
[高级配置](mcp-server/advanced-setup.md) 为每种客户端提供了确切的配置块。

## 你可以用它做什么

### 为本项目添加埋点

它为你的框架在正确的位置添加 Trace，运行应用，并读回
Trace 以证明它已到达。

### 这条 Trace 为什么失败？

它直接读取整棵 Span 树、错误和反馈分数，
而不是让你把截图粘贴到聊天中。

### 生产环境哪里出了问题？

它会在任意时间窗口内查询失败、最慢和最昂贵的 Trace，
并告诉你它们的共同点。

### 分析你的实验

它找出回归和表现不佳的用例，调试它们背后
的具体 Trace，并将此转化为结论和行动项。

[用例](mcp-server/use-cases.md) 提供了可供粘贴的相应提示词。

## 深入了解

[用例](mcp-server/use-cases.md)

可供粘贴的提示词，按你要完成的目标分组。

[MCP 工具参考](mcp-server/tools.md)

服务器暴露的每个工具、它能读写什么，以及它不能做什么。

[高级配置](mcp-server/advanced-setup.md)

按客户端手动配置、托管服务器与本地服务器、工作区、CI。

[常见问题与排查](mcp-server/faq.md)

它没有连接上，或显示了你意想不到的数据。