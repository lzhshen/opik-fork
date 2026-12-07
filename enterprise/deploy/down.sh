#!/usr/bin/env bash
# Stops a stack started by up.sh and removes its containers and volumes: down.sh [--open-source]
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
project="${OPIK_ENTERPRISE_PROJECT:-opik-enterprise}"
[ "${1:-}" = "--open-source" ] && project="$project-oss"

"$DEPLOY_DIR/compose.sh" "$@" down -v --remove-orphans
rm -f "$DEPLOY_DIR/.state/$project.env"
