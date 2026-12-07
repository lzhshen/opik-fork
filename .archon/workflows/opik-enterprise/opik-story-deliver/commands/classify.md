# 门禁失败归因

`verify-gates` 节点返回了 `red`，结果如下：

$verify-gates.output

请阅读失败项对应的日志文件，判断根本原因，**禁止修改仓库内任何文件**（仅允许将基线遗留问题追加写入 `$ARTIFACTS_DIR/notes.md`）。

将原因归为三类之一：
- `change`：本次故事的改动直接导致的失败（包括违反「不改开源代码」红线、ArchUnit 违规、单测/编译/lint 失败）。
- `inherited`：基线分支（优先 `origin/$BASE_BRANCH`，不存在再看 `$BASE_BRANCH`，对应 `$ARTIFACTS_DIR/merge-base`）本身已存在的历史失败，与本次改动无关（需提供明确证据；把发现追加写入 `$ARTIFACTS_DIR/notes.md`）。
- `environment`：外部运行环境故障（如 Docker/MySQL 未启动、依赖下载断网、工具缺失），重试改代码无法解决，需暂停交人处理。

**必须**将合法 JSON 写入 `$ARTIFACTS_DIR/classify.json`（字段：`cause` 取 `"change" | "inherited" | "environment"`、`summary` 简明中文摘要，包含具体失败命令、错误摘要与定位线索），完成后简短确认即可。
