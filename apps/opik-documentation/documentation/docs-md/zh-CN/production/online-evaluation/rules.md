> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 在线评估规则

生产应用记录的 trace 多到无法人工逐一审查。在线评估会为你打分：你只需定义一次评估器，Opik 就会在记录新的 trace、线程或 span 时对其运行。

## 在线评估的工作原理

一条在线评估规则（即评估器）由三部分组成：

* **对什么打分：** 一个作用域（trace、线程或 span），以及可选的过滤器和采样率。
* **如何打分：** LLM 作为评审的提示词、决策模型，或 Python 代码。
* **返回什么：** 一个或多个反馈分数，存储在被评估的每个条目上。

评估器只对创建之后记录的条目运行。要对更早的数据打分，请参阅 [对已有数据运行评估器](#对已有数据运行评估器)。

你可以在 UI 中或通过 [REST API](../../reference/rest-api/overview.md) 创建评估器。

## 创建评估器

### 打开在线评估页面

打开你的项目，然后在侧边栏中选择 **Online evaluation**。

### 选择评估器类型

点击 **Evaluator**，然后选择 **LLM-as-a-Judge**、**Decision model** 或 **Code evaluator**。

![Evaluator 菜单，包含 LLM-as-a-Judge、Decision model 和 Code evaluator](../../../_assets/images/3b3ba661be9d-online_evaluation_evaluator_menu.png)

### 进行配置

填写打开的面板，然后点击 **Create evaluator**。

该面板有两列：

* **左侧：** 评估器的 **Name** 和提示词或代码编辑器。
* **右侧：** **Scope**、**Filtering and sampling** 卡片、分数，以及 LLM-as-a-Judge 的 **Cost limit (USD)**。

使用页脚的 **Enabled** 开关，可在暂停状态下创建评估器。

![新建 LLM-as-a-Judge 评估器的规则编辑面板](../../../_assets/images/9722378fe8f8-online_evaluation_llm_judge_panel.png)

> **注意**
>
> **Code evaluator** 仅在你的 Opik 部署启用了 Python 评估器时才会出现。

## LLM 作为评审

LLM 作为评审的评估器会向模型发送提示词，并读回分数。默认情况下它以「智能体作为评审」的方式工作：评审会收到完整的 trace、线程或 span，并可在打分前对其进行探查。

### 智能体作为评审

我们精心优化了智能体作为评审，以避免成本失控，因此即使面对超大的 trace，一次评估的成本也能保持可预测：

* **自适应截断。** 小的 trace 会原样进入提示词。对于较大的 trace，Opik 会缩短过长的文本值并标记截断位置，使评审在需要时可以取回完整值。极大的 trace 会变成其 span 的提纲。
* **有界探查。** 评审可以在有限轮次内调用工具，之后必须返回分数。
* **成本上限。** 设置 [成本上限](#成本上限)，在评估达到预算时停止评审。此时它会返回已收集到的分数。

在提示词中放入代表整个条目的变量。无论条目形态如何，评审都会收到该条目，因此你无需知道哪些字段存放了数据。

| 变量 | 作用域 | 评审收到什么 |
| ------------- | ------- | ----------------------------------------- |
| `{{trace}}`   | Traces  | 完整 trace 及其 span                      |
| `{{span}}`    | Spans   | 完整 span                                 |
| `{{context}}` | Threads | 对话内容，参见 [Threads](#线程)         |

新建评审时首先要做选择：挑选一个 [模板](#模板)，或点击 **Type your prompt** 自行编写。模板已经使用了所选作用域对应的变量。

对于支持工具调用的模型，评审可在打分前使用以下工具探查条目：

* `read`：读取 trace 或其某个 span
* `jq`：提取指定路径
* `search`：在 trace 中任意位置查找文本
* `get_trace_spans`：列出该 trace 的 span
* `get_attachment`：以图片、音频或文本形式获取附件文件

在不支持工具调用的模型上，评审会在一次调用中拿到截断后的条目。

这最适合智能体：评审可以检查运行了哪些工具、以什么顺序运行、返回了什么，而不只是最终答案。

你无需描述输出格式。评估器运行时，Opik 会把分数的 JSON 格式加入提示词。

### 模板

新建评审时，模板会以卡片形式展示。之后可点击提示词标题栏中的 **Templates** 加载模板。选择模板会替换提示词和分数，并设置评估器名称。

| 作用域 | 模板 |
| ------- | ------------------------------------------------------------------------------ |
| Traces  | 任务完成度、幻觉、内容审核、答案相关性、工具正确性 |
| Threads | 任务完成度、对话连贯性、用户挫败感         |
| Spans   | 任务完成度                                 |

所有模板都返回布尔分数。Trace 模板通过 `{{trace}}` 读取 trace，线程模板通过 `{{context}}` 读取对话，span 模板通过 `{{span}}` 读取 span。

![提示词标题栏中的 Templates 菜单](../../../_assets/images/7fabff7e3c03-online_evaluation_judge_templates.png)

### 模型

在提示词标题栏中选择评审模型。旁边的设置图标可打开模型设置（如 temperature，前提是模型支持）。要评审图片、音频或视频，请选择支持它们的模型。

### 分数

**Score configuration** 卡片定义评审返回什么：

* **主分数：** 使用评估器名称，并随评估器重命名而变更。要给它不同的名称，请将鼠标悬停在名称上并点击编辑图标。自定义名称在评估器重命名时保持不变。选择其类型：**Boolean**、**Integer** 或 **Number**。提示词需描述如何计算它。
* **附加分数：** 在同一次调用中增加另一个分数。点击名称进行编辑，然后选择类型并写入计算说明。

每个分数都以其名称作为反馈分数存储。

### 成本上限

**Cost limit (USD)** 限制单次评估的花费。一旦达到，评审就会停止并返回已收集的分数。留空表示不设上限。span 作用域不支持成本上限。

### 图片、音频和视频

在 trace 和 span 作用域下，提示词底部的按钮可添加图片、音频或视频。输入 URL 或变量，例如 `{{input.image_url}}`。支持图片 URL 和 base64 编码的图片。

对于多模态智能体，`{{trace}}` 往往更简单：评审可以使用 `get_attachment` 工具获取 trace 的附件。

### 高级：插入特定字段

当你知道要评审哪些字段时，只插入这些字段，而不是整个条目。提示词更小，因此评估成本更低、运行更快。评审始终看到相同的字段，分数随时间保持可比。

输入 `{{` 插入变量。选择器会列出最近 trace 或 span 中发现的字段。选择一个字段，或输入使用 `.` 表示对象、`[` 表示数组的路径，例如 `{{input.question}}`、`{{output}}` 或 `{{metadata.customer_tier}}`。路径必须以 `input`、`output` 或 `metadata` 开头。在 trace 作用域下，`{{spans}}` 会以 JSON 形式插入该 trace 的所有 span。

![在提示词中输入两个花括号后打开的变量选择器](../../../_assets/images/dfc56842dd5c-online_evaluation_variable_picker.png)

线程作用域不支持字段变量，此处提示词只能使用 `{{context}}`。

## 决策模型

决策模型针对一段文本回答是/否问题，并为每个答案返回概率。这使它成为用于通过/失败检查的快速、低成本评审。Opik 通过 OpenRouter 支持 [Jev](../../integrations/typesafe.md)（TypeSafe AI 的分类器）：`~typesafe/jev-latest` 或固定版本，例如 `typesafe/jev-1.13`。

![决策模型评估器的规则编辑面板](../../../_assets/images/da15d10fef84-online_evaluation_decision_model.png)

要创建一个，点击 **Evaluator** > **Decision model**，然后挑选模板或点击 **Write your own**。之后点击文本卡片标题栏中的 **Templates** 加载其他模板。模板包括任务完成度、幻觉、答案相关性、内容审核、合规风险和支持回复。支持回复会在一次调用中提出三个问题：回复是否解决了问题、语气是否礼貌、是否升级处理。

该表单包含两部分：

* **要评审的文本。** 这里只放数据，使用 `{{` 插入字段，例如 `{{input}}` 和 `{{output}}`。类似「你是一位公正的评审」这样的说明只会增加噪音。
* **问题。** 每个问题对应一个布尔分数。创建时，主问题以评估器命名。使用 **Add question** 添加更多问题，每个都有自己的分数名称。请把每个问题表述为「是」即代表你计为 true 的结果。

概率为 `0.5` 或更高时 Opik 存储 `1`，低于则存储 `0`。原因中会显示概率，例如 `Probability: 0.93`。所有问题都在一次调用中回答，因此额外问题几乎不会增加延迟或成本。

决策模型需要 OpenRouter 提供方。若尚未连接，请点击文本卡片标题栏中的 **Connect OpenRouter**。你也可以在 **Configuration** > **AI Providers** 下添加。

与 LLM 作为评审相比，决策模型不支持：

* 线程作用域
* `{{trace}}` 和 `{{span}}`。`{{spans}}` 在 trace 作用域下仍然可用。
* Integer 和 Number 分数
* 模型设置、媒体和成本上限

Jev 对文本和问题合计有 32,000 token 的上下文。超出该限制的评估会被跳过，原因记录在评估器日志中。若发生这种情况，请把文本指向更窄的字段。每次调用都会作为 LLM span 记录，包含其 token 用量和成本，因此决策模型会出现在 [成本追踪](../../tracing/advanced/cost_tracking.md) 中。

## 代码评估器

代码评估器运行一个 Python 指标。可用于精确匹配、关键词、格式检查或任意自定义逻辑。

![代码评估器的规则编辑面板](../../../_assets/images/098a81cc7169-online_evaluation_code_evaluator.png)

`score` 方法接收固定参数，由 Opik 从每个条目填充：

| 作用域 | 参数 |
| ------- | -------------------------------------- |
| Traces  | `input`, `output`, `metadata`, `spans` |
| Spans   | `input`, `output`, `metadata`          |
| Threads | `conversation`                         |

只声明你需要的参数。仅当 `score` 声明了 `spans` 时 Opik 才获取 trace 的 span，因此只有在你的指标读取它们时才添加 `spans=None`：

```python wordWrap
from opik.evaluation.metrics import base_metric, score_result

class MyCustomMetric(base_metric.BaseMetric):
    def __init__(self, name: str = "my_custom_metric"):
        self.name = name

    def score(self, input, output, metadata=None, **ignored_kwargs):
        # Add your logic here

        return score_result.ScoreResult(
            value=0,
            name=self.name,
            reason="Optional reason for the score"
        )
```

在线程作用域下，`conversation` 是消息列表：

```python wordWrap
[
    {"role": "user", "content": "Hello, how are you?"},
    {"role": "assistant", "content": "I'm good, thank you!"}
]
```

## 作用域

右列顶部的 **Scope** 决定评估器对什么打分。已存在的评估器无法更改作用域。

* **Traces：** 对每个 trace 打分。
* **Threads：** 对整个对话打分。
* **Spans：** 对单个 span 打分，例如每次 LLM 调用或工具调用。

### 实验 trace

在 trace 作用域下，作用域下方的 **Score** 行决定评估器对哪些 trace 打分：**production traces**（默认，即通过 SDK 记录的 trace）、**experiment traces** 或 **all traces**。过滤器和采样率不适用于实验 trace，因此每个实验 trace 都会被打分。

来自 Playground 和优化运行的 trace 只在你为该次运行选择评估器时才会被评估。线程和 span 评估器只对生产数据运行。

### 线程

线程评估器对整个对话打分。在 LLM 作为评审中，提示词必须恰好包含一次 `{{context}}`，且不含其他变量。默认情况下，`{{context}}` 包含交换的消息：

```json wordWrap
[
  { "role": "user", "content": "Hello, how are you?" },
  { "role": "assistant", "content": "I'm good, thank you!" }
]
```

对于支持工具调用的模型，Opik 会用完整线程丰富 `{{context}}`：包括每个 trace 和 span，及其类型、输入、输出和元数据。可用于检查智能体如何得出结论：

* **工具调用顺序：** 在答案写出之前先执行了检索步骤。
* **依据：** 答案中的每个论断都有更早的工具结果作为支撑。
* **升级处理：** 对话需要时，智能体转交给了人工。

过长的值会被截断，评审可以使用 `read`、`jq` 和 `search` 查看更多内容。

线程最后活动之后，Opik 会等待一段冷却期再打分，以便评估器看到完整对话。

> **注意**
>
> 默认冷却期为 15 分钟。在 Opik Cloud 上，可在工作区设置中的「Thread online scoring rule cooldown period」下更改。对于自托管安装，请设置 `OPIK_TRACE_THREAD_TIMEOUT_TO_MARK_AS_INACTIVE` 环境变量。

## 过滤与采样

打开 **Filtering and sampling** 卡片以限制评估器的打分范围：

* **过滤器：** 只对匹配的条目打分，例如名称包含 `chat_agent` 的 trace，或类型为 `llm` 的 span。点击 **Add filter** 可组合多个条件。
* **采样率：** 参与打分的匹配条目比例。设为 `100%` 时，每个条目都会被打分。

过滤与采样只适用于生产数据，不适用于实验。

## 编辑、克隆和删除评估器

点击表格中的评估器以编辑模式打开，然后点击 **Save changes**。行操作菜单中还有 **Clone**（打开一份副本，可修改并另存为新评估器）和 **Delete**。

## 对已有数据运行评估器

评估器只对创建之后记录的条目打分。要对更早的数据打分：

1. 打开 **Logs**，选择要评估的 trace、线程或 span。
2. 点击工具栏中的评估按钮（）。
3. 在 **Run online evaluation rules** 中，选择评估器并点击 **Evaluate traces**（或 threads、spans）。

![Run online evaluation rules 对话框](../../../_assets/images/9cff2424a6d6-online_evaluation_run_rules_dialog.png)

即使评估器已禁用也会运行，且忽略采样率。要从此处创建评估器，点击 **Create a new rule**。面板会以与所选内容匹配的作用域打开。

> **注意**
>
> 评估在后台运行。结果可能需要片刻才出现：查看评估器日志，或刷新 trace 或线程。

## 查看分数

分数作为反馈分数存储在每个 trace、线程或 span 上。你可以在 trace 侧边栏中看到它们，在 trace 表格中查看平均值，并在项目仪表盘中随时间追踪。

![Opik 仪表盘](../../../_assets/images/509f9a0cccdf-opik_monitoring_dashboard.gif)

由于它们是常规反馈分数，当平均值越过阈值时，也能触发发送到 Slack、PagerDuty 或 webhook 的 [告警](../alerts/alerts.md#基于自定义指标告警)。

## 在新编辑器之前创建的评估器

已存在的评估器继续照常运行。当你在编辑器中打开它们时：

* **含多条消息的评审** 会显示提示：LLM 作为评审现在使用单个提示词，保存时消息会合并为一个提示词。系统消息中的媒体会被移除，因为它从未发送给模型。
* **变量映射** 会以内联路径形式显示。映射到 `input.messages[0].content` 的 `{{question}}` 变量会显示为 `{{input.messages[0].content}}`。
* **带自定义参数映射的代码评估器** 会显示提示及 **Convert to standard parameters** 按钮。它会把 `score` 重写为标准参数，并从这些参数中读取你的字段。如果代码无法转换，请手动更新 `score` 方法。
* **Jev 规则** 会以决策模型评估器形式打开。

## 下一步

* 为你的评估器分数 [设置告警](../alerts/alerts.md)
* [构建仪表盘](../../tracing/dashboards/dashboards.md) 以随时间追踪分数
* [编写自定义指标](../../evaluation/metrics/custom_metric.md)，在上线生产前离线测试