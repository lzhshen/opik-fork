> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 评估入门

Opik 提供两种评估方式。请选择适合你用例的一种：

* **测试套件**：用自然语言定义断言，让 LLM 评审来检验它们。最适合通过/失败的行为测试。
* **数据集与指标**：使用定量指标对照数据集为输出评分。最适合衡量大量 Trace 的质量。

## 快速开始

### 测试套件

测试套件让你以自然语言断言的形式定义预期行为，并对你的智能体运行这些断言。
LLM 评审会自动检查每条断言。

**`Python`**

```python title="Python" wordWrap
import opik
from openai import OpenAI
from opik.integrations.openai import track_openai

openai_client = track_openai(OpenAI())
opik_client = opik.Opik()

# Create a suite with assertions
suite = opik_client.get_or_create_test_suite(
    name="my-agent-tests",
    project_name="my-agent",
    global_assertions=[
        "The response directly addresses the user's question",
        "The response is concise (3 sentences or fewer)",
    ],
    global_execution_policy={"runs_per_item": 2, "pass_threshold": 2},
)

# Add test cases
suite.insert([
    {"data": {"question": "How do I create a new project?", "context": "Go to Dashboard and click 'New Project'."}},
    {"data": {"question": "What are the pricing tiers?", "context": "Free ($0/month), Pro ($29/month), Enterprise (custom)."}},
])

# Define the task
def task(item):
    response = openai_client.chat.completions.create(
        model="gpt-4o-mini",
        messages=[
            {"role": "system", "content": "Answer based ONLY on the provided context."},
            {"role": "user", "content": f"Question: {item['question']}\n\nContext:\n{item['context']}"},
        ],
    )
    return {"input": item, "output": response.choices[0].message.content}

# Run the evaluation
result = opik.run_tests(test_suite=suite, task=task)
print(f"Pass rate: {result.pass_rate:.0%}")
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { Opik, TestSuite, runTests } from "opik";
import OpenAI from "openai";

const client = new Opik();
const openai = new OpenAI();

// Create a suite with assertions
const suite = await TestSuite.getOrCreate(client, {
    name: "my-agent-tests",
    projectName: "my-agent",
    globalAssertions: [
        "The response directly addresses the user's question",
        "The response is concise (3 sentences or fewer)",
    ],
    globalExecutionPolicy: { runsPerItem: 2, passThreshold: 2 },
});

// Add test cases
await suite.insert([
    { data: { question: "How do I create a new project?", context: "Go to Dashboard and click 'New Project'." } },
    { data: { question: "What are the pricing tiers?", context: "Free ($0/month), Pro ($29/month), Enterprise (custom)." } },
]);

// Define the task
const task = async (item: Record<string, string>) => {
    const response = await openai.chat.completions.create({
        model: "gpt-4o-mini",
        messages: [
            { role: "system", content: "Answer based ONLY on the provided context." },
            { role: "user", content: `Question: ${item.question}\n\nContext:\n${item.context}` },
        ],
    });
    return { input: item, output: response.choices[0].message.content };
};

// Run the evaluation
const result = await runTests({ testSuite: suite, task });
console.log(`Pass rate: ${((result.passRate ?? 0) * 100).toFixed(0)}%`);
```

每次运行都会在 Opik 仪表盘中创建一个实验，便于比较。

![测试套件实验结果，显示每个条目通过/失败情况及断言详情](../../_assets/images/5bb60cbccb34-28622d6be55458f05e10a135280bf01a7179f15db62847713c43986508de16f8.webp)

完整演练请参阅[构建测试套件](building_evaluation_suites.md)指南。

### 数据集与指标

基于数据集的评估使用定量指标为智能体的输出评分，例如
幻觉检测、答案相关性或自定义评分函数。

**`Python`**

```python title="Python" wordWrap
import opik
from opik.evaluation import evaluate
from opik.evaluation.metrics import Hallucination

opik.configure()
client = opik.Opik()

# Create a dataset
dataset = client.get_or_create_dataset(name="my-eval-dataset")
dataset.insert([
    {"input": "What is the capital of France?", "expected_output": "Paris"},
    {"input": "What is 2+2?", "expected_output": "4"},
])

# Define the task
def task(item):
    # Your LLM call here
    result = call_llm(item["input"])
    return {"output": result}

# Run evaluation with metrics
evaluate(
    dataset=dataset,
    task=task,
    scoring_metrics=[Hallucination()],
    experiment_name="my-experiment-v1",
)
```

**`Typescript`**

```ts title="Typescript" wordWrap
import { Opik, evaluate, Hallucination } from "opik";

const client = new Opik();

// Create a dataset
const dataset = await client.getOrCreateDataset("my-eval-dataset");
await dataset.insert([
    { input: "What is the capital of France?", expectedOutput: "Paris" },
    { input: "What is 2+2?", expectedOutput: "4" },
]);

// Run evaluation with metrics
await evaluate({
    dataset,
    task: async (item) => {
        const result = await callLlm(item.input);
        return { output: result };
    },
    scoringMetrics: [new Hallucination()],
    experimentName: "my-experiment-v1",
});
```

完整演练请参阅[数据集与实验](advanced/evaluate_your_llm.md)指南，
所有可用指标请参阅[指标](metrics/overview.md)部分。

> **提示**
>
> **如果你使用 AI 编码助手构建，推荐此方式。** 两种方式都可以由你的助手运行，而不是由你亲自运行。一条命令——`opik configure`——即可同时安装
> [MCP 服务器](../prompt_engineering/mcp-server.md)和 Opik 技能，评估便成为其开发
> 循环的一部分：它修改代码、运行测试套件或评估、读取分数并迭代。
>
> 一个示例提示词：
>
> *"为这个智能体设置一个 Opik 评估，然后改进智能体并在每次更改后重新运行评估，
> 每次向我展示分数。"*