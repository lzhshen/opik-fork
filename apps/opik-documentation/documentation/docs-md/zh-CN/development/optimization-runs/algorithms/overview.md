> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化算法概览

> 对比 Agent Optimizer 的各种算法，为你的工作负载挑选合适的一种。

Opik Optimizer SDK 混合封装了自研算法（MetaPrompt、HRPO）与外部研究项目（例如 GEPA）。每个优化器都遵循同一套 API（`optimize_prompt`、`OptimizationResult`），因此你可以在不改写流水线的情况下替换它们。请在深入阅读详细指南之前，用本页快速决定要运行哪个优化器。

## 优化器的运行方式

1. **输入** – 你传入 `ChatPrompt` 定义、数据集和指标。许多优化器还接受额外的参数，用于指定所使用的模型、优化轮数，甚至工具使用（MCP 与 function calling）定义。
2. **候选生成** – 每个算法提出新的提示词（MetaPrompt 通过推理 LLM，Evolutionary 通过变异/交叉，GEPA 通过其遗传-Pareto 搜索）。
3. **评估** – Opik 用你的数据集/指标运行候选提示词，并把试验记录到仪表盘。第 2 步到第 3 步会持续循环，直到找到最佳提示词或搜索空间耗尽。
4. **结果交付** – 每个优化器都返回一个 `OptimizationResult`，其中包含最佳提示词、历史记录、分数和元数据，这些内容会被回传，同时也可在 UI 中查看。

## 选择矩阵

| Optimizer                                                                                 | 来源          | 最适合                               | 关键输入                                 | 说明                                                                                           |
| ----------------------------------------------------------------------------------------- | --------------- | -------------------------------------- | ------------------------------------------ | ----------------------------------------------------------------------------------------------- |
| [MetaPrompt](metaprompt_optimizer.md)              | Opik            | 通用提示词改进              | 提示词 + 数据集 + 指标                  | 推理 LLM 对提示词进行评审与改写，支持 MCP 工作流和工具 schema。          |
| [HRPO](hierarchical_adaptive_optimizer.md)         | Opik            | 复杂提示词的根本原因分析 | 带详细原因的指标              | 对失败样本分批处理，归纳主题，提出针对性修复。                                  |
| [Few-Shot Bayesian](fewshot_bayesian_optimizer.md) | Opik            | 优化 few-shot 示例集       | 带示例的数据集                | 使用 Optuna 为聊天提示词挑选示例的数量/顺序。                                   |
| [Evolutionary](evolutionary_optimizer.md)          | Opik + DEAP     | 探索多样的提示词结构    | 变异/交叉参数                  | 多目标优化（分数与长度）以及 LLM 驱动的算子。                       |
| [GEPA](gepa_optimizer.md)                          | 外部（GEPA） | 单轮、依赖反思的任务    | `gepa` 依赖 + 反思 minibatch | 我们提供了封装层，使 GEPA 能消费 Opik 数据集/指标，同时保留其 Pareto 搜索。 |
| [Parameter](parameter_optimizer.md)                | Opik            | temperature / top_p 调优             | 提示词 + 参数搜索空间            | 不改动提示词；通过贝叶斯搜索专注于采样参数。                    |

## 如何选择

1. **确定约束条件**（例如措辞、工具使用还是参数）。
2. **检查数据集就绪度** – 反思型优化器需要详细的指标原因。考虑把数据拆分为训练集和验证集，以防过拟合。
3. **估算预算** – evolutionary/GEPA 运行比 MetaPrompt 消耗更多 token。
4. **规划后续步骤** – 需要时可以串联优化器（MetaPrompt → Parameter）。

## 后续步骤

* 参阅各个优化器的指南以了解配置细节。
* 了解如何为复杂工作流[串联优化器](../advanced/chaining_optimizers.md)。