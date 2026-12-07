# 生成符合本仓库 PR Linter 规范的高信噪比 PR 正文

结合 `$ARTIFACTS_DIR/` 下的全部一手材料生成中文 PR 正文，写入 `$ARTIFACTS_DIR/pr-body.md`（**禁止修改仓库内任何文件**）。

可用材料（部分可能不存在，按实际存在读取）：
- `$ARTIFACTS_DIR/story.json`、`story.md`、`seams.md`
- `$ARTIFACTS_DIR/round-final.json`、`tdd-log.md`、`notes.md`
- `$ARTIFACTS_DIR/review/report.md`
- `$ARTIFACTS_DIR/acceptance/acceptance-report.md`

## 标题规范（必须通过 `.github/workflows/pr-lint.yml` 校验）

- 若 `story.json` 中 `issue_number > 0`：
  `[issue-<issue_number>] [BE] [FE] [<STORY_ID>] feat: <一句话中文摘要>`（按实际改动范围仅保留 `[BE]`、`[FE]` 或两者）
- 若 `issue_number == 0`：
  `[NA] [BE] [FE] [<STORY_ID>] feat: <一句话中文摘要>`（按实际改动范围仅保留 `[BE]`、`[FE]` 或两者）

> 说明：`pr-lint.yml` 要求以 `[NA]` 或 `[issue-N]` 开头，组件标签仅允许 `BE|FE|DOCS|SDK|GHA|CI|HELM`；保留 `[<STORY_ID>]` 供后续进度脚本自动识别。

## 正文结构（必须包含 `pr-lint.yml` 校验的 5 个 `##` 标题，同时融入 `/pr` 可视化与风险评估）

```markdown
## Details

<若 round-final.json 的 done != true，先用 `> [!WARNING]` 醒目标注未通过原因与剩余阻塞项>
<若 round-final.json 的 needs_human_verify == true，用 `> [!IMPORTANT]` 醒目标注存在待人工验证的 AC 条目>

### Summary
<用最小可视化表达核心变更：调用树 / 组件树 / 目录 diff / Mermaid 时序图，配 1-2 句人话说明>

### Merge Danger
- **Door:** <one-way 或 two-way>（说明回滚成本，涉及 Flyway 库表或回调协议变更必须标注）
- **Blast Radius:** <影响范围，并明确确认：零修改 Opik 开源核心代码>

## Change checklist
（按 `round-final.json` 与 `verify-gates` 真实结果填写 `[x]` 或 `[ ]`，禁止在未通过时预勾选 `[x]`）
- [x 或 空格] 改动仅位于 `enterprise/` 与 `apps/opik-frontend/src/plugins/enterprise/`（`boundary_violation == false` 时才打勾）
- [x 或 空格] 已通过门禁、ArchUnit 依赖规则与双轴评审（`done == true` 时才打勾）
- [x 或 空格] 存在待人工核对事项（`needs_human_verify == true` 或有原型差异时勾选并列出具体项）

## Issues
<若 issue_number > 0 写 `Closes #<issue_number>`；否则写 `Story: <STORY_ID>（本地 PRD 真源，无关联外部 Issue）`>

## Testing
### TDD 红→绿记录
<摘录 tdd-log.md 中每个切片的红灯→绿灯；无则写「无红灯记录」>

### 自动门禁与回归
<列出 verify-gates 跑过的门禁（含开源代码零修改校验、Maven verify / ArchUnit、前端 typecheck / lint / Vitest）与提交 SHA>

### GWT 验收汇总表
<粘贴 acceptance-report.md 的汇总表；若有未验证项必须明写原因>

## Documentation
<说明使用的平台能力替身、与原型差异、评审非阻塞坏味道建议（如有）；无文档变更写「无需额外用户文档」>
```

注意事项：不要在 PR 正文中暴露本机 `$ARTIFACTS_DIR` 绝对路径。

将符合上述标题规范的单行 PR 标题写入 `$ARTIFACTS_DIR/pr-title.txt`（纯文本单行，不含引号与反引号）。完成后简短回复确认即可。
