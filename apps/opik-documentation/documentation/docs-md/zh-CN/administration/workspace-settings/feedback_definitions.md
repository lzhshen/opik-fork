> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 反馈定义

> 为评估 LLM 输出配置自定义反馈类型

反馈定义允许你创建自定义标签，以系统化地收集和分析针对 LLM 输出的结构化反馈。

## 使用反馈定义

创建后，反馈定义会出现在两个位置：

1. **Trace 与线程侧边栏**——在查看单个条目时添加分数。
2. **标注队列**——创建队列时，选择标注者可以看到哪些定义。

![标注队列反馈选择](../../../_assets/images/3c738379dcaa-3ef5c788ee095080642b262c16eb046a65ac4851bd1d398d8fa78896d68ae8bb.webp)

> **提示**
>
> 你也可以使用 SDK 以编程方式记录反馈分数。详情见 [SDK 文档](../../reference/overview.md)。

## 创建反馈定义

![新建反馈定义弹窗](../../../_assets/images/42200123ace0-2c79a89044197e3cb533a8a665c0b156ae2ea3698e34d18a09969020ce6abf3b.webp)

1. 点击 **Create new feedback definition**
2. 为反馈定义输入 **Name**
3. 选择 **Type**：Categorical 或 Numerical
4. 定义 **Values**（用于 Categorical）或 **Range**（用于 Numerical）

## 常见反馈类型

| Feedback Type    | Type        | Values                      |
| ---------------- | ----------- | --------------------------- |
| Thumbs Up / Down | Categorical | thumbs up, thumbs down      |
| Usefulness       | Categorical | Useful, Neutral, Not useful |
| Hallucination    | Categorical | Yes, No                     |
| Correct          | Categorical | Good, Bad                   |