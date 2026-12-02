> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 高级配置

`uvx opik mcp configure` 覆盖了它能检测到的五种客户端。本页面向其他所有情况：自己编写配置、检查各客户端指向的地址，以及托管服务器与本地服务器的区别。

## 我需要哪种配置？

从 Opik 运行的位置出发：

| 你的 Opik                                                                                 | 使用哪个服务器                                                                                                    | 需要什么                                                                                                         |
| ----------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| Opik Cloud（`www.comet.com`）                                                              | [托管](#托管服务器)，或[本地](#本地服务器)                                                              | 托管服务器需要浏览器登录；本地服务器需要 API key 和工作区                                     |
| 专用或自托管的 Comet 部署，例如 `https://<company>.comet-hosted.com` | 当你的部署运行它时使用[托管](#托管服务器)，否则使用[本地](#自托管和专用部署) | 你打开 Comet 所用的地址。托管服务器需要浏览器登录；本地服务器需要 API key 和你的工作区 |
| 开源 Opik，例如 `http://localhost:5173`                                         | [本地](#开源-opik)                                                                                       | 你的 Opik URL；无需 API key                                                                                             |

`uvx opik mcp configure` 会检查你的部署是否运行托管服务器，并在运行的情况下使用它。托管服务器不接受 API key：它的 URL 无需添加任何 header。如果你只有 API key，请使用本地服务器。

## 检查当前配置

每个 AI 客户端都保存着自己的一份 MCP 配置，并且不会随你的 Opik 配置变化而更新。要查看每个已检测到的客户端指向何处：

```bash wordWrap
uvx opik mcp status
```

```text wordWrap
  Claude Code
    Config        ~/.claude.json
    Connection    Hosted (HTTP + OAuth)
    Reports to    https://www.comet.com/opik/api/v1/mcp
    Status        ✓ in sync with your Opik configuration
```

被标记为 `✗ OUT OF SYNC` 的客户端已与你的 Opik 配置不一致 —— 重新运行 `uvx opik mcp configure` 即可修复。

> **警告**
>
> 客户端在其进程生命周期内会保持 MCP 连接。更改 Opik 配置或重新运行配置后，**请重启你的 AI 客户端**，以便重新连接。

## 托管服务器还是本地服务器

`uvx opik mcp configure` 会自动选择正确的一种。手动配置时，这一区别很重要：

|              | 托管服务器                                                          | 本地服务器                          |
| ------------ | ---------------------------------------------------------------------- | ------------------------------------- |
| 可用范围 | Opik Cloud，以及运行它的专用或自托管 Comet 部署 | 处处可用，并支持 `--local-server` |
| 传输方式    | 在你的 Comet 地址上通过 HTTP 访问 `/opik/api/v1/mcp`                       | 通过 stdio 运行 `uvx opik-mcp`             |
| 凭据  | 浏览器登录（OAuth）；**不存储 API key**                         | 客户端配置中的 `OPIK_API_KEY` |
| 工作区    | 在登录时选择                                                      | 写入客户端配置      |
| 需要 `uv`   | 仅在配置命令时需要                                             | 是，每次运行都需要                        |

> **警告**
>
> 使用本地服务器时，工作区会被写入客户端配置，因此必须是正确的那一个。如果你的 Opik 配置未指定工作区，而你的账号下有多个工作区，配置会**停止**而不是猜测 —— 否则你的智能体会从错误的工作区读取真实 Trace，并自信地报告出来。请运行 `uvx opik configure`，选择工作区，然后重新运行 `uvx opik mcp configure`。

## 手动配置

任何 MCP 客户端都可以用一行命令接入托管服务器。在专用或自托管的 Comet 部署上，替换为[它自己的 URL](#托管服务器)：

```bash wordWrap
npx add-mcp https://www.comet.com/opik/api/v1/mcp --name opik-mcp
```

[`add-mcp`](https://github.com/neon-solutions/add-mcp) 会把该 URL 写入 Windsurf、Zed、Gemini CLI、Claude Desktop、Goose、Cline、Kiro 等十多个客户端。客户端必须支持远程 MCP 服务器的浏览器登录（OAuth）；否则托管端点会返回 401。

对于 CLI 未覆盖的客户端上的 skill 包，社区 [`skills`](https://github.com/vercel-labs/skills) CLI 了解 76+ 个智能体的 skill 目录（需要 Node.js）：

```bash wordWrap
npx skills add comet-ml/opik-skills
```

### 托管服务器

下面每个客户端都需要托管服务器的 URL：即你打开 Comet 所用的地址，后接 `/opik/api/v1/mcp`。

| 你的 Opik                                   | 远程 MCP 服务器 URL                                |
| ------------------------------------------- | ---------------------------------------------------- |
| Opik Cloud                                  | `https://www.comet.com/opik/api/v1/mcp`              |
| 专用或自托管的 Comet 部署 | `https://<company>.comet-hosted.com/opik/api/v1/mcp` |

下面的示例使用 Opik Cloud 的 URL；请替换为你的。在你登录之前，托管服务器会返回 `401 Unauthorized`。返回 `404 Not Found` 表示你的部署没有运行它：此时请使用[本地服务器](#自托管和专用部署)。在开源 Opik 上，开启 [MCP OAuth](../../self-host/configure/mcp-oauth.md) 只会添加登录路由，并不会添加 MCP 服务器本身。

#### Claude Code

```bash wordWrap
claude mcp add --transport http opik-mcp https://www.comet.com/opik/api/v1/mcp
```

或者编辑 `~/.claude.json`：

```json wordWrap
{
  "mcpServers": {
    "opik-mcp": {
      "type": "http",
      "url": "https://www.comet.com/opik/api/v1/mcp"
    }
  }
}
```

重启 Claude Code，完成浏览器登录，然后询问你的助手：

**`Check it worked`**

```text title="Check it worked" wordWrap
List my Opik projects.
```

#### Cursor

编辑 `~/.cursor/mcp.json`（全局）或 `.cursor/mcp.json`（项目级）：

```json wordWrap
{
  "mcpServers": {
    "opik-mcp": {
      "type": "http",
      "url": "https://www.comet.com/opik/api/v1/mcp"
    }
  }
}
```

重新加载 Cursor 并完成浏览器登录。MCP 需要 Cursor Pro 或更高版本的套餐。

#### VS Code Copilot

在工作区中创建或打开 `.vscode/mcp.json`：

```json wordWrap
{
  "servers": {
    "opik-mcp": {
      "type": "http",
      "url": "https://www.comet.com/opik/api/v1/mcp"
    }
  }
}
```

重新加载窗口并完成浏览器登录。

#### Codex

```bash wordWrap
codex mcp add opik-mcp --url https://www.comet.com/opik/api/v1/mcp
```

用 `codex mcp get opik-mcp` 确认，启动新会话并完成浏览器登录。

#### Claude Desktop

Claude 把远程 MCP 服务器称为**自定义连接器**，并通过 UI 而非配置文件添加。

* Pro 或 Max：**Customize → Connectors → + → Add custom connector**，然后粘贴 URL。Advanced settings 留空。
* Team 或 Enterprise：由所有者添加，路径为
  **Organization settings → Connectors → Add → Custom → Web**。

在完成登录之前，该连接器只会列出 `authenticate` 和 `complete_authentication` 工具。其余工具会在之后出现。

> **注意**
>
> Claude 是从 Anthropic 的云访问服务器，而不是从你的机器，因此自托管部署必须能从公网访问。位于 `localhost` 或 VPN 之后的部署无法访问 —— 请改用本地服务器。

### 本地服务器

本地服务器通过 `uvx opik-mcp` 按需运行，凭据放在客户端的 `env` 块中。

> **提示**
>
> `OPIK_WORKSPACE` 是**可选的** —— 省略它时服务器使用 `default` 工作区，这对开源 Opik 是正确的。在 Opik Cloud 和 Comet 部署上请设置它。

#### Claude Code

```bash wordWrap
claude mcp add --transport stdio opik-mcp \
  --env OPIK_API_KEY=<your-key> \
  --env OPIK_WORKSPACE=<your-workspace> \
  -- uvx opik-mcp
```

或者编辑 `~/.claude.json`：

```json wordWrap
{
  "mcpServers": {
    "opik-mcp": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>"
      }
    }
  }
}
```

重启 Claude Code 并用 `/mcp` 验证。

#### Cursor

编辑 `~/.cursor/mcp.json`（全局）或 `.cursor/mcp.json`（项目级）：

```json wordWrap
{
  "mcpServers": {
    "opik-mcp": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>"
      }
    }
  }
}
```

重新加载 Cursor；`opik-mcp` 旁边的绿点表示连接成功。

#### VS Code Copilot

创建或打开 `.vscode/mcp.json`，或运行 **MCP: Open User Configuration** 命令将其添加到全局配置：

```json wordWrap
{
  "servers": {
    "opik-mcp": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>"
      }
    }
  }
}
```

重新加载窗口。服务器可达后，Copilot Chat 的 **MCP** 指示器会显示 `opik-mcp`。

#### Codex

```bash wordWrap
codex mcp add opik-mcp \
  --env OPIK_API_KEY=<your-key> \
  --env OPIK_WORKSPACE=<your-workspace> \
  -- uvx opik-mcp
```

或者向 `~/.codex/config.toml` 添加一个 `[mcp_servers.opik-mcp]` 表：

```toml wordWrap
[mcp_servers.opik-mcp]
command = "uvx"
args = ["opik-mcp"]

[mcp_servers.opik-mcp.env]
OPIK_API_KEY = "<your-key>"
OPIK_WORKSPACE = "<your-workspace>"
```

> **注意**
>
> `uvx opik mcp configure --ai-client codex` 会驱动 `codex` CLI，而不是直接编辑 `config.toml`，因此你的注释和格式会被保留。

#### opencode

编辑 `~/.config/opencode/opencode.json`（或 `$OPENCODE_CONFIG_DIR` 中的文件）。opencode 使用自己的术语：用 `local` 而不是 `stdio`，用单个 `command` 列表，用 `environment` 而不是 `env`：

```json wordWrap
{
  "mcp": {
    "opik-mcp": {
      "type": "local",
      "command": ["uvx", "opik-mcp"],
      "environment": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>"
      },
      "enabled": true
    }
  }
}
```

### 自托管和专用部署

当你的专用或自托管 Comet 部署运行托管服务器时，请使用它：把客户端指向[你部署的 URL](#托管服务器)，或让 CLI 写入。它只需要这个 URL：

```bash wordWrap
uvx opik mcp configure --ai-client cursor --deployment self-hosted \
  --url https://<company>.comet-hosted.com
```

否则请使用本地服务器，并告诉它你的 Comet 在哪里。你需要三个值：

| 变量             | 值                                                                                                              | 在哪里找到                                               |
| -------------------- | ------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------------------- |
| `COMET_URL_OVERRIDE` | 你打开 Comet 所用的地址，不带 `/opik`，也不带结尾斜杠，例如 `https://<company>.comet-hosted.com` | 浏览器的地址栏。服务器会自行添加 `/opik/api` |
| `OPIK_API_KEY`       | 你的 API key                                                                                                       | 账号设置，或 Comet 右上角的用户菜单   |
| `OPIK_WORKSPACE`     | 你的工作区名称                                                                                                | 地址栏中 `/opik/` 之后的部分                          |

#### Claude Code

```bash
claude mcp add --transport stdio opik-mcp \
  --env OPIK_API_KEY=<your-key> \
  --env OPIK_WORKSPACE=<your-workspace> \
  --env COMET_URL_OVERRIDE=https://<company>.comet-hosted.com \
  -- uvx opik-mcp
```

或者编辑 `~/.claude.json`，或你项目中的 `.mcp.json`：

```json
{
  "mcpServers": {
    "opik-mcp": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>",
        "COMET_URL_OVERRIDE": "https://<company>.comet-hosted.com"
      }
    }
  }
}
```

重启 Claude Code 并用 `/mcp` 验证。

#### Cursor

编辑 `~/.cursor/mcp.json`（全局）或 `.cursor/mcp.json`（项目级）：

```json
{
  "mcpServers": {
    "opik-mcp": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-key>",
        "OPIK_WORKSPACE": "<your-workspace>",
        "COMET_URL_OVERRIDE": "https://<company>.comet-hosted.com"
      }
    }
  }
}
```

重新加载 Cursor；`opik-mcp` 旁边的绿点表示连接成功。

#### 其他客户端

从[本地服务器](#本地服务器)中取出对应客户端的配置块，并把 `COMET_URL_OVERRIDE` 加入它的 `env` 块（opencode 中为 `environment`，或在 `codex mcp add` 命令行上使用 `--env`）。

或者让 CLI 写入。先在环境中设置 `OPIK_API_KEY`；它不会从命令行读取：

```bash
uvx opik mcp configure --ai-client cursor --deployment self-hosted --local-server \
  --url https://<company>.comet-hosted.com --workspace <your-workspace>
```

在 Opik 位于非默认路径的 Comet 部署上，还需把 `OPIK_URL` 设为完整的 Opik REST 基础地址。

### 开源 Opik

开源 Opik，无论在你自己机器上还是自己的 Kubernetes 集群中，都没有托管服务器：请使用本地服务器。把 `OPIK_URL` 设为完整的 Opik REST 基础地址，例如 `http://localhost:5173/api`，并省略 `OPIK_API_KEY` 和 `OPIK_WORKSPACE`。或者让 CLI 写入：

```bash wordWrap
uvx opik mcp configure --ai-client cursor --deployment local --url http://localhost:5173
```

## 在脚本或 CI 中使用

配置会写入 AI 客户端自己的配置，因此在没有终端的情况下运行时，除非指定客户端，否则什么都不会写入：

```bash wordWrap
uvx opik mcp configure --ai-client cursor --skills
```

`--ai-client` 接受 `claude-code`（或 `claude`）、`cursor`、`vscode`、`codex`、`opencode` 或 `all`；可以重复传入以指定多个。`--skills` 会无提示安装 skill 包，`--no-skills` 则跳过它。

凭据来自 `~/.opik.config`，或来自环境中已有的 `OPIK_API_KEY` 和 `OPIK_WORKSPACE`，例如 CI secret —— 不要把 key 粘贴到命令行上。已保存的 Opik 配置需要 key 却没有时，命令会停止并要求提供 `OPIK_API_KEY`。如果没有 `~/.opik.config`、没有 `OPIK_URL_OVERRIDE` 或 `OPIK_API_KEY`，也没有 `--deployment`，它会使用在 `http://localhost:5173` 应答的本地 Opik。

`--deployment` 则用于选择连接哪个 Opik，并在该次运行中把已保存的配置放到一边。`cloud` 不需要 API key：客户端通过浏览器登录。当 Comet 平台运行托管 MCP 服务器时，`self-hosted` 只需要 `--url`，登录方式相同。没有它，或使用 `--local-server` 时，只从 `OPIK_API_KEY` 读取 key，工作区则从 `--workspace` 或 `OPIK_WORKSPACE` 读取。

```bash wordWrap
uvx opik mcp configure --ai-client cursor --deployment cloud
uvx opik mcp configure --ai-client cursor --deployment local --url http://opik.internal:5173
uvx opik mcp configure --ai-client cursor --deployment self-hosted --url https://comet.example.com
```