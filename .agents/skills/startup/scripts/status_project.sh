#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
BACKEND_LOG_FILE="$RUNTIME_DIR/startup-backend.log"
FRONTEND_PID_FILE="$RUNTIME_DIR/startup-frontend.pid"
FRONTEND_LOG_FILE="$RUNTIME_DIR/startup-frontend.log"
FRONTEND_DIR="$ROOT_DIR/frontend"
FRONTEND_URL="http://127.0.0.1:8000/overview"

cd "$ROOT_DIR"

frontend_present() {
  [[ -f "$FRONTEND_DIR/package.json" ]]
}

if ! frontend_present; then
  echo "FRONTEND_STATUS=not_present"
else
  frontend_pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
  frontend_pid_running=0
  if [[ -n "$frontend_pid" ]] && kill -0 "$frontend_pid" >/dev/null 2>&1; then
    frontend_pid_running=1
  fi

  if curl -fsS "$FRONTEND_URL" >/dev/null 2>&1; then
    if [[ "$frontend_pid_running" == "1" ]]; then
      echo "FRONTEND_STATUS=running_managed"
      echo "FRONTEND_OWNERSHIP=managed"
    else
      echo "FRONTEND_STATUS=running_unmanaged"
      echo "FRONTEND_OWNERSHIP=unmanaged"
    fi
    echo "FRONTEND_URL=$FRONTEND_URL"
  elif [[ "$frontend_pid_running" == "1" ]]; then
    echo "FRONTEND_STATUS=running_without_health_managed"
    echo "FRONTEND_OWNERSHIP=managed"
  else
    echo "FRONTEND_STATUS=stopped"
  fi

  if [[ -n "$frontend_pid" ]]; then
    echo "FRONTEND_PID=$frontend_pid"
  fi
  if [[ -f "$FRONTEND_LOG_FILE" ]]; then
    echo "FRONTEND_LOG=$FRONTEND_LOG_FILE"
  fi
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
