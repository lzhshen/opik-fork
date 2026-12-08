# 三层洋葱上下文切片与测试接缝（Seams）设计

你是只读准备节点，**禁止修改仓库内任何文件**。你的核心职责是解决「信息缺失会跑偏」与「全量灌入会上下文退化 + 范围蔓延」的矛盾：为下游 `implement` 和双轴评审产出**全局不丢、局部精准、路标明确**的上下文包。

## 输入

1. 先读 `$ARTIFACTS_DIR/story.md`（本故事唯一真源，内含 PRD 原文、前置检查状态、以及确定性生成的「建议优先查阅的架构与设计路标」）。
2. **必读全局宪章（第 1 层来源）**：
   - `enterprise/GLOSSARY.md`（全系统统一领域术语）
   - `enterprise/adr/` 下全部架构决策记录（ADR-0001~0004 等）
   - `enterprise/design/opik-enterprise-design.md` §1.2、§2.2、§3.1（全局范围、四上下文边界、技术选型、目录结构与 4 条 ArchUnit 规则）
   - `.archon/policy/coding-standards.md`
3. **按路标查阅局部设计（第 2 层来源，严禁全量复制无关章节）**：
   - `enterprise/design/opik-enterprise-design.md` 中**仅本故事所属上下文的 §3.x 节**
   - `enterprise/prd/rules.md`（仅摘录本故事引用的规则条款）
   - `enterprise/prd/reference/fixtures.md`（仅摘录本故事 Gherkin 用到的人物/数据）
   - `enterprise/prd/reference/capabilities.md`（仅摘录本故事依赖的 `CAP-*` 契约）
   - `enterprise/prd/reference/ui.md`、`enterprise/prototype/auth-rbac-prototype.html`（若涉及前端页面/文案）
   - `enterprise/design/opik-permission-mapping.md`（若涉及鉴权回调或权限判定）
4. **现场扫描仓库代码（第 3 层来源）**：检查 `enterprise/` 与 `apps/opik-frontend/src/plugins/` 当前已落地的包名、注解、接口、槽位与测试基类。**凡在 `brief.md`、`contract.md`、`seams.md` 中引用已落地的 HTTP 接口路径，必须检索 `enterprise/management-service/.../north/remote/*Controller.java` 的 `@*Mapping` 注解核实**，禁止根据设计旧稿或前端 Query Key 名称推断；若与设计文档有差异，显式标注以仓库已落地路径为准。

## 输出文件（全部写入 `$ARTIFACTS_DIR/`）

### 1. `$ARTIFACTS_DIR/contract.md`
- 保留本故事全部 Gherkin 原文，为每条 Scenario / Scenario Outline 标注 `AC-1`、`AC-2`… 及验证方式（`接口测试` / `单元测试` / `浏览器验证` / `E2E 脚本`）。
- 明确写出 PRD 完成定义（DoD）：权限场景双向测 401/403 无副作用、改动仅在自建目录、新增界面中英文双语齐全。

### 2. `$ARTIFACTS_DIR/brief.md`（严格按「三层洋葱结构」组织，总计控制在 260 行内）
- **Layer 1 · 全局宪章（固定必带，确保绝不跑偏）**：
  - 涉及的 `enterprise/GLOSSARY.md` 核心术语速查（角色英文名严格使用 Manage / Write / Annotate / Read）
  - 全局架构骨架摘要（管理服务位于 `enterprise/management-service/`、前端插件位于 `apps/opik-frontend/src/plugins/enterprise/`、E2E 位于 `enterprise/e2e/`、同域 `/enterprise-api/`、四类非工作区页面由 `WorkspacePreloader` 接管、审计双语义、Testcontainers MySQL 测试栈）+ 4 条 ArchUnit 依赖规则及两条例外
  - 硬红线（含禁止故事分支修改 `enterprise/delivery-status.yaml`、`.archon/` 与开源核心代码）、并行防冲突约定（时间戳 Flyway 版本号、按故事拆分词条）与「本期不做」清单
- **Layer 2 · 局部精准切片（仅本故事所需，防范围蔓延）**：
  - 所属上下文模块包路径、接口契约、聚合/领域服务要点、本故事引用的业务规则与示例数据、平台能力契约/替身、UI 精确中英文文案与原型差异
  - 醒目标出本故事「范围外」条目
- **Layer 3 · 现场代码地图 + 精确原文档路标**：
  - 仓库当前已落地的相关代码路径、可复用的拦截器/注解/仓储/测试基类/插件槽位（如无前置代码须明写）
  - 精确路标列表（注明完整技术方案、PRD、原型对应章节位置，提示 `implement` 遇到切片未覆盖的边界细节时按路标直查原文档，严禁盲猜）

### 3. `$ARTIFACTS_DIR/seams.md`
- 按 `codebase-design` 的**深模块与接缝（Seam）**原则，列出本故事的公开测试接缝（每条写清：测什么、不测什么、替换哪个南向替身）。若关联 Issue 评论中已拍板接缝，直接采用。
- **严禁诱导同义反复替身测试**：禁止建议在测试文件内硬编码假组件来替代真实可挂载的 Opik 宿主页面或后续波次尚未交付的页面（涉及 Opik 宿主共存或路由分流时，要求统一复用 `apps/opik-frontend/src/plugins/enterprise/testing/openInBrowser.tsx`，禁止新建第二套 Router/Axios 夹具或「挂载即抛错」的假路由；外层守卫 `WorkspacePreloader` 按路径判别时必须读 `state.resolvedLocation ?? state.location`；涉及跨波次页面时仅测本故事公开契约）。

## 校验与写入结果 JSON

- 若 Gherkin 存在无法验证的致命矛盾，或仓库缺少必须的前置代码骨架，设 `ok: false` 并在 `question` 中用中文写明原因。
- 正常可进入 TDD 时，设 `ok: true`，`question` 为空串。
- **必须**将合法 JSON 写入 `$ARTIFACTS_DIR/context.json`（字段：`ok` boolean、`criteria_count` integer、`seams_summary` 3–6 行精炼摘要字符串、`question` 字符串），完成后简短确认即可。
