#!/usr/bin/env bash
# Vite dev server for the enterprise plugin: upstream vite.config.ts wrapped by vite.enterprise.config.ts.
# Expects `npm ci` in apps/opik-frontend. Extra arguments go to vite.
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$(cd "$DEPLOY_DIR/../../apps/opik-frontend" && pwd)"
cd "$FRONTEND_DIR"

# The wrapper lives outside apps/opik-frontend; let its bare imports (vite, vite plugins) resolve there.
export NODE_PATH="$FRONTEND_DIR/node_modules"
export VITE_FE_PLUGINS="${VITE_FE_PLUGINS:-enterprise}"

exec npx vite --config "$DEPLOY_DIR/vite.enterprise.config.ts" "$@"
