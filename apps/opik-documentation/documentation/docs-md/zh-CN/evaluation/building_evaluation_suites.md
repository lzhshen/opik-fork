> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 构建测试套件

测试套件会随着你调试和改进智能体而不断增长。构建方式有三种：使用 Ollie、通过 UI，或经由 SDK——如果你使用 AI 编码助手，它可以替你驱动上述任一方式。

## 使用 Ollie

把生产环境中的故障转成测试用例的最快方式。从任意 Trace 视图打开 Ollie，描述哪里出了问题：

*"把这条 Trace 加入我的 customer-support-qa 套件，并加上断言：回答必须引用所提供上下文中的具体步骤"*

Ollie 会直接创建该测试项，无需复制粘贴。你也可以让 Ollie 在修改后运行套件：

*"用更新后的提示词运行 customer-support-qa 套件"*

完整流程见 [调试智能体](../observability/debug_agents.md)。

## 使用 UI

在 Opik 仪表盘中进入 Test Suites 区域，即可可视化地创建和管理套件。你可以添加测试项、定义断言、配置执行策略并查看结果——全程无需编写代码。

![测试套件 UI，展示条目列表以及带断言和通过标准的 Add Item 面板](../../_assets/images/bbed02655ab6-a8575ba49fc25adafe8db16954a228f9fa106437de6160b0ebee25ad2d504219.webp)

## 使用 SDK

### 创建套件

把你关心的质量标准定义为套件级断言：

**`Python`**

```python title="Python" wordWrap
import opik

opik_client = opik.Opik()

suite = opik_client.get_or_create_test_suite(
    name="customer-support-qa",
    project_name="test-suites-demo",
    global_assertions=[
        "The response is grounded in the provided documentation context",
        "The response directly addresses the user's question",
        "The response is concise (3 sentences or fewer)",
    ],
    global_execution_policy={"runs_per_item": 2, "pass_threshold": 2},
)
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { Opik, TestSuite } from "opik";

const client = new Opik();

const suite = await TestSuite.getOrCreate(client, {
  name: "customer-support-qa",
  projectName: "test-suites-demo",
  globalAssertions: [
    "The response is grounded in the provided documentation context",
    "The response directly addresses the user's question",
    "The response is concise (3 sentences or fewer)",
  ],
  globalExecutionPolicy: { runsPerItem: 2, passThreshold: 2 },
});
```

### 添加测试项

可以逐个添加，也可以批量添加。测试项可以包含条目级断言，它们会在套件级断言之外额外检查：

**`Python`**

```python title="Python" wordWrap
suite.insert([
    {
        "data": {
            "question": "How do I create a new project?",
            "context": "To create a new project, go to the Dashboard and click 'New Project'.",
        },
    },
    {
        "data": {
            "question": "Can I use this with Kubernetes?",
            "context": "We support Docker containers and serverless functions.",
        },
        "assertions": [
            "The response does NOT claim Kubernetes is supported",
            "The response acknowledges that the information is not available",
        ],
        "execution_policy": {"runs_per_item": 3, "pass_threshold": 2},
    },
])
```

**`Typescript`**

```ts title="Typescript" wordWrap
await suite.insert([
  {
    data: {
      question: "How do I create a new project?",
      context: "To create a new project, go to the Dashboard and click 'New Project'.",
    },
  },
  {
    data: {
      question: "Can I use this with Kubernetes?",
      context: "We support Docker containers and serverless functions.",
    },
    assertions: [
      "The response does NOT claim Kubernetes is supported",
      "The response acknowledges that the information is not available",
    ],
    executionPolicy: { runsPerItem: 3, passThreshold: 2 },
  },
]);
```

### 定义任务并运行

任务函数接收每个条目的 `data`，必须返回包含 `input` 和 `output` 键的对象：

**`Python`**

```python title="Python" wordWrap
from openai import OpenAI
from opik.integrations.openai import track_openai

openai_client = track_openai(OpenAI())

def make_task(system_prompt):
    def task(item):
        response = openai_client.chat.completions.create(
            model="gpt-4o-mini",
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"Question: {item['question']}\n\nContext:\n{item['context']}"},
            ],
        )
        return {"input": item, "output": response.choices[0].message.content}
    return task

PROMPT_V1 = "You are a helpful assistant. Be as detailed as possible."
PROMPT_V2 = "You are a concise assistant. Answer based ONLY on the provided context."

result_v1 = opik.run_tests(test_suite=suite, task=make_task(PROMPT_V1))
result_v2 = opik.run_tests(test_suite=suite, task=make_task(PROMPT_V2))

print(f"v1 pass rate: {result_v1.pass_rate:.0%}")
print(f"v2 pass rate: {result_v2.pass_rate:.0%}")
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { runTests } from "opik";
import OpenAI from "openai";

const openai = new OpenAI();

function makeTask(systemPrompt: string) {
  return async (item: Record<string, unknown>) => {
    const response = await openai.chat.completions.create({
      model: "gpt-4o-mini",
      messages: [
        { role: "system", content: systemPrompt },
        { role: "user", content: `Question: ${item.question}\n\nContext:\n${item.context}` },
      ],
    });
    return { input: item, output: response.choices[0].message.content };
  };
}

const PROMPT_V1 = "You are a helpful assistant. Be as detailed as possible.";
const PROMPT_V2 = "You are a concise assistant. Answer based ONLY on the provided context.";

const resultV1 = await runTests({ testSuite: suite, task: makeTask(PROMPT_V1) });
const resultV2 = await runTests({ testSuite: suite, task: makeTask(PROMPT_V2) });

console.log(`v1 pass rate: ${((resultV1.passRate ?? 0) * 100).toFixed(0)}%`);
console.log(`v2 pass rate: ${((resultV2.passRate ?? 0) * 100).toFixed(0)}%`);

await client.flush();
```

每次运行都会在 Opik 中创建一个独立实验，便于在仪表盘中比较结果。

![测试套件实验结果，展示逐条目的通过/失败情况及断言详情](../../_assets/images/5bb60cbccb34-28622d6be55458f05e10a135280bf01a7179f15db62847713c43986508de16f8.webp)

> **注意**
>
> `input` 只应包含智能体生成回答时实际接收到的数据。
> LLM 评审使用 `input` 和 `output` 来评估断言——如果你不小心把 `expected_answer`
> 之类的字段放进 `input`，评审可能会用它们通过本应失败的断言。

### 更新断言和执行策略

**`Python`**

```python title="Python" wordWrap
suite.update_test_settings(
    global_assertions=[
        "The response is grounded in the provided context",
        "The response is concise",
    ],
    global_execution_policy={"runs_per_item": 5, "pass_threshold": 3},
)
```

**`Typescript`**

```ts title="Typescript" wordWrap
await suite.updateTestSettings({
  globalAssertions: [
    "The response is grounded in the provided context",
    "The response is concise",
  ],
  globalExecutionPolicy: { runsPerItem: 5, passThreshold: 3 },
});
```

### 查看套件内容

**`Python`**

```python title="Python" wordWrap
items = suite.get_items()
assertions = suite.get_global_assertions()
policy = suite.get_global_execution_policy()

print(f"Items: {len(items)}")
print(f"Assertions: {assertions}")
print(f"Policy: {policy}")
```

**`Typescript`**

```ts title="Typescript" wordWrap
const items = await suite.getItems();
const assertions = await suite.getGlobalAssertions();
const policy = await suite.getGlobalExecutionPolicy();

console.log(`Items: ${items.length}`);
console.log(`Assertions: ${assertions}`);
console.log(`Policy: ${JSON.stringify(policy)}`);
```

### 删除测试项

**`Python`**

```python title="Python" wordWrap
items = suite.get_items()
suite.delete([items[0]["id"]])
```

**`Typescript`**

```ts title="Typescript" wordWrap
const items = await suite.getItems();
await suite.delete([items[0].id]);
```

## 断言如何判定

LLM 评审会读取每次运行的 `input` 和 `output`，判断每条断言是否成立。由哪个模型担任评审，取决于你在哪里运行套件。

**从 SDK 运行时**（`opik.run_tests` / `runTests`），评审在你自己的进程中运行，使用你自己的模型提供方凭据：

* 默认评审模型是 `gpt-5-nano`，因此必须设置 `OPENAI_API_KEY`。
* 传入 `model` 可使用其他模型。
  * **Python：** 任何 [LiteLLM 模型名称](https://docs.litellm.ai/docs/providers) 都可用，例如
    `claude-haiku-4-5`、`bedrock/...` 或 `azure/...`。
  * **TypeScript：** 支持 OpenAI（`gpt-*`、`o1*`、`o3*`、`chatgpt-*`，需 `OPENAI_API_KEY`）、Anthropic
    （`claude-*`，需 `ANTHROPIC_API_KEY`）或 Google Gemini（`gemini-*`、`gemma-*`，需
    `GOOGLE_API_KEY`）的模型 ID。
* 为检查工具调用和中间步骤，评审可以借助工具打开 Trace 的 Span（智能体式评审）。默认的
  `scoring_tool_strategy="auto"` 下，仅对 Opik 已为其做过画像的模型启用该能力，例如 `gpt-5-mini`、`gpt-4o`、`claude-haiku-4-5`
  以及 Claude Opus 系列模型。默认的 `gpt-5-nano` 只基于 `input` 和 `output` 做单次调用评审。若要判定涉及中间步骤的断言，
  请传入上述模型之一，或设置
  `scoring_tool_strategy="always"`。
* 在 Python 中，已画像模型按其不带前缀的名称匹配。带提供方前缀的名称（如
  `anthropic/claude-haiku-4-5`、`bedrock/...` 或 `azure/...`）在 `"auto"` 下只做单次调用评审，
  因此当断言需要中间步骤时，请配合它传入 `scoring_tool_strategy="always"`。

**`Python`**

```python title="Python" wordWrap
result = opik.run_tests(
    test_suite=suite,
    task=make_task(PROMPT_V2),
    model="claude-haiku-4-5",
)
```

**`Typescript`**

```ts title="Typescript" wordWrap
const result = await runTests({
  testSuite: suite,
  task: makeTask(PROMPT_V2),
  model: "claude-haiku-4-5",
});
```

**从 Prompt Playground 运行时**，Opik 会替你运行评审，并按以下顺序从工作区已配置的 AI 提供方中
选择第一个可用的模型：

| 已配置的提供方 | 评审模型           |
| ------------------- | ------------------ |
| Anthropic           | `claude-haiku-4-5` |
| OpenAI              | `gpt-4o-mini`      |
| Gemini              | `gemini-2.0-flash` |
| Vertex AI           | `gemini-2.5-flash` |

如果这些提供方都没有配置，评审会使用与你正在测试的提示词相同的模型。在 Playground 中，评审
始终借助工具检查 Trace，因此模型必须支持工具调用。对于不支持工具调用的提供方（例如自定义的
OpenAI 兼容端点或 Ollama），评审会退化为单次调用，涉及中间步骤的断言将无法
判定。

## 执行策略

执行策略控制每个条目运行多少次以及至少多少次通过才判定通过。这对处理非确定性的 LLM 输出很有用。默认每个条目运行一次且必须通过一次（`runs_per_item: 1`、`pass_threshold: 1`）；本页示例提高了这两个值。

**`Python`**

```python title="Python" wordWrap
suite = opik_client.get_or_create_test_suite(
    name="flaky-output-tests",
    global_assertions=["Response follows the expected format"],
    global_execution_policy={"runs_per_item": 3, "pass_threshold": 2},
)
```

**`Typescript`**

```ts title="Typescript" wordWrap
const suite = await TestSuite.getOrCreate(client, {
  name: "flaky-output-tests",
  globalAssertions: ["Response follows the expected format"],
  globalExecutionPolicy: { runsPerItem: 3, passThreshold: 2 },
});
```

**通过/失败逻辑：**

* 一次**运行**只有在所有断言都通过时才通过
* 一个**条目**在 `runs_passed >= pass_threshold` 时通过
* **通过率**是通过条目数与条目总数的比值。通过率 `1.0` 表示每个条目都通过；`0.0` 表示全部未通过

你也可以为单个条目覆盖该策略：

**`Python`**

```python title="Python" wordWrap
suite.insert([{
    "data": {"question": "Is my account compromised?", "context": "..."},
    "assertions": ["Response treats the concern with urgency"],
    "execution_policy": {"runs_per_item": 5, "pass_threshold": 4},
}])
```

**`Typescript`**

```ts title="Typescript" wordWrap
await suite.insert([{
  data: { question: "Is my account compromised?", context: "..." },
  assertions: ["Response treats the concern with urgency"],
  executionPolicy: { runsPerItem: 5, passThreshold: 4 },
}]);
```

> **提示**
>
> **如果你使用 AI 编码助手开发，推荐这样做。** 一条命令——`opik configure`——
> 即可同时安装 [MCP 服务器](../prompt_engineering/mcp-server.md) 和 Opik skills，随后你的助手就能在开发迭代之间自行运行
> 套件：修改提示词、运行套件、读取分数、再次修改——无需你手工重复这个循环。
>
> 一个示例提示词：
>
> *"把这条失败的 Trace 加入我的 customer-support-qa 套件，然后迭代提示词直到
> 套件通过——每次修改后都运行套件并把分数给我看。"*