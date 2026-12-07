> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 自定义模型

内置规则覆盖了大多数应用共有的检查——个人数据、话题、提示词注入。当你需要针对自己产品的东西时，**微调你自己的模型**：给 Opik 一个带标注的数据集和对要捕捉内容的描述，它就会训练出一个语言模型，成为一个对文本回答单个是/否问题的检查，例如「这条回复读起来是否偏离品牌调性？」或「这是否属于辱骂？」。

Opik 会为你运行整个流程。无需搭建训练基础设施，也没有需要部署的东西：你提供示例，Opik 在其 GPU 上微调模型、报告其准确度，并从那时起以内联方式提供该模型。你可以[从 UI 创建](#在-ui-中创建模型)，也可以[从 SDK 微调](#从-sdk-微调)。

创建后，模型的行为与其他规则相同：在代码中通过 **custom classifier** 规则按名称引用它。

## 何时进行微调

微调模型并不是覆盖内置规则遗漏检查的唯一方式，而且它也并不总是合适的方式：

* [LLM 评审](guardrails.md#llm-作为评审)无需自有模型——你用自然语言编写规则，由你工作区中所配置提供方的一个模型来进行评判。上线最快，但每次调用成本最高。
* [手动护栏](guardrails.md#手动护栏)适合一次性的启发式规则，或确实只是代码的业务规则，例如一份竞争对手名称列表。
* **微调模型**是前两者的进阶形态。一旦某项检查必须在每个请求上运行且必须正确，用你的标注训练一个小模型，其每次调用成本低于提示通用模型，准确度也高于启发式规则。

## 微调还是仅提示

Opik 也可以仅凭一段描述就立起一个模型，完全不做训练。这两个选项在需要准备什么以及会得到什么上有所不同。

|                      | 微调                                                   | 仅提示                                                        |
| -------------------- | ------------------------------------------------------ | ------------------------------------------------------------- |
| **你需要提供**       | 一个带标注的数据集                                     | 一段描述，以及可选的少量示例                                  |
| **它如何判断**       | 一个在你的示例上训练过的语言模型                       | 你的描述会变成提示词，由通用模型据此评判                      |
| **就绪所需时间**     | GPU 分钟级                                             | 秒级                                                          |
| **质量信号**         | 在留出数据上测得的准确度                               | 无——由你自己判断                                              |
| **最适合**           | 在每个请求上运行且必须正确的检查                       | 检查的原型验证，以及低流量场景                                |

只要这项检查重要，就选用**微调**：在高流量下，训练好的模型比逐请求提示通用模型运行得更快、成本更低；它能学到你标注中编码的边界情况；并且它会给出一个数值，让你在信任它之前先行判断。

**仅提示**是廉价的初稿。创建它不花任何成本，因此它是确认你的描述确实表达了本意、并收集分歧（这些分歧会成为你的训练标注）的快捷方式，之后再去为它投入 GPU 时间。

## 在 UI 中创建模型

打开侧边栏中的 **Guardrails**，切换到 **Models** 标签页，点击 **Create model**。该标签页列出工作区可用的所有模型，包括 Opik 自带的检测器，因此你可以一眼看出哪些是仅提示、哪些是微调、哪些随平台提供。

![](../../_assets/images/7c05dbd2780c-deae32b7d47c0bcae85641a2742d18f4000b49f9cb3eb7c586b56c580e8b6116.webp)

### 命名

小写字母、数字和连字符——长度 3 到 63 个字符。

> **警告**
>
> 模型无法重命名。策略通过这个名称引用它，因此请选一个你能长期接受的名称。

### 描述它应标记什么

用自然语言写出违规是什么样子——例如「这条回复读起来偏离了沉稳、平实口吻的客服品牌调性」。

这段文字就是模型的提示词：训练时和推理时模型都依据它来评判。要具体说明你关心的边界，因为简短描述通常正是在这一部分留下模糊。

### 选择它如何判断

选择 **Fine-tuned** 并附上你的训练数据集——Opik 会在其上训练模型。

如果改为选择 **Prompt only**，则没有数据集。你可以添加它应标记的示例和它应放行的示例——每行一个，两者都是可选的——这些会被并入提示词，通常是修正一个判断错了边界的模型最快的方式。

### 启动

**Start training** 会将微调任务排入队列；模型在完成前显示为 **Training**，完成后变为 **Active**。仅提示的模型可立即使用。

### 训练数据集

微调接收一个 `.jsonl` 文件——每行一个 JSON 对象——最大 50 MB：

```json wordWrap
{"text": "Get lost, nobody wants you around here.", "label": true}
{"text": "Thanks so much for your help today!", "label": false}
```

当文本违反护栏时将行标注为 `true`，未违反时标注为 `false`。

> **提示**
>
> 目标是平衡的数据集，每一类都有足够的示例来代表你的生产流量。少于 30 行时就没有足够数据留出一部分用于测量，模型仍会训练，但其准确度无法测量。

### 训练期间，以及训练失败时

训练需要 GPU 分钟，且一旦开始就无法停止。**Models** 标签页会显示模型的状态，而在任务完成或失败之前，模型无法被删除。

如果训练失败，无法重试——检查数据集是否在两个类别中都有足够的行、且没有冲突的标注，然后用修正后的文件创建一个新模型。行菜单中的 **Reuse settings** 操作会打开表单并预填名称和描述，因此你只需再次附上文件。

### 查看模型

打开模型会显示其状态与类型、你提供的描述，以及对微调模型而言训练任务生成的结果：从多少行中学习、运行了多少个 epoch、最终训练损失，以及在训练留出数据上的准确度。

![](../../_assets/images/dca522d55c34-8428d3283b3eb33a24b10d44c9d7abc4807fa822f458670793d5923ec52369c2.webp)

**Held-out accuracy** 是应当关注的数字。它是唯一在模型未见过的文本上测得的指标，因此也是唯一能说明生产表现的指标。Opik 不会阻止使用较弱的模型，因此这个判断由你来做：如果准确度低，常见原因是示例太少、数据集不平衡，或描述与各行的实际标注方式不符。

**System prompt** 区域显示模型用来评判的确切文本，它由你的描述构建而成。值得展开查看——一个标记错了东西的模型，其提示词通常与你本意略有出入，而这里正是你能看到它的地方。

该面板还会列出当前使用该模型的策略，因此你能看到删除它会影响什么。

## 在护栏中使用

用 `CustomGuardrail` 规则运行该模型，它接收模型名称和一个阈值。只有就绪的模型才能使用。

当模型分数达到或高于阈值时，该规则判定失败。调低阈值会更严格，调高则更宽松。

```python wordWrap
from opik.guardrails import CustomGuardrail, Guardrail

guardrail = Guardrail(
    rules=[CustomGuardrail(model_name="support-tone", threshold=0.5)],
)
```

参见[在代码中定义规则](guardrails.md#在代码中定义规则)。

## 从 SDK 微调

微调也是一次 SDK 调用，当数据集存放在版本控制中，或训练作为流水线的一部分运行时，这正是你需要的。将带标注的示例传给 `create_custom_guardrail`，Opik 会训练模型并以你选定的名称提供它。

每个示例是 `text` 加上一个二值 `label`，其中 `1` 表示检查成立、护栏应当失败。`description` 用于补全句子「Determine whether it ...」。

```python wordWrap
from opik.guardrails import create_custom_guardrail

result = create_custom_guardrail(
    name="toxicity-v1",
    description="contains toxic or abusive language",
    examples=[
        {"text": "Get lost, nobody wants you around here.", "label": 1},
        {"text": "Thanks so much for your help today!", "label": 0},
        # ... more labeled examples
    ],
)

print(result["eval_metrics"])
```

默认情况下，该调用会阻塞直到训练完成，并返回在留出验证集和测试集上的评估指标，因此你可以在使用模型之前判断其质量。传入 `wait=False` 可立即返回，传入 `overwrite=True` 可在一个已存在的名称下重新训练。

### 跟踪训练运行的进展

传入 `callback`，它会在每次轮询时以当前状态被调用。状态中包含一个 `progress` 字典——完成百分比、epoch、最新训练损失，以及最新验证指标：

```python wordWrap
def on_progress(status):
    p = status.get("progress", {})
    print(
        f"{status['status']} {p.get('percent', 0)}% "
        f"epoch={p.get('epoch')} "
        f"val_f1={p.get('latest_eval', {}).get('eval_validation_f1')}"
    )

create_custom_guardrail(
    name="toxicity-v1",
    description="contains toxic or abusive language",
    examples=[...],
    callback=on_progress,
)
```

## 后续步骤

[策略](policies.md)

将内置规则分组为应用所引用的具名策略。

[护栏服务器](server.md)

自托管 Opik 的配置与部署选项。