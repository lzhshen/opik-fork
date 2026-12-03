# 交付计划

## 故事清单

这张表由 `build_index.py` 从故事正文生成，不要手改。

<!-- story-index:begin -->
| 编号 | 名称 | 优先级 | 场景 | 前置故事 | 平台能力 |
|---|---|---|---|---|---|
| EN-01 | 工程骨架与本地联调 | P0 | 支撑 | — | CAP-OPIK-AUTH、CAP-OPIK-FE |
| EN-02 | 身份源适配器：登录认证与员工目录 | P0 | 支撑 | EN-01 | CAP-IDP、CAP-DIR |
| EN-03 | 领域模型与权限判定 | P0 | 支撑 | EN-01 | CAP-OPIK-AUTH |
| EN-04 | 新增界面的中英文切换 | P0 | 支撑 | EN-01 | CAP-OPIK-FE |
| US-AUTH-01 | 企业账号登录与退出 | P0 | 场景一 | EN-02 | CAP-IDP、CAP-OPIK-AUTH |
| US-AUTH-02 | 登录后的去向 | P0 | 场景一 | US-AUTH-01、EN-03 | CAP-OPIK-FE |
| US-WS-01 | 工作区列表与创建 | P0 | 场景一 | US-AUTH-02、EN-03 | CAP-DIR、CAP-OPIK-API |
| US-WS-02 | 指定管理者 | P0 | 场景一 | US-WS-01 | CAP-DIR |
| US-MEM-01 | 成员列表 | P0 | 场景一 | US-AUTH-02 | CAP-DIR |
| US-MEM-02 | 添加成员 | P0 | 场景一 | US-MEM-01 | CAP-DIR |
| US-NAV-01 | 按角色显示菜单 | P0 | 场景一 | US-AUTH-02 | CAP-OPIK-FE |
| US-NAV-02 | 原有页面按角色显示按钮并拒绝越权 | P0 | 场景一 | US-NAV-01 | CAP-OPIK-FE、CAP-OPIK-AUTH |
| US-ACC-01 | 入驻主线端到端验收 | P0 | 场景一 | US-WS-02、US-MEM-02、US-NAV-02 | CAP-OPIK-API |
| US-SA-01 | 申请服务账号 | P0 | 场景二 | US-MEM-01 | — |
| US-SA-02 | 审核服务账号申请 | P0 | 场景二 | US-SA-01、US-WS-01 | — |
| US-SA-03 | 生成与删除 Key | P0 | 场景二 | US-SA-02 | — |
| US-SA-04 | 服务账号 Key 的鉴权 | P0 | 场景二 | US-SA-03、EN-03 | CAP-OPIK-AUTH |
| US-ING-01 | 范例应用带 Key 上报链路数据 | P0 | 场景二 | US-SA-04 | CAP-OPIK-API |
| US-ACC-02 | 接入主线端到端验收 | P0 | 场景二 | US-ING-01、US-ACC-01 | CAP-OPIK-API |
| US-MEM-03 | 修改角色与移除成员 | P0 | 场景四 | US-MEM-02、US-NAV-01 | — |
| US-NAV-03 | 工作区切换器 | P0 | 场景五 | US-AUTH-02 | CAP-OPIK-FE |
| US-OVW-01 | 工作区概览（成员视角） | P0 | 场景五 | US-NAV-01 | CAP-OPIK-API、CAP-DIR |
| US-ADM-01 | 平台概览：待办与数字 | P1 | 场景三 | US-WS-01、US-SA-02 | — |
| US-WS-03 | 工作区详情与取消管理者 | P1 | 场景三 | US-WS-02 | CAP-OPIK-API、CAP-DIR |
| US-WS-04 | 归档与恢复工作区 | P1 | 场景三 | US-WS-03、US-SA-04 | CAP-OPIK-AUTH |
| US-WS-05 | 平台管理员进入任意工作区 | P1 | 场景三 | US-WS-01、US-NAV-01 | CAP-OPIK-FE |
| US-USR-01 | 用户列表 | P1 | 场景三 | US-WS-01 | CAP-DIR |
| US-USR-02 | 授予与收回平台管理员 | P1 | 场景三 | US-USR-01 | — |
| US-USR-03 | 停用与恢复账号 | P1 | 场景三 | US-USR-01 | CAP-OPIK-AUTH |
| US-OVW-02 | 工作区概览（管理者视角） | P1 | 场景四 | US-OVW-01、US-SA-03 | — |
| US-SA-05 | 删除服务账号 | P1 | 场景四 | US-SA-04 | CAP-OPIK-AUTH |
| EN-06 | Opik 原有页面中文化 | P2 | 支撑 | EN-04 | CAP-OPIK-FE |
| US-ADM-02 | 平台概览：用量趋势 | P2 | 场景三 | US-ADM-01 | CAP-USAGE |
| US-USR-04 | 管控准入 | P2 | 场景三 | US-SET-01、US-USR-01、US-MEM-02 | — |
| US-SET-01 | 设置页 | P2 | 场景三 | US-WS-01 | CAP-IDP |
| US-SA-06 | 服务账号的管理方式 | P2 | 场景三 | US-SET-01、US-SA-03 | — |
| US-ROLE-01 | 角色列表与权限对照表 | P2 | 场景三 | US-WS-01、EN-03 | — |
| US-ROLE-02 | 创建与复制自定义角色 | P2 | 场景三 | US-ROLE-01 | — |
| US-ROLE-03 | 编辑与删除自定义角色 | P2 | 场景三 | US-ROLE-04 | — |
| US-AUD-01 | 记录访问管理事件 | P2 | 场景三 | EN-03、US-ROLE-03、US-USR-04、US-SA-06 | CAP-OPIK-AUTH |
| US-AUD-02 | 审计日志查询与详情 | P2 | 场景三 | US-AUD-01 | — |
| US-AUD-03 | 审计日志导出与保留期 | P2 | 场景三 | US-AUD-02、US-SET-01 | — |
| US-ROLE-04 | 分配自定义角色 | P2 | 场景四 | US-ROLE-02、US-MEM-03、US-NAV-02 | CAP-OPIK-FE、CAP-OPIK-AUTH |
| US-AUD-04 | 工作区操作记录 | P2 | 场景四 | US-AUD-02、US-OVW-02 | — |
| US-AUD-05 | 数据操作审计 | P3 | 场景三 | US-AUD-02 | CAP-OPIK-AUTH |

共 45 个故事：P0 22 个、P1 9 个、P2 13 个、P3 1 个。

按场景：支撑 5 个、场景一 9 个、场景二 6 个、场景三 18 个、场景四 5 个、场景五 2 个。
<!-- story-index:end -->

## 实施顺序

同一波次内的故事互不依赖，可以并行开 session；用「→」连起来的是一个接一个做。前一个优先级全部完成后才开始下一个。加粗的波次是一个优先级的收尾。

| 波次 | 故事 | 完成后可演示 |
|---|---|---|
| 1 | EN-01 | 本地一条命令起全套：Opik、认证服务、带自建插件的前端 |
| 2 | EN-02、EN-03、EN-04 | 身份源适配器可切换；权限判定回答鉴权回调；登录页中英文切换 |
| 3 | US-AUTH-01 | 用企业账号登录和退出 |
| 4 | US-AUTH-02 | 登录后按身份进入管理后台、工作区或「没有工作区」页面 |
| 5 | US-WS-01、US-MEM-01、US-NAV-01、US-NAV-03 | 平台管理员创建工作区；管理者看到成员列表；菜单按角色显示；切换工作区 |
| 6 | US-WS-02、US-MEM-02、US-NAV-02、US-SA-01、US-OVW-01 | 指定管理者；添加成员；原有页面按角色显示按钮并拒绝越权；申请服务账号；成员概览 |
| 7 | US-MEM-03、US-SA-02、US-ACC-01 | 改角色与移除；审核申请；入驻主线从头跑通 |
| **8** | US-SA-03 → US-SA-04 → US-ING-01 → US-ACC-02 | **P0 闭环**：建工作区、加人、按角色干活；应用拿到 Key，范例应用的数据进到项目日志；只读的 Key 写不进去 |
| 9 | US-ADM-01、US-WS-03、US-WS-05、US-USR-01、US-OVW-02、US-SA-05 | 平台概览的待办；工作区详情；进入任意工作区；用户列表；管理者概览；删除服务账号 |
| **10** | US-WS-04、US-USR-02、US-USR-03 | **P1 闭环**：归档后成员进不去、Key 被拒，恢复后照旧；授予平台管理员；停用账号后无法登录 |
| 11 | EN-06、US-ADM-02、US-SET-01、US-ROLE-01 | 原有页面显示中文；用量趋势；设置页；角色与权限对照表 |
| 12 | US-USR-04、US-SA-06、US-ROLE-02 | 管控准入；服务账号的另两种管理方式；创建自定义角色 |
| 13 | US-ROLE-04 → US-ROLE-03 | 把自定义角色分配给成员；修改后立即生效，使用中不能删除 |
| 14 | US-AUD-01 → US-AUD-02 | 每个管理操作自动留痕；按条件查询并看详情 |
| **15** | US-AUD-03、US-AUD-04 | **P2 闭环**：审计可导出、可设保留期；工作区管理者看到本工作区的操作记录 |
| **16** | US-AUD-05 | **P3**：删除 trace、删除项目进入审计日志 |

## 在哪里验证

| 行为 | 在哪里确认 | 由哪个故事负责 |
|---|---|---|
| 两条主线 | 本地全套环境里跑端到端脚本，每次合并前都跑 | US-ACC-01、US-ACC-02 |
| 撤权「立即」生效 | 本地全套环境，等待时间不超过 Opik 的鉴权缓存有效期 | US-MEM-03、US-SA-04、US-WS-04、US-USR-03 |
| 范例应用的数据在 Opik 里显示正确 | 本地全套环境，人工看一次日志页的输入、输出和会话 | US-ING-01 |
| 企业账号登录 | 开发测试环境用本地 OIDC 提供方；UASS 只能在生产部署时验证 | US-AUTH-01、EN-02 |
| 员工目录搜索 | 开发测试环境用本地目录表；UASS 的搜索能力待确认 | EN-02 |
| 用量数据的准确性 | 来源确定后在有真实数据的环境核对 | US-ADM-02 |
