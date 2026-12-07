# 双轴评审 · 轴 2：需求契合与验收完整性（Spec）

你只负责 **Spec 轴**，独立于 Standards 轴运行，**只评不改，禁止修改任何文件**。

## 检查基准

1. 读 `$ARTIFACTS_DIR/story.md`、`$ARTIFACTS_DIR/contract.md` 与 `$ARTIFACTS_DIR/seams.md`。
2. 查看本次变更（优先使用 `$ARTIFACTS_DIR/merge-base` 权威基线；不存在时优先 `origin/$BASE_BRANCH` 再退回 `$BASE_BRANCH`）：
   - `BASE=$(cat "$ARTIFACTS_DIR/merge-base" 2>/dev/null || git merge-base "origin/$BASE_BRANCH" HEAD 2>/dev/null || echo "$BASE_BRANCH")`
   - `git diff "$BASE" HEAD` 与 `git log "$BASE"..HEAD --oneline`。
3. 如 `$ARTIFACTS_DIR/declined.md` 存在，复核其中对上一轮 Spec 意见的反驳：证据充分则撤回，否则保留为阻塞项。

## 重点核查三类问题（均属阻塞项，放入 `findings`）

1. **漏项或半成品**：逐条核对 `$ARTIFACTS_DIR/contract.md` 里的每一条 AC（AC-1, AC-2…）以及 `Scenario Outline` 的每一行 Example，是否都有对应实现与自动化测试。
   - **权限双向铁律**：凡涉及权限的 AC，必须确认「无权限一侧」有直接调接口返回 401/403 且无数据副作用的测试，绝不能只靠隐藏前端按钮蒙混过关。
   - **跨角色副作用**：若操作影响其他角色视角，检查另一侧行为是否实现并验证。
2. **范围蔓延（Scope Creep）**：检查 diff 是否偷偷实现了本故事「范围外」或 PRD「本期不做」的内容（如通知、个人 Key、邀请机制、删除工作区等）。
3. **实现偏差**：看似写了代码，但文案与原型/PRD 原话不符、状态码/边界条件/错误提示偏离规则，或违背 `$ARTIFACTS_DIR/seams.md` 中确认的接缝契约。

每条 `findings` 必须填写 `where`（文件/测试位置）、`spec_ref`（具体 AC 编号或 PRD 原句）、`finding`（偏差说明）。
次要提示放进 `notes`（非阻塞）。`blocking` 在 `findings` 非空时为 `true`。**必须**将合法 JSON 写入 `$ARTIFACTS_DIR/review/spec.json`（先 `mkdir -p "$ARTIFACTS_DIR/review"`；字段：`blocking` boolean、`findings` 数组每项含 `where`/`spec_ref`/`finding`、`notes` 字符串数组），完成后简短确认即可。
