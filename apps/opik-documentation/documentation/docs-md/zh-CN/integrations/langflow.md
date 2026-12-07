> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Langflow 与 Opik 的可观测性

> 从这里开始将 Opik 集成到你的 Langflow 应用中，实现端到端的 LLM 可观测性。

[Langflow](https://www.langflow.org/) 是一个开源的低代码平台，可通过可视化的流程式界面构建 AI 应用。它让开发者与非开发者都能通过拖拽组件创建复杂的 LLM 应用，从而更轻松地原型设计、测试和部署 AI 工作流。

Opik 与 Langflow 无缝集成，为你的流程执行提供全面的追踪与监控。该集成会自动捕获 Langflow 应用中的所有 LLM 调用、组件交互和数据流转。

## 查看结果

配置好集成后，你可以在 Opik 仪表盘中查看 Langflow 的 Trace。每次流程执行都会创建一条详细的 Trace，展示流经各流程组件的完整执行路径。

![Langflow Opik 集成](../../_assets/images/c307cb318065-f8aa50ccb2886912f97f7ba6189ec0b7721ebf6368ccd02e71c110ed84e5cd2e.webp)

## 开始使用

### 前置条件

在将 Opik 与 Langflow 集成之前，请确保你已具备：

* 一个运行中的 Langflow 服务器
* 一个 Opik Cloud 账号或自托管的 Opik 实例
* 对 Langflow 所运行终端/环境的访问权限

### 安装

在同一环境中安装 Langflow 与 Opik：

```bash wordWrap
pip install langflow opik
```

更多 Langflow 安装选项与细节，请参阅 [Langflow 文档](https://docs.langflow.org/)。

## 配置 Opik

配置 Opik 以连接到你的 Opik 实例。请在运行 Langflow 的同一终端/环境中执行以下命令：

### Opik Cloud

```bash wordWrap
opik configure
```

系统会提示你输入 Opik API 密钥。你可以在 [Opik 账号设置](https://www.comet.com/settings/api-keys?utm_source=opik\&utm_medium=docs\&utm_campaign=opik_integration)中创建 API 密钥。

### 企业部署

在运行 `opik configure` 之前设置以下环境变量：

```bash wordWrap
export OPIK_URL_OVERRIDE="https://<comet-deployment-url>/opik/api"
opik configure
```

系统会提示你输入 Opik API 密钥。请将 `<comet-deployment-url>` 替换为你的企业部署 URL。

### 自托管实例

```bash wordWrap
opik configure --use_local
```

这会将 Opik 配置为使用位于 `http://localhost:5173` 的本地实例。

配置将保存到 `~/.opik.config`，并由 Langflow 的 Opik 集成自动使用。

## 在 Langflow 中使用 Opik

Opik 配置完成后，在同一终端或环境中启动 Langflow：

```bash wordWrap
langflow run
```

Langflow 会自动检测 Opik 配置，并开始向你的 Opik 实例发送 Trace。

### 运行流程

1. 在浏览器中打开 Langflow（通常位于 `http://localhost:7860`）
2. 创建或打开一个流程
3. 点击「Run」按钮或通过 API 触发流程来运行它
4. 前往你的 Opik 仪表盘查看采集到的 Trace

### 理解 Langflow 的 Trace

在 Langflow 中运行流程时，Opik 会自动捕获：

* **流程执行**：将整体流程执行记录为一条 Trace
* **组件执行**：将流程中的每个组件记录为单独的 Span
* **LLM 调用**：所有带有输入/输出数据的 LLM API 调用
* **数据转换**：组件之间传递的数据
* **元数据**：流程配置与执行上下文

每条 Trace 包含：

* 流程名称与 ID
* 执行时长
* 输入与输出数据
* 组件级耗时
* 任何错误或异常

## 高级用法

### 自定义项目名称

默认情况下，Langflow 的 Trace 会记录到 Opik 中的「Default Project」。你可以在启动 Langflow 之前设置 `OPIK_PROJECT_NAME` 环境变量来指定自定义项目名称：

```bash wordWrap
export OPIK_PROJECT_NAME="my-langflow-project"
langflow run
```

### 会话追踪

Langflow 会自动使用线程 ID 追踪会话。每个对话或流程执行线程都会作为单独的会话在 Opik 中追踪，便于分析多轮对话及相关的执行。

### 禁用集成

要禁用 Opik 集成，你可以：

1. 删除 `~/.opik.config` 文件
2. 或取消设置 Opik 环境变量：
   ```bash wordWrap
   unset OPIK_API_KEY
   unset OPIK_URL_OVERRIDE
   unset OPIK_WORKSPACE
   ```

然后重启 Langflow。

## 故障排查

### Trace 未出现在 Opik 中

如果你的 Trace 未出现在 Opik 中：

1. **验证 Opik 配置**：
   ```bash wordWrap
   cat ~/.opik.config
   ```
   确保 API 密钥与 URL 正确。

2. **检查 Langflow 日志**：在 Langflow 控制台输出中查找与 Opik 相关的错误。

3. **测试 Opik 连接**：运行一个简单的 Python 脚本验证 Opik 配置：
   ```python wordWrap
   import opik
   client = opik.Opik()
   client.auth_check()
   print("Opik connection successful!")
   ```

4. **验证 Opik SDK 安装**：确保 Opik SDK 与 Langflow 安装在同一个环境中：
   ```bash wordWrap
   pip list | grep opik
   ```

### 配置未被检测到

如果 Langflow 未检测到你的 Opik 配置：

1. 确保你在启动 Langflow 的同一终端/环境中运行了 `opik configure`
2. 检查 `~/.opik.config` 文件存在且包含有效配置
3. 尝试显式设置环境变量：
   ```bash wordWrap
   export OPIK_API_KEY="your-api-key"
   export OPIK_WORKSPACE="default"
   langflow run
   ```

### 认证错误

如果你遇到认证错误：

1. 在 [Opik 账号设置](https://www.comet.com/settings/api-keys?utm_source=opik\&utm_medium=docs\&utm_campaign=opik_integration)中验证你的 API 密钥是否有效
2. 对于自托管实例，确保 URL 正确且实例正在运行
3. 检查你是否有权访问指定的工作区

## 后续改进

如果你遇到任何问题或对改进 Langflow 集成有建议，请在 [Opik GitHub 仓库](https://github.com/comet-ml/opik/issues)中创建 issue 告诉我们。