> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 仪表盘结果

> 在 Opik 中分析优化试验、失败模式与改进情况。

每次优化运行结束后，访问 Opik 仪表盘以了解发生了什么变化，并决定是否发布新的提示词。

## 导航到你的运行

1. 打开 [https://www.comet.com/opik](https://www.comet.com/opik)。
2. 在左侧导航中，点击 **Development** 下的 **Optimization runs**。
3. 选择你关注的运行（按数据集 + 优化器分组）。详情视图会显示图表、试验、提示词以及逐样本的 Trace。

## 关键面板

### 优化进度图表

按时间顺序绘制每个试验的分数，并高亮当前最佳提示词。悬停可查看精确数值及百分比提升。

### 试验表格

列出每次试验、所用优化器、提示词 JSON 以及逐试验分数。点击试验行可展开数据集项及关联的 Trace。

### 示例与 Trace

展开试验后，你可以检查该试验期间运行的每个数据集项，以及对应的 Trace 树（工具调用、附件等）。

### 失败模式（仅反思型运行）

HRPO 运行会额外提供一个对相似失败进行聚类的面板。展开某个聚类可查看指标原因与示例 Trace。

### 数据集覆盖情况

确认每次试验采样了多少数据集行，以便判断统计显著性。

## 复用结果

虽然 UI 目前侧重于分析，但运行结束后你可以随时从 SDK 直接获取提示词和历史记录：

```python wordWrap
# result is the OptimizationResult returned by your optimizer call
optimized_prompt = result.prompt
history = result.history
```

使用 `optimized_prompt` 更新你的应用，使用 `history` 构建自定义报告，或为拉取请求附上证据。

## 后续步骤

* 将导出的提示词回填到你的应用。
* 为 PR 附上仪表盘或截图，让评审者了解改进情况。
* 使用 [Optimization Studio](../optimization_studio.md) 进行 UI 驱动的运行与比较。