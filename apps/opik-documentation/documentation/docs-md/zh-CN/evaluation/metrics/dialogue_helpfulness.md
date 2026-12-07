> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 对话有用性

> 衡量助手回复在对话中有多有用

# Dialogue Helpfulness 评审

`DialogueHelpfulnessJudge` 评估助手回复的有用程度。它会给那些确认用户请求、利用可用上下文并给出可执行建议的回复更高分。评审器只能看到 `output` 字符串，因此若希望它考虑之前的轮次，请把历史轮次与回复一并放入 `output`。

**`为一条支持回复打分`**

```python title="Scoring a support reply" wordWrap
from opik.evaluation.metrics import DialogueHelpfulnessJudge

dialogue = """USER: My VPN disconnects every 5 minutes.
ASSISTANT: Try reinstalling the client.
USER: I already did.
LATEST ASSISTANT REPLY: Can you send logs? I'll escalate to network engineering.
"""

metric = DialogueHelpfulnessJudge()
score = metric.score(output=dialogue)

print(score.value)
print(score.reason)
```

## 输入

| 参数 | 类型  | 必需 | 说明                                                                                                                     |
| -------- | ----- | -------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `output` | `str` | **是**  | 发送给评审器的文本。请在此放入对话历史（交替的 USER / ASSISTANT 块）以及最新的助手回复。 |

`input`、`conversation` 以及任何其他关键字参数都会被接受但忽略：它们永远不会进入评审器提示词。

## 配置

| 参数      | 默认值      | 说明                                                          |
| -------------- | ------------ | -------------------------------------------------------------- |
| `model`        | `gpt-5-nano` | 对于复杂的企业工作流，可切换为更大的评估器模型。 |
| `temperature`  | `0.0`        | 使用低温度以获得可复现的基准结果。               |
| `track`        | `True`       | 在 Opik 中记录该评估。                                 |
| `project_name` | `None`       | 当需要将结果路由到其他项目时设置。               |

请将该评审器集成到回归测试套件中，以便在修改提示词或升级助手模型后捕获回归。