> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# MCP OAuth

[Opik 的 MCP 服务器](../../prompt_engineering/mcp-server.md)允许编码智能体读取和写入你的工作区。在 Opik Cloud 上，智能体通过浏览器登录，不存储 API key。自托管部署也能提供同样的能力，但 MCP OAuth 授权服务器**默认关闭**——在你开启它之前，端点没有登录路由，智能体必须改用本地服务器并在其配置中提供 API key。

## 开启它

在 Helm chart 中启用 `mcpOAuth.enabled`，并在后端同时设置：

| 设置                | 值                                             |
| ------------------- | ---------------------------------------------- |
| `MCP_OAUTH_ENABLED` | `true`                                         |
| `OPIK_BASE_URL`     | 部署的公开根地址，**不要**包含 `/api`          |

> **警告**
>
> `OPIK_BASE_URL` 不能以 `/api` 结尾。服务器会在其后面追加 `/api/v1/mcp` 以构建 MCP 资源 URI，因此已经以 `/api` 结尾的值会公布错误的 URI，导致登录失败。对于部署在 `https://opik.example.com/opik/api` 的实例，应将其设为 `https://opik.example.com/opik`。

## 让客户端指向它

开启后，MCP 服务器 URL 就是你的 Opik API 基础地址加上 `/v1/mcp`——对于上面的示例，即 `https://opik.example.com/opik/api/v1/mcp`。用户可以运行 `uvx opik mcp configure`，它会检测托管服务器并注册它，或按[高级设置](../../prompt_engineering/mcp-server/advanced-setup.md#托管服务器)手动配置。

> **注意**
>
> Claude Desktop 等桌面客户端从厂商的云端而非用户机器访问服务器，因此即使开启了 MCP OAuth，部署在 `localhost` 上或位于 VPN 之后的实例对它们来说仍不可达。这些用户需要使用本地服务器。