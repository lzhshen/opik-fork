# 场景五：成员的日常使用 · 用户故事

这一册是所有成员都会用到的页面，见[主文档](../README.md#场景五成员的日常使用)。故事的写法和完成定义见[故事约定](README.md)。登录、登录后的去向和按角色显示菜单在[场景一](01-onboarding.md)，语言切换在[支撑](00-foundation.md)。

## 工作区切换

### US-NAV-03 工作区切换器 · P0

> 作为**加入了多个工作区的成员**，我想要在它们之间快速切换，**以便**不用退出重登，也不用记网址。

- **前置故事**：US-AUTH-02
- **平台能力**：CAP-OPIK-FE（侧边栏的工作区切换器槽位）
- **范围外**：平台管理员进入任意工作区（US-WS-05）
- **原型参照**：`wsSelector()`；动作 `switchWs`、`pin`；函数 `visit()`、`myWs()`

```gherkin
Scenario: 只列出自己加入的工作区
  When 李娜点击左上角的工作区名
  Then 切换器列出 rd-agent-platform 和 cs-chatbot，没有 risk-llm-eval

Scenario: 切换后按新工作区的角色显示
  Given 李娜在 rd-agent-platform，角色是「管理」
  When 她在切换器里点击 cs-chatbot
  Then 进入 cs-chatbot 的「概览」
  And 左上角显示「工作区 · 读写」，左侧菜单里没有「配置」和「访问管理」

Scenario: 搜索
  When 李娜在切换器的搜索框输入「cs」
  Then 只剩 cs-chatbot
  When 她输入「xyz」
  Then 显示「没有找到工作区」

Scenario: 置顶
  When 李娜点击 cs-chatbot 一行的星标
  Then cs-chatbot 出现在「已置顶」分组里
  And 刷新页面、退出再登录后它仍在「已置顶」

Scenario: 最近访问
  Given 李娜没有置顶任何工作区，刚从 rd-agent-platform 切到 cs-chatbot
  When 她再次打开切换器
  Then 「最近访问」分组里 cs-chatbot 在前，rd-agent-platform 在后
  And 「最近访问」最多显示 5 个，其余的在「其他工作区」里

Scenario: 被移出的工作区从切换器里消失
  Given 周婷把李娜移出了 cs-chatbot
  When 李娜打开切换器
  Then 只剩 rd-agent-platform，「已置顶」和「最近访问」里也没有 cs-chatbot
```

## 概览

### US-OVW-01 工作区概览（成员视角） · P0

> 作为**工作区成员**，我想要进入工作区后先看到这里有哪些项目、我是什么角色、需要更多权限时该找谁，**以便**很快开始工作，遇到权限问题也知道下一步。

- **前置故事**：US-NAV-01
- **平台能力**：CAP-OPIK-API（项目列表、trace 数和最近更新）、CAP-DIR（管理者的姓名和部门）
- **范围外**：管理者多看到的内容（US-OVW-02）；「近 30 日 span 数」卡片（US-ADM-02）；「最近操作」（US-AUD-04）
- **原型参照**：`pOverview()` 里 `mgr` 为假的部分；函数 `roleDesc()`、`managersOf()`

```gherkin
Scenario: 数字卡片
  When 刘洋打开 rd-agent-platform 的「概览」
  Then 卡片显示项目数 3、成员数 3 和创建时间 2026-11-03

Scenario: 项目列表
  When 刘洋查看「项目 (3)」一节
  Then 列出 support-agent、rag-search、code-review-bot，各带 trace 数和最近更新
  And 点击 support-agent 进入这个项目
  And 点击「全部项目 →」进入「项目」页

Scenario: 项目多于 5 个时只显示前 5 个
  Given 某个工作区有 7 个项目
  When 成员打开它的「概览」
  Then 标题显示「项目 (7)」，表里只有 5 行

Scenario Outline: 我的角色和它能做什么
  When <人物> 打开 <工作区> 的「概览」
  Then 「我的角色」显示「<角色>」和说明「<说明>」

  Examples:
    | 人物 | 工作区            | 角色 | 说明                               |
    | 王磊 | rd-agent-platform | 读写 | 可创建项目、上报 trace、运行实验。 |
    | 刘洋 | rd-agent-platform | 只读 | 可查看数据，不能修改。             |
    | 陈静 | cs-chatbot        | 标注 | 可查看数据并添加标注与反馈。       |

Scenario: 告诉他该找哪位管理者
  When 刘洋查看「我的角色」一节
  Then 下方写着「需要更多权限或添加同事，请联系本工作区的管理者：」
  And 列出「李娜」「li.na · 研发 · Agent 组」

Scenario: 工作区没有管理者
  Given 王磊所在的某个工作区里没有任何角色为「管理」的成员
  When 王磊打开这个工作区的「概览」
  Then 管理者的位置显示「暂无管理者，请联系平台管理员」

Scenario: 还没有项目
  Given 赵敏是新建的 rd-search-team 的成员，里面还没有项目
  When 她打开「概览」
  Then 「项目 (0)」一节显示「还没有项目」
```
