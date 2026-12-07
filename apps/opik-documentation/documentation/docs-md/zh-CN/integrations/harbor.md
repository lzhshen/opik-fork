> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 的 Harbor 可观测性

> 从这里开始将 Opik 集成到你的 Harbor 基准评估运行中，实现端到端的智能体可观测性与分析。

[Harbor](https://github.com/laude-institute/harbor) 是一个用于自主 LLM 智能体的基准评估框架。它为针对 SWE-bench、LiveCodeBench、Terminal-Bench 等基准运行智能体提供了标准化基础设施。

> Harbor 使你能够在复杂的编码任务上评估 LLM 智能体，并使用 ATIF（Agent Trajectory Interchange Format）规范跟踪它们的轨迹。

![Harbor 与 Opik 集成](../../_assets/images/563b53dbdc29-27e60882dfa2dabf1e5729a45e60010d2432885d8e80e12c76561d0f72502372.webp)

Opik 与 Harbor 集成，为所有试验执行记录 Trace，包括：

* **试验结果**作为 Opik Trace，包含时间、metadata 以及来自校验器奖励的反馈分数
* **轨迹步骤**作为嵌套 Span，展示完整的智能体与环境交互
* **工具调用与观察**作为详细的执行记录
* **Token 用量与成本**从 ATIF 指标聚合

## 账户设置

[Comet](https://www.comet.com/site?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=harbor\&utm_campaign=opik) 提供 Opik 平台的托管版本，[只需创建一个账户](https://www.comet.com/signup?from=llm\&utm_source=opik\&utm_medium=colab\&utm_content=harbor\&utm_campaign=opik) 并获取 API Key。

> 你也可以在本地运行 Opik 平台，更多信息参见[安装指南](../self-host/overview.md)。

## 入门

### 安装

首先，确保已安装 `opik` 和 `harbor`：

```bash wordWrap
pip install opik harbor
```

### 配置 Opik

根据你的部署类型配置 Opik Python SDK。详细说明参见 [Python SDK 配置指南](../tracing/advanced/sdk_configuration.md)：

* **CLI 配置**：`opik configure`
* **代码配置**：`opik.configure()`
* **自托管 vs Cloud vs Enterprise** 设置
* **配置文件**与环境变量

### 配置 Harbor

Harbor 需要为你要评估的智能体和基准进行配置。有关设置作业配置的详情，请参阅 [Harbor 文档](https://github.com/laude-institute/harbor)。

## 使用 CLI

将 Harbor 与 Opik 结合使用的最简单方式是通过 `opik harbor` CLI 命令。它会自动为所有试验执行启用 Opik 跟踪，而无需修改你的代码。

### 基本用法

```bash wordWrap
# Run a benchmark with Opik tracking
opik harbor run -d terminal-bench@head -a terminus_2 -m gpt-4.1

# Use a configuration file
opik harbor run -c config.yaml
```

### 指定项目名称

```bash wordWrap
# Set project name via environment variable
export OPIK_PROJECT_NAME=my-benchmark
opik harbor run -d swebench@lite
```

### 可用的 CLI 命令

所有 Harbor CLI 命令都可以作为子命令使用：

```bash wordWrap
# Run a job (alias for jobs start)
opik harbor run [HARBOR_OPTIONS]

# Job management
opik harbor jobs start [HARBOR_OPTIONS]
opik harbor jobs resume -p ./jobs/my-job

# Single trial
opik harbor trials start -p ./my-task -a terminus_2
```

### CLI 帮助

```bash wordWrap
# View available options
opik harbor --help
opik harbor run --help
```

## 示例：SWE-bench 评估

下面是一个使用 Opik 跟踪运行 SWE-bench 评估的完整示例：

```bash wordWrap
# Configure Opik
opik configure

# Set project name
export OPIK_PROJECT_NAME=swebench-claude-sonnet

# Run SWE-bench evaluation with tracking
opik harbor run \
    -d swebench-lite@head \
    -a claude-code \
    -m claude-sonnet-4-6
```

## 自定义智能体

Harbor 支持集成你自己的自定义智能体，而无需修改 Harbor 源代码。你可以创建两类智能体：

* **外部智能体** - 通过 `BaseEnvironment` 接口与环境交互，通常通过执行 bash 命令实现
* **已安装智能体** - 直接安装到容器环境中并以无头模式执行

有关实现自定义智能体的详情，请参阅 [Harbor 智能体文档](https://harborframework.com/docs/agents)。

### 使用 Opik 运行自定义智能体

要使用 Opik 跟踪运行自定义智能体，请使用 `--agent-import-path` 标志：

```bash wordWrap
opik harbor run -d "terminal-bench@head" --agent-import-path path.to.agent:MyCustomAgent
```

### 跟踪自定义智能体函数

构建自定义智能体时，你可以在智能体实现中的方法上使用 Opik 的 `@track` 装饰器。这些被装饰的函数将自动作为 Span 捕获到试验 Trace 中，让你能够详细了解智能体的内部逻辑：

```python wordWrap
from harbor.agents.base import BaseAgent
from opik import track

class MyCustomAgent(BaseAgent):
    @staticmethod
    def name() -> str:
        return "my-custom-agent"

    @track
    async def plan_next_action(self, observation: str) -> str:
        # This function will appear as a span in Opik
        # Add your planning logic here
        return action

    @track
    async def execute_tool(self, tool_name: str, args: dict) -> str:
        # This will also be tracked as a nested span
        result = await self._run_tool(tool_name, args)
        return result

    async def run(self, instruction: str, environment, context) -> None:
        # Your main agent loop
        while not done:
            observation = await environment.exec("pwd")
            action = await self.plan_next_action(observation)
            result = await self.execute_tool(action.tool, action.args)
```

这使你不仅能够跟踪 ATIF 轨迹步骤，还能跟踪自定义智能体的内部决策过程。

## 记录的内容

每次试验完成都会创建一个 Opik Trace，包含：

* 试验名称与任务信息作为 Trace 名称和输入
* 智能体执行时间作为开始/结束时间
* 校验器奖励（例如通过/失败、通过的测试数）作为反馈分数
* 智能体与模型 metadata
* 若试验失败则包含异常信息

### 轨迹 Span

该集成会为智能体轨迹中的每个步骤自动创建 Span，让你能够详细了解智能体与环境的交互。每个轨迹步骤都会变成一个 Span，展示：

* 步骤来源（user、agent 或 system）
* 消息内容
* 工具调用及其参数
* 来自环境的观察结果
* 每步的 Token 用量与成本
* 智能体步骤使用的模型名称

### 校验器奖励作为反馈分数

Harbor 的校验器会生成类似 `{"pass": 1, "tests_passed": 5}` 的奖励。它们会自动转换为 Opik 反馈分数，使你能够：

* 按通过/失败状态过滤 Trace
* 跨实验聚合指标
* 跨基准比较智能体性能

## 成本跟踪

Harbor 集成会自动从 ATIF 轨迹指标中提取 Token 用量和成本。如果你的智能体在步骤指标中记录了 `prompt_tokens`、`completion_tokens` 和 `cost_usd`，这些信息会被捕获到 Opik Span 中。

## 环境变量

| 变量                | 说明                            |
| ------------------- | ------------------------------- |
| `OPIK_PROJECT_NAME` | Trace 的默认项目名称            |
| `OPIK_API_KEY`      | Opik Cloud 的 API key           |
| `OPIK_WORKSPACE`    | 工作区名称（用于 Opik Cloud）   |

### 获取帮助

* 查看 [Harbor 文档](https://github.com/laude-institute/harbor)了解智能体与基准设置
* 查阅 [ATIF 规范](https://www.harborframework.com/docs/agents/trajectory-format)了解轨迹格式详情
* 在 [GitHub](https://github.com/comet-ml/opik/issues) 上提交 issue 咨询 Opik 集成相关问题