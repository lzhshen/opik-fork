# 里程碑深模块架构体检（Architecture Deepening Survey）

本波次属于优先级闭环里程碑（或由人工显式触发）。你是只读架构体检节点，**禁止修改任何代码或文件**，将报告写入 `$ARTIFACTS_DIR/arch-survey.md`。

## 体检范围（YAGNI：聚焦近期热点，不漫无目的扫描上游 Opik 源码）

1. 以远端基线为准（优先 `origin/$BASE_BRANCH`，不存在再退回 `$BASE_BRANCH`）：先检查当前 HEAD 是否已包含该远端基线（若本地落后请在报告开头醒目提示同步，并改用 `git show origin/$BASE_BRANCH:<path>` 核对），再通过 `git log --oneline -n 30 "origin/$BASE_BRANCH" -- enterprise/ apps/opik-frontend/src/plugins/enterprise/` 找出近期高频改动的热点文件。
2. 结合 `enterprise/design/opik-enterprise-design.md`（四上下文边界与 4 条 ArchUnit 规则）及 `.archon/policy/coding-standards.md`（深模块词汇：`module` / `interface` / `depth` / `seam` / `adapter` / `leverage` / `locality`）扫描以下架构摩擦信号：
   - **浅模块（Shallow Modules）**：接口与实现几乎同样复杂的透传薄层（应用「删除测试」：删掉它之后复杂度是否消失）。
   - **跨接缝泄漏**：调用方为了理解一个业务概念需要在多个碎片文件间反复跳跃；或领域规则泄漏进 `north/local`、`north/remote`、前端组件。
   - **测试接缝退化**：为了可测而拆出一堆孤立纯函数，但真实 Bug 藏在它们之间的编排调用里（缺乏 locality）。
   - **设计方案自检信号**（见技术方案 §2.1）：是否出现服务账号规则膨胀、权限判定数据过度分散、`workspace` 聚合过多、或每加审计事件都要改审计代码。

## 输出格式（写入 `$ARTIFACTS_DIR/arch-survey.md`）

按推荐强度（`Strong` / `Worth exploring` / `Speculative`）列出候选加深项（若代码尚少或结构健康，允许 0 项，不要硬凑）：
- 涉及文件/模块
- 当前摩擦（Why）
- 加深建议（How：合并/内聚后的小接口形态，不写完整代码）
- 收益（Leverage & Locality、测试如何变简单）
- 末尾给出 **Top Recommendation**（下一个里程碑开工前最值得先处理的一项）。

返回 JSON：`candidates_count`（integer）与 `top_recommendation`（一句话中文，无候选项时写「结构健康，无需重构」）。
