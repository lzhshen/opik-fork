# 场景一：新项目组入驻 · 用户故事

这一册的故事在主线里的位置见[主文档](../README.md#场景一新项目组入驻)。故事的写法和完成定义见[故事约定](README.md)。

## 登录

### US-AUTH-01 企业账号登录与退出 · P0

> 作为**员工**，我想要用企业账号登录 Opik，**以便**不用另外记一套账号，并且系统知道我是谁。

- **前置故事**：EN-02
- **平台能力**：CAP-IDP、CAP-OPIK-AUTH（浏览器会话作为凭据）
- **范围外**：登录后去哪个页面（US-AUTH-02）；内置管理员账号登录（EN-02）；账号停用（US-USR-03）
- **原型参照**：`vLogin()`、`userMenuBtn()`；动作 `sso`、`logout`；[规则 5 用户](../rules.md#5-用户)

```gherkin
Scenario: 没有登录时任何页面都回到登录页
  Given 浏览器里没有会话
  When 打开 rd-agent-platform 的项目页地址
  Then 看到登录页，文案「登录企业 Opik 平台」

Scenario: 登录成功
  When 李娜点击「使用企业账号登录」并在身份源完成认证
  Then 她进入产品
  And 头像菜单显示「李娜」「li.na · 研发 · Agent 组」

Scenario: 首次登录自动建档
  Given 高鹏在员工目录里，但从未登录过
  When 高鹏首次登录成功
  Then 头像菜单显示「高鹏」「gao.peng · 研发 · Agent 组」，平台角色为「普通成员」

Scenario: 身份源拒绝时不能进入
  When 吴强登录而身份源拒绝了他
  Then 他回到登录页并看到登录失败的提示
  And 没有为他建档

Scenario: 退出登录
  Given 李娜已登录
  When 她在头像菜单点击「退出登录」
  Then 回到登录页
  And 用退出前的会话再请求任何接口都返回 401

Scenario: 会话过期后需要重新登录
  Given 李娜的会话已过期
  When 她在页面上做任何操作
  Then 回到登录页，重新登录后回到原来的工作区
```

### US-AUTH-02 登录后的去向 · P0

> 作为**员工**，我想要登录后直接到我该去的地方，**以便**不用自己找入口；还没有工作区时也知道下一步该找谁。

- **前置故事**：US-AUTH-01、EN-03
- **平台能力**：CAP-OPIK-FE（进入工作区前的预加载）
- **范围外**：管理后台的概览页（US-ADM-01，交付前平台管理员落在「工作区」页）；「账号已停用」页（US-USR-03）
- **原型参照**：函数 `enter()`、`vNoWs()`、`myWs()`

```gherkin
Scenario Outline: 按身份决定落点
  When <人物> 登录成功
  Then 进入 <落点>

  Examples:
    | 人物 | 落点                           |
    | 王磊 | rd-agent-platform 的「概览」   |
    | 张伟 | 管理后台                       |
    | 赵敏 | 「你还没有加入任何工作区」页面 |

Scenario: 没有工作区时告诉他该找谁
  When 赵敏登录成功
  Then 页面显示「你还没有加入任何工作区」
  And 说明「请联系工作区管理员把你添加进去，对方可以按姓名或账号找到你。」
  And 显示当前账号「赵敏（zhao.min）」，头像菜单里可以退出

Scenario: 被加入工作区后再登录直接进入
  Given 赵敏被加入了 rd-agent-platform
  When 赵敏再次登录
  Then 进入 rd-agent-platform 的「概览」

Scenario: 有多个工作区时回到上次所在的那个
  Given 李娜上次退出前在 cs-chatbot
  When 她再次登录
  Then 进入 cs-chatbot 的「概览」

Scenario: 上次所在的工作区已经进不去
  Given 李娜上次在 cs-chatbot，之后被移出了 cs-chatbot
  When 她再次登录
  Then 进入 rd-agent-platform 的「概览」

Scenario: 直接打开无权访问的工作区地址
  Given 刘洋只是 rd-agent-platform 的成员
  When 他在地址栏打开 cs-chatbot 的地址
  Then 看不到 cs-chatbot 的任何内容，回到 rd-agent-platform
```

## 工作区

### US-WS-01 工作区列表与创建 · P0

> 作为**平台管理员**，我想要在管理后台看到全部工作区并为新项目组创建一个，**以便**每个项目组有自己隔离的地方。

- **前置故事**：US-AUTH-02、EN-03
- **平台能力**：CAP-DIR（创建时搜索首位管理者）、CAP-OPIK-API（每个工作区的项目数）
- **范围外**：给已有工作区指定管理者（US-WS-02）；详情页（US-WS-03）；归档（US-WS-04）
- **原型参照**：`vAdmin()`、`aWorkspaces()`；弹窗 `newWs`；动作 `doNewWs`；[规则 2 工作区](../rules.md#2-工作区)

```gherkin
Scenario: 管理后台只对平台管理员开放
  Given 李娜是普通成员
  When 她直接打开管理后台的地址
  Then 看不到管理后台，回到自己的工作区
  And 她直接请求工作区列表接口被拒

Scenario: 工作区列表
  When 张伟打开管理后台的「工作区」
  Then 列表有 rd-agent-platform、cs-chatbot、risk-llm-eval
  And 每行显示管理者、成员数、项目数、服务账号数和创建时间
  And rd-agent-platform 一行显示管理者「李娜」、成员数 3、项目数 3

Scenario: 创建工作区并指定首位管理者
  When 张伟点击「创建工作区」，名称填 rd-search-team，在首位管理者里搜「赵敏」并选中，点击「创建」
  Then 提示「工作区已创建」
  And 列表新增 rd-search-team，管理者「赵敏」，成员数 1，项目数 0
  And 赵敏再次登录后直接进入 rd-search-team，角色为「管理」

Scenario: 不指定管理者也能创建
  When 张伟创建工作区 rd-search-team 而不选首位管理者
  Then 创建成功，rd-search-team 的管理者一列显示「无管理者」

Scenario Outline: 名称不合规时不能创建
  When 张伟用名称「<名称>」创建工作区
  Then 提示「<提示>」，列表没有新增

  Examples:
    | 名称       | 提示                                             |
    | ab         | 名称至少 3 位，只能用小写字母、数字和短横线      |
    | Rd Search  | 名称至少 3 位，只能用小写字母、数字和短横线      |
    | -search    | 名称至少 3 位，只能用小写字母、数字和短横线      |
    | cs-chatbot | 已存在同名工作区                                 |

Scenario: 首位管理者的搜索不包含平台管理员
  When 张伟在创建弹窗的首位管理者里搜「张伟」
  Then 显示「没有找到员工」
```

> **待确认**：已归档工作区的名称能否复用见待确认问题 Q7。

### US-WS-02 指定管理者 · P0

> 作为**平台管理员**，我想要给一个工作区指定管理者，**以便**日常的成员和服务账号有人负责，不用事事找我。

- **前置故事**：US-WS-01
- **平台能力**：CAP-DIR
- **范围外**：取消管理者身份（US-WS-03）
- **原型参照**：弹窗 `setMgr`；动作 `doSetMgr`、`pickMgr`；[规则 2 工作区](../rules.md#2-工作区)

```gherkin
Scenario: 指定一位还不是成员的员工
  Given rd-search-team 没有管理者
  When 张伟点击该行的「指定管理者」，搜「高鹏」并选中
  Then 弹窗提示「将加入本工作区并成为管理者。」
  When 他点击「确定」
  Then 提示「高鹏 已成为 rd-search-team 的管理者」
  And rd-search-team 的管理者一列显示「高鹏」

Scenario: 指定一位已有的成员
  Given 王磊在 rd-agent-platform 的角色是「读写」
  When 张伟为 rd-agent-platform 指定管理者并选中王磊
  Then 弹窗提示「已是本工作区成员，角色将由"读写"改为"管理"。」
  When 他点击「确定」
  Then rd-agent-platform 的管理者一列显示「李娜、王磊」

Scenario: 被指定的人立即拥有管理者的菜单
  Given 张伟刚把王磊指定为 rd-agent-platform 的管理者
  When 王磊刷新页面
  Then 他的左侧菜单多出「配置」和「访问管理」

Scenario: 搜索结果不包含平台管理员和已是管理者的人
  When 张伟为 rd-agent-platform 指定管理者，分别搜「张伟」和「李娜」
  Then 两次都显示「没有找到员工」

Scenario: 没有选人时不能确定
  When 张伟打开「指定管理者」弹窗而没有选任何人
  Then 「确定」按钮不可用
```

## 成员

### US-MEM-01 成员列表 · P0

> 作为**工作区管理者**，我想要在「访问管理」里看到本工作区有哪些成员、各是什么角色，**以便**知道现在谁能访问这里的数据。

- **前置故事**：US-AUTH-02
- **平台能力**：CAP-DIR（成员的姓名和部门）
- **范围外**：添加（US-MEM-02）；改角色和移除（US-MEM-03）；「服务账号」分页（US-SA-01）；「操作记录」分页（US-AUD-04）
- **原型参照**：`pAccess()`、`pMembers()`；[规则 3 成员](../rules.md#3-成员)

```gherkin
Scenario: 管理者看到访问管理和成员列表
  When 李娜进入 rd-agent-platform 并点击左侧的「访问管理」
  Then 页面说明为「管理谁、以及哪些应用可以访问本工作区。」
  And 「成员 (3)」分页列出李娜、王磊、刘洋，角色依次为管理、读写、只读
  And 李娜一行带「我」标记
  And 每行显示账号、部门和加入时间

Scenario: 平台管理员不在成员列表里
  When 李娜查看 rd-agent-platform 的成员列表
  Then 列表里没有张伟
  And 页面提示「平台管理员始终拥有完全权限，不在此列出。」

Scenario Outline: 按姓名、部门或角色搜索
  When 李娜在成员列表的搜索框输入「<关键字>」
  Then 列表显示 <结果>

  Examples:
    | 关键字 | 结果             |
    | 只读   | 刘洋             |
    | 产品部 | 刘洋             |
    | wang   | 王磊             |
    | 风控   | 「没有找到成员」 |

Scenario: 从未登录的成员带标记
  Given 徐丽被加入了 rd-agent-platform，但她从未登录过
  When 李娜查看成员列表
  Then 徐丽一行带「从未登录」标记

Scenario: 非管理者看不到也调不到
  Given 王磊在 rd-agent-platform 的角色是「读写」
  When 王磊进入 rd-agent-platform
  Then 左侧菜单没有「访问管理」
  And 他直接请求该工作区的成员列表接口被拒
```

### US-MEM-02 添加成员 · P0

> 作为**工作区管理者**，我想要从员工目录里找到同事并按分工加进工作区，**以便**他们能开始在这里工作。

- **前置故事**：US-MEM-01
- **平台能力**：CAP-DIR
- **范围外**：选择自定义角色（US-ROLE-04）
- **原型参照**：弹窗 `add`；动作 `pick`、`doAdd`；函数 `roleDesc()`；[规则 3 成员](../rules.md#3-成员)

```gherkin
Background:
  Given 李娜是 rd-agent-platform 的管理者

Scenario: 搜到同事并添加
  When 李娜点击「添加成员」，搜「高鹏」并勾选，角色保持默认的「读写」，点击「添加 1 名成员」
  Then 提示「已添加 1 名成员，角色：读写」
  And 成员列表新增高鹏，角色「读写」，加入时间是今天

Scenario: 一次添加多人，共用一个角色
  When 李娜勾选何芳和徐丽，角色选「标注」
  Then 按钮文案为「添加 2 名成员」
  When 她点击该按钮
  Then 成员列表新增何芳和徐丽，角色都是「标注」

Scenario: 选角色时看到这个角色能做什么
  When 李娜在添加弹窗里把角色切到「标注」
  Then 下方说明为「可查看数据并添加标注与反馈。」

Scenario: 已是成员的人和平台管理员不可选
  When 李娜在添加弹窗里搜「王磊」，再搜「张伟」
  Then 王磊一行显示「已是成员 · 读写」且不可勾选
  And 张伟一行显示「平台管理员」且不可勾选

Scenario: 从未登录的员工也能添加，他首次登录直接进来
  Given 马超从未登录过
  When 李娜搜「马超」，看到他带「从未登录」标记，仍把他加为「只读」
  Then 马超首次登录后直接进入 rd-agent-platform 的「概览」

Scenario: 没有选人时不能添加
  When 李娜打开添加弹窗而没有勾选任何人
  Then 按钮显示「添加成员」且不可用

Scenario: 员工目录不可用
  Given 员工目录不可用
  When 李娜在添加弹窗里搜索
  Then 弹窗提示目录暂时不可用，不能添加
  And 成员列表里已有成员的姓名照常显示
```

## 菜单与权限

### US-NAV-01 按角色显示菜单 · P0

> 作为**工作区成员**，我想要左侧只出现我的角色能用的菜单，**以便**不会点进没有权限的页面。

- **前置故事**：US-AUTH-02
- **平台能力**：CAP-OPIK-FE（侧边栏由插件接管）
- **范围外**：页面里的按钮和接口层的拒绝（US-NAV-02）；工作区切换器（US-NAV-03）；自定义角色（US-ROLE-04）
- **原型参照**：函数 `wsNav()`、`projNav()`、`pm()`、`vApp()`；[规则 1 的「菜单与权限的对应」](../rules.md#菜单与权限的对应)

```gherkin
Scenario Outline: 工作区一级菜单按角色显示
  When <人物> 进入 <工作区>
  Then 左侧菜单依次为 <菜单>

  Examples:
    | 人物 | 工作区            | 菜单                               |
    | 李娜 | rd-agent-platform | 概览、项目、仪表盘、配置、访问管理 |
    | 王磊 | rd-agent-platform | 概览、项目、仪表盘                 |
    | 刘洋 | rd-agent-platform | 概览、项目、仪表盘                 |
    | 陈静 | cs-chatbot        | 概览、项目                         |

Scenario Outline: 项目内菜单按角色显示
  When <人物> 打开 <工作区> 的项目 <项目>
  Then 左侧菜单为 <菜单>

  Examples:
    | 人物 | 工作区            | 项目             | 菜单 |
    | 王磊 | rd-agent-platform | support-agent    | 首页、日志、仪表盘、提示词库、Agent 调试台、提示词调试台、优化任务、测试集、数据集、实验、标注队列、在线评测、告警 |
    | 刘洋 | rd-agent-platform | support-agent    | 首页、日志、仪表盘、提示词库、优化任务、测试集、数据集、实验、标注队列、在线评测、告警 |
    | 陈静 | cs-chatbot        | online-assistant | 首页、日志、标注队列 |

Scenario: 项目内菜单按 Opik 原有的分组排列
  When 王磊打开项目 support-agent
  Then 菜单分为「可观测」「开发」「评测」「生产」四组，顶部有「返回工作区」
  And 一个分组里没有任何可见项时，这个分组的标题不显示

Scenario: 工作区名上方显示自己的角色
  When 刘洋进入 rd-agent-platform
  Then 左上角显示「工作区 · 只读」和 rd-agent-platform

Scenario: 直接打开菜单里没有的页面
  When 陈静在地址栏打开 cs-chatbot 的「访问管理」地址
  Then 不显示访问管理的内容，回到「概览」
```

### US-NAV-02 原有页面按角色显示按钮并拒绝越权 · P0

> 作为**工作区成员**，我想要 Opik 原有页面上只出现我能用的按钮，**以便**不会点了才发现没有权限；作为**工作区管理者**，我想要越权的请求即使绕过页面也被拒，**以便**角色真的管得住。

- **前置故事**：US-NAV-01
- **平台能力**：CAP-OPIK-FE（权限开关）、CAP-OPIK-AUTH
- **范围外**：权限的计算本身（EN-03）；服务账号 Key 的鉴权（US-SA-04）
- **原型参照**：函数 `cbtn()`、`pm()`；`pProjects()`、`CORE` 里各页面的按钮；[原有页面按角色冒烟清单](../reference/ui.md#原有页面按角色冒烟清单)

```gherkin
Scenario Outline: 原有页面的按钮按角色显示
  When <人物> 打开 <页面>
  Then 「<按钮>」<是否出现>

  Examples:
    | 人物 | 页面                           | 按钮       | 是否出现 |
    | 王磊 | rd-agent-platform 的项目列表   | 新建项目   | 出现     |
    | 刘洋 | rd-agent-platform 的项目列表   | 新建项目   | 不出现   |
    | 王磊 | support-agent 的提示词库       | 创建提示词 | 出现     |
    | 刘洋 | support-agent 的提示词库       | 创建提示词 | 不出现   |
    | 刘洋 | support-agent 的数据集         | 创建数据集 | 不出现   |
    | 刘洋 | support-agent 的标注队列       | 创建队列   | 不出现   |
    | 陈静 | online-assistant 的标注队列    | 开始标注   | 出现     |
    | 刘洋 | support-agent 的标注队列       | 开始标注   | 不出现   |
    | 陈静 | cs-chatbot 的项目列表          | 新建项目   | 不出现   |

Scenario Outline: 绕过页面直接请求接口同样被拒
  When <人物> 直接请求接口来 <操作>
  Then 请求被拒，数据没有变化

  Examples:
    | 人物 | 操作                                   |
    | 刘洋 | 在 rd-agent-platform 创建提示词        |
    | 刘洋 | 在 rd-agent-platform 删除一条 trace    |
    | 刘洋 | 给 rd-agent-platform 的一条 trace 打分 |
    | 陈静 | 在 cs-chatbot 创建项目                 |
    | 王磊 | 修改 rd-agent-platform 的 AI 供应商配置 |

Scenario: 有权限的操作照常完成
  When 王磊在 rd-agent-platform 点击「新建项目」并创建 tmp-check
  Then 项目列表里出现 tmp-check

Scenario: 标注角色能标注但不能创建
  When 陈静在 online-assistant 的日志里给一条 trace 加反馈分数
  Then 分数保存成功
  And 她直接请求创建数据集的接口被拒

Scenario: 「配置」页只有管理者进得去
  When 王磊在地址栏打开 rd-agent-platform 的「配置」地址
  Then 不显示配置内容
  And 李娜打开同一地址能看到「反馈定义」「环境」「AI 供应商」「工作区偏好」四个分页
```

> 反馈定义、环境这几处接口拦不住，见[规则 1「接口拦不住的例外」](../rules.md#接口拦不住的例外)，不在本故事的验收里。

## 主线验收

### US-ACC-01 入驻主线端到端验收 · P0

> 作为**产品负责人**，我想要有一条脚本把「新项目组入驻」从头跑到尾，**以便**每次改动之后都能确认这条主线还通，演示时也照着它走。

- **前置故事**：US-WS-02、US-MEM-02、US-NAV-02
- **平台能力**：CAP-OPIK-API（创建项目、读取项目列表）
- **范围外**：应用接入数据（US-ACC-02）
- **原型参照**：无；步骤见[主文档场景一](../README.md#场景一新项目组入驻)

```gherkin
Scenario: 从建工作区到在原有页面里干活
  Given 本地全套环境已启动，数据为示例数据
  When 张伟创建工作区 rd-search-team 并指定赵敏为管理者
  And 赵敏登录，在「访问管理」里把高鹏加为「读写」、何芳加为「只读」
  And 高鹏登录，在「项目」页点击「新建项目」创建 agent-chat
  Then 高鹏能打开项目 agent-chat 的「日志」和「提示词库」
  And 何芳登录后能看到项目 agent-chat，但页面上没有「新建项目」

Scenario: 别的项目组看不到这个工作区
  Given 上一个场景已完成
  When 李娜登录
  Then 她的工作区切换器里没有 rd-search-team
  And 她直接请求 rd-search-team 的项目列表被拒

Scenario: 按冒烟清单抽查每个角色
  When 依次以李娜、王磊、刘洋、陈静的身份登录
  Then 每个人「能做」的操作都成功，「不能做」的按钮都不出现、对应接口都被拒
  And 判断依据是界面文档里的「原有页面按角色冒烟清单」

Scenario: 脚本可以重复运行
  Given 脚本已经完整跑过一次
  When 再跑一次
  Then 结果相同，不因为上次留下的 rd-search-team 而失败
```
