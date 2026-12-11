# Opik 企业版自建 技术方案

> - **输入**：`enterprise/prd/`（5 个核心场景、43 个故事、8 节业务规则共 52 条）和 `enterprise/decisions.md`
> - **底稿**：`opik-enterprise-design-notes.md`（事件 64 条、每条规则归谁、试过的切法、走查、九轮对齐的问答），不需要评审
> - **待确认**：7 项。技术上的 4 项均已于 2026-12-07 拍板（见 2.2、3.1.1、3.1.2 与 `enterprise/adr/`）；PRD 没写到或留给设计的 7 项暂按暂定处理，见 3.2.2（4 项）、3.3、3.4、3.5 各节的「待确认」

# 1 方案背景与目标

## 1.1 背景与目标

开源版 Opik 没有登录，所有人共用一个工作区。本方案在不改 Opik 代码的前提下，给它加上「谁能进、能进哪里、能做什么、应用用什么身份调用」这一层。做成之后，每个项目组有一块别的组看不到的工作区，里面每个人、每个应用能做什么由角色决定，每个管理操作都查得到是谁做的。

## 1.2 范围

「管理服务」是本方案新建的唯一一个后端服务：登录、工作区和成员、角色和判定、服务账号、审计、用量都在里面，Opik 的鉴权回调指向的就是它。早先的版本叫它「认证服务」，因为管的不只是认证，改了名（D31）。它怎样部署见 2.2。

**范围内**：管理服务的四个上下文：工作区与授权、身份与会话、审计、用量（P2）；它们的模型、接口、代码结构，以及 Opik 前端插件向哪一块取什么。

**范围外**：追踪、提示词、数据集、实验、标注这些原有功能，由既有的 Opik 负责，不改它的代码。UASS 适配器的生产实现，进入生产部署时补。个人 Key、限流配额、通知、邀请、按项目授权、删除工作区，PRD 定为本期不做。前端插件的页面长什么样，见 PRD 的界面分册和原型。范例应用在系统之外。

# 2 战略设计

## 2.1 领域分析：事件风暴与子域分类

每个方框是一件业务上发生了的事；箭头上写的是谁做了什么让它发生，虚线是附带的自动反应。颜色是它归到的上下文：琥珀色归工作区与授权（核心域），靛紫色归身份与会话（支撑域），青绿色归审计（通用域）；灰蓝色是起点、既有的 Opik 和系统外，这几个事件在第二行写明归属。粗边框是「之后说的就是另一回事了」的事件，边界多半划在这里。

**场景一：新项目组入驻**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["平台管理员：创建工作区"]) --> E1["工作区已创建"]
    E1 -->|"平台管理员：指定管理者"| E3["管理者已指定"]
    E3 -->|"管理者：企业账号登录"| E5["登录已成功"]
    E5 -->|"首次登录，自动"| E6["用户已建档"]
    E5 -->|"管理者：从员工目录选人加入"| E13["成员已添加"]
    E13 -->|"新成员：登录后在 Opik 里操作<br/>角色有这项权限"| E15["访问已放行"]
    E13 -->|"角色没有这项权限<br/>或不是成员"| E17["访问已拒绝"]
    E15 -->|"成员：创建项目、看日志"| E18["项目已创建等<br/>· 既有：Opik"]
    E1 -.->|"自动"| A1["审计记录已写入"]
    E13 -.->|"自动"| A1

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E1,E3,E13,E15,E17 core
    class E5,E6 supporting
    class A1 generic
    class S,E18 start
    style E15 stroke-width:4px
```

登录只回答「这是谁」，和哪个工作区无关，所以身份与会话另成一块。从「工作区已创建」到「访问已放行」，判断时看的都是这个工作区的状态、成员和角色的权限，所以放不放行的判定和它们在同一块；「访问已放行」之后是既有的 Opik 自己的事。

**场景二：应用接入数据**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["工作区管理者：申请服务账号"]) --> E19["服务账号申请已提交"]
    E19 -->|"平台管理员：通过"| E22["服务账号已生效"]
    E19 -->|"申请人：撤回<br/>平台管理员：驳回"| E23["申请已撤回或已驳回"]
    E22 -->|"管理者：新增 Key"| E26["Key 已生成"]
    E26 -->|"应用开发人员：配进范例应用，发对话"| E29["链路数据已发出<br/>· 系统外，范例应用"]
    E29 -->|"Opik 回调，自动<br/>所属工作区、读写角色"| E30["Key 访问已放行"]
    E29 -->|"别的工作区、只读写入<br/>工作区已归档、Key 已删"| E31["Key 访问已拒绝"]
    E30 --> E34["链路数据已入库<br/>· 既有：Opik"]
    E30 -.->|"自动"| E33["最近使用时间已更新"]
    E31 -.->|"自动"| A2["审计记录已写入"]

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E19,E22,E23,E26,E30,E31,E33 core
    class A2 generic
    class S,E29,E34 start
    style E30 stroke-width:4px
```

这张图上归本系统的事件，除了审计都在工作区与授权里：服务账号属于一个工作区，一把 Key 放不放行要看的 Key 的归属、工作区有没有归档、角色有什么权限，都在这一块。「Key 访问已放行」之后是既有的 Opik 自己的事。

**场景三：平台管理员的管理后台（上：工作区、用户、角色）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    S(["平台管理员"]) -->|"归档工作区"| E36["工作区已归档"]
    E36 -->|"平台管理员：恢复"| E38["工作区已恢复"]
    S -->|"取消管理者身份"| E35["管理者身份已取消"]
    S -->|"创建自定义角色"| E44["自定义角色已创建"]
    E44 -->|"平台管理员：修改"| E46["自定义角色已修改"]
    S -->|"改平台角色"| E39["平台角色已修改"]
    S -->|"停用账号"| E41["账号已停用"]
    E41 -->|"平台管理员：恢复"| E43["账号已恢复"]
    E36 -->|"成员或应用的下一次请求，自动"| R["访问已拒绝或已放行<br/>按新的状态和权限"]
    E41 -->|"他的下一次请求，自动"| R
    E46 -->|"使用者的下一次请求，自动"| R

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E35,E36,E38,E44,E46,R core
    class E39,E41,E43 supporting
    class S start
```

每个管理动作只改一处的数据，后果是下一次请求时判定现查出来的，没有谁去通知谁。改平台角色和停用改的是「这个人是谁、账号还算不算数」，所以在身份与会话，判定要用时当场去问。

**场景三：平台管理员的管理后台（下：审计）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart LR
    M(["两块做成一个管理操作<br/>或有人登录成功、失败、退出"]) -.->|"自动"| E49["审计记录已写入"]
    K(["判定拒绝一把 Key<br/>或处理一个删除类的数据请求"]) -.->|"自动"| E49
    P(["平台管理员：改保留期"]) --> E52["审计保留期已修改"]
    E52 -.->|"自动"| E49
    T(["定时"]) -->|"超过保留期"| E53["过期审计记录已清除"]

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
    S(["工作区管理者"]) -->|"改成员角色<br/>含改成自定义角色"| E55["成员角色已修改"]
    S -->|"移出成员"| E57["成员已移除"]
    S -->|"动最后一名管理者<br/>或改自己、移除自己"| E56["修改或移除已拒绝"]
    S -->|"删除服务账号"| E59["服务账号已删除"]
    E55 -->|"对方的下一次请求，自动"| R["访问已放行或已拒绝"]
    E57 -->|"对方的下一次请求，自动"| R
    E59 -->|"应用带旧 Key 的下一次请求，自动"| RK["Key 访问已拒绝"]
    E55 -.->|"自动"| A["审计记录已写入"]
    E59 -.->|"自动"| A
    RK -.->|"自动"| A

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef start fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class E55,E56,E57,E59,R,RK core
    class A generic
    class S start
```

这个场景除了审计不出工作区与授权。「工作区至少保留一名管理者」在这里拦住工作区管理者，在场景三里又不拦平台管理员，它判断时要同时看工作区和全部成员，所以工作区和成员在同一块。

**场景五：成员的日常使用**

不画图：这个场景归本系统的事件只有 1 个，就是切换工作区之后每一次请求的「访问已放行或已拒绝」（工作区与授权）。置顶、最近访问是界面偏好，对齐时定为和语言一样存在本人浏览器，不进任何上下文；切换器和概览都是只读的，没有事件。

**子域分类**

分类是在本方案新建的部分里比的：整个产品的核心仍是 Opik 的追踪和评测，权限这一层对产品来说是支撑；下面的「核心域」只是说新建的四块里哪一块最值得下功夫。第三轮对齐把原来的五块并成了三块，并进来的访问判定、服务账号随工作区与授权算核心域。

| 上下文 | 分类 | 为什么是这一类 | 内部怎样写 |
|---|---|---|---|
| 工作区与授权 `Workspace` | 核心域 | 新建部分存在的理由，Opik 的每个请求都问它放不放行；3 个聚合（工作区含成员、角色、服务账号含 Key），37 条规则，「最后一名管理者」「在用的角色不能删」「Key 的效力」互相牵扯 | 领域模型；其中服务账号这个聚合从简 |
| 身份与会话 `Identity` | 支撑域 | 1 个聚合（用户含会话），2 个状态，6 条规则；登录认证和搜员工是通用能力，走南向的两个适配器 | 领域模型，从简 |
| 审计 `Audit` | 通用域 | 只追加，没有聚合；5 条规则里只有「保留期四选一」是取值规则 | 不建模：追加写、查询、定时清除 |
| 用量 `Usage`（P2 建） | 支撑域 | 没有规则；每天把 Opik 里各工作区的 span 数按天算出来存下，供趋势和排名查询 | 不建模：定时采集、查询，南向一个取数的适配器 |
| Opik | 既有，不在本方案设计范围 | 追踪、提示词、数据集、实验、标注等原有功能 | 不设计，不改代码 |

没有这样切：
- 五块：访问判定、服务账号各自单独成块。第一轮对齐选的是它，第三轮对齐改掉，输在把内部展开之后：访问判定没有聚合、只有一个领域服务，用的数据除了「是谁」都在工作区和服务账号里；服务账号只有一个聚合，属于某一个工作区；访问判定独立的理由（并进去会和服务账号互相调用）又靠的是服务账号独立。它还多 2 条跨上下文的规则，带 Key 的回调多读 2 块。
- 四块：只把服务账号并进来，判定仍然单独。判定要读的除了「是谁」就只剩工作区与授权一块，没有独立的理由。
- 再把身份与会话也并进来。「成员」「角色」在两处意思不同，换 UASS 时会改到核心的这一块。
- 按「先认证、后授权」切。一把 Key 是否有效取决于服务账号的状态，规则 4 的「Key 的效力」表会被拆成两半。

**怎样检验过**

| 检验 | 结果 |
|---|---|
| 每个上下文过六问（目的、语言、业务决策、分类、协作、归属） | 新建的 4 块里 2 块全过，2 处有信号但接受；五块时的访问判定按收紧后的六问没过，已改切法；一个团队负责全部，「归属」不适用 |
| 试过的切法 | 共 11 种：8 种在比较之前放弃；3 种过了门槛并排比过，第一轮对齐选了五块，第三轮对齐把每块的内部展开看过之后改成现在的三块 |
| 另一个子代理只拿事件清单独立切一遍 | 做过两次。第一次用旧的方法，切出的是五块。第三轮对齐之后用现在的方法重做，给它事件清单、只读故事和业务规则，没有给方案：它切出的也是三块加 P2 的只读块，64 个事件的归属全部一致。它认为身份与会话独立是取舍，不是硬理由 |
| 拿 5 个核心场景走一遍 | 没有互相调用，没有来回穿越的边界；带会话的回调判定向 1 块要信息，带 Key 的回调不出块；场景二、四除了审计不出工作区与授权 |
| 拿今后可能的变化检验 | 8 种里 7 种只动一块；动得最多的是「加部门管理员」，动 2 块 |

这些检验说明切法自洽、比试过的其他切法代价小；实际跑起来是不是这样要到实现时才知道。分类是我的判断；独立切法用的事件清单是我写的，措辞可能带着我的倾向。

实现时出现这些信号就回头看划分：服务账号不再只属于一个工作区，或者有了配额、限流这类和工作区、成员无关的成组规则（该把服务账号拆出来）；判定要读的信息开始分散到别的块（该把判定拆出来）；工作区与授权里的聚合到了六七个；身份与会话或审计出现了对工作区与授权的调用；每加一种审计事件都要改审计的代码。

## 2.2 上下文划分与系统架构

实线是调用，箭头从调用方指向被调用方；虚线是事件，箭头从发出方指向接收方；外层的框是交付的整体，内层的框是本方案新建的部分。

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart TB
    EMP(["员工<br/>平台管理员、工作区管理者、成员"])
    APP(["应用<br/>带服务账号的 Key"])
    subgraph PROD["Opik 企业版（交付的整体）"]
        OPIK["Opik<br/>既有，不改"]
        subgraph SYS["本方案新建：管理服务"]
            WS["工作区与授权 Workspace<br/>核心域"]
            ID["身份与会话 Identity<br/>支撑域"]
            AUD["审计 Audit<br/>通用域"]
            USE["用量 Usage<br/>支撑域，P2 建"]
        end
    end
    IDP["身份源和员工目录<br/>外部，UASS，开发测试用 OIDC"]

    EMP -->|"登录"| ID
    EMP -->|"管理和查看：先判定，再进各块"| WS
    EMP -->|"用原有页面"| OPIK
    APP -->|"带 Key 调用、上报"| OPIK
    OPIK -->|"每个请求：放不放行<br/>契约由 Opik 定，经防腐层"| WS
    WS -->|"这个会话是谁<br/>是不是员工、是不是平台管理员"| ID
    ID -->|"认证、搜员工<br/>经防腐层"| IDP
    USE -->|"按天数各工作区的 span<br/>读 Opik 的数据，经防腐层"| OPIK
    WS -.->|"工作区、成员、角色、服务账号、Key 的事件<br/>Key 访问已拒绝"| AUD
    ID -.->|"登录、用户的事件"| AUD

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef supporting fill:#312e81,stroke:#818cf8,color:#e0e7ff
    classDef generic fill:#134e4a,stroke:#2dd4bf,color:#99f6e4
    classDef external fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class WS core
    class ID,USE supporting
    class AUD generic
    class EMP,APP,OPIK,IDP external
    style PROD fill:#0f172a,stroke:#475569,color:#cbd5e1
    style SYS fill:#0f172a,stroke:#475569,color:#cbd5e1
```

图上省略了过了判定之后进入各业务块的线。一个上下文落到代码就是一个模块，新建的四块都在管理服务这一个部署单元里；前端插件不是上下文，是它们的界面：随 Opik 前端构建，挂在它的插件槽位里，要几块数据的页面由它分别向各块和 Opik 取，后端没有替它拼数据的块。

| 上下文 | 负责什么 | 体量 | 为什么单独成块 |
|---|---|---|---|
| 工作区与授权 `Workspace` | 每个工作区里谁（人或应用）能做什么，并照此对每一次请求放行或拒绝：工作区和成员、角色目录、服务账号和 Key、放不放行的判定 | 38 个事件，37 条规则，3 个聚合 | 最大的一块，别的块围着它转。拆不开：「最后一名管理者」要同时看工作区和全部成员，「在用的角色不能删」要看角色和成员，「Key 的效力」要看 Key 的归属、工作区状态和角色的权限；判定用的数据除了「是谁」都在这里 |
| 身份与会话 `Identity` | 认出这是谁：登录、会话、用户档案、平台角色、停用 | 14 个事件，6 条规则，1 个聚合 | 硬理由，词的意思不同：这里的「成员」「角色」是平台层面的（普通成员、平台管理员），工作区与授权里是某个工作区里的成员和角色。这条理由不靠别的块，并掉服务账号和访问判定之后照样成立。身份源和员工目录的适配器在它的南向，换成 UASS 时只动它。第九轮对齐时评审人确认不并进工作区与授权 |
| 审计 `Audit` | 接各块的事件留痕，供查询和导出，按保留期清除 | 6 个事件，5 条规则，没有聚合 | 硬理由，依赖方向：并进身份与会话，它要订阅工作区与授权的事件，两块互相依赖；并进工作区与授权，身份与会话的每个管理操作要靠那一块里的订阅方才做得成。送事件的从四块变成两块之后，这条理由比原来弱；并进工作区与授权还过不了六问的「目的」和「分类」。第九轮对齐时评审人确认留下 |
| 用量 `Usage`（P2 建） | 告诉管理员平台和各工作区用了多少数据 | 没有事件，没有规则，没有聚合；存一张按天的用量表 | span 只存在 Opik 的库里，前端取不到，要有后端去取并把每天的数存下来。并进工作区与授权说不清目的（谁能做什么，和用了多少是两件事），还会让工作区与授权反过来读 Opik，而 Opik 的每个请求都在回调它。做用量趋势（US-ADM-02）时建 |

规则按 `rules.md` 的小标题和列表项数，共 52 条，其中 4 条归界面；事件 64 个里归新建上下文的 58 个。

**部署架构**

四个上下文不是四个服务。本方案只新建一个服务「管理服务」，四个上下文是它里面的四个模块，在同一个进程里，靠 3.1.4 的依赖规则隔开。

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
flowchart TB
    BR(["浏览器"])
    APP(["应用<br/>带服务账号的 Key"])
    subgraph DEPLOY["一套部署：Opik 企业版"]
        GW["入口：Opik 前端容器 nginx<br/>静态页面，含企业插件<br/>按路径转发"]
        BE["Opik 后端<br/>既有，不改，打开认证开关"]
        OTHER["Opik 其余组件<br/>Python 后端、Redis、MinIO、ZooKeeper"]
        AUTH["管理服务：本方案新建，一个进程，单实例<br/>工作区与授权、身份与会话、审计、用量"]
        MYSQL[("MySQL 实例<br/>Opik 的库，管理服务的库")]
        CK[("ClickHouse<br/>Opik 的追踪数据")]
    end
    IDP["身份源<br/>生产 UASS，开发测试 Keycloak 容器"]

    BR --> GW
    APP -->|"带 Key 上报、调接口"| GW
    GW -->|"Opik 的接口"| BE
    GW -->|"管理服务的接口"| AUTH
    BE -->|"每个请求回调：放不放行"| AUTH
    BE --> MYSQL
    BE --> CK
    BE --- OTHER
    AUTH -->|"读写自己的库"| MYSQL
    AUTH -.->|"只读，按天数 span，P2"| CK
    AUTH -->|"认证、搜员工"| IDP

    classDef core fill:#78350f,stroke:#fbbf24,color:#fde68a
    classDef external fill:#2d3748,stroke:#94a3b8,color:#e2e8f0
    class AUTH core
    class BR,APP,GW,BE,OTHER,MYSQL,CK,IDP external
    style DEPLOY fill:#0f172a,stroke:#475569,color:#cbd5e1
```

新建的只有琥珀色的管理服务和入口里的企业插件；管理服务的库建在部署里已有的 MySQL 实例上，和 Opik 的库分开。虚线是 P2 做用量时才有的，取数的办法还待确认，见 3.5。

已定（2026-12-07，ADR-0001）：浏览器与管理服务同域共享 `sessionToken` Cookie，在 `enterprise/deploy/` 下自带 compose override 与 nginx 配置（挂载到前端容器，不改上游 `deployment/` 文件），管理服务对外统一使用 `/enterprise-api/` 路径前缀；本地前端开发经 `enterprise/deploy/vite.enterprise.config.ts`（`mergeConfig` 包装上游配置，`vite --config` 启动）映射 `/enterprise-api/`，不改上游 `vite.config.ts`。自建代码权威目录为 `enterprise/management-service/`、`apps/opik-frontend/src/plugins/enterprise/` 与 `enterprise/e2e/`。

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
    participant WS as 工作区与授权
    participant ID as 身份与会话
    participant IDP as 身份源
    participant AUD as 审计
    PA->>WS: 创建工作区，指定首位管理者（入口先判定：他是平台管理员吗）
    WS->>ID: 这个会话是谁，是不是平台管理员
    WS->>ID: 首位管理者是不是员工，是不是平台管理员
    WS-->>AUD: 事件：工作区已创建、管理者已指定
    M->>ID: 用企业账号登录
    ID->>IDP: 认证（经防腐层）
    ID-->>AUD: 事件：登录已成功
    M->>WS: 从员工目录选人，按角色加入
    WS->>ID: 被选的人是不是员工，是不是平台管理员
    WS-->>AUD: 事件：成员已添加
    U->>ID: 登录
    U->>OPIK: 创建项目
    OPIK->>WS: 放不放行（会话、工作区、所需权限）
    WS->>ID: 这个会话是谁，账号正常吗
    WS-->>OPIK: 放行，告诉它操作人和工作区
```

每个管理请求进入业务块之前都先过判定，判定在工作区与授权里，要认人时向身份与会话问一次；只在第 1、2 步画出，后面的图不再重复。进身份与会话、审计的管理请求也这样先过判定，这两块自己不调用它。

**场景二：应用接入数据**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    actor PA as 平台管理员
    actor APP as 应用
    participant OPIK as Opik（既有）
    participant WS as 工作区与授权
    participant AUD as 审计
    M->>WS: 申请服务账号（名称、角色、用途）
    WS-->>AUD: 事件：服务账号申请已提交
    PA->>WS: 通过
    WS-->>AUD: 事件：服务账号已生效
    M->>WS: 生成 Key，完整内容只显示这一次
    WS-->>AUD: 事件：Key 已生成
    APP->>OPIK: 带 Key 上报链路数据
    OPIK->>WS: 放不放行（Key、工作区、路径）
    alt 所属工作区，读写角色
        WS-->>OPIK: 放行，操作人是这个服务账号
    else 只读的做写入、别的工作区、工作区已归档、Key 已删
        WS-->>OPIK: 拒绝
        WS-->>AUD: 事件：Key 访问已拒绝
    end
```

这个场景除了发给审计的事件，不出工作区与授权：认出 Key、看工作区有没有归档、看角色的权限都在块内，放行时顺手记下最近使用时间。申请、审批、生成 Key 时也在块内各看一次工作区有没有归档：归档期间不能审批、不能生成 Key，申请原样留着，恢复后照旧。

**场景三：平台管理员的管理后台**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    actor X as 成员或应用
    participant FE as 前端插件
    participant OPIK as Opik（既有）
    participant WS as 工作区与授权
    participant ID as 身份与会话
    participant AUD as 审计
    PA->>FE: 打开管理后台的概览
    FE->>WS: 工作区数、哪些没有管理者，服务账号数、待审批的申请
    FE->>ID: 用户数，近 7 日登录人数
    PA->>WS: 归档工作区
    WS-->>AUD: 事件：工作区已归档
    X->>OPIK: 归档后的下一次请求
    OPIK->>WS: 放不放行
    WS-->>OPIK: 拒绝，工作区已归档
    PA->>ID: 停用账号，会话同时作废
    ID-->>AUD: 事件：账号已停用
    X->>OPIK: 被停用的人的下一次请求
    OPIK->>WS: 放不放行
    WS->>ID: 这个会话是谁
    WS-->>OPIK: 拒绝，会话已作废
    PA->>AUD: 查审计、导出、改保留期
```

概览由前端分别向两块取数字和待办再拼起来（第 2、3 步），用量趋势（P2）另向用量取。取消管理者身份、改平台角色、管理自定义角色的形状与第 4、5 步相同：只改一块，发一个事件，判定下一次现查。

**场景四：工作区管理者的概览与访问管理**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    actor X as 成员或应用
    participant OPIK as Opik（既有）
    participant WS as 工作区与授权
    participant ID as 身份与会话
    participant AUD as 审计
    M->>WS: 改成员角色，或把成员移出
    WS-->>AUD: 事件：成员角色已修改、成员已移除
    X->>OPIK: 对方的下一次请求
    OPIK->>WS: 放不放行
    WS->>ID: 这个会话是谁
    WS-->>OPIK: 按新角色放行，或拒绝
    M->>WS: 删除服务账号
    WS-->>AUD: 事件：服务账号已删除
    X->>OPIK: 应用带旧 Key 的下一次请求
    OPIK->>WS: 放不放行
    WS-->>OPIK: 拒绝，Key 已失效
    WS-->>AUD: 事件：Key 访问已拒绝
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
    participant WS as 工作区与授权
    participant ID as 身份与会话
    U->>FE: 切换工作区，打开概览
    FE->>WS: 我加入了哪些工作区（切换器）
    FE->>WS: 我在这个工作区能做什么（菜单和按钮）
    FE->>WS: 成员数、我的角色、管理者是谁
    WS->>ID: 管理者的姓名和部门
    FE->>OPIK: 项目、trace 数、最近更新
    OPIK->>WS: 放不放行（同场景一第 13 步）
```

概览同样由前端分别取再拼：成员和角色向工作区与授权取，项目向 Opik 取。置顶、最近访问、上次所在的工作区存在本人浏览器，所以图上没有它们。

**一个上下文自己守不住的规则**

| 规则 | 谁说了算 | 怎样保证 | 有什么空隙 |
|---|---|---|---|
| 规则 1「平台角色」、规则 5「停用」：改平台角色、停用之后「立即」按新的身份放行或拒绝 | 这个人是谁、账号还算不算数，身份与会话说了算；放不放行，工作区与授权的判定说了算 | 每次判定当场去问身份与会话，管理服务自己不缓存 | 判定和 Opik 真正执行之间刚好被停用，这一次按旧状态放过去，下一次请求生效，这就是 PRD 里「立即」的含义 |
| 规则 1 平台管理员不能被加为成员 | 工作区与授权 | 加人、指定管理者时当场问身份与会话 | 刚问完这个人就被提为平台管理员：等同「先是成员、后来成为平台管理员」，规则本来允许 |
| 规则 7 每个做成的管理操作必有一条审计记录 | 发出事件的那一块 | 审计在同一个事务里同步写，写不进去这次操作也回滚（对齐时定） | 没有；代价是审计出故障时管理操作做不成 |

移除、改角色、归档、删 Key 之后立即失效，以及规则 4「Key 的效力」，合并之后都在工作区与授权一块里，不再是跨上下文的规则。Opik 默认会把带 Key 请求的放行结果缓存 5 秒，而且缓存不看请求地址；部署时把它设为 0（D35），所以没有空隙，下一次请求就按新状态判。

# 3 上下文内部设计

## 3.1 技术选型与代码结构约定

这一节是所有上下文共用的约定，只写一次。

### 3.1.1 技术选型

| 类别 | 选型 | 依据 | 状态 |
|---|---|---|---|
| 语言、框架、构建 | Java 17、Spring Boot 3、Maven | 第四轮对齐时用户定为 Java 17（第二轮定的是 21）；框架和构建见第一轮 Q3、第二轮 Q7 | 已定 |
| 部署 | 管理服务是一个独立的服务，单实例；四个上下文都在这一个进程里 | PRD 第 1 节、D1；第二轮 Q7 | 已定 |
| Opik 后端的部署配置 | 打开 `AUTH_ENABLED`；`REACT_SERVICE_URL` 指向管理服务；`AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC` 设为 0。只改配置，不改 Opik 源码 | D1、D35；[权限对照表](opik-permission-mapping.md)第五节 | 已定 |
| 数据库 | 部署里已有的 MySQL 实例，单独建库 | 第一轮 Q4 | 已定 |
| 数据访问与库表迁移 | MyBatis、Flyway | 第二轮 Q6 | 已定 |
| 会话 | 服务端保存、可以随时作废，和业务数据一起存 MySQL；Cookie 名 `sessionToken` 由 Opik 定 | 规则 5；第二轮 Q7 | 已定 |
| Key 的保存 | 只存散列和前缀，完整内容只在生成时返回一次 | D23、规则 4 | 已定 |
| 上下文之间的事件 | Spring 进程内事件，语义见 3.1.2 | 第一轮 Q5 定了管理操作同事务同步；2026-12-07 定回调事件先答复 Opik 再进程内异步写审计（ADR-0004） | 已定 |
| 定时触发 | Spring 自带的定时任务 | 第二轮 Q7，单实例够用 | 已定 |
| 架构测试 | ArchUnit | 第二轮 Q7 | 已定 |
| 接口级测试 | JUnit 5、Spring Boot Test（`MockMvc`/`WebTestClient`）、Testcontainers MySQL；纯领域规则配无 Spring 的 JUnit 5 单测 | 2026-12-07 拍板（ADR-0004）。D21 要求每个验收场景对应一条接口级测试 | 已定 |
| 端到端脚本 | Playwright，脚本放在 `enterprise/e2e/`（复用 Playwright 能力，不改动上游 `tests_end_to_end/e2e/`） | ADR-0001 零改开源目录约束 | 已定 |
| 身份源 | 适配器接口；开发测试用标准 OIDC，本地用 Keycloak 容器；内置管理员账号是另一种实现；UASS 的实现留空，被选中时启动报错 | D2、EN-02；第二轮 Q7 | 已定 |
| 前端的形态 | 写成 Opik 前端的一个插件，管理后台也在里面，和 Opik 前端一起构建 | D1、D13；第一轮 Q6 | 已定 |
| 前端技术栈 | React 19、TypeScript、Vite；路由用 TanStack Router，取数用 TanStack Query，状态用 Zustand；界面用 Tailwind CSS 加 Radix UI；表单用 React Hook Form 加 Zod；图表用 Recharts | 第四轮对齐时用户定为 React。具体的库和版本照基线 Opik 2.4.0 的 `apps/opik-frontend/package.json`：插件和宿主一起构建，不能另选 | 已定 |
| 前端测试与检查 | Vitest；oxlint、oxfmt、stylelint | 沿用 `apps/opik-frontend` 已有的 | 沿用已有代码 |
| 四类不在工作区里的页面（登录页、管理后台、「没有工作区」页、「账号已停用」页） | 由前端插件 `WorkspacePreloader` 短路接管 + `manifest.ts` 向 `workspaceGuardRoute` 注册 `/login`、`/admin/*` 等路由 | 2026-12-07 拍板（ADR-0003）：源码核查确认 `WorkspacePreloader` 位于 `PageLayout`/`PermissionsProvider` 最外层，待 EN-01 实测验证，退路见 ADR-0003 | 已定 |

Opik 后端和外部的身份源自己用什么技术，不在这张表里。

### 3.1.2 上下文之间怎样说话

只有两种方式，外加一处统一拦截：

- **调用**：同一个进程里的方法调用，只有一个方向：工作区与授权经自己的 `south` 去调身份与会话 `north/local` 里的应用服务，只传标识和对方 `pl` 里公开的那几项。
- **事件**：工作区与授权、身份与会话发出 `pl` 里的事件类，审计在自己的 `north/remote` 里接收。管理操作和登录、退出引出的事件，在发出方的同一个事务里同步送达：审计写不进去，这次操作也回滚，所以不会漏。
- **入口的判定**：管理服务自己的每个接口在入口声明所需身份（已登录、平台管理员、在某个工作区有某项权限），由工作区与授权里的判定统一拦截。拦截器放在 `workspace/north/remote`，对所有模块的入口生效；身份与会话、审计、用量的入口只用 `shared/` 里的注解，代码里不引用 `workspace`，所以这几块没有反过来依赖它。

已定（2026-12-07，ADR-0004）：判定在回调里发出的两种事件（`KeyAccessDenied`、`DataOperationJudged`）不在任何管理操作的事务里，采用**先答复 Opik 回调，再进程内异步送达审计**，失败仅记录错误日志、不重试，确保审计偶发故障不会拖垮应用链路接入热路径。

### 3.1.3 代码结构

管理服务是新代码，一个上下文一个模块，按下面两种结构摆。

**用领域模型的模块**（工作区与授权、身份与会话）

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
    ├── port/      往外要的东西，只有接口：资源库（Repository，聚合的存取口）、别的模块、外部系统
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

另有一个不属于任何上下文的小包 `shared/`，只放三样：入口声明所需身份用的注解、「操作人」（账号或服务账号、是不是平台管理员、来源 IP）、事件的公共字段。Opik 回调的协议解析和地址表放在 `workspace/north/remote` 的防腐层里，见 3.2.3。

### 3.1.4 依赖规则

由 ArchUnit 在构建时检查，不过就不能合并：

1. 聚合不依赖任何别的包。
2. `domain` 只认本模块 `south/port` 里的接口。
3. 访问别的模块只能从 `south` 发起，并且只用对方的 `pl` 和 `north/local`。
4. 模块之间只有这几条依赖：`workspace` 可以调 `identity`；`audit` 只用另两块 `pl` 里的事件类；`identity`、`usage` 不依赖别的模块。

两处例外：

- 订阅事件时，`north/remote` 可以用发出方 `pl` 里的事件类。
- `shared/` 谁都可以用，它自己不依赖任何模块。没有它，身份与会话的入口要用 `workspace` 的注解，`workspace` 又要调身份与会话，两个模块就成了环。

## 3.2 工作区与授权 Workspace（核心域，领域模型）

### 3.2.1 接口

按谁来调用分成三类，再加上它发出的事件。什么情况下拒绝见 PRD 的业务规则，表里不重复，「要点」只写规则里看不出来的。每条规则由哪个聚合守，在底稿第四节。

**一、给别的系统调用的接口**

这一块不向第三方系统开放接口。唯一来自别的系统的调用是 Opik 后端的鉴权回调（由 `OpikAuthCallbackController` 承接）：它在每个请求上调下面两个鉴权接口，被拒后对部分只读接口还会再查一次工作区标识；地址和请求应答的样子由 Opik 定。应用带 Key 调的是 Opik 的接口，不直接调这里。

| 做什么 | 接口 | 谁调用 | 要点 |
|---|---|---|---|
| 带会话的请求放不放行 | `authorizeSession`（`POST /opik/auth-session`） | Opik 后端 | 放行答 200（带操作人、工作区 ID 与名称），未认证答 401，无权答 403 |
| 带 Key 的请求放不放行 | `authorizeApiKey`（`POST /opik/auth`） | Opik 后端 | 同上 |
| 阻断公开可见性回退 | `GET /workspaces/workspace-id` | Opik 后端 | 一律答 400，阻止 Opik 在鉴权拒绝后按 `Visibility.PUBLIC` 公开读取 |

**二、给管理服务里别的上下文调用的接口**

| 做什么 | 接口 | 谁调用 | 要点 |
|---|---|---|---|
| 管理服务自己的接口放不放行 | `authorizeOperation` | 四个上下文的入口，统一拦截 | 入口声明要什么身份，不满足就拒绝 |

除此之外没有：身份与会话、审计、用量都不调用这一块的业务接口。

**三、给前端页面调用的接口**

都经过上面的统一拦截。「谁能用」写的是登录的人要有什么身份。

工作区和成员：

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 创建工作区 | `createWorkspace` | 平台管理员 | 可同时指定首位管理者；首位管理者不合规时整个拒绝 |
| 指定管理者 | `assignManager` | 平台管理员 | 不是成员的加入并成为管理，已是成员的改为管理 |
| 取消管理者身份 | `revokeManager` | 平台管理员 | 改为读写；可以是最后一名 |
| 归档 | `archiveWorkspace` | 平台管理员 | 归档后成员类操作一律拒绝 |
| 恢复 | `restoreWorkspace` | 平台管理员 | |
| 加成员 | `addMembers` | 工作区管理者，进入工作区的平台管理员 | 一次可加多人 |
| 改成员角色 | `changeMemberRole` | 工作区管理者，进入工作区的平台管理员 | 「最后一名管理者」只拦工作区管理者 |
| 移除成员 | `removeMember` | 工作区管理者，进入工作区的平台管理员 | 同上 |

角色：

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 创建自定义角色 | `createCustomRole` | 平台管理员 | 含从已有角色复制 |
| 修改自定义角色 | `reviseCustomRole` | 平台管理员 | 换基础角色时增减项清空 |
| 删除自定义角色 | `deleteCustomRole` | 平台管理员 | 有成员在用时拒绝 |

服务账号和 Key：

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 申请服务账号 | `applyServiceAccount` | 工作区管理者 | 工作区已归档时拒收 |
| 撤回申请 | `withdrawApplication` | 工作区管理者 | 记录不保留 |
| 通过申请 | `approveApplication` | 平台管理员 | 可写意见；通过后不自动生成 Key |
| 驳回申请 | `rejectApplication` | 平台管理员 | 可写意见；记录不保留，意见留在审计里 |
| 直接创建服务账号 | `createServiceAccount` | 平台管理员 | 立即生效，同时得到第一把 Key |
| 生成一把 Key | `issueApiKey` | 工作区管理者，平台管理员 | 完整内容只返回这一次；工作区已归档时拒绝 |
| 删除一把 Key | `revokeApiKey` | 工作区管理者，平台管理员 | |
| 删除服务账号 | `deleteServiceAccount` | 工作区管理者，平台管理员 | 它的 Key 全部失效 |

查询：

| 页面要什么 | 接口 |
|---|---|
| 我在这个工作区的角色和权限名，用来显示菜单和按钮；插件据此算出 Opik 前端的 34 个权限开关 | `getMyPermissions` |
| 我加入的工作区 | `listMyWorkspaces` |
| 工作区列表、详情、概览用的数字 | `listWorkspaces`、`getWorkspace`、`getWorkspaceSummary` |
| 成员列表；几个账号各在几个工作区 | `listMembers`、`countWorkspacesOf` |
| 角色与权限对照表 | `listRoles` |
| 服务账号、Key 的前缀、待审批的申请 | `listServiceAccounts`、`listApiKeys`、`getServiceAccountSummary` |

**四、发出的事件**

21 个，都由审计订阅。工作区变了 3 个，管理者和成员变了 5 个，自定义角色变了 3 个，服务账号和 Key 变了 8 个，回调里判定的结果 2 个（`KeyAccessDenied`、`DataOperationJudged`）。全名在底稿。

### 3.2.2 领域模型

三个聚合画在一张图上。领域服务不在这张图里，见 3.2.3。

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 工作区聚合 {
        class Workspace {
            <<聚合根>>
            状态 正常 已归档
            +create(name, firstManager) 创建
            +assignManager(candidate) 指定管理者
            +revokeManager(account) 取消管理者身份
            +addMembers(candidates, role) 加人
            +changeMemberRole(operator, account, role) 改角色
            +removeMember(operator, account) 移除
            +archive(othersActive) 归档
            +restore() 恢复
            +roleOf(account) 这个人在这里是什么角色
            +isUsable() 是否未归档
        }
        class Membership {
            <<实体>>
            +isManager() 是不是管理者
        }
        class WorkspaceName {
            <<值对象>>
            +of(text) 校验格式
        }
        class Candidate {
            <<值对象>>
            账号 是不是员工 是不是平台管理员
            +admissible() 能不能当成员
        }
    }
    namespace 角色聚合 {
        class Role {
            <<聚合根>>
            种类 默认 自定义
            +defineCustom(name, base, adjustments) 创建自定义角色
            +copyOf(source) 复制出一个自定义角色
            +revise(name, base, adjustments) 修改
            +retire(membersUsing) 删除
            +permissions() 算出权限集
        }
        class PermissionSet {
            <<值对象>>
            +adjust(added, removed) 在基础角色上增减
            +covers(required) 够不够
        }
        class Permission {
            <<值对象>>
            权限名 沿用 Opik 的 共 43 个
            +managementOnly() 是否只属于管理
        }
    }
    namespace 服务账号聚合 {
        class ServiceAccount {
            <<聚合根>>
            状态 待审批 已生效
            角色 只读 读写
            +apply(workspaceUsable, name, role, purpose) 申请
            +createActive(workspaceUsable, name, role, purpose) 平台管理员直接创建
            +approve(workspaceUsable, comment) 通过
            +reject(comment) 驳回
            +withdraw() 撤回
            +issueKey(workspaceUsable) 生成一把 Key
            +revokeKey(keyId) 删除一把 Key
            +delete() 删除
            +owns(secret) 这把 Key 是不是它的
        }
        class ApiKey {
            <<实体>>
            +matches(secret) 比对
        }
    }
    Workspace *-- Membership
    Workspace *-- WorkspaceName
    Workspace ..> Candidate : 加人时收到
    Role *-- PermissionSet
    PermissionSet *-- Permission
    ServiceAccount *-- ApiKey
    Membership ..> Role : 只记标识
    ServiceAccount ..> Workspace : 只记标识
```

状态只能经聚合根自己的方法改变，方法自己判断能不能做：`Workspace` 检查是不是已归档、这个人是不是已经是成员、动的是不是最后一名管理者、操作人是不是在改自己；`Role` 拒绝改默认角色和「工作区管理」那四项；`ServiceAccount` 待审批时只能通过、驳回、撤回，已生效后才能生成 Key 和删除。两个状态图见 PRD 规则 2、规则 4，这里不重画。服务账号这个聚合从简。

要留意的：

- 成员放在 `Workspace` 聚合里面，不单独成聚合：「最后一名管理者」「一个工作区里只有一个角色」都要同时看这个工作区的全部成员。代价是两位管理者同时改成员时，后保存的那一位要重试。
- 服务账号不放进 `Workspace` 聚合：它和成员之间没有必须同时成立的规则，放进去只会让管 Key 和改成员抢同一条记录。它所属的工作区要可用，这条规则怎样守见 3.2.3。
- 方法的参数里带着它判断要用的事实：`archive(othersActive)` 带着其余未归档的工作区有几个，`retire(membersUsing)` 带着有几个成员在用，`addMembers(candidates, role)` 带着每个人是不是员工、是不是平台管理员。事实由应用服务取来，规则写在聚合里。为什么这样做见 3.2.3。
- 改角色和移除的方法带着操作人：平台管理员进入工作区后用的是同一个页面、同一个接口，但「最后一名管理者」只拦工作区管理者。

待确认：PRD 没写到的四处按暂定处理建模。

- Opik 对二十来个只读接口有「公开可见」的回退：管理服务答拒绝之后，它会再来问一次这个工作区的标识，问到了就按「公开」去读，PRD 的契约没有写。暂定对这次再问一律答 400，不让它走公开读取，非成员和没登录的人仍然拿不到数据。按代码推，这时调用方得到的是 400，不是 401、403；2026-12-04 实测过的是另一种情形（答了工作区标识），调用方得到 404。在 EN-01 里实测后再定验收里的返回码。
- 创建工作区时带的首位管理者不合规，暂定整个创建被拒。
- 已归档工作区的项目数取不到（平台管理员不能进入已归档的工作区，前端向 Opik 取时会被拒），暂定列表上显示「—」。
- 待审批的申请由谁撤回，PRD 的状态图写「申请人」，状态表写「工作区管理者」，暂定本工作区的管理者都能撤回。

### 3.2.3 领域服务

只有一个。一条规则要同时用到两个以上聚合的状态和行为、放进哪一个都要让它认识别的聚合时，才立领域服务。

| 领域服务 | 回答什么 | 协作的聚合 | 为什么放不进某一个聚合 |
|---|---|---|---|
| `AccessDecision` | 这个请求放不放行（`decide`）；这个主体在这个工作区能做什么（`permissionsOf`） | `Workspace`：有没有归档、这个人是什么角色。`Role`：权限集够不够。`ServiceAccount`：这把 Key 是不是它的、属于哪个工作区。另外用到身份与会话答的「是谁」 | 一次判定要三个聚合各答一句再合成一个答案，放进任何一个，它都得认识另外两个。判定不改任何聚合的状态 |

`AccessDecision` 守规则 1「平台角色」「没有按项目的授权」「接口同样拒绝」「非成员 403」、规则 3「没有工作区不能访问」、规则 4「Key 的效力」。它用三个值对象：`Subject`（员工、平台管理员、服务账号或未认证，自己知道是不是按「管理」计算）、`Requirement`（已登录、平台管理员、某几个权限名、是成员即可，或认不出）、`Decision`（放行、未认证、无权，带原因）。判定和 Opik 真正执行之间，状态可能刚好变了，这一次按旧状态放过去，下一次请求生效，这就是规则里「立即」的含义。

判定拿「是谁」和「要什么」两样对照。是谁，由应用服务每次向身份与会话现问（`resolveSession` 答账号和是不是平台管理员），这一块不存平台角色；要什么，是管理服务自己的入口声明的，或回调入口从 Opik 的回调里认出来的。三种主体对五种要求：

| 要求 | 普通成员 | 平台管理员 | 服务账号的 Key |
|---|---|---|---|
| 已登录 | 会话有效就放行 | 同左 | 拒绝：Key 不是登录 |
| 是平台管理员（管理后台的接口） | 拒绝 | 放行，不看任何工作区 | 拒绝 |
| 在某个工作区有某几个权限名（工作区里的接口、Opik 带了权限名的接口、地址表里对到权限名的地址） | 工作区未归档，他是成员，他的角色的权限集里这几个都有 | 工作区未归档，「管理」这个角色的权限集里这几个都有；不看成员关系 | 工作区未归档，Key 属于这个工作区，只读或读写的权限集里这几个都有 |
| 是这个工作区的成员即可（Opik 没带权限名的读接口） | 工作区未归档，他是成员 | 工作区未归档 | 工作区未归档，Key 属于这个工作区 |
| 认不出（权限名不在目录里，或没带权限名而地址不在地址表里） | 拒绝 | 拒绝 | 拒绝 |

平台管理员在工作区里的那一格，用的是 `Role` 里「管理」的权限集，所以以后调整「管理」的权限，他跟着变，不用另外维护一份。

**权限名和地址表放在哪**

权限的名字直接用 Opik 的（D32），Opik 问「他有没有这几个名字」，判定直接查，没有翻译表。剩下两样东西，各放一层：

| 东西 | 放哪 | 为什么 |
|---|---|---|
| 权限名目录（43 个，在用 41 个）、四个默认角色各有哪些、判定规则 | `domain`：`Permission`、`Role`、`AccessDecision` | 「哪个角色能做什么」是这一块的业务规则，页面上的角色页、自定义角色、判定都用它 |
| 地址表：Opik 没带权限名的 105 个地址，各算「需要某个权限名」还是「是成员即可」 | `north/remote` 的防腐层：`OpikCallbackTranslator`、`OpikAddressTable` | 它记的是 Opik 的接口地址长什么样，跟着 Opik 的版本变，不跟着业务变。Opik 自己的权限声明也是写在接口入口上的，这张表是替它补漏 |

防腐层只认、不判：它把一次回调认成 `Requirement` 的后三种之一（某几个权限名、是成员即可、认不出），交给应用服务。三条保障：

1. 地址表集中成一张，不散在代码各处。
2. 认不出就如实交出「认不出」，拒绝这条规则写在 `AccessDecision` 里。防腐层没有放行的权力，漏认一个地址的后果是被拒，不是被放过。
3. 一条测试守住完整性：重扫当前 Opik 版本的全部接口，权限名都要在目录里，没带权限名的地址和方法都要在地址表里，多出来的让测试失败。

目录、四个角色的定义、地址表的内容和依据，都在[权限对照表](opik-permission-mapping.md)。回调里没有请求方法，有几处查看和修改共用地址的接口拦不住，是已知例外（D36，对照表 3.3）。

上一版另有四个领域服务，这一版都去掉了：它们各自只是包着一次查询，没有哪个是几个聚合在协作。规则下沉到聚合，要的事实由应用服务取来交给聚合的方法：

| 规则 | 现在由谁守 | 要的事实从哪来 | 兜底 |
|---|---|---|---|
| 平台管理员、不是员工的人不能被加为成员 | `Workspace` 的 `create`、`assignManager`、`addMembers`，看 `Candidate` | 应用服务向身份与会话问这几个账号 | 不需要：问完之后他才被提为平台管理员的，规则本来就保留他的成员关系 |
| 至少保留一个未归档的工作区 | `Workspace.archive(othersActive)` | 应用服务向资源库数其余未归档的 | 归档在进程里排队执行 |
| 有成员在用的角色不能删 | `Role.retire(membersUsing)` | 应用服务向资源库数用这个角色的成员 | 成员到角色的外键 |
| 所属工作区已归档时不能申请、审批、生成 Key | `ServiceAccount` 的 `apply`、`createActive`、`approve`、`issueKey` | 应用服务取出工作区问 `isUsable` | 不需要：刚问完就被归档的，多出的申请或 Key 一样被判定拒绝 |
| 名称不重（工作区、角色在全平台，服务账号在同一工作区内） | 不进模型，由唯一索引守 | 应用服务保存前先查一次，为了给出明白的提示 | 唯一索引本身 |

代价：聚合信的是交到它手里的事实，取对事实是应用服务的事。每个这样的命令只有一个应用服务方法在调，取事实的代码各只有一处。

其余要留意的：

- 最近使用时间不再用事件传：带 Key 的请求放行之后，应用服务直接让资源库更新这一列，不经聚合保存，免得和管理操作抢同一条记录；写不进去只记日志，照样放行。代价是带 Key 的回调多一次写。Opik 对 Key 的缓存设为 0 之后每个请求都会回调，所以只在距上次记录超过一分钟时才写（一条带条件的更新），「最近使用」精确到分钟。

### 3.2.4 核心接口的内部协作

图上的「应用服务」是每个上下文 `north/local` 里的那一层，这一块有四个：`AccessAppService`、`WorkspaceAppService`、`RoleAppService`、`ServiceAccountAppService`。它接住入口转来的请求，开事务，取出聚合，把聚合判断要用的事实取来，调聚合或领域服务的一个方法，保存，发事件；它自己不写业务判断。图上一条泳道只代表一样东西，一个资源库一条。「资源库」（Repository）是聚合的存取口：`south/port` 里一个聚合一个接口，这一块有 `WorkspaceRepository`、`RoleRepository`、`ServiceAccountRepository`。它把聚合整个取出来、整个存回去，也回答「其余未归档的有几个」这类查询；实现在 `south/adapter` 里，用 MyBatis 读写管理服务在 MySQL 里的库。聚合和应用服务只认接口，不知道表长什么样。管理操作发给审计的事件都在同一个事务里送达；Opik 回调发出的两类事件（`KeyAccessDenied`、`DataOperationJudged`）则在判定后异步送达审计，不阻塞回调（见 3.1.2 与 ADR-0004）。

按 3.2.1 的三类接口画：给别的系统调用的两个鉴权回调都画（`GET /workspaces/workspace-id` 直接答 400，仅文字说明）；给别的上下文调用的一个画；给前端的画四个，它们要取聚合之外的事实，或者有并发时的兜底。

**一、给别的系统调用的接口**

**`authorizeSession` 带会话的请求放不放行（`POST /opik/auth-session`）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    participant OPIK as Opik 后端
    box rgb(30,27,75) 工作区与授权
        participant IN as 回调入口<br/>防腐层
        participant APP as AccessAppService<br/>应用服务
        participant WREPO as Workspace<br/>资源库
        participant AD as AccessDecision<br/>领域服务
        participant W as Workspace<br/>聚合
        participant R as Role<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant ID as 身份与会话
        participant AUD as 审计
    end
    OPIK->>IN: 带会话回调（POST /opik/auth-session）
    IN->>APP: 识别所需权限、提取来源 IP（authorizeSession）
    APP->>ID: 这个会话是谁（resolveSession）
    ID-->>APP: 员工/平台管理员，或未认证
    APP->>WREPO: 已认证时按名取出工作区（findByName）
    APP->>AD: 带着主体、要求和工作区判定（decide）
    AD->>W: 是否未归档、这个人是什么角色（isUsable、roleOf）
    AD->>R: 经 RoleRepository 取出角色，核对权限集（permissions、covers）
    AD-->>APP: 放行、未认证或无权
    APP--)AUD: 删除类请求异步发事件（DataOperationJudged）
    APP-->>IN: 判定结果（CallbackAuthorization）
    IN-->>OPIK: 放行答 200（操作人、工作区），否则 401/403
```

读代码时抓四条主线即可：

- **入口与防腐层**：`OpikAuthCallbackController` 收到回调后，经 `OpikCallbackTranslator` 把 `requiredPermissions`（或无权限名时查 `OpikAddressTable`）翻译成 `Requirement`，并提前提取 `SourceIp`（因审计在异步线程跑，拿不到当前 HTTP 请求）。
- **短路与边界**：`authorizeSession` 在只读事务内执行。会话无效时直接答 401，不再查工作区；`Requirement` 认不出时直接答 403。平台管理员不看成员关系，借用 `Role.MANAGE_ID` 计算（`Subject.countsAsManager`）；只要求「是成员即可」（`Requirement.Member`）时，工作区未归档且有角色即放行，不核对 `covers`。
- **异步审计**：仅已认证主体发起删除类数据请求（`DataOperationKind`）时，无论放行还是 403，都会发布 `DataOperationJudged`；由 `AuditSubscriber` 在有界线程池 `auditExecutor` 异步落库，失败仅记错误日志，绝不阻塞或影响判定。
- **高频调用**：这种回调 Opik 不缓存，每个页面请求都走一遍（实测两遍），所以全程只向身份与会话（`SessionResolver`）问一次，其余在本块按主键或唯一索引查。

**`authorizeApiKey` 带 Key 的请求放不放行（`POST /opik/auth`）**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    participant OPIK as Opik 后端
    box rgb(30,27,75) 工作区与授权
        participant IN as 回调入口<br/>防腐层
        participant APP as AccessAppService<br/>应用服务
        participant SREPO as ServiceAccount<br/>资源库
        participant SA as ServiceAccount<br/>聚合
        participant WREPO as Workspace<br/>资源库
        participant AD as AccessDecision<br/>领域服务
        participant R as Role<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant AUD as 审计
    end
    OPIK->>IN: 带 Key 回调（POST /opik/auth）
    IN->>APP: 识别所需权限、提取来源 IP（authorizeApiKey）
    APP->>SREPO: 按 Key 散列查服务账号（findByKeyDigest）
    APP->>SA: 校验账号生效且 Key 匹配（keyFor）
    APP->>WREPO: 认出 Key 时按名取工作区（findByName）
    APP->>AD: 带着主体、要求和工作区判定（decide）
    AD->>AD: 校验工作区未归档且属于该服务账号（isUsable）
    AD->>R: 经 RoleRepository 取只读/读写权限集（permissions、covers）
    AD-->>APP: 放行、未认证或无权
    alt 放行
        APP->>SREPO: 更新最近使用时间，1 分钟节流（recordKeyUsed）
    else 拒绝
        APP->>SREPO: 401 时查已删 Key 表区分已删/无效（findDeletedKeyHolder）
        APP->>APP: 归类五种拒绝原因（KeyRefusal）
        APP--)AUD: 异步发事件（KeyAccessDenied）
    end
    APP--)AUD: 有效 Key 的删除类请求异步发事件（DataOperationJudged）
    APP-->>IN: 判定结果（CallbackAuthorization）
    IN-->>OPIK: 放行答 200（服务账号名、工作区），否则 401/403
```

读代码时留意它与 `authorizeSession` 的四个关键差异：

- **不出本块**：Key 的散列查库（`findByKeyDigest`）与 `ServiceAccount.keyFor` 校验都在 `AccessAppService` 完成，`AccessDecision` 只基于构造好的 `Subject` 核对工作区未归档、归属一致以及只读/读写权限，不访问身份与会话。
- **不包外层事务**：放行时更新 `last_used_at` 只改一列且距上次记录超过 1 分钟才写入（`recordKeyUsed`），写失败仅记 `warn` 日志、照样放行。
- **拒绝归因与溯源**：被拒后由 `KeyRefusal` 归类五种审计原因——Key 有效（403）按工作区区分「非所属工作区 / 已归档 / 缺权限」；Key 无效（401）查 `revoked_api_key` 表区分「已删除的 Key」（记原服务账号名）与「无效 Key」（操作人记未知），再异步发 `KeyAccessDenied`。
- **删除类同样记审计**：有效 Key 发起删除类请求时，放行和 403 都会异步发 `DataOperationJudged`（403 时会同时发 `KeyAccessDenied` 与 `DataOperationJudged`）。Opik 对 Key 的缓存已设为 0（D35），每个带 Key 的请求都走一遍（实测两遍）。

**`GET /workspaces/workspace-id` 阻断公开读取回退**

Opik 后端在鉴权回调返回 401/403 后，对二十来个只读接口会追加调用 `GET /workspaces/workspace-id` 尝试以 `Visibility.PUBLIC` 回退读取。`OpikAuthCallbackController` 对该入口固定返回 `400 Bad Request`（不进应用服务、不查库），确保未登录或非成员无法通过公开可见性绕过隔离。

**二、给管理服务里别的上下文调用的接口**

**`authorizeOperation` 管理服务自己的接口放不放行**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor U as 登录的人<br/>经前端
    box rgb(30,27,75) 工作区与授权
        participant IC as 拦截器<br/>north/remote
        participant APP as AccessAppService<br/>应用服务
        participant AD as AccessDecision<br/>领域服务
    end
    box rgb(4,47,46) 别的上下文
        participant ID as 身份与会话
    end
    participant T as 目标接口<br/>四个上下文里任何一个的入口
    U->>IC: 请求管理服务的一个接口
    IC->>IC: 读目标接口上声明的身份
    IC->>APP: 这个请求放不放行（authorizeOperation）
    APP->>ID: 这个会话是谁（resolveSession）
    APP->>AD: 放不放行（decide）
    AD-->>APP: 放行、未认证或无权
    APP-->>IC: 结果
    IC->>T: 放行才进到目标接口，带上操作人
    IC-->>U: 不放行时直接答 401 或 403
```

声明的身份有三种：已登录、平台管理员、在某个工作区有某项权限。第三种时判定还要看 `Workspace` 和 `Role`，和 `authorizeSession` 的第 6、7 步一样。目标接口所在的模块只用 `shared/` 里的注解，代码里不引用 `workspace`；目标接口在身份与会话里时，运行时是先问它「这个会话是谁」，再放进它的接口，代码上没有环。

**三、给前端页面调用的接口**

**`addMembers` 加成员**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者
    box rgb(30,27,75) 工作区与授权
        participant APP as WorkspaceAppService<br/>应用服务
        participant RREPO as RoleRepository<br/>资源库
        participant WREPO as WorkspaceRepository<br/>资源库
        participant W as Workspace<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant ID as 身份与会话
        participant AUD as 审计
    end
    M->>APP: 加这几个人，角色是这个（addMembers）
    APP->>ID: 这几个账号是什么人（lookupEmployees）
    ID-->>APP: 每个人是不是员工、是不是平台管理员
    APP->>RREPO: 这个角色存在吗
    APP->>WREPO: 取出 Workspace
    APP->>W: 带着这些人的情况加人（addMembers）
    W->>W: 已归档、已是成员、不是员工、是平台管理员，有一样就整个拒绝
    W-->>APP: 加好了，或拒绝的原因
    APP->>WREPO: 保存
    APP--)AUD: 事件：MembersAdded
```

员工目录不可用时第 2 步答不出，整个拒绝。`assignManager` 和带首位管理者的 `createWorkspace` 是同一个形状。

**`archiveWorkspace` 归档**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    box rgb(30,27,75) 工作区与授权
        participant APP as WorkspaceAppService<br/>应用服务
        participant REPO as WorkspaceRepository<br/>资源库
        participant W as Workspace<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant AUD as 审计
    end
    PA->>APP: 归档这个工作区（archiveWorkspace）
    APP->>APP: 拿归档用的锁，一次只做一个归档
    APP->>REPO: 取出 Workspace，数其余未归档的有几个
    APP->>W: 归档（archive），带上这个数
    W->>W: 已经归档，或其余一个不剩，就拒绝
    W-->>APP: 已归档，或拒绝的原因
    APP->>REPO: 保存
    APP--)AUD: 事件：WorkspaceArchived
```

归档只改 `Workspace` 的状态，成员、服务账号、Key 都不动；之后每一次请求在判定里因为 `isUsable` 答否被拒，这就是「立即失去访问」。第 2 步的锁在进程里，依赖单实例部署。

**`deleteCustomRole` 删除自定义角色**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    box rgb(30,27,75) 工作区与授权
        participant APP as RoleAppService<br/>应用服务
        participant RREPO as RoleRepository<br/>资源库
        participant WREPO as WorkspaceRepository<br/>资源库
        participant R as Role<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant AUD as 审计
    end
    PA->>APP: 删除这个自定义角色（deleteCustomRole）
    APP->>RREPO: 取出 Role
    APP->>WREPO: 全部工作区里有几个成员在用它
    APP->>R: 删除（retire），带上这个数
    R->>R: 是默认角色，或有成员在用，就拒绝
    R-->>APP: 可以删，或拒绝的原因
    APP->>RREPO: 删掉这个角色
    APP--)AUD: 事件：CustomRoleDeleted
```

数完到删除之间有人刚被分配了这个角色时，成员到角色的外键让后保存的一方失败。

**`issueApiKey` 生成一把 Key**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor M as 工作区管理者<br/>或平台管理员
    box rgb(30,27,75) 工作区与授权
        participant APP as ServiceAccountAppService<br/>应用服务
        participant SREPO as ServiceAccountRepository<br/>资源库
        participant WREPO as WorkspaceRepository<br/>资源库
        participant W as Workspace<br/>聚合
        participant SA as ServiceAccount<br/>聚合
    end
    box rgb(4,47,46) 别的上下文
        participant AUD as 审计
    end
    M->>APP: 给这个服务账号生成一把 Key（issueApiKey）
    APP->>SREPO: 取出 ServiceAccount
    APP->>WREPO: 取出它所属的 Workspace
    APP->>W: 有没有归档（isUsable）
    APP->>SA: 生成一把 Key（issueKey），带上工作区可不可用
    SA->>SA: 还在待审批或工作区不可用就拒绝，否则生成，只留散列和前缀
    SA-->>APP: 完整的 Key
    APP->>SREPO: 保存
    APP--)AUD: 事件：ApiKeyIssued
    APP-->>M: 完整的 Key，只返回这一次
```

`applyServiceAccount`、`approveApplication`、`createServiceAccount` 是同一个形状，都先问工作区可不可用。刚问完就被归档的，多出的这把 Key 在判定里一样被拒。

其余接口都是应用服务取出聚合、调它的一个方法、保存、发事件，不画图：`revokeManager`、`restoreWorkspace`、`changeMemberRole`、`removeMember`、`createCustomRole`、`reviseCustomRole`、`withdrawApplication`、`rejectApplication`、`revokeApiKey`、`deleteServiceAccount`。查询里 `getMyPermissions` 调的是 `AccessDecision.permissionsOf`，其余直接读。

### 3.2.5 代码结构

```
workspace/
├── north/
│   ├── remote/    Opik 回调的两个入口和防腐层（OpikCallbackTranslator、OpikAddressTable）；各块入口的统一拦截；管理和查询的接口
│   └── local/     AccessAppService、WorkspaceAppService、RoleAppService、ServiceAccountAppService
├── pl/            请求和响应；3.2.1 表里的 21 个事件
├── domain/
│   ├── AccessDecision、Subject、Requirement、Decision
│   ├── workspace/        Workspace、Membership、WorkspaceName、Candidate
│   ├── role/             Role、PermissionSet、Permission
│   └── serviceaccount/   ServiceAccount、ApiKey
└── south/
    ├── port/      WorkspaceRepository、RoleRepository、ServiceAccountRepository；访问身份与会话的接口
    └── adapter/   上面的实现
```

### 3.2.6 技术难点

每个请求都要判定，而且实测 Opik 对每个请求回调两次：带会话的回调 Opik 本来就不缓存；带 Key 的回调，为了堵住「缓存不看地址」的洞，也把缓存关了（D35）。每次向身份与会话问一次这是谁（带 Key 时不问），其余在本块按主键或唯一索引查。管理服务先不留缓存，这样「立即生效」不用另想办法。压测不够时再加「这把 Key 是谁」的短缓存：只缓存身份，放不放行每次重新判，代价是撤掉 Key 之后有这几秒的延迟。

回调里没有请求方法，所以地址表只能按地址认。查看和修改共用一个地址、又都没带权限名的接口分不开，这是 D36 接受的例外。要根治只有改 Opik 源码或在 Opik 前面加一层能看到方法的网关，这一期都不做。

Opik 升级时权限名和接口会变。靠 3.2.3 的那条完整性测试发现：新版本多出来的权限名或地址会让测试失败，在有人把它加进目录或地址表之前，线上对它一律拒绝。

要看「全部」的规则，取来事实和保存之间都有空隙，各靠一样东西兜底：

- 一边删自定义角色、一边把它分配给成员：靠成员到角色的外键，后保存的那一方失败。
- 两个人同时用同一个名称建工作区、建角色，或在同一个工作区里建同名的服务账号：靠名称的唯一索引。
- 两位平台管理员同时归档最后两个工作区：归档这一个操作在进程里排队执行（单实例部署，一把锁就够）。

## 3.3 身份与会话 Identity（支撑域，领域模型从简）

**一、给别的系统调用的接口**：没有。登录时是它去调身份源，不是被调。

**二、给管理服务里别的上下文调用的接口**

| 做什么 | 接口 | 谁调用 | 要点 |
|---|---|---|---|
| 这个会话是谁 | `resolveSession` | 工作区与授权，每次判定 | 答账号和是不是平台管理员；会话不在、过期或账号已停用就答无效 |
| 这几个账号是什么人 | `lookupEmployees` | 工作区与授权，加成员和列成员时 | 答是不是员工、是不是平台管理员，以及姓名、部门、是否登录过 |

**三、给前端页面调用的接口**

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 登录 | `signIn` | 员工 | 经身份源认证；首次登录建档；账号已停用时拒绝 |
| 用内置管理员账号登录 | `signInAsBuiltInAdmin` | 持有口令的人 | 账号已关闭或口令不对时拒绝 |
| 退出 | `signOut` | 已登录的人 | 会话作废 |
| 改平台角色 | `changePlatformRole` | 平台管理员 | 不能改自己；不能动最后一名平台管理员 |
| 停用 | `deactivateUser` | 平台管理员 | 同上；他的会话同时作废 |
| 恢复 | `reactivateUser` | 平台管理员 | |

| 页面要什么 | 接口 |
|---|---|
| 当前登录的是谁 | `whoAmI` |
| 搜员工目录 | `searchDirectory` |
| 用户列表、概览用的数字 | `listUsers`、`getUserSummary` |
| 设置页的身份源信息 | `getIdentitySettings` |

**四、定时和事件**：定时器每隔一段时间调 `purgeExpiredSessions` 清掉过期的会话。发出 6 个事件，都由审计订阅：`SignedIn`、`SignInFailed`、`SignedOut`、`PlatformRoleChanged`、`UserDeactivated`、`UserReactivated`。

领域模型只有一个聚合，没有领域服务：

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
classDiagram
    namespace 用户聚合 {
        class User {
            <<聚合根>>
            平台角色 平台管理员 普通成员
            状态 正常 已停用
            +enroll(profile, initialAdmin) 首次登录建档
            +openSession(now) 登录，开一个会话
            +closeSession(sessionId) 退出
            +principalOf(sessionId, now) 这个会话现在还算不算数
            +changePlatformRole(operator, role, otherAdmins) 改平台角色
            +deactivate(operator, otherAdmins) 停用并作废全部会话
            +reactivate() 恢复
        }
        class Session {
            <<实体>>
            +isAlive(now) 是否还在有效期内
        }
    }
    User *-- Session
```

会话放在 `User` 聚合里面：停用和作废会话在一个方法里完成，被停用的人也开不了新会话，所以「停用后会话立即失效」不靠两处配合。代码结构同 3.1.3 的第一种，模块名 `identity`，`domain/user/` 下是图上的两个类。

**平台角色和工作区角色是两样东西**，只是都叫「角色」。PRD 的规则 1 就是分开定义的：

| | 平台角色 | 工作区角色 |
|---|---|---|
| 说的是什么 | 这个人在整个平台上是什么身份 | 这个人在某一个工作区里能做什么 |
| 有哪些 | 只有两种：平台管理员、普通成员 | 管理、读写、标注、只读，加自定义角色；每个是一组权限 |
| 记在哪 | `User` 上的一个属性，一个人一个 | `Workspace` 里的成员关系上，一个人在每个工作区各一个 |
| 归哪个上下文 | 身份与会话 | 工作区与授权 |

- 工作区角色里没有「平台管理员」。规则 1 写明平台管理员不需要、也不能被加为工作区成员，所以他在任何工作区都没有成员关系，也就没有工作区角色。
- 两者只在判定时碰一次：平台管理员进入任何未归档的工作区，按「管理」这个工作区角色的权限集计算（`Subject.countsAsManager`）。他是借用这组权限，不是拥有这个角色。
- 平台角色放在身份与会话，是因为规则 5 把它和停用绑在一起：「不能停用最后一名平台管理员」「不能把最后一名平台管理员降级」要同时看一个人的平台角色和账号状态，这两样必须在同一个聚合里。放到工作区与授权去，停用一个人就要反过来问那一块，两个上下文互相调用。
- 它只有两个取值、没有自己的行为，所以图上是 `User` 的一行，不单画一个值对象。

要留意的：

- 「最后一名平台管理员」要数全部用户。上一版为它立了一个领域服务，这一版去掉：应用服务向资源库数出其余正常的平台管理员有几个，交给 `changePlatformRole`、`deactivate`，由 `User` 自己拒绝。两位平台管理员同时把对方降级会让它失守，所以这两个操作在进程里排队执行。
- 内置管理员账号建成一条内置的 `User`：不出现在用户列表里，不能改、不能停，口令由内置账号那个认证适配器按部署配置核对。这样它的会话和审计里的操作人都有着落。
- 身份源和员工目录是 `south/port` 里的两个接口，实现有 OIDC、内置账号、本地目录表、测试替身，UASS 的留空。
- 这一块不调用工作区与授权。它的管理接口同样在入口声明所需身份，由 `workspace` 里的拦截器先判定，判定再回头调 `resolveSession`。

**核心接口的内部协作**

这一块没有给别的系统调用的接口。给工作区与授权调用的两个都画，给前端的画登录和停用。图上的应用服务是 `IdentityAppService`，资源库是 `UserRepository`，含义同 3.2.4 开头的说明。

**`resolveSession` 这个会话是谁**（给工作区与授权，每次判定都调）

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    box rgb(4,47,46) 别的上下文
        participant WS as 工作区与授权<br/>AccessAppService
    end
    box rgb(30,27,75) 身份与会话
        participant APP as IdentityAppService<br/>应用服务
        participant REPO as UserRepository<br/>资源库
        participant U as User<br/>聚合
    end
    WS->>APP: 这个会话是谁（resolveSession）
    APP->>REPO: 按会话取出它所属的 User
    APP->>U: 这个会话现在还算不算数（principalOf）
    U->>U: 会话不在、已过期，或账号已停用，就不算
    U-->>APP: 账号和平台角色，或无效
    APP-->>WS: 账号、是不是平台管理员，或无效
```

**`lookupEmployees` 这几个账号是什么人**（给工作区与授权，加成员和列成员时调）

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    box rgb(4,47,46) 别的上下文
        participant WS as 工作区与授权<br/>WorkspaceAppService
    end
    box rgb(30,27,75) 身份与会话
        participant APP as IdentityAppService<br/>应用服务
        participant DIR as 员工目录适配器<br/>south，防腐层
        participant REPO as UserRepository<br/>资源库
    end
    participant IDP as 身份源和员工目录<br/>外部
    WS->>APP: 这几个账号是什么人（lookupEmployees）
    APP->>DIR: 这几个账号在不在目录里，姓名和部门
    DIR->>IDP: 按对方的协议查
    IDP-->>DIR: 查到的人
    APP->>REPO: 这几个账号有没有建档，是不是平台管理员
    APP-->>WS: 每个账号：是不是员工、是不是平台管理员、姓名、部门、是否登录过
```

没登录过的人没有建档，只有目录里的姓名和部门。目录不可用时照实答不可用，由调用方决定怎么办。

**`signIn` 登录**（给前端）

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor E as 员工<br/>浏览器
    box rgb(30,27,75) 身份与会话
        participant IN as 登录入口<br/>north/remote
        participant APP as IdentityAppService<br/>应用服务
        participant REPO as UserRepository<br/>资源库
        participant U as User<br/>聚合
        participant AD as 身份源适配器<br/>south，防腐层
    end
    participant IDP as 身份源<br/>外部
    participant AUD as 审计
    E->>IN: 登录
    IN->>IDP: 转去身份源认证
    IDP-->>IN: 带着认证结果回来
    IN->>APP: 登录（signIn）
    APP->>AD: 核实认证结果，取账号、姓名、部门
    AD->>IDP: 按对方的协议核实
    APP->>REPO: 按账号取出 User，没有就新建
    APP->>U: 首次登录先建档（enroll），再开一个会话（openSession）
    U->>U: 账号已停用就拒绝
    APP->>REPO: 保存
    APP--)AUD: 事件：SignedIn，失败时是 SignInFailed
    IN-->>E: 写入会话 Cookie
```

身份源拒绝或超时就不建档，只发 `SignInFailed`。在初始平台管理员名单里的人，建档时直接是平台管理员。内置管理员账号走另一个适配器，后半段相同。

**`deactivateUser` 停用**（给前端）

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    actor PA as 平台管理员
    box rgb(30,27,75) 身份与会话
        participant APP as IdentityAppService<br/>应用服务
        participant REPO as UserRepository<br/>资源库
        participant U as User<br/>聚合
    end
    participant AUD as 审计
    PA->>APP: 停用这个人（deactivateUser）
    APP->>APP: 拿「改平台角色、停用」共用的锁
    APP->>REPO: 取出 User，数其余正常的平台管理员
    APP->>U: 停用（deactivate），带上操作人和这个数
    U->>U: 是操作人自己，或他是最后一名平台管理员，就拒绝
    U->>U: 改成已停用，作废他的全部会话
    APP->>REPO: 保存
    APP--)AUD: 事件：UserDeactivated
```

`changePlatformRole` 是同一个形状。停用之后，工作区与授权下一次问 `resolveSession` 就得到无效。其余接口都是取出 `User`、调一个方法、保存、发事件。

待确认：「最后一名平台管理员」算不算内置管理员账号，PRD 没有写。暂定不算：至少保留一名员工身份的平台管理员，规则不随部署配置变。

## 3.4 审计 Audit（通用域，不建模）

**一、给别的系统调用的接口**：没有。把记录推到外部日志系统不在本期范围。

**二、给管理服务里别的上下文用的**：不提供调用接口，只订阅事件。

| 做什么 | 接口 | 谁发出 | 要点 |
|---|---|---|---|
| 把事件记成审计记录 | 订阅另两块发出的全部事件 | 工作区与授权、身份与会话 | 按规则 7 的类别各记一条：时间、操作人、类别、操作、对象、工作区、详情、来源 IP、结果、记录编号 |

**三、给前端页面调用的接口**

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 查全平台的记录 | `searchAuditRecords` | 平台管理员 | 按类别、工作区、结果、关键字、时间范围 |
| 导出 | `exportAuditRecords` | 平台管理员 | 按当前的查询条件 |
| 查一个工作区的记录 | `listWorkspaceRecords` | 工作区管理者，平台管理员 | 不含来源 IP |
| 看保留期 | `getRetention` | 平台管理员 | |
| 改保留期 | `changeRetention` | 平台管理员 | 四选一；改了自己也记一条 |

**四、定时**：定时器每天调 `purgeExpiredRecords`，清除超过保留期的记录。

**订阅事件记一条**（给别的上下文用的入口）

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    box rgb(4,47,46) 发出事件的上下文
        participant SRC as 发出事件的应用服务<br/>例如 WorkspaceAppService
    end
    box rgb(30,27,75) 审计
        participant IN as 事件订阅入口<br/>north/remote
        participant APP as AuditAppService<br/>north/local
        participant DAO as 审计记录的数据访问<br/>south
    end
    SRC->>SRC: 保存聚合
    SRC--)IN: 发事件，在同一个事务里送达
    IN->>APP: 记一条
    APP->>APP: 按规则 7 的类别拼出一条记录
    APP->>DAO: 追加
    DAO-->>SRC: 写不进去就抛错，一路回到发出方
    SRC->>SRC: 都成功才提交，否则这次操作一起回滚
```

图上的发出方是占位：工作区与授权的四个应用服务和身份与会话的 `IdentityAppService` 都是这个走法。回调里判定发出的两种事件（`KeyAccessDenied`、`DataOperationJudged`）不在任何事务里，采用先答复 Opik 再进程内异步送达审计（已定，见 3.1.2 与 ADR-0004）。给前端的查询、导出、改保留期都是直接读写，不画图。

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

## 3.5 用量 Usage（支撑域，不建模，P2 建）

**一、给别的系统调用的接口**：没有。**二、给别的上下文调用的接口**：没有。

**三、给前端页面调用的接口**

| 做什么 | 接口 | 谁能用 | 要点 |
|---|---|---|---|
| 看全平台每天的 span 数 | `getDailySpans` | 平台管理员 | 最近 7、30、90 天 |
| 看各工作区近 30 日的 span 数 | `getWorkspaceUsage` | 平台管理员；工作区成员只能看自己的工作区 | 从高到低，带占比 |

**四、定时**：定时器每天调一次 `collectDailySpans`，把昨天的数算出来，连同最近 90 天里还缺的日子一起补上，按工作区、日期各存一行。

**`collectDailySpans` 采集**

```mermaid
%%{init: {'theme':'dark', 'themeVariables': {'fontSize':'14px'}}}%%
sequenceDiagram
    autonumber
    participant T as 定时器
    box rgb(30,27,75) 用量
        participant IN as 定时入口<br/>north/remote
        participant APP as UsageAppService<br/>north/local
        participant DAO as 用量表的数据访问<br/>south
        participant AD as 取数适配器<br/>south，防腐层
    end
    participant CK as Opik 的 ClickHouse
    T->>IN: 每天一次
    IN->>APP: 采集（collectDailySpans）
    APP->>DAO: 最近 90 天里哪些天还没有数
    APP->>AD: 取这些天各工作区的 span 数
    AD->>CK: 只读查询：按工作区、按天数 span
    CK-->>AD: 每个工作区每天一个数
    AD-->>APP: 翻译成本系统的工作区标识和日期
    APP->>DAO: 按工作区、日期各存一行
```

取不到时这一次什么都不存，只记日志，下一次连同缺的日子一起补。两个查询直接读用量表，不画图。

**数据从哪来。** span 只存在 Opik 的 ClickHouse 里，管理服务没有，所以只能向 Opik 这一侧要。有两种取法：

| | 调 Opik 后端的内部接口 | 直接查 Opik 的 ClickHouse |
|---|---|---|
| 怎样取 | `GET /v1/internal/usage/workspace-span-counts` | 用只读账号跑一条查询：按工作区、按天数 span |
| 取得到哪些天 | 只有昨天 | 任意一天 |
| 启用之前的历史 | 补不回来 | 补得回来 |
| 某天没取成 | 那天的数永远缺 | 下一次补算 |
| 绑在 Opik 的什么上 | 一个不对外、不带鉴权的接口 | `spans` 表的表名和三列：`workspace_id`、`id`、`created_at` |
| Opik 升级时的风险 | 接口改了或没了 | 表结构改了。基线里这张表正在迁到新的结构（`spans_local_v2`，按周分区），这个风险是实的 |
| 口径谁定 | Opik：昨天零点到今天零点创建的 span，去重，排除示例项目 | 自己写：要照 Opik 的写法去重（`COUNT(DISTINCT id)`），示例项目排不排自己定 |

暂定直接查 ClickHouse：趋势图一启用就有历史，漏掉的日子能补。两种取法都只在 `south` 的适配器里，换一种不动别处。算出来的数存进管理服务的库：页面不直接压 ClickHouse；Opik 里的数据以后被删了，已经记下的用量还在。

做 US-ADM-02 时建。代码结构用 3.1.3 的第二种，模块名 `usage`：`north` 里两个查询和一个定时入口，`south` 里是用量表的数据访问和取数的适配器。适配器带防腐层和测试替身，取不到时查询回答「不可用」，页面显示「暂无数据」。

待确认：取数的办法还没有定，上面两种都只读过代码，没有实测。选直接查 ClickHouse 的话，做之前要验证三件事：一次算 90 天的开销能不能接受（`created_at` 不在这张表的排序键里）；管理服务拿得到一个只读账号；示例项目排不排。每次升级 Opik 要把这条查询重跑一遍。验证不过就退到内部接口，再不行退到替身，页面显示「暂无数据」。PRD 的 Q8 写「开源版没有跨工作区的用量接口」，和代码对不上，要回头改 PRD。

---

自查：43 个故事里带状态变化的都有事件承接，只读的 18 个查询都有落法；52 条规则都有着落：41 条由聚合、领域服务或唯一索引守，审计的 5 条在不建模的模块里，4 条归界面，1 条自然成立，1 条 PRD 写明系统不强制。5 个场景在上下文之间按三块重走了一遍，在两个建模的上下文内部又走了一遍，前后一共改了 8 处，其中 3 处是合并之后重走时改的，另记下 3 处并发的兜底。27 张图逐张渲染过。独立切法做过两次，第二次按现在的方法重做，结果是同样的三块。没做的：常见变化的清单没有重列，仍是第一轮时列的。
