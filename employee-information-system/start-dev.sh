#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export EIS_DB_USER="${EIS_DB_USER:-eis_app}"
export EIS_DB_PASSWORD="${EIS_DB_PASSWORD:-EisPass123!}"

cleanup() {
  echo ""
  echo "Stopping EIS backend and frontend..."
  kill "${BACK_PID:-}" "${FRONT_PID:-}" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

echo "Starting Spring Boot backend on http://localhost:8080 ..."
(
  cd "$ROOT_DIR/backend"
  exec mvn -o spring-boot:run
) &
BACK_PID=$!

echo "Waiting for Spring Boot API to become ready on http://localhost:8080/api/health ..."
for _ in $(seq 1 45); do
  if curl -sf http://localhost:8080/api/health >/dev/null 2>&1; then
    break
  fi
  if ! kill -0 "$BACK_PID" 2>/dev/null; then
    echo "Backend process exited unexpectedly."
    wait "$BACK_PID"
  fi
  sleep 1
done

echo "Starting React + Vite frontend on http://localhost:5173 ..."
(
  cd "$ROOT_DIR/frontend"
  exec npm run dev
) &
FRONT_PID=$!

echo "Both servers are running. Open http://localhost:5173 in your browser (Ctrl+C stops both)."
wait "$BACK_PID" "$FRONT_PID"
