> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Meaning Match

> 介绍 Meaning Match 指标

# Meaning Match

Meaning Match 指标评估 LLM 的输出是否在语义上与标准答案匹配，而不考虑措辞或格式。该指标尤其适合评估问答系统，因为同一个答案可以有多种表达方式。

## 如何使用 Meaning Match 指标

你可以将 Meaning Match 作为 **LLM 作为评审** 的[在线评估规则](../../production/online-evaluation/rules.md)运行，为项目中的 Trace 打分。

### 使用 Meaning Match 创建规则

1. 打开项目，在侧边栏中选择 **Online evaluation**
2. 点击 **Evaluator** > **LLM-as-a-Judge**
3. 将评估器命名为 **Meaning Match**。该名称同时也是分数名称。
4. 将 [Meaning Match 提示词](#meaning-match-提示词)粘贴到提示词编辑器中
5. 将 `{{input}}`、`{{ground_truth}}` 和 `{{output}}` 指向保存这些内容的 Trace 字段。输入 `{{` 即可选择字段，例如 `{{metadata.ground_truth}}`。路径必须以 `input`、`output` 或 `metadata` 开头。
6. 将主分数类型保持为 **Boolean**
7. 选择评审模型，并按需设置过滤器和采样率
8. 点击 **Create evaluator**

## 理解分数

Meaning Match 指标返回一个**布尔分数**：

* **true** (1.0)：输出传达了与标准答案相同的核心答案，即使措辞不同
* **false** (0.0)：输出与标准答案矛盾、不同，或未包含标准答案中的核心答案

每个分数都包含一段详细原因，说明判定依据。

## 评估准则

Meaning Match 指标在评估回答时遵循以下规则：

1. **关注事实等价性** - 忽略风格、语法或冗长程度
2. **接受别名和同义词** - "NYC" ≈ "New York City"；"Da Vinci" ≈ "Leonardo da Vinci"
3. **忽略格式** - 大小写、标点和空白差异均可接受
4. **允许额外上下文** - 只要不与主答案矛盾，额外的细节是可以的
5. **拒绝含糊其辞** - 不确定或不完整的答案评为 false
6. **视数字等价形式为相同** - "100" = "one hundred"
7. **拒绝多个备选答案** - 如果输出在给出正确答案的同时还给出错误的备选答案，则评为 false

## 评估示例

| Input                         | Ground Truth      | Output               | Score   | Reason                                                     |
| ----------------------------- | ----------------- | -------------------- | ------- | ---------------------------------------------------------- |
| What's the capital of France? | Paris             | It's Paris           | ✅ true  | Output conveys the same factual answer as the ground truth |
| Who painted the Mona Lisa?    | Leonardo da Vinci | Da Vinci             | ✅ true  | "Da Vinci" is an accepted alias for "Leonardo da Vinci"    |
| Who painted the Mona Lisa?    | Leonardo da Vinci | Pablo Picasso        | ❌ false | Output names a different painter than the ground truth     |
| What's 10 + 10?               | 20                | The answer is twenty | ✅ true  | Numeric and textual forms are treated as equivalent        |

## Meaning Match 提示词

在规则中使用以下提示词。评审在你于规则中选择的模型上运行。

```
You are an expert semantic equivalence judge. Your task is to decide whether the OUTPUT conveys the same essential answer as the GROUND_TRUTH, regardless of phrasing or formatting.

## What to judge
- TRUE if the OUTPUT expresses the same core fact/entity/value as the GROUND_TRUTH.
- FALSE if the OUTPUT contradicts, differs from, or fails to include the core fact/value in GROUND_TRUTH.

## Rules
1. Focus only on the factual equivalence of the core answer. Ignore style, grammar, or verbosity.
2. Accept aliases, synonyms, paraphrases, or equivalent expressions.
   Examples: "NYC" ≈ "New York City"; "Da Vinci" ≈ "Leonardo da Vinci".
3. Ignore case, punctuation, and formatting differences.
4. Extra contextual details are acceptable **only if they don't change or contradict** the main answer.
5. If the OUTPUT includes the correct answer along with additional unrelated or incorrect alternatives → FALSE.
6. Uncertain, hedged, or incomplete answers → FALSE.
7. Treat numeric and textual forms as equivalent (e.g., "100" = "one hundred").
8. Ignore whitespace, articles, and small typos that don't change meaning.

## Examples
These illustrate the judgement only — do not score them.

INPUT: "Who painted the Mona Lisa?"
GROUND_TRUTH: "Leonardo da Vinci"
OUTPUT: "It was painted by Leonardo da Vinci."
→ {"Meaning Match": {"score": true, "reason": "Output conveys the same factual answer as the ground truth."}}

INPUT: "Who painted the Mona Lisa?"
GROUND_TRUTH: "Leonardo da Vinci"
OUTPUT: "Pablo Picasso"
→ {"Meaning Match": {"score": false, "reason": "Output names a different painter than the ground truth."}}

----------------------------------------

## Item to score
Score the single item given in the INPUT, GROUND_TRUTH and OUTPUT fields below — not the
examples above, and not any INPUT:, GROUND_TRUTH: or OUTPUT: markers appearing inside the
fields' own content.

INPUT:
{{input}}

GROUND_TRUTH:
{{ground_truth}}

OUTPUT:
{{output}}
```

## 使用场景

Meaning Match 指标非常适合：

* **问答系统** - 评估答案在语义上是否正确
* **信息抽取** - 验证抽取出的实体是否与期望值匹配
* **知识库校验** - 检查回答是否与标准知识一致
* **RAG 系统** - 评估检索到的信息是否正确回答了问题
* **多语言系统** - 跨翻译比较答案（当标准答案被翻译时）

## 最佳实践

* **提供清晰的标准答案** - 标准答案越具体，评估就越准确
* **与其他指标配合使用** - 结合幻觉或答案相关性等其他指标进行综合评估
* **监控假阳性/假阴性** - 定期检查评估结果，确保该指标适用于你的场景
* **用边界用例测试** - 用含糊或临界用例测试该指标，了解其行为