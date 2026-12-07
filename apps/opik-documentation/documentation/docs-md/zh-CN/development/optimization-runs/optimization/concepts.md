> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik Agent Optimizer 核心概念

> 了解 Opik Agent Optimizer 的核心概念，包括关键术语、评估流程、优化工作流，以及高效开展 LLM 优化的最佳实践。

## 概览

理解 Opik Agent Optimizer 的核心概念，是在 LLM 评估与优化中释放其全部潜力的关键。本节说明在 Opik
内支撑高效智能体与提示词优化的基础术语、流程与策略。

## 什么是智能体优化（以及提示词优化）？

在 Opik 中，**Agent 优化** 指的是系统性地改进和评估基于语言模型的应用的提示词、配置与整体设计，
以最大化其性能。这是一种迭代方法，依托持续测试、数据驱动的改进以及先进的评估技术。

**提示词优化** 是 Agent 优化中至关重要的一个子集。它专注于改进提供给大语言模型（LLM）的指令
（提示词），以更准确、更一致、更高效地获得期望输出。由于提示词是与 LLM 交互并引导其主要方式，
优化提示词是增强任何 LLM 驱动的智能体或应用的基础。

`Opik Agent Optimizer` 为两者都提供工具：既可以直接优化单个提示词字符串，
也可以优化更复杂的智能体结构——这些结构可能涉及多个提示词、少样本示例或工具交互。

## 关键术语

### Optimizer

Opik Agent Optimizer SDK 中用于提升提示词效果的专用算法。每个优化器
（例如 [`MetaPromptOptimizer`](../algorithms/metaprompt_optimizer.md)、
[`FewShotBayesianOptimizer`](../algorithms/fewshot_bayesian_optimizer.md)、
[`EvolutionaryOptimizer`](../algorithms/evolutionary_optimizer.md)、
[`HRPO`](../algorithms/hierarchical_adaptive_optimizer.md)）
都采用各自的策略与可配置参数来实现特定的优化目标。

### ChatPrompt

待优化的对象，包含你的聊天消息，其中带有随每条示例而变化的变量占位符。
参见 [API 参考](../advanced/api_reference.md#chatprompt)。

### Candidate

优化器为评估而产出的具体提示词（或提示词组）。候选对象就是优化过程中被打分与比较的对象，
每个候选都对应一组具体的消息、参数与工具配置。

### Metric

定义如何衡量提示词性能的对象。指标函数应接受两个参数：

* `dataset_item`：包含数据集条目键的字典
* `llm_output`：会填入 LLM 的响应

它应返回 [ScoreResult](https://www.comet.com/docs/opik/python-sdk-reference/Objects/ScoreResult.html) 对象或一个浮点数。

### Dataset（用于优化）

数据条目的集合，通常包含输入与期望输出（标准答案），用于引导和评估
提示词优化过程。为获得最佳效果，请把数据划分为独立的训练数据集与验证数据集——优化器使用训练数据集分析失败并生成改进，
然后在验证数据集上评估候选对象以防止过拟合。更多信息参见 [数据集](../../../evaluation/advanced/manage_datasets.md) 与 [定义数据集](define_datasets.md)。

### Optimization Run

使用特定配置对提示词优化过程的一次执行。例如，
调用一次 `optimizer.optimize_prompt(...)` 即构成一次 Run。每次 Run 都会作为 Optimization Run
记录到 Opik，并包含多个轮次、试验与候选评估。

### Optimization Trial

每次优化运行由一个或多个优化试验组成。一个试验对应在所选数据集切片（全量、采样或小批量）上评估
一个候选对象。你可以在 Opik UI 中查看每个试验的提示词、得分与推理历史，以了解优化器进展。

### Optimization Round

运行中的一次逻辑迭代：优化器提出一个或多个候选、评估它们，
并用结果决定下一批候选。有些优化器显式暴露轮次（如进化式、
层级式），另一些则采用更简单的逐试验循环。

### 提示词模型

用于评估提示词的模型。这就是你使用该提示词时所搭配的模型，
应与你在应用中使用的模型相同。通过 `ChatPrompt(model="provider/model-name")` 配置。

配置步骤参见 [配置 LLM 提供商](configure_models.md)。

### 优化器模型

用于优化提示词的模型。这是优化器用来改进你的提示词所使用的模型，
使用最强的模型进行优化可以获得最佳性能。通过优化器的 `model` 参数配置。

配置步骤参见 [配置 LLM 提供商](configure_models.md)。

## 后续步骤

* 探索具体的 [优化器](../algorithms/overview.md) 了解算法细节。
* 参阅 [常见问题](../faq.md) 了解常见疑问与故障排查。
* 参阅 [API 参考](../advanced/api_reference.md) 了解详细配置选项。

> **提示**
>
> 📓 想看到这些概念的实际应用？查看我们的 [示例项目与 Cookbook](../quickstart_notebook.md)，
> 其中提供可直接运行的 Colab notebook 分步示例。