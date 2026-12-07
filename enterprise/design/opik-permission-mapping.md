# Opik 权限名与管理服务的对照（已确认）

> - **用途**：Opik 后端每个请求都回调管理服务问放不放行。这份文件定下三件事：权限的名字有哪些；四个内置角色各有哪些；回调里没带权限名的接口怎样判。它是 PRD 原待确认问题 Q11、Q12 的定论。
> - **状态**：已确认（2026-12-04，第 10 轮对齐）。还要实测的单独列在第八节。
> - **依据**：Opik 基线 2.4.0（提交 `07eff64ca`）的代码；2026-12-04 在本机 2.4.0 上的实测；[决策记录](../decisions.md) D32 到 D38。
> - **和上一版的关系**：上一版（草稿）把 Opik 的 38 个权限项翻译成我们自己的 23 项。这一版不再翻译，直接用 Opik 的名字，原因见决策记录 D32。

## 先看结论

- **权限的名字直接用 Opik 的。** 共 43 个：Opik 的 38 个，加管理服务自己补的 5 个。当前在用 41 个，分属 16 个对象。
- **角色是一组权限名。** 四个内置角色：管理 41 项，读写 37 项，只读 10 项，标注 4 项。
- **Opik 每个请求都会回调**，区别只在带不带权限名。带了名字的，管理服务直接查这个人的角色里有没有。
- **124 个接口回调时不带名字**，合并同地址后是 105 个地址。管理服务用一张地址表来认：39 个地址需要某个权限名，66 个地址是成员即可，**表里没有的地址一律拒绝**。
- **不改 Opik 源码。** 只改两个部署配置：打开鉴权；把带 Key 请求的鉴权缓存设为 0。
- **有一类已知例外**：5 个地址上「看」和「改」共用一个地址，回调里又没有请求方法，分不开，所以成员能通过接口改，见 3.3。

## 一、权限名目录

「来源」一列：Opik 表示 Opik 后端的 `WorkspaceUserPermission` 里有这个名字；自有表示 Opik 后端没有、由管理服务自己加。「谁有」一列：管 = 管理，写 = 读写，标 = 标注，读 = 只读。平台管理员按「管理」计算。

| 分组 | 对象 | 显示名 | 权限名 | 来源 | 谁有 |
|---|---|---|---|---|---|
| 可观测 | 项目与 trace 数据 | 查看项目与 trace 数据 | `project_data_view` | Opik | 管 写 标 读 |
| 可观测 | 项目与 trace 数据 | 创建项目 | `project_create` | Opik | 管 写 |
| 可观测 | 项目与 trace 数据 | 删除项目 | `project_delete` | Opik | 管 写 |
| 可观测 | Trace、Span、会话 | 上报 trace、span、会话 | `trace_span_thread_log` | Opik | 管 写 |
| 可观测 | Trace、Span、会话 | 打分和评论 | `trace_span_thread_annotate` | Opik | 管 写 标 |
| 可观测 | Trace、Span、会话 | 删除 trace 和会话 | `trace_delete` | Opik | 管 写 |
| 可观测 | 仪表盘 | 查看仪表盘 | `dashboard_view` | Opik | 管 写 读 |
| 可观测 | 仪表盘 | 创建仪表盘 | `dashboard_create` | Opik | 管 写 |
| 可观测 | 仪表盘 | 编辑仪表盘 | `dashboard_edit` | Opik | 管 写 |
| 可观测 | 仪表盘 | 删除仪表盘 | `dashboard_delete` | Opik | 管 写 |
| 可观测 | 生成式界面 | 查看生成式界面 | `generative_ui_view` | Opik | 管 写 读 |
| 可观测 | 生成式界面 | 创建生成式界面 | `generative_ui_create` | Opik | 管 写 |
| 可观测 | 生成式界面 | 编辑生成式界面 | `generative_ui_edit` | Opik | 管 写 |
| 可观测 | 生成式界面 | 删除生成式界面 | `generative_ui_delete` | Opik | 管 写 |
| 开发 | 提示词 | 查看提示词 | `prompt_view` | Opik | 管 写 读 |
| 开发 | 提示词 | 创建提示词 | `prompt_create` | Opik | 管 写 |
| 开发 | 提示词 | 编辑提示词 | `prompt_edit` | Opik | 管 写 |
| 开发 | 提示词 | 删除提示词 | `prompt_delete` | Opik | 管 写 |
| 开发 | 调试台 | 使用调试台 | `playground_use` | 自有 | 管 写 |
| 开发 | 优化任务 | 查看优化任务 | `optimization_run_view` | Opik | 管 写 读 |
| 开发 | 优化任务 | 创建和运行优化任务 | `optimization_studio_use` | Opik | 管 写 |
| 开发 | 优化任务 | 删除优化任务 | `optimization_run_delete` | Opik | 管 写 |
| 评测 | 数据集 | 查看数据集 | `dataset_view` | Opik | 管 写 读 |
| 评测 | 数据集 | 创建数据集 | `dataset_create` | Opik | 管 写 |
| 评测 | 数据集 | 编辑数据集 | `dataset_edit` | Opik | 管 写 |
| 评测 | 数据集 | 删除数据集 | `dataset_delete` | Opik | 管 写 |
| 评测 | 实验 | 查看实验 | `experiment_view` | Opik | 管 写 读 |
| 评测 | 实验 | 创建实验（含修改和删除） | `experiment_create` | Opik | 管 写 |
| 评测 | 标注队列 | 查看标注队列 | `annotation_queue_view` | Opik | 管 写 标 读 |
| 评测 | 标注队列 | 创建标注队列 | `annotation_queue_create` | Opik | 管 写 |
| 评测 | 标注队列 | 编辑标注队列 | `annotation_queue_edit` | Opik | 管 写 |
| 评测 | 标注队列 | 删除标注队列 | `annotation_queue_delete` | Opik | 管 写 |
| 评测 | 标注队列 | 往队列里加条目、锁定条目 | `annotation_queue_annotate` | Opik | 管 写 标 |
| 生产 | 在线评测规则 | 查看在线评测规则 | `online_evaluation_rule_view` | 自有，只管页面 | 管 写 读 |
| 生产 | 在线评测规则 | 管理在线评测规则（含手动触发） | `online_evaluation_rule_update` | Opik | 管 写 |
| 生产 | 告警 | 查看告警 | `alert_view` | 自有，只管页面 | 管 写 读 |
| 生产 | 告警 | 管理告警 | `alert_update` | Opik | 管 写 |
| 工作区管理 | 工作区配置 | 配置工作区 | `workspace_settings_configure` | Opik | 管 |
| 工作区管理 | AI 供应商 | 配置 AI 供应商 | `ai_provider_update` | Opik | 管 |
| 工作区管理 | 成员与角色 | 管理成员与角色 | `member_manage` | 自有 | 管 |
| 工作区管理 | 服务账号 | 管理服务账号 | `service_account_manage` | 自有 | 管 |

要点：

- **粒度是「对象 × 动作」**，由 Opik 决定。仪表盘、提示词、数据集、生成式界面四个动作各一个名字；实验只有两个，创建里含修改和删除；工作区配置、AI 供应商各一个。
- **读取 trace、span、会话没有单独的名字**：是成员就能读，见第三节。`project_data_view` 管的是项目列表和详情、指标、报告、智能洞察、分析查询。
- **`annotation_queue_annotate` 管的不是打分**。它管往队列里加条目、锁定条目、看谁锁了。打分和评论，不管在不在队列里，走的都是 `trace_span_thread_annotate`（实测）。所以「只读」两项都没有，不能标注。
- **`workspace_settings_configure` 管得宽**：工作区配置、护栏模型和策略的增删改，加上地址表里对到它的反馈定义批量删除、环境批量删除、数据保留规则。
- **自有的 5 个**：`member_manage`、`service_account_manage` 管的是管理服务自己的接口。`playground_use` 靠地址表对到调用大模型和本地运行器的接口上。`online_evaluation_rule_view`、`alert_view` 只决定页面显不显示，接口上是成员就能读；名字沿用 Opik 前端 Comet 插件里已有的叫法。
- **一个接口声明了两个名字时，两个都要有**。基线里有 9 个这样的接口，Opik 自己的缓存也是全部命中才算有。

**没有启用的 2 个**，目录里有，但不给任何角色，也不在角色页显示：

| 权限名 | 管什么 | 为什么不启用 |
|---|---|---|
| `original_data_view` | 看未脱敏的原始数据 | 只有打开读取时脱敏才会用到它，本期不启用脱敏，所有能读的人都看原始数据 |
| `annotation_queue_results_export` | 导出标注结果 | 2.4.0 里没有接口声明它。前端的导出是把 trace 列表重新读一遍在浏览器里生成的 |

## 二、四个内置角色

| 角色 | 项数 | 定义 |
|---|---|---|
| 管理 Manage | 41 | 全部在用的权限名 |
| 读写 Write | 37 | 除「工作区管理」分组 4 项之外的全部 |
| 只读 Read | 10 | 全部查看项：`project_data_view`、`dashboard_view`、`generative_ui_view`、`prompt_view`、`optimization_run_view`、`dataset_view`、`experiment_view`、`annotation_queue_view`、`online_evaluation_rule_view`、`alert_view` |
| 标注 Annotate | 4 | `project_data_view`、`trace_span_thread_annotate`、`annotation_queue_view`、`annotation_queue_annotate` |

- 服务账号的角色只能是「只读」或「读写」，用的就是上面这两个角色的定义。
- 「工作区管理」分组的 4 项只属于「管理」，自定义角色不能拥有。
- 自定义角色（P2）：选一个基础角色，在其余 37 项里逐项增减。
- 角色里每一项都是明确列出来的。Opik 升级后新出现的名字不在目录里，对所有角色（含「管理」）都拒绝，直到有人把它加进目录并定下哪些角色有。

和上一版 PRD 矩阵比，角色能做的事只变了两处：

- 「只读」不再能「在队列中标注」（原 Q11）。原因是它根本做不到：队列里打分和直接标注是同一个接口。
- 「管理反馈定义」不再是单独一项，并入「配置工作区」，而且接口上拦不全，见 3.3。

## 三、没带权限名的接口：地址表

基线里 `/v1/private` 下有 324 个接口，200 个带权限名，124 个不带。不带名字的回调里只有工作区名和地址，**没有请求方法**（实测）。管理服务用一张地址表来认，结果只有三种：

| 认出的结果 | 怎样判 | 地址数（接口数） |
|---|---|---|
| 需要某个权限名 | 和带名字的接口一样，查角色里有没有 | 39（45） |
| 是成员即可 | 工作区没归档、他是成员（或 Key 属于这个工作区）就放行 | 66（79） |
| 认不出 | 拒绝 | 表外的全部 |

原则：

- **读，是成员就能读。** 没带名字的读接口不设限制。
- **要紧的写，对到一个权限名上。** 就是替 Opik 把它漏写的声明补在我们这边。
- **读和写共用一个地址、又都没带名字时分不开**，只能整个地址选一边，见 3.3。

### 3.1 需要权限名的 39 个地址

| 对到的权限名 | 地址（省略 `/v1/private` 前缀） | 说明 |
|---|---|---|
| `trace_span_thread_log` | `/otel/v1/traces` | OTLP 上报。不拦的话只读 Key 能写入（实测） |
| `trace_span_thread_log` | `/attachment/upload-start`、`/attachment/upload-complete`、`/attachment/upload` | 上传附件 |
| `trace_span_thread_log` | `/guardrails`、`/guardrails/validations` | 应用运行时写入护栏结果、做护栏检查 |
| `trace_delete` | `/traces/threads/delete` | 删除会话 |
| `trace_delete` | `/attachment/delete` | 删除附件 |
| `project_create` | `/projects/{id}` | 修改项目。这个地址上查看和删除都带了名字，不带名字的只剩修改 |
| `playground_use` | `/chat/completions` | 调用大模型，花的是工作区配置的密钥 |
| `playground_use` | `/local-runners` 下的 16 个地址、`/pairing` 下的 2 个地址 | 本地运行器和配对，给 Agent 调试台用。读写共用地址，整组按调试台算 |
| `ai_provider_update` | `/ollama/models`、`/ollama/test-connection` | 配置 AI 供应商时测试 Ollama 连接。后端会去连用户填的地址 |
| `workspace_settings_configure` | `/retention/rules`、`/retention/rules/{id}` | 数据保留规则，会自动删数据。查看也只给管理 |
| `workspace_settings_configure` | `/feedback-definitions/delete`、`/environments/delete` | 批量删除反馈定义、批量删除环境 |
| `experiment_create` | `/assertion-results` | SDK 写入断言结果 |
| `prompt_edit` | `/agent-configs/blueprints`、`/agent-configs/blueprints/environments`、`/agent-configs/blueprints/projects/{id}/masks/{id}`、`/agent-configs/blueprints/remove-keys` | Agent 配置蓝图的创建和修改 |

### 3.2 是成员即可的 66 个地址

| 一组 | 地址数 | 内容 |
|---|---|---|
| 读 trace、span、会话 | 20 | 列表、搜索、详情、统计、评论、反馈分数名 |
| 工作区的指标和成本 | 4 | `/workspaces/metrics`、`/workspaces/costs` 及其汇总 |
| 附件 | 2 | 列表、下载 |
| 在线评测规则和告警的查看 | 8 | 含项目下的告警列表。页面显不显示由 `online_evaluation_rule_view`、`alert_view` 决定 |
| 配置类的查看 | 16 | 反馈定义、环境、工作区配置、护栏模型和策略、AI 供应商密钥（读出来是打了码的）、大模型清单 |
| Agent 配置蓝图的查看 | 6 | 应用运行时要读 |
| 智能洞察的问题 | 2 | 查看和上报 |
| 项目下的提示词列表 | 1 | |
| 界面运转用的 | 7 | 功能开关、欢迎向导、助手状态、失败上报、取自己的权限、认证自检（2 个） |

完整的 105 个地址由脚本从 Opik 代码里扫出来，实现时放在代码的地址表里，不在这里逐行抄。

### 3.3 已知例外：成员能通过接口写

下面这些地址上，读和写共用一个地址，而且都不带权限名。读必须对所有成员开放，所以写也跟着开放了。页面上没有权限的人看不到修改按钮，但直接调接口能改。带 Key 的请求同样如此。

| 地址 | 能做的写操作 | 为什么读不能关 |
|---|---|---|
| `/feedback-definitions`、`/feedback-definitions/{id}` | 创建、修改、单个删除反馈定义 | 标注时要读反馈定义 |
| `/environments`、`/environments/{id}` | 创建、修改环境 | 筛选和上报时要读环境 |
| `/agent-configs/blueprints/environments/{env}/projects/{id}` | 指定或取消某个环境用哪个蓝图 | 应用运行时按环境读蓝图 |
| `/agent-insights/issues`、`/report-failures`、`/welcome-wizard`、`/ollie/state` | 上报问题和失败、提交欢迎向导、保存助手状态 | 界面运转用的，不涉及业务数据 |

这违反了 PRD 不变式「界面上看不到的操作，接口同样拒绝」，规则 1 里已经写成例外。要根治只有两条路：改 Opik 源码给这些接口补声明，或者在 Opik 前面加一层能看到请求方法的网关。前三行改的是打分项名称、环境标签这类配置，不丢数据、不花钱，所以这一期接受（决策记录 D36）。

另外 `DELETE /spans/{id}` 和读 span 详情共用地址，但它在 2.4.0 里没有实现，直接返回 501（实测），不构成缺口。

## 四、事实从哪来

| 事实 | 怎样得到的 |
|---|---|
| 353 个接口，200 个声明了权限名；`/v1/private` 下 324 个，124 个没声明 | 脚本扫基线代码 |
| 回调只带工作区名、地址、权限名列表，没有请求方法 | 读代码，实测确认：对同一地址发 GET 和 DELETE，收到的回调一模一样 |
| 带 Key 的请求，只要有一次放行，5 秒内这把 Key 发往不带名字的接口都不再回调 | 读代码，实测确认：只读 Key 读一次 trace 后立刻走 OTLP 上报，写入成功，管理服务没被问到 |
| 把 `AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC` 设为 0 后每个请求都回调 | 读代码，实测确认 |
| 带名字的接口不受缓存影响 | 读代码，实测确认：只读 Key 打分仍被问到并被拒 |
| 带会话的请求不缓存 | 读代码，实测确认 |
| 每个请求回调两次，内容相同（带会话和带 Key 都是） | 实测现象，原因没有找到 |
| 队列里打分、评论调的是 `PUT /traces/{id}/feedback-scores`、`POST /traces/{id}/comments`，请求里没有队列信息 | 读前端代码，在浏览器里实测确认 |
| `DELETE /spans/{id}` 返回 501 | 读代码，实测确认 |
| 凭证无效的人访问「公开可见」名单里的读接口，Opik 会再来问一次工作区标识；假管理服务答了标识时，调用方最后得到 404；名单外的接口得到 401 | 读代码，实测确认 |
| AI 供应商密钥读出来是打了码的 | 读代码 |
| Comet 企业版对不带名字的接口：靠「是不是成员」一层，加前端隐藏页面 | 读提交历史和前端代码。Comet 的管理服务是闭源的，它会不会再按地址判一次，不知道 |
| Opik 的权限声明是 2026 年 2 月起按优先级分批加上去的，还在继续 | 读提交历史 |

实测环境：本机 Opik 2.4.0，另起一个打开鉴权的临时后端，接到一个只记录回调并按规则答复的假管理服务上。

## 五、部署要求

| 配置项 | 值 | 为什么 |
|---|---|---|
| `AUTH_ENABLED` | `true` | 打开鉴权 |
| `REACT_SERVICE_URL` | 管理服务的地址 | 回调的去向 |
| `AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC` | `0` | 不设的话地址表对带 Key 的请求有 5 秒的洞 |

代价：带 Key 的请求每次都回调，而且是两次。管理服务先不加缓存，压测不够时再加「这把 Key 是谁」的短缓存；缓存里只存身份，放不放行每次都重新判。

## 六、前端的权限开关

Opik 前端不认权限名，认的是插件交给它的 34 个开关。企业插件用当前这个人的权限名算出它们，基本是一对一：

| 开关 | 来自 |
|---|---|
| `canViewProjectData`、`canCreateProjects`、`canDeleteProjects` | `project_data_view`、`project_create`、`project_delete` |
| `canLogTraceSpanThread`、`canAnnotateTraceSpanThread`、`canDeleteTraces` | `trace_span_thread_log`、`trace_span_thread_annotate`、`trace_delete` |
| `canViewDashboards`、`canCreateDashboards`、`canEditDashboards`、`canDeleteDashboards` | `dashboard_*` 四项 |
| `canViewPrompts`、`canCreatePrompts`、`canEditPrompts`、`canDeletePrompts` | `prompt_*` 四项 |
| `canViewDatasets`、`canCreateDatasets`、`canEditDatasets`、`canDeleteDatasets` | `dataset_*` 四项 |
| `canViewExperiments`、`canCreateExperiments` | `experiment_view`、`experiment_create` |
| `canCreateAnnotationQueues`、`canEditAnnotationQueues`、`canDeleteAnnotationQueues` | `annotation_queue_create`、`annotation_queue_edit`、`annotation_queue_delete` |
| `canViewOptimizationRuns`、`canUseOptimizationStudio`、`canDeleteOptimizationRuns` | `optimization_run_view`、`optimization_studio_use`、`optimization_run_delete` |
| `canUsePlayground`、`canViewAgentPlayground` | `playground_use` |
| `canViewOnlineEvaluationRules`、`canUpdateOnlineEvaluationRules` | `online_evaluation_rule_view`、`online_evaluation_rule_update` |
| `canViewAlerts`、`canUpdateAlerts` | `alert_view`、`alert_update` |
| `canConfigureWorkspaceSettings`、`canUpdateAIProviders` | `workspace_settings_configure`、`ai_provider_update` |

标注队列的查看和加条目、生成式界面，前端没有对应的开关。

## 七、升级 Opik 时怎样核对

用一条测试守住，放在管理服务的测试里：

1. 把新版本的全部接口重新扫一遍，得到「权限名清单」和「不带名字的地址清单（含方法）」。
2. 断言每个权限名都在目录里，每个不带名字的地址都在地址表里，而且方法和表里记的一致。
3. 有多出来的就失败。处理办法是把它加进目录或地址表，并定下哪些角色有。

第 2 步里核对方法，是为了抓「在已有地址上新增一种方法」。回调里没有方法，这种变化运行时发现不了。

## 八、待实测项

读代码和单点实测定不下来的，在 EN-01、EN-03 里实测。实测结果和这里不一致时改这份文件。

| 事项 | 现在按什么做 | 不一致时的后果 |
|---|---|---|
| 四个角色各自打开 Opik 原有页面，有没有页面因为地址表拒绝而报错 | 按第三节 | 把相应地址从「需要权限名」改为「是成员即可」，或反过来 |
| 本地运行器和配对整组按 `playground_use` | 前端只有 Agent 调试台调它们（读代码）；`opik connect` 命令用什么凭据没有实测 | 没有调试台权限的页面如果也要读运行器状态，把读的那几个地址放开 |
| `/projects/{id}` 不带名字的请求只可能是修改 | 读代码得来 | 无 |
| Agent 配置蓝图的写对到 `prompt_edit` | 内置角色下对到哪个写权限结果都一样；做自定义角色前再细看 | 换一个权限名 |
| 「只读」在标注队列页上还能不能看到「开始标注」 | 前端没有对应的开关，可能看得到但保存时被拒 | 在插件里把入口隐藏 |
| 每个请求回调两次 | 当作事实，按两次估算负载 | 无 |
| 「公开可见」回退的返回码 | 管理服务对「再问一次工作区标识」一律答 400，不让 Opik 走公开读取。按代码推，非成员访问这二十来个读接口得到 400，不是 403；实测过的是答了标识的情形（得到 404）。**EN-01 实测（Opik 2.4.0，管理服务一律拒绝）**：不带凭据请求 `GET /v1/private/projects`，不带工作区头得 403，`default` 工作区得 401，其他工作区名得 400（管理服务答 400 后 Opik 原样拒绝，不返回任何项目），与按代码推的一致 | 验收里这类接口的返回码按实测改 |

## 九、最初五个问题的定论

| 最初要定的 | 定论 |
|---|---|
| 第一节对得上的 29 个 | 不再翻译。每个名字本身就是一项权限，谁有见第一节 |
| Opik 多出来的 9 个 | 同上。7 个按角色定义给：删除类给管理和读写，查看类再加只读；2 个不启用 |
| 把握写「小」的几行 | 都有定论，见 3.1、3.2；还要实测的见第八节 |
| 「只读可以在队列中标注但不能直接标注」 | 做不到，只读两样都不能 |
| 认不出的权限名和地址一律拒绝 | 同意。新出现的地址在加进地址表之前不可用 |
