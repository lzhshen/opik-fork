> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 摘要连贯性

> 使用 SummarizationCoherenceJudge 评估摘要的可读性与结构

# Summarization Coherence Judge

`SummarizationCoherenceJudge` 评估摘要的写作质量：结构、清晰度和逻辑流畅度。它与 `SummarizationConsistencyJudge` 互补，关注的是摘要读起来如何，而不是其内容是否属实，并返回由原始 0–10 判断归一化得到的 0.0–1.0 分数。

**`提升摘要可读性`**

```python title="Improving summary readability" wordWrap
from opik.evaluation.metrics import SummarizationCoherenceJudge

metric = SummarizationCoherenceJudge()

score = metric.score(
    output="""SUMMARY: First, the product launched. Revenue grew. Margins fell. Next steps TBD.""",
)

print(score.value)   # 0.0–1.0 after normalisation
print(score.reason)
```

## 输入

| Argument | Type  | Required | Description                                                |
| -------- | ----- | -------- | ---------------------------------------------------------- |
| `output` | `str` | **Yes**  | 待评估的摘要文本。评审仅能看到这个字符串。                 |

`input` 以及其他关键字参数会被接受但忽略：它们永远不会进入评审提示词。

## 配置

| Parameter      | Default      | Notes                                                          |
| -------------- | ------------ | -------------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 评估较长或领域特定的摘要时请升级模型。                         |
| `temperature`  | `0.0`        | 略微调高（≤0.3）可暴露更多样化的文风批评。                     |
| `track`        | `True`       | 关闭以跳过日志记录。                                           |
| `project_name` | `None`       | 跨项目跟踪时进行覆盖。                                         |

将此评审与 `SummarizationConsistencyJudge` 搭配使用，可确保摘要既属实又便于快速浏览。评估器返回 0–10 的整数，Opik 会将其归一化为 0–1。