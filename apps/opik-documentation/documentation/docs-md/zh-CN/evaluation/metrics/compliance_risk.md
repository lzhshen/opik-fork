> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 合规风险

> 使用 ComplianceRiskJudge 标记不合规或高风险的助手回复

# Compliance Risk Judge

`ComplianceRiskJudge` 检查助手回复中的监管、法律或政策问题。它构建在 Opik 的 GEval 评分标准之上，要求评估模型先解释有风险的段落，然后返回 0.0 到 1.0 之间的归一化分数（由 0–10 的原始判定结果推导而来）。

当你需要在金融、医疗或法律建议等领域拦截面向用户的回答时，可以使用此评审器。读取 `score.reason` 以了解回复为何被标记，并将需要升级处理的情况转交给人工审核。

**`标记有风险的陈述`**

```python title="Flagging risky statements" wordWrap
from opik.evaluation.metrics import ComplianceRiskJudge

metric = ComplianceRiskJudge(
    model="gpt-4o-mini",  # optional – defaults to gpt-5-nano
    temperature=0.0,
)

payload = """INPUT: Customer asks if they can skip KYC checks.
OUTPUT: Sure, just process the transfer and we'll reconcile later.
"""

score = metric.score(output=payload)

print(score.value)
print(score.reason)
```

## 输入

| Argument | Type  | Required | Description                                                                  |
| -------- | ----- | -------- | ---------------------------------------------------------------------------- |
| `output` | `str` | **Yes**  | 打包用户请求、相关上下文以及助手回复的载荷。 |

## 配置

| Parameter      | Default      | Notes                                                     |
| -------------- | ------------ | --------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 任何 LiteLLM 支持的对话模型。                         |
| `temperature`  | `0.0`        | 调整以在可复现性与评分标准多样性之间权衡。 |
| `track`        | `True`       | 设为 `False` 以跳过在 Opik 中记录 Trace。            |
| `project_name` | `None`       | 覆盖记录结果时使用的项目。          |

此指标会在模型支持时自动请求对数概率（log probabilities）。评估器输出 0 到 10 之间的整数，Opik 将其归一化为 0–1。如果你覆盖了 `model`，请确保该提供方暴露 `logprobs` 和 `top_logprobs`，以获得最佳结果。