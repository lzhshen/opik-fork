> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化器基准测试

> 在常见数据集上对比算法表现，并了解如何在本地运行基准测试套件。

我们会定期在共享数据集上评估每个优化器，以便你做出有依据的取舍。本页汇总最新结果，并说明如何用公开的基准脚本复现这些结果。

## 数据集与指标

每次运行都使用 Opik 数据集，其底层是学术界常用的开源语料库：

| Dataset                                                                                                       | Description                             | Primary metrics                        |
| ------------------------------------------------------------------------------------------------------------- | --------------------------------------- | -------------------------------------- |
| Arc ([ai2_arc](https://huggingface.co/datasets/allenai/ai2_arc))                                              | 科学类多项选择题。                      | LevenshteinRatio、准确率。             |
| GSM8K ([gsm8k](https://huggingface.co/datasets/openai/gsm8k))                                                 | 小学水平的数学应用题。                  | 完全匹配、自定义数学校验器。           |
| MedHallu ([medhallu](https://huggingface.co/datasets/UTAustin-AIHealth/MedHallu))                             | 带幻觉检查的医学问答。                  | 幻觉、AnswerRelevance。                |
| RagBench ([ragbench](https://huggingface.co/datasets/wandb/ragbench-sentence-relevance-balanced/discussions)) | 面向检索的问题。                        | AnswerRelevance、上下文接地性。        |

下面展示的结果在非多跳运行中使用 `openai/gpt-5-nano` 进行评估。如果你选择不同的模型、指标、智能体配置或提示词种子，分数会发生变化。

## 最新结果

| Rank | Algorithm/Optimizer        | Avg. Score | Arc        | GSM8K      | RagBench   |
| ---- | -------------------------- | ---------- | ---------- | ---------- | ---------- |
| 1    | HRPO                       | **67.83%** | **92.70%** | 28.00%     | 82.80%     |
| 2    | Few-Shot Bayesian          | 59.17%     | 28.09%     | **59.26%** | 90.15%     |
| 3    | Evolutionary               | 52.51%     | 40.00%     | 25.53%     | **92.00%** |
| 4    | MetaPrompt                 | 38.75%     | 25.00%     | 26.93%     | 64.31%     |
| 5    | GEPA                       | 32.27%     | 6.55%      | 26.08%     | 64.17%     |
| 6    | Baseline (no optimization) | 11.85%     | 1.69%      | 24.06%     | 9.81%      |

> **Info**
>
> 这些是指向性数字。有些优化器在每次试验中使用的 LLM/工具调用比另一些更多（例如 HRPO Hierarchical Reflective Prompt Optimizer 会批量执行多项分析），因此即使试验预算相同，成本和运行时长也不具备直接可比性。在决定采用单一优化器之前，请用你自己的数据集、模型和成本约束重新运行该套件。

## 在本地运行基准测试

1. 安装依赖（最好在 virtualenv 中进行）：
   ```bash wordWrap
   pip install -r sdks/opik_optimizer/benchmarks/requirements.txt
   ```
2. 配置提供方的密钥（例如 `OPENAI_API_KEY`）。
3. 执行运行器：
   ```bash wordWrap
   python sdks/opik_optimizer/benchmarks/run_benchmark.py \
     --model openai/gpt-5-nano \
     --output results.json
   ```
4. 检查生成的 JSON，或将其加载到 notebook 中，与已发布的表格进行对比。

该脚本会启动 `sdks/opik_optimizer/benchmarks/config.py` 中定义的数据集，以一致的试验预算运行每个优化器，并把运行记录写入 Opik，方便你查看 Trace。请注意，生产使用时应包含独立的验证数据集以防过拟合——参见[定义数据集](../optimization/define_datasets.md)。

> **Tip**
>
> 想要合成基准之外的生产级示例？查看 [agent optimizations demos](https://github.com/comet-ml/agent-optimizations-demos) 仓库。其中包含端到端场景（LangGraph、RAG、客服机器人），演示不同优化器在真实工作负载中的表现。

## 后续步骤

* 在[算法概览](overview.md)中了解每个优化器的工作方式。
* 自定义基准配置（数据集、指标、预算），以贴合你的生产工作负载。
* 通过 [GitHub](https://github.com/comet-ml/opik/tree/main/sdks/opik_optimizer/benchmarks) 分享结果或贡献改进。