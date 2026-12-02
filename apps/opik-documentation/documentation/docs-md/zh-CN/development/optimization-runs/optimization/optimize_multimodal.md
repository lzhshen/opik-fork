> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 优化多模态提示词

> 为结合文本、图像及其他模态的提示词运行优化。

多模态智能体往往需要同时处理文本指令、图像、音频、视频和结构化输出。对于非文本模态，Opik 的优化器可与 LiteLLM 支持的任何模型配合使用（GPT-4o、Gemini、Claude Sonnet 4.6 等）。请确保优化器的 `model` 和你的 `ChatPrompt.model` 都接受你要优化的模态，否则运行会失败或静默忽略媒体内容。

## 优化器多模态支持

请使用能把 OpenAI 风格内容片段（字符串，或形如 `{ type: "text" | "image_url" }` 的结构化片段数组）转发给多模态 LLM 的优化器。当前支持情况：

| 优化器                                       | 多模态（文本+图像） | 说明                                                                        |
| ----------------------------------------------- | ----------------------- | ---------------------------------------------------------------------------- |
| HRPO（Hierarchical Reflective Prompt Optimizer） | ✓                       | 确保优化器 `model` 和 `ChatPrompt.model` 都具备多模态能力。 |
| MetaPrompt Optimizer                            | ✓                       | 使用内容片段；评估时需要具备多模态能力的模型。      |
| Evolutionary Optimizer                          | ✓                       | 使用内容片段；评估时需要具备多模态能力的模型。      |
| Few-shot Bayesian Optimizer                     | ✓                       | 使用内容片段；评估时需要具备多模态能力的模型。      |
| Parameter Optimizer                             | ✓                       | 仅调参，但支持用于评估的多模态提示词。       |
| GEPA Optimizer                                  | ✓                       | 使用内容片段；评估时需要具备多模态能力的模型。      |

## 数据集设计

* 将图像、音频或视频的引用以签名 URL 的形式存放到数据集条目中（例如 `metadata["image_url"]`、`metadata["audio_url"]` 或 `metadata["video_url"]`）。
* 在资源旁边附上文本描述，以便在可能的情况下无需下载大文件即可运行指标。
* 为行添加模态标记（`metadata["modality"] = "image+text"`），以便在分析时过滤。

## 提示词结构

```python wordWrap
from opik_optimizer import ChatPrompt

prompt = ChatPrompt(
    messages=[
        {"role": "system", "content": "Analyze the provided image and answer the question."},
        {
            "role": "user",
            "content": [
                {"type": "text", "text": "Question: {question}"},
                {"type": "image_url", "image_url": {"url": "{image_url}"}},
            ],
        },
    ],
    model="openai/gpt-4o-mini"
)
```

* 描述期望的输出结构（JSON、markdown 表格等），以减少歧义。

## 指标

* 尽可能复用现有的文本指标，通过比较文本描述来完成。
* 对于视觉相关的评分，可在指标函数中调用外部模型，但需缓存结果以控制成本。
* 记录提及模态的原因：「Image not described」或「Chart incorrectly transcribed」。
* 尽可能用轻量的人工审核或确定性检查来补充自动指标——在多模态任务中，LLM 作为评审的信号可能带有噪声。

## 运行优化

* 先从 MetaPrompt 开始改进措辞。若需冷启动探索，可将 Evolutionary → Few-Shot Bayesian 组合使用，以发现新的结构和示例选择。
* 使用 HRPO 捕捉反复出现的多模态失败（例如缺少图表描述），并指出哪些数据集行存在问题。
* 监控 token 用量，因为多模态提示词发送的负载更大；预算紧张时选择 `gpt-4o-mini` 等模型。
* 所有提示词优化器都能转发多模态内容片段，但如果所选模型不支持该模态，评估就会失败。优化器生成和提示词评估都应使用具备多模态能力的模型。

## 校验

* 在仪表盘中结合对应媒体抽查生成的输出。
* 确认数据集资源 URL 在整个优化期间保持有效。
* 分享结果时，附带缩略图或示例输出，使评审者能理解改动。

## 相关指南

* [定义数据集](define_datasets.md)
* [定义指标](define_metrics.md)
* [Automatic Prompt Optimization for Multimodal Vision Agents (self-driving car example)](https://towardsdatascience.com/automatic-prompt-optimization-for-multimodal-vision-agents-a-self-driving-car-example/)