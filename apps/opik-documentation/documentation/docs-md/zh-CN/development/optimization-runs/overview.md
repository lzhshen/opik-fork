> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 智能体优化

> 了解 Opik 的自动化 LLM 提示词与智能体优化 SDK。探索 MetaPrompt、Few-shot Bayesian 与 Evolutionary 优化算法以提升表现。

**Opik Agent Optimizer** 是一个开箱即用的开源智能体与提示词优化 SDK。它会利用你已记录到 Opik 的数据集、指标和 Trace，自动调优提示词、工具与智能体工作流。无需手工修改指令并反复重跑评估，只需选择优化器（MetaPrompt、HRPO、Evolutionary、GEPA 等），让它在线运行或在 Docker 与 Kubernetes 中完全离线地为你迭代。

![Opik Agent Optimizer 仪表盘，展示优化进度](../../../_assets/images/6c885e26a9a2-dfc45085258e8caa46a93a958877fe236fd9164a21c3f2ff3fedb21c395b2da8.webp)

## 为什么团队选择 Opik Agent Optimizer

* **自动提示词优化** – 端到端工作流，几分钟即可安装，可本地运行或运行在你的技术栈中。
* **开源且与框架无关** – 无锁定，可在同一个 SDK 中混用 Opik 一方优化器或 GEPA 等社区热门方案。
* **感知智能体** – 优化范围不止系统提示词，还包括 MCP 工具签名、函数调用 schema 与多步智能体工作流。
* **深度可观测性** – 每轮试验都会把提示词、工具调用、Trace 与指标理由记录到 Opik，让你能够解释并有信心地上线改动。

## 核心能力

[优化器套件](algorithms/overview.md)

MetaPrompt、HRPO、Few-Shot Bayesian、Evolutionary、GEPA、参数调优。无需改变工作流即可切换优化器。

[多智能体 + 多提示词](optimization/optimize_agents.md)

优化包含多个提示词、工具与编排逻辑的完整智能体系统，而不只是单条系统消息。

[工具与函数调用](algorithms/tool_optimization.md)

使用相同的指标与数据集，在优化提示词文本的同时优化工具 schema 与函数调用。

[Dashboard 分析](optimization/dashboard_results.md)

跟踪试验、候选、数据集与 Trace 级证据，以解释并自信地交付改进。

[Optimization Studio](optimization_studio.md)

在 UI 中直接运行优化器工作流，无需代码配置，并可复核结果。

[安全与离线](../../self-host/overview.md)

在本地或 Opik Docker 内运行 SDK，让数据留在你的网络内部。

## 工作原理

### 1. 准备数据与指标

使用 Opik 数据集（CSV 上传、API 或 Trace 导出）以及确定性指标/`ScoreResult` 函数。参见 [定义数据集](optimization/define_datasets.md) 与 [定义指标](optimization/define_metrics.md)。

### 2. 选择优化器

为你的任务选择最佳算法（参见 [优化算法](algorithms/overview.md)）。所有优化器暴露相同的 API，因此可以轻松切换或串联运行。

### 3. 检查并上线

结果会出现在 Opik 仪表盘的 **Development → Optimization runs** 下，你可以在提升改动之前对比各轮试验及其提示词。

## 快速开始

* 想要无代码工作流？使用 [Optimization Studio](optimization_studio.md) 在 Opik UI 中运行优化。
* 按照 [快速开始](quickstart.md) 在本地运行你的第一次优化。
* 更偏好 notebook？启动 [Quickstart notebook](quickstart_notebook.md)。
* 需要场景化指导？浏览 [Cookbooks](quickstart_notebook.md)。

## 优化算法

优化器同时实现了专有与开源优化算法。每种算法都有其
优点与局限，我们建议先从 GEPA 或 HRPO（Hierarchical Reflective Prompt Optimizer）
开始尝试：

| **算法**                                                                                                                     | **描述**                                                                                                                                                                                                                                                                            |
| ---------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [MetaPrompt Optimization](algorithms/metaprompt_optimizer.md)                                    | 使用 LLM（「推理模型」）对初始指令提示词进行评审并迭代优化。适合通用的提示词措辞、清晰度与结构性改进。**支持 [MCP 工具调用优化](algorithms/tool_optimization.md)。** |
| [HRPO (Hierarchical Reflective Prompt Optimizer)](algorithms/hierarchical_adaptive_optimizer.md) | 使用分层根因分析来系统性地改进提示词：分批分析失败、综合发现，并处理识别出的失败模式。最适合需要基于「为何失败」的理解进行系统性改进的复杂提示词。            |
| [Few-shot Bayesian Optimization](algorithms/fewshot_bayesian_optimizer.md)                       | 专为聊天模型设计，该优化器使用贝叶斯优化（Optuna）来寻找伴随系统提示词的最佳少样本示例（演示）数量与组合。                                                                                     |
| [Evolutionary Optimization](algorithms/evolutionary_optimizer.md)                                | 采用遗传算法进化提示词种群。能够发现新颖的提示词结构，并支持多目标优化（例如分数对长度）。可使用 LLM 进行高级变异/交叉。                                                                |
| [GEPA Optimization](algorithms/gepa_optimizer.md)                                                | 封装外部 GEPA 包，使用反思模型为单轮任务优化单个系统提示词。需要 `pip install gepa`。                                                                                                                                     |
| [Parameter Optimization](algorithms/parameter_optimizer.md)                                      | 使用贝叶斯优化调优 LLM 调用参数（temperature、top_p 等）。使用 Optuna 进行高效的参数搜索，包含全局与局部搜索阶段。最适合在不改动提示词的情况下调优模型行为。                                                   |

> **提示**
>
> 想看具体数字？查看新的 [优化器基准测试](algorithms/benchmarks.md) 页面，了解最新的性能表格以及自行运行基准测试套件的说明。

## 后续步骤

1. 探索具体的 [优化器](algorithms/overview.md) 了解算法细节。
2. 参考 [FAQ](faq.md) 了解常见问题与疑难排查。
3. 参考 [API Reference](advanced/api_reference.md) 了解详细的配置选项。

> **信息**
>
> 🚀 想看 Opik Agent Optimizer 的实际效果？查看我们的 [示例项目与 Cookbooks](quickstart_notebook.md)，其中包含可运行的 Colab notebook，覆盖真实世界的优化工作流，包括 HotPotQA 与合成数据生成。