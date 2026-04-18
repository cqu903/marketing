#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../../" && pwd)"
RUNTIME_DIR="$ROOT_DIR/.ralph"
BACKEND_PID_FILE="$RUNTIME_DIR/startup-backend.pid"
BACKEND_LOG_FILE="$RUNTIME_DIR/startup-backend.log"
STATUS_FILE="$RUNTIME_DIR/startup-status.txt"
PACKAGE_LOG_FILE="$RUNTIME_DIR/startup-package.log"

mkdir -p "$RUNTIME_DIR"
cd "$ROOT_DIR"

log() {
  printf '%s\n' "$*"
}

fail() {
  log "STARTUP_STATUS=failed"
  log "FAIL_STEP=$1"
  log "FAIL_REASON=$2"
  if [[ -f "$BACKEND_LOG_FILE" ]]; then
    log "BACKEND_LOG=$BACKEND_LOG_FILE"
    log "BACKEND_LOG_TAIL_BEGIN"
    tail -n 40 "$BACKEND_LOG_FILE" || true
    log "BACKEND_LOG_TAIL_END"
  fi
  printf 'failed\n%s\n%s\n' "$1" "$2" > "$STATUS_FILE"
  exit 1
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

frontend_status() {
  if [[ -f package.json || -d frontend || -d web || -d ui ]]; then
    log "FRONTEND_STATUS=detected_but_not_configured"
    log "FRONTEND_REASON=Frontend-like files were found, but this skill is currently configured only for the Spring Boot service in this repo."
  else
    log "FRONTEND_STATUS=not_present"
    log "FRONTEND_REASON=No dedicated frontend app detected in this repository."
  fi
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
  load_env
  frontend_status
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
