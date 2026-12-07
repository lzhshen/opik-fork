> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 智能体工具正确性

> 评估智能体是否正确调用并解读了工具

# Agent Tool Correctness Judge

`AgentToolCorrectnessJudge` 检查智能体是否调用了正确的工具、传入了有效参数，并准确解读了工具输出。在诊断编排 API、数据库或内部服务的生产智能体时，它非常有价值。

**`Inspect tool usage`**

```python title="Inspect tool usage" wordWrap
from opik.evaluation.metrics import AgentToolCorrectnessJudge

payload = """TOOL weather_api(city='Paris') -> 12°C and raining.
AGENT: Responded "Sunny and warm".
"""

metric = AgentToolCorrectnessJudge()
score = metric.score(output=payload)

print(score.value)   # 0.0–1.0 after normalisation
print(score.reason)
```

## 输入

| 参数     | 类型  | 是否必填 | 说明                                                          |
| -------- | ----- | -------- | ------------------------------------------------------------- |
| `output` | `str` | **是**   | 描述任务、工具调用与观察到行为的载荷。                        |

## 配置

| 参数           | 默认值       | 说明                                                |
| -------------- | ------------ | --------------------------------------------------- |
| `model`        | `gpt-5-nano` | 分析冗长的 Trace 时，可升级为更大的评估器。         |
| `temperature`  | `0.0`        | 为获得可重复的评分，请保持较低值。                  |
| `track`        | `True`       | 控制 Opik 追踪。                                    |
| `project_name` | `None`       | 覆盖日志记录目标位置。                              |

评审器输出 0 到 10 之间的整数（由 Opik 缩放到 0–1）；读取 `score.reason` 可定位错误的调用、缺失的校验或误读的输出。