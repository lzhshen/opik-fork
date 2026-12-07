#!/usr/bin/env bash
# EN-01 acceptance: AC-4 without containers, AC-1..3 on the enterprise stack, AC-5 on the open-source stack.
# US-ACC-01 (scenario one end to end) and US-ACC-02 (scenario two end to end) run twice on the enterprise stack, the
# second pass over what the first left, both before AC-3 stops the management service.
# Each stack runs on a random free port under its own compose project and is torn down afterwards
# (set KEEP_STACK=1 to leave it running).
set -euo pipefail

E2E_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "$E2E_DIR/../deploy" && pwd)"
# Isolate Compose project name & local image tags per worktree so parallel wave runs never collide.
if [ -z "${OPIK_ENTERPRISE_PROJECT:-}" ]; then
  wt_hash=$(printf '%s' "$E2E_DIR" | shasum | cut -c1-8)
  export OPIK_ENTERPRISE_PROJECT="opik-ent-${wt_hash}"
fi
cd "$E2E_DIR"

[ -d node_modules ] || npm ci --no-audit --no-fund
npx playwright install chromium

# run_on_stack <mode flag> <pass>...: each pass is one `playwright test` argument list, run in order until one fails.
run_on_stack() {
  local mode_flag="$1"; shift
  local mode=enterprise
  [ "$mode_flag" = "--open-source" ] && mode=open-source

  # shellcheck disable=SC2086
  "$DEPLOY_DIR/up.sh" $mode_flag
  local base_url
  base_url="$("$DEPLOY_DIR/url.sh" $mode_flag)"

  local status=0
  local pass
  for pass in "$@"; do
    # shellcheck disable=SC2086
    OPIK_BASE_URL="$base_url" OPIK_STACK_MODE="$mode" npx playwright test $pass || { status=$?; break; }
  done
  [ "${KEEP_STACK:-0}" = "1" ] || "$DEPLOY_DIR/down.sh" $mode_flag
  return "$status"
}

npx playwright test --project=boundary --project=example-app
run_on_stack "" \
  "--project=enterprise --project=enterprise-locale --project=enterprise-roles --project=enterprise-onboarding --project=enterprise-keys --project=enterprise-sa-delete --project=enterprise-ingestion --project=enterprise-app-ingestion" \
  "--project=enterprise-onboarding --project=enterprise-app-ingestion" \
  "--project=enterprise-fail-closed --no-deps"
run_on_stack --open-source "--project=open-source"
