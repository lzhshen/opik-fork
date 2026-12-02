> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Flowise 的 Opik 可观测性

> 从本文开始，将 Opik 集成到基于 Flowise 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

Flowise AI 是一款可视化 LLM 构建工具，可通过拖放式界面创建智能体与工作流。借助 Opik 集成，你可以分析并排查 Chatflow 与 Agentflow，从而提升性能和用户体验。

> **提示**
>
> 这是一个原生 UI 集成，可直接在 Flowise AI 界面内使用。搭建集成无需编写任何 Python 代码。

## 概述

Flowise AI 提供用于构建 AI 应用的可视化界面，而 Opik 集成可对这些 AI 工作流进行全面分析与监控。通过该集成，你可以直接在该 Flowise AI 界面中跟踪性能指标、监控用户交互并分析对话流程。

## 安装说明

### 1. 访问配置

1. 在 Chatflow 或 Agentflow 右上角，点击 **Settings** > **Configuration**

2. 导航到 **Analyse Chatflow** 区域

   ![Flowise 分析区域](../../_assets/images/a1710c60cb5a-df28318f32a8a398c59ac54fe0f347092a365a8e52a1f7409d4ac3eee065b841.webp)

3. 你将看到分析提供方列表，其中包含 Opik

### 2. 配置 Opik 集成

1. 在分析提供方列表中点击 **Opik**

2. 创建 Opik 凭据：

   * **API Key**：你的 Opik API 密钥（从你的 Opik 工作区获取）
   * **Workspace**：你的 Opik 工作区名称
   * **Project**：你的 Opik 项目名称
   * **Server URL**：你的 Opik 服务端 URL（若使用自托管）

   ![Opik 配置字段](../../_assets/images/2b5019bcdb23-54987f34d1278623a695806e470751d29eff4b90e785c2787492336c2938960a.webp)

3. 按要求填写其他配置细节

4. 将该提供方**开启**

   ![分析提供方已启用](../../_assets/images/f73a8e967447-9d2ba0290375fa2c5dd1c23e22518cdc95c045d7f6ef70bb88da831aaaa73957.webp)

   ![分析配置完成](../../_assets/images/1093b1f87e22-dea749bbd679caecc2180fe32fe33d7c9bfb8b9d53a76c7028c53473fb3579b2.webp)

### 3. 验证集成

配置完成后，你可以使用 Opik UI 仪表盘分析 Chatflow 与 Agentflow。集成交互会自动开始跟踪：

* 用户交互
* 智能体响应
* 性能指标
* 错误率
* 对话流程

![Opik UI 仪表盘](../../_assets/images/40b4df99cc08-746369a804e37f5b9f9b93398d31a2cab6f3ea89e35f23d6b7fce5287dfe9479.webp)

## 跟踪的内容

在 Flowise AI 中启用 Opik 集成后，系统会自动捕获以下数据：

* **Chatflow/Agentflow 执行**：包含输入与输出的完整工作流运行
* **用户交互**：所有用户消息与系统响应
* **性能指标**：响应时间与执行时长
* **错误跟踪**：执行过程中的任何失败或异常
* **对话上下文**：完整对话历史与流程状态

## 在 Opik 中查看数据

完成集成设置后，你可以在 Opik 仪表盘中查看你的 Flowise AI 数据：

1. **Traces**：每次 Chatflow 或 Agentflow 执行都会创建一个 Trace
2. **Spans**：工作流中的各个步骤与交互
3. **指标**：性能与使用统计
4. **反馈**：手动标注与评估

## 后续步骤

完成 Flowise AI 集成设置后：

1. **测试集成**：运行几个测试 Chatflow，验证数据正在被捕获
2. **探索分析**：使用 Opik 仪表盘分析你的工作流性能
3. **设置监控**：为性能问题或错误配置告警
4. **优化工作流**：利用洞察改进你的 AI 应用

## 获取帮助

如果你在 Flowise AI 集成中遇到问题：

1. 查阅 [Opik 文档](../tracing/concepts.md)
2. 查阅 [Flowise AI 文档](https://docs.flowiseai.com)
3. 联系 Opik 支持团队获取技术支持

Flowise AI 与 Opik 的集成提供了强大的分析能力，帮助你高效地构建、监控并优化 AI 应用。