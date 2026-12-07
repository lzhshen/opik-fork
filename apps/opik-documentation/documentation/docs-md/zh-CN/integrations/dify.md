> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Dify 与 Opik 的可观测性

> 从这里开始，将 Opik 集成到基于 Dify 的生成式 AI 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

了解如何将 Opik 与 Dify 连接，以监控应用的性能。

## 设置说明

按照以下简单步骤将 Dify 与 Opik 连接：

1. 选择你要监控的 Dify 应用
2. 从侧边菜单中选择 **Monitoring**
3. 点击 **Tracing app performance**
4. 点击 Opik 对应的 **Configure**
5. 根据你的 Opik 版本填写连接信息：

![](../../_assets/images/0f2c881c4af7-87caef67702cbe755734be325ebea4194246f7e860a04d0ce88009d24f0b6855.webp)

### 托管版 Opik

填写以下字段：

* **API Key**：你的 Comet API Key
* **Project**：你偏好的项目名称（留空则会自动创建）
* **Workspace**：你的 Comet Workspace 名称（必须已存在）
* **URL**：你的 Opik 安装 URL（确保以 `/api/` 结尾）

### 自托管 Opik

填写以下字段：

* **API Key**：留空
* **Project**：你偏好的项目名称（留空则会自动创建）
* **Workspace**：填写 `default`
* **URL**：你的 Opik 安装 URL（确保以 `/api/` 结尾）

## 如何查看 Trace

设置完成后，你可以通过以下方式查看应用的 Trace：

1. 从侧边菜单打开 **Monitoring** 部分
2. 找到并点击右上角的 **OPIK** 按钮
3. 选择 **View** 打开你的 Opik 项目仪表盘

![](../../_assets/images/80f05a2e9609-4eac294b3ccc1c043d26d77ddb5569598b2c7b7715b97dc81c03a0e0f5df7ad9.webp)