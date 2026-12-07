> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化器入门手册

> 通过交互式 notebook 学习如何在 HotPotQA 数据集上使用 Opik Agent Optimizer，涵盖环境搭建、配置与优化技巧。

> **信息**
>
> 本示例演示使用 Opik Agent Optimizer 在 HotPotQA 数据集上进行端到端提示词优化。所有
> 步骤、代码与说明都在下方的交互式 Colab notebook 中提供。

> **注意**
>
> 本 notebook 对应 Agent Optimization 导航中的 **Quickstart notebook** 条目。

## 加载示例 Notebook

> **注意**
>
> 要跟随本示例操作，直接打开下方的 Colab notebook 即可。你可以在浏览器中直接运行、修改和试验
> 该工作流——无需本地环境。

| 平台                         | 启动链接                                                                                                                                                                                              |
| ---------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Google Colab（推荐）**     | [![在 Colab 中打开](../../../_assets/images/dfb4615ac36c-colab-badge.svg)](https://colab.research.google.com/github/comet-ml/opik/blob/main/sdks/opik_optimizer/notebooks/OpikOptimizerIntro.ipynb) |
| **GitHub**                   | [在 GitHub 上查看 notebook](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/notebooks/OpikOptimizerIntro.ipynb)                                                                      |

## 你将学到什么

* 如何安装并配置 Opik Agent Optimizer SDK
* 如何为提示词优化配置 Opik Cloud（Comet 账户）
* 如何使用 HotPotQA 数据集进行多跳问答
* 如何定义指标与任务配置
* 如何运行 `FewShotBayesianOptimizer` 并解读结果
* 如何在 Opik UI 中可视化优化运行

## 快速开始

1. 点击上方的 Colab 徽章启动 notebook。
2. 按 notebook 中的分步说明操作。
3. 更多细节参见 [Opik Agent Optimizer 文档](overview.md)。