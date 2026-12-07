# 场景四：工作区管理者的概览与访问管理 · 用户故事

这一册按工作区管理者的页面分组，每个页面有哪些操作见[主文档](../README.md#场景四工作区管理者的概览与访问管理)。故事的写法和完成定义见[故事约定](README.md)。添加成员在[场景一](01-onboarding.md)，申请服务账号和生成 Key 在[场景二](02-app-ingestion.md)。

## 成员

### US-MEM-03 修改角色与移除成员 · P0

> 作为**工作区管理者**，我想要调整成员的角色或把人移出工作区，**以便**分工变化或有人离开项目组时，他能做的事立即跟着变。

- **前置故事**：US-MEM-02、US-NAV-01
- **平台能力**：无
- **范围外**：分配自定义角色（US-ROLE-04）；平台管理员取消管理者身份（US-WS-03）；停用账号（US-USR-03）
- **原型参照**：`pMembers()` 的角色下拉和「移除」；弹窗 `remove`；处理函数 `role`；动作 `doRemove`；[规则 3 成员](../rules.md#3-成员)

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 修改角色后对方的菜单和权限立即变化
  When 李娜把刘洋的角色从「只读」改为「标注」
  Then 提示「刘洋 的角色已改为：标注」
  And 刘洋刷新后，项目菜单只剩首页、日志、标注队列
  And 刘洋直接请求读取提示词的接口被拒

Scenario: 提升角色同样立即生效
  When 李娜把刘洋的角色从「只读」改为「读写」
  Then 刘洋刷新后在项目列表看到「新建项目」，并能创建项目

Scenario: 不能修改自己的角色
  When 李娜查看自己那一行
  Then 角色下拉不可用，提示「不能修改自己的角色」
  And 她直接请求接口把自己改为「读写」被拒

Scenario: 移除前确认，移除后立即失去访问
  When 李娜点击刘洋一行的「移除」
  Then 弹窗提示「对方将立即失去访问权限，其创建的数据会保留。」
  When 她点击「移除」
  Then 提示「已移除 刘洋」，成员列表里没有刘洋
  And 刘洋的下一次操作被拒，重新登录后看到「你还没有加入任何工作区」

Scenario: 被移除的人创建的数据保留
  Given 王磊在 rd-agent-platform 创建过项目 tmp-check
  When 李娜把王磊移出 rd-agent-platform
  Then 项目 tmp-check 仍在项目列表里

Scenario: 不能移除自己
  When 李娜查看自己那一行
  Then 「移除」按钮不可用，提示「不能移除自己」

Scenario: 工作区至少保留一名管理者
  Given 李娜是 rd-agent-platform 唯一的管理者
  When 她直接请求接口把自己降级或移除
  Then 请求被拒，她仍是管理者

Scenario: 非管理者不能改角色或移除
  When 王磊直接请求接口把刘洋改为「读写」，或移除刘洋
  Then 请求被拒，刘洋的角色没有变
```

## 概览

### US-OVW-02 工作区概览（管理者视角） · P1

> 作为**工作区管理者**，我想要在概览上看到本工作区的人员构成、服务账号和等着我跟进的事，**以便**不用逐个分页去翻。

- **前置故事**：US-OVW-01、US-SA-03
- **平台能力**：无
- **范围外**：「最近操作」一节（US-AUD-04）；「近 30 日 span 数」卡片（US-ADM-02）
- **原型参照**：`pOverview()` 里 `mgr` 为真的部分：待办、成员角色分布、服务账号表

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 管理者比其他成员多看到的内容
  When 李娜打开 rd-agent-platform 的「概览」
  Then 数字卡片里多一张「服务账号」，显示 2
  And 右侧显示「成员 (3)」：管理 1 人、读写 1 人、只读 1 人，以及「管理成员 →」
  And 下方有「服务账号」表，列出本工作区的服务账号，表里没有操作按钮

Scenario: 待审批的申请出现在待办里
  Given rag-search-prompts 处于「待审批」
  When 李娜打开「概览」
  Then 待办里有「1 个服务账号申请正在等待平台管理员审批：rag-search-prompts」
  When 她点击「查看」
  Then 进入「访问管理 → 服务账号」

Scenario: 从未登录的成员出现在待办里
  Given 徐丽被加入了 rd-agent-platform，但从未登录过
  When 李娜打开「概览」
  Then 待办里有「1 名成员被添加后还从未登录：徐丽」
  And 点击「查看」进入「访问管理 → 成员」

Scenario: 没有待办时不显示待办区
  Given rd-agent-platform 没有待审批的申请，成员都登录过
  When 李娜打开「概览」
  Then 页面上没有「待办事项」一节

Scenario: 其他成员看不到这些
  When 王磊打开 rd-agent-platform 的「概览」
  Then 没有「服务账号」卡片、「待办事项」和「服务账号」表
  And 右侧显示的是「我的角色」
```

## 服务账号

### US-SA-05 删除服务账号 · P1

> 作为**工作区管理者**，我想要删掉不再使用的服务账号，**以便**下线的应用不再留着能用的凭据。

- **前置故事**：US-SA-04
- **平台能力**：CAP-OPIK-AUTH
- **范围外**：撤回待审批的申请（US-SA-01）；只删除一把 Key（US-SA-03）
- **原型参照**：弹窗 `delSa`；动作 `doDelSa`；[规则 4 的「Key 的效力」](../rules.md#4-服务账号与-key)

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 删除前说明后果
  When 李娜点击 ci-regression-eval 的「删除」
  Then 弹窗提示「确定删除 ci-regression-eval 吗？它的 2 把 Key 会立即失效。」

Scenario: 删除后它的 Key 立即被拒
  Given 应用正用 ci-regression-eval 的 Key 成功调用
  When 李娜确认删除
  Then 提示「服务账号已删除」，列表里没有 ci-regression-eval
  And 应用用它的任何一把 Key 的下一次调用都被拒

Scenario: 它写入过的数据保留
  Given ci-regression-eval 创建过实验 regression-check
  When 李娜删除 ci-regression-eval
  Then 实验 regression-check 仍在，创建人仍显示 ci-regression-eval

Scenario: 待审批的申请没有「删除」
  When 李娜查看 rag-search-prompts 一行
  Then 操作只有「撤回申请」

Scenario: 平台管理员可以在总览里删除
  When 张伟在管理后台的「服务账号」里删除 online-assistant-feedback
  Then 周婷在 cs-chatbot 的服务账号列表里看不到它

Scenario: 删除后可以用同一个名称重新申请
  Given ci-regression-eval 已被删除
  When 李娜申请名称为 ci-regression-eval 的服务账号
  Then 申请提交成功，新服务账号的 Key 数为 0

Scenario: 非管理者不能删除
  When 王磊直接请求接口删除 support-agent-prod
  Then 请求被拒，support-agent-prod 的 Key 照常可用
```

## 自定义角色

### US-ROLE-04 分配自定义角色 · P2

> 作为**工作区管理者**，我想要把平台管理员建好的自定义角色分配给成员，**以便**他拿到恰好够用的权限。

- **前置故事**：US-ROLE-02、US-MEM-03、US-NAV-02
- **平台能力**：CAP-OPIK-FE（权限开关）、CAP-OPIK-AUTH
- **范围外**：创建和修改自定义角色（US-ROLE-02、US-ROLE-03）
- **原型参照**：函数 `roleOptions()`、`hasPerm()`、`customRole()`；种子数据里林悦的角色 `c1`

```gherkin
Background:
  Given 自定义角色「评测员」基于「标注」，增加了「查看数据集」「查看实验」「查看提示词」
  And 孙浩是 risk-llm-eval 的管理者

Scenario: 角色下拉里出现自定义角色
  When 孙浩打开成员列表里任一成员的角色下拉
  Then 四个默认角色之后有「自定义角色」分组，其中有「评测员」
  And 添加成员弹窗的角色下拉同样如此，选中后说明为「在标注的基础上，可查看数据集、实验和提示词。」

Scenario: 分配后对方的菜单按自定义角色显示
  When 孙浩把林悦的角色设为「评测员」
  Then 林悦进入 risk-llm-eval，工作区菜单为概览、项目
  And 她打开项目 fraud-explainer，菜单为首页、日志、提示词库、测试集、数据集、实验、标注队列

Scenario Outline: 接口同样按自定义角色放行或拒绝
  Given 林悦在 risk-llm-eval 的角色是「评测员」
  When 她直接请求接口来 <操作>
  Then 请求<结果>

  Examples:
    | 操作             | 结果 |
    | 读取数据集       | 放行 |
    | 读取提示词       | 放行 |
    | 给 trace 加标注  | 放行 |
    | 创建数据集       | 被拒 |
    | 读取仪表盘       | 被拒 |

Scenario: 概览上显示自定义角色的名称和说明
  When 林悦打开 risk-llm-eval 的「概览」
  Then 「我的角色」显示「评测员」和它的说明

Scenario: 服务账号不能使用自定义角色
  When 孙浩打开申请服务账号的弹窗
  Then 角色下拉只有「读写」「只读」，没有「评测员」
```

## 操作记录

### US-AUD-04 工作区操作记录 · P2

> 作为**工作区管理者**，我想要看到本工作区里成员、角色和服务账号的变更记录，**以便**知道谁动过什么，也能看到申请被驳回的原因。

- **前置故事**：US-AUD-02、US-OVW-02
- **平台能力**：无
- **范围外**：全平台的审计日志和导出（US-AUD-02、US-AUD-03）
- **原型参照**：`pAccess()` 的「操作记录」分页；`pOverview()` 与 `aWsDetail()` 的「最近操作」；`auditTable(list, false)`；[规则 7 的「谁能看」](../rules.md#7-审计)

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 访问管理里的操作记录只含本工作区
  When 李娜打开「访问管理 → 操作记录」
  Then 页面说明「本工作区内的成员、角色、服务账号变更和敏感数据操作记录。点击一行查看详情。」
  And 列表里每条记录的工作区都是 rd-agent-platform
  And 列表没有「工作区」和「来源 IP」两列

Scenario: 看得到申请被驳回的原因
  Given 张伟驳回了 rag-search-prompts，意见为「请说明是线上还是调试用」
  When 李娜打开「操作记录」并点击「驳回服务账号申请」这一行
  Then 详情显示「请说明是线上还是调试用」

Scenario: 平台级的事件不出现
  Given 张伟刚创建了一个自定义角色，并修改了审计日志保留期
  When 李娜查看「操作记录」
  Then 列表里没有这两条

Scenario: 概览上显示最近 5 条
  When 李娜打开 rd-agent-platform 的「概览」
  Then 「最近操作」列出本工作区最近的 5 条记录，以及「全部操作记录 →」
  And 点击它进入「访问管理 → 操作记录」

Scenario: 管理后台的工作区详情页同样显示最近操作
  When 张伟打开 rd-agent-platform 的详情页
  Then 「最近操作」列出该工作区最近的 5 条记录

Scenario: 非管理者看不到
  When 王磊直接请求 rd-agent-platform 的操作记录接口
  Then 请求被拒
  And 李娜直接请求 cs-chatbot 的操作记录接口也被拒
```
