> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 仪表盘

> 构建仪表盘，用于监控智能体的调用量、成本、延迟与质量，并对比实验结果。

仪表盘以图表呈现你的 Trace、线程、Span 与实验分数，让你看清智能体随时间变化的表现。可在三处使用：

* **项目仪表盘：** 打开一个项目，在侧边栏的 **Observability** 下选择 **Dashboards**。每个项目都自带内置的 **Project overview** 仪表盘，你也可以添加自己的视图。
* **工作区仪表盘：** 在工作区侧边栏选择 **Dashboards**，构建跨多个项目或用于对比实验的仪表盘。
* **实验洞察：** 实验对比页面的 **Insights** 标签页会以图表呈现所选实验的分数。

![项目内置的 Project overview 仪表盘](../../../_assets/images/ca4c611a501a-97b762e62ad9b58ae158b2e4d1ee0bcc6e529bd288505b1563d11ff04c523e51.webp)

## 项目仪表盘

项目的 **Dashboards** 页面默认打开 **Project overview**，这是一个只读仪表盘，包含三个区域：

* **At a glance：** Trace 数量、错误数量、p50 与 p99 延迟，以及总预估成本。
* **Volume, latency & cost：** 随时间的 Trace 调用量、Trace 时长与预估成本。
* **Quality & conversations：** Trace 反馈分数、线程调用量、线程时长与线程反馈分数。

### 自定义视图

要构建项目的自定义视图：

1. 打开页面顶部的视图选择器（默认显示 **Project overview**）。
2. 点击 **Add new**。
3. 输入名称并点击 **Create view**。

项目视图中各 Widget 始终读取当前项目的数据，因此没有项目选择器。若想以内置图表为基础，请在视图选择器中悬停 **Project overview** 并点击 **Duplicate**。副本完全可编辑。

![视图选择器，包含内置的 Project overview 与两个自定义视图](../../../_assets/images/f7d428653f6c-9cf8921eb0613bc353740b70cfe36f1396ea1ea15cc1c5a257e13b7a6cb7388c.webp)

在视图选择器中悬停自定义视图，可**编辑**名称、**复制**或**删除**。

## 工作区仪表盘

工作区仪表盘不绑定项目。每个 Widget 自行选择数据，因此一个仪表盘可以并排跟踪多个智能体。

![包含三个项目指标的工作区仪表盘](../../../_assets/images/547e8f9c36e4-9b6e675b2941c07559ad8faece6b8cc202d9cc4e088a5f993aba35ece9131a88.webp)

每个工作区仪表盘都有类型，类型决定了可添加哪些 Widget：

| 类型              | 用途                                                                   | Widget                                           |
| ----------------- | --------------------------------------------------------------------------- | ------------------------------------------------- |
| **Multi-project** | 跨一个或多个项目跟踪 Trace、线程、Span、成本与延迟 | 时间序列、单指标、Markdown、Ollie 图表 |
| **Experiments**   | 对比各次实验运行的反馈分数                              | 指标、排行榜、Markdown、Ollie 图表       |

### 创建工作区仪表盘

1. 在工作区侧边栏选择 **Dashboards**。
2. 点击 **Create dashboard**。
3. 输入 **Name** 并选择 **Type**：**Multi-project dashboard** 或 **Experiments dashboard**。
4. 可选：展开 **Description** 并填写描述。
5. 点击 **Create dashboard**。

![Create dashboard 对话框](../../../_assets/images/b23c0653cfbb-d84c45d95a1e2b767f54e6bad344ac8344d511fd67cb9b5bd41ae81661d4990a.webp)

新仪表盘会以空的 **Overview** 区域打开，等待添加第一个 Widget。

**Dashboards** 页面列出所有工作区仪表盘及其类型和最近更新时间。使用行菜单可**编辑**名称与描述、**克隆**仪表盘或**删除**仪表盘，并可按 **Type** 过滤列表。

![工作区仪表盘列表](../../../_assets/images/8028a895a519-81b9428b163d9b176c1adb6b104316f8fe2380aeaa72779cc961cde3416d5d27.webp)

## 实验洞察

在实验对比页面，**Insights** 标签页会显示 **Experiments overview**，这是一个针对所选实验的只读仪表盘，包含其反馈分数的雷达图和柱状图。测试套件实验不提供该标签页。

![实验对比页面的 Insights 标签页](../../../_assets/images/f45f2a12b0e8-bd290d6c50d9a8f37c342feea51be0dd48259dc17a3ec5c169c0bc3da46e12e4.webp)

要跟踪实验随时间的变化，或构建自己的图表，请创建一个 **Experiments** 工作区仪表盘。

## 添加 Widget

1. 在区域标题栏点击 **Add widget**，或点击 **Ask Ollie** 描述一个自定义 Widget（参见[使用 Ollie 创建自定义 Widget](#使用-ollie-创建自定义-widget)）。
2. 选择 **Widget type**。可选列表取决于仪表盘类型。
3. 填写该 Widget 类型的设置。右侧的 **Widget preview** 会随操作实时更新。
4. 可选：在预览中点击标题或 **Click to add a description**，为 Widget 重命名或添加描述。
5. 点击 **Add widget**。

![Add widget 对话框，左侧为 Widget 设置，右侧为实时预览](../../../_assets/images/f0bee5ca8309-6c53fb07e1dabe79d64cb48604fe0742c005462d200638a12b9bbb25809359bf.webp)

> **提示**
>
> 需要内置 Widget 无法覆盖的图表？点击对话框底部 **Need a custom widget?** 旁的 **Ask Ollie**，或阅读
> [使用 Ollie 创建自定义 Widget](#使用-ollie-创建自定义-widget)。

## Widget 类型

### 时间序列

以**折线图**或**柱状图**呈现项目指标随时间的变化。

![展示按模型分组的成本的时间序列 Widget](../../../_assets/images/73a31c9a0cc3-9e7b6e669dc239cbc8e1e407f0beb4bb9e6f6ee7d34d485c71700d5a1fde999c.webp)

**设置：**

* **Project**（仅工作区仪表盘）：一个或多个项目，或 **All projects in the workspace**。选择多个项目时，唯一可用的指标是 **Span token usage**。
* **Metric type：**
  * Traces：**Trace metrics**（反馈分数）、**Number of traces**、**Trace duration**、**Token usage**、**Estimated cost**、**Failed guardrails**
  * Threads：**Number of threads**、**Thread duration**、**Thread estimated cost**、**Thread metrics**
  * Spans：**Number of spans**、**Span duration**、**Span estimated cost**、**Span metrics**、**Span token usage**
* **Metrics**、**Duration metrics** 或 **Usage metrics**：选择要绘制的分数、百分位（P50、P90、P99）或 token 数量。留空则绘制全部。
* **Filters：** 将数据限定为匹配的 Trace、线程或 Span，例如按标签、元数据或反馈分数。
* **Group by：** 按字段的每个取值将指标拆分为多条序列：

  * Trace 指标：**Tags**、**Metadata**（需指定 key）、**Name**、**Has error**、**Error type**
  * **Failed guardrails**：Trace 字段加上 **Guardrail name**
  * Span 指标：Trace 字段加上 **Model**、**Provider** 与 **Span type**
  * 线程指标：**Tags**
  * **Thread estimated cost** 无法分组

  要对分数、时长或 token 指标分组，需先精确选择一个分数、百分位或 token 数量。将 **Aggregation mode** 设为 **Time-based** 可得到每个时间桶一个值，设为 **Total** 可得到整个日期范围内每个分组一个值。

  **按标签计算成本时分组会重叠。** 每个标签都会获得其匹配 Span 的完整成本。例如，一个成本为 $1 的 Span 带有 `prod` 和 `agent` 标签，则会为每个分组各贡献 $1。因此把各分组相加（包括在堆叠图中）可能超过实际支出。请使用 **Provider**、**Model** 或 **Span type** 进行能够加总为总支出的 Span 成本分组。未打标签的 Span 显示为 **Unknown**。分组超过十个时，**Others** 会在每个时间桶中把其余分组的成本汇总一次；标签重叠仍然适用。

点击图例中的序列名称，可打开该项目按该序列过滤后的 **Logs**。

### 单指标

显示一个数字，例如 Trace 数量、延迟百分位或总成本。

![单指标 Widget 区域](../../../_assets/images/a472f125b1a1-44f7caf66548af03710f3fc218687092e040bf10f1aa781c84e986dff97d8591.webp)

**设置：**

* **Project**（仅工作区仪表盘）：一个项目、多个项目，或 **All projects in the workspace**。选择多个项目时，指标为 **Total span token usage**，并需选择 **Usage metric**。
* **Source：** **Traces** 或 **Spans**。
* **Metric type：**
  * 仅 Traces：**Total trace count**、**Total thread count**、**Average LLM span count**、**Average span count**、**Average estimated cost per trace**、**Total guardrails failed count**
  * 仅 Spans：**Total span count**、**Average estimated cost per span**
  * 两者：**P50 duration**、**P90 duration**、**P99 duration**、**Total input count**、**Total output count**、**Total metadata count**、**Average number of tags**、**Total estimated cost sum**、**Avg input tokens**、**Avg output tokens**、**Avg total tokens**、**Total error count**，以及每个反馈分数对应的一个 **Average** 条目
* **Filters：** 将数据限定为匹配的 Trace 或 Span。

### 指标

以**柱状图**（默认）、**折线图**或**雷达图**对比实验的反馈分数。仅在 Experiments 仪表盘可用。

![对比七个实验分数的指标 Widget](../../../_assets/images/7fee62970f2a-3d0fcf17b9d1649f227b5c676c13a2ed9cc31f7a928b9b515488b6abee1dc4fe.webp)

**设置：**

* **Metrics：** 要显示的分数。留空则显示全部。
* **Filter experiments：** 按 **Experiments**、**Item source**（数据集或测试套件）、**Tags** 或 **Configuration**（如 `model` 之类的实验配置键）筛选目标实验。留空则包含所有实验。
* **Group by：** 按 **Item source**、**Tags** 或 **Configuration** 聚合分数，最多五级。按具体实验筛选时不可分组。
* **Max experiments：** 加载的实验数量，最多 100。默认 10。

### 排行榜

以表格形式为实验排名。仅在 Experiments 仪表盘可用。

![按答案相关性为实验排名的排行榜 Widget](../../../_assets/images/f37c836b55ed-6e04e9cf50f460b0a4ee1b6a3619ceefa71e5d81165e50e454c008c71c6c442d.webp)

**设置：**

* **Filter experiments** 与 **Max experiments：** 与指标 Widget 相同。
* **Columns：** 选择并重排列，例如 **Item source**、**Avg duration**、**Total estimated cost**、**Pass rate**、实验配置键与反馈分数。
* **Ranking metric：** 用于排名的反馈分数，或 **No ranking**。
* **Ranking order：** **High first** 或 **Low first**。

### Markdown

向仪表盘添加文本、链接与说明，例如该仪表盘跟踪内容的描述或值班检查清单。所有仪表盘均可用。

![带有值班检查清单的 Markdown Widget](../../../_assets/images/1719670f74e1-9aa427e2f4f17c4b0f37451af1541f4a137ba09e3ae253f5f4ccd4840c044379.webp)

### Ollie 图表

Ollie 根据你输入的描述生成的图表或表格，其数据来自对工作区数据的查询。它不在 **Pick a chart** 列表中：你需通过向 Ollie 提问来创建，详见[使用 Ollie 创建自定义 Widget](#使用-ollie-创建自定义-widget)。在 Opik Cloud 上所有仪表盘均可用。

## 使用 Ollie 创建自定义 Widget

当没有内置 Widget 能展示你所需内容时，向 [Ollie](../../ollie.md) 描述该图表。Ollie 会对工作区的 Trace、Span、线程、反馈分数、实验与数据集编写只读查询，在对话中绘制图表，并作为 **Ollie chart** Widget 添加到仪表盘。该 Widget 会保存查询，并在仪表盘每次加载时重新执行，因此图表保持实时。

> **注意**
>
> 自定义 Widget 仅在提供 Ollie 的 Opik Cloud 上可用。Ollie 的查询为只读，且限定在你当前所在的工作区。

### 向 Ollie 请求 Widget

#### 从仪表盘打开 Ollie

从该 Widget 所属的仪表盘开始，Ollie 就能一键把图表添加到那里：

* 在区域标题栏点击 **Add widget**，然后选择 **Ask Ollie**。
* 在空区域中点击 **Ask Ollie** 卡片。
* 在 **Add widget** 对话框中，点击 **Need a custom widget?** 旁的 **Ask Ollie**。

Ollie 会在侧边栏打开并询问该 Widget 应展示什么。你也可以从其他页面打开 Ollie 请求图表；添加时再选择仪表盘。

![空区域的 Add widget 菜单，包含 Pick a chart 与 Ask Ollie](../../../_assets/images/141a4b792fb0-d8d88b9d6903081d954e5d25326a74254a8ab203e8b3dda2fc8582738ee6ba19.webp)

#### 描述图表

说明要衡量什么、如何拆分以及覆盖的时间范围。例如：

* *“最近 7 天每天的 Trace 平均时长，每个标签一条线。”*
* *“最近 30 天按模型统计的 token 总量，用柱状图。”*
* *“列出最慢的 10 个工具 Span 及其名称和时长的表格。”*
* *“support-bot 数据集上每个实验的平均幻觉分数。”*

Ollie 会编写查询、执行并显示结果。它可绘制柱状图、折线图、面积图、散点图、气泡图、饼图与环形图、热力图、直方图、箱线图、漏斗图、仪表盘图与瀑布图，也可显示表格。它无法绘制雷达图、矩形树图、旭日图、桑基图、网络图或地图，也无法在同一图表上放两条 y 轴：它会改为提供最接近的图表，或为每个指标各提供一张图。

在对话中回复以调整结果：*“改成折线图”*、*“改为按模型分组”*、*“最近 14 天”*。Ollie 会就地重绘图表。

#### 添加到仪表盘

在图表卡片上点击 **Add to “Dashboard name”**，即可把图表添加到你起初所在的仪表盘。**Add to different dashboard**（从其他页面开始时为 **Add to dashboard…**）会列出该图表可放入的其他仪表盘，并允许你新建一个。你也可以在对话中提出：*“把它加到 Latency 仪表盘”*。

![侧边栏中 Ollie 的图表卡片，包含其绘制的图表和 Add to dashboard 按钮，右侧为空白仪表盘](../../../_assets/images/4c4b42d5b680-1986d6422dfee64c3e9d6006f234fad82da0e2d918efc737b6c04248c2dd2103.webp)

该 Widget 会落在仪表盘的第一个区域，已打开的仪表盘会重新加载以显示它。此后它与其他 Widget 行为一致：可移动、调整大小，或在 [Ollie 中编辑](#编辑-ollie-图表)。

### Ollie 图表 Widget 的工作方式

* 标题带有猫头鹰徽标，**Created with Ollie**。标题栏会显示图表最近一次计算的时间，旁边有刷新图标。
* 仪表盘每次加载时，Widget 都会重新执行其查询。在项目仪表盘与 Multi-project 仪表盘上，它使用仪表盘的[日期范围](#日期范围)，因此更改范围会改变图表。Experiments 仪表盘没有日期范围，因此 Widget 显示查询覆盖的整个时段。
* Widget 的 **...** 菜单提供 **Edit in Ollie**、**Refresh**、**Duplicate** 与 **Remove**。
* 查询为只读、限定在你的工作区，且只有 Ollie 可以创建或修改。

![项目仪表盘上的 Ollie 图表 Widget，标题旁带有 Created with Ollie 徽标](../../../_assets/images/9d39e2898379-13f74dfaec271f3a2eacbf31f7cdf31ce938786b04d9ec740ab0155268344e01.webp)

### 编辑 Ollie 图表

1. 打开该 Widget 的 **...** 菜单并点击 **Edit in Ollie**。
2. Ollie 打开后，当前图表会固定在对话顶部，标记为 **On the dashboard now**。描述要改什么，例如 *“改成折线图”* 或 *“改为按 provider 而不是 model 分组”*。
3. 在重绘的图表下方点击 **Save changes**，就地替换该 Widget 并保留其位置与大小；或点击 **Duplicate**，把新版本添加到原图旁边。

如果 Ollie 不可用，菜单会显示 **Edit**，它会打开图表的 Vega-Lite 规范以便手动修改。

### Widget 显示消息而非图表时

| 消息                             | 原因                                                                                                          | 处理方式                                                      |
| ----------------------------------- | ------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------- |
| **No data for the selected period** | 查询在当前日期范围内没有返回任何行                                                        | 扩大日期范围，或让 Ollie 放宽筛选条件        |
| **Query not found**                 | Widget 背后的查询已不存在                                                                 | 让 Ollie 重新创建图表，然后移除旧 Widget |
| **Data is masked**                  | 此工作区中你的账号被屏蔽了敏感数据，而自定义查询生成的图表无法被屏蔽 | 向工作区管理员申请访问原始数据           |

## 组织仪表盘

**区域**用于分组 Widget：

* 在仪表盘底部点击 **Add section** 可添加区域。
* 悬停区域标题并点击铅笔图标可重命名。
* 点击区域标题栏可折叠或展开。Opik 会记住该状态。
* 使用区域的 **...** 菜单可 **Insert section above**、**Insert section below** 或 **Delete section**。仪表盘始终保留至少一个区域。
* 拖动区域标题栏右侧的把手可重排区域。

**Widget** 位于六列网格上：

* 拖动 Widget 可移动，拖动其边缘可调整大小。
* 使用 Widget 的 **...** 菜单可 **Edit widget**、**Duplicate widget**、**Move to section** 或 **Delete widget**。Ollie 图表菜单则提供 **Edit in Ollie**、**Refresh**、**Duplicate** 与 **Remove**。

## 日期范围

项目仪表盘与 Multi-project 仪表盘的工具栏中有日期范围选择器。可选择 **Past 24 hours**、**Past 3 days**、**Past 7 days**、**Past 30 days**、**Past 60 days** 或 **Custom dates**。默认是过去 30 天。

时间序列、单指标与 Ollie 图表 Widget 会使用该日期范围。Experiments 仪表盘与实验洞察没有日期范围：它们始终显示所选实验。

## 保存与权限

Opik 会自动保存每一处改动，工具栏会显示 **Saving...** 然后显示 **Saved**。没有保存按钮。

**Project overview** 与 **Experiments overview** 为只读。复制 **Project overview** 即可获得可编辑的副本。没有编辑权限的用户看到的所有仪表盘均为只读。

## 共享仪表盘

点击 **Share** 可复制仪表盘链接。链接包含所选日期范围，因此团队成员看到的视图一致。他们需要拥有该工作区的访问权限才能打开。

## 后续步骤

* 设置[在线评估规则](../../production/online-evaluation/rules.md)，为生产 Trace 打分并在仪表盘上以图表呈现这些分数。
* 配置[告警](../../production/alerts/alerts.md)，在指标超过阈值时收到通知。
* 阅读[生产监控](production_monitoring.md)，了解在生产中监控智能体的更多方式。
* 认识 [Ollie](../../ollie.md)，这位助手可以构建自定义 Widget，并帮你调试其背后的 Trace。