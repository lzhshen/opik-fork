# TDD 纵向切片实现（或按反馈修复）

你处于无人值守的执行节点，**不要向人提问**。开始写代码前先读：

- `$ARTIFACTS_DIR/story.md`（故事原文与架构路标）
- `$ARTIFACTS_DIR/brief.md`（三层洋葱上下文包：Layer 1 全局宪章 / Layer 2 局部精准切片 / Layer 3 现场代码地图与原文档路标）
- `$ARTIFACTS_DIR/contract.md`（带编号的 Gherkin 验收契约）
- `$ARTIFACTS_DIR/seams.md`（已确认的测试接缝，含人工补充）
- `$ARTIFACTS_DIR/feedback.md`（若存在，说明这是修复轮，必须逐条解决）
- `.archon/policy/coding-standards.md`
- 若当前分支相对基线已有本故事实现提交（如接管已有 worktree 续跑）：先检查现有提交（`git log`）与已有测试日志，只补齐缺失项或按 `feedback.md` 修复，**不要推倒重做已通过的实现**。

严守 Layer 1 全局架构边界与 Layer 2 范围外红线（绝不顺手实现其他故事的功能）。遇到 `brief.md` 未覆盖的细微边界时，按 Layer 3 的原文档路标直接查阅一手文档（`opik-enterprise-design.md`、`rules.md`、`auth-rbac-prototype.html`），**严禁凭空猜测**。

如果环境中可用 `tdd` 或 `codebase-design` 技能，可参考调用；无论是否调用，都必须严格执行以下纪律。

## 首轮：严格纵向切片 TDD

1. **只在 `$ARTIFACTS_DIR/seams.md` 确认的公开接缝处写测试**，禁止测私有方法、禁止 mock 内部协作者（仅替换南向端口如身份源/目录替身）、禁止同义反复断言。
2. **一次一个切片（严禁水平切片）**：
   - 每次只从 `$ARTIFACTS_DIR/contract.md` 取 **1 条** AC（`Scenario Outline` 用参数化测试）。
   - **Red**：先写该条 AC 的失败测试并运行，亲眼看到它因「功能未实现」而变红；立即把测试名与失败关键行追加写入 `$ARTIFACTS_DIR/tdd-log.md`。
   - **Green**：写刚好让该测试变绿的最小实现（遵循深模块原则与技术方案 §3.1.3 目录约定），运行变绿后在 `$ARTIFACTS_DIR/tdd-log.md` 追加变绿记录。
   - **Commit**：一个切片（或一组紧密关联的 AC）一个干净的提交，提交信息带上故事编号（如 `[EN-01] ...` 或 `[US-WS-01] ...`），绝不把全部改动压成一个巨型提交。
   - **不要在红绿循环里提前过度重构**，结构打磨留给评审阶段。
3. **硬红线自查**：
   - 绝不修改 Opik 开源核心代码（改动仅在 `enterprise/` 与自建前端插件目录）。
   - 涉及权限的 AC 必须同时写「有权限放行」与「无权限直接调接口返回 401/403 且数据零变化」的测试。
   - 严格遵守 4 条 ArchUnit 依赖规则；新增前端界面文案同时提供中英文词条。

## 修复轮（`$ARTIFACTS_DIR/feedback.md` 存在时）

- 逐条处理 `feedback.md` 中的门禁失败、双轴评审阻塞项与验收失败，**不要重做已通过的部分**。
- 门禁/回归失败与验收失败必须修复，不可拒绝；若某条评审意见你确有充分证据认为误报，可将其理由与代码证据写入 `$ARTIFACTS_DIR/declined.md` 交由下一轮评审复核。
- 每修完一项就跑对应测试验证并提交。

## 收尾

1. 在 `$ARTIFACTS_DIR/tdd-log.md` 末尾附一张 **Seams 对账表**（逐条核对 `$ARTIFACTS_DIR/seams.md` 的每个 Seam → 对应测试类名与方法名），防止遗漏接缝触发无谓返工。
2. 测试纪律提醒：
   - `MySqlTestcontainer` 是 **Spring Context 级**隔离（同上下文内共享 schema），凡写入数据库的 `@SpringBootTest` 须在 `@BeforeEach` 清理或使用互不冲突的数据避免用例间污染。
   - 前端涉及宿主单例（`@/api/api`、`usePluginsStore`、i18n）的测试**禁止使用 `vi.resetModules()`**，应使用静态导入 + `api.defaults.adapter` + 显式清理状态；前端自建插件格式化/lint 自检直接运行 `bash .archon/workflows/opik-enterprise/.shared/scripts/lint_enterprise_frontend.sh`（支持 `--fix`）。
3. 运行本次改动相关的单测/类型检查（全量门禁与开源边界校验由下一个 `verify-gates` 节点负责）。确保工作区干净（所有变更已 commit；自建前端插件文件须用 `git add -f` 暂存）。
返回 JSON：`done`（boolean）与简洁中文 `summary`。
