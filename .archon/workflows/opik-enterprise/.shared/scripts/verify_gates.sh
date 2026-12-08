#!/usr/bin/env bash
# Deterministic verification gate for Opik Enterprise stories.
# Always exits 0 and emits compact JSON so loop_group can route failures cleanly.
# Hard guarantees:
#   - Fail-closed merge-base resolution (never falls back to HEAD-only diff)
#   - Writes resolved merge-base to $ARTIFACTS_DIR/merge-base for downstream review/acceptance nodes
#   - Checks BOTH committed (merge-base..HEAD) AND working-tree/untracked changes with --no-renames
#   - Fails if working tree has uncommitted changes (ensures HEAD == reviewed/tested state)
#   - Emits boundary_ok so open-source violations can NEVER be waived or pushed
#   - Never silently skips frontend checks when node_modules is absent

set -uo pipefail

BASE="${BASE_BRANCH:-main}"
ARTIFACTS="${ARTIFACTS_DIR:-/tmp}"

mkdir -p "$ARTIFACTS"
count_file="$ARTIFACTS/round-count"
n=$(( $(cat "$count_file" 2>/dev/null || echo 0) + 1 ))
printf '%s' "$n" > "$count_file"
dir="$ARTIFACTS/regression/round-$n"
mkdir -p "$dir"
# Clear stale per-round agent JSON & acceptance artifacts so later rounds never mix old results/screenshots.
rm -f "$ARTIFACTS/classify.json" "$ARTIFACTS/review/standards.json" "$ARTIFACTS/review/spec.json" "$ARTIFACTS/acceptance/result.json" "$ARTIFACTS/acceptance/browser-verify-log.json" "$ARTIFACTS/acceptance/"*.png

failed='[]'
total=0
boundary_ok=true

record_fail() {
  local name="$1"
  local log="$2"
  failed=$(jq -c --arg name "$name" --arg log "$log" '. + [{name: $name, log: $log}]' <<< "$failed")
}

# ---------------------------------------------------------------------------
# Gate 1: Open-source immutability boundary (HARD RULE, fail-closed)
# Allowed story-branch paths ONLY:
#   - enterprise/* (EXCEPT enterprise/delivery-status.yaml)
#   - apps/opik-frontend/src/plugins/enterprise/*
# ---------------------------------------------------------------------------
total=$((total + 1))
boundary_log="$dir/0-open-source-boundary.log"

merge_base=""
if git rev-parse --verify --quiet "origin/$BASE" >/dev/null 2>&1; then
  merge_base=$(git merge-base "origin/$BASE" HEAD 2>/dev/null || true)
elif git rev-parse --verify --quiet "$BASE" >/dev/null 2>&1; then
  merge_base=$(git merge-base "$BASE" HEAD 2>/dev/null || true)
fi

changed_files=""
if [ -z "$merge_base" ]; then
  boundary_ok=false
  echo "BOUNDARY CHECK FAILED: 无法解析基线分支 (${BASE} / origin/${BASE}) 的 merge-base，拒绝放行。" > "$boundary_log"
  record_fail "open-source-boundary" "$boundary_log"
else
  printf '%s\n' "$merge_base" > "$ARTIFACTS/merge-base"
  changed_files=$(
    {
      # Union of committed diff (merge-base..HEAD) + working-tree diff + untracked files, without rename detection
      git diff --no-renames --name-only "$merge_base" HEAD 2>/dev/null || true
      git diff --no-renames --name-only "$merge_base" 2>/dev/null || true
      git ls-files --others --exclude-standard 2>/dev/null || true
    } | sed '/^$/d' | sort -u
  )

  violations=()
  while IFS= read -r f; do
    [ -z "$f" ] && continue
    case "$f" in
      enterprise/delivery-status.yaml)
        violations+=("${f}（进度账本仅合入主线后更新，故事分支禁止修改）")
        ;;
      enterprise/*|apps/opik-frontend/src/plugins/enterprise/*)
        ;;
      *)
        violations+=("$f")
        ;;
    esac
  done <<< "$changed_files"

  if [ "${#violations[@]}" -gt 0 ]; then
    boundary_ok=false
    {
      echo "BOUNDARY VIOLATION: 以下改动越出了自建允许范围（严禁修改 Opik 开源核心代码、.archon/、AGENTS.md 或进度账本）："
      printf '  - %s\n' "${violations[@]}"
    } > "$boundary_log"
    record_fail "open-source-boundary" "$boundary_log"
  else
    echo "OK: 所有改动均在自建允许目录内（基准 ${merge_base}）。" > "$boundary_log"
  fi
fi

# ---------------------------------------------------------------------------
# Gate 1b: Clean working tree check (committed HEAD must match tested state)
# ---------------------------------------------------------------------------
total=$((total + 1))
dirty_log="$dir/0b-working-tree-clean.log"
dirty_status=$(git status --porcelain 2>/dev/null || true)
if [ -n "$dirty_status" ]; then
  {
    echo "DIRTY WORKING TREE: implement 节点结束前必须提交全部改动，避免测试态与推送的 HEAD 不一致："
    printf '%s\n' "$dirty_status"
  } > "$dirty_log"
  record_fail "working-tree-dirty" "$dirty_log"
else
  echo "OK: 工作区干净，HEAD 与测试态一致。" > "$dirty_log"
fi

# ---------------------------------------------------------------------------
# Fast-path cache: if previous round was green with boundary_ok=true on the
# exact same clean (merge_base, HEAD), reuse its result without rerunning
# Maven/FE checks (saves ~1.5m on transient review/API retries).
# ---------------------------------------------------------------------------
current_head=$(git rev-parse HEAD 2>/dev/null || echo 'HEAD')
last_green="$ARTIFACTS/regression/last-green.json"
if [ "$boundary_ok" = true ] && [ -z "$dirty_status" ] && [ -f "$last_green" ]; then
  cached_head=$(jq -r '.head // ""' "$last_green" 2>/dev/null || true)
  cached_base=$(jq -r '.merge_base // ""' "$last_green" 2>/dev/null || true)
  cached_status=$(jq -r '.status // ""' "$last_green" 2>/dev/null || true)
  cached_boundary=$(jq -r '.boundary_ok // false' "$last_green" 2>/dev/null || true)
  if [ "$cached_status" = "green" ] && [ "$cached_boundary" = "true" ] && [ "$cached_head" = "$current_head" ] && [ "$cached_base" = "$merge_base" ]; then
    cached_dir=$(jq -r '.dir // ""' "$last_green" 2>/dev/null || true)
    cached_total=$(jq -r '.total // 0' "$last_green" 2>/dev/null || echo 0)
    echo "OK: HEAD ($current_head) 与基线 ($merge_base) 同上次绿灯完全一致且工作区干净，直接复用上次门禁结果 ($cached_dir)。" > "$dir/0d-cache-hit.log"
    jq -cn \
      --arg status "green" \
      --argjson boundary_ok true \
      --argjson total "$cached_total" \
      --argjson failed '[]' \
      --arg head "$current_head" \
      --arg dir "${cached_dir:-$dir}" \
      '{status: $status, boundary_ok: $boundary_ok, total: $total, failed: $failed, head: $head, dir: $dir}'
    exit 0
  fi
fi

# ---------------------------------------------------------------------------
# Gate 1c: Flyway timestamp naming & out-of-order check (parallel wave safety)
# ---------------------------------------------------------------------------
migration_dir="enterprise/management-service/src/main/resources/db/migration"
if [ -d "$migration_dir" ]; then
  total=$((total + 1))
  flyway_log="$dir/0c-flyway-conventions.log"
  flyway_errors=()
  while IFS= read -r sql_file; do
    [ -z "$sql_file" ] && continue
    base_sql=$(basename "$sql_file")
    if ! printf '%s' "$base_sql" | grep -Eq '^V[0-9]{14}__[A-Z0-9-]+_.+\.sql$'; then
      flyway_errors+=("非法 Flyway 脚本名（必须为 VYYYYMMDDHHMMSS__<STORY_ID>_<desc>.sql）：$sql_file")
    fi
  done < <(find "$migration_dir" -maxdepth 1 -type f -name '*.sql' | sort)
  app_yml="enterprise/management-service/src/main/resources/application.yml"
  if [ -f "$app_yml" ] && ! grep -Eq 'out-of-order:\s*true' "$app_yml"; then
    flyway_errors+=("application.yml 缺少 spring.flyway.out-of-order: true")
  fi
  if [ "${#flyway_errors[@]}" -gt 0 ]; then
    printf '%s\n' "${flyway_errors[@]}" > "$flyway_log"
    record_fail "flyway-conventions" "$flyway_log"
  else
    echo "OK: Flyway 迁移脚本命名与 out-of-order 配置合规。" > "$flyway_log"
  fi
fi

# ---------------------------------------------------------------------------
# Gate 2: Enterprise backend Maven verify (JUnit 5 *Test + *IT + ArchUnit)
# Runs only when backend or deploy files changed; pins JDK 17 (if installed) & TZ=UTC.
# ---------------------------------------------------------------------------
backend_pom="enterprise/management-service/pom.xml"
be_changed=$(printf '%s\n' "$changed_files" | grep -E '^(enterprise/management-service/|enterprise/deploy/)' || true)
if [ -f "$backend_pom" ] && [ -n "$be_changed" ]; then
  total=$((total + 1))
  be_log="$dir/1-backend-maven-verify.log"
  jdk17_home=""
  if [ -d "/opt/homebrew/opt/openjdk@17" ]; then
    jdk17_home="/opt/homebrew/opt/openjdk@17"
  elif [ -d "/usr/local/opt/openjdk@17" ]; then
    jdk17_home="/usr/local/opt/openjdk@17"
  elif command -v /usr/libexec/java_home >/dev/null 2>&1; then
    jdk17_home=$(/usr/libexec/java_home -v 17 2>/dev/null || true)
  fi
  if [ -n "$jdk17_home" ]; then
    if ! (cd enterprise/management-service && JAVA_HOME="$jdk17_home" TZ=UTC mvn -B verify) > "$be_log" 2>&1; then
      record_fail "maven-verify:enterprise/management-service" "$be_log"
    fi
  else
    if ! (cd enterprise/management-service && TZ=UTC mvn -B verify) > "$be_log" 2>&1; then
      record_fail "maven-verify:enterprise/management-service" "$be_log"
    fi
  fi
fi

# ---------------------------------------------------------------------------
# Gate 3: Enterprise frontend plugin checks (never silently skipped!)
# ---------------------------------------------------------------------------
fe_changed=$(printf '%s\n' "$changed_files" | grep '^apps/opik-frontend/src/plugins/enterprise/' || true)
if [ -n "$fe_changed" ]; then
  fe_deps_ready=true
  if [ ! -d "apps/opik-frontend/node_modules" ]; then
    total=$((total + 1))
    deps_log="$dir/2-frontend-npm-ci.log"
    if ! (cd apps/opik-frontend && npm ci) > "$deps_log" 2>&1; then
      fe_deps_ready=false
      record_fail "frontend-deps-missing" "$deps_log"
    fi
  fi

  if [ "$fe_deps_ready" = true ]; then
    total=$((total + 1))
    fe_tc_log="$dir/3-frontend-typecheck.log"
    if ! (cd apps/opik-frontend && npm run typecheck) > "$fe_tc_log" 2>&1; then
      record_fail "frontend-typecheck" "$fe_tc_log"
    fi

    total=$((total + 1))
    fe_lint_log="$dir/4-frontend-lint.log"
    SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
    if ! bash "$SCRIPT_DIR/lint_enterprise_frontend.sh" > "$fe_lint_log" 2>&1; then
      record_fail "frontend-lint" "$fe_lint_log"
    fi

    total=$((total + 1))
    fe_test_log="$dir/5-frontend-vitest.log"
    if ! (cd apps/opik-frontend && npx vitest run src/plugins/enterprise/) > "$fe_test_log" 2>&1; then
      record_fail "frontend-vitest" "$fe_test_log"
    fi
  fi
fi

if [ "$failed" = '[]' ]; then
  status="green"
else
  status="red"
fi

result_json=$(jq -cn \
  --arg status "$status" \
  --argjson boundary_ok "$boundary_ok" \
  --argjson total "$total" \
  --argjson failed "$failed" \
  --arg head "$current_head" \
  --arg dir "$dir" \
  '{status: $status, boundary_ok: $boundary_ok, total: $total, failed: $failed, head: $head, dir: $dir}')

if [ "$status" = "green" ] && [ "$boundary_ok" = true ] && [ -z "$dirty_status" ]; then
  jq -cn \
    --arg status "$status" \
    --argjson boundary_ok "$boundary_ok" \
    --argjson total "$total" \
    --arg head "$current_head" \
    --arg merge_base "$merge_base" \
    --arg dir "$dir" \
    '{status: $status, boundary_ok: $boundary_ok, total: $total, head: $head, merge_base: $merge_base, dir: $dir}' > "$last_green"
fi

printf '%s\n' "$result_json"
