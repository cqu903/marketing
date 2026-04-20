#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
FRONTEND_PID_FILE="$RUNTIME_DIR/startup-frontend.pid"
FRONTEND_URL="http://127.0.0.1:8000/overview"

cd "$ROOT_DIR"

if [[ -f "$BACKEND_PID_FILE" ]]; then
  pid="$(cat "$BACKEND_PID_FILE" 2>/dev/null || true)"
  if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
    kill "$pid" >/dev/null 2>&1 || true
    for _ in $(seq 1 20); do
      if ! kill -0 "$pid" >/dev/null 2>&1; then
        break
      fi
      sleep 1
    done
    if kill -0 "$pid" >/dev/null 2>&1; then
      kill -9 "$pid" >/dev/null 2>&1 || true
    fi
  fi
  rm -f "$BACKEND_PID_FILE"
fi

frontend_had_managed_pid=0

if [[ -f "$FRONTEND_PID_FILE" ]]; then
  pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
  if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
    frontend_had_managed_pid=1
    kill "$pid" >/dev/null 2>&1 || true
    for _ in $(seq 1 20); do
      if ! kill -0 "$pid" >/dev/null 2>&1; then
        break
      fi
      sleep 1
    done
    if kill -0 "$pid" >/dev/null 2>&1; then
      kill -9 "$pid" >/dev/null 2>&1 || true
    fi
  fi
  rm -f "$FRONTEND_PID_FILE"
fi

echo "BACKEND_STATUS=stopped"
if [[ -f "$ROOT_DIR/frontend/package.json" ]]; then
  if curl -fsS "$FRONTEND_URL" >/dev/null 2>&1; then
    if [[ "$frontend_had_managed_pid" == "1" ]]; then
      echo "FRONTEND_STATUS=still_running_unmanaged"
    else
      echo "FRONTEND_STATUS=running_unmanaged"
    fi
    echo "FRONTEND_OWNERSHIP=unmanaged"
    echo "FRONTEND_URL=$FRONTEND_URL"
  else
    echo "FRONTEND_STATUS=stopped"
  fi
else
  echo "FRONTEND_STATUS=not_present"
fi
