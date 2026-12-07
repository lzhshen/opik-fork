# 支撑：不属于场景的故事 · 用户故事

这一册是使能故事，为什么需要它们见[主文档](../README.md#支撑不属于场景的故事)。故事的写法和完成定义见[故事约定](README.md)。

## 基础使能

### EN-01 工程骨架与本地联调 · P0

> 作为**开发团队**，我想要管理服务和前端插件的空壳能和 Opik 2.4.0 一起在本地起来，**以便**后面每个故事都有地方落代码，并且能端到端验证。

- **前置故事**：无
- **平台能力**：CAP-OPIK-AUTH（把回调地址指向管理服务）、CAP-OPIK-FE（构建时启用自建插件）
- **范围外**：真实的登录（US-AUTH-01）；权限计算（EN-03）
- **原型参照**：无

```gherkin
Scenario: 一条命令起全套
  Given 一台只装了容器运行环境的开发机
  When 执行本地启动命令
  Then Opik 前端、Opik 后端和管理服务都报告健康
  And 打开 Opik 前端，看到由自建插件渲染的登录页

Scenario: 不带凭据的接口请求被拒
  When 不带任何凭据请求 Opik 后端的项目列表接口
  Then 请求被拒，不返回任何项目

Scenario: 管理服务不可用时不放行
  Given 管理服务已停止
  When 带任意凭据请求 Opik 后端的项目列表接口
  Then 请求失败，不返回任何项目

Scenario: 改动只在自建目录里
  When 把仓库与上游 2.4.0 做对比
  Then 差异只出现在 enterprise/ 目录和前端插件目录下的自建插件里

Scenario: 不启用自建部分时 Opik 与开源版一致
  When 不启用自建插件、不打开认证开关来构建并启动 Opik
  Then 不需要登录就能使用，行为与开源版相同
```

### EN-02 身份源适配器：登录认证与员工目录 · P0

> 作为**开发团队**，我想要登录认证和员工目录都经过可替换的适配器，**以便**在访问不到 UASS 的环境里开发和测试，上生产时只补一个实现。

- **前置故事**：EN-01
- **平台能力**：CAP-IDP、CAP-DIR
- **范围外**：登录后的页面流转（US-AUTH-01、US-AUTH-02）；UASS 的生产实现
- **原型参照**：`vLogin()` 的「内置管理员账号登录」；`aSettings()` 的「身份源」；常量 `DIR`

```gherkin
Scenario Outline: 按部署配置选择身份认证的实现
  Given 部署配置里身份源适配器为 <配置>
  When 用户点击「使用企业账号登录」
  Then <行为>

  Examples:
    | 配置   | 行为                                   |
    | oidc   | 跳转到 OIDC 提供方的登录页             |
    | 替身   | 按示例数据直接返回该账号的姓名和部门   |

Scenario: 被选中的实现缺失时启动即报错
  Given 部署配置里身份源适配器为 uass，而 uass 的实现还没有提供
  When 启动管理服务
  Then 启动失败，错误信息指出 uass 适配器尚未实现

Scenario: 内置管理员账号登录
  Given 部署配置启用了内置管理员账号 admin
  When 在登录页展开「内置管理员账号登录」，输入 admin 和正确的口令
  Then 登录成功，头像菜单显示「平台管理员」

Scenario: 关闭内置管理员账号后入口消失
  Given 部署配置关闭了内置管理员账号
  When 打开登录页
  Then 页面上没有「内置管理员账号登录」
  And 直接请求本地登录接口被拒

Scenario Outline: 按姓名、账号或部门搜索员工目录
  When 用「<关键字>」搜索员工目录
  Then 返回 <结果>

  Examples:
    | 关键字       | 结果         |
    | 搜索组       | 赵敏、吴强   |
    | gao          | 高鹏         |
    | 不存在的人   | 空           |

Scenario: 目录不可用时明确报告
  Given 员工目录替身被编排为不可用
  When 搜索员工目录
  Then 返回的是「目录暂时不可用」，而不是空结果

Scenario: 开发测试环境里登录过的人自动进入本地目录
  Given 本地目录里没有 he.fang
  When 何芳通过 OIDC 首次登录成功
  Then 用「何芳」搜索员工目录能找到她
```

> **待确认**：UASS 的接口见待确认问题 Q1、Q2；内置管理员账号见 Q5。

### EN-03 领域模型与权限判定 · P0

> 作为**开发团队**，我想要工作区、成员、角色到权限的计算有唯一的一处实现，并用它回答 Opik 后端的每一次鉴权回调，**以便**页面和接口对「谁能做什么」的回答永远一致。

- **前置故事**：EN-01
- **平台能力**：CAP-OPIK-AUTH（会话凭据、工作区名、请求地址、权限名；放行时返回操作人和工作区标识）
- **范围外**：Key 凭据的鉴权（US-SA-04）；自定义角色（US-ROLE-02、US-ROLE-04）；页面上的菜单和按钮（US-NAV-01、US-NAV-02）
- **原型参照**：函数 `roleIn()`、`hasPerm()`、`pm()`、`isAdmin()`、`myWs()`；常量 `PERMS`；[规则 1 角色与权限](../rules.md#1-角色与权限)；[权限对照表](../../design/opik-permission-mapping.md)

```gherkin
Scenario Outline: 已登录的成员按角色放行或被拒
  Given <人物> 已登录
  When 他在 <工作区> 发起需要「<权限>」的请求
  Then 请求<结果>

  Examples:
    | 人物 | 工作区            | 权限                   | 结果 |
    | 王磊 | rd-agent-platform | 创建项目       | 放行 |
    | 刘洋 | rd-agent-platform | 创建项目       | 被拒 |
    | 刘洋 | rd-agent-platform | 查看提示词     | 放行 |
    | 刘洋 | rd-agent-platform | 打分和评论     | 被拒 |
    | 陈静 | cs-chatbot        | 打分和评论     | 放行 |
    | 陈静 | cs-chatbot        | 查看提示词     | 被拒 |
    | 李娜 | rd-agent-platform | 配置 AI 供应商 | 放行 |
    | 王磊 | rd-agent-platform | 配置 AI 供应商 | 被拒 |

Scenario: 一个接口声明了两个权限名时两个都要有
  Given 陈静在 cs-chatbot 是「标注」，有「查看项目与 trace 数据」，没有「编辑数据集」
  When 她请求把一条 trace 加进数据集，这个接口同时需要这两项
  Then 请求被拒

Scenario: 不是成员的工作区一律被拒
  Given 刘洋只是 rd-agent-platform 的成员
  When 他请求 cs-chatbot 的项目列表
  Then 请求被拒，返回 403

Scenario: 同一个人在不同工作区按各自的角色计算
  Given 李娜在 rd-agent-platform 是「管理」，在 cs-chatbot 是「读写」
  When 她在 cs-chatbot 发起需要「配置 AI 供应商」的请求
  Then 请求被拒

Scenario: 平台管理员在任何未归档的工作区按「管理」计算
  Given 张伟是平台管理员，不是 risk-llm-eval 的成员
  When 他在 risk-llm-eval 发起需要「配置工作区」的请求
  Then 请求放行

Scenario: 放行时 Opik 知道是谁、在哪个工作区
  When 王磊在 rd-agent-platform 创建项目 tmp-check
  Then 项目只出现在 rd-agent-platform 的项目列表里
  And 项目的创建人显示为 wang.lei

Scenario: 没带权限名的写入接口按地址表判定
  Given 刘洋在 rd-agent-platform 是「只读」
  When 他带自己的会话向 OTLP 接收地址上报链路数据
  Then 请求被拒，rd-agent-platform 没有新增 trace

Scenario: 没带权限名的读取接口是成员就放行
  Given 陈静在 cs-chatbot 是「标注」
  When 她读取 cs-chatbot 的 trace 列表
  Then 请求放行

Scenario: 认不出的权限名一律被拒
  When Opik 回调时带了一个权限名目录里没有的名字
  Then 请求被拒，即使发起人是「管理」角色或平台管理员

Scenario: 地址表里没有的地址一律被拒
  When Opik 回调时没带权限名，请求地址也不在地址表里
  Then 请求被拒，即使发起人是「管理」角色或平台管理员

Scenario: 目录和地址表与当前的 Opik 版本对得上
  When 重新扫描基线版本的全部接口
  Then 每个权限名都在目录里
  And 每个没带权限名的接口地址和方法都在地址表里

Scenario: 部署配置里的初始平台管理员
  Given 部署配置的初始平台管理员名单里有 zhang.wei
  When 张伟首次登录
  Then 他是平台管理员

Scenario: 没有登录的请求返回未认证
  When 不带会话请求 rd-agent-platform 的项目列表
  Then 返回 401
```

> **待确认**：初始平台管理员见待确认问题 Q5。地址表里还要实测的几处见[权限对照表](../../design/opik-permission-mapping.md)第八节。

### EN-04 新增界面的中英文切换 · P0

> 作为**员工**，我想要新增的界面默认是中文、需要时切成英文，**以便**用自己习惯的语言操作。

- **前置故事**：EN-01
- **平台能力**：CAP-OPIK-FE（头像菜单槽位）
- **范围外**：Opik 原有页面的中文（EN-06）
- **原型参照**：函数 `t()`、`langLink()`、`rl()`；头像菜单的「语言」；[规则 8 语言](../rules.md#8-语言)

```gherkin
Scenario: 默认中文
  Given 一个从未打开过本产品的浏览器
  When 打开登录页
  Then 按钮文案为「使用企业账号登录」

Scenario: 在登录页切换为英文
  When 点击登录页右上角的「English」
  Then 按钮文案变为「Sign in with company account」，切换链接变为「中文」

Scenario: 在头像菜单切换并记住选择
  Given 李娜已登录，界面是中文
  When 她在头像菜单点击「语言」
  Then 界面变为英文
  And 刷新页面、退出再登录后仍是英文

Scenario: 默认角色名随语言变化
  Given 李娜把界面切成了英文
  When 她打开 rd-agent-platform 的成员列表
  Then 王磊的角色显示为「Write」

Scenario: 用户输入的内容不翻译
  Given 界面是英文
  When 李娜打开服务账号列表
  Then support-agent-prod 的用途仍显示「客服 Agent 线上服务运行时读取提示词」

Scenario: 原有页面暂时保持英文
  Given 界面是中文，EN-06 尚未交付
  When 王磊打开 rd-agent-platform 的「项目」页
  Then 页面标题是「Projects」，页面不报错
```

### EN-06 Opik 原有页面中文化 · P2

> 作为**员工**，我想要 Opik 原有的页面也显示中文，**以便**整个产品用同一种语言，不用在中英文之间来回切换。

- **前置故事**：EN-04
- **平台能力**：CAP-OPIK-FE
- **范围外**：翻译用户数据；修改 Opik 的源文件
- **原型参照**：函数 `tc()`；`projNav()`、`pProjects()`、`CORE` 里每一处 `tc('中文','English')` 给出了译法

```gherkin
Scenario: 中文界面下原有菜单和标题是中文
  Given 王磊的界面语言是中文
  When 他进入 rd-agent-platform 的项目 support-agent
  Then 左侧菜单显示「日志」「提示词库」「数据集」「实验」「标注队列」
  And 打开「日志」，页面标题是「日志」

Scenario: 原有页面的按钮和表头是中文
  When 王磊打开「项目」页
  Then 按钮显示「新建项目」，表头有「名称」「最近更新」

Scenario: 切换为英文后恢复原文
  When 王磊在头像菜单把语言切成英文
  Then 「项目」页的标题是「Projects」，按钮是「Create project」

Scenario: 没有收进词表的文字保留英文
  Given 词表里没有某个页面上的一句说明文字
  When 王磊在中文界面下打开这个页面
  Then 这句话显示英文原文，页面功能正常，控制台没有报错

Scenario: 用户数据不被翻译
  Given 项目名为 support-agent，某条 trace 的输入是「Projects 怎么建」
  When 王磊在中文界面下查看
  Then 项目名仍是 support-agent，trace 的输入一字不变
```

> **待确认**：实现方式见待确认问题 Q9，本故事按「运行时翻译层加词表」实现。
