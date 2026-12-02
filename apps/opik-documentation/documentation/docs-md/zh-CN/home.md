> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 首页

Opik 是一个[开源](https://github.com/comet-ml/opik)平台，帮助你了解 LLM 应用在做什么、衡量它的表现如何，并系统性地改进它。无论你是在构建聊天机器人、RAG 流水线还是多步骤智能体，Opik 都提供了相应的工具，让你从「在我的笔记本上能跑」走到「在生产环境中稳定运行」。

## 端到端 AI 工程

![](../_assets/images/4d5e32d2df6a-0f352b4e1aaa3b5796c2aa07e59052735c9b9cb1d5b0623aabc1d4ca4726843f.webp)

> **提示**
>
> Opik 是开源的！你可以在 [GitHub](https://github.com/comet-ml/opik) 上找到完整源代码，完整的
> 自托管指南见[此处](self-host/local_deployment.md)。

## 如何使用 Opik

> **提示**
>
> **使用 Claude Code、Cursor、VS Code Copilot、Codex 或 opencode？** 安装 [Opik MCP server](prompt_engineering/mcp-server.md)，即可在对话中驱动整个工作区 —— 读取 Trace、为输出打分、保存提示词并运行实验，无需打开界面。

### 查看应用的运行情况

Opik 会记录每一次 LLM 调用、工具调用和智能体步骤，让你可以检查导致任意输出的完整事件链路。只需添加几行代码，你就能获得每个请求与响应的完整日志。

[开始记录 Trace →](observability/getting-started.md)

### 从 Trace 构建测试套件

当你发现某个 Trace 看起来有问题时，把它转化为一个测试用例。使用 [Ollie](ollie.md) 自动完成（只需描述哪里出了问题），或者通过 UI 或 SDK 添加测试用例。然后使用 Ollie 或从 SDK 运行测试套件，验证你的修复。

随着时间推移，你的测试套件会来自真实的生产故障，而非假设的示例。

[构建你的第一个测试套件 →](evaluation/building_evaluation_suites.md)

### 在生产环境中跟踪质量

设置在线评估规则，自动为进入的 Trace 打分，并从项目仪表盘监控反馈分数、延迟、成本和错误率。

[设置生产环境监控 →](production/online-evaluation/rules.md)

### 自动改进提示词

Opik 的优化算法会针对你的指标和数据集测试提示词的多种变体，找出最佳方案，无需手动试错。

[运行你的第一次优化 →](development/optimization-runs/quickstart.md)

## 按功能探索

[快速开始](quickstart.md)

在几分钟内让 Opik 与你现有的 AI 技术栈配合运行。支持 OpenAI、Anthropic、LangChain 以及 50 多种其他提供商和框架。

[MCP Server](prompt_engineering/mcp-server.md)

将 Claude Code、Cursor、VS Code Copilot、Codex 或 opencode 直接连接到你的 Opik 工作区。在对话中读取 Trace、为输出打分并运行实验 —— 无需 UI。

[记录 Trace](tracing/advanced/log_traces.md)

记录每一次 LLM 调用、工具调用和智能体步骤。调试故障、跟踪 token 成本，并了解你的应用在做什么。

[评估性能](evaluation/overview.md)

使用自动化的 LLM 作为评审与启发式指标，为你的应用在幻觉、上下文召回率、相关性等方面打分。

[优化提示词](development/optimization-runs/overview.md)

使用六种优化算法，为智能体中的每个步骤自动生成并测试更好的提示词。

[管理提示词](prompt_engineering/getting-started.md)

存储提示词并对其进行版本管理，在 [Prompt Playground](prompt_engineering/playground.md) 中比较结果，并用不同模型进行试验。

[自托管 Opik](self-host/overview.md)

在本地用 Docker 或在大规模场景下用 Kubernetes 部署到你自己的基础设施上。完全掌控你的数据。

## 实际效果

## 开源访问兼具企业级性能

所有 Opik 版本（[云端](https://www.comet.com/signup?from=llm)、
[开源](https://github.com/comet-ml/opik)和
[企业版](https://www.comet.com/site/pricing/)）都包含完整的 AI 工程功能集，
并运行在 Comet 平台上，具备经过验证的大规模性能，服务于世界上许多
大型组织。