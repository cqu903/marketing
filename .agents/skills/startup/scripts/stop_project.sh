#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
FRONTEND_PID_FILE="$RUNTIME_DIR/startup-frontend.pid"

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

if [[ -f "$FRONTEND_PID_FILE" ]]; then
  pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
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
  rm -f "$FRONTEND_PID_FILE"
fi

echo "BACKEND_STATUS=stopped"
if [[ -f "$ROOT_DIR/frontend/package.json" ]]; then
  echo "FRONTEND_STATUS=stopped"
else
  echo "FRONTEND_STATUS=not_present"
fi
