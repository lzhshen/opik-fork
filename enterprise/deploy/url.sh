#!/usr/bin/env bash
# Prints the frontend address of a stack started by up.sh: url.sh [--open-source]
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
project="${OPIK_ENTERPRISE_PROJECT:-opik-enterprise}"
[ "${1:-}" = "--open-source" ] && project="$project-oss"

state="$DEPLOY_DIR/.state/$project.env"
[ -f "$state" ] || { echo "No stack for $project: run up.sh first" >&2; exit 1; }
# shellcheck disable=SC1090
. "$state"
echo "http://localhost:$NGINX_PORT"
