> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# ARC-AGI 优化教程

> 使用 Opik Agent Optimizer 的端到端 ARC-AGI 优化演练。

本指南介绍 ARC-AGI、它为何非常适合由优化器驱动的提示词迭代，以及在哪里可以找到 SDK 中完整可运行的实现。

> **注意**
>
> 代码库入口：[`sdks/opik_optimizer/scripts/arc_agi/tasks_optimizer.py`](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/scripts/arc_agi/tasks_optimizer.py) 以及 [`sdks/opik_optimizer/scripts/arc_agi/`](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/scripts/arc_agi) 中的 ARC-AGI 工具。

## 什么是 ARC-AGI？

ARC-AGI 任务是基于网格的推理谜题，用来检验智能体从少量示例中推断变换规则的能力。它们天然适合优化，因为微小的提示词改动就能显著提升跨任务的泛化能力。

## 为什么在这里使用优化器？

ARC-AGI 评估是确定且可重复的，这使其非常适合迭代优化。HRPO 尤为有用，因为它能捕捉失败模式并提出针对性修复。

## SDK 实现如何工作

SDK 提供了可在本地运行的完整 ARC-AGI 工作流：

1. **数据集加载器**：[`sdks/opik_optimizer/src/opik_optimizer/datasets/arc_agi2.py`](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/src/opik_optimizer/datasets/arc_agi2.py) 加载 ARC-AGI-2 任务并嵌入可选的网格图片。
2. **提示词模板**：`sdks/opik_optimizer/scripts/arc_agi/prompts/` 包含系统与 HRPO 提示词模板。
3. **评估器与指标**：`sdks/opik_optimizer/scripts/arc_agi/utils/code_evaluator.py` 执行候选求解器，并通过 `utils/metrics.py` 计算 ARC-AGI 指标。
4. **优化器接线**：`tasks_optimizer.py` 将数据集、HRPO、指标与日志连接成可重复的运行。

若要直接运行现有代码，请从 `tasks_optimizer.py` 入口开始，并遵循该文件顶部列出的 CLI 参数。

## 后续步骤

* 探索仓库中的 ARC-AGI 脚本，并替换为你自己的数据集或提示词模板。
* 查看 `scripts/arc_agi/` 下的运行摘要，对比优化器在各轮迭代中的表现。