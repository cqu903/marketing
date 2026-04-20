#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
BACKEND_LOG_FILE="$RUNTIME_DIR/startup-backend.log"
FRONTEND_PID_FILE="$RUNTIME_DIR/startup-frontend.pid"
FRONTEND_LOG_FILE="$RUNTIME_DIR/startup-frontend.log"
STATUS_FILE="$RUNTIME_DIR/startup-status.txt"
PACKAGE_LOG_FILE="$RUNTIME_DIR/startup-package.log"
FRONTEND_DIR="$ROOT_DIR/frontend"
FRONTEND_URL="http://127.0.0.1:8000/overview"
FRONTEND_STARTED_BY_SCRIPT=0
FRONTEND_STARTED_PID=""
FRONTEND_OWNERSHIP="unknown"

mkdir -p "$RUNTIME_DIR"
cd "$ROOT_DIR"

log() {
  printf '%s\n' "$*"
}

fail() {
  cleanup_frontend_on_failure
  log "STARTUP_STATUS=failed"
  log "FAIL_STEP=$1"
  log "FAIL_REASON=$2"
  if [[ -f "$BACKEND_LOG_FILE" ]]; then
    log "BACKEND_LOG=$BACKEND_LOG_FILE"
    log "BACKEND_LOG_TAIL_BEGIN"
    tail -n 40 "$BACKEND_LOG_FILE" || true
    log "BACKEND_LOG_TAIL_END"
  fi
  if [[ -f "$FRONTEND_LOG_FILE" ]]; then
    log "FRONTEND_LOG=$FRONTEND_LOG_FILE"
    log "FRONTEND_LOG_TAIL_BEGIN"
    tail -n 40 "$FRONTEND_LOG_FILE" || true
    log "FRONTEND_LOG_TAIL_END"
  fi
  printf 'failed\n%s\n%s\n' "$1" "$2" > "$STATUS_FILE"
  exit 1
}

cleanup_frontend_on_failure() {
  if [[ "$FRONTEND_STARTED_BY_SCRIPT" != "1" ]]; then
    return
  fi

  local pid="$FRONTEND_STARTED_PID"
  if [[ -z "$pid" && -f "$FRONTEND_PID_FILE" ]]; then
    pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
  fi

  if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
    kill "$pid" >/dev/null 2>&1 || true
    for _ in $(seq 1 10); do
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
  log "FRONTEND_STATUS=stopped_after_failure"
}

require_cmd() {
  command -v "$1" >/dev/null 2>&1 || fail "requirements" "Missing required command: $1"
}

load_env() {
  if [[ -f .env ]]; then
    while IFS= read -r line; do
      [[ -z "$line" ]] && continue
      [[ "$line" =~ ^# ]] && continue
      if [[ "$line" =~ ^([A-Z0-9_]+)=(.*)$ ]]; then
        export "${BASH_REMATCH[1]}=${BASH_REMATCH[2]}"
      fi
    done < .env
  fi
}

parse_db_url() {
  local url="${ACQUISITION_DATABASE_URL:-}"
  DB_HOST="127.0.0.1"
  DB_PORT="3306"
  DB_NAME="acquisition"

  if [[ -n "$url" && "$url" =~ jdbc:mysql://([^:/?#]+)(:([0-9]+))?/([^?]+) ]]; then
    DB_HOST="${BASH_REMATCH[1]}"
    if [[ -n "${BASH_REMATCH[3]:-}" ]]; then
      DB_PORT="${BASH_REMATCH[3]}"
    fi
    DB_NAME="${BASH_REMATCH[4]}"
  fi
}

ensure_database() {
  if ! command -v mysql >/dev/null 2>&1; then
    log "MYSQL_CHECK=skipped (mysql CLI not installed)"
    return
  fi

  parse_db_url

  local user="${ACQUISITION_DATABASE_USERNAME:-root}"
  local password="${ACQUISITION_DATABASE_PASSWORD:-}"
  local mysql_cmd=(mysql -h "$DB_HOST" -P "$DB_PORT" -u "$user")
  if [[ -n "$password" ]]; then
    mysql_cmd+=("-p$password")
  fi

  if ! "${mysql_cmd[@]}" -e "CREATE DATABASE IF NOT EXISTS \\`$DB_NAME\\`;" >/dev/null 2>&1; then
    fail "database" "Unable to connect to MySQL or create database '$DB_NAME' at $DB_HOST:$DB_PORT"
  fi

  log "DATABASE_READY=$DB_NAME@$DB_HOST:$DB_PORT"
}

frontend_present() {
  [[ -f "$FRONTEND_DIR/package.json" ]]
}

frontend_already_running() {
  curl -fsS "$FRONTEND_URL" >/dev/null 2>&1
}

cleanup_stale_frontend_pid() {
  if [[ -f "$FRONTEND_PID_FILE" ]]; then
    local pid
    pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
    if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
      return
    fi
    rm -f "$FRONTEND_PID_FILE"
  fi
}

frontend_pid_running() {
  if [[ ! -f "$FRONTEND_PID_FILE" ]]; then
    return 1
  fi
  local pid
  pid="$(cat "$FRONTEND_PID_FILE" 2>/dev/null || true)"
  [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1
}

start_frontend() {
  if ! frontend_present; then
    FRONTEND_OWNERSHIP="not_present"
    log "FRONTEND_STATUS=not_present"
    log "FRONTEND_REASON=No frontend/package.json found in this repository."
    return
  fi

  cleanup_stale_frontend_pid

  if frontend_already_running; then
    if frontend_pid_running; then
      FRONTEND_OWNERSHIP="managed"
      log "FRONTEND_OWNERSHIP=managed"
      log "FRONTEND_PID=$(cat "$FRONTEND_PID_FILE")"
      log "FRONTEND_LOG=$FRONTEND_LOG_FILE"
    else
      FRONTEND_OWNERSHIP="unmanaged"
      log "FRONTEND_OWNERSHIP=unmanaged"
    fi
    log "FRONTEND_STATUS=already_running"
    log "FRONTEND_URL=$FRONTEND_URL"
    return
  fi

  : > "$FRONTEND_LOG_FILE"

  (
    cd "$FRONTEND_DIR"
    nohup npm run dev -- --host 127.0.0.1 --port 8000 >"$FRONTEND_LOG_FILE" 2>&1 < /dev/null &
    echo "$!" > "$FRONTEND_PID_FILE"
  )

  local pid
  pid="$(cat "$FRONTEND_PID_FILE")"
  FRONTEND_STARTED_BY_SCRIPT=1
  FRONTEND_STARTED_PID="$pid"
  FRONTEND_OWNERSHIP="managed"
  log "FRONTEND_OWNERSHIP=managed"
  log "FRONTEND_PID=$pid"
  log "FRONTEND_LOG=$FRONTEND_LOG_FILE"
}

wait_for_frontend() {
  if ! frontend_present; then
    return
  fi

  local attempts=60
  local sleep_seconds=2

  for ((i=1; i<=attempts; i++)); do
    if curl -fsS "$FRONTEND_URL" >/dev/null 2>&1; then
      log "FRONTEND_STATUS=running"
      log "FRONTEND_OWNERSHIP=$FRONTEND_OWNERSHIP"
      log "FRONTEND_URL=$FRONTEND_URL"
      return
    fi

    if [[ -f "$FRONTEND_PID_FILE" ]]; then
      local pid
      pid="$(cat "$FRONTEND_PID_FILE")"
      if [[ -n "$pid" ]] && ! kill -0 "$pid" >/dev/null 2>&1; then
        fail "frontend" "Frontend process exited before serving $FRONTEND_URL"
      fi
    fi

    sleep "$sleep_seconds"
  done

  fail "frontend" "Timed out waiting for $FRONTEND_URL"
}

backend_already_running() {
  curl -fsS http://localhost:8080/health >/dev/null 2>&1
}

cleanup_stale_pid() {
  if [[ -f "$BACKEND_PID_FILE" ]]; then
    local pid
    pid="$(cat "$BACKEND_PID_FILE" 2>/dev/null || true)"
    if [[ -n "$pid" ]] && kill -0 "$pid" >/dev/null 2>&1; then
      return
    fi
    rm -f "$BACKEND_PID_FILE"
  fi
}

start_backend() {
  if backend_already_running; then
    log "BACKEND_STATUS=already_running"
    return
  fi

  cleanup_stale_pid
  : > "$BACKEND_LOG_FILE"
  : > "$PACKAGE_LOG_FILE"
  if ! mvn -q -DskipTests package >"$PACKAGE_LOG_FILE" 2>&1; then
    fail "package" "Packaging failed before backend startup"
  fi

  local jar_path
  jar_path="$(find "$ROOT_DIR/target" -maxdepth 1 -type f -name '*.jar' ! -name '*sources.jar' ! -name '*javadoc.jar' | head -n 1)"
  if [[ -z "$jar_path" ]]; then
    fail "package" "No runnable jar found in target/"
  fi

  nohup java -jar "$jar_path" >"$BACKEND_LOG_FILE" 2>&1 < /dev/null &
  local pid=$!
  echo "$pid" > "$BACKEND_PID_FILE"
  log "BACKEND_PID=$pid"
  log "BACKEND_LOG=$BACKEND_LOG_FILE"
  log "PACKAGE_LOG=$PACKAGE_LOG_FILE"
}

wait_for_backend() {
  local attempts=60
  local sleep_seconds=2

  for ((i=1; i<=attempts; i++)); do
    if curl -fsS http://localhost:8080/health >/dev/null 2>&1; then
      log "BACKEND_STATUS=running"
      log "HEALTH_URL=http://localhost:8080/health"
      printf 'ok\n' > "$STATUS_FILE"
      return
    fi

    if [[ -f "$BACKEND_PID_FILE" ]]; then
      local pid
      pid="$(cat "$BACKEND_PID_FILE")"
      if [[ -n "$pid" ]] && ! kill -0 "$pid" >/dev/null 2>&1; then
        fail "backend" "Spring Boot process exited before health check passed"
      fi
    fi

    sleep "$sleep_seconds"
  done

  fail "backend" "Timed out waiting for http://localhost:8080/health"
}

main() {
  require_cmd java
  require_cmd mvn
  require_cmd curl
  if frontend_present; then
    require_cmd npm
  fi
  load_env
  start_frontend
  wait_for_frontend
  ensure_database

  if ! mvn -q org.flywaydb:flyway-maven-plugin:10.10.0:migrate; then
    fail "flyway" "Flyway migration failed"
  fi
  log "FLYWAY_STATUS=ok"

  start_backend
  wait_for_backend

  log "STARTUP_STATUS=ok"
}

main "$@"
