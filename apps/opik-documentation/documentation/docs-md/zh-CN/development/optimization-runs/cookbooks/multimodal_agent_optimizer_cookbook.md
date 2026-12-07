> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 多模态智能体优化教程

> 受自动驾驶汽车示例启发的多模态智能体优化教程。

本教程概述如何优化多模态智能体（视觉 + 文本），并给出自动驾驶场景完整演练的链接。SDK 已包含可本地运行的示例脚本与数据集。

> **注意**
>
> 完整指南：[多模态视觉智能体的自动提示词优化（自动驾驶汽车示例）](https://towardsdatascience.com/automatic-prompt-optimization-for-multimodal-vision-agents-a-self-driving-car-example/)。

> **注意**
>
> 代码库入口：[`sdks/opik_optimizer/scripts/multimodal_example.py`](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/scripts/multimodal_example.py)，使用 [`sdks/opik_optimizer/src/opik_optimizer/datasets/driving_hazard.py`](https://github.com/comet-ml/opik/blob/main/sdks/opik_optimizer/src/opik_optimizer/datasets/driving_hazard.py) 中的驾驶风险数据集。

## 多模态优化器示例是什么？

SDK 包含一个完整示例，在驾驶风险数据集上优化视觉智能体。它展示了如何通过 `ChatPrompt` 传入图像内容片段、为输出评分，并在 Optimization Studio 中对比各轮试验。

## 为什么在这里使用优化器？

多模态提示词对措辞和输出结构十分敏感。运行 HRPO 或 MetaPrompt 有助于在不手动重写提示词的情况下，收敛到更安全、更一致的输出。

## SDK 示例如何工作

1. `multimodal_example.py` 加载驾驶风险数据集（图像 + 风险标签）。
2. 多模态 `ChatPrompt` 在文本指令旁插入一个图像 URL 内容片段。
3. 指标（Levenshtein 比率）将预测的风险文本与期望标签进行比对评分。
4. HRPO 使用训练集优化提示词，并用一个小型验证集进行排序。
5. 结果显示在 Opik UI 中（Optimization runs 与试验详情）。

> **注意**
>
> 截图占位：多模态试验对比与失败分析。

## 后续步骤

* 探索完整的 SDK 脚本，并将数据集调整为你的视觉任务。
* 使用 pass\@k 评估（`n` 参数）以减少随机性失败。
* 阅读完整的外部指南，了解完整工作流与图示。