> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 为 Cursor 提供可观测性

> 从这里开始，将 Opik 集成到基于 Cursor 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

> **注意**
>
> 如果你希望借助 cursor 把 Opik 集成到你的智能体中，请查看我们预置的提示词：
>
> <path class="st0" d="M457.43,125.94L244.42,2.96c-6.84-3.95-15.28-3.95-22.12,0L9.3,125.94c-5.75,3.32-9.3,9.46-9.3,16.11v247.99c0,6.65,3.55,12.79,9.3,16.11l213.01,122.98c6.84,3.95,15.28,3.95,22.12,0l213.01-122.98c5.75-3.32,9.3-9.46,9.3-16.11v-247.99c0-6.65-3.55-12.79-9.3-16.11h-.01ZM444.05,151.99l-205.63,356.16c-1.39,2.4-5.06,1.42-5.06-1.36v-233.21c0-4.66-2.49-8.97-6.53-11.31L24.87,145.67c-2.4-1.39-1.42-5.06,1.36-5.06h411.26c5.84,0,9.49,6.33,6.57,11.39h-.01Z" />
>
> 在 Cursor 中打开
>
> 下面的指南用于在 Opik 中跟踪你的 Cursor 对话，而不是将你的智能体与 Opik 集成。

Opik 的 Cursor 扩展允许你将所有 Cursor 对话记录到 Opik。这些对话在 Opik 中可用后，
你可以轻松查看并与团队共享。

> **注意**
>
> Cursor 并未为其聊天提供 OpenTelemetry 导出器，因此该扩展是将 Cursor 会话接入 Opik 的受支持方式。
> 如果你想要相反方向——让 Cursor 读取你的 Trace、为输出评分并在聊天中运行评估——该扩展会为你注册
> [Opik MCP server](../prompt_engineering/mcp-server.md)；参见本页的 MCP Server 集成章节。

> **想减少 Cursor 支出而不是查看会话？**
>
> Opik 向你展示 **Cursor 做了什么**。如果你的问题是 **token 去了哪里、如何少花一些**，那就是
> [Cost Intelligence](../cost_intelligence/overview.md)：每一次 Cursor API 调用都会在网络层被捕获，
> 并按系统提示词、工具、MCP server 与用户输入归因，可区分用户与仓库，还提供策略控制，
> 通常可削减 15% 到 30% 的支出。离开机器的只有计数与元数据，绝无内容。它与该扩展并行工作。

![](../../_assets/images/961af3e9045d-dea2bdd12236d1dafae16f8d5c160b47ff0af0677bf5bc43f85653abeef706ec.webp)

## 安装

你也可以手动安装 Cursor 扩展：在文件侧栏顶部的 `Extensions` 标签中搜索 `Opik`。
然后只需点击 `Install` 按钮。

安装 Cursor 扩展

### 配置扩展

要使用该扩展，你需要配置 Opik API key。有几种方式可以做到：

#### 扩展设置

配置扩展最直接的方式是使用扩展设置。

安装扩展后，你会在屏幕左下角看到以下弹窗：

![](../../_assets/images/f44656ccf37f-df930205180780966049543aea016217e0f5b8a66e678ef9bf59aa06ce6fbf1b.webp)

在该弹窗中，点击 `Open Settings`，将 Opik API key 粘贴到 `Opik: Opik API Key` 字段。
你可以在 [Opik 仪表盘](https://www.comet.com/api/my/settings)中找到 API key。

#### 配置文件

你也可以使用主目录中的配置文件（`~/.opik.config`）。虽然可以手动创建该文件
（参考文档见[此处](../tracing/advanced/sdk_configuration.md)），但假设你已安装 Opik Python SDK，
我们推荐使用 `opik configure` 命令为你创建该文件。

扩展安装完成后，所有新的 Cursor 对话都会被记录到 Opik。

## MCP server

要让 Cursor 的智能体读取你的 Trace、为输出评分并运行评估，请连接
[Opik MCP server](../prompt_engineering/mcp-server.md)。一条命令即可完成设置并安装 Opik
技能：

```bash wordWrap
uvx opik mcp configure
```

## Token 用量与成本

每个被记录的对话轮次还会记录它使用了多少 token 以及成本是多少。你会在
每条 Trace 的 LLM Span 上看到模型、提示词与补全 token、缓存读取与写入 token，
以及估算成本。

这些数字直接来自 Cursor 本身，使用你已登录的 Cursor 账户。
你不需要单独的 API key，也不需要是团队管理员。

token 数量会在对话被记录后几秒钟到达，因此 Trace 可能短暂地不显示这些数据。
未产生可计费请求的轮次（例如你取消的请求）会保留其 Trace，但不会附加用量信息。

要关闭此功能，请在扩展设置中将 `Opik: Usage Enrichment Enabled` 设为 false。你的
对话仍会被记录，只是不包含 token 数量或成本。

## 查看你的对话

扩展安装并配置完成后，你的所有对话都会出现在 Opik 的 `cursor` 项目中。要
查看完整对话，可以进入 `threads` 标签并点击任意聊天。

你也可以在 `traces` 标签中点击某条 Trace，查看单个 LLM 响应。在 Trace 侧栏视图中，
可以在 metadata 部分看到完整的 cursor 事件数据。