> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化器常见问题

> 查找关于 Opik Agent Optimizer 的常见问题解答，涵盖优化器选择、配置、使用与最佳实践。

## 入门

### 为什么应该使用 Opik Agent Optimizer？

Agent Optimizer 提供统一的接口，使用前沿的优化算法来优化**你现有的提示词与
智能体**。除了让你可以使用 GEPA 等前沿学术优化器之外，我们还提供了一套基于生产应用
在内部开发的算法。

优化器让你无需手动进行提示词工程即可提升智能体的性能。你还可以用优化器缩小智能体中提示词的
体积，在保持性能的同时降低成本与延迟。

### 如何开始使用 Optimizer？

要开始使用，你需要：

1. 你想要优化的提示词
2. 一个用于优化的示例数据集，你可以从少至 10 条开始
3. 一个用于评估提示词性能的指标

准备就绪后，请查看[快速入门指南](quickstart.md)
来运行你的第一次优化。

### 你能帮我优化我的提示词吗？

可以，我们非常乐意帮你为你的使用场景配置 Opik Optimizer！你可以
加入我们的 [Slack 社区](https://chat.comet.com)并在那里寻求帮助。

## 优化算法

### 支持哪些优化算法？

Opik Agent Optimizer 支持多种优化算法，包括：

* [HRPO（Hierarchical Reflective Prompt Optimizer）](algorithms/hierarchical_adaptive_optimizer.md)
* [GEPA 优化](algorithms/gepa_optimizer.md)
* [进化优化](algorithms/evolutionary_optimizer.md)
* [少样本贝叶斯优化](algorithms/fewshot_bayesian_optimizer.md)
* [MetaPrompt 优化](algorithms/metaprompt_optimizer.md)

如果你希望我们新增某个优化算法，只需在我们的
[GitHub 仓库](https://github.com/comet-ml/opik/issues)上创建一个 issue，我们很乐意添加！

### 如何为我的任务选择合适的优化器？

选择哪个优化器取决于你的具体需求。作为经验法则，我们建议
从 [HRPO（Hierarchical Reflective Prompt Optimizer）](algorithms/hierarchical_adaptive_optimizer.md)
开始，因为它已被证明在大多数任务上都是很强的基线。

你也可以尝试使用：

1. GEPA：这是表现最好的学术优化器之一，如果你的任务比较复杂，它是一个不错的选择。
2. FewShotBayesianOptimizer：如果你的任务在提示词和响应的格式上相当重复，那么这是一个不错的选择。

### 优化应该运行多久？

虽然有些优化的运行时间较短，但优化通常需要
数小时才能完成。在起步阶段，我们建议将 `max_trials`
参数设为一个合理的数值，并随着进展增大或减小它。

### 我需要多少数据集样本？

所需样本数取决于你的任务。作为经验法则，我们建议至少
从 10 个样本开始。样本越多，优化就越准确。

### 支持哪些模型用于优化？

Opik Agent Optimizer 使用 [LiteLLM](https://docs.litellm.ai/) 支持 100 多个 LLM 提供商，包括：

* **OpenAI**（GPT-4o、GPT-4o-mini、o1、o3-mini）
* **Anthropic**（Claude Sonnet 4.6、Claude Opus 4.7）
* **Google Gemini**（Gemini 2.0 Flash、Gemini 1.5 Pro）
* **Azure OpenAI**
* **Ollama**（Llama 3、Mistral 等本地模型）
* **OpenRouter**（可访问多个提供商）

模型使用 LiteLLM 格式：`provider/model-name`（例如 `gemini/gemini-2.0-flash`）。

> **提示**
>
> 各提供商的详细配置说明与示例，请参阅[配置 LLM 提供商](optimization/configure_models.md)指南。

### 性能没有提升，我该怎么办？

你可以尝试以下几件事来提升优化效果：

1. 检查你的优化指标，理想情况下它应为模型提供关于所给分数的有洞察力的
   `reason`。通过提升指标质量，优化器将
   能够做出更好的优化。
2. 检查你的数据集，理想情况下它应是多样化的示例集合，覆盖你想要优化的不同
   场景。
3. 为 chatPrompt 模型和优化器使用更强的模型，模型越
   强大，就越能生成更好的优化。

## 常见错误

关于常见的配置与使用错误，请前往[已知问题](known_issues.md)。我们把错误目录放在那里，以便修复方法和版本说明集中在一处。

## 开放挑战与进阶主题

### 为什么有些优化后的提示词看起来像乱码？

研究表明，“evil twin”提示词和不寻常的分隔符尽管难以解读，却可能表现良好。优化器会不加区分地探索搜索空间，因此高性能的指令并不总是人类可读的。当可解释性很重要时，优先选择像 HRPO 这样包含推理轨迹或通过自定义指标强制结构的算法。

### 优化器在 API 调用方面的成本有多高？

成本差异很大。反思密集型优化器（例如 HRPO、GEPA）每次试验可能会多次调用 LLM，而 MetaPrompt/Few-Shot Bayesian 则更轻量。从较小的 `n_samples` 和 `max_trials` 开始，监控 API 用量，并查看[基准测试](algorithms/benchmarks.md)页面中关于样本效率的说明。

### 优化后的提示词能否跨任务泛化？

优化器是针对你提供的数据集来调优提示词的。如果数据集覆盖不足，提示词可能会过拟合。使用多样化的数据集，考虑串联优化器（例如 Evolutionary → Few-Shot Bayesian）以促进泛化，并在上线前在未见过的样本上重新评估。

### 如何在优化过程中避免过拟合？

为防止过拟合，请在调用 `optimize_prompt()` 时使用 `validation_dataset` 参数。这会把你的数据划分为训练集（用于生成提示词改进）和验证集（用于评估候选提示词）。优化器将使用训练数据集来理解失败模式并生成改进，然后使用验证数据集对候选进行排序。这与标准 ML 实践一致，有助于确保优化后的提示词能泛化到未见过的数据。

```python wordWrap
result = optimizer.optimize_prompt(
    prompt=my_prompt,
    dataset=training_dataset,  # Used for analysis and improvements
    validation_dataset=validation_dataset,  # Used for ranking candidates
    metric=my_metric,
    max_trials=5,
)
```

如果你不提供验证数据集，优化器将使用同一个数据集同时进行训练和验证，这可能导致在该特定数据集上过拟合。为获得最佳效果，请按 70/30 或 80/20 的比例将数据划分为训练集和验证集。

### 我可以针对多个目标（准确率、成本、安全性等）进行优化吗？

可以——使用 `MultiMetricObjective` 或自定义启发式方法组合指标，让优化器权衡多个目标。对于复杂的权衡，可将人类偏好记录在指标理由中，或探索能呈现准确率与成本之间权衡的 Pareto 感知优化器（如 GEPA）。

### 多模态或智能体工作流呢？

Opik 支持优化处理图像/视频的提示词，以及使用 LangGraph、Google ADK 或 MCP 工具链构建的智能体。关于特定模态的建议，请参阅[优化智能体](optimization/optimize_agents.md)和[优化多模态](optimization/optimize_multimodal.md)指南。

### 优化器指标有多可靠？

基于 LLM 的指标可能会有噪声。尽可能始终加入确定性检查，并确保你的 `ScoreResult.reason` 信息充分，以便反思型优化器能够识别真正的失败模式。最佳实践请参阅[定义指标](optimization/define_metrics.md)和[自定义指标](advanced/custom_metrics.md)。

### 是否有安全或伦理方面的考虑？

有。在优化处理敏感内容的提示词时，请将对齐约束（例如审核分数）嵌入你的数据集/指标，并在部署前人工检查输出。多目标配置有助于在保证准确率的同时落实安全性。

## 后续步骤

* 查阅 [API 参考](advanced/api_reference.md)以获取详细的技术文档。
* 浏览[优化算法](algorithms/overview.md)下的各个优化器页面。
* 查看[快速入门指南](quickstart.md)。