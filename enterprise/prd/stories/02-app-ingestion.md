# 场景二：应用接入数据 · 用户故事

这一册的故事在主线里的位置见[主文档](../README.md#场景二应用接入数据)。故事的写法和完成定义见[故事约定](README.md)。规则集中在[规则 4 服务账号与 Key](../rules.md#4-服务账号与-key)。

## 服务账号

### US-SA-01 申请服务账号 · P0

> 作为**工作区管理者**，我想要为一个应用申请服务账号并说明用途和所需角色，**以便**应用用一个不绑定任何员工、只在本工作区有效的身份调用 Opik。

- **前置故事**：US-MEM-01（访问管理页的框架）
- **平台能力**：无
- **范围外**：审核（US-SA-02）；生成 Key（US-SA-03）；平台管理员自己创建（US-SA-03）；删除已生效的服务账号（US-SA-05）
- **原型参照**：`pSa()`、`saTable()`；弹窗 `newSa`；动作 `doNewSa`、`withdrawSa`；函数 `needApproval()`

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 服务账号分页的说明和列表
  When 李娜打开「访问管理 → 服务账号」
  Then 页面提示「新建服务账号需要平台管理员审批，通过后才能生成 Key。」
  And 列表有 support-agent-prod、ci-regression-eval、rag-search-prompts
  And 每行显示角色、用途、Key 数、最近使用、状态和申请人

Scenario: 提交申请后进入待审批
  When 李娜点击「申请服务账号」，填写名称 search-eval-ci、角色「读写」、用途「搜索组流水线写入评测结果」并点击「提交申请」
  Then 提示「申请已提交，等待平台管理员审批」
  And 列表新增 search-eval-ci，状态「待审批」，Key 数 0，申请人「李娜」
  And 这一行只有「撤回申请」，没有「管理 Key」

Scenario Outline: 必填项缺失或重名时不能提交
  When 李娜提交申请，<情况>
  Then 提示「<提示>」，列表没有新增

  Examples:
    | 情况                          | 提示               |
    | 名称为空                      | 请输入名称         |
    | 用途说明为空                  | 请填写用途说明     |
    | 名称填 support-agent-prod     | 已存在同名服务账号 |

Scenario: 角色只能选只读或读写
  When 李娜打开申请弹窗
  Then 工作区一栏固定为 rd-agent-platform，不可修改
  And 角色下拉只有「读写」「只读」，默认「只读」

Scenario: 撤回待审批的申请
  Given rag-search-prompts 的状态是「待审批」
  When 李娜点击这一行的「撤回申请」
  Then 提示「申请已撤回」，rag-search-prompts 从列表消失
  And 张伟在管理后台的「服务账号」里也看不到它

Scenario: 待审批的服务账号不能生成 Key
  When 李娜直接请求接口为 rag-search-prompts 新增 Key
  Then 请求被拒，rag-search-prompts 的 Key 数仍为 0

Scenario: 非管理者看不到也调不到
  Given 王磊在 rd-agent-platform 的角色是「读写」
  When 王磊直接请求该工作区的服务账号列表接口
  Then 请求被拒
```

> **待确认**：重名校验见待确认问题 Q6，原型没有这条校验。

### US-SA-02 审核服务账号申请 · P0

> 作为**平台管理员**，我想要在一处看到全平台的服务账号和待审核的申请，核对后通过或驳回，**以便**每个程序身份都有明确的用途和最小够用的权限。

- **前置故事**：US-SA-01、US-WS-01（管理后台的框架）
- **平台能力**：无
- **范围外**：平台概览上的待办入口（US-ADM-01）；生成 Key（US-SA-03）
- **原型参照**：`aSa()`、`saTable()`；弹窗 `review`；动作 `doApprove`、`doReject`

```gherkin
Scenario: 全平台总览，待审批排在最前
  When 张伟打开管理后台的「服务账号」
  Then 第一行是 rag-search-prompts，状态「待审批」，操作为「审批」
  And 其余三行状态为「已生效」
  And 每行多一列「工作区」

Scenario: 审核弹窗给出判断所需的信息
  When 张伟点击 rag-search-prompts 的「审批」
  Then 弹窗显示服务账号 rag-search-prompts、工作区 rd-agent-platform、申请人「李娜（li.na）」、角色「只读」、用途「搜索服务运行时从提示词库读取提示词」
  And 提示「审批时请确认：用途是否明确，角色是否与用途相符（只读够用就不给读写）。」

Scenario: 通过
  When 张伟点击「通过」
  Then 提示「已通过：rag-search-prompts。申请人现在可以生成 Key」
  And rag-search-prompts 的状态变为「已生效」
  And 李娜在 rd-agent-platform 的服务账号列表里看到这一行出现「管理 Key」

Scenario: 驳回并写意见
  When 张伟填写审批意见「请说明是线上还是调试用」并点击「驳回」
  Then 提示「已驳回」
  And rag-search-prompts 从张伟和李娜两边的列表里消失

Scenario: 审批意见可以不填
  When 张伟不填审批意见直接点击「通过」
  Then 通过成功

Scenario: 申请已被撤回
  Given 张伟打开了 rag-search-prompts 的审核弹窗，此时李娜撤回了申请
  When 张伟点击「通过」
  Then 提示该申请已不存在，列表里没有 rag-search-prompts

Scenario: 只有平台管理员能审核
  When 李娜直接请求接口来通过 rag-search-prompts
  Then 请求被拒，rag-search-prompts 仍是「待审批」
```

> **待确认**：驳回后是否保留记录见待确认问题 Q3，本故事按原型不保留。

### US-SA-03 生成与删除 Key · P0

> 作为**工作区管理者**，我想要为已生效的服务账号生成 Key 交给应用，并在不需要时删掉，**以便**应用拿到凭据，轮换时也不用停服务。

- **前置故事**：US-SA-02
- **平台能力**：无
- **范围外**：Key 被 Opik 接受或拒绝（US-SA-04）；删除整个服务账号（US-SA-05）
- **原型参照**：弹窗 `keys`；动作 `addKey`、`delKey`、`copy`；`doNewSa` 里平台管理员的分支

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 生成的 Key 只完整显示一次
  When 李娜在 support-agent-prod 的「管理 Key」里点击「新增 Key」
  Then 弹窗显示完整的 Key 和提示「请立即复制这把 Key。关闭后将无法再次查看。」
  And 下方给出配置示例，其中工作区一行为 rd-agent-platform

Scenario: 关闭后只能看到前缀
  Given 李娜刚生成了一把 Key 并关闭了弹窗
  When 她再次打开 support-agent-prod 的「管理 Key」
  Then 每把 Key 只显示前缀加圆点和创建时间
  And 通过接口也取不回完整的 Key

Scenario: 一个服务账号可以有多把 Key
  Given ci-regression-eval 已有 2 把 Key
  When 李娜为它新增一把
  Then Key 列表有 3 行，服务账号列表里它的 Key 数显示 3

Scenario: 删除一把 Key
  When 李娜在 ci-regression-eval 的 Key 列表里删除前缀为 opik_sa_c91e 的那把
  Then 提示「Key 已删除」，Key 列表剩 1 行

Scenario: 复制
  When 李娜点击完整 Key 旁边的「复制」
  Then 提示「已复制到剪贴板」

Scenario: 平台管理员也能管理 Key
  When 张伟在管理后台的「服务账号」里点击 online-assistant-feedback 的「管理 Key」并新增一把
  Then 新增成功，周婷在 cs-chatbot 里看到它的 Key 数为 2

Scenario: 平台管理员自己创建时直接生效
  When 张伟为 rd-agent-platform 创建服务账号 search-eval-ci，角色「读写」，用途「搜索组流水线写入评测结果」
  Then search-eval-ci 的状态是「已生效」，不需要审批
  And 同时得到它的第一把完整 Key

Scenario: 非管理者不能生成 Key
  When 王磊直接请求接口为 support-agent-prod 新增 Key
  Then 请求被拒，Key 数不变
```

### US-SA-04 服务账号 Key 的鉴权 · P0

> 作为**工作区管理者**，我想要服务账号的 Key 只能在本工作区、按它的角色调用 Opik，**以便**一把 Key 泄露或用错时，影响不会超出这个工作区和这个角色。

- **前置故事**：US-SA-03、EN-03
- **平台能力**：CAP-OPIK-AUTH（请求头里的 Key 作为凭据；OTLP 接收地址没带权限名，按地址表判定；Opik 对 Key 的鉴权缓存设为 0）
- **范围外**：工作区归档后 Key 被拒（US-WS-04）；服务账号删除后 Key 被拒（US-SA-05）；把被拒的请求记入审计（US-AUD-01）
- **原型参照**：`pSa()` 的说明文案；种子数据里的 `last`（最近使用）

```gherkin
Scenario Outline: 按所属工作区和角色放行或拒绝
  When 应用带 <服务账号> 的 Key，在 <工作区> <操作>
  Then 请求<结果>

  Examples:
    | 服务账号                   | 工作区            | 操作                 | 结果 |
    | ci-regression-eval（读写） | rd-agent-platform | 创建实验             | 放行 |
    | ci-regression-eval（读写） | rd-agent-platform | 经 OTLP 上报链路数据 | 放行 |
    | support-agent-prod（只读） | rd-agent-platform | 读取提示词           | 放行 |
    | support-agent-prod（只读） | rd-agent-platform | 经 OTLP 上报链路数据 | 被拒 |
    | support-agent-prod（只读） | rd-agent-platform | 创建提示词           | 被拒 |
    | ci-regression-eval（读写） | cs-chatbot        | 读取项目列表         | 被拒 |
    | ci-regression-eval（读写） | rd-agent-platform | 修改 AI 供应商配置   | 被拒 |

Scenario: 先读后写也拦得住
  Given 应用带 support-agent-prod（只读）的 Key 刚成功读取了一次项目列表
  When 它紧接着经 OTLP 上报链路数据
  Then 请求被拒，rd-agent-platform 没有新增 trace

Scenario: Key 删除后立即被拒
  Given 应用正用 ci-regression-eval 的一把 Key 成功调用
  When 李娜删除了这把 Key
  Then 应用的下一次调用被拒
  And 用 ci-regression-eval 的另一把 Key 调用仍然成功

Scenario: 不存在的 Key
  When 应用带一串随意编的 Key 请求 rd-agent-platform 的项目列表
  Then 返回 401

Scenario: 被拒的写入不产生数据
  When 应用带 support-agent-prod 的 Key 向 rd-agent-platform 上报一条 trace
  Then rd-agent-platform 的任何项目都没有新增 trace

Scenario: 写入的数据记在服务账号名下
  When 应用带 ci-regression-eval 的 Key 创建实验 regression-check
  Then regression-check 的创建人显示为 ci-regression-eval

Scenario: 最近使用时间随调用更新
  When 应用带 support-agent-prod 的 Key 成功读取一次提示词
  Then 李娜在服务账号列表里看到 support-agent-prod 的「最近使用」是刚才的时间
```

> **待确认**：接入服务要往多个工作区写数据时用什么凭据，见待确认问题 Q14。

## 范例应用

### US-ING-01 范例应用带 Key 上报链路数据 · P0

> 作为**应用开发人员**，我想要有一个能跑的范例应用，把服务账号的 Key 配进去就能把链路数据送进 Opik，**以便**验证接入这条路是通的，自己的应用照着配。

- **前置故事**：US-SA-04
- **平台能力**：CAP-OPIK-API（OTLP 接收地址，请求头带 Key、工作区名和项目名）
- **范围外**：经模拟上游转发；为 Langfuse 写的跑实验功能；生产的链路接入服务
- **原型参照**：无。来源是 `Langfuse-PaaS/simulator/agent-chat`，改编自 AgentScope Java 的聊天示例（Apache-2.0，保留上游的许可头和许可全文）

```gherkin
Background:
  Given rd-agent-platform 里有已生效的「读写」服务账号 agent-chat-dev，李娜已为它生成一把 Key
  And 范例应用以离线演示模型运行，不访问任何外部模型服务

Scenario: 配好 Key 后，对话出现在项目日志里
  Given 范例应用配置了 Opik 的 OTLP 接收地址、这把 Key、工作区 rd-agent-platform 和项目 agent-chat
  When 在范例应用的聊天页面发送「退货政策是什么？」
  Then 王磊在 rd-agent-platform 的项目 agent-chat 的「日志」里看到一条新的 trace
  And 这条 trace 里有模型调用的 span

Scenario: 输入、输出和会话显示正确
  Given 同上的配置
  When 在同一个会话里先后发送「退货政策是什么？」和「发票怎么开」
  Then 第一条 trace 的输入显示「退货政策是什么？」，输出显示模型的回答
  And 「会话」视图里这两轮对话归在同一个会话下

Scenario: 换成只读的 Key 时上报被拒
  Given 范例应用配置的是 support-agent-prod（只读）的 Key
  When 发送一轮对话
  Then 对话本身照常返回回答
  And 范例应用的日志里记录了上报被拒，项目 agent-chat 没有新增 trace

Scenario: 没有配置上报时应用照常工作
  Given 范例应用没有配置 OTLP 接收地址
  When 发送一轮对话
  Then 对话照常返回回答，不发起任何上报

Scenario: 启停和配置有说明
  When 照着范例应用的说明文档执行构建、启动、停止
  Then 三步都成功
  And 文档里列出了要配置的地址、Key、工作区名和项目名，以及相对上游示例的改动
```

> **待确认**：范例应用上报的属性在 Opik 里的显示效果没有实测过，见待确认问题 Q10。第二个场景不通过时，在范例应用一侧调整属性。

## 主线验收

### US-ACC-02 接入主线端到端验收 · P0

> 作为**产品负责人**，我想要有一条脚本把「应用接入数据」从申请跑到在日志里看到数据，**以便**确认程序访问这条路始终是通的、受控的。

- **前置故事**：US-ING-01、US-ACC-01（共用同一套脚本框架）
- **平台能力**：CAP-OPIK-API
- **范围外**：经模拟上游转发的变体
- **原型参照**：无；步骤见[主文档场景二](../README.md#场景二应用接入数据)

```gherkin
Scenario: 从申请到在日志里看到数据
  Given 本地全套环境已启动，数据为示例数据
  When 李娜在 rd-agent-platform 申请「读写」服务账号 agent-chat-dev，用途「范例应用调试时上报链路数据」
  And 张伟通过这条申请
  And 李娜生成一把 Key，配进范例应用并发一轮对话
  Then 王磊在项目 agent-chat 的「日志」里看到这条 trace

Scenario: 只读的服务账号写不进去
  When 用 support-agent-prod 的 Key 重复上一场景的上报
  Then 上报被拒，项目 agent-chat 的 trace 数没有增加

Scenario: Key 不能用到别的工作区
  When 把范例应用的工作区改为 cs-chatbot，仍用 agent-chat-dev 的 Key 发一轮对话
  Then 上报被拒，cs-chatbot 没有新增 trace

Scenario: 删除 Key 后立即断开
  Given 范例应用正用 agent-chat-dev 的 Key 成功上报
  When 李娜删除这把 Key，范例应用再发一轮对话
  Then 上报被拒，日志里没有新的 trace

Scenario: 脚本可以重复运行
  Given 脚本已经完整跑过一次
  When 再跑一次
  Then 结果相同，不因为上次留下的 agent-chat-dev 而失败
```
