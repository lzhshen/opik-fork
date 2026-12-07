# 逐条 GWT 验收与证据留存

你处于无人值守的验收节点，**只验证，不改代码，不提交**。

## 输入

- 读 `$ARTIFACTS_DIR/contract.md`（逐条带编号的 Given/When/Then 验收标准）
- 读 `$ARTIFACTS_DIR/tdd-log.md`（若存在）
- 检查本次变更范围（优先使用 `$ARTIFACTS_DIR/merge-base`；不存在时优先 `origin/$BASE_BRANCH` 再退回 `$BASE_BRANCH`）：
  `BASE=$(cat "$ARTIFACTS_DIR/merge-base" 2>/dev/null || git merge-base "origin/$BASE_BRANCH" HEAD 2>/dev/null || echo "$BASE_BRANCH"); git diff --name-only "$BASE" HEAD`

## 验收规则

1. **判断是否涉及前端界面（`ui_touched`）**：
   - 改动影响了 `apps/opik-frontend/src/plugins/` 或用户可见界面时，`ui_touched` 为 `true`。否则为 `false`。
2. **接口 / 单元测试类 AC**：
   - 核对每条 AC 在代码中有对应的自动化测试（`Scenario Outline` 为参数化测试）。若最新一轮 `$ARTIFACTS_DIR/regression/round-N/` 门禁已对当前完全相同的 `HEAD` 运行全绿（包含 `1-backend-maven-verify.log`、`3-frontend-typecheck.log` 与 verbose `5-frontend-vitest.log`），可直接核对门禁日志与测试源码并引用精确测试类名/方法名，无需重复跑全量 `mvn verify` 与 `typecheck`；否则实际运行并记录结果。没有对应测试或运行失败即为 `failed`。
3. **浏览器 / 端到端类 AC**：
   - 若 `ui_touched` 为 `true` 且本地环境可启动应用/前端开发服务（或存在 Playwright 测试），按 Given/When/Then 实际验证并把截图或测试输出保存到 `$ARTIFACTS_DIR/acceptance/`。启动任何本地服务时必须绑定**随机空闲端口**，避免多 worktree 并行抢端口。同一提交下全栈 E2E 仅需执行一次并留存一份日志即可，无需重复拉起容器栈。
   - 若本地依赖服务（如 Docker/Opik 全套栈）当前不可用导致无法启动浏览器，**绝不能谎报通过**，必须如实记为 `unverified` 并写清原因（下游流水线会将 `unverified > 0` 标为 `needs_human_verify: true` 而非 `clean: true`）；只有在明确观测到 Then 不成立或缺少必要测试覆盖时记为 `failed`。
   - **条目数必须严格一致**：`passed + unverified + failed.length` 必须等于 `$ARTIFACTS_DIR/contract.md` 的总 AC 条数，否则流水线会打回。
   - 关闭自己临时启动的所有进程。

## 输出

把完整逐条验收报告写入 `$ARTIFACTS_DIR/acceptance/acceptance-report.md`（每轮覆盖），包含汇总表：`| AC 编号 | 场景 | 验证方式 | 结论 | 证据/原因 |`。

**必须**同时将合法 JSON 写入 `$ARTIFACTS_DIR/acceptance/result.json`（字段：`ui_touched` boolean、`passed` integer、`unverified` integer、`failed` 数组每项含 `id` 和 `reason`、`summary` 字符串），完成后简短确认即可。
