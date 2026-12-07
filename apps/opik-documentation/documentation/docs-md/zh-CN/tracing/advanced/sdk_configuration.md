> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# SDK 配置

# SDK 配置

本指南介绍 Python 与 TypeScript 两个 SDK 的配置方式，包括基础设置、高级选项与调试能力。

## 入门

### Python SDK

配置 Python SDK 的推荐方式是使用 `opik configure` 命令。该命令会提示你设置 API key 与 Opik 实例 URL（如适用），以确保正确的路由与认证。所有信息都会保存到配置文件中。

#### Opik Cloud

如果你使用的是云版本平台，可运行以下命令配置 SDK：

```python wordWrap
import opik

opik.configure(use_local=False)
```

也可以通过命令行调用 [`configure`](https://www.comet.com/docs/opik/python-sdk-reference/cli.html) 来配置 SDK：

```bash wordWrap
opik configure
```

#### 自托管

如果你是自托管平台，可运行以下命令配置 SDK：

```python wordWrap
import opik

opik.configure(use_local=True)
```

或从命令行执行：

```bash wordWrap
opik configure --use_local
```

`configure` 方法会提示你填写必要信息，并保存到配置文件（`~/.opik.config`）。使用命令行版本时，可用 `-y` 或 `--yes` 参数自动确认所有提示：

```bash wordWrap
opik configure --yes
```

### 连接你的 AI 编码助手

一条命令即可完成的方式是 `uvx opik mcp configure`，它不需要 SDK；参见
[Opik 的 MCP server](../../prompt_engineering/mcp-server.md)。如果你已经在运行 `opik configure`，它在最后
会提供同样的步骤：把 MCP server 注册到你机器上找到的 AI 客户端，
这样你的助手就能直接从对话中读取 Trace 并记录分数。

传入 `--install-mcp` 可跳过提示直接注册：

```bash wordWrap
opik configure --install-mcp
```

`opik configure` 还会提供 **Opik skill pack**，它教会你的助手
如何埋点、运行测试套件以及使用 `opik connect`。
`--install-skills` 会在不提示的情况下安装它：

```bash wordWrap
opik configure --install-mcp --install-skills
```

> **注意**
>
> **正是这些参数让该步骤在没有终端的环境下也能生效**，这也是编码智能体被要求「设置 Opik」时
> 运行它的方式：
>
> ```bash wordWrap
> opik configure --install-mcp --install-skills
> ```
>
> 没有终端时会采用配置默认值，因此不需要 `-y`；
> `--install-mcp` / `--install-skills` 就是写入 AI 客户端配置的请求。
> 如果两个参数都未指定且没有终端，则不会做任何事——因此 CI 与 Docker 构建
> 不受影响，除非你主动要求。

> **注意**
>
> 单独使用 `--yes` 有意不注册 MCP server，也不注册 skill pack：
> 两者都会改动另一个工具的配置，因此必须显式请求。
> 使用 `--no-install-mcp` / `--no-install-skills` 可在不提示的情况下跳过这些询问。

若要在不重新运行整个配置的情况下完成设置，请使用 `uvx opik mcp configure`。关于 `--ai-client` 参数、skill pack 以及各客户端的说明，参见 [Opik 的 MCP server](../../prompt_engineering/mcp-server.md)。

### TypeScript SDK

对于 TypeScript SDK，配置可通过环境变量、构造函数选项或配置文件完成。

**安装：**

```bash wordWrap
npm install opik
```

**基础配置：**

可以在 `.env` 文件中通过环境变量配置 Opik 客户端：

```bash wordWrap
OPIK_API_KEY="your-api-key"
OPIK_URL_OVERRIDE="https://www.comet.com/opik/api"
OPIK_PROJECT_NAME="your-project-name"
OPIK_WORKSPACE="your-workspace-name"
```

或直接把配置传给构造函数：

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({
  apiKey: "<your-api-key>",
  apiUrl: "https://www.comet.com/opik/api",
  projectName: "<your-project-name>",
  workspaceName: "<your-workspace-name>",
});
```

## 配置方式

两个 SDK 都支持多种配置方式，且具有不同的优先级顺序。

### 配置优先级

**Python SDK：** 构造函数选项 → 环境变量 → 配置文件 → 默认值

**TypeScript SDK：** 构造函数选项 → 环境变量 → 配置文件（`~/.opik.config`）→ 默认值

### 环境变量

两个 SDK 都支持使用环境变量进行配置。下面是可用选项的对比：

| 配置项                    | Python 环境变量                         | TypeScript 环境变量     | 说明                                                       |
| ------------------------- | --------------------------------------- | ----------------------- | ---------------------------------------------------------- |
| API Key                   | `OPIK_API_KEY`                          | `OPIK_API_KEY`          | Opik Cloud 使用的 API key                                  |
| URL Override              | `OPIK_URL_OVERRIDE`                     | `OPIK_URL_OVERRIDE`     | Opik 服务器 URL                                            |
| Project Name              | `OPIK_PROJECT_NAME`                     | `OPIK_PROJECT_NAME`     | 项目名称                                                   |
| Environment               | `OPIK_ENVIRONMENT`                      | `OPIK_ENVIRONMENT`      | Trace 的默认环境标签                                       |
| Workspace                 | `OPIK_WORKSPACE`                        | `OPIK_WORKSPACE`        | 工作区名称                                                 |
| Config Path               | `OPIK_CONFIG_PATH`                      | `OPIK_CONFIG_PATH`      | 自定义配置文件位置                                         |
| Default LLM               | `OPIK_DEFAULT_LLM`                      | N/A                     | Python 评估/模拟辅助工具使用的默认模型                     |
| Track Disable             | `OPIK_TRACK_DISABLE`                    | `OPIK_TRACK_DISABLE`    | 禁用 Trace 与 Span 的追踪                                  |
| Flush Timeout             | `OPIK_DEFAULT_FLUSH_TIMEOUT`            | N/A                     | 默认 flush 超时（仅 Python）                               |
| TLS Certificate           | `OPIK_CHECK_TLS_CERTIFICATE`            | N/A                     | 校验 TLS 证书（仅 Python）                                 |
| Suppress Batching Warning | `OPIK_SUPPRESS_BATCHING_UPDATE_WARNING` | N/A                     | 抑制批处理更新警告（仅 Python）                            |
| Prompt Cache TTL          | `OPIK_PROMPT_CACHE_TTL_SECONDS`         | N/A                     | 缓存提示词的 TTL（秒，仅 Python）                          |
| Analytics Enable          | `OPIK_ANALYTICS_ENABLE`                 | N/A                     | 发送 SDK 使用情况分析（仅 Python）                         |
| Batch Delay               | N/A                                     | `OPIK_BATCH_DELAY_MS`   | 批处理延迟（毫秒，仅 TypeScript）                          |
| Hold Until Flush          | N/A                                     | `OPIK_HOLD_UNTIL_FLUSH` | 保留数据直到手动 flush（仅 TypeScript）                    |
| Console Log Level         | `OPIK_CONSOLE_LOGGING_LEVEL`            | N/A                     | 控制台日志级别（仅 Python）                                |
| File Log Level            | `OPIK_FILE_LOGGING_LEVEL`               | N/A                     | 文件日志级别（仅 Python）                                  |
| Optimizer Log Level       | `OPIK_OPTIMIZER_LOG_LEVEL`              | N/A                     | Opik Optimizer SDK 日志级别（仅 Python）                   |
| Log Level                 | N/A                                     | `OPIK_LOG_LEVEL`        | 日志级别（仅 TypeScript）                                  |

### 使用 .env 文件

两个 SDK 都支持用 `.env` 文件管理环境变量。这是避免硬编码密钥、让配置更便于迁移的良好实践。

**对于 Python 项目**，安装 `python-dotenv`：

```shell wordWrap
pip install python-dotenv
```

**对于 TypeScript 项目**，SDK 会自动加载 `dotenv`。

在项目根目录下创建 `.env` 文件：

```dotenv wordWrap
# Opik Configuration
OPIK_API_KEY="YOUR_OPIK_API_KEY"
OPIK_URL_OVERRIDE="https://www.comet.com/opik/api"
OPIK_PROJECT_NAME="your-project-name"
OPIK_WORKSPACE="your-workspace-name"
OPIK_DEFAULT_LLM="openai/gpt-5-nano"

# LLM Provider API Keys (if needed)
OPENAI_API_KEY="YOUR_OPENAI_API_KEY"

# Logging Configuration (see Debug Mode and Logging section below)
OPIK_CONSOLE_LOGGING_LEVEL="WARNING"  # Python: Control console output (DEBUG, INFO, WARNING, ERROR, CRITICAL)
OPIK_FILE_LOGGING_LEVEL="DEBUG"       # Python: Enable file logging
OPIK_LOG_LEVEL="DEBUG"                # TypeScript: Control log level
```

**Python 中配合 .env 文件的用法：**

```python wordWrap
from dotenv import load_dotenv

load_dotenv()  # Load before importing opik

import opik

# Your Opik code here
```

**TypeScript 中配合 .env 文件的用法：**

TypeScript SDK 会自动加载 `.env` 文件，因此无需额外设置：

```typescript wordWrap
import { Opik } from "opik";

// Configuration is automatically loaded from .env
const client = new Opik();
```

### 使用配置文件

两个 SDK 都支持用配置文件保存持久设置。

#### Python SDK 配置文件

Python SDK 使用 [TOML](https://github.com/toml-lang/toml) 格式。`configure` 方法会自动创建该文件，你也可以手动创建：

#### Opik Cloud

```toml wordWrap
[opik]
url_override = https://www.comet.com/opik/api
api_key = <API Key>
workspace = <Workspace name>
project_name = <Project Name>
```

#### 自托管

```toml wordWrap
[opik]
url_override = http://localhost:5173/api
workspace = default
project_name = <Project Name>
```

#### TypeScript SDK 配置文件

TypeScript SDK 也支持与 Python SDK 相同的 `~/.opik.config` 文件格式。该配置文件内部使用 INI 格式，但结构相同：

#### Opik Cloud

```ini wordWrap
[opik]
url_override = https://www.comet.com/opik/api
api_key = <API Key>
workspace = <Workspace name>
project_name = <Project Name>
```

#### 自托管

```ini wordWrap
[opik]
url_override = http://localhost:5173/api
workspace = default
project_name = <Project Name>
```

> **提示**
>
> 默认情况下，两个 SDK 都在你的主目录（`~/.opik.config`）中查找配置文件。你可以通过设置
> `OPIK_CONFIG_PATH` 环境变量来指定其他位置。

## 调试模式与日志

两个 SDK 都提供调试能力，用于排查集成问题。

### Python SDK 日志

Python SDK 提供两个可独立配置的日志通道：

* **Console Logging**：控制输出到控制台（stdout/stderr）的日志
* **File Logging**：控制输出到文件的日志

两个通道都支持以下日志级别：`DEBUG`、`INFO`（默认）、`WARNING`、`ERROR`、`CRITICAL`

#### 控制控制台日志

要控制控制台日志级别，请在导入 `opik` *之前*设置 `OPIK_CONSOLE_LOGGING_LEVEL` 环境变量：

```shell wordWrap
# Reduce console output to warnings and errors only
export OPIK_CONSOLE_LOGGING_LEVEL="WARNING"
```

**控制台可用的日志级别：**

* `DEBUG`：显示所有调试信息
* `INFO`：显示提示性信息（默认）
* `WARNING`：仅显示警告与错误
* `ERROR`：仅显示错误与严重消息
* `CRITICAL`：仅显示严重错误

**配合 .env 文件使用：**

```dotenv wordWrap
# Console Logging (reduce noise)
OPIK_CONSOLE_LOGGING_LEVEL="WARNING"
```

> **注意**
>
> Opik SDK 管理自己的日志配置。通过 Python 标准的 `logging.getLogger("opik").setLevel()` 设置日志级别不会生效。请始终使用 `OPIK_CONSOLE_LOGGING_LEVEL` 环境变量控制控制台输出。

#### 启用文件日志用于调试

要启用带文件日志的调试模式，请在导入 `opik` *之前*设置以下环境变量：

```shell wordWrap
export OPIK_FILE_LOGGING_LEVEL="DEBUG"
export OPIK_LOGGING_FILE=".tmp/opik-debug-$(date +%Y%m%d).log"
```

**配合 .env 文件使用：**

```dotenv wordWrap
# File Logging (for debug)
OPIK_FILE_LOGGING_LEVEL="DEBUG"
OPIK_LOGGING_FILE=".tmp/opik-debug.log"
```

**同时使用控制台与文件日志的示例：**

```dotenv wordWrap
# Opik Logging Configuration

# Console: Show only warnings and errors
OPIK_CONSOLE_LOGGING_LEVEL="WARNING"

# File: Log everything for debugging
OPIK_FILE_LOGGING_LEVEL="DEBUG"
OPIK_LOGGING_FILE=".tmp/opik-debug.log"
```

然后在你的 Python 脚本中：

```python wordWrap
from dotenv import load_dotenv

load_dotenv()  # Load before importing opik

import opik

# Your Opik code here - console will be quiet, debug logs go to file
```

### TypeScript SDK 调试模式

TypeScript SDK 使用结构化日志，并支持可配置的级别：

**可用的日志级别：** `SILLY`、`TRACE`、`DEBUG`、`INFO`（默认）、`WARN`、`ERROR`、`FATAL`

**启用调试日志：**

```bash wordWrap
export OPIK_LOG_LEVEL="DEBUG"
```

**或在 .env 文件中：**

```dotenv wordWrap
OPIK_LOG_LEVEL="DEBUG"
```

**在代码中控制：**

```typescript wordWrap
import { setLoggerLevel, disableLogger } from "opik";

// Set log level
setLoggerLevel("DEBUG");

// Disable logging entirely
disableLogger();
```

## 高级配置

### Python SDK 高级选项

#### HTTP 客户端配置

Opik Python SDK 使用 [httpx](https://www.python-httpx.org/) 库发送 HTTP 请求。
HTTP 客户端应用的默认配置适用于大多数场景，但你也可以通过注册自定义 httpx 客户端 hook 来定制，
如下例所示：

```python wordWrap
import opik.hooks

def custom_auth_client_hook(client: httpx.Client) -> None:
    client.auth = CustomAuth()

hook = opik.hooks.HttpxClientHook(
    client_init_arguments={"trust_env": False},
    client_modifier=custom_auth_client_hook,
)
opik.hooks.add_httpx_client_hook(hook)

# Use the Opik SDK as usual

```

请务必在使用 Opik SDK 之前添加该 hook。

### TypeScript SDK 高级选项

#### 批处理配置

TypeScript SDK 使用批处理以获得最佳性能。你可以配置批处理行为：

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik({
  // Custom batching delay (default: 300ms)
  batchDelayMs: 1000,

  // Hold data until manual flush (default: false)
  holdUntilFlush: true,

  // Custom headers
  headers: {
    "Custom-Header": "value",
  },
});

// Manual flushing
await client.flush();
```

#### 全局 Flush 控制

```typescript wordWrap
import { flushAll } from "opik";

// Flush all instantiated clients
await flushAll();
```

## 使用情况分析

Python SDK 会报告使用情况分析，用于了解哪些 SDK 功能被使用，
以便我们决定投入方向。你调用的每个 API 每次运行只上报一次，仅包含名称，
并附带 SDK 在错误报告中已经上报的同类环境信息：SDK 与 Python 版本、操作系统、
是否处于 Jupyter、Colab 或 CI 环境、安装类型（云、自托管或本地），以及与 Opik
一同安装的 LLM 库版本。

使用情况归属于你的**工作区名称**——与错误报告使用同一标识，这样一次错误及其周边的使用情况
指向同一个用户。仍处于默认工作区的安装则归属于主机名与用户名的单向哈希。

**绝不会发送：** 你的 Trace、Span、提示词、数据集或评估结果的内容，你的 API key，或你的项目名称。上报始终在后台线程进行，绝不会影响你的应用。

事件发送到 Comet 的使用情况上报端点，与 Opik UI 和后端已有的上报走同一管道。

要关闭它：

```bash wordWrap
export OPIK_ANALYTICS_ENABLE=false
```

## 配置参考

### Python SDK 配置项

| 配置名称                         | 环境变量                                | 说明                                                                                                                                               |
| -------------------------------- | --------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| url_override                     | `OPIK_URL_OVERRIDE`                     | Opik 服务器的 URL - 默认 `https://www.comet.com/opik/api`                                                                                          |
| api_key                          | `OPIK_API_KEY`                          | API key - 仅 Opik Cloud 需要                                                                                                                       |
| workspace                        | `OPIK_WORKSPACE`                        | 工作区名称 - 可选                                                                                                                                  |
| project_name                     | `OPIK_PROJECT_NAME`                     | 要使用的项目名称                                                                                                                                   |
| N/A                              | `OPIK_ENVIRONMENT`                      | 附加到 Trace 的默认环境标签（例如 `production`、`staging`）                                                                                        |
| N/A                              | `OPIK_DEFAULT_LLM`                      | Python 评估/模拟辅助工具使用的默认 LLM - 默认 `openai/gpt-5-nano`                                                                                  |
| opik_track_disable               | `OPIK_TRACK_DISABLE`                    | 禁用 Trace 与 Span 的追踪 - 默认 `false`                                                                                                           |
| default_flush_timeout            | `OPIK_DEFAULT_FLUSH_TIMEOUT`            | 默认 flush 超时 - 默认无超时                                                                                                                       |
| opik_check_tls_certificate       | `OPIK_CHECK_TLS_CERTIFICATE`            | 校验 TLS 证书 - 默认 `true`                                                                                                                        |
| console_logging_level            | `OPIK_CONSOLE_LOGGING_LEVEL`            | 控制台日志级别 - 默认 `INFO`                                                                                                                       |
| file_logging_level               | `OPIK_FILE_LOGGING_LEVEL`               | 文件日志级别 - 默认不配置                                                                                                                          |
| logging_file                     | `OPIK_LOGGING_FILE`                     | 写入日志的文件 - 默认 `opik.log`                                                                                                                   |
| suppress_batching_update_warning | `OPIK_SUPPRESS_BATCHING_UPDATE_WARNING` | 抑制在启用批处理时对 Span 或 Trace 调用 `.end()` 或 `.update()` 可能丢失数据的警告 - 默认 `false`                                                   |
| prompt_cache_ttl_seconds         | `OPIK_PROMPT_CACHE_TTL_SECONDS`         | 未固定（unpinned）提示词在从后端刷新前的缓存时长（秒）- 默认 `300`                                                                                  |
| analytics_enable                 | `OPIK_ANALYTICS_ENABLE`                 | 发送关于使用了哪些 SDK 功能的使用情况分析 - 默认 `true`。参见 [使用情况分析](#使用情况分析)                                                      |

### TypeScript SDK 配置项

| 配置名称           | 环境变量                | 说明                                                                                                                                    |
| ------------------ | ----------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| apiUrl             | `OPIK_URL_OVERRIDE`     | Opik 服务器的 URL - 默认 `https://www.comet.com/opik/api`。本地部署请设为 `http://localhost:5173/api`                                   |
| apiKey             | `OPIK_API_KEY`          | API key - Opik Cloud 需要                                                                                                               |
| workspaceName      | `OPIK_WORKSPACE`        | 工作区名称 - 可选                                                                                                                       |
| projectName        | `OPIK_PROJECT_NAME`     | 项目名称 - 默认 `Default Project`                                                                                                       |
| environment        | `OPIK_ENVIRONMENT`      | Trace 的默认环境标签 - 可选                                                                                                             |
| batchDelayMs       | `OPIK_BATCH_DELAY_MS`   | 批处理延迟（毫秒）- 默认 `300`                                                                                                          |
| holdUntilFlush     | `OPIK_HOLD_UNTIL_FLUSH` | 保留数据直到手动 flush - 默认 `false`                                                                                                   |
| trackDisable       | `OPIK_TRACK_DISABLE`    | 禁用 Trace 与 Span 的追踪 - 默认 `false`                                                                                                |
| N/A                | `OPIK_LOG_LEVEL`        | 日志级别 - 默认 `INFO`                                                                                                                  |
| N/A                | `OPIK_CONFIG_PATH`      | 自定义配置文件位置                                                                                                                      |

## 故障排查

### Python SDK 故障排查

#### SSL 证书错误

如果你遇到以下错误：

```
[SSL: CERTIFICATE_VERIFY_FAILED] certificate verify failed: self-signed certificate in certificate chain (_ssl.c:1006)
```

可通过以下任一方式解决：

* 将 `OPIK_CHECK_TLS_CERTIFICATE` 环境变量设为 `false`，禁用 TLS 证书校验
* 将 `REQUESTS_CA_BUNDLE` 环境变量指向 Opik 服务器的证书，把它加入受信任证书

#### 健康检查命令

如果 Python SDK 出现问题，例如后端返回 400 或 500 错误，或完全无法连接，请运行健康检查命令：

```bash wordWrap
opik healthcheck
```

该命令会分析你的配置与后端连通性，就潜在问题给出有用的提示。

![](../../../_assets/images/911d1614944e-b45a8ca94ca0cac84d712811711f01e4e1730c2830e283c59d7060336018aa5d.webp)

查看健康检查输出有助于定位问题来源，并给出可能的解决方案。

### TypeScript SDK 故障排查

#### 配置校验错误

TypeScript SDK 会在启动时校验配置。常见错误：

* **“OPIK_URL_OVERRIDE is not set”**：请设置 `OPIK_URL_OVERRIDE` 环境变量
* **“OPIK_API_KEY is not set”**：Opik Cloud 部署需要
* **“OPIK_WORKSPACE is not set”**：可选，Opik Cloud 部署可设置

#### 调试日志

启用调试日志以排查问题：

```bash wordWrap
export OPIK_LOG_LEVEL="DEBUG"
```

如果你使用 Opik Optimizer SDK，还可以启用优化器侧的调试日志：

```bash wordWrap
export OPIK_OPTIMIZER_LOG_LEVEL="DEBUG"
```

或在代码中：

```typescript wordWrap
import { setLoggerLevel } from "opik";
setLoggerLevel("DEBUG");
```

#### 批处理队列问题

如果数据没有出现在 Opik 中：

1. **检查数据是否被批处理**：调用 `await client.flush()` 强制发送
2. **验证配置**：确保 API URL 与凭据正确
3. **检查网络连通性**：验证防火墙与代理设置

### 通用故障排查

#### 环境变量未加载

1. **Python**：确保在导入 `opik` 之前调用了 `load_dotenv()`
2. **TypeScript**：SDK 会自动加载 `.env` 文件
3. **验证文件位置**：`.env` 文件应位于项目根目录
4. **检查文件格式**：`.env` 文件中 `=` 两侧不要有空格

#### 配置文件问题

1. **文件位置**：默认是 `~/.opik.config`
2. **自定义位置**：使用 `OPIK_CONFIG_PATH` 环境变量
3. **文件格式**：Python 使用 TOML，TypeScript 使用 INI 格式
4. **权限**：确保你的应用可读取该文件