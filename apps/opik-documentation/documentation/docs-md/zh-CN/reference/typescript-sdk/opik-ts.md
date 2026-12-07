> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik TS - 交互式安装工具

> 一个引导式 CLI 工具，可快速将 Opik SDK 集成到你的 Node.js/TypeScript 项目中，并自动完成配置与安装。

Opik TS 是一个交互式命令行工具，可简化在 Node.js 与 TypeScript 应用中接入 Opik 可观测性的过程。它会自动检测你的项目结构、安装依赖，并为你的 LLM 集成配置追踪。

## 功能特性

* **🔍 智能检测**：自动检测项目结构（包管理器、TypeScript 配置、已有集成）
* **📦 包管理**：支持 npm、yarn、pnpm 与 bun
* **⚙️ 环境配置**：创建或更新 `.env` 文件，写入正确的 Opik 配置

## 快速开始

### 基本用法

在项目目录中运行 CLI：

```bash wordWrap
npx opik-ts configure
```

CLI 将引导你完成以下步骤：

1. **项目检测**：识别你的包管理器与项目结构
2. **依赖安装**：安装 Opik SDK 与相关集成包
3. **环境配置**：配置 API key 与环境变量
4. **代码生成**：在项目根目录中设置 Opik 客户端
5. **格式化**：可选地应用 Prettier 格式化

### 环境要求

* **Node.js**：版本 18.17.0 或更高
* **包管理器**：npm、yarn、pnpm 或 bun
* **支持的项目类型**：
  * Node.js 应用
  * TypeScript 项目
  * Express/Fastify API

## CLI 选项

CLI 支持多个命令行选项用于自定义：

| Option            | Type    | Default           | Description                                                    | Environment Variable    |
| ----------------- | ------- | ----------------- | -------------------------------------------------------------- | ----------------------- |
| `--help`          | boolean | -                 | 显示帮助信息                                                   | -                       |
| `--version`       | boolean | -                 | 显示版本号                                                     | -                       |
| `--debug`         | boolean | `false`           | 启用详细日志以便排查问题                                       | `OPIK_TS_DEBUG`         |
| `--default`       | boolean | `true`            | 所有提示均使用默认选项（非交互式）                             | `OPIK_TS_DEFAULT`       |
| `--force-install` | boolean | `false`           | 即使 peer dependency 检查失败也强制安装包                      | `OPIK_TS_FORCE_INSTALL` |
| `--install-dir`   | string  | current directory | 指定自定义安装目录                                             | `OPIK_TS_INSTALL_DIR`   |
| `--use-local`     | boolean | `false`           | 跳过部署选择，按本地开发环境进行配置                           | `OPIK_TS_USE_LOCAL`     |

### 示例

**详细调试模式：**

```bash wordWrap
npx opik-ts configure --debug
```

**使用默认值的非交互模式：**

```bash wordWrap
npx opik-ts configure --default
```

**安装到指定目录：**

```bash wordWrap
npx opik-ts configure --install-dir=./my-app
```

**强制安装（跳过 peer dependency 检查）：**

```bash wordWrap
npx opik-ts configure --force-install
```

**本地开发配置：**

```bash wordWrap
npx opik-ts configure --use-local
```

这将跳过部署选择步骤，并自动把环境配置为本地开发（localhost:5173）。

## 环境配置

CLI 会自动创建或更新你的 `.env` 文件，写入必要的配置：

```bash wordWrap
# Opik Configuration
OPIK_API_KEY=your-api-key-here
OPIK_URL_OVERRIDE=https://www.comet.com/opik/api
OPIK_PROJECT_NAME=default
OPIK_WORKSPACE=default
```

> **提示**
>
> 安装过程中 CLI 会提示你输入 API key。对于 Opik Cloud，
> 可从 [Opik 仪表盘](https://www.comet.com/opik) 获取 API key。对于自托管实例，请将
> `OPIK_URL_OVERRIDE` 设置为你的服务器地址。

## 故障排查

### 权限错误

如果在安装过程中遇到权限错误：

```bash wordWrap
# Use --force-install to bypass peer dependency checks
npx opik-ts configure --force-install
```

### 包管理器问题

如果 CLI 无法检测到你的包管理器：

1. 确保项目目录中存在 `package.json`
2. 尝试以调试模式运行 CLI：`npx opik-ts configure --debug`
3. 在提示中手动选择你的包管理器

### 环境变量设置

如果环境变量未能正确设置：

1. 检查项目根目录是否已创建 `.env` 文件
2. 确保应用会加载环境变量（例如使用 `dotenv`）
3. 运行 CLI 后重启你的开发服务器

### 集成不生效

如果 Trace 未出现在 Opik 中：

1. 确认 `OPIK_API_KEY` 正确
2. 检查 `OPIK_URL_OVERRIDE` 是否指向正确的端点
3. 确保在应用退出前调用了 `flush()`：
   ```typescript wordWrap
   await trackedClient.flush();
   ```

### 调试模式

启用详细日志以排查问题：

```bash wordWrap
npx opik-ts configure --debug
```

这将显示以下详细信息：

* 项目检测结果
* 包安装步骤
* 文件修改内容
* 配置变更

## CI/CD 集成

对于自动化部署，请使用非交互模式：

```bash wordWrap
# In your CI/CD pipeline
npx opik-ts configure --default --force-install
```

事先设置环境变量：

```bash wordWrap
export OPIK_API_KEY="your-api-key"
export OPENAI_API_KEY="your-openai-key"
npx opik-ts configure --default
```

## 后续步骤

运行 CLI 之后：

1. **启动应用**：运行你的应用并发起 LLM 调用，以在 Opik 中查看 Trace
2. **查看 Trace**：访问 [Opik 仪表盘](https://www.comet.com/opik) 查看你的 Trace
3. **添加自定义 Span**：了解[手动追踪](../../tracing/advanced/log_traces.md)以实现自定义埋点
4. **配置评估**：为你的 LLM 输出配置[评估指标](../../evaluation/overview.md)
5. **生产监控**：为你的应用配置[生产监控](../../tracing/dashboards/production_monitoring.md)

## 更多资源

* [TypeScript SDK 概览](../../integrations/typescript-sdk.md)
* [OpenAI TypeScript 集成](../../integrations/openai-typescript.md)
* [LangChain TypeScript 集成](../../integrations/langchainjs.md)
* [Vercel AI SDK 集成](../../integrations/vercel-ai-sdk.md)
* [GitHub 仓库](https://github.com/comet-ml/opik)