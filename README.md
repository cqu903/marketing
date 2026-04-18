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
   ```

If your local MySQL credentials differ, update both `ACQUISITION_DATABASE_*` and `flyway.*` keys in `.env`.

## Scheduling and bootstrap notes

- Scheduling is enabled in `AcquisitionDecisionApplication` via `@EnableScheduling`.
- Job cron expressions are configurable in `application.yml`:
  - `acquisition.ingestion.cron`
  - `acquisition.signals.cron`
  - `acquisition.recommendations.cron`
- Scheduler thread pool settings are under `spring.task.scheduling`.
- On startup, the application bootstrap runner seeds recommendations once if none exist.
