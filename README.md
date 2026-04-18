# Acquisition Decision Service

Spring Boot + Flyway workflow for the acquisition decision service.

## Requirements

- Java 21+
- Maven 3.9+
- Docker (for local MySQL container)
- MySQL CLI
- `curl` (for smoke checks)

## Local setup

1. Ensure your existing Docker MySQL service named `mysql` is running:
   ```bash
   docker ps --filter "name=mysql"
   ```
2. Create the `acquisition` database using the MySQL CLI:
   ```bash
   mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS acquisition;"
   ```
3. Copy environment values:
   ```bash
   cp .env.example .env
   ```
4. Load variables in your shell before running Spring Boot (Spring Boot does not auto-load `.env` by default):
   ```bash
   set -a
   source .env
   set +a
   ```

Expected defaults:

- `ACQUISITION_DATABASE_URL=jdbc:mysql://127.0.0.1:3306/acquisition`
- `ACQUISITION_DATABASE_USERNAME=root`
- `ACQUISITION_DATABASE_PASSWORD=123321qQ`
- `flyway.url=jdbc:mysql://127.0.0.1:3306/acquisition`
- `flyway.user=root`
- `flyway.password=123321qQ`

## End-to-end runbook (Flyway + Spring Boot)

1. Run quality checks:
   ```bash
   mvn test
   mvn -q -DskipTests package
   ```
2. Run Flyway migration with the same `.env` values:
   ```bash
   mvn -q flyway:migrate
   ```
3. Start the application:
   ```bash
   mvn spring-boot:run
   ```
4. In another terminal, run smoke checks:
   ```bash
   curl -s http://localhost:8080/health
   curl -s http://localhost:8080/recommendations
   curl -s http://localhost:8080/anomalies
   curl -s http://localhost:8080/reports/summary
   ```

If your local MySQL credentials differ, update both `ACQUISITION_DATABASE_*` and `flyway.*` keys in `.env`.

## Scheduling and bootstrap notes

- Scheduling is enabled in `AcquisitionDecisionApplication` via `@EnableScheduling`.
- Job cron expressions are configurable in `application.yml`:
  - `acquisition.ingestion.cron`
  - `acquisition.funnel.cron`
  - `acquisition.attribution.cron`
  - `acquisition.signals.cron`
  - `acquisition.recommendations.cron`
  - `acquisition.alerts.cron`
- Scheduler thread pool settings are under `spring.task.scheduling`.
- On startup, the application bootstrap runner seeds sample keywords/touchpoints, ingests default funnel data, then runs attribution, signals, recommendations, and anomaly detection if the related stores are empty.

## Seed and review workflow

- Sample seed data is created automatically when keyword and touchpoint stores are empty.
- Recommendation review endpoints:
  - `GET /recommendations?channel=google&actionType=raise_bid&keyword=loan`
  - `POST /recommendations/{recommendationId}/feedback`
  - `GET /recommendations/{recommendationId}/feedback`
- Anomaly review endpoints:
  - `GET /anomalies`
  - `GET /anomalies?status=open&severity=high&alertType=cpa_spike`
- Summary report endpoint:
  - `GET /reports/summary`

## Connector notes

- Each external connector can now read rows from an HTTP endpoint if configured:
  - `ACQUISITION_GOOGLE_ADS_ROWS_URL`
  - `ACQUISITION_META_ADS_ROWS_URL`
  - `ACQUISITION_APPLE_SEARCH_ADS_ROWS_URL`
  - `ACQUISITION_GOOGLE_PLAY_ROWS_URL`
- When these values are unset, the connectors return an empty row set so local development can still run end to end with sample seed data.
