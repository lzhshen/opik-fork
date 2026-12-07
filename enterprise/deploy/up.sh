#!/usr/bin/env bash
# One command for the whole local stack: Opik frontend (with the enterprise plugin), Opik backend (auth on,
# calling back the management service) and the management service. Needs only a container runtime.
#   up.sh                 enterprise stack
#   up.sh --open-source   upstream Opik without the plugin and the auth switch (AC-5 comparison)
# The frontend binds a random free port unless NGINX_PORT is set; url.sh prints the address.
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mode_flag=""
project="${OPIK_ENTERPRISE_PROJECT:-opik-enterprise}"
if [ "${1:-}" = "--open-source" ]; then
  mode_flag="--open-source"
  project="$project-oss"
fi

port_in_use() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }

free_port() {
  local port
  for _ in $(seq 1 50); do
    port=$((20000 + RANDOM % 20000))
    if ! port_in_use "$port"; then
      echo "$port"
      return
    fi
  done
  echo "No free port found" >&2
  exit 1
}

state="$DEPLOY_DIR/.state/$project.env"
mkdir -p "$DEPLOY_DIR/.state"
if [ -f "$state" ]; then
  # Reuse the port of an existing stack for this project.
  # shellcheck disable=SC1090
  . "$state"
fi
port="${NGINX_PORT:-$(free_port)}"
printf 'NGINX_PORT=%s\nOPIK_VERSION=%s\n' "$port" "${OPIK_VERSION:-2.4.0}" > "$state"

# Opik's long-running services (plus the management service in enterprise mode). The one-shot demo-data
# seeder is left out: it calls the API without credentials, which the enterprise stack refuses by design.
services=(frontend backend python-backend)
[ -z "$mode_flag" ] && services+=(management-service)

# shellcheck disable=SC2086
"$DEPLOY_DIR/compose.sh" $mode_flag up -d --wait --wait-timeout "${OPIK_UP_TIMEOUT:-1200}" "${services[@]}"

echo "Opik is up at http://localhost:$port (compose project $project)"
