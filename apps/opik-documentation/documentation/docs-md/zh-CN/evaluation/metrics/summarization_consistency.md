> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 摘要一致性

> 确保自动生成的摘要忠实于源内容

# Summarization Consistency Judge

`SummarizationConsistencyJudge` 将生成的摘要与原始文档（或转录文本）进行比较，并评估关键事实被保留的忠实程度。它遵循 GEval 方法：把你的指令扩展为思维链评分细则，然后给出 0.0–1.0 的分数（由原始 0–10 判断归一化得到），并附上详细说明。

当你自动汇总支持工单、研究报告或通话转录，并希望在上线给最终用户之前发现幻觉时，可以使用它。

**`检查摘要忠实度`**

```python title="Checking summary faithfulness" wordWrap
from opik.evaluation.metrics import SummarizationConsistencyJudge

metric = SummarizationConsistencyJudge(model="gpt-4o")

payload = """CONTEXT: Acme's Q2 revenue grew 12% thanks to the launch of Product Vega.
CONTEXT: Operating margin declined to 14% because of R&D hiring.
SUMMARY: Acme's revenue was flat but margins improved due to new hires.
"""

score = metric.score(output=payload)

print(score.value)   # 0.0–1.0 after normalisation
print(score.reason)
```

## 输入

| Argument | Type  | Required | Description                                                                                       |
| -------- | ----- | -------- | ------------------------------------------------------------------------------------------------- |
| `output` | `str` | **Yes**  | 组合了源材料和候选摘要的载荷。评审仅能看到这个字符串。                                            |

`input` 以及其他关键字参数会被接受但忽略：它们永远不会进入评审提示词，因此源文档必须包含在 `output` 中。

## 配置

| Parameter      | Default      | Notes                                                                             |
| -------------- | ------------ | --------------------------------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 对于更长或更技术化的内容，请换用更大的评估器。                                    |
| `temperature`  | `0.0`        | 保持较低以获得确定性评分；略微调高可采样不同的批评意见。                          |
| `track`        | `True`       | 关闭以跳过向 Opik 发送 Trace。                                                    |
| `project_name` | `None`       | 记录分数时进行覆盖。                                                              |

评估器输出 0 到 10 之间的整数，Opik 会将其归一化为 0–1；`reason` 字段包含解释该判断的评分细则说明。