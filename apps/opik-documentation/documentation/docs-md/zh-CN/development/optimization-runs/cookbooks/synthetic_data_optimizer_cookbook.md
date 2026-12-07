> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 合成数据优化器 Cookbook

> 了解如何通过交互式 notebook 从 Opik traces 生成合成问答数据，并使用 MetaPromptOptimizer 优化提示词。

> **Info**
>
> 本页面是合成数据工作流的高层入口。使用 notebook 或 SDK 脚本可以端到端运行完整示例。

## 启动示例

> **注意**
>
> notebook 是在浏览器中探索合成数据优化的最快方式。

| Platform                     | Launch Link                                                                                                                                                                                                   |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Google Colab（推荐）** | [![Open in Colab](../../../../_assets/images/dfb4615ac36c-colab-badge.svg)](https://colab.research.google.com/github/comet-ml/opik/blob/main/sdks/opik_optimizer/notebooks/OpikSyntheticDataOptimizer.ipynb) |
| **GitHub**                   | [在 GitHub 上查看 notebook](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/notebooks/OpikSyntheticDataOptimizer.ipynb)                                                                      |

## 本示例涵盖的内容

* 从 Opik traces 生成合成问答数据集
* 使用 TinyQA（通过 [tinyqabenchmarkpp](https://pypi.org/project/tinyqabenchmarkpp/)）及 TinyQA++ 等变体
* 在合成数据上使用 MetaPrompt 优化提示词
* 在 Opik UI 中查看结果

## 完整实现所在位置

> **注意**
>
> Notebook：[`sdks/opik_optimizer/notebooks/OpikSyntheticDataOptimizer.ipynb`](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/notebooks/OpikSyntheticDataOptimizer.ipynb)

> **注意**
>
> SDK 代码库：浏览 `sdks/opik_optimizer/` 以了解数据集工具、指标与优化器实现。

## 后续步骤

* 运行 notebook，并替换为你自己的 traces 或数据集。
* 查阅[定义数据集](../optimization/define_datasets.md)和[定义指标](../optimization/define_metrics.md)，以获得更深入的控制能力。