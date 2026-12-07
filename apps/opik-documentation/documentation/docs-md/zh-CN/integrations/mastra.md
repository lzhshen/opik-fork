> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Mastra

> 从这里开始，将 Opik 集成到基于 Mastra 的 genai 应用中，实现端到端的 LLM 可观测性、单元测试与优化。

Mastra 是一个 TypeScript 智能体框架，旨在为构建 AI 应用提供必要的基础构件。它让开发者能够创建具备记忆与工具调用能力的 AI 智能体、实现确定性的 LLM 工作流，并借助 RAG 进行知识集成。

Mastra 的主要优势在于其内置的遥测支持，可自动捕获智能体交互、LLM 调用与工作流执行，让你能够轻松监控和调试 AI 应用。

![Mastra 追踪](../../_assets/images/9406361ed0a3-1dba45cb77ffd57ecce116f9ab57bb36a8c073841bd401d45aa0f651b2837a3d.webp)

## 快速开始

### 创建 Mastra 项目

如果还没有 Mastra 项目，可以使用 Mastra CLI 创建一个：

```bash wordWrap
npx create-mastra
cd your-mastra-project
```

### 安装所需包

安装 Mastra 可观测性所需的依赖：

```bash wordWrap
npm install @mastra/observability @mastra/otel
```

### 添加环境变量

创建或更新 `.env` 文件，加入以下变量：

#### Opik Cloud

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_API_KEY=<your-opik-api-key>
OPIK_WORKSPACE_NAME=<your-workspace>
OPIK_PROJECT_NAME=<your-project-name>
```

#### 企业版部署

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_API_KEY=<your-opik-api-key>
OPIK_WORKSPACE_NAME=<your-workspace>
OPIK_PROJECT_NAME=<your-project-name>
```

#### 自托管实例

```bash wordWrap
# Your LLM API key
OPENAI_API_KEY=<YOUR_OPENAI_API_KEY>

# Opik configuration
OPIK_PROJECT_NAME=<your-project-name>
```

## 设置智能体

在项目中创建一个智能体。例如，创建文件 `src/mastra/index.ts`：

### Opik Cloud

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_API_KEY = process.env.OPIK_API_KEY!;
const OPIK_WORKSPACE_NAME = process.env.OPIK_WORKSPACE_NAME!;
const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "https://www.comet.com/opik/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  Authorization: OPIK_API_KEY,
                  "Comet-Workspace": OPIK_WORKSPACE_NAME,
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

### 企业版部署

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_API_KEY = process.env.OPIK_API_KEY!;
const OPIK_WORKSPACE_NAME = process.env.OPIK_WORKSPACE_NAME!;
const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "https://<comet-deployment-url>/opik/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  Authorization: OPIK_API_KEY,
                  "Comet-Workspace": OPIK_WORKSPACE_NAME,
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

### 自托管实例

```typescript wordWrap
import { Mastra } from "@mastra/core/mastra";
import { Observability } from "@mastra/observability";
import { OtelExporter } from "@mastra/otel";
import { PinoLogger } from "@mastra/loggers";
import { LibSQLStore } from "@mastra/libsql";
import { Agent } from "@mastra/core/agent";
import { openai } from "@ai-sdk/openai";

const OPIK_PROJECT_NAME = process.env.OPIK_PROJECT_NAME!;

export const chefAgent = new Agent({
  name: "chef-agent",
  instructions:
    "You are Michel, a practical and experienced home chef " +
    "You help people cook with whatever ingredients they have available.",
  model: openai("gpt-4o-mini"),
});

export const mastra = new Mastra({
  agents: { chefAgent },
  storage: new LibSQLStore({
    url: ":memory:",
  }),
  logger: new PinoLogger({
    name: "Mastra",
    level: "info",
  }),
  observability: new Observability({
    configs: {
      default: {
        serviceName: "chef-agent",
        exporters: [
          new OtelExporter({
            provider: {
              custom: {
                endpoint: "http://localhost:5173/api/v1/private/otel/v1/traces",
                protocol: "http/json",
                headers: {
                  projectName: OPIK_PROJECT_NAME,
                },
              },
            },
          }),
        ],
      },
    },
  }),
});
```

## 运行 Mastra 开发服务器

启动 Mastra 开发服务器：

```bash wordWrap
npm run dev
```

使用提供的 URL 进入开发者 Playground，开始与你的智能体对话。

## 追踪的内容

完成上述设置后，你的 Mastra 应用会自动追踪：

* **智能体交互**：与智能体的完整对话流程
* **LLM 调用**：模型请求、响应与 token 用量
* **工具执行**：函数调用及其结果
* **工作流步骤**：复杂工作流中的各个步骤
* **记忆操作**：上下文与记忆更新

## 验证

1. 运行 Mastra 开发服务器并执行一次智能体对话。
2. 确认 OTLP 导出请求已发送到你配置的端点。
3. 在 Opik 的预期工作区/项目中验证该 trace。

## 来源参考

* [Mastra 文档](https://mastra.ai/)
* [Mastra 遥测文档](https://mastra.ai/en/docs/observability/overview)
* [Opik OpenTelemetry 概览](opentelemetry.md)

## 进一步改进

如果你对改进 Mastra 集成有任何问题或建议，请在 GitHub 仓库中[提交 issue](https://github.com/comet-ml/opik/issues/new/choose)。