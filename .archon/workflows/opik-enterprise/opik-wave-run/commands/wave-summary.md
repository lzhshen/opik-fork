# 波次交付汇总

汇总本波次所有子工作流的执行结果，写入 `$ARTIFACTS_DIR/wave-summary.md`（**禁止修改仓库内任何文件**）。

## 输入材料

- 波次计划（`$ARTIFACTS_DIR/wave-plan.json`）：
  $plan-wave.output
- 并行派发结果（为空表示本次走了串行链首或波次已全部合入）：
  $dispatch-parallel.output
- 串行链首派发结果（为空表示本次走了并行或波次已全部合入）：
  $dispatch-serial-head.output
- 里程碑架构体检报告：检查 `$ARTIFACTS_DIR/arch-survey.md` 是否存在，存在则直接读取其内容（不依赖上游节点输出变量，确保即使可选体检失败也不影响汇总）。

## 汇总要求

在 `$ARTIFACTS_DIR/wave-summary.md` 中输出：
1. **波次概览**：Wave 编号、模式（并行 / 串行链首 / 已全部合入仅体检）、本波次演示目标（`demo_goal`）、已跳过的已完成故事（`done_stories`）与在审 PR 故事（`in_review_stories`）。
2. **故事交付清单表**：`| 故事 | 状态（clean / 需人工验收 / 失败） | PR 链接 | 备注 |`（注意区分 `clean: true` 与 `needs_human_verify: true`，以及 `archon_failed: true` 的失败子项）。
3. **里程碑架构体检摘要**（如 `$ARTIFACTS_DIR/arch-survey.md` 存在）：列出候选项数量、Top Recommendation 与报告路径；若未运行，注明「本波次尚未全部合入主线或非里程碑波次，合入全部故事后重跑本波次可自动触发体检」。
4. **建议下一步**：
   - 提醒在 PR 合入主线后更新 `enterprise/delivery-status.yaml` 对应故事为 `done` 并推送到远端；
   - 结合 `ready_frontier` 列出当前解锁的下一批可开工故事或下一个波次命令；
   - 若存在失败子故事，写出对应的 `archon workflow resume <run-id>` 或重跑命令。

返回 JSON：`wave`（integer）、`completed_count`（成功交付的子故事数）、`failed_count`（失败子故事数）、`summary`（一句中文总结）。
