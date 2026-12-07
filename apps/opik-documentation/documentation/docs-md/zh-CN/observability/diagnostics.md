> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 诊断

当智能体处理真实流量后，靠浏览 Trace 寻找重复故障已无法扩展。诊断会按需或每天扫描项目的 Trace，把重复的失败归并为单个问题，并给出根因、建议修复方案以及用于佐证的 Trace，让你在用户报告之前就发现问题。

![诊断页面显示已检测到的问题及其摘要和 Ollie 修复](../../_assets/images/de38a0dd69a6-0ab3b090287037bbbe4d55f059f095b0c82d92113530864ec96c00c010ef159c.webp)

## 工作原理

诊断由 Ollie 驱动，因此不依赖固定规则或阈值。它像你一样读取完整
Trace，寻找工具调用循环、格式错误的 API 调用、幻觉输出或延迟回归等模式。

* **按需扫描：** 随时点击 **Run diagnostic** 分析最近 24 小时内记录的
  Trace。
* **每日扫描：** 启用自动每日诊断后，Opik 每天扫描前一天的 Trace
  （UTC 零点到零点），默认在 UTC 00:05。没有新 Trace 的日期会被
  跳过。
* **每次扫描一个窗口：** 每次扫描只覆盖自己的窗口。扫描不会从
  上一次继续，每日扫描关闭期间错过的日期之后也不会补扫。
* **问题去重：** 跨 Trace 的相同失败会归并为单个问题，而不是
  逐条报告，因此出现在 40 条 Trace 中的 bug 仍只需修复一次。当
  后续扫描再次发现已知问题时，它会把新的出现次数加入该问题，而不是
  新开一个问题。

> **注意**
>
> 诊断需要为你的工作区启用 Ollie AI 助手。扫描消耗你
> 组织的 Ollie 额度，该额度与 Ollie 的其他功能共享。参见
> [成本与额度](#成本与额度)。

## 启用诊断

首次打开项目的 **Diagnostics** 页面时，点击 **Run your first diagnostic** 以
扫描最近 24 小时。这会执行一次扫描：它不会开启每日扫描。

在 Opik Cloud 上，部分项目会自动获得首次扫描：页面随后会告诉你，
当项目在最近 7 天内记录了 100 条 Trace 后，首次诊断将免费运行。
首次扫描覆盖这 7 天，且不消耗你的额度。

要每天扫描项目，请打开 **Run diagnostic** 旁的 **Settings** 并开启
**Automatic daily diagnostics**（参见 [设置](#设置)）。

## 审查问题

列表中的每个问题都会显示其严重程度（`critical`、`high`、`medium` 或 `low`）、出现次数
以及最后发现时间，因此你可以在打开任何单个问题之前进行排序和优先级判断。

打开问题会显示：

* **First seen / last seen** 和 **occurrences**（总数及最近一次扫描中的数量）
* **Users impacted**
* **Summary：** Ollie 的发现，用平实语言描述
* **Ollie fix：** 可能的根因和建议修复，并带有 **Continue with Ollie** 按钮，
  可将任务交给 Ollie 聊天侧边栏以深入排查或直接应用代码修复
* **Occurrence over time：** 自首次检测以来问题触发频率的图表
* **Affected traces sample：** 展示该问题的若干 Trace，可直接链接到
  Trace 视图

![诊断问题的发生趋势图表和受影响 Trace 样本](../../_assets/images/e16eddd3ca07-7d5ecca745362b8252a8a2fba30e146fb73a757fa84b0c1a2b23dc342a6ecae7.webp)

## 关闭问题

在问题上点击 **Close issue** 并选择关闭原因：

* **Resolved：** 你修复了它。后续扫描会继续把新的出现次数加入该问题，但它
  保持关闭。如果它持续增长，说明修复未生效，你可以重新打开它。
* **Not useful：** 该发现是错误的，或描述的是你有意为之的行为。你可以添加原因。后续
  扫描会读取你的 Not useful 问题及其原因，并尽量避免再次提出相同或
  相似的发现。这会降低重复的概率，但不会完全排除。

![关闭问题对话框，已选择 Not useful 并填写原因](../../_assets/images/4c1c86e7f4c0-diagnostics-close-issue.png)

仅对完全不想看到的发现使用 **Not useful**。尚未修复的真实 bug
应保持打开：把它作为 Not useful 关闭会让后续扫描在整个项目范围内跳过这类问题。

已关闭的问题会移到 **Closed issues** 页面，该页面为每种选择提供一个标签页。点击 **Reopen**
可将问题移回未关闭列表。重新打开的问题不再计为 Not useful。

![已关闭问题页面，显示一个 Not useful 问题及其关闭者和原因](../../_assets/images/fdfd50326690-diagnostics-closed-issues.png)

## 项目指引

诊断只能看到你的 Trace，因此它不知道你的智能体用途，也不知道哪些行为是你
有意选择的。项目指引是一条告知它的说明。用它来描述：

* 智能体做什么、谁在使用它
* 看起来错误但有意为之的行为
* 你已在别处跟踪的已知问题
* 你希望它跳过的领域，或你唯一关心的领域

要编辑它，打开 **Run diagnostic** 旁的 **Settings** 并选择 **Edit project guidance**。点击
**Save and run diagnostic** 保存并立即开始扫描，或打开该按钮的菜单
并选择 **Save guidance** 将其保存用于下次扫描。保存指引不消耗额度；扫描才消耗。

![诊断指引面板，包含项目描述](../../_assets/images/47f4898b215d-diagnostics-guidance.png)

指引由项目上的所有人共享，后续每次扫描（每日或按需）都会使用它。如果
它在最近一次扫描后发生变化，页面会显示 **Guidance changed since the last diagnostic run and
results might be outdated**，直到下次扫描。

指引只影响后续扫描提出的内容，不会改动已经打开的问题。对于已在列表中的
误报，将其关闭为 **Not useful**；如果它是一整类发现，也在指引中加以描述。

> **提示**
>
> 把指引写成指令。「来自 planner 模型的上游 503 错误属于已知事故。不要报告它们。」
> 比「503 错误是预期行为」更可靠，后者仍可能被扫描报告。检查下次扫描的结果以确认指引生效。

## 设置

打开 **Run diagnostic** 旁的 **Settings** 可以：

* 开启或关闭 **Automatic daily diagnostics**。这不影响按需扫描：即使每日扫描关闭，你仍可
  点击 **Run diagnostic**。
* 编辑[项目指引](#项目指引)。
* 打开 **Manage billing** 查看你的 Ollie 额度。

![诊断设置菜单，包含每日扫描开关、Edit project guidance 和 Manage billing](../../_assets/images/8268ce7a2e59-diagnostics-settings.png)

## 成本与额度

用 **Run diagnostic** 启动的扫描和每日扫描都会消耗 Ollie 额度，因此开启了
自动每日诊断的项目在记录 Trace 的每一天都会消耗额度。自动首次
扫描免费。对于无需监控的项目（如演示
或测试项目），关闭每日扫描，在想扫描时按需运行即可。

如果你的组织用完了 Ollie 额度，扫描不会运行，页面会显示
**Out of Ollie credits**。该项目的自动每日诊断会被关闭，因此在额度补充后
需重新开启。已发现的问题仍可查看。

## 自托管部署

在自托管 Opik 上，启用 Ollie 后诊断即可用。要在保留 Ollie 聊天的同时
为整个安装关闭诊断，请在 `opik-backend` 上设置 `TOGGLE_AGENT_INSIGHTS_ENABLED=false`。
这会停止每日扫描并隐藏 Diagnostics 页面。要在不同时间运行每日扫描，请将
`AGENT_INSIGHTS_REPORT_SCHEDULE` 设置为 Quartz cron 表达式（默认
`0 5 0 * * ?`，即 UTC 00:05）。

项目指引和将问题关闭为 **Not useful** 默认关闭。要启用它们，请在
`opik-backend` 上设置 `TOGGLE_AGENT_INSIGHTS_GUIDANCE_ENABLED=true` 并重启。在关闭期间，扫描
不带指引运行，指引控件和 Not useful 选项会被隐藏。

## 后续步骤

* [Ollie 概述](../ollie.md)：Ollie 能做什么以及如何配置
* [使用 Ollie 调试智能体](debug_agents.md)：把单个失败 Trace 从根
  因带到经验证的修复
* [MCP 服务器](../prompt_engineering/mcp-server.md)：让你的 AI 编码助手完整了解应用，
  从而能接手检测到的问题、在编辑器中修复，并用测试套件验证
* [告警](../production/alerts/alerts.md)：针对特定事件通过 Slack、PagerDuty 或自定义
  webhook 获取通知