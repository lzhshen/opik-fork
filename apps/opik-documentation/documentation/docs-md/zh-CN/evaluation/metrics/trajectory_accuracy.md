> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 轨迹准确度

> 评估智能体是否遵循了预期的动作路径

# 轨迹准确度

`TrajectoryAccuracy` 检查 ReAct 风格的智能体在达成既定目标时，对合理的思想、动作与观察序列的遵循程度。它适用于审计复杂的工作流智能体和强化学习 trace。

**`审计一次智能体运行`**

```python title="Auditing an agent run" wordWrap
from opik.evaluation.metrics import TrajectoryAccuracy

metric = TrajectoryAccuracy()

score = metric.score(
    goal="Book travel to Paris",
    trajectory=[
        {
            "thought": "Check available flights",
            "action": "search_flights(destination='Paris')",
            "observation": "Found flights for next week",
        },
        {
            "thought": "Summarise the best option",
            "action": "summarise(options)",
            "observation": "Shared top three flights",
        },
    ],
    final_result="Here are the best flights to Paris next week.",
)

print(score.value)  # Already normalised between 0.0 and 1.0
print(score.reason)  # Explanation of the verdict
```

## 输入

| 参数           | 类型         | 是否必需 | 描述                                                                |
| -------------- | ------------ | -------- | ------------------------------------------------------------------- |
| `goal`         | `str`        | **是**   | 智能体的目标或任务描述。                                            |
| `trajectory`   | `list[dict]` | **是**   | 步骤序列，每步包含 `thought`、`action` 和 `observation` 键。        |
| `final_result` | `str`        | **是**   | 智能体完成轨迹后报告的结果。                                        |

## 配置

| 参数           | 默认值       | 说明                                                                                                                |
| -------------- | ------------ | ------------------------------------------------------------------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 用于为轨迹打分的评审模型。                                                                                          |
| `temperature`  | `None`       | 提供时会透传给底层模型。                                                                                            |
| `track`        | `True`       | 禁用以跳过向 Opik 记录日志。为 `False` 时，同时禁用指标本身与底层 LLM 评审调用的追踪。                              |
| `project_name` | `None`       | 覆盖追踪所用的项目名称。                                                                                            |

该指标返回一个 0.0–1.0 范围内的值，并附带详细说明，指出缺失的步骤、错位的动作或其他问题。