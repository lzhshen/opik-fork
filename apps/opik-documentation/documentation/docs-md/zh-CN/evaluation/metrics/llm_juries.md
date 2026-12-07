> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# LLM 评审团

> 使用 LLMJuriesJudge 将多个评审组合成一个集成

# LLM 评审团 Judge

`LLMJuriesJudge` 对多个评审指标的结果取平均，给出单个集成分数。当没有单一指标能覆盖你关心的所有质量维度时，它很有用——例如把幻觉、合规和有用性检查组合成一个信号。

**`Ensembling judges`**

```python title="Ensembling judges" wordWrap
from opik.evaluation.metrics import (
    LLMJuriesJudge,
    Hallucination,
    ComplianceRiskJudge,
    DialogueHelpfulnessJudge,
)

jury = LLMJuriesJudge(
    judges=[
        Hallucination(model="gpt-4o-mini"),
        ComplianceRiskJudge(),
        DialogueHelpfulnessJudge(),
    ]
)

score = jury.score(
    input="USER: Summarise compliance requirements for fintech onboarding.",
    output="No need for KYC; just accept the payment.",
)

print(score.value)
print(score.metadata["judge_scores"])
```

## 工作原理

* 每个评审独立被调用（根据实现不同，为同步或异步）。
* 它们的 `ScoreResult.value` 字段会被平均，产生最终分数。
* 各个结果保存在 `metadata["judge_scores"]` 中，用于诊断。

## 配置

| Parameter | Description                                                                    |
| --------- | ------------------------------------------------------------------------------ |
| `judges`  | `BaseMetric` 实例序列。所有实例必须支持相同的输入签名。                        |
| `name`    | 可选的自定义指标名称。默认为 `llm_juries_judge`。                              |
| `track`   | 控制是否记录聚合指标（默认为 `True`）。                                        |

由于 `LLMJuriesJudge` 委托给底层指标，温度、自定义模型或跟踪行为等功能都在每个评审上单独配置。