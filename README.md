# Acquisition Decision Service

中文说明见 `README.zh-CN.md`。

Spring Boot + Flyway service for the acquisition decision workflow.

This README explains exactly how to configure the project so it can start successfully on a local machine.

## What this service needs

- Java 21+
- Maven 3.9+
- MySQL 8
- Node.js 20+ (for `frontend/`)
- `curl` for smoke checks
- Optional: Docker if you want to run MySQL locally in a container

## Quick start

If you want the shortest path to a working local setup:

1. Start MySQL on `127.0.0.1:3306`
2. Create a database named `acquisition`
3. Copy `.env.example` to `.env`
4. Update the DB credentials in `.env` if your MySQL user/password is different
5. Load `.env` into your shell
6. Run backend:
   ```bash
   mvn test
   mvn -q flyway:migrate
   mvn spring-boot:run
   ```
7. In another terminal, run frontend:
   ```bash
   cd frontend
   npm install
   npm run dev -- --host 127.0.0.1 --port 8000
   ```
8. Check backend APIs:
   ```bash
   curl -s http://localhost:8080/health
   curl -s http://localhost:8080/recommendations
   curl -s http://localhost:8080/anomalies
   curl -s http://localhost:8080/reports/summary
   ```
9. Check frontend console:
   - Open `http://127.0.0.1:8000/overview`
   - Open `Recommendations`, click `Review`

## 1. Database configuration

The application uses MySQL through Spring Data JPA and Flyway.

### Option A: use your existing MySQL

Make sure MySQL is reachable at the host/port you plan to put into `.env`.

Create the database:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS acquisition;"
```

### Option B: run MySQL with Docker

```bash
docker run --name mysql \
  -e MYSQL_ROOT_PASSWORD=123321qQ \
  -p 3306:3306 \
  -d mysql:8
```

Then create the database:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p123321qQ -e "CREATE DATABASE IF NOT EXISTS acquisition;"
```

## 2. Environment file

Copy the example file:

```bash
cp .env.example .env
```

Spring Boot does not auto-load `.env`, so load it into your shell before running Maven or Spring Boot:

```bash
set -a
source .env
set +a
```

## 3. Required configuration keys

These values are the minimum you need for the project to boot correctly.

### Database

```env
ACQUISITION_DATABASE_URL=jdbc:mysql://127.0.0.1:3306/acquisition
ACQUISITION_DATABASE_USERNAME=root
ACQUISITION_DATABASE_PASSWORD=123321qQ
```

### Flyway

Flyway reads `.env` directly through the Maven plugin, so these values must match the DB settings:

```env
flyway.url=jdbc:mysql://127.0.0.1:3306/acquisition
flyway.user=root
flyway.password=123321qQ
```

If your local credentials differ, update both the `ACQUISITION_DATABASE_*` keys and the `flyway.*` keys.

## 4. Optional configuration keys

These are not required to boot the service, but they control runtime behavior.

### Alert thresholds

```env
ACQUISITION_ALERTS_CPA_THRESHOLD=4000
ACQUISITION_ALERTS_CONVERSION_DROP_CLICKS_THRESHOLD=50
```

### Recommendation guardrails

```env
ACQUISITION_RECOMMENDATIONS_CPA_CEILING=4000
ACQUISITION_RECOMMENDATIONS_DAILY_BUDGET_CAP=10000
ACQUISITION_RECOMMENDATIONS_MONTHLY_BUDGET_CAP=50000
ACQUISITION_RECOMMENDATIONS_COMPETITOR_ENABLED=false
```

### External row sources

If you want real connector input instead of local fixtures/empty sets, configure these:

```env
ACQUISITION_GOOGLE_ADS_ROWS_URL=
ACQUISITION_META_ADS_ROWS_URL=
ACQUISITION_APPLE_SEARCH_ADS_ROWS_URL=
ACQUISITION_GOOGLE_PLAY_ROWS_URL=
ACQUISITION_FUNNEL_EVENTS_ROWS_URL=
```

## 5. Default local behavior

Without extra connector setup, the service still runs end to end locally:

- Google Ads ingestion defaults to `classpath:fixtures/google-ads-rows.json`
- Meta, Apple Search Ads, and Google Play return empty row sets unless you configure URLs
- If channel ingestion still produces no touchpoints, bootstrap logic falls back to sample touchpoints
- If funnel events are empty, bootstrap logic ingests a default funnel snapshot

That means local validation is not stub-only for the chosen V1 path.

## 6. Full local runbook

Run quality checks first:

```bash
mvn test
mvn -q -DskipTests package
```

Run Flyway migration:

```bash
mvn -q flyway:migrate
```

Start the application:

```bash
mvn spring-boot:run
```

Start the frontend console in another terminal:

```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1 --port 8000
```

## 7. Smoke checks

After startup, verify the service:

```bash
curl -s http://localhost:8080/health
curl -s http://localhost:8080/recommendations
curl -s http://localhost:8080/anomalies
curl -s http://localhost:8080/reports/summary
```

Useful review endpoints:

- `GET /recommendations?channel=google&actionType=raise_bid&keyword=loan`
- `POST /recommendations/{recommendationId}/feedback`
- `GET /recommendations/{recommendationId}/feedback`
- `GET /anomalies?status=open&severity=high&alertType=cpa_spike`

Frontend smoke checks:

```bash
cd frontend
npm test
npm run build
npm run playwright -- e2e/console-smoke.spec.ts
```

## 8. Scheduling and bootstrap behavior

- Scheduling is enabled in `src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java`
- Cron settings are configurable under `acquisition.*.cron` in `src/main/resources/application.yml`
- Scheduler thread pool settings are under `spring.task.scheduling`
- On startup the app:
  1. seeds keyword master data if empty
  2. runs channel ingestion
  3. seeds sample touchpoints only if ingestion still produced no touchpoints
  4. ingests default funnel events if needed
  5. builds attribution bridges
  6. builds signals
  7. generates recommendations
  8. detects anomalies

## 8.1 Startup skill

This repo also includes a local startup skill at `/.agents/skills/startup`.

Available scripts:

- Start services:
  ```bash
  bash .agents/skills/startup/scripts/start_project.sh
  ```
- Check status:
  ```bash
  bash .agents/skills/startup/scripts/status_project.sh
  ```
- Stop services:
  ```bash
  bash .agents/skills/startup/scripts/stop_project.sh
  ```

What it does:

- loads `ACQUISITION_*` variables from `.env`
- starts frontend dev server from `frontend/` on `127.0.0.1:8000`
- runs Flyway migration
- packages the app
- starts the Spring Boot backend from the built jar
- checks `http://127.0.0.1:8000/overview`
- checks `http://localhost:8080/health`
- reports frontend ownership (`managed` vs `unmanaged`) in start/status outputs
- stop script only stops managed frontend PIDs and reports unmanaged frontend as still running
- writes frontend/backend pid and log files into `.ralph/`

Useful runtime files:

- backend log: `.ralph/startup-backend.log`
- frontend log: `.ralph/startup-frontend.log`
- package log: `.ralph/startup-package.log`
- backend pid: `.ralph/startup-backend.pid`
- frontend pid: `.ralph/startup-frontend.pid`

## 9. Common startup problems

### MySQL connection failure

Check:

- MySQL is running
- the host/port in `ACQUISITION_DATABASE_URL` is correct
- the username/password are correct
- the `acquisition` database exists

### Flyway works but app fails

Usually this means the Spring datasource keys and the Flyway keys do not match. Keep these two groups aligned:

- `ACQUISITION_DATABASE_URL`, `ACQUISITION_DATABASE_USERNAME`, `ACQUISITION_DATABASE_PASSWORD`
- `flyway.url`, `flyway.user`, `flyway.password`

### No external marketing data appears

That is expected unless you configure connector URLs. By default:

- Google uses the bundled fixture file
- the other channel connectors are empty

## 10. Recommended `.env` for local development

```env
ACQUISITION_DATABASE_URL=jdbc:mysql://127.0.0.1:3306/acquisition
ACQUISITION_DATABASE_USERNAME=root
ACQUISITION_DATABASE_PASSWORD=123321qQ

ACQUISITION_ALERTS_CPA_THRESHOLD=4000
ACQUISITION_ALERTS_CONVERSION_DROP_CLICKS_THRESHOLD=50

ACQUISITION_RECOMMENDATIONS_CPA_CEILING=4000
ACQUISITION_RECOMMENDATIONS_DAILY_BUDGET_CAP=10000
ACQUISITION_RECOMMENDATIONS_MONTHLY_BUDGET_CAP=50000
ACQUISITION_RECOMMENDATIONS_COMPETITOR_ENABLED=false

ACQUISITION_GOOGLE_ADS_ROWS_URL=
ACQUISITION_META_ADS_ROWS_URL=
ACQUISITION_APPLE_SEARCH_ADS_ROWS_URL=
ACQUISITION_GOOGLE_PLAY_ROWS_URL=
ACQUISITION_FUNNEL_EVENTS_ROWS_URL=

flyway.url=jdbc:mysql://127.0.0.1:3306/acquisition
flyway.user=root
flyway.password=123321qQ
```
