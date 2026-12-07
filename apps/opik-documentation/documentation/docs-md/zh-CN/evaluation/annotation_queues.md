> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 标注队列

你的支持负责人、律师或医生知道智能体什么时候做错了。标注队列为他们提供一份需要标注的 Trace 或线程清单，
并以符合他们判断方式的视图展示每一项。他们的标注会以反馈分数的形式落到 Trace 上，可用于对齐你的 LLM 评审
并构建测试套件。

## 创建队列

打开你的项目，进入 **Annotation queues** 并点击 **Create queue**。为它命名，选择它承载的内容
（Trace 或线程），并写下标注者在开始前需要阅读的说明。

![队列创建侧栏，包含说明、反馈分数、标注者设置和自动化](../../_assets/images/c2b920c98dd8-9eafc2afec78ba1c9e1f7b0c7ce3c73725512d3d99a8b3972f6e7a950e600734.webp)

然后设置：

* **反馈分数**：标注者为每一项填写的内容。它们是工作区级的
  [反馈定义](../administration/workspace-settings/feedback_definitions.md)，因此请先创建。对决策使用分类
  （Correct、Too generous、Should escalate），对回复语气这类评分使用数字。
  少量且描述清晰的分数比一长串分数能得到更好的标注。
* **每项标注者人数**：在某一项完成之前需要多少人给它打分。快速过一遍可保持为 1。当你需要专家之间达成一致时
  （例如对齐评审），请使用 2 或更多。
* **锁定超时**：标注者的评审槽位保持预留多长时间。超时后，另一位标注者可以占用该槽位。
  如果队列要求每项有多位标注者，他们可以使用各自的槽位同时评审同一项。当评审某项耗时更长时，请调高该超时。
* **自动化**：当 Trace 或线程匹配过滤器时将其加入队列，例如带 `production` 标签的 Trace 上
  `policy_judge` 分数低于 0.5。参见 [将条目添加到队列](#将条目添加到队列)。

> **注意**
>
> 你也可以让你的编码智能体通过 [Opik MCP server](../prompt_engineering/mcp-server.md) 创建队列。

## 自定义标注者视图

没有自定义视图时，标注者会以代码块形式看到 Trace 的输入、输出和元数据，或以聊天形式看到线程。
用于快速检查尚可，但原始 JSON 会拖慢评审速度并掩盖重点。自定义标注者视图会围绕标注者要做的决策来布局每一项：
邮件紧挨回复、订单紧挨政策、违反规则的数字。

![自定义保修审核视图，展示头灯的覆盖时间线、客户报告、智能体处理结果和政策参考](../../_assets/images/67bdff652824-annotation_queue_warranty_view.png)

视图是一个小型 HTML 页面，Opik 会为队列中的每一项渲染它。评分、评论和导航仍保留在 Opik 自己的面板中，
因此视图只改变条目的呈现方式。

### 使用你的编码智能体

将你的编码智能体连接到 [Opik MCP server](../prompt_engineering/mcp-server.md)（`uvx opik mcp configure`），
然后描述标注者需要看到的内容：

```text wordWrap
Give the "Refund decisions review" queue in my Trailhead Support Agent project a custom annotator view: the decision and refund amount up top, the customer email next to the agent reply, the order with how many days since delivery against the return window, and the judge score hidden until the annotator reveals it.
```

智能体会从项目中读取真实 Trace 以了解其形态，编写视图并保存到队列上。它会回复一个指向队列的链接，以及一个
指向你的标注者所用页面的链接。

### 使用 Ollie

在 Opik Cloud 上，[Ollie](../ollie.md) 会在实时预览旁编写和优化视图。打开队列，点击 **Edit**，
然后在 **Annotator view** 区域打开预览。告诉 Ollie 要显示、隐藏或高亮什么。每个版本都会在预览中、
基于队列中的真实条目呈现，然后你再保存。

当视图在某个条目上失败时，预览会提供用 Ollie 修复的选项。

* **Trace 视图**可以使用 Trace 的 `input`、`output`、`metadata`、`tags`、`feedback_scores`、时序、token 用量
  和成本。不包含 Span。
* **线程视图**按顺序获得该线程及其 Trace，每轮一个。
* **评审分数**位于 `feedback_scores` 中。将它们隐藏在 **Reveal** 按钮之后，让标注者先给出自己的裁决。

视图在沙箱中运行，没有网络访问，也不能使用外部脚本、图片或字体，并遵循 Opik 的浅色和深色主题。
如果它在某个条目上失败，Opik 会为该条目显示默认视图，以便标注者继续工作。

## 将条目添加到队列

将 Trace 或线程添加到标注队列主要有两种方式：从日志中选择它们，或设置自动化在它们匹配你的过滤器时添加。

在项目的 **Logs** 页面，选择你希望评审的 Trace 或线程，然后点击
**Add to > Annotation queue**。你也可以在查看单个条目时添加它。

为了让队列在智能体运行期间持续填充，请在创建或编辑队列时开启 **Automation** 并添加
过滤器：与 **Logs** 页面为 Trace 或线程提供的相同过滤器，例如反馈分数、标签、元数据、
成本或错误。例如，`policy_judge` 分数低于 0.5 会将低分条目路由给你的专家。每当条目中与其过滤器读取的内容发生变化时
（例如来自 [在线评估规则](../production/online-evaluation/rules.md) 的新分数），Opik 都会重新检查该条目，
并在它匹配所有过滤器后添加一次。设置 **Cap automatically added items at** 以限制进入队列的工作量。

自动化只考虑你的应用记录的 Trace 和线程，且从它开启的那一刻起。它不会回填更早的条目，也不会重新添加
之前已在队列中的条目；需要时请手动添加。

Trace 在完成后会被检查一次。线程则在增长过程中被检查，因此一旦匹配就会被添加，即使对话尚在进行中，
并且如果之后不再匹配也会保留在队列中。

你也可以[用 SDK 添加条目](#用-sdk-管理队列)。在队列的条目表格中，**Source** 列
显示每一项是如何添加的。

## 评审并给条目打分

打开队列并点击 **Share** 复制给你的标注者的链接。标注者必须是你的工作区成员，因此请先
[邀请他们](../administration/workspace-settings/workspace_members.md)。点击 **Annotate** 可
自行处理队列。

标注者阅读说明，然后逐项浏览。对每一项，他们选择反馈分数、添加原因或评论，然后进入下一项。他们完成的条目
会移到 **Processed**，在那里可以返回并修改分数。

## 使用标注改进你的智能体

标注者的分数是 Trace 和线程上的反馈分数，标记为人工。你可以按它们过滤和排序日志，并在仪表盘中绘制它们。
然后将其投入使用：

* **对齐你的 LLM 评审**：将评审的分数与标注者的标签比较，并在意见不一致处修正评审。参见 [评审对齐](judge_alignment.md)。
* **构建测试套件**：将标注者标记的条目转为测试用例，以便你的智能体下一个版本针对它们进行测试。参见 [构建测试套件](building_evaluation_suites.md)。

## 用 SDK 管理队列

Python 和 TypeScript SDK 可以创建、填充、读取和删除队列。自定义标注者视图通过
MCP server 或在 UI 中设置。

### 创建队列

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

queue = client.create_traces_annotation_queue(
    name="Refund decisions review",
    project_name="Trailhead Support Agent",
    instructions="Check each decision against the refund policy.",
    feedback_definition_names=["Refund decision", "Reply tone"],
)

print(f"Created queue: {queue.name} (ID: {queue.id})")
```

**`TypeScript`**

```typescript title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const queue = await client.createTracesAnnotationQueue({
  name: "Refund decisions review",
  projectName: "Trailhead Support Agent",
  instructions: "Check each decision against the refund policy.",
  feedbackDefinitionNames: ["Refund decision", "Reply tone"],
});

console.log(`Created queue: ${queue.name} (ID: ${queue.id})`);
```

### 将 Trace 添加到队列

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

queue = client.get_traces_annotation_queue("queue-id")

# Search for traces and add them to the queue
traces = client.search_traces(
    project_name="Trailhead Support Agent",
    filter_string="feedback_scores.policy_judge < 0.5",
)
queue.add_traces(traces)

# For a single trace, wrap it in a list
single_trace = client.get_trace_content("trace-id")
queue.add_traces([single_trace])
```

**`TypeScript`**

```typescript title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const queue = await client.getTracesAnnotationQueue("queue-id");

// Search for traces and add them to the queue
const traces = await client.searchTraces({
  projectName: "Trailhead Support Agent",
  filterString: "feedback_scores.policy_judge < 0.5",
});
await queue.addTraces(traces);

// For a single trace, wrap it in an array
const singleTrace = await client.api.traces.getTraceById("trace-id");
await queue.addTraces([singleTrace]);
```

### 读取队列条目

`get_items()` 返回队列中的 Trace（对于线程队列则为线程）。

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

queue = client.get_traces_annotation_queue("queue-id")
for trace in queue.get_items():
    print(trace.id, trace.name)

# For a threads queue, get_items() returns the threads
thread_queue = client.get_threads_annotation_queue("thread-queue-id")
threads = thread_queue.get_items()
```

**`TypeScript`**

```typescript title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const queue = await client.getTracesAnnotationQueue("queue-id");
for (const trace of await queue.getItems()) {
  console.log(trace.id, trace.name);
}

// For a threads queue, getItems() returns the threads
const threadQueue = await client.getThreadsAnnotationQueue("thread-queue-id");
const threads = await threadQueue.getItems();
```

### 处理线程队列

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

thread_queue = client.create_threads_annotation_queue(
    name="Thread review",
    project_name="Trailhead Support Agent",
    instructions="Did the agent solve the customer's problem?",
)

threads_client = client.get_threads_client()
threads = threads_client.search_threads(
    project_name="Trailhead Support Agent",
    filter_string='tags contains "escalated"',
)
thread_queue.add_threads(threads)
```

**`TypeScript`**

```typescript title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const threadQueue = await client.createThreadsAnnotationQueue({
  name: "Thread review",
  projectName: "Trailhead Support Agent",
  instructions: "Did the agent solve the customer's problem?",
});

const threads = await client.searchThreads({
  projectName: "Trailhead Support Agent",
  filterString: 'tags contains "escalated"',
});
await threadQueue.addThreads(threads);
```

### 更新、列出和删除队列

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

queue = client.get_traces_annotation_queue("queue-id")
queue.update(instructions="Check the decision and the tone of the reply.")

# Remove traces from the queue
fast_traces = client.search_traces(
    project_name="Trailhead Support Agent",
    filter_string="duration < 10",
)
queue.remove_traces(fast_traces)

# List the project's queues
for q in client.get_traces_annotation_queues(project_name="Trailhead Support Agent"):
    print(q.name, q.items_count)

for q in client.get_threads_annotation_queues(project_name="Trailhead Support Agent"):
    print(q.name, q.items_count)

queue.delete()
```

**`TypeScript`**

```typescript title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const queue = await client.getTracesAnnotationQueue("queue-id");
await queue.update({
  instructions: "Check the decision and the tone of the reply.",
});

// Remove traces from the queue
const fastTraces = await client.searchTraces({
  projectName: "Trailhead Support Agent",
  filterString: "duration < 10",
});
await queue.removeTraces(fastTraces);

// List the project's queues
const tracesQueues = await client.getTracesAnnotationQueues({
  projectName: "Trailhead Support Agent",
});
for (const q of tracesQueues) {
  console.log(q.name);
}

const threadsQueues = await client.getThreadsAnnotationQueues({
  projectName: "Trailhead Support Agent",
});
for (const q of threadsQueues) {
  console.log(q.name);
}

await queue.delete();
```

## 后续步骤

* [Opik MCP server](../prompt_engineering/mcp-server.md)：将你的编码智能体连接到 Opik。
* [评审对齐](judge_alignment.md)：使用标注者的标签来改进你的 LLM 评审。
* [在线评估规则](../production/online-evaluation/rules.md)：为生产 Trace 打分，并将低分送入队列。
* [反馈定义](../administration/workspace-settings/feedback_definitions.md)：设置标注者给出的分数。