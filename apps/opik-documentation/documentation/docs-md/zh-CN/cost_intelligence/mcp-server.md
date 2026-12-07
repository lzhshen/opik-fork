> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 用 MCP 查询支出

把 Opik MCP server 指向你的 Cost Intelligence 工作区，就能用自然语言向编码智能体询问组织的支出：谁花得最多、哪些技能和 MCP server 物有所值，以及是什么推高了单次会话的成本。智能体读取的正是 Cost Intelligence 仪表盘上的同一批数字，并把每个答案链接到对应页面，供你核对。

> **注意**
>
> 只有管理员可以使用。Cost Intelligence 工作区存放全公司范围的数据，因此访问权仅限管理员，并且 MCP server 只能读取你自己的 API key 所能读取的内容。

## 开始之前

你需要三样东西：

* [`uv`](https://docs.astral.sh/uv/)，用于运行 MCP server。
* 你的 Opik API key，从 [Opik 账户设置](https://www.comet.com/settings/api-keys?utm_source=opik\&utm_medium=docs\&utm_campaign=cost_intelligence) 获取。
* 你的 Cost Intelligence 工作区名称。它由 `__ai_spend_` 加上你的组织 ID 和两个下划线组成，例如 `__ai_spend_XJtf7HIqB9i2K59BxoHmUUGTD__`。要找到你的名称，请在 Opik 的用户菜单中打开 **Cost Intelligence**，然后从浏览器地址栏复制名称，其形式为 `https://www.comet.com/opik/<workspace>/ai-spend/...`。

## 配置

### 安装 uv（如果尚未安装）

**`macOS / Linux`**

```bash title="macOS / Linux" wordWrap
curl -LsSf https://astral.sh/uv/install.sh | sh
```

**`Windows`**

```powershell title="Windows" wordWrap
powershell -ExecutionPolicy ByPass -c "irm https://astral.sh/uv/install.ps1 | iex"
```

之后打开一个新的终端，使 `uvx` 出现在你的 `PATH` 中。

### 把该 server 添加到你的编码智能体

以它自己的名称 `opik-cost-intelligence` 添加，这样它就能与你为常规工作区已在使用的任何 Opik MCP server 并存。

### Claude Code

```bash wordWrap
claude mcp add --scope user opik-cost-intelligence \
  --env OPIK_API_KEY=<your-api-key> \
  --env OPIK_WORKSPACE=<your-cost-intelligence-workspace> \
  -- uvx opik-mcp
```

### Cursor

编辑 `~/.cursor/mcp.json`：

```json wordWrap
{
  "mcpServers": {
    "opik-cost-intelligence": {
      "type": "stdio",
      "command": "uvx",
      "args": ["opik-mcp"],
      "env": {
        "OPIK_API_KEY": "<your-api-key>",
        "OPIK_WORKSPACE": "<your-cost-intelligence-workspace>"
      }
    }
  }
}
```

### Codex

```bash wordWrap
codex mcp add opik-cost-intelligence \
  --env OPIK_API_KEY=<your-api-key> \
  --env OPIK_WORKSPACE=<your-cost-intelligence-workspace> \
  -- uvx opik-mcp
```

其他客户端的情况见 [高级配置](../prompt_engineering/mcp-server/advanced-setup.md#本地服务器)，其中说明了每个客户端把该配置放在哪里。

> **提示**
>
> 在自托管的 Comet 部署上，还需把 `COMET_URL_OVERRIDE` 设置为你的实例 URL。该 server 期望在该 URL 加上 `/opik/api` 处访问 Opik 的 API。如果你的部署在其他主机或路径上提供该 API，还需把 `OPIK_URL` 设置为完整的 API URL。

### 开启新会话并验证是否可用

编码智能体在启动时读取其 MCP 配置，因此请开启新会话，然后询问：

**`Check it worked`**

```text title="Check it worked" wordWrap
Summarize our coding agent spend over the last 30 days.
```

智能体应返回总支出，并与前 30 天做对比。

## 可以问的问题

除非你指明其他时间范围，答案均覆盖最近 30 天。

**`Spend overview`**

```text title="Spend overview" wordWrap
Tell me about our company's AI spend, and break it down for the top 10 token consumers.
```

该期间的总支出，以及十位消耗最多的用户各自把 token 花在了什么上。

**`Most used skills`**

```text title="Most used skills" wordWrap
Which skills do people across the company use the most?
```

哪些技能名副其实，哪些只是给每个请求增加负担。

**`Unused MCP servers`**

```text title="Unused MCP servers" wordWrap
Are we paying for any MCP servers that nobody actually uses?
```

已安装但从未被调用的 MCP server，以及移除它们能节省多少。

**`Duplicate MCP servers`**

```text title="Duplicate MCP servers" wordWrap
Is anyone running the same MCP server in more than one way, for example as a claude.ai connector and as a local install?
```

像 `claude_ai_Notion` 与 `Notion` 这样的重复项，用户为同一套工具定义付了两次费用。

**`Session deep dive`**

```text title="Session deep dive" wordWrap
Walk me through my most recent session. What drove most of its cost?
```

一次会话逐步做了什么，以及哪个成本类别占了主导。

## 故障排查

* **智能体说它无权访问支出数据。** 该 server 指向了错误的工作区。请把 `OPIK_WORKSPACE` 设置为你的 Cost Intelligence 工作区，即以 `__ai_spend_` 开头的那个。低于 0.2.38 的 `opik-mcp` 版本也会出现相同症状；如果 `uvx` 仍在运行缓存中的旧副本，请执行 `uv cache clean opik-mcp`。任何改动之后都要重启编码智能体。
* **智能体报告身份验证或权限错误。** 该 API key 所属账户没有 Cost Intelligence 工作区的访问权。请使用管理员的 key。