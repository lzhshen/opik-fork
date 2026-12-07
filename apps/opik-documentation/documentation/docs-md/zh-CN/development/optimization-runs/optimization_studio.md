> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Optimization Studio

> 在 Opik UI 中运行提示词优化，支持数据集、指标与可视化进度跟踪。

Optimization Studio 帮助你在不写代码的情况下改进提示词。你提供提示词、定义什么算「好」，Opik 会测试各种变体，找出可以放心上线的更好版本。团队喜欢它，是因为它缩短了从想法到证据的循环：你看到的是分数和示例，而不只是直觉。如果你更偏好编程式工作流，请使用 [优化提示词](optimization/optimize_prompts.md) 指南。

## 启动一次优化

优化运行是改进提示词的一种结构化方式。Opik 会取用你当前的提示词，尝试微小的变体，并为每一个打分，让你凭证据而非猜测挑选表现最好的版本。

![Optimization Studio 表单，展示名称、提示词、算法、数据集与指标配置](../../../_assets/images/96db803437a9-b666e3db5befc979a9b65dceb03a8a23841fbe5feaa7efde005db5ab9e725f1b.webp)

## 配置运行

### 命名运行

为运行起一个描述性名称，方便日后查找。一个不错的模式是 `目标 + 数据集 + 日期`，例如「Support intent v1 - Jan 2026」。

### 配置提示词

选择用于生成响应的模型，然后设置消息角色（System、User 等）。如果你的数据集包含 `question` 或 `answer` 之类的字段，请用 `{{variable}}` 占位符插入它们，使每个示例都能正确流入提示词。请从你已在生产环境中使用的提示词开始，这样改进更易于对比。

### 选择算法

选择 Opik 应如何搜索更好的提示词。GEPA 适合单轮提示词与快速改进，而当你需要更深入地分析提示词为何失败时，HRPO 更合适。如果你是新手，先使用 GEPA 获得快速基线，如果需要更深入的洞察再切换到 HRPO。技术细节参见 [优化算法](algorithms/overview.md)。

### 选择数据集

选择已有数据集以提供示例。目标是多样化、贴近真实的用例，而不只是边缘情况，并让首次运行保持小规模以便快速迭代。如果你需要先创建或上传数据，参见 [管理数据集](../../evaluation/advanced/manage_datasets.md)。

### 定义指标

选择 Opik 为每个提示词打分的方式。如果输出应完全匹配，使用 Equals；如果你希望由模型评判质量，使用 G-Eval。使用 G-Eval 时，请确保评分提示词能够反映你的任务中「好」的含义。

* **Equals**：当你有唯一正确答案并需要严格匹配时使用。
* **G-Eval**：当答案可能多样、且希望由模型评分质量时使用。

## 监控进度

运行开始后，Optimization Studio 会显示目前的最佳分数，以及每轮试验的进度图。

![优化结果页面，展示进度图与最佳提示词指示](../../../_assets/images/16e825d5e382-df649ba9232bb8fbc7afbe36b5999fd024422ace9702e79691459960eb14130c.webp)

## 分析结果

Trials 标签页用于对比提示词变体与分数，点击某个试验即可查看被评估的各个试验条目。

![Trials 表格，展示每轮优化试验的提示词与分数](../../../_assets/images/8c1873f88008-4e3143185c29e65a63f870b23b602fb55c181cf71e444777ce42594c06cf4505.webp)

## 操作

你可以重新运行相同的设置、取消运行以更改输入，或选择多个运行来对比结果。

## 在 UI 之外复用结果

如果你希望日后用代码自动化优化，请参考 [优化提示词](optimization/optimize_prompts.md)，并使用本次运行中相同的数据集与指标。

## 后续步骤

如需进一步了解试验与 Trace 的细节，请访问 [Dashboard 结果](optimization/dashboard_results.md)。如果你想自动化此工作流，请使用 [优化提示词](optimization/optimize_prompts.md)。若要调整策略，请探索 [优化算法](algorithms/overview.md)。