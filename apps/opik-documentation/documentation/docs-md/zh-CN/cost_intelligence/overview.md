> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Cost Intelligence

你的服务商账单告诉你消耗了**多少** token，却没有告诉你这些 token **花在了什么地方**。

与任何其他 LLM 负载相比，这一缺口在编码智能体场景下更为突出。一个 Claude Code 请求在开发者敲下第一个字符之前，就已携带了数千 token 的系统提示词、每个已启用 MCP server 的工具 schema、记忆文件、技能清单、子智能体定义以及累积的对话记录。一个扁平的 token 总数无法告诉你：一次昂贵会话中有 70% 是框架开销，或者某个无人使用的 MCP server 被挂在了每一个请求上。

Cost Intelligence 正是用来弥合这一缺口。它在链路上捕获每一次编码智能体 API 调用，把字节归属到各个成本桶，并提供你实际着手治理所需的按用户、按会话、按仓库视图，同时配套策略控制手段。

> **注意**
>
> Cost Intelligence 是企业版功能，需要工作区管理员权限。如果你的工作区中看不到它，请联系你的 Comet 客户团队。

> **注意**
>
> 你来这里是想**审查**编码智能体做了什么、阅读对话、评估并分享会话，而不是降低支出？那属于 Opik 链路追踪，而非 Cost Intelligence。请前往 [面向编码智能体的可观测性](../integrations/coding-agents.md) 查看各智能体的配置方式。两者并行运行。

## 工作原理

每台开发者机器都运行自己的本地 `opik-cipx` 守护进程。编码智能体通过回环接口与它通信，守护进程把每一次调用原样转发给服务商——没有共享的采集器，你的流量也不会经过 Comet。真正发送到你的 Opik 工作区的是一条独立的、异步的、仅含元数据的 Span 流：token 计数、成本与结构，[绝不含内容](data-privacy-security.md)。图中展示的是最常见的配置，即使用插件路径的 Claud../../cost_intelligence/install/overview.md[安装](install/overview.md)。

![Cost Intelligence 架构：每台开发者机器上的本地 opik-cipx 守护进程把 Claude Code 流量原样转发给 Anthropic，并向 Opik 发送仅含元数据的 Span](../../_assets/images/abc59e069bb2-architecture.svg)

## 你能得到什么

### 精确支出，而非估算

Token 总量直接来自服务商自己的 `usage` 负载，从不估算，也从不重新分词。

### Token 级归属

每次调用都被拆分到 \~20 个成本桶：系统提示词、工具、MCP server、记忆、技能、智能体、思考、工具 I/O、用户输入。

### 按用户可见

一张显示谁在花多少钱的排行榜，带会话级下钻与按仓库的上下文。

### 可执行的节省

带定价的优化建议，通常可在不降低输出质量的前提下削减 **15% 到 30%** 的支出，并可一键作为策略应用。

## 你的 token 实际去了哪里

每一次 Claude Code 调用都会被拆解为驱动它的各项内容：系统提示词、工具 schema、MCP server、记忆文件、技能、子智能体，以及其中某处——开发者真正输入的内容。

![按成本桶拆解的 Claude Code token 支出](../../_assets/images/e9be5e6594e9-6873d02e067d5466ce678504dbbdc6a9b1cf3c95abb06c020aebd773364a7110.webp)

对多数团队而言，令人意外的是这个比例。开发者写的提示词只占你所付费用的一小部分；其余都是框架开销，其中很大一部分是没人选择、也没人使用的配置。

这正是关键所在。一旦你能看清这些驱动项，就能移除那些不产生价值的项。在实践中，这意味着**支出降低 15% 到 30%，而开发者能做的事毫无变化**，因为被砍掉的是未使用的 MCP server、废弃的技能与失控的工具输出，而不是工作本身。

### 构造上即准确

Token 计数来自服务商自己的用量数据，因此你看到的数字能与账单对得上。

### 对开发者不可见

不增加延迟，不改变工作流，出现任何故障时智能体照常继续工作。

### 默认私密

只有计数与元数据离开本机。[绝不含提示词或响应内容。](data-privacy-security.md)

## 支持的智能体

| 智能体          | 状态      |
| --------------- | --------- |
| **Claude Code** | 已支持    |
| **Codex**       | 已支持    |
| **Cursor**      | 已支持    |

对于在服务商前面自建网关的部署（企业 LLM 网关、LiteLLM、AWS Bedrock 访问网关），只需把代理的上游指向该网关即可。见 [安装](install/overview.md)。

## 下一步去哪里

[降低编码智能体支出](reduce-agent-spend.md)

实践手册：该度量什么、浪费藏在哪里，以及哪些策略真正能改变这个数字。

[安装](install/overview.md)

通过托管设置、MDM 或 macOS 应用部署到你的整个机器群。