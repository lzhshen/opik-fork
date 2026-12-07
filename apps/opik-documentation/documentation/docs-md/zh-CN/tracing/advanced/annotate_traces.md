> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 记录用户反馈

记录用户反馈并对 Trace 打分，是评估和改进智能体的关键环节。通过对特定交互或整段对话流程系统地记录定性或定量的反馈，你可以：

1. 跟踪一段时间内的表现
2. 找出需要改进的方面
3. 比较不同的模型版本或提示词
4. 收集用于微调或重新训练的数据
5. 向相关方提供关于系统有效性的具体指标

## 使用 SDK 记录用户反馈

你可以使用 SDK 记录用户反馈并对 Trace 打分：

**`Typescript SDK`**

```typescript title="Typescript SDK" language="typescript" wordWrap
import { Opik } from "opik";

const client = new Opik();

// Create a new trace with a span
const trace = client.trace({
  name: "my_trace",
  input: { input: "Hi!" },
  output: { output: "Hello!" },
});

const span = trace.span({
  name: "processing",
  input: { step: 1 },
});
span.update({ output: { result: "processed" } });
span.end();
trace.end();

// Log feedback scores to existing traces
client.logTracesFeedbackScores([
  { id: trace.data.id, name: "overall_quality", value: 0.9, reason: "Good answer" },
  { id: trace.data.id, name: "coherence", value: 0.8 }
]);

// Log feedback scores to existing spans
client.logSpansFeedbackScores([
  { id: span.data.id, name: "accuracy", value: 0.95 }
]);

// Flush to ensure all data is sent
await client.flush();
```

**`Python Function Decorator`**

```python title="Python Function Decorator" language="python" wordWrap
import opik
from opik import opik_context

@opik.track
def my_function():
  opik_context.update_current_trace(
    feedback_scores=[
      {
        "name": "user_feedback",
        "value": 1,
        "reason": "Good answer" # Optional
      }
    ]
  )

  return "Hello, world!"
```

**`Python SDK`**

```python title="Python SDK" language="python" wordWrap
import opik

client = opik.Opik()

# Log feedback scores to an existing trace
client.log_traces_feedback_scores(
  scores=[
    {"id": "trace_id", "name": "user_feedback", "value": 1, "project_name": "my-project"},
    {"id": "trace_id", "name": "accuracy", "value": 1, "reason": "Good answer", "project_name": "my-project"} # Optional reason score
  ]
)

# Log feedback score to a new trace
client.trace(
  name="my_trace",
  input={"input": "Hi!"},
  output={"output": "Hello!"},
  feedback_scores=[
    {"name": "user_feedback", "value": 1, "reason": "Good answer"}
  ]
)
```

## 通过 UI 标注 Trace

要通过 UI 标注 Trace，你可以在 Trace 页面中找到要标注的 Trace，然后点击 `Annotate` 按钮。这会打开一个侧边栏，你可以在其中为 Trace 添加标注。

你可以通过 UI 同时标注 Trace 和 Span，请确保你在侧边栏中选中了正确的 Span。

![](../../../_assets/images/b84020d00dab-4452de97d7a787b9ebfe09d9bdb901fa4f9129f236441d58d560721ca9c7bfff.webp)

提供反馈分数后，你还可以添加原因，说明为什么给出这一分数。这对于为分数补充额外背景很有用。

如果多位团队成员正在标注同一条 Trace，你可以在 UI 的 `Feedback scores` 部分看到每位成员的标注。平均分数会显示在 Span 和 Trace 级别。

> **提示**
>
> 如果你想要更专门的标注界面，可以使用 [标注队列](../../evaluation/annotation_queues.md)功能。

## 在线评估

你不需要手动标注每一条 Trace 就能衡量智能体的表现！通过使用 Opik 的[在线评估功能](../../production/online-evaluation/rules.md)，你可以定义 LLM 作为评审的指标，自动为你全部或部分生产环境 Trace 打分。

![在线评估规则编辑器面板](../../../_assets/images/9722378fe8f8-online_evaluation_llm_judge_panel.png)

## 手动评估

在线评估会基于采样率和已启用的规则自动为 Trace 打分，而手动评估让你完全控制哪些 Trace 或线程在何时被评估。当你需要以下操作时，这尤其有用：

* 评估特定失败或需要进一步检查的 Trace 或线程
* 将评估规则应用于采样未覆盖的历史数据
* 在启用自动打分之前，先在选定的样本上测试新的评估规则
* 用更新或修改后的规则重新评估 Trace

### 手动评估的工作原理

手动评估允许你直接从 UI 将任意现有评估规则应用于选定的 Trace 或线程，绕过采样率和规则的启用状态。你可以从以下位置触发手动评估：

1. **Trace 页面**：选中一条或多条 Trace，点击「Evaluate」以应用 Trace 级规则
2. **线程页面**：选中一个或多个线程，点击「Evaluate」以应用线程级规则

> **注意**
>
> **重要**：Trace 级规则只能应用于 Trace，线程级规则只能应用于线程。请确保你为所选实体使用了合适的规则类型。

当你触发手动评估时：

* 所有选中的 Trace/线程都会进入评估队列，不受采样率限制
* 你可以一次性应用多条规则
* 即使规则当前处于禁用状态，也会执行
* 评估结果会作为反馈分数显示在被评估的 Trace/线程上
* 评估是异步处理的，因此你可能需要等待几秒钟或刷新页面才能看到结果

这让你能够灵活地在需要时精确评估所需内容，而无需等待下一条采样 Trace，也无需修改在线评估配置。

## 后续步骤

你可以更进一步：

1. [在生产环境中为智能体打分](../../production/online-evaluation/rules.md)，以跟踪并发现智能体的具体问题
2. [使用标注队列](../../evaluation/annotation_queues.md)来组织 Trace，供专家团队审阅和标注
3. [查看我们的 LLM 作为评审指标](../../evaluation/metrics/overview.md)