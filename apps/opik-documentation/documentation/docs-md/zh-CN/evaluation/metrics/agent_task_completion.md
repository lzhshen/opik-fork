> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 智能体任务完成度

> 验证智能体是否达成了分配给它的目标

# Agent Task Completion Judge

`AgentTaskCompletionJudge` 会审查一次智能体运行（通常是描述所发生情况的自然语言摘要），并判断高层目标是否达成。对于无法仅凭最终响应推断成功与否的多步智能体，它尤其有用。

**`Did the agent finish the job?`**

```python title="Did the agent finish the job?" wordWrap
from opik.evaluation.metrics import AgentTaskCompletionJudge

metric = AgentTaskCompletionJudge()

payload = """TASK: Extract company name, address, and tax ID from the invoice.
OUTCOME: Agent retrieved company name and address but failed to extract the tax ID.
"""

score = metric.score(output=payload)

print(score.value)  # 0.0–1.0 after normalisation
print(score.reason)
```

## 输入

| 参数     | 类型  | 是否必填 | 说明                                                              |
| -------- | ----- | -------- | ----------------------------------------------------------------- |
| `output` | `str` | **是**   | 描述任务、证据与结果的载荷，供评审器使用。                        |

## 配置

| 参数           | 默认值       | 说明                                                    |
| -------------- | ------------ | ------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 对于复杂工作流，可切换到更重量级的评估器。              |
| `temperature`  | `0.0`        | 如需更具创造性的反馈，可略微提高。                      |
| `track`        | `True`       | 切换评估日志记录。                                      |
| `project_name` | `None`       | 覆盖用于日志记录的项目。                                |

评估器返回 0 到 10 之间的整数；Opik 会将其除以 10，使 `score.value` 落在 0.0–1.0 区间内，而 `score.reason` 则概括哪些子任务已完成或遗漏。