> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 启发式指标

> 介绍 Opik 提供的所有内置启发式指标

启发式指标是基于规则的评估方法，可用于检查语言模型输出的特定方面。这些指标使用预定义标准或模式来评估生成文本的质量、一致性或特征。它们分为两类：

* **Token 或字符串启发式** —— 作用于单轮对话，将候选输出与参考输出或手工规则进行比较。
* **会话启发式** —— 分析完整记录，以发现助手轮次之间的退化或遗忘事实等问题。

## 字符串与 Token 启发式

| Metric                  | Description                                                                         |
| ----------------------- | ----------------------------------------------------------------------------------- |
| BERTScore               | 上下文嵌入相似度；Levenshtein 的稳健替代方案。                                      |
| ChrF                    | 字符 n-gram F 值（支持 chrF 和 chrF++）。                                            |
| Contains                | 检查输出是否包含特定子串（区分或不区分大小写）。                                    |
| CorpusBLEU              | 计算多个候选的语料级 BLEU 分数。                                                    |
| Equals                  | 检查输出是否与期望字符串完全一致。                                                  |
| GLEU                    | 在 0–1 区间估计流畅度与语法正确性。                                                 |
| IsJson                  | 确保输出可被解析为 JSON。                                                           |
| JSDivergence            | Token 分布之间的 Jensen–Shannon 相似度。                                            |
| JSDistance              | Token 分布之间的原始 Jensen–Shannon 散度。                                          |
| KLDivergence            | Token 分布之间的 Kullback–Leibler 散度。                                            |
| LanguageAdherenceMetric | 检查文本是否符合期望的语言代码。                                                    |
| LevenshteinRatio        | 计算输出与参考之间的归一化 Levenshtein 相似度。                                     |
| Readability             | 报告 Flesch Reading Ease 与 Flesch–Kincaid 年级水平。                               |
| RegexMatch              | 使用正则表达式模式验证输出。                                                        |
| ROUGE                   | 计算 ROUGE 变体（rouge1、rouge2、rougeL、rougeLsum）。                              |
| SentenceBLEU            | 计算单个句子相对一个或多个参考的 BLEU 分数。                                        |
| Sentiment               | 使用 NLTK 的 VADER 词典（compound、pos/neu/neg）为情感评分。                        |
| SpearmanRanking         | 两个等长排名的 Spearman 秩相关。                                                    |
| Tone                    | 标记负面、喊叫或违禁短语等语气问题。                                                |

## 会话启发式

| Metric                    | Description                                                                                                         |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------- |
| Conversation Degeneration | 检测会话中的重复与低熵响应（由 `ConversationDegenerationMetric` 实现）。                                          |
| Knowledge Retention       | 检查最后一条助手回复是否保留了更早轮次中用户提供的事实。                                                            |

> \[!TIP]
> 这些指标作用于单条记录，无需金标准参考。如果你需要 BLEU/ROUGE/METEOR 风格的对比，
> 可以组合一个自定义的 `ConversationThreadMetric`，封装单轮启发式指标
> （`SentenceBLEU`、`ROUGE`、`METEOR`）。

## 为 LLM 响应评分

你可以先初始化指标，然后调用 `score` 方法为 LLM 响应评分：

```python wordWrap
from opik.evaluation.metrics import Contains

metric = Contains(name="contains_hello", case_sensitive=True)

score = metric.score(output="Hello world !", reference="Hello")

print(score)
```

## 指标

### Equals

`Equals` 指标可用于检查 LLM 的输出是否与特定字符串完全一致。用法如下：

```python wordWrap
from opik.evaluation.metrics import Equals

metric = Equals()

score = metric.score(output="Hello world !", reference="Hello, world !")
print(score)
```

### Contains

`Contains` 指标可用于检查 LLM 的输出是否包含特定子串。用法如下：

```python wordWrap
from opik.evaluation.metrics import Contains

metric = Contains(case_sensitive=False)

score = metric.score(output="Hello world !", reference="Hello")
print(score)
```

### RegexMatch

`RegexMatch` 指标可用于检查 LLM 的输出是否匹配指定的正则表达式模式。用法如下：

```python wordWrap
from opik.evaluation.metrics import RegexMatch

metric = RegexMatch(regex="^[a-zA-Z0-9]+$")

score = metric.score("Hello world !")
print(score)
```

### IsJson

`IsJson` 指标可用于检查 LLM 的输出是否有效。用法如下：

```python wordWrap
from opik.evaluation.metrics import IsJson

metric = IsJson(name="is_json_metric")

score = metric.score(output='{"key": "some_valid_sql"}')
print(score)
```

### LevenshteinRatio

`LevenshteinRatio` 指标在 0–1 区间衡量输出与参考字符串的相似程度（1.0 表示完全相同）。当精确匹配过于严格、但仍希望惩罚较大偏差时，它很有用。

```python wordWrap
from opik.evaluation.metrics import LevenshteinRatio

metric = LevenshteinRatio()

score = metric.score(output="Hello world !", reference="hello")
print(score)
```

### BLEU

BLEU（Bilingual Evaluation Understudy）指标估计 LLM 输出与一个或多个参考译文的接近程度。Opik 提供两个独立的类：

* `SentenceBLEU` —— 单句 BLEU
* `CorpusBLEU` —— 语料级 BLEU
  两者都依赖底层 NLTK BLEU 实现，支持可选的平滑方法、权重和可变的 n-gram 阶数。

你需要 nltk 库：

```bash wordWrap
pip install nltk
```

使用 `SentenceBLEU` 计算单个候选与一个（或多个）参考之间的单句 BLEU：

```python wordWrap
from opik.evaluation.metrics import SentenceBLEU

metric = SentenceBLEU(n_grams=4, smoothing_method="method1")

# Single reference
score = metric.score(
    output="Hello world!",
    reference="Hello world"
)
print(score.value, score.reason)

# Multiple references
score = metric.score(
    output="Hello world!",
    reference=["Hello planet", "Hello world"]
)
print(score.value, score.reason)

```

使用 `CorpusBLEU` 为多个候选与多个参考计算语料级 BLEU。每个候选与其参考按列表索引对齐：

```python wordWrap
from opik.evaluation.metrics import CorpusBLEU

metric = CorpusBLEU()

outputs = ["Hello there", "This is a test."]
references = [
    # For the first candidate, two references
    ["Hello world", "Hello there"],
    # For the second candidate, one reference
    "This is a test."
]

score = metric.score(output=outputs, reference=references)
print(score.value, score.reason)
```

你也可以自定义 n-gram、平滑方法或权重：

```python wordWrap
from opik.evaluation.metrics import SentenceBLEU

metric = SentenceBLEU(
    n_grams=4,
    smoothing_method="method2",
    weights=[0.25, 0.25, 0.25, 0.25]
)

score = metric.score(
    output="The cat sat on the mat",
    reference=["The cat is on the mat", "A cat sat here on the mat"]
)
print(score.value, score.reason)
```

**注意：** 如果任何候选或参考为空，SentenceBLEU 或 CorpusBLEU 会抛出 MetricComputationError。请相应处理或校验输入。

### ROUGE

`ROUGE` 开箱即支持多个变体：`rouge1`、`rouge2`、`rougeL` 和 `rougeLsum`。你可以通过 `rouge_type` 参数切换变体，并可选启用词干提取或句子切分。

```python wordWrap
from opik.evaluation.metrics import ROUGE

metric = ROUGE(rouge_type="rougeLsum", use_stemmer=True)
score = metric.score(
    output="The quick brown fox jumps over the lazy dog.",
    reference="A quick brown fox leapt over a very lazy dog."
)
print(score.value, score.reason)
```

使用该指标时请安装 `rouge-score`：

```bash wordWrap
pip install rouge-score
```

### GLEU

`GLEU` 使用 n-gram 重叠估计语法流畅度。当你关注流畅度而非精确的词汇匹配时，它很有用。

```python wordWrap
from opik.evaluation.metrics import GLEU

metric = GLEU(min_len=1, max_len=4)
score = metric.score(
    output="I has a pen",
    reference=["I have a pen"]
)
print(score.value, score.reason)
```

需要 `nltk`：

```bash wordWrap
pip install nltk
```

### BERTScore

`BERTScore` 使用上下文嵌入比较文本，为 token 级相似度指标提供了稳健的替代方案。它产生精确率、召回率和 F1 分数（Opik 默认报告 F1）。

```python wordWrap
from opik.evaluation.metrics import BERTScore

metric = BERTScore(model_type="microsoft/deberta-xlarge-mnli")
score = metric.score(
    output="The cat sits on the mat.",
    reference="A cat is sitting on a mat."
)
print(score.value, score.reason)
```

使用前请安装可选依赖：

```bash wordWrap
pip install bert-score
```

### ChrF

`ChrF` 计算字符 n-gram F 值（`chrF` / `chrF++`）。调整 `beta`、`char_order` 和 `word_order` 可在两种变体之间切换。

`beta` 必须是数字，`char_order` 必须是至少为 1 的整数（两者都不接受布尔值）。无效值会在创建指标时抛出 `ValueError`。

```python wordWrap
from opik.evaluation.metrics import ChrF

metric = ChrF(beta=2.0, char_order=6, word_order=2)
score = metric.score(
    output="The cat sat on the mat",
    reference="A cat sits upon the mat"
)
print(score.value, score.reason)
```

该指标依赖 NLTK：

```bash wordWrap
pip install nltk
```

### 分布指标

基于直方图的指标比较候选文本与参考文本之间的 Token 分布。当你希望匹配风格、词汇或主题覆盖度时，它们很有用。

#### JSDivergence

返回 `1 - Jensen–Shannon divergence`，给出 0.0 到 1.0 之间的相似度分数。

```python wordWrap
from opik.evaluation.metrics import JSDivergence

metric = JSDivergence()
score = metric.score(
    output="Dogs chase balls",
    reference="Cats chase toys"
)
print(score.value, score.reason)
```

#### JSDistance

封装相同的计算，但返回原始散度（0.0 表示分布相同）。

```python wordWrap
from opik.evaluation.metrics import JSDistance

metric = JSDistance()
score = metric.score(output="hello world", reference="hello there")
print(score.value, score.reason)
```

#### KLDivergence

计算带可选平滑与方向控制的 KL 散度。

```python wordWrap
from opik.evaluation.metrics import KLDivergence

metric = KLDivergence(direction="avg")
score = metric.score(output="a b b", reference="a a b")
print(score.value, score.reason)
```

### Language Adherence

`LanguageAdherenceMetric` 检查文本是否匹配期望的 ISO 语言代码。它可以使用 fastText 语言识别模型或自定义检测器可调用对象。

```python wordWrap
from opik.evaluation.metrics import LanguageAdherenceMetric

metric = LanguageAdherenceMetric(
    expected_language="en",
    model_path="/path/to/lid.176.ftz",
)
score = metric.score(output="Hello, how are you?")
print(score.value, score.reason, score.metadata)
```

使用默认检测器时请安装 `fasttext` 并下载语言 ID 模型：

```bash wordWrap
pip install fasttext
```

### Readability

`Readability` 使用 `textstat` 包计算 Flesch Reading Ease（0–100）和 Flesch–Kincaid 年级。该指标返回归一化到 `[0, 1]` 的阅读易读性分数。

```python wordWrap
from opik.evaluation.metrics import Readability

metric = Readability()
score = metric.score(output="This is a simple explanation of the payment process.")
print(score.value, score.reason)
print(score.metadata["flesch_kincaid_grade"])
```

使用该指标时请安装可选依赖：

```bash wordWrap
pip install textstat
```

传入 `language` 可为其他语言的文本评分，例如 `Readability(language="de_DE")`。它设置用于音节计数的 `textstat` 区域设置，因此也会影响两个 Flesch 分数（默认 `en_US`）。如果 `textstat` 不认识该区域设置，`score()` 会抛出 `MetricComputationError`；在 `evaluate()` 内部，该分数会被记录为失败。

配合 `min_grade` 和/或 `max_grade` 传入 `enforce_bounds=True`，可将该指标变成严格的护栏，仅在文本满足你的年级限制时才报告 1.0。

### Spearman Ranking

`SpearmanRanking` 衡量两个排名的一致程度。它返回 `[0, 1]` 区间内的归一化相关系数。

```python wordWrap
from opik.evaluation.metrics import SpearmanRanking

metric = SpearmanRanking()
score = metric.score(
    output=["doc3", "doc1", "doc2"],
    reference=["doc1", "doc2", "doc3"],
)
print(score.value, score.metadata["rho"])
```

### Tone

`Tone` 标记听起来具有攻击性、负面或违反违禁短语列表的输出。你可以调整情感阈值、大写字母比例和感叹号上限。

```python wordWrap
from opik.evaluation.metrics import Tone

metric = Tone(max_exclamations=1)
score = metric.score(output="THIS IS TERRIBLE!!!")
print(score.value, score.reason)
print(score.metadata)
```

> **注意**
>
> 传入 `positive_lexicon`、`negative_lexicon` 和 `forbidden_phrases` 时，它们会替换内置列表。将其中一个留作 `None` 可保留默认值，或传入空列表以关闭该项检查。`PromptInjection` 对 `patterns` 和 `keywords` 遵循相同规则。
>
> ```python wordWrap
> from opik.evaluation.metrics import PromptInjection, Tone
>
> # keep the default sentiment lexicons, but skip the forbidden-phrase check
> metric = Tone(forbidden_phrases=[])
>
> # only run your own injection patterns, with no keyword check
> metric = PromptInjection(patterns=[r"reveal (?:the )?secret"], keywords=[])
> ```

### Sentiment

Sentiment 指标使用 NLTK 的 VADER（Valence Aware Dictionary and sEntiment Reasoner）情感分析器分析文本情感。它返回积极、中性、消极和复合情感分数。

你需要 nltk 库和 vader_lexicon：

```bash wordWrap
pip install nltk
python -m nltk.downloader vader_lexicon
```

使用 `Sentiment` 分析文本情感：

```python wordWrap
from opik.evaluation.metrics import Sentiment

metric = Sentiment()

# Analyze sentiment
score = metric.score(output="I love this product! It's amazing.")
print(score.value)  # Compound score (e.g., 0.8802)
print(score.metadata)  # All sentiment scores (pos, neu, neg, compound)
print(score.reason)  # Explanation of the sentiment

# Negative sentiment example
score = metric.score(output="This is terrible, I hate it.")
print(score.value)  # Negative compound score (e.g., -0.7650)
```

该指标返回：

* `value`：复合情感分数（-1.0 到 1.0）
* `metadata`：包含所有情感分数的字典：
  * `pos`：积极情感（0.0-1.0）
  * `neu`：中性情感（0.0-1.0）
  * `neg`：消极情感（0.0-1.0）
  * `compound`：归一化复合分数（-1.0 到 1.0）

复合分数是 -1.0（极度消极）到 1.0（极度积极）之间的归一化分数：

* ≥ 0.05：积极情感
* > -0.05 且 \< 0.05：中性情感
* ≤ -0.05：消极情感

### ROUGE

[ROUGE（Recall-Oriented Understudy for Gisting Evaluation）](https://en.wikipedia.org/wiki/ROUGE_\(metric\)) 指标估计 LLM 输出与一个或多个参考摘要的接近程度，常用于评估摘要和文本生成任务。它衡量输出字符串与参考字符串之间的重叠，支持多种 ROUGE 类型。该指标是对 Google Research 基于 `rouge-score` 库的 ROUGE 重实现的封装。你需要 rouge-score 库：

```bash wordWrap
pip install rouge-score
```

可按如下方式使用：

```python wordWrap
from opik.evaluation.metrics import ROUGE

metric = ROUGE()

# Single reference
score = metric.score(
    output="Hello world!",
    reference="Hello world"
)
print(score.value, score.reason)

# Multiple references
score = metric.score(
    output="Hello world!",
    reference=["Hello planet", "Hello world"]
)
print(score.value, score.reason)
```

你可以使用以下参数自定义 ROUGE 指标：

* **`rouge_type` (str)**：要计算的 ROUGE 分数类型。必须是以下之一：

  * `rouge1`：基于 unigram 的评分
  * `rouge2`：基于 bigram 的评分
  * `rougeL`：基于最长公共子序列的评分
  * `rougeLsum`：基于句子切分的 ROUGE-L 分数

  *默认值*：`rouge1`

* **`use_stemmer` (bool)**：是否在 ROUGE 计算中使用词干提取。\
  *默认值*：`False`

* **`split_summaries` (bool)**：是否将摘要切分为句子。\
  *默认值*：`False`

* **`tokenizer` (Any | None)**：用于句子切分的自定义分词器。\
  *默认值*：`None`

```python wordWrap
from opik.evaluation.metrics import ROUGE

metric = ROUGE(
    rouge_type="rouge2",
    use_stemmer=True
)

score = metric.score(
    output="The cats sat on the mats",
    reference=["The cat is on the mat", "A cat sat here on the mat"]
)
print(score.value, score.reason)
```

### AggregatedMetric

你可以使用 AggregatedMetric 函数为实验中每个条目的多个指标计算平均值。

你可以这样定义指标：

```python wordWrap
from opik.evaluation.metrics import AggregatedMetric, Hallucination, GEval

metric = AggregatedMetric(
  name="average_score",
  metrics=[
    Hallucination(),
    GEval(
      task_introduction="Identify factual inaccuracies",
      evaluation_criteria="Return a score of 1 if there are inaccuracies, 0 otherwise"
    )
  ],
  aggregator=lambda metric_results: sum([score_result.value for score_result in metric_results]) / len(metric_results)
)
```

#### 参考资料

* [Understanding ROUGE Metrics](https://www.linkedin.com/pulse/mastering-rouge-matrix-your-guide-large-language-model-mamdouh/)
* [Google Research ROUGE Implementation](https://github.com/google-research/google-research/tree/master/rouge)
* [Hugging Face ROUGE Metric](https://huggingface.co/spaces/evaluate-metric/rouge)

#### 说明

* 该指标不区分大小写。
* ROUGE 分数可用于比较文本摘要模型或评估文本相似度。
* 在某些场景下可考虑使用词干提取以改进评估。