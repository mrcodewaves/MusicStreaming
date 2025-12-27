#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if command -v docker >/dev/null 2>&1; then
  # Start shared dev dependencies (Postgres/Redis/OpenSearch/MinIO).
  docker compose -f "$ROOT_DIR/infra/docker/docker-compose.yml" up -d

  # Optional: run the media worker in Docker so HLS packaging works end-to-end locally without
  # requiring ffmpeg to be installed on the host.
  DEV_RUN_WORKER_MEDIA="${DEV_RUN_WORKER_MEDIA:-1}"
  if [[ "$DEV_RUN_WORKER_MEDIA" == "1" ]]; then
    docker compose -f "$ROOT_DIR/infra/docker/docker-compose.yml" --profile worker up -d --build worker-media
  fi
else
  echo "==> Docker not found; skipping dev dependencies (Postgres/Redis/OpenSearch/MinIO)"
fi

API_PORT="${API_PORT:-8080}"
VITE_API_BASE_URL="${VITE_API_BASE_URL:-http://localhost:${API_PORT}}"
export API_PORT VITE_API_BASE_URL

port_in_use() {
  local port="$1"
  if command -v lsof >/dev/null 2>&1; then
    lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1
    return $?
  fi

  if command -v nc >/dev/null 2>&1; then
    nc -z 127.0.0.1 "$port" >/dev/null 2>&1
    return $?
  fi

  return 1
}

describe_port_listener() {
  local port="$1"
  if command -v lsof >/dev/null 2>&1; then
    lsof -nP -iTCP:"$port" -sTCP:LISTEN || true
  fi
}

if port_in_use "$API_PORT"; then
  echo "==> ERROR: API port $API_PORT is already in use."
  echo "==> Either stop the process using it, or run: API_PORT=8081 make dev"
  describe_port_listener "$API_PORT"
  exit 1
fi

if port_in_use 5173; then
  echo "==> ERROR: Web port 5173 is already in use."
  echo "==> Stop the process using it, or run Vite on another port (see apps/web/vite.config.ts)."
  describe_port_listener 5173
  exit 1
fi

echo "==> Starting API (Spring Boot) on :${API_PORT}"
mkdir -p "$ROOT_DIR/.gradle-home"
GRADLE_USER_HOME="$ROOT_DIR/.gradle-home" "$ROOT_DIR/gradlew" -p "$ROOT_DIR/apps/api" :app:bootRun &
API_PID=$!

echo "==> Starting Web (Vite) on :5173"
npm --prefix "$ROOT_DIR/apps/web" run dev &
WEB_PID=$!

cleanup() {
  echo ""
  echo "==> Stopping dev processes"
  kill "$API_PID" "$WEB_PID" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

while kill -0 "$API_PID" 2>/dev/null && kill -0 "$WEB_PID" 2>/dev/null; do
  sleep 1
done
