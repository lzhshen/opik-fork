#!/usr/bin/env bash
# EN-01 acceptance: AC-4 without containers, AC-1..3 on the enterprise stack, AC-5 on the open-source stack.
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

run_on_stack() {
  local mode_flag="$1"; shift
  local mode=enterprise
  [ "$mode_flag" = "--open-source" ] && mode=open-source

  # shellcheck disable=SC2086
  "$DEPLOY_DIR/up.sh" $mode_flag
  local base_url
  base_url="$("$DEPLOY_DIR/url.sh" $mode_flag)"

  local status=0
  OPIK_BASE_URL="$base_url" OPIK_STACK_MODE="$mode" npx playwright test "$@" || status=$?
  [ "${KEEP_STACK:-0}" = "1" ] || "$DEPLOY_DIR/down.sh" $mode_flag
  return "$status"
}

npx playwright test --project=boundary
run_on_stack "" --project=enterprise --project=enterprise-locale --project=enterprise-roles --project=enterprise-onboarding --project=enterprise-fail-closed
run_on_stack --open-source --project=open-source
