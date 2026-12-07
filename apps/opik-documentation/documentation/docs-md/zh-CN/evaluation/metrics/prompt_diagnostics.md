> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 提示词不确定性

> 使用 PromptUncertaintyJudge 估计提示词的歧义

# 提示词不确定性

提示词不确定性打分帮助你在冒险或描述不清的用户请求到达生产模型之前对其进行分诊。`PromptUncertaintyJudge` 会指出可能使助手困惑的缺失上下文或相互冲突的指令。

对原始提示词运行该评审，以决定是请求澄清、转交人工处理，还是分发给能力更强的模型。

**`为棘手的提示词分诊`**

```python title="Triaging tricky prompts" wordWrap
from opik.evaluation.metrics import PromptUncertaintyJudge

prompt = (
    "Summarise the attached 200-page legal agreement into a single bullet, "
    "guaranteeing there are no omissions."
)

uncertainty = PromptUncertaintyJudge().score(input=prompt)

print(uncertainty.value, uncertainty.reason)
```

## 输入

该评审通过 `input` 关键字接受单个字符串。你还可以通过关键字参数传入额外元数据（数据集行内容、提示词 ID）——这些数据会转发给底层基础指标以便追踪。

## 配置

| 参数           | 默认值       | 说明                                                                              |
| -------------- | ------------ | --------------------------------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 如需更大的评估器，可换成任意 LiteLLM 对话模型。                                    |
| `temperature`  | `0.0`        | 较低的值可提高可复现性；较高的值会探索更多解读。                                   |
| `track`        | `True`       | 设为关闭可跳过评估日志记录。                                                       |
| `project_name` | `None`       | 记录结果时覆盖项目。                                                               |

评估器输出 0 到 10 之间的整数（Opik 会将其归一化为 0–1）。请查看 `reason` 文本了解判定依据和逐条准则的反馈，并在分数越过阈值时触发后续自动化。