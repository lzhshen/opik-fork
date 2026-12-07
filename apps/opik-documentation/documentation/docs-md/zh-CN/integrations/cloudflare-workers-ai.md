> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 使用 Opik 观测 Cloudflare Workers AI

> 从这里开始，把 Opik 集成到你的基于 Cloudflare Workers AI 的生成式 AI 应用中，实现端到端 LLM 可观测性、单元测试与优化。

Opik 与 [Cloudflare Workers AI](https://developers.cloudflare.com/workers-ai/) 无缝集成，让你可以追踪、监控并调试 Cloudflare Workers AI 应用。

## 功能

* **全面 tracing**：自动追踪 Cloudflare Workers AI 请求
* **层级可视化**：以带父子关系的结构化 trace 查看 Cloudflare Workers AI 请求
* **自定义标签**：添加自定义标签来组织和过滤 trace

## 安装

### 方式 1：使用 npm

```bash wordWrap
npm install opik
```

### 方式 2：使用 yarn

```bash wordWrap
yarn add opik
```

### 要求

* Node.js ≥ 18
* Opik SDK

### 启用 Node.js 兼容模式

Opik SDK 要求在 Cloudflare Workers AI 中启用 Node.js 兼容模式。你可以在 `wrangler.toml` 文件中添加以下内容来启用：

```json wordWrap
{
  "compatibility_flags": [
    "nodejs_compat"
  ],
  "compatibility_date": "2024-09-23"
}
```

更多细节请参阅 [Cloudflare 文档](https://developers.cloudflare.com/workers/runtime-apis/nodejs/)。

## 基本用法

### 与 LLM 调用配合使用

以下示例展示如何在 Cloudflare Workers AI 中使用 Opik SDK：

```typescript wordWrap
/**
 * Welcome to Cloudflare Workers! This is your first worker.
 *
 * - Run `npm run dev` in your terminal to start a development server
 * - Open a browser tab at http://localhost:8787/ to see your worker in action
 * - Run `npm run deploy` to publish your worker
 *
 * Bind resources to your worker in `wrangler.jsonc`. After adding bindings, a type definition for the
 * `Env` object can be regenerated with `npm run cf-typegen`.
 *
 * Learn more at https://developers.cloudflare.com/workers/
 */
import { Opik } from 'opik';

const client = new Opik({
	apiKey: '<API-KEY>',
	apiUrl: 'https://www.comet.com/opik/api',
	projectName: 'demo-cloudflare-workers-ai',
	workspaceName: '<YOUR-WORKSPACE>',
});

export default {
	async fetch(request, env) {
		const input = 'What is the origin of the phrase Hello, World';
		const response = await env.AI.run('@cf/meta/llama-3.1-8b-instruct', {
			prompt: input,
		});

		const someTrace = client.trace({
			name: `Trace`,
			input: {
				prompt: input,
			},
			output: {
				response: response,
			},
		});

		const someSpan = someTrace.span({
			name: `Span`,
			type: 'llm',
			input: {
				prompt: input,
			},
			output: {
				response: response,
			},
		});
		someSpan.end();

		someTrace.end();

		await client.flush();

		return new Response(JSON.stringify(response));
	},
} satisfies ExportedHandler<Env>;

```