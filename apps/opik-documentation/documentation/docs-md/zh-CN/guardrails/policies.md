> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 策略

**策略**是存放在 Opik 工作区中的一组具名规则，包含一条或多条规则。你的应用通过名称引用该策略，而无需自行逐项列出检查内容。

这样就把工作清晰地分成两部分。策略在 **Opik UI** 中创建和编辑，而 SDK 的职责是获取策略并执行检查。改动护栏所执行的内容 —— 增加一类个人数据、或限制另一个主题 —— 只需由团队成员在 UI 中完成，无需改动代码，也无需重新部署。

我们推荐以此方式运行护栏。它让团队中的每个人都能看到这些检查，让你能针对在生产中看到的情况及时收紧检查而无需等待发版，并在所有引用该策略的应用上一致地施加同样的保护。

![](../../_assets/images/ec45783bd81a-21f9ed08c3b790a067ab566f8daf222b3990354e15b7ab9499e4bcc6fd2a3265.webp)

## 创建策略

在侧边栏中打开 **Guardrails**，然后选择 **Create policy**。

一条策略包含名称、可选的描述、执行范围，以及它所运行的规则。

### 命名

名称就是你的应用传给 SDK 的值，因此请选择在代码中读起来自然的名称 —— `no-contact-information`、`support-tone`。名称在同一工作区内唯一。

> **警告**
>
> 应用通过名称引用策略。重命名一个已在使用的策略，会让所有仍在请求旧名称的应用失效，因此请把名称视为公共接口的一部分。

### 选择执行范围

* **On request**（按请求）—— 该策略仅应用于点名它的应用。这是默认值。
* **Global**（全局）—— 该策略应用于工作区中的所有应用，无论其是否点名该策略。用于你希望在所有地方强制执行的基线保护，例如阻止个人数据。

### 启用要运行的规则

打开你需要的检查并为每项进行配置。一条策略对每种类型最多持有一条规则，因此策略是一组互不相同的检查，而不是可以重复的列表。

![](../../_assets/images/80cd18206dce-be015366e7565053895392728bae4cfd9d10630cb85f7dad7be6f4c8afdc0da9.webp)

一条策略可以持有 **PII**、**Topic** 和 **Prompt injection** 规则。PII 要求指定要阻止哪些类别的个人数据，Topic 接收允许和受限主题的列表，而 prompt injection 无需配置。

规则类型的完整说明见 [Rules](guardrails.md) 页面。**LLM judge** 和 **custom classifier** 规则不存放在策略中：[在代码中定义它们](guardrails.md#在代码中定义规则)。

> **提示**
>
> 与其把所有检查都放进一条大策略，不如按它们防范的对象拆分。一个护栏可以同时由多条策略构建，而小策略在不同应用之间复用起来要容易得多。

## 在应用中使用策略

使用 `Guardrail.from_stored_policies` 由已存储的策略构建护栏，然后像使用在代码中定义的护栏那样调用 `validate`：

```python wordWrap
from opik.guardrails import Guardrail
from opik import exceptions

guardrail = Guardrail.from_stored_policies(names=["no-contact-information"])

try:
    guardrail.validate("Call me at 555-0123")
except exceptions.GuardrailValidationFailed as e:
    print("Guardrail failed:", e)
```

传入多个名称即可组合策略。它们的规则会作为一组一起检查，只要有任意一条规则失败，护栏就失败：

```python wordWrap
guardrail = Guardrail.from_stored_policies(
    names=["no-contact-information", "support-tone"],
)
```

**Global** 策略会被自动包含，因此工作区范围内的规则即使对没有点名任何策略的应用也会生效：

```python wordWrap
# Runs every global policy in the workspace
guardrail = Guardrail.from_stored_policies()
```

关于此调用，有几点值得了解：

* 策略在构建护栏时**读取一次**。请在启动时构建，而不是在每个请求中构建；要采用 UI 中的改动，请重启（或重新构建护栏）。
* 你传入的每个名称都必须存在。不存在的名称会报错，而不是让某项检查悄悄不运行。

## 管理策略

**Guardrails** 页面列出工作区中的每条策略，以及它所持有的规则、执行范围、创建者以及最后修改时间。选中某一行会打开该策略进行编辑，行菜单提供 **Duplicate** —— 无需重新输入规则即可快速构建一个变体。

保存的改动会在引用该策略的每个应用下次构建护栏时生效。

## 下一步

[Rules](guardrails.md)

五种规则类型各自检查什么，以及如何配置。

[Custom models](custom-guardrails.md)

为内置规则未覆盖的检查微调一个模型。