#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
BACKEND_LOG_FILE="$RUNTIME_DIR/startup-backend.log"

cd "$ROOT_DIR"

if [[ -f package.json || -d frontend || -d web || -d ui ]]; then
  echo "FRONTEND_STATUS=detected_but_not_configured"
else
  echo "FRONTEND_STATUS=not_present"
fi

if curl -fsS http://localhost:8080/health >/dev/null 2>&1; then
  echo "BACKEND_STATUS=running"
  echo "HEALTH_URL=http://localhost:8080/health"
  if [[ -f "$BACKEND_PID_FILE" ]]; then
    echo "BACKEND_PID=$(cat "$BACKEND_PID_FILE")"
  fi
  if [[ -f "$BACKEND_LOG_FILE" ]]; then
    echo "BACKEND_LOG=$BACKEND_LOG_FILE"
  fi
  exit 0
fi

echo "BACKEND_STATUS=stopped"
if [[ -f "$BACKEND_PID_FILE" ]]; then
  pid="$(cat "$BACKEND_PID_FILE" 2>/dev/null || true)"
  if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
    echo "BACKEND_STATUS=running_without_health"
    echo "BACKEND_PID=$pid"
  fi
fi
if [[ -f "$BACKEND_LOG_FILE" ]]; then
  echo "BACKEND_LOG=$BACKEND_LOG_FILE"
fi
