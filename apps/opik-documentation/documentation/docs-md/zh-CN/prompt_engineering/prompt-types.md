> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 文本与对话提示词

提示词库支持两种提示词结构：

* [**文本提示词**](#文本提示词) — 带变量替换的简单字符串模板，适用于一次性生成。
* [**对话提示词**](#对话提示词) — 采用 OpenAI 格式的结构化消息列表，包含 system、user 和 assistant 角色。适用于多轮对话或 system+user 智能体，并支持多模态内容（文本、图像、视频）。

> **注意**
>
> 提示词结构在创建时即固定。用 `create_prompt`（文本）创建的提示词
> 之后无法转换为对话提示词，反之亦然 —— 尝试这样做会抛出
> `PromptTemplateStructureMismatch`。

## 文本提示词

文本提示词是带 `{{variable}}` 替换的单个字符串模板。它们适用于
单轮交互，或需要生成单段文本的场景。

### 创建文本提示词

#### Python

```python wordWrap
import opik

client = opik.Opik()

prompt = client.create_prompt(
    name="prompt-summary",
    prompt="Write a summary of the following text: {{text}}",
    metadata={"environment": "development"},
    project_name="my-agent",
)

# Render the template
print(prompt.format(text="Hello, world!"))
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.createPrompt({
  name: "prompt-summary",
  prompt: "Write a summary of the following text: {{text}}",
  metadata: { environment: "development" },
  projectName: "my-agent",
});

// Render the template
console.log(prompt?.format({ text: "Hello, world!" }));
```

#### 使用 UI

你可以前往提示词库并点击 **Create new prompt**，在 UI 中创建提示词。这会打开一个对话框，
你可以在其中输入提示词名称、提示词文本以及可选的描述：

![](../../_assets/images/4329b5c0bd11-7ac0d56af02c65a76dea59d1cefff535d60142932afb42512c30fcca44944c11.webp)

之后你可以在提示词库中点击提示词名称并选择 **Edit prompt** 来编辑它。

每次用新内容调用都会创建一个新版本，可在提示词库中查看：

![](../../_assets/images/675e64160723-58b75fbabe1f162e05e87ab9041465da51f2f3e0dc2b321179672fcd84dc5a20.webp)

### 获取文本提示词

#### Python

```python wordWrap
import opik

client = opik.Opik()

prompt = client.get_prompt(name="prompt-summary", project_name="my-agent")

# Render the template
print(prompt.format(text="Hello, world!"))
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.getPrompt({
  name: "prompt-summary",
  projectName: "my-agent",
});

if (prompt) {
  console.log(prompt.format({ text: "Hello, world!" }));
}
```

如果你不使用 SDK，也可以通过
[REST API](../reference/rest-api/overview.md) 获取提示词。

## 对话提示词

对话提示词是带角色（`system`、`user`、`assistant`）的结构化消息列表，其形态
与 OpenAI 兼容的对话补全 API 所接受的一致。当你的智能体具有多轮消息结构时，
对话提示词是合适的选择。

### 关键特性

* **结构化消息** — 将提示词组织为带角色（system、user、assistant）的消息列表
* **多模态支持** — 在同一个提示词中包含图像、视频和文本
* **变量替换** — 使用 Mustache（`{{variable}}`）或 Jinja2 语法
* **版本控制** — 消息变化时自动创建版本

### 创建对话提示词

#### Python

```python wordWrap
import opik

client = opik.Opik()

messages = [
    {"role": "system", "content": "You are a helpful assistant specializing in {{domain}}."},
    {"role": "user", "content": "Explain {{topic}} in simple terms."},
]

chat_prompt = client.create_chat_prompt(
    name="educational-assistant",
    messages=messages,
    metadata={"category": "education"},
    project_name="my-agent",
)

# Render the messages with variables
formatted_messages = chat_prompt.format(
    variables={
        "domain": "physics",
        "topic": "quantum entanglement",
    }
)

print(formatted_messages)
# [
#     {"role": "system", "content": "You are a helpful assistant specializing in physics."},
#     {"role": "user", "content": "Explain quantum entanglement in simple terms."},
# ]
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const messages = [
  {
    role: "system",
    content: "You are a helpful assistant specializing in {{domain}}.",
  },
  { role: "user", content: "Explain {{topic}} in simple terms." },
];

const chatPrompt = await client.createChatPrompt({
  name: "educational-assistant",
  messages,
  metadata: { category: "education" },
  projectName: "my-agent",
});

// Render the messages with variables
const formattedMessages = chatPrompt?.format({
  domain: "physics",
  topic: "quantum entanglement",
});

console.log(formattedMessages);
// [
//   { role: "system", content: "You are a helpful assistant specializing in physics." },
//   { role: "user", content: "Explain quantum entanglement in simple terms." },
// ]
```

#### 使用 UI

要在 UI 中创建对话提示词，请前往提示词库并点击 **Create new
prompt**。选择 **Chat prompt** 作为提示词类型，然后添加带有相应角色
（system、user、assistant）的消息：

![](../../_assets/images/d729b5b40106-740bb4c19b5977b9378f0126d6f6892828dc6a06c7e9db0e623b7dcc1d55cf40.webp)

保存后，对话提示词在提示词库中有独立视图：

![](../../_assets/images/4d0647d464ae-dc6d0598419abaa45070d619f714588c14e8404828ba783edf24a5ff7bd47411.webp)

### 在 OpenAI API 中使用对话提示词

`chat_prompt.format()` 的输出已经是 OpenAI 对话补全 API
所期望的形态：

#### Python

```python wordWrap
import opik
from openai import OpenAI

client = opik.Opik()
openai_client = OpenAI()

chat_prompt = client.get_chat_prompt(
    name="educational-assistant",
    project_name="my-agent",
)

formatted_messages = chat_prompt.format(
    variables={"domain": "physics", "topic": "quantum entanglement"},
)

response = openai_client.chat.completions.create(
    model="gpt-4o-mini",
    messages=formatted_messages,
)

print(response.choices[0].message.content)
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";
import OpenAI from "openai";

const client = new Opik();
const openai = new OpenAI();

const chatPrompt = await client.getChatPrompt({
  name: "educational-assistant",
  projectName: "my-agent",
});

const formattedMessages = chatPrompt?.format({
  domain: "physics",
  topic: "quantum entanglement",
});

const response = await openai.chat.completions.create({
  model: "gpt-4o-mini",
  messages: formattedMessages,
});

console.log(response.choices[0].message.content);
```

### 多轮模板

对话提示词可以表达多轮流程，其中 assistant 轮次内联，变量可以出现在
对话中的任意位置：

#### Python

```python wordWrap
import opik

client = opik.Opik()

messages = [
    {"role": "system", "content": "You are a customer support agent for {{company}}."},
    {"role": "user", "content": "I have an issue with {{product}}."},
    {"role": "assistant", "content": "I'd be happy to help with your {{product}}. Can you describe the issue?"},
    {"role": "user", "content": "{{issue_description}}"},
]

chat_prompt = client.create_chat_prompt(
    name="customer-support-flow",
    messages=messages,
    project_name="my-agent",
)

formatted = chat_prompt.format(
    variables={
        "company": "Acme Corp",
        "product": "Widget Pro",
        "issue_description": "It won't turn on",
    }
)
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const messages = [
  {
    role: "system",
    content: "You are a customer support agent for {{company}}.",
  },
  { role: "user", content: "I have an issue with {{product}}." },
  {
    role: "assistant",
    content:
      "I'd be happy to help with your {{product}}. Can you describe the issue?",
  },
  { role: "user", content: "{{issue_description}}" },
];

const chatPrompt = await client.createChatPrompt({
  name: "customer-support-flow",
  messages,
  projectName: "my-agent",
});

const formatted = chatPrompt?.format({
  company: "Acme Corp",
  product: "Widget Pro",
  issue_description: "It won't turn on",
});
```

### 多模态内容

对话提示词可以在文本之外包含图像和视频 —— 这对支持视觉的模型很有用。

#### 图像分析

#### Python

```python wordWrap
import opik

client = opik.Opik()

messages = [
    {"role": "system", "content": "You analyze images and provide detailed descriptions."},
    {
        "role": "user",
        "content": [
            {"type": "text", "text": "What's in this image of {{subject}}?"},
            {
                "type": "image_url",
                "image_url": {
                    "url": "{{image_url}}",
                    "detail": "high",
                },
            },
        ],
    },
]

chat_prompt = client.create_chat_prompt(
    name="image-analyzer",
    messages=messages,
    project_name="my-agent",
)

formatted = chat_prompt.format(
    variables={
        "subject": "a sunset",
        "image_url": "https://example.com/sunset.jpg",
    },
    supported_modalities={"vision": True},
)
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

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
  messages,
  projectName: "my-agent",
});

const formatted = chatPrompt?.format(
  {
    subject: "a sunset",
    image_url: "https://example.com/sunset.jpg",
  },
  { vision: true },
);
```

#### 视频分析

#### Python

```python wordWrap
import opik

client = opik.Opik()

messages = [
    {"role": "system", "content": "You analyze videos and provide insights."},
    {
        "role": "user",
        "content": [
            {"type": "text", "text": "Analyze this video: {{description}}"},
            {
                "type": "video_url",
                "video_url": {
                    "url": "{{video_url}}",
                    "mime_type": "video/mp4",
                },
            },
        ],
    },
]

chat_prompt = client.create_chat_prompt(
    name="video-analyzer",
    messages=messages,
    project_name="my-agent",
)

formatted = chat_prompt.format(
    variables={
        "description": "traffic analysis",
        "video_url": "https://example.com/traffic.mp4",
    },
    supported_modalities={"vision": True},
)
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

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
  messages,
  projectName: "my-agent",
});

const formatted = chatPrompt?.format(
  {
    description: "traffic analysis",
    video_url: "https://example.com/traffic.mp4",
  },
  { vision: true, video: true },
);
```

#### 混合内容

你可以在单条消息中组合多个内容块 —— 例如两张图像其前后夹着文本：

#### Python

```python wordWrap
import opik

client = opik.Opik()

messages = [
    {
        "role": "user",
        "content": [
            {"type": "text", "text": "Compare these two images:"},
            {"type": "image_url", "image_url": {"url": "{{image1_url}}"}},
            {"type": "text", "text": "and"},
            {"type": "image_url", "image_url": {"url": "{{image2_url}}"}},
            {"type": "text", "text": "What are the main differences?"},
        ],
    },
]

chat_prompt = client.create_chat_prompt(
    name="image-comparison",
    messages=messages,
    project_name="my-agent",
)

formatted = chat_prompt.format(
    variables={
        "image1_url": "https://example.com/before.jpg",
        "image2_url": "https://example.com/after.jpg",
    },
    supported_modalities={"vision": True},
)
```

#### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

const messages = [
  {
    role: "user",
    content: [
      { type: "text", text: "Compare these two images:" },
      { type: "image_url", image_url: { url: "{{image1_url}}" } },
      { type: "text", text: "and" },
      { type: "image_url", image_url: { url: "{{image2_url}}" } },
      { type: "text", text: "What are the main differences?" },
    ],
  },
];

const chatPrompt = await client.createChatPrompt({
  name: "image-comparison",
  messages,
  projectName: "my-agent",
});

const formatted = chatPrompt?.format(
  {
    image1_url: "https://example.com/before.jpg",
    image2_url: "https://example.com/after.jpg",
  },
  { vision: true },
);
```

> **注意**
>
> 在格式化多模态提示词时，可以指定 `supported_modalities` 来控制
> 内容的渲染方式：
>
> * 如果支持某种模态（例如 `{"vision": True}`），结构化内容会被保留。
> * 如果不支持某种模态，它会被替换为文本占位符（例如 `<<<image>>><<</image>>>`）。
>
> 这样你可以用同一个模板适配不同的模型，无论它们是否支持
> 特定模态。

## 模板引擎

文本提示词和对话提示词都支持两种用于变量替换的模板引擎：

### Mustache（默认）

Mustache 简单、可移植，覆盖了将变量替换进模板这一常见场景。

#### Python

```python wordWrap
import opik
from opik.api_objects.prompt import PromptType

client = opik.Opik()

chat_prompt = client.create_chat_prompt(
    name="mustache-example",
    messages=[
        {"role": "user", "content": "Hello {{name}}, you live in {{city}}."},
    ],
    type=PromptType.MUSTACHE,  # Default
    project_name="my-agent",
)

formatted = chat_prompt.format(variables={"name": "Alice", "city": "Paris"})
# [{"role": "user", "content": "Hello Alice, you live in Paris."}]
```

#### TypeScript

```typescript wordWrap
import { Opik, PromptType } from "opik";

const client = new Opik();

const chatPrompt = await client.createChatPrompt({
  name: "mustache-example",
  messages: [
    { role: "user", content: "Hello {{name}}, you live in {{city}}." },
  ],
  type: PromptType.MUSTACHE, // Default
  projectName: "my-agent",
});

const formatted = chatPrompt?.format({ name: "Alice", city: "Paris" });
// [{ role: "user", content: "Hello Alice, you live in Paris." }]
```

### Jinja2

Jinja2 支持条件、循环和过滤器，因此当你的提示词需要根据输入值
分支时，它更合适。

#### Python

```python wordWrap
import opik
from opik.api_objects.prompt import PromptType

client = opik.Opik()

chat_prompt = client.create_chat_prompt(
    name="jinja-example",
    messages=[
        {
            "role": "user",
            "content": """
            {% if is_premium %}
            Hello {{ name }}, welcome to our premium service!
            {% else %}
            Hello {{ name }}, welcome!
            {% endif %}
            """,
        },
    ],
    type=PromptType.JINJA2,
    project_name="my-agent",
)

# Premium user
chat_prompt.format(variables={"name": "Alice", "is_premium": True})
# Regular user
chat_prompt.format(variables={"name": "Bob", "is_premium": False})
```

#### TypeScript

```typescript wordWrap
import { Opik, PromptType } from "opik";

const client = new Opik();

const chatPrompt = await client.createChatPrompt({
  name: "jinja-example",
  messages: [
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
  ],
  type: PromptType.JINJA2,
  projectName: "my-agent",
});

// Premium user
chatPrompt?.format({ name: "Alice", is_premium: true });
// Regular user
chatPrompt?.format({ name: "Bob", is_premium: false });
```

> **注意**
>
> Jinja2 在分支提示词逻辑方面更强大；Mustache 更简单，在消费同一模板的
> 其他工具之间更具可移植性。请选择适合你的提示词的那一种。

## 搜索提示词

要按名称子串或过滤表达式发现提示词，请使用 `search_prompts` /
`searchPrompts`。过滤条件使用 Opik Query Language (OQL)，即 Opik 其他地方
使用的同一语法：

### Python

```python wordWrap
import opik

client = opik.Opik()

# Search by name substring
summaries = client.search_prompts(
    filter_string='name contains "summary"'
)

# Combine name + tags
filtered = client.search_prompts(
    filter_string='name contains "summary" AND tags contains "alpha" AND tags contains "beta"',
)

# Only text prompts
text_prompts = client.search_prompts(
    filter_string='template_structure = "text"'
)

# Only chat prompts
chat_prompts = client.search_prompts(
    filter_string='template_structure = "chat" AND name contains "assistant"'
)

for prompt in filtered:
    print(prompt.name, prompt.version, prompt.prompt)
```

### TypeScript

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Search by name substring
const summaries = await client.searchPrompts(
  'name contains "summary"'
);

// Combine name + tags
const filtered = await client.searchPrompts(
  'name contains "summary" AND tags contains "alpha" AND tags contains "beta"'
);

// Only text prompts
const textPrompts = await client.searchPrompts(
  'template_structure = "text"'
);

// Only chat prompts
const chatPrompts = await client.searchPrompts(
  'template_structure = "chat" AND name contains "assistant"'
);

for (const prompt of filtered) {
  console.log(prompt.name, prompt.version, prompt.prompt);
}
```

`search_prompts` 对每个匹配的提示词返回**最新**版本。要查看单个提示词的完整
版本历史，请参阅[版本控制](version-control.md)。

### 过滤语法

`filter_string` 参数接受一个或多个以 `AND` 连接
的 `<column> <operator> <value>` 子句：

| 列                   | 类型   | 运算符                                                                      |
| -------------------- | ------ | --------------------------------------------------------------------------- |
| `id`                 | String | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `name`               | String | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `created_by`         | String | `=`, `!=`, `contains`, `not_contains`, `starts_with`, `ends_with`, `>`, `<` |
| `tags`               | List   | `contains`                                                                  |
| `template_structure` | String | `=`, `!=` (values: `"text"`, `"chat"`)                                      |

**示例：**

* `tags contains "production"` — 按标签过滤
* `name contains "summary"` — 按名称子串过滤
* `created_by = "user@example.com"` — 按创建者过滤
* `tags contains "alpha" AND tags contains "beta"` — 多标签过滤（AND）
* `template_structure = "text"` — 仅文本提示词
* `template_structure = "chat"` — 仅对话提示词