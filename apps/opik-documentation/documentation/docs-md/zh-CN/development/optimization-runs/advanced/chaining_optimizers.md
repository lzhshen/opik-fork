> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 串联优化器

> 按顺序运行多个优化器，以平衡探索与微调。

有些项目适合连续运行两个或更多优化器。例如，先用 MetaPrompt 改进措辞，再用 Parameter 优化器微调采样设置。本指南说明为什么要串联运行、有哪些取舍，以及在阶段之间传递提示词与元数据所使用的 API。

## 策略模式

| 流水线                         | 为何运行                                                                                                                                                  | 优点                                                                                                | 缺点                                                                        | 复杂度 |
| -------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------- | ---------- |
| HRPO → Parameter                 | 已有长/复杂提示词场景：HRPO 的反思式分析找出失败模式；Parameter 优化器随后在改进后的提示词上收紧参数。 | 非常适合已有大量复杂度的遗留提示词。有助于生成可解释的变更日志。 | 需要带有丰富 `reason` 字符串的指标；两个阶段会增加成本。      | 中     |
| Evolutionary → Few-Shot Bayesian | 冷启动场景：先探索多种提示词架构，再让 Few-Shot Bayesian 为胜出的结构挑选最佳示例组合。       | 先高多样性，再精确选择示例。                                               | Evolutionary 运行开销大；Bayesian 阶段依赖精心整理的数据集。 | 高       |
| MetaPrompt → Parameter           | 基线提示词既需要打磨，也需要调整采样参数。                                                                                                          | 配置极少即可快速见效；可在一小时内完成。                                    | 对失败模式的洞察不如反思式流水线。                  | 低。       |
| Evolutionary → Parameter         | 寻找新颖提示词，再通过调整 temperature/top_p 压榨成本/延迟。                                                                          | 在创造力与生产就绪之间取得平衡。                                                      | 两个繁重的优化循环；确保预算有余量。                       | 高。      |

## 示例流水线

```python wordWrap
from opik_optimizer import MetaPromptOptimizer, ParameterOptimizer, ChatPrompt
from opik_optimizer.parameter_optimizer import ParameterSearchSpace

meta = MetaPromptOptimizer(model="openai/gpt-4o")
parameter = ParameterOptimizer(model="openai/gpt-4o")

meta_result = meta.optimize_prompt(
    prompt=prompt,
    dataset=dataset,
    metric=metric,
    max_trials=4,
)

# Reuse the optimized prompt from the first stage
optimized_prompt = prompt.with_messages(meta_result.prompt)

search_space = ParameterSearchSpace(parameters=[
    {"name": "temperature", "distribution": "float", "low": 0.1, "high": 0.9},
    {"name": "top_p", "distribution": "float", "low": 0.7, "high": 1.0},
])

final_result = parameter.optimize_parameter(
    prompt=optimized_prompt,
    dataset=dataset,
    metric=metric,
    parameter_space=search_space,
    max_trials=20,
)
```

## 检查清单

* **冻结数据集与指标**：在各阶段之间保持不变，以保证比较公平。
* **一致地使用验证数据集** – 如果在第一阶段提供了 `validation_dataset`，后续阶段应使用同样的划分，以确保比较公平并避免过拟合。
* **记录流水线元数据**（例如 `experiment_config={"pipeline": "hierarchical_then_param"}`），以便仪表盘展示谱系。
* **预算 token** – 串联运行会成倍增加成本；先用较小的 `n_samples`，等结果看起来有希望后再增加。
* **复用 OptimizationResult** – 每个优化器都返回 `OptimizationResult`，因此可以直接把 `result.prompt`（以及 `result.details`、`result.history`）传入下一阶段，无需重建状态。

## 自动化技巧

* 使用 Makefile 或 CI 工作流运行阶段 1 → 阶段 2，并设置清晰的检查点。
* 将中间提示词连同元数据（优化器、分数、数据集）一起存入版本控制。
* 用由 `final_result.history` 生成的摘要报告通知相关方。

## 相关文档

* [优化提示词](../optimization/optimize_prompts.md)
* [Few-Shot Bayesian 优化器](../algorithms/fewshot_bayesian_optimizer.md)
* [HRPO（分层反思式提示词优化器）](../algorithms/hierarchical_adaptive_optimizer.md)
* [Parameter 优化器](../algorithms/parameter_optimizer.md)