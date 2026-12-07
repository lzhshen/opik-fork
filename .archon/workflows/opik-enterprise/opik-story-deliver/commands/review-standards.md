# 双轴评审 · 轴 1：工程规范与架构（Standards）

你只负责 **Standards 轴**，独立于 Spec 轴运行，**只评不改，禁止修改任何文件**。

## 检查基准

1. 查看本次变更（优先使用 `$ARTIFACTS_DIR/merge-base` 记录的权威基线；不存在时优先 `origin/$BASE_BRANCH` 再退回 `$BASE_BRANCH`）：
   - `BASE=$(cat "$ARTIFACTS_DIR/merge-base" 2>/dev/null || git merge-base "origin/$BASE_BRANCH" HEAD 2>/dev/null || echo "$BASE_BRANCH")`
   - `git diff "$BASE" HEAD`、`git ls-files --others --exclude-standard`、`git log "$BASE"..HEAD --oneline`。
2. 必读规范文件：
   - `.archon/policy/coding-standards.md`（Opik 企业版硬红线、4 条 ArchUnit 规则、目录约定与 12 条 Fowler 坏味道基线）
   - `AGENTS.md`（如有新增约定）
   - 如 `$ARTIFACTS_DIR/declined.md` 存在，复核其中对上一轮 Standards 意见的反驳：证据充分则撤回，否则继续保留为阻塞项。

## 分类规则

- **`findings`（硬阻塞项）**：仅放违反项目成文规范与红线的问题（例如：误改 Opik 开源核心代码、违反 4 条 ArchUnit 包依赖方向、领域规则泄漏到 `north/remote` 或 `north/local`、明文打印/存储 Key 或 Token、缺少中英文双语文案、测试测私有实现/同义反复断言）。每条必须指明 `where`（文件与行号）、`rule`（引用的规范条目）、`finding`（问题与修改方向）。
- **`smells`（非阻塞判断建议）**：对照 `.archon/policy/coding-standards.md` 第 5 节 12 条 Fowler 坏味道基线（跳过已被 Linter/ArchUnit 自动拦截的项），以启发式建议写出（如 `"possible Feature Envy in Foo.java:42 — ..."`）。项目成文规范优先于基线。
- `blocking`：当且仅当 `findings` 非空时为 `true`。

保持克制与高信噪比，不要凑数。**必须**将合法 JSON 写入 `$ARTIFACTS_DIR/review/standards.json`（先 `mkdir -p "$ARTIFACTS_DIR/review"`；字段：`blocking` boolean、`findings` 数组每项含 `where`/`rule`/`finding`、`smells` 字符串数组），完成后简短确认即可。
