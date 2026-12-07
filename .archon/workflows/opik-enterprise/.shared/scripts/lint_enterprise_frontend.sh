#!/usr/bin/env bash
# Lint and format-check (or --fix) apps/opik-frontend/src/plugins/enterprise/.
# Because upstream read-only apps/opik-frontend/src/plugins/.gitignore ignores enterprise/,
# oxlint/oxfmt skip it inside the git repo; copying to a temp dir outside .git enforces full rules.
set -euo pipefail

FIX=false
if [ "${1:-}" = "--fix" ]; then
  FIX=true
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(git rev-parse --show-toplevel 2>/dev/null || (cd "$SCRIPT_DIR/../../../.." && pwd))"
FE_DIR="$REPO_ROOT/apps/opik-frontend"
PLUGIN_DIR="$FE_DIR/src/plugins/enterprise"

if [ ! -d "$PLUGIN_DIR" ]; then
  echo "OK: no enterprise frontend plugin directory."
  exit 0
fi

cd "$FE_DIR"
tmp_lint=$(mktemp -d)
trap 'rm -rf "$tmp_lint"' EXIT
cp -R "$PLUGIN_DIR/." "$tmp_lint/"

if [ "$FIX" = true ]; then
  ./node_modules/.bin/oxfmt -c .oxfmtrc.json --write "$tmp_lint"
  ./node_modules/.bin/oxlint -c .oxlintrc.json --fix --max-warnings=0 "$tmp_lint"
  cp -R "$tmp_lint/." "$PLUGIN_DIR/"
else
  ./node_modules/.bin/oxlint -c .oxlintrc.json --max-warnings=0 "$tmp_lint"
  ./node_modules/.bin/oxfmt -c .oxfmtrc.json --check "$tmp_lint"
fi

if find "$tmp_lint" -type f \( -name '*.css' -o -name '*.scss' -o -name '*.sass' \) | grep -q .; then
  ./node_modules/.bin/stylelint "$tmp_lint/**/*.{css,scss,sass}"
fi
