# 场景三：平台管理员的管理后台 · 用户故事

这一册按管理后台的页面分组，每个页面有哪些操作见[主文档](../README.md#场景三平台管理员的管理后台)。故事的写法和完成定义见[故事约定](README.md)。创建工作区、指定管理者在[场景一](01-onboarding.md)，审核服务账号在[场景二](02-app-ingestion.md)。

## 概览

### US-ADM-01 平台概览：待办与数字 · P1

> 作为**平台管理员**，我想要登录后先看到有哪些事在等我处理，以及平台现在的规模，**以便**不用逐页翻找，也不会漏掉待审核的申请。

- **前置故事**：US-WS-01、US-SA-02
- **平台能力**：无
- **范围外**：用量趋势、各工作区用量和「昨日 span 数」卡片（US-ADM-02）；「待准入的员工」这条待办（US-USR-04）
- **原型参照**：`aOverview()` 的待办和数字卡片

```gherkin
Scenario: 平台管理员登录后落在概览
  When 张伟登录成功
  Then 进入管理后台的「概览」

Scenario: 待审核的服务账号申请出现在待办里
  Given rag-search-prompts 处于「待审批」
  When 张伟打开「概览」
  Then 待办里有「1 个服务账号申请等待审批」
  When 他点击这一条的「去处理」
  Then 进入管理后台的「服务账号」页

Scenario: 没有管理者的工作区出现在待办里
  Given 工作区 rd-search-team 没有管理者
  When 张伟打开「概览」
  Then 待办里有「1 个工作区没有管理者：rd-search-team」，带「需关注」标记
  And 点击「去处理」进入「工作区」页

Scenario: 处理完之后待办消失
  Given 待办里只有 rag-search-prompts 这一条
  When 张伟通过了这条申请并回到「概览」
  Then 待办显示「没有待处理事项」

Scenario: 数字卡片
  When 张伟打开「概览」
  Then 「工作区」卡片显示 3
  And 「用户」卡片显示 9，下方显示近 7 日登录过的人数
  And 「服务账号」卡片显示 3，下方显示「另有 1 个待审批」

Scenario: 有已归档的工作区时单独说明
  Given risk-llm-eval 已归档
  When 张伟打开「概览」
  Then 「工作区」卡片显示 2，下方显示「另有 1 个已归档」
```

### US-ADM-02 平台概览：用量趋势 · P2

> 作为**平台管理员**，我想要看到全平台每天的数据量和各工作区的用量排名，**以便**知道平台用得怎么样、量主要来自哪里。

- **前置故事**：US-ADM-01
- **平台能力**：CAP-USAGE
- **范围外**：限流和配额；按项目的用量
- **原型参照**：`trendChart()`、`aOverview()` 的「每日 span 数」和「各工作区用量」；常量 `TREND`、`WS_USAGE`；`pOverview()` 与 `aWsDetail()` 里的「近 30 日 span 数」卡片

```gherkin
Scenario Outline: 趋势图切换时间范围
  When 张伟在「每日 span 数」上选择「近 <天数> 天」
  Then 图上显示最近 <天数> 天的每日 span 数
  And 标题下方显示这 <天数> 天的合计

  Examples:
    | 天数 |
    | 7    |
    | 30   |
    | 90   |

Scenario: 悬停查看某一天的数值
  When 张伟把鼠标移到趋势图的某一天上
  Then 浮层显示那一天的日期和 span 数

Scenario: 用数据表查看同样的数据
  When 张伟点击「数据表」
  Then 图下方展开一张表，按日期从新到旧列出每日 span 数
  And 按钮文案变为「收起数据表」

Scenario: 各工作区用量从高到低
  When 张伟查看「各工作区用量」
  Then 三个工作区依次为 cs-chatbot、rd-agent-platform、risk-llm-eval
  And cs-chatbot 一行显示近 30 日 span 数「287 万」和占比 71.9%
  And 每行还显示管理者、成员数、项目数和服务账号数

Scenario: 从用量表进入工作区详情
  When 张伟点击「各工作区用量」里的 cs-chatbot
  Then 进入 cs-chatbot 的详情页

Scenario: 昨日数据量和工作区卡片
  When 张伟打开「概览」
  Then 「昨日 span 数」卡片显示 150,976 和「较前日 +8%」
  And rd-agent-platform 的工作区概览与详情页上，「近 30 日 span 数」卡片显示「110.2 万」

Scenario: 用量数据不可用
  Given 用量统计不可用
  When 张伟打开「概览」
  Then 趋势图、用量表和 span 数卡片的位置显示「暂无数据」
  And 待办和其余数字卡片照常显示
```

> **待确认**：用量数据从哪里取见待确认问题 Q8。

## 工作区

### US-WS-03 工作区详情与取消管理者 · P1

> 作为**平台管理员**，我想要打开一个工作区看它的管理者、成员和服务账号，并在需要时取消某人的管理者身份，**以便**掌握每个工作区由谁负责。

- **前置故事**：US-WS-02
- **平台能力**：CAP-OPIK-API（项目数）、CAP-DIR
- **范围外**：进入工作区（US-WS-05）；归档（US-WS-04）；「近 30 日 span 数」卡片（US-ADM-02）；「最近操作」（US-AUD-04）
- **原型参照**：`aWsDetail()`；动作 `wsDetail`、`demoteMgr`

```gherkin
Scenario: 详情页的内容
  When 张伟在「工作区」列表点击 rd-agent-platform
  Then 详情页显示成员数 3、项目数 3、服务账号 3 和创建时间 2026-11-03
  And 「管理者」一节列出李娜
  And 「成员」一节列出李娜、王磊、刘洋和各自的角色、加入时间
  And 「服务账号」一节列出该工作区的全部服务账号

Scenario: 取消管理者身份
  Given rd-agent-platform 的管理者是李娜和王磊
  When 张伟点击王磊一行的「取消管理者身份」
  Then 提示「王磊 不再是管理者，角色改为"读写"」
  And 「管理者」一节只剩李娜，「成员」一节里王磊的角色是「读写」

Scenario: 被取消的人立即失去管理者的菜单
  Given 张伟刚取消了王磊在 rd-agent-platform 的管理者身份
  When 王磊刷新页面
  Then 他的左侧菜单里没有「配置」和「访问管理」
  And 他直接请求成员列表接口被拒

Scenario: 取消最后一名管理者
  Given risk-llm-eval 只有孙浩一名管理者
  When 张伟取消孙浩的管理者身份
  Then 「管理者」一节提示「这个工作区还没有管理者，成员和服务账号目前无人负责。」
  And 工作区列表里 risk-llm-eval 的管理者一列显示「无管理者」

Scenario: 从详情页指定管理者
  When 张伟在 risk-llm-eval 的详情页点击「指定管理者」并选中林悦
  Then 「管理者」一节出现林悦
```

### US-WS-04 归档与恢复工作区 · P1

> 作为**平台管理员**，我想要把不再使用的工作区归档，**以便**它不再被访问和写入，而数据留着，需要时还能恢复。

- **前置故事**：US-WS-03、US-SA-04
- **平台能力**：CAP-OPIK-AUTH
- **范围外**：删除工作区和清除数据
- **原型参照**：弹窗 `archiveWs`；动作 `doArchiveWs`、`restoreWs`；函数 `liveWs()`；[规则 2 工作区](../rules.md#2-工作区)

```gherkin
Scenario: 归档前说明后果
  When 张伟点击 cs-chatbot 的「归档」
  Then 弹窗提示「归档后，成员无法再进入 cs-chatbot，它的服务账号 Key 立即停用。」
  And 说明「项目、trace、数据集和实验都会保留，不会被删除。平台管理员可以随时恢复这个工作区。」

Scenario: 归档后成员进不去
  Given 张伟归档了 cs-chatbot
  When 周婷登录
  Then 她看到「你还没有加入任何工作区」
  And 李娜的工作区切换器里只剩 rd-agent-platform
  And 周婷直接请求 cs-chatbot 的项目列表被拒

Scenario: 归档后服务账号的 Key 被拒
  Given 张伟归档了 cs-chatbot
  When 应用带 online-assistant-feedback 的 Key 回写一条反馈分数
  Then 请求被拒
  And 管理后台里 online-assistant-feedback 的状态显示「工作区已归档」

Scenario: 已归档的工作区在列表和详情里的样子
  Given 张伟在 2026-12-02 归档了 cs-chatbot
  When 他打开「工作区」列表
  Then cs-chatbot 排在最后，带「已归档」标记，操作只有「恢复」
  And 它的详情页提示「该工作区已于 2026-12-02 归档。成员无法进入，服务账号 Key 已停用，数据仍然保留。」

Scenario: 恢复后一切照旧
  Given cs-chatbot 已归档
  When 张伟点击「恢复」
  Then 提示「工作区已恢复」
  And 周婷登录后进入 cs-chatbot，角色仍是「管理」，项目 online-assistant 和 ticket-summarizer 都在
  And 应用带 online-assistant-feedback 原来的 Key 调用成功

Scenario: 只剩一个未归档的工作区时不能归档
  Given 除 rd-agent-platform 外的工作区都已归档
  When 张伟查看 rd-agent-platform 一行
  Then 「归档」按钮不可用
  And 直接请求归档接口被拒

Scenario: 已归档工作区的名称不能再用
  Given cs-chatbot 已归档
  When 张伟用名称 cs-chatbot 创建工作区
  Then 提示「已存在同名工作区」
```

> **待确认**：名称能否复用见待确认问题 Q7。

### US-WS-05 平台管理员进入任意工作区 · P1

> 作为**平台管理员**，我想要不用把自己加成成员就能进入任何工作区，**以便**帮工作区管理者排查问题，或者在没有管理者时代为处理。

- **前置故事**：US-WS-01、US-NAV-01
- **平台能力**：CAP-OPIK-FE
- **范围外**：权限计算（EN-03 已覆盖平台管理员按「管理」计算）
- **原型参照**：`userMenuBtn()` 的「进入工作区」和「管理后台」；动作 `enterWs`、`goAdmin`、`openWs`；`wsSelector()` 的「管理全部工作区」

```gherkin
Scenario: 从管理后台搜索并进入工作区
  When 张伟点击右上角的「进入工作区」，搜「cs」，点击 cs-chatbot
  Then 进入 cs-chatbot 的「概览」

Scenario: 在工作区里按管理者显示
  When 张伟进入 cs-chatbot
  Then 左侧菜单为概览、项目、仪表盘、配置、访问管理
  And 左上角显示「工作区 · 平台管理员」
  And 「访问管理」的成员列表里没有张伟

Scenario: 回到管理后台
  Given 张伟在 cs-chatbot 里
  When 他点击右上角的「管理后台」
  Then 回到管理后台

Scenario: 切换器列出全部未归档的工作区
  Given risk-llm-eval 已归档
  When 张伟在工作区里打开切换器
  Then 列出 rd-agent-platform、cs-chatbot，没有 risk-llm-eval
  And 底部有「管理全部工作区」

Scenario: 从详情页直接去管理成员
  When 张伟在 rd-agent-platform 的详情页点击「到工作区内管理成员 →」
  Then 进入 rd-agent-platform 的「访问管理 → 成员」

Scenario: 普通成员没有这些入口
  When 李娜登录
  Then 右上角没有「管理后台」和「进入工作区」
```

## 用户

### US-USR-01 用户列表 · P1

> 作为**平台管理员**，我想要看到所有登录过的员工，**以便**知道平台上有哪些人、各自在几个工作区里。

- **前置故事**：US-WS-01
- **平台能力**：CAP-DIR（姓名和部门）
- **范围外**：修改平台角色（US-USR-02）；停用（US-USR-03）；准入审批（US-USR-04）
- **原型参照**：`aUsers()`；[规则 5 用户](../rules.md#5-用户)

```gherkin
Scenario: 列出登录过的全部员工
  When 张伟打开管理后台的「用户」
  Then 列表有 9 人，每行显示姓名、账号、部门、平台角色、工作区数、最近登录和状态
  And 页面说明以「开放模式：」开头，写明「凡是登录过的员工都会自动出现在这里。要访问数据，仍需被添加到某个工作区。」

Scenario: 从未登录的员工不在列表里
  When 张伟在用户列表搜「吴强」
  Then 列表为空

Scenario Outline: 工作区数
  When 张伟查看 <人物> 一行
  Then 工作区数显示 <工作区数>

  Examples:
    | 人物 | 工作区数 |
    | 李娜 | 2        |
    | 赵敏 | 0        |
    | 张伟 | 全部     |

Scenario: 按姓名、账号或部门搜索
  When 张伟在搜索框输入「客服部」
  Then 列表只剩陈静和周婷

Scenario: 新员工首次登录后自动出现
  Given 用户列表里没有高鹏
  When 高鹏首次登录成功
  Then 张伟刷新后在用户列表里看到高鹏，平台角色「普通成员」，状态「正常」，工作区数 0

Scenario: 已归档的工作区不计入工作区数
  Given cs-chatbot 已归档
  When 张伟查看李娜一行
  Then 工作区数显示 1
```

### US-USR-02 授予与收回平台管理员 · P1

> 作为**平台管理员**，我想要把另一位同事设为平台管理员，或者收回，**以便**平台不只靠我一个人管，人员变动时也能交接。

- **前置故事**：US-USR-01
- **平台能力**：无
- **范围外**：本地管理员账号（EN-02）
- **原型参照**：`aUsers()` 的平台角色下拉；处理函数 `prole`

```gherkin
Scenario: 授予平台管理员
  When 张伟把李娜的平台角色改为「平台管理员」
  Then 提示「李娜 的平台角色已修改」
  And 李娜再次登录后进入管理后台，工作区数显示「全部」

Scenario: 收回平台管理员
  Given 李娜是平台管理员
  When 张伟把她改回「普通成员」
  Then 李娜刷新后看不到管理后台，直接请求工作区列表接口被拒
  And 她在 rd-agent-platform 仍是「管理」，在 cs-chatbot 仍是「读写」

Scenario: 不能修改自己的平台角色
  When 张伟查看自己那一行
  Then 平台角色下拉不可用，提示「需由另一位管理员修改」
  And 他直接请求接口把自己改为普通成员被拒

Scenario: 最后一名平台管理员不能被降级
  Given 全平台只有张伟一名平台管理员，本地管理员账号已关闭
  When 任何人请求接口把张伟改为普通成员
  Then 请求被拒

Scenario: 普通成员不能修改任何人的平台角色
  When 李娜直接请求接口把自己设为平台管理员
  Then 请求被拒
```

### US-USR-03 停用与恢复账号 · P1

> 作为**平台管理员**，我想要停用离职或违规员工的账号，**以便**他立刻不能再访问任何数据；误操作时也能恢复。

- **前置故事**：US-USR-01
- **平台能力**：CAP-OPIK-AUTH
- **范围外**：轮换他经手过的服务账号 Key（由工作区管理者做，US-SA-03）
- **原型参照**：`aUsers()` 的「停用」「恢复」；动作 `toggleActive`；`render()` 里的 `blocked` 页面

```gherkin
Scenario: 停用
  When 张伟点击刘洋一行的「停用」
  Then 提示「已停用，该用户无法再登录」
  And 刘洋的状态显示「已停用」，操作变为「恢复」

Scenario: 被停用的人登录后看到停用页
  Given 刘洋已被停用
  When 刘洋用企业账号登录
  Then 页面显示「账号已停用」「请联系平台管理员。」
  And 他进不了任何工作区

Scenario: 已登录的会话立即失效
  Given 刘洋正在 rd-agent-platform 里浏览
  When 张伟停用了刘洋
  Then 刘洋的下一次操作被拒，页面转到「账号已停用」

Scenario: 恢复后照旧
  Given 刘洋已被停用
  When 张伟点击「恢复」
  Then 提示「已恢复」
  And 刘洋登录后进入 rd-agent-platform，角色仍是「只读」

Scenario: 不能停用自己和最后一名平台管理员
  When 张伟查看自己那一行
  Then 「停用」按钮不可用
  And 直接请求接口停用自己被拒

Scenario: 停用不影响服务账号的 Key
  Given support-agent-prod 是李娜申请的
  When 张伟停用了李娜
  Then 应用带 support-agent-prod 的 Key 读取提示词仍然成功
```

### US-USR-04 管控准入 · P2

> 作为**平台管理员**，我想要在需要时把成员准入改为先审批，**以便**只有经过确认的员工才能被加进工作区。

- **前置故事**：US-SET-01、US-USR-01、US-MEM-02
- **平台能力**：无
- **范围外**：按部门或名单自动准入
- **原型参照**：`aSettings()` 的「成员准入」；`aUsers()` 的「待审批」和「通过」；`vNoWs()` 的待审批文案；弹窗 `add` 里的管控提示；[规则 3 成员](../rules.md#3-成员)

```gherkin
Scenario: 把准入改为管控
  When 张伟在「设置」的「成员准入」里选择「管控」
  Then 提示「成员准入已改为：管控」
  And 「用户」页的说明变为以「管控模式：」开头，写明「新员工需要在这里审批通过后，才能被添加到工作区。」

Scenario: 管控下新登录的员工等待审批
  Given 成员准入为「管控」
  When 高鹏首次登录成功
  Then 他看到「账号等待审批」「需要平台管理员审批通过后，才能被添加到工作区。」
  And 用户列表里高鹏的状态是「待审批」，操作有「通过」
  And 平台概览的待办里有「1 名员工等待准入审批」

Scenario: 添加成员时只列出已通过的员工
  Given 成员准入为「管控」，赵敏尚未通过审批
  When 李娜在添加成员弹窗里搜「赵敏」
  Then 显示「没有找到员工」
  And 弹窗底部提示「管控模式：只列出已审批通过的员工。」
  And 她直接请求接口添加赵敏被拒

Scenario: 通过后可以被添加
  When 张伟点击赵敏一行的「通过」
  Then 提示「已通过：赵敏」，她的状态变为「正常」
  And 李娜在添加成员弹窗里能搜到并添加赵敏

Scenario: 已经在工作区里的人不受影响
  Given 王磊是 rd-agent-platform 的成员
  When 张伟把准入从「开放」改为「管控」
  Then 王磊的状态仍是「正常」，照常进入 rd-agent-platform

Scenario: 改回开放
  Given 成员准入为「管控」，高鹏处于「待审批」
  When 张伟把准入改回「开放」
  Then 高鹏登录后看到的是「你还没有加入任何工作区」
  And 李娜可以直接添加高鹏
```

## 设置

### US-SET-01 设置页 · P2

> 作为**平台管理员**，我想要在一个页面里看到平台级的设置和当前的部署配置，**以便**知道系统现在按什么规则运行。

- **前置故事**：US-WS-01
- **平台能力**：CAP-IDP（当前选用的适配器）
- **范围外**：成员准入的切换（US-USR-04）；服务账号管理方式（US-SA-06）；审计日志保留期（US-AUD-03）。这三个分区由各自的故事加到本页
- **原型参照**：`aSettings()` 的「界面语言」和「身份源」

```gherkin
Scenario: 身份源只读展示
  When 张伟打开管理后台的「设置」
  Then 「身份源」分区显示当前适配器 oidc「标准 OpenID Connect（开发 / 测试环境）」
  And 可用适配器列出 oidc、local，以及标为「企业内部署时实现」的 uass
  And 「本地管理员账号」显示「已启用」
  And 分区下方注明「部署时配置，此处只读展示。」

Scenario: 身份源不能在界面上修改
  When 张伟查看「身份源」分区
  Then 没有任何可编辑的控件
  And 认证服务没有修改身份源配置的接口

Scenario: 界面语言
  When 张伟查看「界面语言」分区
  Then 默认语言显示「中文」，并说明「用户可在头像菜单里切换为 English」

Scenario: 只有平台管理员能打开设置
  When 李娜直接请求读取平台设置的接口
  Then 请求被拒
```

### US-SA-06 服务账号的管理方式 · P2

> 作为**平台管理员**，我想要决定服务账号由谁创建、要不要审核，**以便**按公司对程序访问的管控力度来调整。

- **前置故事**：US-SET-01、US-SA-03
- **平台能力**：无
- **范围外**：按工作区分别设置管理方式
- **原型参照**：`aSettings()` 的「服务账号」；函数 `canManageSa()`、`needApproval()`；`pSa()` 的三种呈现；[规则 4 的管理方式表](../rules.md#4-服务账号与-key)

```gherkin
Scenario Outline: 管理方式决定工作区管理者看到什么
  Given 张伟把服务账号管理方式设为「<方式>」
  When 李娜打开 rd-agent-platform 的「访问管理 → 服务账号」
  Then <她看到>

  Examples:
    | 方式                             | 她看到 |
    | 工作区管理者申请，平台管理员审批 | 按钮「申请服务账号」和审批提示，以及服务账号列表 |
    | 工作区管理者直接创建             | 按钮「创建服务账号」和服务账号列表，没有审批提示 |
    | 仅平台管理员                     | 没有按钮和列表，只有提示「当前仅平台管理员可以管理服务账号（见 管理后台 → 设置）。」 |

Scenario: 直接创建时立即生效并给出第一把 Key
  Given 管理方式为「工作区管理者直接创建」
  When 李娜创建服务账号 search-eval-ci，角色「读写」，用途「搜索组流水线写入评测结果」
  Then search-eval-ci 的状态是「已生效」
  And 弹窗直接显示它的第一把完整 Key

Scenario: 仅平台管理员时，工作区管理者的接口也被拒
  Given 管理方式为「仅平台管理员」
  When 李娜直接请求接口创建服务账号或为 support-agent-prod 新增 Key
  Then 请求被拒

Scenario: 平台管理员创建时在任何方式下都直接生效
  Given 管理方式为「工作区管理者申请，平台管理员审批」
  When 张伟进入 rd-agent-platform 并创建服务账号 search-eval-ci
  Then 它的状态是「已生效」，不需要审核

Scenario: 切换方式不影响已有的服务账号和申请
  Given rag-search-prompts 处于「待审批」，support-agent-prod 已生效
  When 张伟把管理方式改为「工作区管理者直接创建」
  Then support-agent-prod 的 Key 照常可用
  And rag-search-prompts 仍是「待审批」，张伟仍可以通过或驳回
```

## 角色与权限

### US-ROLE-01 角色列表与权限对照表 · P2

> 作为**平台管理员**，我想要在一页上看到所有角色和每个角色能做什么，**以便**回答「这个角色能不能做某件事」，并决定要不要定制角色。

- **前置故事**：US-WS-01、EN-03
- **平台能力**：无
- **范围外**：创建、修改、删除自定义角色（US-ROLE-02、US-ROLE-03）
- **原型参照**：`aRoles()`；常量 `PERMS`、`ROLES`；函数 `roleUsage()`；[规则 1 的权限矩阵](../rules.md#工作区角色与权限矩阵)

```gherkin
Scenario: 角色列表
  When 张伟打开管理后台的「角色与权限」
  Then 列表有管理、读写、标注、只读四个角色，类型都是「默认」
  And 每个默认角色的中文名后附英文名，例如「读写 Write」
  And 每行显示说明、使用人数和工作区数

Scenario Outline: 使用人数按成员关系统计
  When 张伟查看角色「<角色>」一行
  Then 使用人数为 <人数>，工作区数为 <工作区数>

  Examples:
    | 角色 | 人数 | 工作区数 |
    | 管理 | 3    | 3        |
    | 标注 | 1    | 1        |
    | 只读 | 1    | 1        |

Scenario: 权限对照表与规则一致
  When 张伟查看「权限对照表」
  Then 表里有 23 项权限，分为工作区管理、可观测、开发、评测、生产五组
  And 每个角色在每一项上的勾选与规则 1 的权限矩阵完全一致

Scenario: 默认角色不能修改或删除
  When 张伟查看任一默认角色一行
  Then 操作只有「复制」，没有「编辑」和「删除」
  And 直接请求接口修改或删除默认角色被拒

Scenario: 只有平台管理员能打开
  When 李娜直接请求角色列表的管理接口
  Then 请求被拒
```

### US-ROLE-02 创建与复制自定义角色 · P2

> 作为**平台管理员**，我想要以某个默认角色为基础增减几项权限，做出一个新角色，**以便**满足默认角色覆盖不到的分工。

- **前置故事**：US-ROLE-01
- **平台能力**：无
- **范围外**：把角色分配给成员（US-ROLE-04）；修改和删除（US-ROLE-03）
- **原型参照**：弹窗 `role`；动作 `doSaveRole`；处理函数 `roleBase`、`perm`；常量 `LOCKED`；[规则 6 自定义角色](../rules.md#6-自定义角色)

```gherkin
Scenario: 创建一个自定义角色
  When 张伟点击「创建自定义角色」，名称填「评测员」，基础角色选「标注」，勾选「查看数据集与实验」和「查看提示词」，点击「保存」
  Then 提示「角色已保存」
  And 角色列表新增「评测员」，类型「自定义」，基于「标注」
  And 权限对照表新增「评测员」一列，与「标注」不同的两格用浅紫色标出

Scenario: 编辑时标出与基础角色的差异
  Given 基础角色为「只读」
  When 张伟勾选「标注 trace、span、会话」，并取消「查看仪表盘」
  Then 前者后面出现「新增」，后者后面出现「移除」

Scenario: 工作区管理类的权限不可勾选
  When 张伟打开创建弹窗
  Then 「管理成员与角色」「管理服务账号」「配置工作区偏好与环境」「配置 AI 供应商」「管理反馈定义」五项不可勾选，标有「仅"管理"角色」
  And 直接请求接口创建带这些权限的角色被拒

Scenario Outline: 名称不合规时不能保存
  When 张伟用名称「<名称>」保存自定义角色
  Then 提示「<提示>」，角色列表没有新增

  Examples:
    | 名称  | 提示             |
    | 空    | 请输入角色名称   |
    | 读写  | 已存在同名角色   |
    | Write | 已存在同名角色   |

Scenario: 切换基础角色会清空已做的增减
  Given 张伟以「只读」为基础勾选了「标注 trace、span、会话」
  When 他把基础角色切到「标注」
  Then 所有「新增」「移除」标记消失，勾选恢复为「标注」的默认权限

Scenario Outline: 从已有角色复制
  When 张伟点击「<来源>」一行的「复制」
  Then 弹窗的名称为「<名称>」，基础角色为「<基础角色>」

  Examples:
    | 来源 | 名称      | 基础角色 |
    | 只读 | 只读 副本 | 只读     |
    | 管理 | 管理 副本 | 读写     |
```

### US-ROLE-03 编辑与删除自定义角色 · P2

> 作为**平台管理员**，我想要调整或删掉已有的自定义角色，**以便**分工变化时权限跟着变，不再需要的角色不留着。

- **前置故事**：US-ROLE-04
- **平台能力**：无
- **范围外**：修改默认角色
- **原型参照**：弹窗 `role`（带 `id`）、`delRole`；动作 `askDelRole`、`doDelRole`；[规则 6 自定义角色](../rules.md#6-自定义角色)

```gherkin
Background:
  Given 自定义角色「评测员」基于「标注」，增加了「查看数据集与实验」「查看提示词」
  And 林悦在 risk-llm-eval 的角色是「评测员」

Scenario: 编辑时提醒有人在用
  When 张伟点击「评测员」的「编辑」
  Then 弹窗提示「有 1 名成员正在使用这个角色，保存后他们的权限立即变化。」

Scenario: 保存后使用者的权限立即变化
  When 张伟取消「评测员」的「查看提示词」并保存
  Then 林悦刷新后，项目菜单里没有「提示词库」
  And 她直接请求读取提示词的接口被拒

Scenario: 有人在用时不能删除
  When 张伟点击「评测员」的「删除」
  Then 提示「有 1 名成员正在使用这个角色，请先为他们更换角色」，角色仍在

Scenario: 没人用时可以删除
  Given 孙浩已把林悦的角色改为「标注」
  When 张伟点击「评测员」的「删除」并在确认弹窗点击「删除」
  Then 提示「角色已删除」
  And 角色列表和权限对照表里都没有「评测员」
  And 各工作区的角色下拉里也不再出现它

Scenario: 改名时同样校验重名
  When 张伟把「评测员」改名为「只读」并保存
  Then 提示「已存在同名角色」，名称没有变
```

## 审计日志

### US-AUD-01 记录访问管理事件 · P2

> 作为**平台管理员**，我想要每一次登录和每一个管理操作都自动留下一条记录，**以便**事后能回答「谁在什么时候对什么做了什么」。

- **前置故事**：EN-03、US-ROLE-03、US-USR-04、US-SA-06
- **平台能力**：CAP-OPIK-AUTH（Key 被拒是在鉴权回调里发现的）
- **范围外**：查询界面（US-AUD-02）；数据操作的记录（US-AUD-05）
- **原型参照**：函数 `audit()`、`seedAudit()`；常量 `CATS`；[规则 7 的「记录什么」](../rules.md#7-审计)

```gherkin
Scenario Outline: 管理操作留下记录
  When <操作人> <操作>
  Then 新增一条记录：类别「<类别>」，操作「<记录的操作>」，对象「<对象>」，详情「<详情>」，结果「成功」

  Examples:
    | 操作人 | 操作                                         | 类别           | 记录的操作       | 对象              | 详情 |
    | 周婷   | 把陈静在 cs-chatbot 的角色改为只读           | 成员与角色     | 修改成员角色     | 陈静（chen.jing） | 标注 → 只读 |
    | 李娜   | 申请只读服务账号 rag-search-prompts          | 服务账号与 Key | 申请服务账号     | rag-search-prompts | 角色：只读；用途：搜索服务运行时从提示词库读取提示词 |
    | 张伟   | 驳回 rag-search-prompts 并写意见「用途不清」 | 服务账号与 Key | 驳回服务账号申请 | rag-search-prompts | 用途不清 |
    | 张伟   | 归档 risk-llm-eval                           | 工作区         | 归档工作区       | risk-llm-eval     | 无 |
    | 张伟   | 创建基于标注的自定义角色「外包标注」         | 成员与角色     | 创建自定义角色   | 外包标注          | 基于：标注 |
    | 张伟   | 把成员准入改为管控                           | 平台设置       | 修改平台设置     | 成员准入          | 开放 → 管控 |

Scenario: 规则 7 列出的每一种事件都有记录
  When 依次执行规则 7「记录什么」表里除数据操作以外的每一种事件
  Then 每一种都新增一条记录，类别和事件名与表里一致

Scenario: 登录失败留下失败记录
  When 吴强登录而身份源拒绝了他
  Then 新增一条记录：类别「登录认证」，操作「登录失败」，详情「原因：身份源拒绝」，结果「失败」

Scenario: 用已删除的 Key 调用留下失败记录
  Given ci-regression-eval 的一把 Key 已被删除
  When 应用带这把 Key 请求 rd-agent-platform
  Then 新增一条记录：操作人「ci-regression-eval」，操作「API Key 请求被拒绝」，工作区 rd-agent-platform，详情「原因：使用了已删除的 Key」，结果「失败」

Scenario: 每条记录的字段齐全
  When 李娜在 rd-agent-platform 添加高鹏为「读写」
  Then 这条记录有时间、操作人「李娜」、工作区 rd-agent-platform、来源 IP 和形如 AUD-123 的记录编号

Scenario: 没有做成的操作不留成功记录
  When 李娜提交一个名称为空的服务账号申请
  Then 没有新增「申请服务账号」的记录

Scenario: 记录不能被修改或删除
  When 张伟尝试找修改或删除审计记录的入口
  Then 界面上没有，认证服务也没有这样的接口
```

### US-AUD-02 审计日志查询与详情 · P2

> 作为**平台管理员**，我想要按类别、工作区、结果和关键字查审计记录并看单条详情，**以便**出事之后快速定位。

- **前置故事**：US-AUD-01
- **平台能力**：无
- **范围外**：导出和保留期（US-AUD-03）；工作区管理者的视图（US-AUD-04）
- **原型参照**：`aAudit()`、`auditTable()`；弹窗 `audit`；处理函数 `af`

```gherkin
Background:
  Given 审计日志里有示例数据中的审计样例

Scenario: 列表新的在前
  When 张伟打开管理后台的「审计日志」
  Then 记录按时间从新到旧排列
  And 每行显示时间、操作人、类别、操作、对象、工作区、来源 IP 和结果
  And 页面说明「只可查看和导出，不可修改或删除。」并写明当前保留天数

Scenario Outline: 按单个条件筛选
  When 张伟把 <条件> 设为「<值>」
  Then 列表只剩 <结果>

  Examples:
    | 条件     | 值             | 结果 |
    | 类别     | 工作区         | 「创建工作区 risk-llm-eval」这一条 |
    | 工作区   | cs-chatbot     | 「修改成员角色 陈静」这一条 |
    | 结果     | 失败           | 吴强的「登录失败」和 ci-regression-eval 的「API Key 请求被拒绝」 |
    | 关键字   | 评测员         | 「创建自定义角色 评测员」这一条 |

Scenario: 多个条件同时生效并显示条数
  When 张伟把类别设为「登录认证」、结果设为「失败」
  Then 列表有 2 条，右侧显示「共 2 条」

Scenario Outline: 时间范围
  When 张伟把时间范围设为「<范围>」
  Then 列表只包含 <包含>

  Examples:
    | 范围       | 包含 |
    | 今天       | 2026-12-02 的记录 |
    | 最近 7 天  | 2026-11-26 及之后的记录 |
    | 最近 30 天 | 2026-11-03 及之后的记录 |

Scenario: 查看单条详情
  When 张伟点击「修改成员角色 陈静」这一行
  Then 弹窗显示时间、操作人「周婷（zhou.ting）」、类别、操作、对象、工作区、详情「只读 → 标注」、来源 IP、结果和记录编号

Scenario: 没有符合条件的记录
  When 张伟搜索「不存在的关键字」
  Then 列表显示「没有符合条件的记录」

Scenario: 只有平台管理员能查全平台的记录
  When 李娜直接请求全平台审计记录的接口
  Then 请求被拒
```

### US-AUD-03 审计日志导出与保留期 · P2

> 作为**平台管理员**，我想要把查到的记录导出，并设定记录保留多久，**以便**交给审计或安全同事，同时不让日志无限增长。

- **前置故事**：US-AUD-02、US-SET-01
- **平台能力**：无
- **范围外**：定时导出、推送到外部日志系统
- **原型参照**：`aAudit()` 的「导出 CSV」；`aSettings()` 的「审计日志」分区；处理函数 `sf`

```gherkin
Scenario: 按当前筛选条件导出
  Given 张伟把结果筛选为「失败」
  When 他点击「导出 CSV」
  Then 浏览器下载一个 CSV 文件，提示「已按当前筛选条件导出 CSV」
  And 文件里恰好是列表上的 2 条记录，列包含时间、操作人、类别、操作、对象、工作区、详情、来源 IP、结果和记录编号

Scenario: 没有筛选时导出时间范围内的全部记录
  When 张伟不设任何筛选，时间范围为「最近 30 天」，点击「导出 CSV」
  Then 文件里的条数与页面上的「共 N 条」一致

Scenario: 调整保留期
  When 张伟在「设置」的「审计日志」里把保留期从 180 天改为 365 天
  Then 「审计日志」页的说明变为「当前保留 365 天」
  And 审计日志里新增一条「修改平台设置」，对象「审计日志保留期」，详情「365 天」

Scenario: 保留期只有四个选项
  When 张伟打开保留期下拉
  Then 选项为 90 天、180 天、365 天、1095 天

Scenario: 超过保留期的记录被清除
  Given 保留期为 90 天，存在一条 91 天前的记录
  When 清理任务运行之后
  Then 这条记录查不到也导不出，90 天内的记录不受影响
```

### US-AUD-05 数据操作审计 · P3

> 作为**平台管理员**，我想要删除 trace、删除项目这类操作也进审计日志，**以便**数据不见了的时候能查到是谁删的。

- **前置故事**：US-AUD-02
- **平台能力**：CAP-OPIK-AUTH（回调带路径和所需权限，不带请求方法和条数）
- **范围外**：记录查看和导出类的请求；记录删除了多少条
- **原型参照**：`seedAudit()` 里类别为 `data` 的三条样例；常量 `CATS` 的「数据操作」

```gherkin
Scenario: 删除 trace 留下记录
  When 王磊在 rd-agent-platform 的项目 support-agent 里删除若干条 trace
  Then 审计日志新增一条：操作人「王磊」，类别「数据操作」，操作「删除 trace」，工作区 rd-agent-platform，结果「成功」

Scenario: 删除项目留下记录
  When 李娜在 rd-agent-platform 删除项目 code-review-bot
  Then 审计日志新增一条：类别「数据操作」，操作「删除项目」，工作区 rd-agent-platform

Scenario: 服务账号做的删除记在服务账号名下
  When 应用带 ci-regression-eval 的 Key 删除一条 trace
  Then 新增记录的操作人是「ci-regression-eval」

Scenario: 被拒的删除请求记为失败
  When 刘洋直接请求接口删除 rd-agent-platform 的一条 trace
  Then 新增一条结果为「失败」的「删除 trace」记录，数据没有被删

Scenario: 查看类的请求不留记录
  When 刘洋打开 rd-agent-platform 的日志并翻看了若干条 trace
  Then 审计日志里没有因此新增「数据操作」类的记录

Scenario: 可以按「数据操作」筛选
  When 张伟把类别设为「数据操作」
  Then 列表只显示数据操作类的记录
```

> **待确认**：能记到多细见待确认问题 Q4。原型样例里的「37 条」「导出数据集」按暂定处理不做。
