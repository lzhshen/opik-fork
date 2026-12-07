# agent-chat：带服务账号 Key 向 Opik 上报链路数据的范例应用

一个能直接运行的聊天应用。把服务账号的 Key、工作区名和项目名配进去，每轮对话就作为一条 trace 经 OTLP 上报到 Opik，用来验证「应用带 Key 接入」这条路是通的，自己的应用可以照着配。

- 范例应用在系统之外，不属于管理服务或 Opik，也不改动它们。
- 只用离线演示模型，不访问任何外部模型服务；对「退货政策是什么？」「发票怎么开」给出固定的演示回答，其他输入回显上下文。
- 上报失败（Key 无效、只读服务账号、网络不通）时对话照常进行，应用日志里记一条上报被拒或失败的说明，不打印 Key。

## 来源和许可

| 项 | 内容 |
| --- | --- |
| 上游项目 | [agentscope-ai/agentscope-java](https://github.com/agentscope-ai/agentscope-java) 的 `agentscope-examples/agents/agentscope-chat` |
| 使用的版本 | 标签 `v2.1.0-BETA1`（提交 `5451c73abe47053340683a1cc6d67b290b056648`） |
| 直接来源 | `Langfuse-PaaS/simulator/agent-chat`（同一上游示例为 Langfuse 做的改编），本目录在它的基础上改为向 Opik 上报 |
| 许可 | Apache-2.0，许可全文见本目录的 `LICENSE`；上游文件的许可头原样保留 |

上游的示例说明原样保存在 `UPSTREAM_README_zh.md`。

## 相对上游的改动

改过的上游文件里都有「改动（相对上游）」字样的注释；新增文件的文件头写明不是上游代码。

| 文件 | 改动 |
| --- | --- |
| `pom.xml` | 去掉上游父 pom，改成只依赖 Maven 中央仓库已发布构件的独立工程；去掉 dashscope 模型模块；加 OpenTelemetry SDK 和 OTLP 导出器；补上父 pom 里的 `-parameters` 编译参数；加 Spring Boot 测试依赖和解析 OTLP 请求用的 `opentelemetry-proto`（仅测试） |
| `ChatApplication.java` | 只用离线演示模型 `DemoChatModel`；新增追踪装配，读取下文的四项 Opik 配置 |
| `ChatSessions.java` | 构造函数可传入中间件，用来挂追踪 |
| `DemoChatModel.java` | 对「退货」「发票」两类问题给出固定的中文演示回答 |
| `application.properties` | 新增 Opik 的 OTLP 接收地址、Key、工作区名、项目名四项配置和服务名 |
| `static/index.html` | 「试一试」一栏增加「退货政策」「开发票」两个示例问题，说明文字按本范例改写 |
| `Telemetry.java`（新增） | 应用自己持有的 OpenTelemetry SDK，经 `OtlpHttpSpanExporter` 上报到 Opik，请求头带 Key、工作区名和项目名；上报被拒或失败时记日志（不带 Key）；未配置接收地址时不上报 |
| `SpanContentMiddleware.java`（新增） | 往上游追踪中间件创建的 span 里补内容：根 span 写本轮输入 `input`、回答 `output` 和会话 `gen_ai.conversation.id`；模型调用 span 写发给模型的消息和模型输出；工具 span 写参数和结果 |
| `run.sh`（新增） | 构建、启动（等页面就绪）、停止（等进程退出） |
| 测试（新增） | `TraceReportingTest`、`NoReportingTest` 及其辅助类：用本地 OTLP 接收桩验证上报的请求头和 span |

相对 `Langfuse-PaaS/simulator/agent-chat` 还去掉了：真实模型（OpenAI 兼容接口）和订单查询工具、跑实验用的 `Experiment*` 三个类、第二个导出地址（mirror）、Langfuse 的地址和密钥配置。

## 前提

JDK 17 和 Maven。Homebrew 装的 `openjdk@17` 不在 PATH 上时，`run.sh` 会自己找 `/opt/homebrew/opt/openjdk@17`。

## 配置

全部用环境变量，在 `run.sh start` 之前设置。

| 环境变量 | 说明 | 示例 |
| --- | --- | --- |
| `OPIK_OTLP_ENDPOINT` | Opik 的 OTLP 接收地址（完整的 traces 地址）。为空时不上报 | `http://localhost:5173/api/v1/private/otel/v1/traces` |
| `OPIK_API_KEY` | 服务账号的 Key，原样放进 `Authorization` 请求头（不加 `Bearer`） | 管理者生成 Key 时页面上只显示一次的那串 |
| `OPIK_WORKSPACE` | 工作区名，放进 `Comet-Workspace` 请求头 | `rd-agent-platform` |
| `OPIK_PROJECT_NAME` | 项目名，放进 `projectName` 请求头；项目不存在时 Opik 自动创建 | `agent-chat` |
| `CHAT_PORT` | 聊天页面的端口，默认 `8087` | `8087` |
| `CHAT_RUN_DIR` | 进程号、日志和会话数据所在目录，默认本目录下的 `.run/`；同时跑几个实例时各给一个 | `/tmp/agent-chat-1` |

Key 要用工作区里「读写（Write）」服务账号的；「只读（Read）」服务账号的 Key 上报会被 Opik 拒绝（HTTP 403）。Key 属于机密，不要写进代码、文档或提交记录，用环境变量传入。

本地企业栈（`enterprise/deploy/up.sh`）的访问地址用 `enterprise/deploy/url.sh` 查，接收地址是它后面接 `/api/v1/private/otel/v1/traces`。例如在仓库根目录：

```bash
export OPIK_OTLP_ENDPOINT="$(enterprise/deploy/url.sh)/api/v1/private/otel/v1/traces"
export OPIK_API_KEY='<服务账号 agent-chat-dev 的 Key>'
export OPIK_WORKSPACE=rd-agent-platform
export OPIK_PROJECT_NAME=agent-chat
```

## 构建、启动和停止

以下命令都在仓库根目录执行。

构建：

```bash
enterprise/examples/agent-chat/run.sh build
```

启动（后台运行，页面能打开才返回，并打印上报地址）：

```bash
enterprise/examples/agent-chat/run.sh start
```

停止（等进程退出才返回）：

```bash
enterprise/examples/agent-chat/run.sh stop
```

`run.sh status` 查看是否在运行。日志在运行目录的 `agent-chat.log`，启动时第一行说明上报到哪里（或「未配置 Opik 的 OTLP 接收地址，不上报链路数据。」）。

## 试一下

1. 打开 http://127.0.0.1:8087 ，点「退货政策」发送「退货政策是什么？」，再在同一个会话里点「开发票」发送「发票怎么开」。
2. 在 Opik 里进入工作区 `rd-agent-platform` 的项目 `agent-chat`：
   - 「日志（Traces）」里每轮对话一条 trace，输入是用户的问题，输出是模型的回答；trace 里有模型调用（`llm` 类型）的 span。
   - 「会话（Threads）」里两轮对话归在同一个会话下，会话 ID 就是聊天页面左侧的会话 ID。
3. 换成只读服务账号（如 `support-agent-prod`）的 Key 重启后再发一轮：对话照常回答，日志里出现 `Opik 上报被拒：HTTP 403 …`，项目里没有新增 trace。

## 上报的内容

每轮对话是一条 trace，span 由 AgentScope 的 `OtelTracingMiddleware` 创建，`SpanContentMiddleware` 补内容：

| span | Opik 里的类型 | 写入的属性 |
| --- | --- | --- |
| `invoke_agent Session Chat`（根 span，即 trace） | general | `input`（本轮问题）、`output`（回答）、`gen_ai.conversation.id`（会话 ID，Opik 据此归入同一会话） |
| `chat demo`（模型调用） | llm | `gen_ai.request.model`、`gen_ai.input.messages`、`gen_ai.output.messages` 等 |
| `execute_tool …`（工具调用，只在演示的多步执行里出现） | tool | `gen_ai.tool.call.arguments`、`gen_ai.tool.call.result` |

在 Opik 2.4.0 上实测（`enterprise/e2e/tests/agent-chat-ingestion.spec.ts`）：trace 的输入是 `{"input": "<问题>", …}`，其余根 span 属性（会话 ID、用户 ID 等）也一并归在输入里；输出是 `{"output": "<回答>"}`；「会话」视图一行显示首条问题、末条回答，消息数按每轮一问一答计（两轮为 4）。

## 测试

```bash
cd enterprise/examples/agent-chat && mvn -B test
```

`TraceReportingTest` 和 `NoReportingTest` 在随机端口启动应用，并用本地 OTLP 接收桩代替 Opik，验证请求头、span 结构、被拒时的日志和未配置时零上报。真实企业栈上的端到端验收见 `enterprise/e2e/tests/agent-chat-*.spec.ts`。
