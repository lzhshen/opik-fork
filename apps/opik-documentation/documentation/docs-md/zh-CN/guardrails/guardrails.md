> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 规则

一条**规则**就是一项配置好的检查。本页介绍 Opik 提供的五种规则类型：每种类型检测什么、需要你配置什么，以及运行它需要哪些条件。

PII、Topic 和提示词注入规则要放进 Opik UI 中的[策略](policies.md)，然后由你的应用按名称运行该策略。配置存放在 Opik 中，你的代码只需调用 `validate`。

![](../../_assets/images/60040aad8c0e-guardrails_results.gif)

## 快速开始

在 UI 中创建包含所需规则的策略，然后基于该策略构建护栏并校验你的文本。检查失败会抛出异常，因此受保护的流程只有在 `validate` 正常返回后才继续。

```python wordWrap
from opik.guardrails import Guardrail
from opik import exceptions

guardrail = Guardrail.from_stored_policies(names=["no-financial-advice"])

llm_response = "You should buy some NVIDIA stocks!"

try:
    guardrail.validate(llm_response)
except exceptions.GuardrailValidationFailed as e:
    print(e)
```

该调用是阻塞的，因为它的全部意义就在于：在应用返回你不希望用户看到的响应之前将其拦截。

> **提示**
>
> 关于创建策略、组合多个策略，以及在整个工作区的每个应用中强制执行，请参阅[策略](policies.md)。

> **注意**
>
> PII、Topic 和提示词注入规则，以及承载它们的策略，由 Opik 自身进行检查，仅在 Opik Cloud 的 Enterprise 套餐中提供。LLM judge 规则在 SDK 中运行，自定义分类器规则则在自托管的[护栏服务器](server.md)上运行。

## 五种规则类型

OpenAI 或 Anthropic 等提供商已经拦截了最普遍的风险，例如有害或恶意内容。Opik 的规则覆盖剩余风险，这些风险通常与你的产品相关，需要更细致地配置。

每种规则都会选择在其问题上能取得准确率、延迟与成本最佳平衡的方法——用小语言模型回答关于个人数据、主题和注入检测的聚焦问题，用完整 LLM 做细微判断。

PII、Topic 和提示词注入规则在策略中配置：开启规则并填写其字段。LLM judge 和自定义分类器规则则[在代码中定义](#在代码中定义规则)。

### PII

检测敏感个人信息，例如姓名、地址、电子邮件地址、电话号码和信用卡详细信息。

**你需要配置**

* **要拦截的个人数据** —— 要查找的类别：信用卡号、电话号码、电子邮件地址、银行账号（IBAN）、IP 地址、车牌号码、邮寄地址、个人姓名、加密货币钱包地址、医疗执照号码和 URL。

*每个类别都是向小语言模型提出的一个是或否问题。*

### Topic

让输入和输出保持在主题范围内。

**你需要配置**

* **受限主题** —— 文本不得涉及其中任何一项。
* **允许主题** —— 文本必须至少涉及其中一项。

可以只设置一个列表，也可以两个都设置，但同一主题不能同时出现在两个列表中。受限主题是常见用法：列出你的应用必须避开的主题。

*小语言模型会从每个列表中判断文本所属的主题。*

### 提示词注入

检测试图让 LLM 忽略、覆盖或泄露其指令的行为，以及其他恶意查询。将其用于用户输入，可在越狱和注入攻击到达模型之前将其拦截。

无需配置：开启规则即可。

*该护栏依赖小语言模型。*

### LLM 作为评审

用自然语言描述的规则来检查文本。由于由完整 LLM 进行评判，它能发现启发式方法和分类器漏掉的细微问题——例如给出受监管的建议、偏离品牌语气。

**你需要配置**

* **指令** —— 用你自己的话表述的规则。例如："The text must not provide medical advice, diagnoses, or dosage recommendations."
* **模型** —— 由哪个模型评判。该模型必须可通过 [AI Providers](../administration/workspace-settings/ai_providers.md) 中配置的 LLM 提供商使用。

> **注意**
>
> 评审模型是内联运行的，会为它守护的每次调用增加延迟，因此优先选择提供商最新一代中快速、小巧的模型，而不是大型推理模型。
> 好的选择是低延迟档位，例如 OpenAI `gpt-4o-mini`、Google Gemini Flash 模型或 Anthropic Claude Haiku 模型。

SDK 自行运行该规则。其模型调用会作为护栏 Span 下的嵌套 LLM Span 记录，因此你可以在 Trace 中查看确切的提示词、响应和 token 用量。

*该护栏依赖大语言模型，最适合准确率比延迟更重要的复杂检查。*

### 自定义分类器

运行[你自行微调的模型](custom-guardrails.md)——这项检查针对你的产品回答一个是或否问题，例如某条回复../../guardrails/server.md[护栏服务器](server.md)会用你的标注样server.md。

**你需要配置**

* **模型** —— 运行你的哪个模型。
* **阈值** —— 分数达到或超过该值时规则判定失败。

关于如何微调模型，请参阅[自定义模型](custom-guardrails.md)。

*该护栏依赖用你自己的标注样本微调过的小语言模型。*

## 处理失败

护栏失败会抛出异常，你的应用代码需要处理它——重试、回退到安全的默认值，或返回错误，视具体情况而定。

> **警告**
>
> 护栏是失败关闭（fail closed）的。如果某项检查无法评估（例如无法访问 Opik、请求超时、
> 工作区中未提供护栏，或 LLM judge 提供商调用失败），`validate` 会抛出
> `opik.exceptions.GuardrailValidationError`，而不是让文本通过。该异常是 `GuardrailValidationFailed` 的子类，因此已有的
> `except GuardrailValidationFailed` 块同样会终止请求。请这样组织代码：只有当 `validate` 成功返回时，受保护的流程才继续。

### 流式响应与长输入

反复调用 `guardrail.validate`，可以逐块检查响应，或分别检查长输入的各个部分。结果会作为额外的 Span 添加到同一个 Trace 上。

```python wordWrap
for chunk in response:
    try:
        guardrail.validate(chunk)
    except exceptions.GuardrailValidationFailed as e:
        print(e)
```

## 使用结果

当护栏在 LLM 调用上失败时，Opik 会自动把信息添加到 Trace 中。你可以将项目中的 Trace 筛选到那些未通过护栏的项。

![](../../_assets/images/411d1571d4f7-d555a76999559dfedc72e874c127aaca3b1126e7276af999349600b8a0d1d282.webp)

要查看每个护栏随时间变化的失败频率，请打开项目的 **Metrics** 部分。

## 限制

* 一个 Topic 规则的每个列表最多包含 254 个主题，每个主题最长 256 个字符。
* 一个护栏最多检查 32 条 PII、Topic 和提示词注入规则，其中计入从策略中获取的规则。
* 这些规则合计最多向模型提出 64 个问题：每个 PII 类别一个问题、每个主题列表一个问题、提示词注入一个问题。需要更多问题的护栏会在任何检查运行之前被拒绝。

## 在代码中定义规则

规则也可以直接内联列出，而不必存放在策略中。这对于快速试验或只有某个脚本关心的检查很方便，LLM judge 和自定义分类器规则也正是这样使用的。

> **警告**
>
> 以这种方式定义的规则对其他人不可见，只能通过编辑并重新部署你的应用来修改。
> 对于任何在生产中运行的东西，请优先使用[策略](policies.md)。

```python wordWrap
from opik.guardrails import Guardrail, PII, Topic
from opik import exceptions

guardrail = Guardrail(
    rules=[
        Topic(restricted_topics=["finance", "health"]),
        PII(entities=["CREDIT_CARD", "PERSON"]),
    ]
)

try:
    guardrail.validate("You should buy some NVIDIA stocks!")
except exceptions.GuardrailValidationFailed as e:
    print(e)
```

每种规则类型都有一个对应的类，接受与 UI 中相同的设置：

| Rule              | Class             | Arguments                                                                                                                                                      |
| ----------------- | ----------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| PII               | `PII`             | `entities`（可取 `CREDIT_CARD`、`PHONE_NUMBER`、`EMAIL_ADDRESS`、`IBAN_CODE`、`IP_ADDRESS`、`NRP`、`LOCATION`、`PERSON`、`CRYPTO`、`MEDICAL_LICENSE`、`URL` 中的任意值） |
| Topic             | `Topic`           | `restricted_topics`、`allowed_topics`                                                                                                                          |
| 提示词注入          | `PromptInjection` | 无                                                                                                                                                             |
| LLM judge         | `LLMJudge`        | `name`、`instructions`、`model`                                                                                                                                |
| 自定义分类器         | `CustomGuardrail` | `model_name`、`threshold`                                                                                                                                      |

### 从 guards 升级

较早的 SDK 版本把规则称为 *guards*，并在护栏服务器上运行 PII、Topic 和提示词注入，使用你设置的阈值。现在 Opik 自行检查这些内容并设定阈值，因此为旧 API 编写的代码需要做以下修改：

| 之前                                                                  | 现在                                                          |
| --------------------------------------------------------------------- | ------------------------------------------------------------- |
| `Guardrail(guards=[...])`                                             | `Guardrail(rules=[...])`                                      |
| `from opik.guardrails.guards import ...`                              | `from opik.guardrails import ...`，或 `opik.guardrails.rules` |
| `PII(blocked_entities=[...], threshold=..., language=...)`            | `PII(entities=[...])`                                         |
| `Topic(restricted_topics=[...], allowed_topics=[...], threshold=...)` | `Topic(restricted_topics=[...], allowed_topics=[...])`        |
| `PromptInjection(threshold=...)`                                      | `PromptInjection()`                                           |

`LLMJudge` 和 `CustomGuardrail` 接受的参数与之前相同。`Guardrail.from_stored_policies(names=[...])` 没有变化。

## 手动护栏

对于不属于五种规则类型中任何一种的检查——一次性的启发式判断，或者确实只是代码的业务规则——你可以自行运行它，并把结果直接记录到 Opik。不涉及任何规则类，也不涉及护栏服务器。

> **提示**
>
> 这与[自定义模型](custom-guardrails.md)不同，后者由 Opik 为你微调并提供服务。
> 一次性启发式判断用手动护栏；当同一检查需要在高并发下快速、稳定地运行时，再微调模型。

### 示例：拦截竞品提及

```python wordWrap
import opik
import opik.opik_context
import traceback

# Brand mention detection
competitor_brands = [
    "OpenAI",
    "Anthropic",
    "Google AI",
    "Microsoft Copilot",
    "Amazon Bedrock",
    "Hugging Face",
    "Mistral AI",
    "Meta AI",
]

opik_client = opik.Opik()


def check_competitor_mentions(generation: str, trace_id: str) -> str:
    # Start the guardrail span first so the duration is accurately captured
    guardrail_span = opik_client.span(name="Guardrail", input={"generation": generation}, type="guardrail", trace_id=trace_id)

    # Manual guardrail logic - detect competitor brand mentions
    found_brands = []
    for brand in competitor_brands:
        if brand.lower() in generation.lower():
            found_brands.append(brand)

    # The key `guardrail_result` is required by Opik guardrails and must be either "passed" or "failed"
    if found_brands:
        guardrail_result = "failed"
        output = {"guardrail_result": guardrail_result, "found_brands": found_brands}
    else:
        guardrail_result = "passed"
        output = {"guardrail_result": guardrail_result}

    # Log the spans
    guardrail_span.end(output=output)

    # Upload the guardrail data for project-level metrics
    guardrail_data = {
        "project_name": opik_client._project_name,
        "entity_id": trace_id,
        "secondary_id": guardrail_span.id,
        "name": "TOPIC", # Supports either "TOPIC" or "PII"
        "result": guardrail_result,
        "config": {"blocked_brands": competitor_brands},
        "details": output,
    }
    try:
        opik_client.rest_client.guardrails.create_guardrails(guardrails=[guardrail_data])
    except Exception as e:
        traceback.print_exc()

    return generation


@opik.track
def main():
    good_generation = "You should use our AI platform for your machine learning projects!"
    check_competitor_mentions(good_generation, opik.opik_context.get_current_trace_data().id)

    bad_generation = "You might want to try OpenAI or Google AI for your project instead."
    check_competitor_mentions(bad_generation, opik.opik_context.get_current_trace_data().id)


if __name__ == "__main__":
    main()
```

与内置规则一样，护栏 Span 会与你的 Trace 一同出现，展示检测到了什么以及检查是通过还是失败。

![](../../_assets/images/d99737720f54-27429aebcb919c18086a3dadf9f3662e6b7c0bc7958d589c58841c14afa7a119.webp)

## 下一步

[策略](policies.md)

把这些规则组合成你的应用引用的具名策略。

[自定义模型](custom-guardrails.md)

为内置规则类型都覆盖不到的检查微调一个模型。