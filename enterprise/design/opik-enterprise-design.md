# Opik 企业版自建 技术方案

> - **输入**：`enterprise/prd/`（5 个核心场景、43 个故事、8 节业务规则共 52 条）和 `enterprise/decisions.md`
> - **底稿**：`opik-enterprise-design-notes.md`（事件 64 条、每条规则归谁、试过的切法、走查、两轮对齐的问答），不需要评审
> - **待确认**：10 项。技术上的 3 项见 3.1.1（四类不在工作区里的页面怎样挂、接口级测试用什么）和 3.1.2（回调里发出的事件怎样送）；PRD 没写到、按暂定处理建模的 7 项见 3.2.1、3.3.1、3.4、3.5、3.6、3.7 各节的「待确认」

# 1 方案背景与目标

## 1.1 背景与目标

开源版 Opik 没有登录，所有人共用一个工作区。本方案在不改 Opik 代码的前提下，给它加上「谁能进、能进哪里、能做什么、应用用什么身份调用」这一层。做成之后，每个项目组有一块别的组看不到的工作区，里面每个人、每个应用能做什么由角色决定，每个管理操作都查得到是谁做的。

## 1.2 范围

**范围内**：认证服务的六个上下文：访问判定、工作区与授权、服务账号、身份与会话、审计、用量（P2）；它们的模型、接口、代码结构，以及 Opik 前端插件向哪一块取什么。

**范围外**：追踪、提示词、数据集、实验、标注这些原有功能，由既有的 Opik 负责，不改它的代码。UASS 适配器的生产实现，进入生产部署时补。个人 Key、限流配额、通知、邀请、按项目授权、删除工作区，PRD 定为本期不做。前端插件的页面长什么样，见 PRD 的界面分册和原型。范例应用在系统之外。

# 2 战略设计

## 2.1 领域分析：事件风暴与子域分类

每个方框是一件业务上发生了的事，第二行写它归哪个上下文；箭头上写的是谁做了什么让它发生，虚线是附带的自动反应。颜色表示分类：琥珀色是核心域，靛紫色是支撑域，青绿色是通用域，灰蓝色是起点、既有的 Opik 和系统外。粗边框是「之后说的就是另一回事了」的事件，边界多半划在这里。

**场景一：新项目组入驻**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["平台管理员：创建工作区"]) --> E1["工作区已创建<br/>· 工作区与授权"]
    E1 -->|"平台管理员：指定管理者"| E3["管理者已指定<br/>· 工作区与授权"]
    E3 -->|"管理者：企业账号登录"| E5["登录已成功<br/>· 身份与会话"]
    E5 -->|"首次登录，自动"| E6["用户已建档<br/>· 身份与会话"]
    E5 -->|"管理者：从员工目录选人加入"| E13["成员已添加<br/>· 工作区与授权"]
    E13 -->|"新成员：登录后在 Opik 里操作<br/>角色有这项权限"| E15["访问已放行<br/>· 访问判定"]
    E13 -->|"角色没有这项权限<br/>或不是成员"| E17["访问已拒绝<br/>· 访问判定"]
    E15 -->|"成员：创建项目、看日志"| E18["项目已创建等<br/>· 既有：Opik"]
    E1 -.->|"自动"| A1["审计记录已写入<br/>· 审计"]
    E13 -.->|"自动"| A1

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E1,E3,E13,E15,E17 core
    class E5,E6 supporting
    class A1 generic
    class S,E18 start
    style E13 stroke-width:4px
    style E15 stroke-width:4px
```

「成员已添加」之前说的是谁在哪个工作区、是什么角色；之后每一次请求问的是放不放行，要同时看是谁、工作区状态和角色。「访问已放行」之后是既有的 Opik 自己的事。登录只回答「这是谁」，所以身份另成一块。

**场景二：应用接入数据**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["工作区管理者：申请服务账号"]) --> E19["服务账号申请已提交<br/>· 服务账号"]
    E19 -->|"平台管理员：通过"| E22["服务账号已生效<br/>· 服务账号"]
    E19 -->|"申请人：撤回<br/>平台管理员：驳回"| E23["申请已撤回或已驳回<br/>· 服务账号"]
    E22 -->|"管理者：新增 Key"| E26["Key 已生成<br/>· 服务账号"]
    E26 -->|"应用开发人员：配进范例应用，发对话"| E29["链路数据已发出<br/>· 系统外，范例应用"]
    E29 -->|"Opik 回调，自动<br/>所属工作区、读写角色"| E30["Key 访问已放行<br/>· 访问判定"]
    E29 -->|"别的工作区、只读写入<br/>工作区已归档、Key 已删"| E31["Key 访问已拒绝<br/>· 访问判定"]
    E30 --> E34["链路数据已入库<br/>· 既有：Opik"]
    E30 -.->|"自动"| E33["最近使用时间已更新<br/>· 服务账号"]
    E31 -.->|"自动"| A2["审计记录已写入<br/>· 审计"]

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E30,E31 core
    class E19,E22,E23,E26,E33 supporting
    class A2 generic
    class S,E29,E34 start
    style E26 stroke-width:4px
```

「Key 已生成」之前是一个应用身份从申请到拿到凭据，规则 4 的名称、角色、状态都只看服务账号自己。之后是每一次请求放不放行，还要看工作区有没有归档、角色有什么权限，所以判定不放在服务账号里。

**场景三：平台管理员的管理后台（上：工作区、用户、角色）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["平台管理员"]) -->|"归档工作区"| E36["工作区已归档<br/>· 工作区与授权"]
    E36 -->|"平台管理员：恢复"| E38["工作区已恢复<br/>· 工作区与授权"]
    S -->|"取消管理者身份"| E35["管理者身份已取消<br/>· 工作区与授权"]
    S -->|"创建自定义角色"| E44["自定义角色已创建<br/>· 工作区与授权"]
    E44 -->|"平台管理员：修改"| E46["自定义角色已修改<br/>· 工作区与授权"]
    S -->|"改平台角色"| E39["平台角色已修改<br/>· 身份与会话"]
    S -->|"停用账号"| E41["账号已停用<br/>· 身份与会话"]
    E41 -->|"平台管理员：恢复"| E43["账号已恢复<br/>· 身份与会话"]
    E36 -->|"成员或应用的下一次请求，自动"| R["访问已拒绝或已放行<br/>按新的状态和权限<br/>· 访问判定"]
    E41 -->|"他的下一次请求，自动"| R
    E46 -->|"使用者的下一次请求，自动"| R

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E35,E36,E38,E44,E46,R core
    class E39,E41,E43 supporting
    class S start
```

每个管理动作只改一块的数据。后果不是那一块去通知谁，而是下一次请求时访问判定现查出来的，所以归档不用改服务账号，恢复后一切照旧。

**场景三：平台管理员的管理后台（下：审计）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    M(["各块做成一个管理操作<br/>或有人登录成功、失败、退出"]) -.->|"自动"| E49["审计记录已写入<br/>· 审计"]
    K(["访问判定拒绝一把 Key<br/>或处理一个删除类的数据请求"]) -.->|"自动"| E49
    P(["平台管理员：改保留期"]) --> E52["审计保留期已修改<br/>· 审计"]
    E52 -.->|"自动"| E49
    T(["定时"]) -->|"超过保留期"| E53["过期审计记录已清除<br/>· 审计"]

    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E49,E52,E53 generic
    class M,K,P,T start
```

审计只接别人的事件，自己只有「保留期四选一」一条取值规则，没有哪一块等它的结果。

**场景四：工作区管理者的概览与访问管理**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["工作区管理者"]) -->|"改成员角色<br/>含改成自定义角色"| E55["成员角色已修改<br/>· 工作区与授权"]
    S -->|"移出成员"| E57["成员已移除<br/>· 工作区与授权"]
    S -->|"动最后一名管理者<br/>或改自己、移除自己"| E56["修改或移除已拒绝<br/>· 工作区与授权"]
    S -->|"删除服务账号"| E59["服务账号已删除<br/>· 服务账号"]
    E55 -->|"对方的下一次请求，自动"| R["访问已放行或已拒绝<br/>· 访问判定"]
    E57 -->|"对方的下一次请求，自动"| R
    E59 -->|"应用带旧 Key 的下一次请求，自动"| RK["Key 访问已拒绝<br/>· 访问判定"]
    E55 -.->|"自动"| A["审计记录已写入<br/>· 审计"]
    E59 -.->|"自动"| A
    RK -.->|"自动"| A

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E55,E56,E57,R,RK core
    class E59 supporting
    class A generic
    class S start
```

「工作区至少保留一名管理者」在这里拦住工作区管理者，在场景三里又不拦平台管理员。它判断时要同时看工作区和全部成员，所以工作区和成员在同一块。

**场景五：成员的日常使用**

不画图：这个场景归本系统的事件只有 1 个，就是切换工作区之后每一次请求的「访问已放行或已拒绝」（访问判定）。置顶、最近访问是界面偏好，对齐时定为和语言一样存在本人浏览器，不进任何上下文；切换器和概览都是只读的，没有事件。

**子域分类**

分类是在本方案新建的部分里比的：整个产品的核心仍是 Opik 的追踪和评测，权限这一层对产品来说是支撑；下面的「核心域」只是说新建的六块里哪几块最值得下功夫。分类在第二轮对齐时确认过。

| 上下文 | 分类 | 为什么是这一类 | 内部怎样写 |
|---|---|---|---|
| 访问判定 `Access` | 核心域 | 新建部分存在的理由，Opik 的每个请求都问它；自己不存状态，6 条规则都是放不放行，要把平台角色、工作区状态、角色的权限、Key 的归属合成一个答案 | 领域模型，以领域服务为主 |
| 工作区与授权 `Workspace` | 核心域 | 3 个有生命周期的对象（工作区、成员关系、自定义角色）；22 条规则，「最后一名管理者」「一个工作区一个角色」「在用的角色不能删」互相牵扯 | 领域模型 |
| 服务账号 `ServiceAccount` | 支撑域 | 2 个状态加 Key；9 条规则，状态是一条直线，规则不牵扯别的块 | 领域模型，从简 |
| 身份与会话 `Identity` | 支撑域 | 用户 2 个状态，外加会话；6 条规则；登录认证和搜员工是通用能力，走南向的两个适配器 | 领域模型，从简 |
| 审计 `Audit` | 通用域 | 只追加；5 条规则里只有「保留期四选一」是取值规则 | 不建模：追加写、查询、定时清除 |
| 用量 `Usage`（P2 建） | 支撑域 | 没有状态，没有规则，只把外部的用量数据翻译成每天、每个工作区的 span 数 | 不建模：查询，南向一个适配器 |
| Opik | 既有，不在本方案设计范围 | 追踪、提示词、数据集、实验、标注等原有功能 | 不设计，不改代码 |

没有这样切：
- 服务账号并进工作区与授权，当作「不是人的成员」。说得通，对齐时比过、没有选，起决定作用的是常见的变化落在哪：8 种里有 4 种会落在最大的那一块上，现在的切法只有 1 种。
- 再把判定也并进去，新建的只剩三块。说得通，没有选，起决定作用的同样是变化的落点和体量：一块装下 58 个事件里的 38 个、48 条规则里的 37 条。
- 判定并进工作区与授权、服务账号仍然单独。服务账号要问它工作区是否可用，它判定 Key 时又要问服务账号，两块互相调用。
- 按「先认证、后授权」切。一把 Key 是否有效取决于服务账号的状态，规则 4 的「Key 的效力」表会被拆成两半。

**怎样检验过**

| 检验 | 结果 |
|---|---|
| 每个上下文过六问（目的、语言、业务决策、分类、协作、归属） | 6 块里 5 块全过，1 处有信号但接受，没有因此改切法；一个团队负责全部，「归属」不适用 |
| 试过的切法 | 共 11 种：放弃 8 种；另外 3 种过了门槛，并排比过四个维度，第一轮对齐时选了现在这种，没选的两种见上 |
| 另一个子代理只拿事件清单独立切一遍 | 做过一次，之后没有重做：64 个事件里 57 个与我最初的切法一致，不一致的 7 个都指向「判定要不要单独成块」，采纳后拆出了访问判定；它切出的五块和现在建的五块相同，还剩 3 个界面偏好的归属不一致 |
| 拿 5 个核心场景走一遍 | 没有互相调用，没有来回穿越的边界，消息里只传标识和公开的几项；每次 Opik 回调，访问判定要向 2 块要信息 |
| 拿今后可能的变化检验 | 8 种里 5 种只动一块，2 种动两块，落在最大那块的 1 种；动得最多的是「加部门管理员」，动 3 块 |

这些检验说明切法自洽、比试过的其他切法代价小；实际跑起来是不是这样要到实现时才知道。分类是我的判断；独立切法用的事件清单是我写的，措辞可能带着我的倾向，而且它当时没看到只读的故事。

实现时出现这些信号就回头看划分：服务账号和工作区与授权之间出现了必须同时成立的规则或反方向的调用；加一个管理操作总要同时改访问判定和业务块两处的规则；访问判定为了性能开始自己留一份成员、角色或 Key 的数据；某个业务块里出现了只为拼页面去读别的块的接口；每加一种审计事件都要改审计的代码。

## 2.2 上下文划分与系统架构

实线是调用，箭头从调用方指向被调用方；虚线是事件，箭头从发出方指向接收方；外层的框是交付的整体，内层的框是本方案新建的部分。

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart TB
    EMP(["员工<br/>平台管理员、工作区管理者、成员"])
    APP(["应用<br/>带服务账号的 Key"])
    subgraph PROD["Opik 企业版（交付的整体）"]
        OPIK["Opik<br/>既有，不改"]
        subgraph SYS["本方案新建：认证服务"]
            ACC["访问判定 Access<br/>核心域"]
            WS["工作区与授权 Workspace<br/>核心域"]
            SA["服务账号 ServiceAccount<br/>支撑域"]
            ID["身份与会话 Identity<br/>支撑域"]
            AUD["审计 Audit<br/>通用域"]
            USE["用量 Usage<br/>支撑域，P2 建"]
        end
    end
    IDP["身份源和员工目录<br/>外部，UASS，开发测试用 OIDC"]
    USG["用量统计<br/>外部，来源待定"]

    EMP -->|"登录"| ID
    EMP -->|"管理和查看：先判定，再进各块"| ACC
    EMP -->|"用原有页面"| OPIK
    APP -->|"带 Key 调用、上报"| OPIK
    OPIK -->|"每个请求：放不放行<br/>契约由 Opik 定，经防腐层"| ACC
    ACC -->|"这个会话是谁"| ID
    ACC -->|"这把 Key 是谁的"| SA
    ACC -->|"工作区状态、权限集"| WS
    SA -->|"工作区是否可用"| WS
    WS -->|"是不是员工<br/>是不是平台管理员"| ID
    ID -->|"认证、搜员工<br/>经防腐层"| IDP
    USE -->|"每日 span 数<br/>经防腐层"| USG
    WS -.->|"工作区、成员、角色的事件"| AUD
    SA -.->|"服务账号、Key 的事件"| AUD
    ID -.->|"登录、用户的事件"| AUD
    ACC -.->|"Key 访问已拒绝"| AUD
    ACC -.->|"Key 访问已放行"| SA

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef external fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class ACC,WS core
    class SA,ID,USE supporting
    class AUD generic
    class EMP,APP,OPIK,IDP,USG external
    style PROD fill:#0f172a,stroke:#475569,color:#cbd5e1
    style SYS fill:#0f172a,stroke:#475569,color:#cbd5e1
```

图上省略了过了判定之后进入各业务块的线。一个上下文落到代码就是一个模块，新建的六块都在认证服务这一个部署单元里；前端插件不是上下文，是它们的界面：随 Opik 前端构建，挂在它的插件槽位里，要几块数据的页面由它分别向各块和 Opik 取，后端没有替它拼数据的块。

| 上下文 | 负责什么 | 体量 | 为什么单独成块 |
|---|---|---|---|
| 访问判定 `Access` | 对每一次请求回答放不放行：Opik 的回调、认证服务自己的接口、前端要的权限集 | 7 个事件，6 条规则，不存状态 | 硬理由，依赖方向：判断时要读身份、工作区、服务账号三块，并进最该去的工作区与授权，会和服务账号互相调用。回调的请求和应答的样子由 Opik 定，在这一块里翻译 |
| 工作区与授权 `Workspace` | 谁在哪个工作区是什么角色，每个角色含哪些权限：工作区、成员、角色目录 | 19 个事件，22 条规则 | 最大的一块，别的块围着它转：「最后一名管理者」「一个工作区里只有一个角色」「有成员在用的角色不能删」判断时看的是同一批信息，拆不开 |
| 服务账号 `ServiceAccount` | 应用的身份：申请、审核、生成和删除 Key，认出一把 Key 是谁的 | 12 个事件，9 条规则 | 没有硬理由，体量够、变化原因不同：规则 4 自成一组，有自己的状态；审核流程和 Key 的策略会单独变（Q3、Q14）；它和成员之间没有必须同时成立的规则。并进工作区与授权也说得通，第一轮对齐时定为独立 |
| 身份与会话 `Identity` | 认出这是谁：登录、会话、用户档案、平台角色、停用 | 14 个事件，6 条规则 | 硬理由，词的意思不同：这里的「成员」「角色」是平台层面的（普通成员、平台管理员），工作区与授权里是某个工作区里的成员和角色。身份源和员工目录的适配器在它的南向，换成 UASS 时只动它 |
| 审计 `Audit` | 接各块的事件留痕，供查询和导出，按保留期清除 | 6 个事件，5 条规则 | 硬理由，依赖方向：四块都往它送事件，并进其中任何一块，其余三块都要反过来依赖那一块 |
| 用量 `Usage`（P2 建） | 告诉管理员平台和各工作区用了多少数据 | 没有事件，没有规则 | 只读的上下文：数据在外部的用量统计里，前端取不到，要有后端的适配器，适配器是它的南向。做用量趋势（US-ADM-02）时建 |

规则按 `rules.md` 的小标题和列表项数，共 52 条，其中 4 条归界面；事件 64 个里归新建上下文的 58 个。

## 2.3 核心场景的业务协作

**场景一：新项目组入驻**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    actor M as 工作区管理者
    actor U as 新成员
    participant OPIK as Opik（既有）
    participant ACC as 访问判定
    participant WS as 工作区与授权
    participant ID as 身份与会话
    participant IDP as 身份源
    participant AUD as 审计
    PA->>ACC: 创建工作区（入口先问：他是平台管理员吗）
    ACC->>ID: 这个会话是谁，是不是平台管理员
    PA->>WS: 创建工作区，指定首位管理者
    WS->>ID: 这个人是不是员工，是不是平台管理员
    WS-->>AUD: 事件：工作区已创建、管理者已指定
    M->>ID: 用企业账号登录
    ID->>IDP: 认证（经防腐层）
    M->>WS: 从员工目录选人，按角色加入
    WS->>ID: 被选的人是不是员工，是不是平台管理员
    WS-->>AUD: 事件：成员已添加
    U->>ID: 登录
    U->>OPIK: 创建项目
    OPIK->>ACC: 放不放行（会话、工作区、所需权限）
    ACC->>ID: 这个会话是谁，账号正常吗
    ACC->>WS: 工作区正常吗，这个人有哪些权限
    ACC-->>OPIK: 放行，告诉它操作人和工作区
```

每个管理请求进入业务块之前都先过访问判定，只在第 1、2 步画出，后面的图不再重复。

**场景二：应用接入数据**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    actor PA as 平台管理员
    actor APP as 应用
    participant OPIK as Opik（既有）
    participant ACC as 访问判定
    participant SA as 服务账号
    participant WS as 工作区与授权
    participant AUD as 审计
    M->>SA: 申请服务账号（名称、角色、用途）
    SA->>WS: 这个工作区可用吗
    SA-->>AUD: 事件：服务账号申请已提交
    PA->>SA: 通过
    SA-->>AUD: 事件：服务账号已生效
    M->>SA: 生成 Key，完整内容只显示这一次
    APP->>OPIK: 带 Key 上报链路数据
    OPIK->>ACC: 放不放行（Key、工作区、路径）
    ACC->>SA: 这把 Key 是谁的，属于哪个工作区，什么角色
    ACC->>WS: 工作区正常吗，这个角色有哪些权限
    alt 所属工作区，读写角色
        ACC-->>OPIK: 放行，操作人是这个服务账号
        ACC-->>SA: 事件：Key 访问已放行（记最近使用时间）
    else 只读的做写入、别的工作区、工作区已归档、Key 已删
        ACC-->>OPIK: 拒绝
        ACC-->>AUD: 事件：Key 访问已拒绝
    end
```

审批和生成 Key 时，服务账号也像第 2 步那样各问一次工作区是否可用：归档期间不能审批、不能生成 Key，申请原样留着，恢复后照旧。

**场景三：平台管理员的管理后台**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    actor X as 成员或应用
    participant FE as 前端插件
    participant OPIK as Opik（既有）
    participant ACC as 访问判定
    participant WS as 工作区与授权
    participant SA as 服务账号
    participant ID as 身份与会话
    participant AUD as 审计
    PA->>FE: 打开管理后台的概览
    FE->>WS: 工作区数，哪些没有管理者
    FE->>SA: 服务账号数，待审批的申请
    FE->>ID: 用户数，近 7 日登录人数
    PA->>WS: 归档工作区
    WS-->>AUD: 事件：工作区已归档
    X->>OPIK: 归档后的下一次请求
    OPIK->>ACC: 放不放行
    ACC->>WS: 工作区正常吗
    ACC-->>OPIK: 拒绝，工作区已归档
    PA->>ID: 停用账号，会话同时作废
    ID-->>AUD: 事件：账号已停用
    PA->>AUD: 查审计、导出、改保留期
```

概览由前端分别向三块取数字和待办再拼起来（第 2 到 4 步），用量趋势（P2）另向用量取。取消管理者身份、改平台角色、管理自定义角色的形状与第 5、6 步相同：只改一块，发一个事件，判定下一次现查。

**场景四：工作区管理者的概览与访问管理**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    actor X as 成员或应用
    participant OPIK as Opik（既有）
    participant ACC as 访问判定
    participant WS as 工作区与授权
    participant SA as 服务账号
    participant AUD as 审计
    M->>WS: 改成员角色，或把成员移出
    WS-->>AUD: 事件：成员角色已修改、成员已移除
    X->>OPIK: 对方的下一次请求
    OPIK->>ACC: 放不放行
    ACC->>WS: 这个人现在有哪些权限
    ACC-->>OPIK: 按新角色放行，或拒绝
    M->>SA: 删除服务账号
    SA-->>AUD: 事件：服务账号已删除
    X->>OPIK: 应用带旧 Key 的下一次请求
    OPIK->>ACC: 放不放行
    ACC->>SA: 这把 Key 是谁的
    ACC-->>OPIK: 拒绝，Key 已失效
    ACC-->>AUD: 事件：Key 访问已拒绝
    M->>AUD: 看本工作区的操作记录
```

**场景五：成员的日常使用**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor U as 成员
    participant FE as 前端插件
    participant OPIK as Opik（既有）
    participant ACC as 访问判定
    participant WS as 工作区与授权
    participant ID as 身份与会话
    U->>FE: 切换工作区，打开概览
    FE->>WS: 我加入了哪些工作区（切换器）
    FE->>ACC: 我在这个工作区能做什么（菜单和按钮）
    ACC->>ID: 这个会话是谁
    ACC->>WS: 工作区正常吗，这个人有哪些权限
    FE->>WS: 成员数、我的角色、管理者是谁
    WS->>ID: 管理者的姓名和部门
    FE->>OPIK: 项目、trace 数、最近更新
    OPIK->>ACC: 放不放行（同场景一第 13 步）
```

概览同样由前端分别取再拼：成员和角色向工作区与授权取，项目向 Opik 取。置顶、最近访问、上次所在的工作区存在本人浏览器，所以图上没有它们。

**一个上下文自己守不住的规则**

| 规则 | 谁说了算 | 怎样保证 | 有什么空隙 |
|---|---|---|---|
| 规则 2、3、5 停用、移除、改角色、归档之后「立即」失去访问 | 访问判定 | 每次回调当场去问身份与会话、工作区与授权，认证服务自己不缓存 | Opik 对带 Key 的请求会把放行结果缓存 5 秒，PRD 已接受 |
| 规则 4 Key 的效力 | 访问判定 | 当场问服务账号这把 Key 是谁的，问工作区与授权状态和权限 | 同上 |
| 规则 1 平台管理员不能被加为成员 | 工作区与授权 | 加人时当场问身份与会话 | 刚问完这个人就被提为平台管理员：等同「先是成员、后来成为平台管理员」，规则本来允许 |
| 规则 4 服务账号属于一个可用的工作区 | 服务账号 | 申请、直接创建、审批、生成 Key 时当场问工作区与授权 | 刚问完工作区就被归档：归档的工作区里多一条申请或多一把 Key，归档期间这把 Key 一样被判定拒绝，申请也批不了 |
| 规则 7 每个做成的管理操作必有一条审计记录 | 发出事件的那一块 | 审计在同一个事务里同步写，写不进去这次操作也回滚（对齐时定） | 没有；代价是审计出故障时管理操作做不成 |

# 3 上下文内部设计

## 3.1 技术选型与代码结构约定

这一节是所有上下文共用的约定，只写一次。

### 3.1.1 技术选型

| 类别 | 选型 | 依据 | 状态 |
|---|---|---|---|
| 语言、框架、构建 | Java 21、Spring Boot 3、Maven | 对齐时用户确认（第一轮 Q3、第二轮 Q7） | 已定 |
| 部署 | 认证服务是一个独立的服务，单实例；六个上下文都在这一个进程里 | PRD 第 1 节、D1；第二轮 Q7 | 已定 |
| 数据库 | 部署里已有的 MySQL 实例，单独建库 | 第一轮 Q4 | 已定 |
| 数据访问与库表迁移 | MyBatis、Flyway | 第二轮 Q6 | 已定 |
| 会话 | 服务端保存、可以随时作废，和业务数据一起存 MySQL；Cookie 名 `sessionToken` 由 Opik 定 | 规则 5；第二轮 Q7 | 已定 |
| Key 的保存 | 只存散列和前缀，完整内容只在生成时返回一次 | D23、规则 4 | 已定 |
| 上下文之间的事件 | Spring 进程内事件，语义见 3.1.2 | 第一轮 Q5 定了审计同事务同步；其余是建议 | 部分待确认 |
| 定时触发 | Spring 自带的定时任务 | 第二轮 Q7，单实例够用 | 已定 |
| 架构测试 | ArchUnit | 第二轮 Q7 | 已定 |
| 接口级测试 | JUnit 5、Spring Boot Test | 建议：和框架配套。D21 要求每个验收场景对应一条接口级测试 | 待确认 |
| 端到端脚本 | Playwright | 沿用仓库已有的 `tests_end_to_end/e2e` | 沿用已有代码 |
| 身份源 | 适配器接口；开发测试用标准 OIDC，本地用 Keycloak 容器；内置管理员账号是另一种实现；UASS 的实现留空，被选中时启动报错 | D2、EN-02；第二轮 Q7 | 已定 |
| 前端 | 写成 Opik 前端的一个插件，管理后台也在里面，技术栈随宿主 | D1、D13；第一轮 Q6 | 已定 |
| 四类不在工作区里的页面（登录页、管理后台、「没有工作区」页、「账号已停用」页） | 用插件「进入工作区前的预加载」槽位接管 | 插件的路由只能挂在已进入工作区那一层下面。倾向这样做，先在 EN-01 里验证，不通过就由认证服务自己托管这四类页面 | 待确认 |

Opik 和外部的身份源、用量统计自己用什么技术，不在这张表里。

### 3.1.2 上下文之间怎样说话

只有两种方式，外加一处统一拦截：

- **调用**：同一个进程里的方法调用。调用方经自己的 `south` 去调对方 `north/local` 里的应用服务，只传标识和对方 `pl` 里公开的那几项。
- **事件**：发出方发出 `pl` 里的事件类，订阅方在自己的 `north/remote` 里接收。管理操作和登录、退出引出的事件，在发出方的同一个事务里同步送达：审计写不进去，这次操作也回滚，所以不会漏。
- **入口的判定**：认证服务自己的每个接口在入口声明所需身份（已登录、平台管理员、在某个工作区有某项权限），由访问判定统一拦截，各块不调用访问判定。

待确认：访问判定在回调里发出的三种事件（`KeyAccessAllowed`、`KeyAccessDenied`、`DataOperationJudged`）不在任何管理操作的事务里。建议先答复 Opik，再在进程内异步送达，订阅方失败只记日志、不重试，所以最近使用时间和这几类审计记录可能偶尔丢一条。另一种做法是也同步写：不会丢，但审计出故障时所有带 Key 的请求都答不出来。

### 3.1.3 代码结构

认证服务是新代码，一个上下文一个模块，按下面两种结构摆。

**用领域模型的模块**（访问判定、工作区与授权、服务账号、身份与会话）

```
<模块>/
├── north/
│   ├── remote/    进来的入口：接口、事件订阅、定时触发。只做协议转换
│   └── local/     应用服务：开事务、调用领域、发事件。不写业务规则
├── pl/            发布语言 Published Language：对外公开的请求、响应、事件
├── domain/
│   ├── <领域服务>  直接放在 domain 根下
│   └── <聚合名>/   每个聚合一个子包：聚合根和它内部的对象。业务规则写在这里
└── south/
    ├── port/      往外要的东西，只有接口：资源库、别的模块、外部系统
    └── adapter/   上面接口的实现
```

**不用领域模型的模块**（审计、用量）

就是传统的三层，换成同一套目录名。右边写的是它相当于传统写法里的什么。

```
<模块>/
├── north/
│   ├── remote/    相当于 Controller；事件订阅和定时入口也放这里
│   └── local/     相当于 Service：一个操作一段过程，逻辑直接写在这里
├── pl/            相当于对外的 DTO：请求、响应、事件
└── south/         相当于 DAO 和调外部的 Client，连同只装数据的表对象。直接写实现
```

两种结构对外是一样的：别的模块只能用 `pl/` 里的东西和 `north/local/` 里的应用服务。区别只在内部有没有 `domain/`，以及 `south/` 分不分接口和实现。

另有一个不属于任何上下文的小包 `shared/`，只放三样：入口声明所需身份用的注解、「操作人」（账号或服务账号、是不是平台管理员、来源 IP）、事件的公共字段。

### 3.1.4 依赖规则

由 ArchUnit 在构建时检查，不过就不能合并：

1. 聚合不依赖任何别的包。
2. `domain` 只认本模块 `south/port` 里的接口。
3. 访问别的模块只能从 `south` 发起，并且只用对方的 `pl` 和 `north/local`。

两处例外：

- 订阅事件时，`north/remote` 可以用发出方 `pl` 里的事件类。
- `shared/` 谁都可以用，它自己不依赖任何模块。没有它，各块的入口要用访问判定的注解，访问判定又要调各块，模块之间就成了环。

## 3.2 访问判定 Access（核心域，领域模型以领域服务为主）

### 3.2.1 接口与领域模型

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| `authorizeSession`、`authorizeApiKey` | 查询 | Opik，每个请求回调，契约由它定 | 带会话或 Key、工作区名、路径、所需权限，回答放行（操作人、工作区标识）或拒绝（未认证、无权） |
| `authorizeOperation` | 查询 | 认证服务各块的入口，统一拦截 | 入口声明的身份不满足就拒绝 |
| `getMyPermissions` | 查询 | 前端插件 | 我在这个工作区的角色和权限集，用来显示菜单和按钮 |
| `KeyAccessAllowed` | 发出的事件 | 服务账号订阅 | 一把 Key 的请求被放行了 |
| `KeyAccessDenied`、`DataOperationJudged` | 发出的事件 | 审计订阅 | 一把 Key 的请求被拒了；一个删除类的数据请求被放行或被拒了（P3） |

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    class AccessDecision {
        <<领域服务>>
        +decide(subject, workspace, requirement) 放不放行
        +grantOf(subject, workspace) 这个主体在这里能做什么
    }
    class Subject {
        <<值对象>>
        员工 平台管理员 服务账号 未认证
        +countsAsManager() 是否按管理计算
        +boundTo(workspace) Key 是否属于这个工作区
    }
    class Grant {
        <<值对象>>
        +usable() 工作区是否未归档
        +covers(requirement) 权限够不够
    }
    class Requirement {
        <<值对象>>
        已登录 平台管理员 某几项权限
    }
    class Decision {
        <<值对象>>
        ALLOW 放行
        UNAUTHENTICATED 未认证
        FORBIDDEN 无权
        +reason() 拒绝的原因
    }
    AccessDecision ..> Subject : 认出是谁
    AccessDecision ..> Grant : 取权限集
    AccessDecision ..> Requirement : 对照
    AccessDecision ..> Decision : 给出
    note for AccessDecision "守规则 1「平台角色」「没有按项目的授权」「接口同样拒绝」「非成员 403」\n规则 3「没有工作区不能访问」，规则 4「Key 的效力」"
```

这一块不存任何状态，所以没有聚合。规则写在 `AccessDecision` 和几个值对象的方法里：主体自己知道是不是按「管理」计算、Key 属不属于这个工作区，权限集自己判断够不够；入口和应用服务不写判断。

要留意的：6 条规则都由领域服务守，因为判断要看身份、工作区、服务账号三块的信息，没有哪个聚合圈得住。判定和 Opik 真正执行之间，状态可能刚好变了，这一次会按旧状态放过去，下一次请求生效，这就是规则里「立即」的含义。Opik 的权限项名字和路径怎样对应到本系统的 23 项权限，在回调入口的防腐层里翻译，Q12 的归类和「没有声明权限的地址按路径判定」都落在那里。

待确认：Opik 对十几个只读接口有「公开可见」的回退，认证服务答拒绝之后它会换一种方式再问一次，PRD 的契约没有写。暂定对这种再问一律不给，非成员仍然拿不到数据，但返回码可能不是 401、403；在 EN-01 里实测后再定验收里的返回码。

### 3.2.2 核心接口的内部协作

**`authorizeApiKey` 带 Key 的请求放不放行**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    participant OPIK as Opik（既有）
    box rgb(30,27,75) 访问判定
        participant IN as 回调入口<br/>防腐层
        participant APP as 应用服务
        participant AD as AccessDecision<br/>领域服务
    end
    box rgb(4,47,46) 别的上下文
        participant SA as 服务账号
        participant WS as 工作区与授权
        participant AUD as 审计
    end
    OPIK->>IN: Key、工作区名、路径、所需权限
    IN->>APP: 翻译成本系统的权限（authorizeApiKey）
    APP->>AD: 放不放行（decide）
    AD->>SA: 这把 Key 是谁的（resolveApiKey）
    AD->>WS: 工作区的状态，这个角色的权限集（getWorkspaceGrant）
    AD-->>APP: 放行，或拒绝和原因
    APP-->>OPIK: 放行时带上操作人和工作区标识
    APP-->>SA: 事件：KeyAccessAllowed
    APP-->>AUD: 事件：KeyAccessDenied
```

第 8、9 步只发其中一个。`authorizeSession` 形状相同，把服务账号换成身份与会话（`resolveSession`）；`authorizeOperation` 是同一个判定从入口的拦截里进来；`getMyPermissions` 调的是 `grantOf`。

### 3.2.3 代码结构

```
access/
├── north/
│   ├── remote/    Opik 回调的两个入口和防腐层；各块入口的统一拦截；查权限集的接口
│   └── local/     AccessAppService
├── pl/            请求和响应；KeyAccessAllowed、KeyAccessDenied、DataOperationJudged
├── domain/        AccessDecision；Subject、Grant、Requirement、Decision
└── south/
    ├── port/      访问身份与会话、服务账号、工作区与授权的接口
    └── adapter/   上面的实现
```

### 3.2.4 技术难点

每个页面请求都要判定一次（带会话的回调 Opik 不缓存），每次要读两块。做法是同进程调用、按主键或唯一索引查，认证服务自己不留缓存，这样「立即生效」不用另想办法。真的慢了不要先加缓存：那是 2.1 里列的切错信号之一，先回头看划分。

## 3.3 工作区与授权 Workspace（核心域，领域模型）

### 3.3.1 接口与领域模型

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| `createWorkspace` | 命令 | 平台管理员 | 创建工作区，可同时指定首位管理者；名称不合规、重名（含已归档的）、首位管理者不合规时整个拒绝 |
| `assignManager`、`revokeManager` | 命令 | 平台管理员 | 指定管理者：不是成员的加入并成为管理，已是成员的改为管理；取消管理者身份：改为读写，可以是最后一名。指定平台管理员或已是管理者的人时拒绝 |
| `addMembers`、`changeMemberRole`、`removeMember` | 命令 | 工作区管理者，进入工作区的平台管理员 | 加人、改角色、移除。平台管理员、已是成员的人、不在员工目录里的人加不进来；不能改自己、移除自己；工作区管理者不能动最后一名管理者 |
| `archiveWorkspace`、`restoreWorkspace` | 命令 | 平台管理员 | 归档、恢复。只剩一个未归档的时拒绝归档；已归档时上面的成员操作一律拒绝 |
| `createCustomRole`、`reviseCustomRole`、`deleteCustomRole` | 命令 | 平台管理员 | 创建（含复制）、修改、删除自定义角色。重名、带「工作区管理」的权限、有成员在用时删除、动默认角色，都拒绝 |
| `getWorkspaceGrant` | 查询 | 访问判定 | 一个工作区的标识和状态，加上某位成员或某个角色在里面的权限集 |
| `isWorkspaceUsable` | 查询 | 服务账号 | 这个工作区是否存在并且没有归档 |
| `listWorkspaces`、`getWorkspace`、`listMembers`、`listMyWorkspaces`、`countWorkspacesOf`、`listRoles`、`getWorkspaceSummary` | 查询 | 前端插件 | 工作区列表与详情、成员列表、我加入的工作区、几个账号各在几个工作区、角色与权限对照表、概览用的数字和没有管理者的工作区 |
| `WorkspaceCreated`、`WorkspaceArchived`、`WorkspaceRestored`、`ManagerAssigned`、`ManagerRevoked`、`MembersAdded`、`MemberRoleChanged`、`MemberRemoved`、`CustomRoleCreated`、`CustomRoleRevised`、`CustomRoleDeleted` | 发出的事件 | 审计订阅 | 工作区、成员、角色变了 |

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 工作区聚合 {
        class Workspace {
            <<聚合根>>
            +create(name, firstManager) 创建
            +assignManager(account) 指定管理者
            +revokeManager(account) 取消管理者身份
            +addMembers(accounts, role) 加人
            +changeMemberRole(operator, account, role) 改角色
            +removeMember(operator, account) 移除
            +archive() 归档
            +restore() 恢复
        }
        class Membership {
            <<实体>>
            +isManager() 是不是管理者
        }
        class WorkspaceName {
            <<值对象>>
            +of(text) 校验格式
        }
        class WorkspaceStatus {
            <<值对象>>
            ACTIVE 正常
            ARCHIVED 已归档
        }
    }
    class MemberEligibility {
        <<领域服务>>
        +check(accounts) 这些人能不能加进来
    }
    class WorkspaceRegistry {
        <<领域服务>>
        +nameIsFree(name) 名称有没有被占
        +canArchive(workspace) 归档后是否还剩一个
    }
    Workspace *-- Membership
    Workspace *-- WorkspaceName
    Workspace *-- WorkspaceStatus
    Membership ..> Role : 只记角色的标识
    MemberEligibility ..> Workspace : 加人和指定管理者之前判定
    WorkspaceRegistry ..> Workspace : 看全部工作区
    note for Workspace "守规则 1「一个工作区里只有一个角色」\n规则 2「名称」「管理者」「状态」「最后一名管理者」\n规则 3「准入」「添加」「修改角色」「移除」"
    note for MemberEligibility "守规则 1「平台管理员不能被加为成员」"
    note for WorkspaceRegistry "守规则 2 名称唯一、「至少保留一个未归档」"
```

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 角色聚合 {
        class Role {
            <<聚合根>>
            +defineCustom(name, base, adjustments) 创建自定义角色
            +copyOf(source) 复制出一个自定义角色
            +revise(name, base, adjustments) 修改
            +retire() 删除
            +permissions() 算出权限集
        }
        class PermissionSet {
            <<值对象>>
            +adjust(added, removed) 在基础角色上增减
            +contains(permission) 有没有这一项
        }
        class Permission {
            <<值对象>>
            23 项 分五组
            +managementOnly() 是否只属于管理
        }
        class RoleKind {
            <<值对象>>
            DEFAULT 默认
            CUSTOM 自定义
        }
    }
    class RoleCatalog {
        <<领域服务>>
        +nameIsFree(name) 是否重名
        +canRetire(role) 有没有成员在用
    }
    Role *-- PermissionSet
    Role *-- RoleKind
    PermissionSet *-- Permission
    RoleCatalog ..> Role : 看全部角色
    RoleCatalog ..> Workspace : 查谁在用这个角色
    note for Role "守规则 1 的权限矩阵、默认角色不可改不可删、「工作区管理」五项只属于管理\n规则 6「基础角色」「不可勾选」「复制」「修改」"
    note for RoleCatalog "守规则 6「名称」「删除」"
```

充血体现在：成员只能经 `Workspace` 的方法增减和改角色，方法自己检查工作区是不是已归档、这个人是不是已经是成员、动的是不是最后一名管理者、操作人是不是在改自己；自定义角色只能经 `Role` 的方法改，方法自己拒绝默认角色和「工作区管理」那五项。工作区的状态见 PRD 规则 2 的状态图，这里不重画。

要留意的：

- 成员放在 `Workspace` 聚合里面，不单独成聚合：「最后一名管理者」「一个工作区里只有一个角色」都要同时看这个工作区的全部成员。代价是两位管理者同时改成员时，后保存的那一位要重试。
- 规则 1「平台管理员不能被加为成员」：一个人是不是平台管理员在身份与会话里，所以交给领域服务 `MemberEligibility` 在加人之前去问。
- 规则 2 的名称唯一和「至少保留一个未归档」要看全部工作区，规则 6 的「名称」「删除」要看全部角色和全部工作区的成员，单个聚合看不到，分别交给 `WorkspaceRegistry` 和 `RoleCatalog`。
- 改角色和移除的方法带着操作人：平台管理员进入工作区后用的是同一个页面、同一个接口，但「最后一名管理者」只拦工作区管理者。

待确认：PRD 没写到的两处按暂定处理建模。创建工作区时带的首位管理者不合规，整个创建被拒。已归档工作区的项目数取不到（平台管理员不能进入已归档的工作区，前端向 Opik 取时会被拒），列表上显示「—」。

### 3.3.2 核心接口的内部协作

**`addMembers` 添加成员**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    box rgb(30,27,75) 工作区与授权
        participant APP as 应用服务
        participant ME as MemberEligibility<br/>领域服务
        participant W as Workspace<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant ID as 身份与会话
        participant AUD as 审计
    end
    M->>APP: 选好的人和角色（addMembers）
    APP->>ME: 这些人能不能加进来（check）
    ME->>ID: 是不是员工，是不是平台管理员（lookupEmployees）
    ME-->>APP: 能
    APP->>W: 加人（addMembers）
    W->>W: 已归档就拒绝，有人已是成员就拒绝
    W-->>APP: 成员已添加
    APP-->>AUD: 事件：MembersAdded，同一个事务
```

`createWorkspace`、`assignManager` 多一步问 `WorkspaceRegistry` 或同样先过 `MemberEligibility`；`archiveWorkspace`、`deleteCustomRole` 先问对应的领域服务再调聚合的方法。其余接口都是应用服务取出聚合、调它的一个方法、保存、发事件。

### 3.3.3 代码结构

```
workspace/
├── north/
│   ├── remote/    接口
│   └── local/     WorkspaceAppService、RoleAppService
├── pl/            请求和响应；3.3.1 表里的 11 个事件
├── domain/
│   ├── MemberEligibility、WorkspaceRegistry、RoleCatalog
│   ├── workspace/ Workspace、Membership、WorkspaceName、WorkspaceStatus
│   └── role/      Role、PermissionSet、Permission、RoleKind
└── south/
    ├── port/      WorkspaceRepository、RoleRepository；访问身份与会话的接口
    └── adapter/   上面的实现
```

### 3.3.4 技术难点

三条要看「全部」的规则，领域服务判定和保存之间都有空隙，各靠一样东西兜底：

- 一边删自定义角色、一边把它分配给成员：靠成员到角色的外键，后保存的那一方失败。
- 两个人同时用同一个名称建工作区或建角色：靠名称的唯一索引。
- 两位平台管理员同时归档最后两个工作区：归档这一个操作在进程里排队执行（单实例部署，一把锁就够）。

## 3.4 服务账号 ServiceAccount（支撑域，领域模型从简）

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| `applyServiceAccount`、`withdrawApplication` | 命令 | 工作区管理者 | 申请、撤回。名称或用途为空、同工作区重名、角色不是只读或读写、工作区已归档时拒收 |
| `approveApplication`、`rejectApplication` | 命令 | 平台管理员 | 通过、驳回，可写意见。申请已不存在或工作区已归档时失败；驳回和撤回之后记录不保留 |
| `createServiceAccount` | 命令 | 平台管理员 | 直接创建，立即生效并得到第一把 Key |
| `issueApiKey`、`revokeApiKey`、`deleteServiceAccount` | 命令 | 工作区管理者、平台管理员 | 生成一把 Key，完整内容只返回这一次，待审批或工作区已归档时拒绝；删除一把 Key；删除已生效的服务账号 |
| `resolveApiKey` | 查询 | 访问判定 | 这把 Key 属于哪个服务账号、哪个工作区、什么角色；Key 或服务账号不在了就答无效 |
| `listServiceAccounts`、`listApiKeys`、`getServiceAccountSummary` | 查询 | 前端插件 | 本工作区或全平台的服务账号、Key 的前缀、概览用的数字和待审批的申请 |
| 订阅 `KeyAccessAllowed` | 订阅的事件 | 访问判定发出 | 记下最近使用时间 |
| `ServiceAccountApplied`、`ApplicationWithdrawn`、`ApplicationApproved`、`ApplicationRejected`、`ServiceAccountCreated`、`ServiceAccountDeleted`、`ApiKeyIssued`、`ApiKeyRevoked` | 发出的事件 | 审计订阅 | 服务账号、Key 变了；驳回的意见随事件留在审计里 |

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 服务账号聚合 {
        class ServiceAccount {
            <<聚合根>>
            +apply(workspace, name, role, purpose) 申请
            +createActive(workspace, name, role, purpose) 平台管理员直接创建
            +approve(comment) 通过
            +reject(comment) 驳回
            +withdraw() 撤回
            +issueKey() 生成一把 Key
            +revokeKey(keyId) 删除一把 Key
            +delete() 删除
            +owns(secret) 这把 Key 是不是它的
        }
        class ApiKey {
            <<实体>>
            +matches(secret) 比对
        }
        class ServiceRole {
            <<值对象>>
            READ 只读
            WRITE 读写
        }
        class ServiceAccountStatus {
            <<值对象>>
            PENDING 待审批
            ACTIVE 已生效
        }
    }
    class ServiceAccountAdmission {
        <<领域服务>>
        +admit(workspace, name) 这个申请能不能收
        +workspaceUsable(workspace) 工作区此刻可用吗
    }
    ServiceAccount *-- ApiKey
    ServiceAccount *-- ServiceRole
    ServiceAccount *-- ServiceAccountStatus
    ServiceAccountAdmission ..> ServiceAccount : 查同一工作区里的名称
    note for ServiceAccount "守规则 4「角色」「用途」「状态」「谁来创建」「Key」\n规则 6「服务账号不能使用自定义角色」"
    note for ServiceAccountAdmission "守规则 4「名称」、所属的工作区要可用"
```

状态只能经 `ServiceAccount` 的方法改变：待审批时只能通过、驳回、撤回，已生效后才能生成 Key 和删除；状态图见 PRD 规则 4。代码结构同 3.1.3 的第一种，模块名 `serviceaccount`，`domain/serviceaccount/` 下是图上的四个类。

要留意的：领域服务 `ServiceAccountAdmission` 管两件单个服务账号看不到的事：同一工作区里名称有没有被占；申请、审批、生成 Key 时去问工作区与授权这个工作区可不可用（归档期间不能审批、不能生成 Key，对齐时定）。最近使用时间单独更新一列，不经聚合保存，免得和管理操作抢同一条记录。

待确认：待审批的申请由谁撤回，PRD 的状态图写「申请人」，状态表写「工作区管理者」。暂定本工作区的管理者都能撤回。

## 3.5 身份与会话 Identity（支撑域，领域模型从简）

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| `signIn`、`signInAsBuiltInAdmin`、`signOut` | 命令 | 员工，持有内置管理员账号口令的人 | 经身份源认证后登录，首次登录建档；账号已停用、内置账号已关闭或口令不对时拒绝；退出时会话作废 |
| `changePlatformRole`、`deactivateUser`、`reactivateUser` | 命令 | 平台管理员 | 改平台角色、停用、恢复。不能对自己做，不能动最后一名平台管理员；停用时他的会话同时作废 |
| `resolveSession` | 查询 | 访问判定 | 这个会话是谁、是不是平台管理员；会话不在、过期或账号已停用就答无效 |
| `lookupEmployees` | 查询 | 工作区与授权 | 这几个账号是不是员工、是不是平台管理员，以及姓名、部门、是否登录过 |
| `searchDirectory`、`listUsers`、`getUserSummary`、`getIdentitySettings`、`whoAmI` | 查询 | 前端插件 | 搜员工目录、用户列表、概览用的数字、设置页的身份源信息、当前登录的是谁 |
| `purgeExpiredSessions` | 定时 | 定时器 | 清掉过期的会话 |
| `SignedIn`、`SignInFailed`、`SignedOut`、`PlatformRoleChanged`、`UserDeactivated`、`UserReactivated` | 发出的事件 | 审计订阅 | 登录、退出、用户变了 |

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 用户聚合 {
        class User {
            <<聚合根>>
            +enroll(profile, initialAdmin) 首次登录建档
            +openSession(now) 登录，开一个会话
            +closeSession(sessionId) 退出
            +principalOf(sessionId, now) 这个会话现在还算不算数
            +changePlatformRole(operator, role) 改平台角色
            +deactivate(operator) 停用并作废全部会话
            +reactivate() 恢复
        }
        class Session {
            <<实体>>
            +isAlive(now) 是否还在有效期内
        }
        class PlatformRole {
            <<值对象>>
            ADMIN 平台管理员
            MEMBER 普通成员
        }
        class UserStatus {
            <<值对象>>
            ACTIVE 正常
            DEACTIVATED 已停用
        }
    }
    class PlatformAdminGuard {
        <<领域服务>>
        +canLose(user) 少了他还有没有平台管理员
    }
    User *-- Session
    User *-- PlatformRole
    User *-- UserStatus
    PlatformAdminGuard ..> User : 数正常的平台管理员
    note for User "守规则 5「建档」「平台角色」「停用」「状态」「内置管理员账号」"
    note for PlatformAdminGuard "守规则 5 里的最后一名平台管理员"
```

会话放在 `User` 聚合里面：停用和作废会话在一个方法里完成，被停用的人也开不了新会话，所以「停用后会话立即失效」不靠两处配合。代码结构同 3.1.3 的第一种，模块名 `identity`，`domain/user/` 下是图上的四个类。

要留意的：

- 「最后一名平台管理员」要数全部用户，交给领域服务 `PlatformAdminGuard`。两位平台管理员同时把对方降级会让它失守，所以改平台角色和停用这两个操作在进程里排队执行。
- 内置管理员账号建成一条内置的 `User`：不出现在用户列表里，不能改、不能停，口令由内置账号那个认证适配器按部署配置核对。这样它的会话和审计里的操作人都有着落。
- 身份源和员工目录是 `south/port` 里的两个接口，实现有 OIDC、内置账号、本地目录表、测试替身，UASS 的留空。

待确认：「最后一名平台管理员」算不算内置管理员账号，PRD 没有写。暂定不算：至少保留一名员工身份的平台管理员，规则不随部署配置变。

## 3.6 审计 Audit（通用域，不建模）

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| 订阅访问判定、工作区与授权、服务账号、身份与会话发出的全部事件 | 订阅的事件 | 四块发出 | 按规则 7 的类别各记一条：时间、操作人、类别、操作、对象、工作区、详情、来源 IP、结果、记录编号 |
| `searchAuditRecords`、`exportAuditRecords` | 查询 | 平台管理员 | 按类别、工作区、结果、关键字、时间范围查全平台的记录，按当前条件导出 |
| `listWorkspaceRecords` | 查询 | 工作区管理者，平台管理员 | 只看一个工作区的记录，不含来源 IP |
| `changeRetention`、`getRetention` | 命令、查询 | 平台管理员 | 保留期四选一，改了自己也记一条 |
| `purgeExpiredRecords` | 定时 | 定时器 | 清除超过保留期的记录 |

没有修改和删除记录的接口。没有现成的审计产品可用，自己写，代码结构用 3.1.3 的第二种：

```
audit/
├── north/
│   ├── remote/    查询、导出、改保留期的接口；事件订阅；清除的定时入口
│   └── local/     AuditAppService：把事件写成记录、查询、导出、清除
├── pl/            请求和响应
└── south/         审计记录和保留期设置的数据访问
```

待确认：「API Key 请求被拒绝」PRD 没说每次都记还是合并。配错的应用会反复被拒，刷出大量记录。暂定每次都记，认不出的 Key 操作人写「未知」；量真的大了再合并成「同一把 Key、同一原因、一段时间内一条」。

## 3.7 用量 Usage（支撑域，不建模，P2 建）

| 接口 | 类型 | 谁调用 | 做什么 |
|---|---|---|---|
| `getDailySpans` | 查询 | 平台管理员 | 全平台最近 7、30、90 天的每日 span 数 |
| `getWorkspaceUsage` | 查询 | 平台管理员、工作区成员 | 各工作区近 30 日的 span 数，从高到低，带占比；或只取一个工作区的 |

做 US-ADM-02 时建。代码结构用 3.1.3 的第二种，模块名 `usage`：`north` 里两个查询，`south` 里是访问用量统计的适配器，带开发测试实现和测试替身，取不到时回答「不可用」，页面显示「暂无数据」。

待确认：用量数据从哪里取，PRD 留给设计（Q8），现在还没有定。来源定下来之前只有替身；它只影响 `south` 里的适配器，别的块不受影响。

---

自查：43 个故事里带状态变化的都有事件承接，只读的 18 个查询都有落法；52 条规则都有着落：41 条由聚合或领域服务守，审计的 5 条在不建模的模块里，4 条归界面，1 条自然成立，1 条 PRD 写明系统不强制。5 个场景在上下文之间走过一遍，在四个建模的上下文内部又走了一遍，因此改了 5 处，另记下 3 处并发的兜底。没做的：Mermaid 图没有在本会话里渲染；独立切法只做过一次，之后没有重做。
