> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# MCP 工具参考

你的助手拥有五个工具，并由它自行在其中选择。你从不手动调用它们——本页的
作用是让你了解它可以调用哪些工具。

| 工具         | 你的助手用它做什么                                                                        |
| ------------ | ------------------------------------------------------------------------------------------------ |
| `read`       | 按 id、名称或 `opik://` URI 获取单个对象。                                                       |
| `list`       | 带筛选、排序和时间窗口，分页浏览多个对象。                                                       |
| `write`      | 创建与标注：Trace、Span、分数、评论、提示词版本、测试套件、实验。                                 |
| `schema`     | 查询写入所需的准确 payload 结构，或列表的筛选与排序词表。                                         |
| `read_skill` | 按需加载某个 Opik skill，适用于 skill 包未安装在客户端中的情况。                                  |

## 它可以读取什么

`read` 获取单个实体，其中若干实体会内联返回其子对象，因此通常一次调用就够：

| 实体                                  | 返回内容                                      |
| ------------------------------------- | --------------------------------------------- |
| `trace`                               | Trace 及其 Span 树                            |
| `span`                                | 单个 Span                                     |
| `thread`                              | 线程及其消息                                  |
| `prompt`                              | 提示词及其版本                                |
| `project`、`experiment`、`test_suite` | 实体本身                                      |
| 诊断问题（Diagnostics issue）         | 该问题、其详情，以及示例 trace id             |

`project`、`experiment`、`prompt` 和 `test_suite` 既可按键获取，也可按名称获取，
因此你的助手无需 UUID 即可开始。Trace、Span 和线程可以直接粘贴 Opik URL。

`list` 覆盖上述实体，外加测试套件条目和提示词版本。Trace、Span、线程和实验还支持
筛选与排序——按名称、状态、反馈分数、token 用量、时长或时间窗口——这正是你的助手
一次调用就能回答「昨天最慢的失败 trace」的方式。

## 它可以写入什么

一个工具 `write` 覆盖所有变更：

| 领域        | 操作                                                                               |
| ----------- | ---------------------------------------------------------------------------------- |
| 跟踪        | 创建和更新 Trace，创建 Span                                                        |
| 标注        | 为 Trace、Span 或线程附加反馈分数与评论                                            |
| 提示词      | 保存新的提示词版本                                                                 |
| 评估        | 创建测试套件并 upsert 其条目；创建实验及实验条目                                   |
| 线程        | 打开和关闭线程                                                                     |
| 诊断        | 启用或触发扫描；解决、关闭或重新打开问题                                           |

> **注意**
>
> **任何内容都无法删除。** 工具接口中没有任何实体提供删除操作。`write` 还接受
> `dry_run` 标志，它会在不向你的工作区发送任何内容的情况下校验 payload 和你的权限。

## 随附的 skill

端到端运行一次评估是 skill 的职责，而不是工具的职责：skill 驱动 Opik SDK，MCP 工具
则记录和读取结果。这就是 `uvx opik mcp configure` 会同时安装两者的原因。你的助手
选择它们的方式与选择工具相同：

| Skill             | 何时使用                                                                 |
| ----------------- | ------------------------------------------------------------------------ |
| `opik-instrument` | 「添加 Opik 跟踪」、「为我的代码加埋点」、「跟踪我的智能体」              |
| `opik-evaluate`   | 度量或改进质量——评估、评审、指标                                         |
| `opik-diagnose`   | 「生产环境出了什么问题」、「给我的智能体做分诊」                          |
| `opik-explain`    | 「这个 Trace 为什么失败」、「我的智能体为什么慢」                          |
| `opik`            | SDK 参考查询：Span 类型、元数据、flush、提示词版本管理                    |

## 自行查看 payload

向你的助手说 **「show me the schema for trace.create」**，它就会调用
`schema` 并向你展示 JSON Schema 和示例。
[服务端 README](https://github.com/comet-ml/opik-mcp#tools) 列出了所有
操作名称。