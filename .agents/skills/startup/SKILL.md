---
name: startup
description: Use when the user wants to start, boot, run, or verify this marketing project locally, including its backend service and any detectable frontend service, and report clear success or failure reasons.
---

# Startup

Manage this repository's local runtime and report whether startup succeeded.

## What this skill does

- Loads local environment from `.env` when present
- Checks required tools
- Ensures the MySQL database exists when `mysql` CLI is available
- Runs Flyway migrations
- Starts the Spring Boot backend
- Reports current backend/frontend status
- Stops the Spring Boot backend cleanly
- Checks backend health at `http://localhost:8080/health`
- Detects whether a frontend exists; for this repo, if none is found, report that no frontend service is present and continue
- On failure, report the exact failing step and include the relevant log tail

## Required workflow

### Start

1. Run `scripts/start_project.sh`
2. Read the script output
3. If startup succeeds, tell the user:
   - backend status
   - frontend status
   - health URL
   - log file locations
4. If startup fails, tell the user:
   - which step failed
   - the direct reason from the script output
   - the next corrective action

### Status

1. Run `scripts/status_project.sh`
2. Report:
   - backend status
   - frontend status
   - health URL when available
   - backend PID/log path when available

### Stop

1. Run `scripts/stop_project.sh`
2. Report whether the backend is stopped
3. Report frontend status as well

## Notes for this repository

- Backend: Spring Boot via Maven
- Health endpoint: `http://localhost:8080/health`
- Default backend port: `8080`
- Database: MySQL, configured through `.env`
- There is no dedicated frontend app in this repo right now; treat frontend startup as `not present` unless the repo structure changes later
