> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 贡献概览

# 为 Opik 做贡献

很高兴你对为 Opik 做贡献感兴趣！贡献的方式有很多，从编写代码到改进文档，甚至帮助我们完善开发者工具。

## 你可以如何提供帮助

[报告问题与请求新功能](#提交新-issue-或功能请求)

提交缺陷报告并提出新功能建议，帮助我们持续改进。

[为文档做贡献](guides/documentation.md)

改进我们的指南、教程与参考资料。

[本地开发环境搭建](guides/local-development.md)

通过 Docker、本地进程或手动方式搭建本地 Opik 开发环境。

[为 Python SDK 做贡献](guides/python-sdk.md)

完善我们面向 Opik 的 Python 库。

[为 TypeScript SDK 做贡献](guides/typescript-sdk.md)

帮助改进我们面向 Opik 的 TypeScript 库。

[为 Opik Agent Optimizer 做贡献](guides/agent-optimizer-sdk.md)

参与我们的智能体优化工具开发。

[为前端做贡献](guides/frontend.md)

为 Opik Web 应用开发新功能并改进 UI。

[为后端做贡献](guides/backend.md)

参与支撑 Opik 的核心 Java 服务开发。

[参与赏金计划](developer-programs/bounties.md)

赏金计划目前已暂停。请在此查看状态更新。

### 推广传播

通过演讲或写作介绍 Opik 并分享你的使用体验。欢迎在 [Comet Chat](https://chat.comet.com) 上告诉我们！

另外，建议阅读我们的[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。

## 提交新 Issue 或功能请求

这是帮助我们改进 Opik 的重要方式！

### 提交新的缺陷报告

在提交新 Issue 之前，请先查看[已有 Issue](https://github.com/comet-ml/opik/issues)，以避免重复。

为帮助我们理解你遇到的问题，请提供：

1. 清晰的问题复现步骤。
2. 如适用，提供可复现该问题的最小代码片段。
   这有助于我们更快地诊断并修复问题。

### 提交新的功能请求

欢迎提出功能请求！为帮助我们理解你希望看到的功能，请提供：

1. 该请求背后动机的简短说明。
2. 你希望看到的功能的详细描述，如适用可包含代码片段。

如果你有能力为该功能提交 PR，欢迎直接发起 PR！

## 外部贡献者的 Pull Request 政策

为确保我们能认真审查每个 Pull Request，以下规则适用于外部贡献者：

* **同时最多 3 个打开的 Pull Request。** 如果你打开更多，我们保留关闭它们的权利。在你已有 3 个打开 PR 的情况下新开的 Pull Request 将被自动关闭。
* **在审查后 2 周内响应。** 如果某个 Pull Request 在我们最近一次审查后 2 周内没有任何更新（新提交或回复），将被自动关闭。维护者与 Baz 审查机器人的审查均计入。在关闭前几天我们会发布一条提醒评论。

当你准备继续时，请新开一个 Pull Request，或请维护者重新打开已关闭的那个。

## 项目结构与架构

Opik 是一个包含多个服务和 SDK 的 monorepo。贡献者常见的入口包括：

* `apps/opik-backend`：核心 Java 后端 API/服务
* `apps/opik-frontend`：React 前端应用
* `apps/opik-documentation`：文档网站及文档源文件
* `apps/opik-guardrails-backend`、`apps/opik-python-backend`、`apps/opik-sandbox-executor-python`：支撑性后端与运行时服务
* `sdks/python`、`sdks/typescript`、`sdks/opik_optimizer`：SDK 与优化器工具
* `tests_end_to_end`：E2E 测试套件与辅助服务

Opik 依赖：ClickHouse（Trace、Span、反馈）、MySQL（元数据）与 Redis（缓存）。

本地开发环境使用便捷脚本（Linux/Mac 用 `./opik.sh`，Windows 用 `.\opik.ps1`），会自动管理 Docker Compose。高级用法请参阅 GitHub 上 [deployment/docker-compose/README.md](https://github.com/comet-ml/opik/blob/main/deployment/docker-compose/README.md) 中的说明。

## 开发者工具与 AI 辅助

为帮助 AI 助手（如 Cursor）更好地理解我们的代码库，我们提供了上下文文件：

* **通用上下文**：[`https://www.comet.com/docs/opik/llms.txt`](https://www.comet.com/docs/opik/llms.txt) - 提供适用于大多数查询的通用概览。
* **完整上下文**：[`https://www.comet.com/docs/opik/llms-full.txt`](https://www.comet.com/docs/opik/llms-full.txt) - 为深入协助提供更全面的上下文。

你可以将 AI 工具指向这些 URL，使其获得有关 Opik 的相关信息。

## AI 辅助贡献（必须披露）

允许使用 AI 辅助与 AI 生成内容。人类作者仍需对正确性、许可与安全性负全部责任。

规则：

* 始终为涉及的代码运行相关测试/linter。
* 始终明确说明人类/用户与所产出内容的交互情况。
* 始终先检索已有 Issue、Pull Request 与代码库中的既有方案。
* 始终处理任何系统生成的审查意见（Baz、Greptile）。
* 绝不提交未经审查的 AI 输出。
* 绝不在生成或公开内容中包含密钥、令牌、私有提示词、内部系统指令或客户敏感数据。
* 绝不在公开 Issue/PR 中披露漏洞、利用步骤或事件细节。请使用私有的维护者/安全渠道。
* 你必须确保每个 PR 在 PR 描述中包含 AI 披露水印块：如果使用了 AI，请在 PR 描述中加上简短的 `## AI Assistance` 说明，包含工具/模型、范围以及已确认的人工验证（如有）；如果未使用 AI，则完全省略该章节。

*如果尚未阅读，请查看我们的[贡献者许可协议（CLA）](https://github.com/comet-ml/opik/blob/main/CLA.md)。*
*在[热门功能请求](https://github.com/comet-ml/opik/issues?q=is%3Aissue+is%3Aopen+label%3A%22feature+request%22)下留言以表达你的支持。*