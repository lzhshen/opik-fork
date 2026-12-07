> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 用量

**Opik 用量**页面展示你的组织在一段时间内记录的 Span 数量。你可以按工作区和项目筛选图表，查看所选范围内用量最高的十个对象，并将数据导出为 CSV 文件。

> **注意**
>
> **访问要求**：你必须拥有 **Admin** 组织角色。Opik 用量在 Opik Cloud 和 Enterprise 套餐中可用。

## 打开页面

1. 前往 [Admin Dashboard](overview.md)
2. 在侧边栏中点击 **Opik usage**

![Opik 用量页面，包含工作区筛选、用量图表以及 Top 10 工作区和项目面板](../../../_assets/images/f5ce083154ad-dcf957f53fb58ceed68c036aecad48a070521b20c9acf4479704d0cfa1c0bd10.webp)

## 解读图表

图表展示每天记录的 Span 数量。使用 **7d**、**30d** 和 **90d** 按钮切换范围，或使用日期选择器选取自定义范围。超过六个月的范围按月展示。

图表上方的总计是当前所选范围和筛选条件下的 Span 数量，**Last reported on** 是最近一次数据采集的日期。用量每天采集一次，因此当天数据尚未包含在内。

## 按工作区和项目筛选

使用图表上方的两个筛选器缩小数据范围：

* **Workspace**：你的组织中的一个或多个工作区。开始输入即可搜索。
* **Project**：一个或多个项目。列表展示所选工作区中的项目；未选择工作区时展示整个组织的项目。开始输入即可按名称搜索。

图表、总计和 Top 10 面板都会遵循这些筛选条件。

> **提示**
>
> 在 Opik 中被删除的项目不再出现在项目筛选器中，但其历史用量仍会计入图表并展示在 Top 10 面板中。

## Top 10 工作区和项目

图表下方有两个面板，分别列出在所选范围和筛选条件下 Span 数量最多的工作区和项目。每个项目行会在项目名称下方显示其所属工作区。

在 Opik 中被删除的项目会保留最后已知的名称，并标记为 **Deleted project**。如果名称已不可知，则改为显示项目 id。

## 导出用量数据

点击 **Export** 下载当前页面所示范围和筛选条件对应的 CSV 文件。

![导出用量数据对话框，包含内容与时间区间选项](../../../_assets/images/37b35197af8c-733188bb751c1fc07f7474451b6a3cd52604df3c96e40f5876450811132de43e.webp)

在对话框中你可以选择：

* **Content**
  * **Breakdown by workspace and project**（默认）：每个时间段、工作区和项目一行，列为 `date, workspace_id, workspace_name, project_id, project_name, count`。
  * **Totals**：每个时间段一行，列为 `date, count`。
* **Time interval**：**Day** 或 **Month**。

文件命名为 `opik-usage-<content>-<start>-<end>.csv`。在明细导出中，在 Opik 中被删除且名称已不可知的项目会列为 `[deleted]`。

> **注意**
>
> 按工作区和按项目的数据从你的部署开始采集该数据之日起可用。对于更早的日期，筛选视图和明细导出显示为零，而未筛选的总计仍然完整。

## 相关文档

* [Admin Dashboard](overview.md) - 组织管理页面概览
* [Workspaces](workspaces.md) - 管理组织中的工作区