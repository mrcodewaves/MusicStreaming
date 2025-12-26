#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

if command -v docker >/dev/null 2>&1; then
  docker compose -f "$ROOT_DIR/infra/docker/docker-compose.yml" up -d
else
  echo "==> Docker not found; skipping dev dependencies (Postgres/Redis/OpenSearch/MinIO)"
fi

API_PORT="${API_PORT:-8080}"
VITE_API_BASE_URL="${VITE_API_BASE_URL:-http://localhost:${API_PORT}}"
export API_PORT VITE_API_BASE_URL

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
