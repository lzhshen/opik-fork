# Opik 企业版 Archon 工作流包（`opik-enterprise`）

面向 [Opik 企业版 PRD](../../../enterprise/prd/README.md)（43 个用户故事 / 16 个波次）与 [DDD 技术方案](../../../enterprise/design/opik-enterprise-design.md) 定制的 Archon 工作流包。

每个节点在独立会话中运行，仅通过 `$ARTIFACTS_DIR` 的精炼文件与结构化 JSON 交接，彻底避免长对话上下文爆炸。脚本内聚在包内 `.shared/scripts/`，经 `$PACK_DIR` 引用，确保在新切出的独立 worktree 里也能稳定执行。

## 使用前置要求

1. **首次运行前先将本批基建合入基线分支并推送到远端**（`.archon/`、`enterprise/delivery-status.yaml`、`enterprise/GLOSSARY.md`、`enterprise/adr/`、`enterprise/.gitignore`）：Archon worktree 一律从 `origin/<baseBranch>` 切出，账本进度也以 `origin/<baseBranch>` 为准。
2. **合入后维护进度账本**：故事 PR 合入主线后，在主线将 `enterprise/delivery-status.yaml` 中对应故事改为 `status: done` 并推送远端（故事分支禁止修改该文件）。

## 工作流一览

| 工作流 | 用途 | 输入契约 |
|---|---|---|
| `opik-story-deliver` | 单故事端到端 TDD 交付（0 Token 准入门禁 → 三层洋葱切片 → 可选 Seams 门禁 → 最多 3 轮 TDD / 硬红线与单测门禁 / 跨家族双轴评审 / GWT 验收 → 合规 Draft PR → 环境复盘） | `story`（如 `EN-01`）+ 可选 `issue`（仅采信维护者评论）+ `confirm_seams`（默认 `"false"`）+ `open_pr`（默认 `"true"`） |
| `opik-wave-run` | 按 `delivery.md` 波次编排（0 Token 波次前置与优先级闭环门禁 → 自动跳过已完成和在审 PR 故事 → 并行 `fan_out` 最多 3 路独立 worktree / 串行链暂停提醒 → 里程碑波次全部合入后自动架构体检） | `wave`（`1`–`16`）+ `confirm_seams` + `open_pr` + `run_arch_survey`（默认 `"auto"`） |

## 常用命令

```bash
# 1. 交付单个故事（底座故事建议打开 confirm_seams=true，先确认接缝再写代码）
archon workflow run opik-story-deliver --input story=EN-01 --input confirm_seams=true

# 2. 常规故事全自动交付（PRD 为唯一真源）
archon workflow run opik-story-deliver "US-WS-01"

# 3. 混合模式：PRD Story ID + 可选轻量 GitHub Issue 指针（仅采信维护者评论，PR 附 Closes #12）
archon workflow run opik-story-deliver --input story=US-WS-01 --input issue=12

# 4. 仅本地提交、不开 PR
archon workflow run opik-story-deliver --input story=EN-01 --input open_pr=false

# 5. 按波次并发推进（自动跳过已完成与在审 PR 故事）
archon workflow run opik-wave-run --input wave=5

# 6. 里程碑波次（W8/W10/W15/W16）全部合入主线后，再跑一次自动触发深模块架构体检
archon workflow run opik-wave-run --input wave=10

# 7. 响应暂停门禁 / 恢复异常中断的运行
archon workflow attention
archon workflow respond <run-id> proceed "接缝补充说明..."
archon workflow resume <run-id>

# 8. 干跑验证工作流编排路径（零 AI 费用；注：干跑校验单轮控制流，不模拟多轮 until_bash 迭代）
archon workflow test opik-enterprise
```

## Provider、模型与思考程度（默认绑定）

在 [`.archon/config.yaml`](../../config.yaml) 中配置了 4 个角色别名，节点通过 `['@alias', '<tier>']` 绑定（未装本地 `agy` provider 插件的机器会自动回退到对应 tier）：

| 角色别名 | 默认 Provider / 模型 | 思考程度 (`effort`) | 负责节点 |
|---|---|---|---|
| `@coder` | `claude` / `claude-opus-5-5` | `medium` | `implement`（核心 TDD 编码与修复） |
| `@reviewer` | `agy` / `gemini-4-neon-high` | `high` | `review-standards`、`review-spec`、`arch-survey`（跨家族严审与架构体检） |
| `@analyst` | `agy` / `gemini-4-neon-medium` | `medium` | `assemble-context`、`acceptance`、`retro` |
| `@fast` | `agy` / `gemini-4-neon-low` | `low` | `classify`、`pr-body`、`wave-summary` |

如需单次覆盖，传 `--model @reviewer=agy/gemini-4-neon-xhigh` 或 `--config .archon/config.<name>.yaml` 即可。

## 配套文件

- 项目配置：[`.archon/config.yaml`](../../config.yaml)
- 评审规范：[`.archon/policy/coding-standards.md`](../../policy/coding-standards.md)
- 进度账本：[`enterprise/delivery-status.yaml`](../../../enterprise/delivery-status.yaml)
- 领域术语与 ADR：[`enterprise/GLOSSARY.md`](../../../enterprise/GLOSSARY.md)、[`enterprise/adr/`](../../../enterprise/adr/)
- 确定性脚本：`.shared/scripts/load_story.py`、`.shared/scripts/plan_wave.py`、`.shared/scripts/verify_gates.sh`
