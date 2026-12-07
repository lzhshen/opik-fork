> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Prompts

> **注意**
>
> 在 Opik 2.0 中，提示词按项目划分。创建提示词时请务必指定 `projectName`，以确保它们关联到正确的项目。

Opik TypeScript SDK 提供完整的提示词管理功能，可用于对 LLM 提示词模板进行版本管理、存储和格式化。Opik 中的提示词会自动进行版本管理，让你能够跟踪随时间发生的变更，同时与代码库无缝集成。

## 简介

Opik 支持两种类型的提示词：

* **文本提示词**：用于单轮交互的简单字符串模板
* **对话提示词**：基于结构化消息的模板，适用于对话式 AI，并支持多模态内容（文本、图片、视频）

每个提示词：

* 拥有唯一的名称和自动生成的版本
* 支持 Mustache 或 Jinja2 模板语法
* 跟踪元数据、标签和变更描述
* 保留完整的版本历史
* 支持版本比较与回滚

## 快速开始

本节介绍文本提示词。如需了解基于结构化消息的对话提示词，请参阅 [对话提示词](#对话提示词) 一节。

### 创建第一个提示词

使用 `createPrompt` 方法创建文本提示词：

```typescript wordWrap
import { Opik, PromptType } from "opik";

const client = new Opik();

const prompt = await client.createPrompt({
  name: "greeting-prompt",
  prompt: "Hello {{name}}, your score is {{score}}",
  type: PromptType.MUSTACHE,
  metadata: { version: "1.0" },
  tags: ["greetings"],
  projectName: "my-project",
});

console.log(`Created prompt with version: ${prompt.version}`);
```

### 获取提示词

按名称或指定版本获取提示词：

```typescript wordWrap
// Get latest version
const prompt = await client.getPrompt({ name: "greeting-prompt" });

if (prompt) {
  console.log(`Template: ${prompt.prompt}`);
  console.log(`Version: ${prompt.version}`);
}

// Get specific version by its sequential version identifier ("v<N>")
const oldVersion = await client.getPrompt({
  name: "greeting-prompt",
  version: "v1",
});
```

### 格式化提示词

Opik 支持两种强大的模板引擎：

* **[Mustache](https://mustache.github.io/)** —— 简单、无逻辑的模板，使用 `{{variable}}` 占位符（默认）
* **[Jinja2](https://jinja.palletsprojects.com/)** —— 高级模板，支持使用 `{% %}` 代码块和 `{{ }}` 变量进行流程控制

`format()` 方法对 `Prompt` 和 `PromptVersion` 实例均可用：

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });

// Format with variables
const text = prompt.format({ name: "Alice", score: 95 });
// Returns: "Hello Alice, your score is 95"

// Format also works on PromptVersion objects
const versions = await prompt.getVersions();
const previousVersion = versions[1];
const oldText = previousVersion.format({ name: "Alice", score: 95 });
```

**模板语法示例：**

```typescript wordWrap
// Mustache syntax (default)
await client.createPrompt({
  name: "mustache-prompt",
  prompt: "Hello {{name}}, your score is {{score}}",
  type: PromptType.MUSTACHE,
  projectName: "my-project",
});

// Jinja2 syntax for advanced templating
await client.createPrompt({
  name: "jinja2-prompt",
  prompt: "Hello {{ name }}! {% if premium %}Premium user{% endif %}",
  type: PromptType.JINJA2,
  projectName: "my-project",
});
```

## 核心操作

### 创建与更新

#### 理解版本创建

`createPrompt` 方法会根据内容变化智能地处理版本：

**以下情况会创建新版本：**

* 模板内容（`prompt`）发生变化
* 元数据发生变化（深度相等比较）
* 模板类型（`type`）发生变化

**以下情况不会创建新版本（返回已有版本）：**

* 模板、元数据和类型完全相同
* 仅 `tags` 或 `description` 不同

```typescript wordWrap
// First call - creates new prompt with version 1
const prompt1 = await client.createPrompt({
  name: "greeting-prompt",
  prompt: "Hello {{name}}, your score is {{score}}",
  type: PromptType.MUSTACHE,
  metadata: { version: "1.0" },
  tags: ["greetings"],
  projectName: "my-project",
});

// Same template, metadata, and type - returns existing version
const prompt2 = await client.createPrompt({
  name: "greeting-prompt",
  prompt: "Hello {{name}}, your score is {{score}}", // Same
  metadata: { version: "1.0" }, // Same
  type: PromptType.MUSTACHE, // Same
  tags: ["updated-tags"], // Different tags don't trigger new version
  projectName: "my-project",
});
console.log(prompt2.version === prompt1.version); // true

// Changed template - creates new version 2
const prompt3 = await client.createPrompt({
  name: "greeting-prompt",
  prompt: "Hi {{name}}, score: {{score}}", // Different template
  changeDescription: "Simplified greeting message",
  projectName: "my-project",
});

// Changed metadata - creates new version 3
const prompt4 = await client.createPrompt({
  name: "greeting-prompt",
  prompt: "Hi {{name}}, score: {{score}}", // Same as version 2
  metadata: { version: "2.0" }, // Different metadata triggers new version
  changeDescription: "Updated metadata",
  projectName: "my-project",
});
```

> **注意**
>
> 版本创建由 **模板内容**、**元数据** 或 **类型** 的变化触发。仅修改 `tags`、`name` 或
> `description` 不会创建新版本 —— 请使用 `updateProperties()`。

#### 更新提示词属性

在不创建新版本的情况下更新提示词元数据：

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });

// Update name, description, or tags
await prompt.updateProperties({
  name: "welcome-prompt",
  description: "Updated greeting template",
  tags: ["welcome", "production", "v2"],
});

console.log(`Updated prompt name: ${prompt.name}`);
```

> **注意**
>
> 更新属性（`name`、`description`、`tags`）**不会** 创建新版本。只有 **模板内容**、**元数据** 或
> **类型** 的变化才会触发版本创建。

### 获取与搜索

#### 使用 Opik 查询语言搜索

使用 [Opik 查询语言（OQL）](opik-query-language.md) 搜索和筛选提示词 —— 这是一种类似 SQL 的强大语法，可帮助你精确找到所需的提示词。

**支持的字段：**

| Field                | Type     | Description                   | Example                                 |
| -------------------- | -------- | ----------------------------- | --------------------------------------- |
| `id`                 | String   | 唯一的提示词标识符            | `id = "prompt-123"`                     |
| `name`               | String   | 提示词名称                    | `name contains "greeting"`              |
| `description`        | String   | 提示词描述                    | `description contains "template"`       |
| `tags`               | List     | 提示词标签                    | `tags contains "production"`            |
| `template_structure` | String   | 提示词类型（text 或 chat）    | `template_structure = "chat"`           |
| `created_by`         | String   | 创建者的邮箱/标识符           | `created_by = "user@example.com"`       |
| `created_at`         | DateTime | 创建时间戳                    | `created_at > "2024-01-01"`             |
| `last_updated_by`    | String   | 最后更新者的邮箱/标识符       | `last_updated_by = "admin@example.com"` |
| `last_updated_at`    | DateTime | 最后更新时间戳                | `last_updated_at > "2024-01-01"`        |

**搜索示例：**

```typescript wordWrap
// Search all prompts (no filter)
const allPrompts = await client.searchPrompts();

// Search by exact name
const prompts = await client.searchPrompts('name = "greeting-prompt"');

// Search by name pattern
const chatPrompts = await client.searchPrompts('name contains "chat"');

// Search by tags
const prodPrompts = await client.searchPrompts('tags contains "production"');

// Search by creator
const myPrompts = await client.searchPrompts(
  'created_by = "alice@company.com"',
);

// Filter by prompt type
const chatPrompts = await client.searchPrompts('template_structure = "chat"');
const textPrompts = await client.searchPrompts('template_structure = "text"');

// Combine filters
const prodChatPrompts = await client.searchPrompts(
  'template_structure = "chat" AND tags contains "production"',
);
```

### 删除提示词

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });

// Delete prompt and all its versions
await prompt.delete();

// Or delete multiple prompts by ID
await client.deletePrompts([prompt.id, anotherPrompt.id]);
```

## 版本管理

### 理解版本

#### 版本元数据与属性

访问完整的版本信息：

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });
const versions = await prompt.getVersions();
const latest = versions[0];

// Version properties
console.log(`ID: ${latest.id}`);
console.log(`Version: ${latest.version}`);
console.log(`Template: ${latest.prompt}`);
console.log(`Created: ${latest.createdAt}`);
console.log(`Creator: ${latest.createdBy}`);
console.log(`Type: ${latest.type}`);
console.log(`Change: ${latest.changeDescription}`);

// Formatted version info
console.log(latest.getVersionInfo());
// Output: [abc123de] 2024-01-15 by user@example.com - Initial version

// Human-readable age
console.log(latest.getVersionAge());
// Output: "2 days ago"
```

#### 查看版本历史

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });

// Get all versions
const versions = await prompt.getVersions();

console.log(`Total versions: ${versions.length}`);

versions.forEach((version) => {
  console.log(version.getVersionInfo());
  // Output: [abc123de] 2024-01-15 by user@example.com - Initial version
});
```

### 使用版本

#### 获取指定版本

```typescript wordWrap
// Option 1: Fetch a specific version straight from the client
const oldVersion = await client.getPrompt({
  name: "greeting-prompt",
  version: "v1",
});

if (oldVersion) {
  const text = oldVersion.format({ name: "Bob", score: 88 });
  console.log(`Version ${oldVersion.version} output: ${text}`);
}

// Option 2: From an existing prompt instance, pin to a specific version
const prompt = await client.getPrompt({ name: "greeting-prompt" });
const v1 = await prompt.getVersion("v1");

if (v1) {
  console.log(v1.format({ name: "Alice", score: 95 }));
}

// Option 3: Iterate version history and use format() directly on PromptVersion objects
const versions = await prompt.getVersions();
const previousVersion = versions[1];

// PromptVersion also has a format() method
const formattedText = previousVersion.format({ name: "Charlie", score: 92 });
console.log(formattedText);
```

#### 比较版本

```typescript wordWrap
const versions = await prompt.getVersions();

if (versions.length >= 2) {
  const current = versions[0]; // e.g. "v3"
  const previous = versions[1]; // e.g. "v2"

  // Compare versions (logs diff and returns it). Diff labels show the
  // sequential version identifiers (e.g. "[v3]" / "[v2]").
  const diff = current.compareTo(previous);
  console.log(diff);
  /* Output:
   * - Other version [v2]
   * + Current version [v3]
   * @@ -1,2 +1,2 @@
   * - Hello {{name}}, welcome!
   * + Hello {{name}}, your score is {{score}}
   */
}
```

#### 恢复之前的版本

```typescript wordWrap
const prompt = await client.getPrompt({ name: "greeting-prompt" });
const versions = await prompt.getVersions();

// Pick the version you want to restore — for example, the previous one
const [, previousVersion] = versions;

if (previousVersion) {
  // Restore creates a new version with the old content
  const restoredPrompt = await prompt.useVersion(previousVersion);

  console.log(`Restored to version: ${restoredPrompt.version}`);
  console.log(`Template: ${restoredPrompt.prompt}`);
}
```

## 高级用法

### 与 Trace 集成

提示词可与 Opik 的 Trace 功能无缝配合：

```typescript wordWrap
import { Opik, track } from "opik";

const client = new Opik();

@track
async function generateGreeting(userName: string, userScore: number) {
  // Get the prompt
  const prompt = await client.getPrompt({ name: "greeting-prompt" });

  // Format it
  const message = prompt.format({
    name: userName,
    score: userScore,
  });

  // Use with your LLM
  const response = await llmClient.complete(message);

  return response;
}
```

### 最佳实践

#### 在代码中存储提示词

让提示词与代码一同进行版本管理：

```typescript wordWrap
// prompts/greeting.ts
export const GREETING_TEMPLATE = "Hello {{name}}, your score is {{score}}";

// In your application
import { GREETING_TEMPLATE } from "./prompts/greeting";

const prompt = await client.createPrompt({
  name: "greeting",
  prompt: GREETING_TEMPLATE,
  metadata: { version: "1.0" },
  projectName: "my-project",
});
```

#### 使用有意义的版本描述

```typescript wordWrap
const prompt = await client.createPrompt({
  name: "summary-prompt",
  prompt: updatedTemplate,
  changeDescription: "Added support for multi-language summaries",
  metadata: { sprint: "Q1-2024" },
  projectName: "my-project",
});
```

#### 为提示词添加标签

```typescript wordWrap
const prompt = await client.createPrompt({
  name: "production-greeting",
  prompt: template,
  tags: ["production", "customer-facing", "v2"],
  projectName: "my-project",
});

// Later, search by tags
const prodPrompts = await client.searchPrompts('tags contains "production"');
```

## 对话提示词

对话提示词是面向对话式 AI 应用设计的基于结构化消息的模板。它们支持多种消息角色（system、user、assistant）以及包含文本、图片和视频的多模态内容。

### 核心特性

* **结构化消息**：将提示词组织为带角色（system、user、assistant）的消息列表
* **多模态支持**：在同一提示词中包含图片、视频和文本
* **变量替换**：使用 Mustache（`{{variable}}`）或 Jinja2 语法
* **版本控制**：消息变化时自动进行版本管理
* **模板校验**：可选的模板占位符校验

### 创建对话提示词

使用 `createChatPrompt` 方法创建对话提示词：

```typescript wordWrap
import { Opik, PromptType } from "opik";

const client = new Opik();

// Define chat messages with variables
const messages = [
  {
    role: "system",
    content: "You are a helpful assistant specializing in {{domain}}.",
  },
  {
    role: "user",
    content: "Explain {{topic}} in simple terms.",
  },
];

// Create a chat prompt
const chatPrompt = await client.createChatPrompt({
  name: "educational-assistant",
  messages: messages,
  type: PromptType.MUSTACHE,
  metadata: { category: "education" },
  tags: ["education", "assistant"],
  projectName: "my-project",
});

console.log(`Created chat prompt with version: ${chatPrompt.version}`);
```

### 格式化对话提示词

用变量对对话提示词进行格式化，得到可直接使用的消息数组：

```typescript wordWrap
const chatPrompt = await client.getChatPrompt({
  name: "educational-assistant",
});

if (chatPrompt) {
  // Format the messages with variables
  const formattedMessages = chatPrompt.format({
    domain: "physics",
    topic: "quantum entanglement",
  });

  console.log(formattedMessages);
  // Output:
  // [
  //   { role: "system", content: "You are a helpful assistant specializing in physics." },
  //   { role: "user", content: "Explain quantum entanglement in simple terms." }
  // ]
}
```

### 多轮对话

为多轮对话创建模板：

```typescript wordWrap
const messages = [
  {
    role: "system",
    content: "You are a customer support agent for {{company}}.",
  },
  {
    role: "user",
    content: "I have an issue with {{product}}.",
  },
  {
    role: "assistant",
    content: "I'd be happy to help with your {{product}}. Can you describe the issue?",
  },
  {
    role: "user",
    content: "{{issue_description}}",
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "customer-support-flow",
  messages: messages,
  projectName: "my-project",
});

// Format with specific values
const formatted = chatPrompt.format({
  company: "Acme Corp",
  product: "Widget Pro",
  issue_description: "It won't turn on",
});
```

### 多模态对话提示词

对话提示词支持多模态内容，适用于具备视觉能力的模型：

#### 图片分析

```typescript wordWrap
// Chat prompt with image content
const messages = [
  {
    role: "system",
    content: "You analyze images and provide detailed descriptions.",
  },
  {
    role: "user",
    content: [
      { type: "text", text: "What's in this image of {{subject}}?" },
      {
        type: "image_url",
        image_url: {
          url: "{{image_url}}",
          detail: "high",
        },
      },
    ],
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "image-analyzer",
  messages: messages,
  projectName: "my-project",
});

// Format with variables
const formatted = chatPrompt.format(
  {
    subject: "a sunset",
    image_url: "https://example.com/sunset.jpg",
  },
  { vision: true }, // Supported modalities
);
```

#### 视频分析

```typescript wordWrap
// Chat prompt with video content
const messages = [
  {
    role: "system",
    content: "You analyze videos and provide insights.",
  },
  {
    role: "user",
    content: [
      { type: "text", text: "Analyze this video: {{description}}" },
      {
        type: "video_url",
        video_url: {
          url: "{{video_url}}",
          mime_type: "video/mp4",
        },
      },
    ],
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "video-analyzer",
  messages: messages,
  projectName: "my-project",
});

// Format with variables
const formatted = chatPrompt.format(
  {
    description: "traffic analysis",
    video_url: "https://example.com/traffic.mp4",
  },
  { vision: true, video: true },
);
```

#### 混合内容

```typescript wordWrap
// Chat prompt with multiple images and text
const messages = [
  {
    role: "user",
    content: [
      { type: "text", text: "Compare these two images:" },
      {
        type: "image_url",
        image_url: { url: "{{image1_url}}" },
      },
      { type: "text", text: "and" },
      {
        type: "image_url",
        image_url: { url: "{{image2_url}}" },
      },
      { type: "text", text: "What are the main differences?" },
    ],
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "image-comparison",
  messages: messages,
  projectName: "my-project",
});

const formatted = chatPrompt.format(
  {
    image1_url: "https://example.com/before.jpg",
    image2_url: "https://example.com/after.jpg",
  },
  { vision: true },
);
```

> **注意**
>
> 格式化多模态提示词时，可以指定 `supportedModalities` 来控制内容的渲染方式：
>
> * 如果某个模态受支持（例如 `{ vision: true }`），则保留结构化内容
> * 如果某个模态不受支持，则会替换为文本占位符（例如 `<<<image>>><<</image>>>`）
>
> 这样，你就可以将同一个提示词模板用于可能支持或不支持某些模态的不同模型。

### 获取对话提示词

按名称或指定版本获取对话提示词：

```typescript wordWrap
// Get latest version
const chatPrompt = await client.getChatPrompt({
  name: "educational-assistant",
});

if (chatPrompt) {
  console.log(`Messages: ${JSON.stringify(chatPrompt.messages)}`);
  console.log(`Version: ${chatPrompt.version}`);
}

// Get specific version by its sequential version identifier ("v<N>")
const oldVersion = await client.getChatPrompt({
  name: "educational-assistant",
  version: "v1",
});
```

### 搜索对话提示词

使用 `template_structure` 筛选器专门搜索对话提示词：

```typescript wordWrap
// Search for only chat prompts
const chatPrompts = await client.searchPrompts(
  'template_structure = "chat" AND name contains "assistant"',
);

for (const prompt of chatPrompts) {
  console.log(`Chat prompt: ${prompt.name}`);
}

// Search for text prompts only
const textPrompts = await client.searchPrompts('template_structure = "text"');
```

不使用 `template_structure` 筛选器时，`searchPrompts` 会同时返回文本提示词和对话提示词。

### 对话提示词的模板类型

对话提示词支持两种模板类型：

#### Mustache（默认）

```typescript wordWrap
import { PromptType } from "opik";

const messages = [
  {
    role: "user",
    content: "Hello {{name}}, you live in {{city}}.",
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "mustache-example",
  messages: messages,
  type: PromptType.MUSTACHE, // Default
  projectName: "my-project",
});

const formatted = chatPrompt.format({
  name: "Alice",
  city: "Paris",
});
// Result: [{ role: "user", content: "Hello Alice, you live in Paris." }]
```

#### Jinja2

```typescript wordWrap
import { PromptType } from "opik";

const messages = [
  {
    role: "user",
    content: `
      {% if is_premium %}
      Hello {{ name }}, welcome to our premium service!
      {% else %}
      Hello {{ name }}, welcome!
      {% endif %}
    `,
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "jinja-example",
  messages: messages,
  type: PromptType.JINJA2,
  projectName: "my-project",
});

// With premium user
const formatted1 = chatPrompt.format({
  name: "Alice",
  is_premium: true,
});
// Result includes: "Hello Alice, welcome to our premium service!"

// With regular user
const formatted2 = chatPrompt.format({
  name: "Bob",
  is_premium: false,
});
// Result includes: "Hello Bob, welcome!"
```

> **注意**
>
> Jinja2 模板支持条件、循环和过滤器等高级特性，因此在实现复杂的提示词逻辑时更加强大。不过
> Mustache 模板更简单，可移植性也更好。

### 对话提示词的版本管理

当消息发生变化时，对话提示词会自动进行版本管理：

```typescript wordWrap
// Create initial version
const messagesV1 = [
  { role: "system", content: "You are helpful." },
  { role: "user", content: "Hi!" },
];

const chatPrompt = await client.createChatPrompt({
  name: "greeting-prompt",
  messages: messagesV1,
  projectName: "my-project",
});

console.log(`Created ${chatPrompt.version}`);

// Update with new messages - creates new version
const messagesV2 = [
  { role: "system", content: "You are a helpful assistant." },
  { role: "user", content: "Hello {{name}}!" },
];

const chatPromptV2 = await client.createChatPrompt({
  name: "greeting-prompt",
  messages: messagesV2,
  changeDescription: "Added personalization with name variable",
  projectName: "my-project",
});

console.log(`Created ${chatPromptV2.version}`);

// Get version history
const versions = await chatPrompt.getVersions();
console.log(`Total versions: ${versions.length}`);
```

### 对话提示词的版本管理功能

对话提示词支持与文本提示词相同的版本管理功能：

```typescript wordWrap
const chatPrompt = await client.getChatPrompt({
  name: "greeting-prompt",
});

// Get all versions
const versions = await chatPrompt.getVersions();

// Get a specific version by its sequential identifier ("v<N>")
const oldVersion = await client.getChatPrompt({
  name: "greeting-prompt",
  version: "v1",
});

// Compare versions
if (versions.length >= 2) {
  const current = versions[0];
  const previous = versions[1];
  const diff = current.compareTo(previous);
  console.log(diff);
}

// Restore the previous version
const [, previousVersion] = versions;
if (previousVersion) {
  const restoredPrompt = await chatPrompt.useVersion(previousVersion);
  console.log(`Restored to version: ${restoredPrompt.version}`);
}
```

### 更新对话提示词属性

在不创建新版本的情况下更新对话提示词元数据：

```typescript wordWrap
const chatPrompt = await client.getChatPrompt({
  name: "greeting-prompt",
});

// Update name, description, or tags
await chatPrompt.updateProperties({
  name: "welcome-prompt",
  description: "Updated greeting template",
  tags: ["welcome", "production", "v2"],
});

console.log(`Updated prompt name: ${chatPrompt.name}`);
```

> **注意**
>
> 更新属性（`name`、`description`、`tags`）**不会** 创建新版本。只有 **消息**、**元数据** 或
> **类型** 的变化才会触发版本创建。

## API 参考

### OpikClient 方法

#### `createPrompt(options)`

创建新提示词，若内容未变化则返回已有版本。

**参数：**

* `options.name: string` —— 提示词名称（必填）
* `options.prompt: string` —— 模板内容（必填）
* `options.type?: PromptType` —— 模板引擎（默认：`MUSTACHE`）
* `options.promptId?: string` —— 可选的提示词 ID
* `options.description?: string` —— 可选描述
* `options.metadata?: JsonNode` —— 可选元数据
* `options.changeDescription?: string` —— 版本变更描述
* `options.tags?: string[]` —— 可选标签

**返回：** `Promise<Prompt>` —— 创建或已有的提示词

#### `getPrompt(options)`

按名称获取提示词，可选地指定具体版本。

**参数：**

* `options.name: string` —— 提示词名称（必填）
* `options.version?: string` —— 顺序版本标识符（例如 `"v3"`）。省略时返回最新版本。

**返回：** `Promise<Prompt | null>` —— 提示词实例，未找到时为 null

#### `searchPrompts(filterString?)`

使用可选的 OQL 筛选搜索提示词。

**参数：**

* `filterString?: string` —— 可选的 OQL 筛选表达式

**返回：** `Promise<Prompt[]>` —— 匹配的提示词数组

**支持的 OQL 字段：**

* `id`、`name`、`created_by`：字符串字段
* `tags`：列表字段（使用 "contains" 运算符）

**运算符：** `=`、`!=`、`contains`、`not_contains`、`starts_with`、`ends_with`、`>`、`<`

#### `deletePrompts(ids)`

删除多个提示词及其所有版本。

**参数：**

* `ids: string[]` —— 要删除的提示词 ID 数组

**返回：** `Promise<void>`

#### `updatePromptVersionTags(versionIds, options?)`

在单次批量操作中更新一个或多个提示词版本的标签。

**参数：**

* `versionIds: string[]` —— 要更新的提示词版本 ID 数组
* `options.tags?: string[] | null` —— 要设置或合并的标签：
  * `[]` —— 清空所有标签（当 `mergeTags` 为 false 或未指定时）
  * `['tag1', 'tag2']` —— 设置或合并标签（取决于 `mergeTags`）
  * `null` / 省略 —— 保持现有标签不变
* `options.mergeTags?: boolean` —— 若为 `true`，将新标签添加到现有标签（并集）。若为 `false`（默认），则替换所有现有标签。

**返回：** `Promise<void>`

**示例：**

```typescript wordWrap
// Replace all tags on multiple versions (default behavior)
await client.updatePromptVersionTags(["version-id-1", "version-id-2"], {
  tags: ["production", "v2"],
});

// Merge new tags with existing tags
await client.updatePromptVersionTags(["version-id-1"], {
  tags: ["hotfix"],
  mergeTags: true,
});

// Clear all tags
await client.updatePromptVersionTags(["version-id-1"], {
  tags: [],
});
```

#### `createChatPrompt(options)`

创建新对话提示词，若内容未变化则返回已有版本。

**参数：**

* `options.name: string` —— 对话提示词名称（必填）
* `options.messages: ChatMessage[]` —— 包含角色和内容的对话消息数组（必填）
* `options.type?: PromptType` —— 模板引擎（默认：`MUSTACHE`）
* `options.promptId?: string` —— 可选的提示词 ID
* `options.description?: string` —— 可选描述
* `options.metadata?: JsonNode` —— 可选元数据
* `options.changeDescription?: string` —— 版本变更描述
* `options.tags?: string[]` —— 可选标签

**返回：** `Promise<ChatPrompt>` —— 创建或已有的对话提示词

**ChatMessage 格式：**

```typescript wordWrap
interface ChatMessage {
  role: "system" | "user" | "assistant";
  content: string | ContentPart[];
}

interface ContentPart {
  type: "text" | "image_url" | "video_url";
  text?: string; // For text type
  image_url?: { url: string; detail?: string }; // For image_url type
  video_url?: { url: string; mime_type?: string }; // For video_url type
}
```

#### `getChatPrompt(options)`

按名称获取对话提示词，可选地指定具体版本。

**参数：**

* `options.name: string` —— 对话提示词名称（必填）
* `options.version?: string` —— 顺序版本标识符（例如 `"v3"`）。省略时返回最新版本。

**返回：** `Promise<ChatPrompt | null>` —— ChatPrompt 实例，未找到时为 null

### Prompt 类

#### 方法

##### `format(variables)`

使用提供的变量格式化提示词模板。

**参数：**

* `variables: Record<string, unknown>` —— 要替换的变量

**返回：** `string` —— 格式化后的提示词文本

**抛出：** 必填变量缺失时抛出 `PromptValidationError`（仅 Mustache）

##### `getVersions(options?)`

获取此提示词的全部版本历史，支持可选的筛选、排序和搜索。

**参数：**

* `options.search?: string` —— 针对模板内容和变更描述的自由文本搜索
* `options.filters?: string` —— JSON 编码的筛选数组。每个条目为 `{ field, operator, value }`。
* `options.sorting?: string` —— JSON 编码的排序数组。每个条目为 `{ field, direction }`，其中 `direction` 为 `"ASC"` 或 `"DESC"`。

**支持的筛选字段：**

| Field                | Type     | Operators                                                                   |
| -------------------- | -------- | --------------------------------------------------------------------------- |
| `id`                 | String   | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `template`           | String   | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `change_description` | String   | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `created_by`         | String   | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `type`               | Enum     | `=`, `!=`                                                                   |
| `tags`               | List     | `contains`                                                                  |
| `created_at`         | DateTime | `>=`, `<=`, `>`, `<` (ISO 8601)                                             |

**返回：** `Promise<PromptVersion[]>` —— 所有匹配的版本数组（默认按最新优先）

**示例：**

```typescript wordWrap
// Get all versions
const versions = await prompt.getVersions();

// Search by template or change description content
const searched = await prompt.getVersions({ search: "customer" });

// Filter by tag
const prodVersions = await prompt.getVersions({
  filters: JSON.stringify([
    { field: "tags", operator: "contains", value: "production" },
  ]),
});

// Filter by multiple tags (AND logic)
const stable = await prompt.getVersions({
  filters: JSON.stringify([
    { field: "tags", operator: "contains", value: "production" },
    { field: "tags", operator: "contains", value: "stable" },
  ]),
});

// Filter by template content
const customerVersions = await prompt.getVersions({
  filters: JSON.stringify([
    { field: "template", operator: "contains", value: "customer" },
  ]),
});

// Filter by date
const recentVersions = await prompt.getVersions({
  filters: JSON.stringify([
    { field: "created_at", operator: ">=", value: "2024-01-01T00:00:00Z" },
  ]),
});

// Sort by creation date (oldest first)
const oldest = await prompt.getVersions({
  sorting: JSON.stringify([{ field: "created_at", direction: "ASC" }]),
});

// Sort alphabetically by template content
const alphabetical = await prompt.getVersions({
  sorting: JSON.stringify([{ field: "template", direction: "ASC" }]),
});

// Combine search, filter, and sort
const results = await prompt.getVersions({
  search: "customer",
  filters: JSON.stringify([
    { field: "tags", operator: "contains", value: "production" },
  ]),
  sorting: JSON.stringify([{ field: "created_at", direction: "DESC" }]),
});
```

##### `getVersion(version)`

返回固定到此提示词某个具体版本的 `Prompt` 实例。可接受顺序版本标识符（例如 `"v3"`）—— 推荐使用 —— 或提交哈希（已弃用；为向后兼容而保留）。匹配 `/^v\d+$/` 的输入会被视为版本号，其他输入则被视为提交。

**参数：**

* `version: string` —— 顺序版本（`"v<N>"`）或提交哈希（已弃用）

**返回：** `Promise<Prompt | null>` —— 固定到该版本的 Prompt 实例，未找到时为 `null`

```typescript wordWrap
// Preferred: fetch by sequential version identifier
const v3 = await prompt.getVersion("v3");

// Deprecated: fetch by commit hash
const byCommit = await prompt.getVersion("abc123de");
```

##### `useVersion(version)`

通过使用旧内容创建新版本，恢复指定版本。

**参数：**

* `version: PromptVersion` —— 要恢复的版本对象

**返回：** `Promise<Prompt>` —— 包含已恢复内容的新提示词实例

##### `updateProperties(updates)`

更新提示词属性且不创建新版本。

**参数：**

* `updates.name?: string` —— 新的提示词名称
* `updates.description?: string` —— 新的描述
* `updates.tags?: string[]` —— 新的标签数组

**返回：** `Promise<this>` —— 此提示词实例（用于链式调用）

##### `delete()`

删除此提示词及其所有版本。

**返回：** `Promise<void>`

#### 属性

* `id: string` —— 唯一的提示词标识符
* `name: string` —— 提示词名称
* `prompt: string` —— 当前模板内容
* `version?: string` —— 顺序版本标识符（例如 `"v3"`）
* `type: PromptType` —— 模板引擎类型
* `description?: string` —— 提示词描述
* `tags?: readonly string[]` —— 提示词标签
* `metadata?: JsonNode` —— 提示词元数据
* `changeDescription?: string` —— 最新版本的变更描述

### PromptVersion 类

#### 方法

##### `format(variables)`

使用提供的变量格式化此版本的模板。

**参数：**

* `variables: Record<string, unknown>` —— 要替换的变量

**返回：** `string` —— 格式化后的提示词文本

##### `getVersionInfo()`

获取适合展示的格式化版本信息字符串。包含版本标识符（例如 `"v3"`）、创建日期、创建者和变更描述。

**返回：** `string` —— 格式：`"[v3] YYYY-MM-DD by user@email.com - Change description"`

##### `getVersionAge()`

获取人类可读的版本年龄。

**返回：** `string` —— 格式："2 days ago"、"Today" 等。

##### `compareTo(other)`

将此版本的模板与另一版本进行比较。差异会打印到终端并返回。差异中的标签使用顺序版本标识符（例如 `"[v3]"`）。

**参数：**

* `other: PromptVersion` —— 要比较的版本

**返回：** `string` —— Git 风格的统一差异（unified diff）

#### 属性

* `id: string` —— 版本唯一标识符
* `name: string` —— 关联的提示词名称
* `prompt: string` —— 此版本的模板内容
* `version?: string` —— 顺序版本标识符（例如 `"v3"`）
* `type: PromptType` —— 模板引擎类型
* `tags?: string[]` —— 与此版本关联的标签
* `metadata?: JsonNode` —— 版本元数据
* `changeDescription?: string` —— 版本变更描述
* `createdAt?: Date` —— 创建时间戳
* `createdBy?: string` —— 创建者标识符

### ChatPrompt 类

`ChatPrompt` 类继承自 `BasePrompt`，提供用于管理基于结构化消息的提示词的对话专用功能。

#### 方法

##### `format(variables, supportedModalities?)`

使用提供的变量格式化对话提示词的消息。

**参数：**

* `variables: Record<string, unknown>` —— 要在消息内容中替换的变量
* `supportedModalities?: SupportedModalities` —— 可选的模态支持配置

**SupportedModalities 格式：**

```typescript wordWrap
interface SupportedModalities {
  vision?: boolean; // Support for image content (default: true)
  video?: boolean; // Support for video content (default: true)
}
```

**返回：** `ChatMessage[]` —— 格式化后的对话消息数组

**抛出：** 必填变量缺失时抛出 `PromptValidationError`（仅 Mustache）

**示例：**

```typescript wordWrap
const formatted = chatPrompt.format(
  { name: "Alice", topic: "AI" },
  { vision: true, video: false },
);
```

##### `getVersions(options?)`

获取此对话提示词的全部版本历史，支持可选的筛选、排序和搜索。接受与 `Prompt.getVersions()` 方法相同的选项。

**参数：**

* `options.search?: string` —— 与模板内容和变更描述匹配的搜索文本
* `options.sorting?: string` —— 排序表达式
* `options.filters?: string` —— JSON 编码的筛选数组（格式与 `Prompt.getVersions` 相同）

**返回：** `Promise<PromptVersion[]>` —— 所有匹配的版本数组（最新优先）

##### `getVersion(version)`

返回固定到此对话提示词某个具体版本的 `ChatPrompt` 实例。可接受顺序版本标识符（例如 `"v3"`）—— 推荐使用 —— 或提交哈希（已弃用；为向后兼容而保留）。匹配 `/^v\d+$/` 的输入会被视为版本号，其他输入则被视为提交。

**参数：**

* `version: string` —— 顺序版本（`"v<N>"`）或提交哈希（已弃用）

**返回：** `Promise<ChatPrompt | null>` —— 固定到该版本的 ChatPrompt 实例，未找到时为 `null`

```typescript wordWrap
// Preferred: fetch by sequential version identifier
const v3 = await chatPrompt.getVersion("v3");

// Deprecated: fetch by commit hash
const byCommit = await chatPrompt.getVersion("abc123de");
```

##### `useVersion(version)`

通过使用旧内容创建新版本，恢复指定版本。

**参数：**

* `version: PromptVersion` —— 要恢复的版本对象

**返回：** `Promise<ChatPrompt>` —— 包含已恢复内容的新对话提示词实例

##### `updateProperties(updates)`

更新对话提示词属性且不创建新版本。

**参数：**

* `updates.name?: string` —— 新的提示词名称
* `updates.description?: string` —— 新的描述
* `updates.tags?: string[]` —— 新的标签数组

**返回：** `Promise<this>` —— 此对话提示词实例（用于链式调用）

##### `delete()`

删除此对话提示词及其所有版本。

**返回：** `Promise<void>`

#### 属性

* `id: string` —— 唯一的对话提示词标识符
* `name: string` —— 对话提示词名称
* `messages: ChatMessage[]` —— 包含角色和内容的对话消息数组
* `version?: string` —— 顺序版本标识符（例如 `"v3"`）
* `type: PromptType` —— 模板引擎类型
* `description?: string` —— 对话提示词描述
* `tags?: readonly string[]` —— 对话提示词标签
* `metadata?: JsonNode` —— 对话提示词元数据
* `changeDescription?: string` —— 最新版本的变更描述