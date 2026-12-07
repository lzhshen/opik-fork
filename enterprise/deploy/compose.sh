#!/usr/bin/env bash
# `docker compose` for the local stack: upstream compose file plus the enterprise overlay.
#   compose.sh [--open-source] <docker compose arguments...>
# --open-source swaps the enterprise overlay for the open-source comparison overlay (AC-5).
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$DEPLOY_DIR/../.." && pwd)"
export ENTERPRISE_DIR="$REPO_ROOT/enterprise"

overlay="$DEPLOY_DIR/docker-compose.enterprise.yaml"
project="${OPIK_ENTERPRISE_PROJECT:-opik-enterprise}"
if [ "${1:-}" = "--open-source" ]; then
  shift
  overlay="$DEPLOY_DIR/docker-compose.open-source.yaml"
  project="${OPIK_ENTERPRISE_PROJECT:-opik-enterprise}-oss"
fi

# Port and versions chosen by up.sh for this project.
state="$DEPLOY_DIR/.state/$project.env"
if [ -f "$state" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$state"
  set +a
fi
export OPIK_VERSION="${OPIK_VERSION:-2.4.0}"
export OPIK_IMAGE_TAG="${OPIK_IMAGE_TAG:-$project}"
export OPIK_BACKEND_PULL_POLICY="${OPIK_BACKEND_PULL_POLICY:-missing}"
export PYTHON_BACKEND_PULL_POLICY="${PYTHON_BACKEND_PULL_POLICY:-missing}"

exec docker compose \
  -p "$project" \
  -f "$REPO_ROOT/deployment/docker-compose/docker-compose.yaml" \
  -f "$overlay" \
  --profile opik \
  "$@"
